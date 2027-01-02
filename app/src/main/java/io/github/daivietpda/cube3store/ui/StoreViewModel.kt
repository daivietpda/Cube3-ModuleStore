package io.github.daivietpda.cube3store.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.daivietpda.cube3store.BuildConfig
import io.github.daivietpda.cube3store.data.AppRelease
import io.github.daivietpda.cube3store.data.Catalog
import io.github.daivietpda.cube3store.data.CatalogModule
import io.github.daivietpda.cube3store.data.DeviceState
import io.github.daivietpda.cube3store.data.Failure
import io.github.daivietpda.cube3store.data.FailureKind
import io.github.daivietpda.cube3store.data.InstalledModule
import io.github.daivietpda.cube3store.data.MagiskVersion
import io.github.daivietpda.cube3store.data.MagiskVersions
import io.github.daivietpda.cube3store.data.Network
import io.github.daivietpda.cube3store.data.UpdateJson
import io.github.daivietpda.cube3store.data.failureOf
import io.github.daivietpda.cube3store.root.Magisk
import io.github.daivietpda.cube3store.root.RootResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The names of the one device that this build of the store is for. */
val SUPPORTED_DEVICES: List<String> = BuildConfig.DEVICES.asList()
const val MIN_MAGISK = BuildConfig.MIN_MAGISK
const val APK_NAME = BuildConfig.APK_NAME

sealed interface Screen {
    data object Checks : Screen
    data object Store : Screen
    data class Detail(val id: String) : Screen
    data object Install : Screen
    data object Installed : Screen
}

data class EnvInfo(
    val device: String,
    val firmware: String,
    /** The Magisk app's version; null when it is not found (missing or hidden). */
    val magiskApp: MagiskVersion?,
    /** This app's user id, shown in the help for an instant refusal. */
    val uid: Int = 0,
    /** Null until root has been requested. */
    val rootResult: RootResult? = null,
    /** The running Magisk core: read with root, or without root when the core answers. */
    val core: MagiskVersion? = null,
    val zygisk: Boolean = false,
    val dvfel: Boolean = false,
) {
    val root get() = rootResult == RootResult.GRANTED
    val deviceOk get() = device in SUPPORTED_DEVICES
    val magiskCode: Int get() = core?.code?.toInt() ?: 0
    val magiskOk get() = magiskCode >= MIN_MAGISK
    val canEnter get() = deviceOk && root && magiskOk

    /** The Magisk app and core are different versions, which can stop the root prompt. */
    val versionMismatch get() = MagiskVersions.mismatch(magiskApp, core)
}

enum class InstallPhase { DOWNLOADING, INSTALLING, DONE, FAILED }

data class InstallProgress(
    val moduleId: String,
    val moduleName: String,
    val phase: InstallPhase,
    val downloaded: Long = 0,
    val total: Long = 0,
    val log: List<String> = emptyList(),
    /** The number of the try that is starting after a network failure; 0 while bytes arrive. */
    val retryAttempt: Int = 0,
    val failure: Failure? = null,
    val isAction: Boolean = false,
)

data class UiState(
    val screen: Screen = Screen.Checks,
    val checking: Boolean = false,
    val env: EnvInfo? = null,
    val catalog: Catalog? = null,
    val catalogFromCache: Boolean = false,
    val catalogError: Failure? = null,
    val loadingCatalog: Boolean = false,
    val installed: List<InstalledModule> = emptyList(),
    val upstream: Map<String, UpdateJson> = emptyMap(),
    val busy: Boolean = false,
    val install: InstallProgress? = null,
    val rebootNeeded: Boolean = false,
    val warningFor: String? = null,
    val confirmReboot: Boolean = false,
    val appUpdate: AppRelease? = null,
    val appUpdateBusy: Boolean = false,
    val appUpdateError: Failure? = null,
) {
    val deviceState: DeviceState
        get() = DeviceState(
            device = env?.device ?: "",
            magiskVersionCode = env?.magiskCode ?: 0,
            zygiskEnabled = env?.zygisk ?: false,
            dvfelPresent = env?.dvfel ?: false,
            installed = installed,
        )

    fun module(id: String): CatalogModule? = catalog?.modules?.firstOrNull { it.id == id }
    fun installedModule(id: String): InstalledModule? = installed.firstOrNull { it.id == id }
}

class StoreViewModel(app: Application) : AndroidViewModel(app) {
    private val net = Network(File(app.filesDir, "catalog.json"))
    val downloadAttempts: Int get() = net.downloadAttempts
    private var installJob: Job? = null
    private val prefs = app.getSharedPreferences("cube3store", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        // Read what needs no root first. Only ask Magisk on start if it said yes before;
        // otherwise wait for the button, so the prompt is not missed on the TV.
        _state.update { it.copy(env = passiveEnv(), checking = false) }
        if (prefs.getBoolean(KEY_ROOT_GRANTED, false)) {
            requestRoot()
        } else {
            // Ask the core for its version without root, so a mismatch shows before the button.
            viewModelScope.launch {
                val core = withContext(Dispatchers.IO) { Magisk.coreVersionWithoutRoot() } ?: return@launch
                _state.update { s -> s.copy(env = s.env?.let { if (it.core == null) it.copy(core = core) else it }) }
            }
        }
    }

    private fun passiveEnv() = EnvInfo(
        device = Magisk.device,
        firmware = Magisk.firmware(),
        magiskApp = Magisk.magiskApp(getApplication()),
        uid = Magisk.appUid,
    )

    /** Asks Magisk for root (again), then reads Magisk, Zygisk and the FEL driver. */
    fun requestRoot() {
        if (_state.value.checking) return
        _state.update { it.copy(checking = true) }
        viewModelScope.launch {
            val env = withContext(Dispatchers.IO) {
                val base = passiveEnv()
                when (val result = Magisk.requestRoot()) {
                    RootResult.GRANTED -> base.copy(
                        rootResult = result,
                        core = Magisk.coreVersion(),
                        zygisk = Magisk.zygiskEnabled(),
                        dvfel = Magisk.dvfelPresent(),
                    )
                    // No root: the core may still tell its version, which explains a missing prompt.
                    else -> base.copy(rootResult = result, core = Magisk.coreVersionWithoutRoot())
                }
            }
            prefs.edit().putBoolean(KEY_ROOT_GRANTED, env.root).apply()
            _state.update { it.copy(checking = false, env = env) }
            if (env.canEnter) enterStore()
        }
    }

    fun enterStore() {
        _state.update { it.copy(screen = Screen.Store) }
        refresh()
    }

    fun refresh() {
        _state.update { it.copy(loadingCatalog = true, catalogError = null) }
        viewModelScope.launch {
            refreshInstalled()
            try {
                val (all, fromCache) = net.loadCatalog(BuildConfig.CATALOG_URL)
                val catalog = all.forDevice(Magisk.device)
                _state.update { it.copy(catalog = catalog, catalogFromCache = fromCache, loadingCatalog = false) }
                checkUpstream(catalog)
            } catch (e: Exception) {
                _state.update { it.copy(loadingCatalog = false, catalogError = failureOf(e)) }
            }
            checkAppUpdate()
        }
    }

    private suspend fun refreshInstalled() {
        val list = withContext(Dispatchers.IO) { runCatching { Magisk.listModules() }.getOrDefault(emptyList()) }
        _state.update { s ->
            s.copy(installed = list, rebootNeeded = s.rebootNeeded || list.any { it.updatePending })
        }
    }

    /** Reads each installed module's updateJson to see if its author has published something newer. */
    private suspend fun checkUpstream(catalog: Catalog) {
        val installedIds = _state.value.installed.map { it.id }.toSet()
        val found = mutableMapOf<String, UpdateJson>()
        for (m in catalog.modules) {
            val url = m.updateJson ?: continue
            if (m.id !in installedIds || !url.startsWith("https://")) continue
            net.fetchUpdateJson(url)?.let { found[m.id] = it }
        }
        _state.update { it.copy(upstream = found) }
    }

    private suspend fun checkAppUpdate() {
        val release = net.latestAppRelease(BuildConfig.LATEST_RELEASE_API, APK_NAME) ?: return
        val current = BuildConfig.VERSION_NAME.removeSuffix("-debug")
        if (compareVersions(release.versionName, current) > 0) {
            _state.update { it.copy(appUpdate = release) }
        }
    }

    fun open(screen: Screen) {
        _state.update { it.copy(screen = screen) }
        if (screen == Screen.Installed) viewModelScope.launch { refreshInstalled() }
    }

    fun back(): Boolean {
        val s = _state.value
        val target: Screen = when (s.screen) {
            is Screen.Detail, Screen.Installed -> Screen.Store
            Screen.Install -> {
                val p = s.install
                if (p?.phase == InstallPhase.INSTALLING) return true
                // Nothing has been installed yet, so leaving simply stops the download.
                if (p?.phase == InstallPhase.DOWNLOADING) installJob?.cancel()
                when {
                    p == null -> Screen.Store
                    s.module(p.moduleId) != null -> Screen.Detail(p.moduleId)
                    else -> Screen.Installed
                }
            }
            Screen.Store, Screen.Checks -> return false
        }
        _state.update { it.copy(screen = target) }
        if (target == Screen.Installed) viewModelScope.launch { refreshInstalled() }
        return true
    }

    // Install flow

    fun requestInstall(id: String) {
        if (!prefs.getBoolean(KEY_WARNING_SEEN, false)) {
            _state.update { it.copy(warningFor = id) }
        } else {
            install(id)
        }
    }

    fun acceptWarning() {
        val id = _state.value.warningFor ?: return
        prefs.edit().putBoolean(KEY_WARNING_SEEN, true).apply()
        _state.update { it.copy(warningFor = null) }
        install(id)
    }

    fun dismissWarning() = _state.update { it.copy(warningFor = null) }

    private fun install(id: String) {
        val module = _state.value.module(id) ?: return
        val name = module.name.get(language())
        _state.update {
            it.copy(screen = Screen.Install, install = InstallProgress(id, name, InstallPhase.DOWNLOADING))
        }
        val previous = installJob
        installJob = viewModelScope.launch {
            // A download that was just cancelled may still be closing; it uses the same file.
            previous?.cancelAndJoin()
            val zip = File(getApplication<Application>().cacheDir, "modules/${module.id}.zip")
            try {
                net.download(
                    module.zipUrl, zip, module.sha256,
                    onRetry = { attempt ->
                        _state.update { s -> s.copy(install = s.install?.copy(retryAttempt = attempt)) }
                    },
                ) { done, total ->
                    _state.update { s ->
                        s.copy(install = s.install?.copy(downloaded = done, total = total, retryAttempt = 0))
                    }
                }
                _state.update { s -> s.copy(install = s.install?.copy(phase = InstallPhase.INSTALLING)) }
                val ok = withContext(Dispatchers.IO) {
                    Magisk.installModule(zip, module.id) { line ->
                        _state.update { s -> s.copy(install = s.install?.let { p -> p.copy(log = p.log + line) }) }
                    }
                }
                _state.update { s ->
                    s.copy(
                        install = s.install?.copy(phase = if (ok) InstallPhase.DONE else InstallPhase.FAILED),
                        rebootNeeded = s.rebootNeeded || ok,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { s ->
                    s.copy(install = s.install?.copy(phase = InstallPhase.FAILED, failure = failureOf(e)))
                }
            } finally {
                zip.delete()
                refreshInstalled()
            }
        }
    }

    // Manage installed modules

    fun setDisabled(id: String, disabled: Boolean) = manage { Magisk.setDisabled(id, disabled) }

    fun setRemove(id: String, remove: Boolean) = manage { Magisk.setRemove(id, remove) }

    private fun manage(action: () -> Boolean) {
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching(action).getOrDefault(false) }
            refreshInstalled()
            _state.update { it.copy(busy = false, rebootNeeded = it.rebootNeeded || ok) }
        }
    }

    fun runAction(id: String) {
        val name = _state.value.installedModule(id)?.name ?: id
        _state.update { it.copy(screen = Screen.Install, install = InstallProgress(id, name, InstallPhase.INSTALLING, isAction = true)) }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    Magisk.runAction(id) { line ->
                        _state.update { s -> s.copy(install = s.install?.let { p -> p.copy(log = p.log + line) }) }
                    }
                }.getOrDefault(false)
            }
            _state.update { s -> s.copy(install = s.install?.copy(phase = if (ok) InstallPhase.DONE else InstallPhase.FAILED)) }
        }
    }

    // Reboot

    fun askReboot() = _state.update { it.copy(confirmReboot = true) }
    fun cancelReboot() = _state.update { it.copy(confirmReboot = false) }
    fun reboot() {
        _state.update { it.copy(confirmReboot = false) }
        viewModelScope.launch(Dispatchers.IO) { Magisk.reboot() }
    }

    // App self-update

    fun installAppUpdate() {
        val release = _state.value.appUpdate ?: return
        _state.update { it.copy(appUpdateBusy = true, appUpdateError = null) }
        viewModelScope.launch {
            val apk = File(getApplication<Application>().cacheDir, "update/$APK_NAME")
            try {
                net.download(release.apkUrl, apk, release.sha256) { _, _ -> }
                val ok = withContext(Dispatchers.IO) { Magisk.installApk(apk) }
                if (!ok) _state.update { it.copy(appUpdateError = Failure(FailureKind.OTHER, "pm install failed")) }
            } catch (e: Exception) {
                _state.update { it.copy(appUpdateError = failureOf(e)) }
            } finally {
                apk.delete()
                _state.update { it.copy(appUpdateBusy = false) }
            }
        }
    }

    companion object {
        private const val KEY_WARNING_SEEN = "warning_seen"
        private const val KEY_ROOT_GRANTED = "root_granted"

        fun language(): String = java.util.Locale.getDefault().language
    }
}

/** Compares dotted version strings such as 1.2.10 and 1.2.9. */
fun compareVersions(a: String, b: String): Int {
    val pa = a.split('.', '-').map { it.toIntOrNull() ?: 0 }
    val pb = b.split('.', '-').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(pa.size, pb.size)) {
        val c = pa.getOrElse(i) { 0 }.compareTo(pb.getOrElse(i) { 0 })
        if (c != 0) return c
    }
    return 0
}
