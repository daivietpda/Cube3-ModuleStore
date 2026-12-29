package io.github.daivietpda.cube3store.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.github.daivietpda.cube3store.R
import io.github.daivietpda.cube3store.data.CatalogModule
import io.github.daivietpda.cube3store.data.Failure
import io.github.daivietpda.cube3store.data.FailureKind
import io.github.daivietpda.cube3store.data.InstalledModule
import io.github.daivietpda.cube3store.data.ModuleStatus
import io.github.daivietpda.cube3store.data.Requirement
import io.github.daivietpda.cube3store.data.RequirementCheck
import io.github.daivietpda.cube3store.data.Requirements
import io.github.daivietpda.cube3store.data.UpdateJson
import io.github.daivietpda.cube3store.root.RootResult

private val lang: String get() = StoreViewModel.language()

@Composable
fun StoreApp(vm: StoreViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()

    BackHandler(enabled = state.screen != Screen.Store && state.screen != Screen.Checks) {
        vm.back()
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        when (val screen = state.screen) {
            Screen.Checks -> ChecksScreen(state, onRequestRoot = vm::requestRoot, onContinue = vm::enterStore)
            Screen.Store -> StoreScreen(state, vm)
            is Screen.Detail -> {
                val module = state.module(screen.id)
                if (module == null) StoreScreen(state, vm) else DetailScreen(state, module, vm)
            }
            Screen.Install -> InstallScreen(state, vm)
            Screen.Installed -> InstalledScreen(state, vm)
        }
    }

    if (state.warningFor != null) {
        ConfirmDialog(
            title = stringResource(R.string.warning_title),
            body = stringResource(R.string.warning_body),
            confirm = stringResource(R.string.warning_accept),
            onConfirm = vm::acceptWarning,
            onDismiss = vm::dismissWarning,
        )
    }
    if (state.confirmReboot) {
        ConfirmDialog(
            title = stringResource(R.string.reboot_confirm_title),
            body = stringResource(R.string.reboot_confirm_body),
            confirm = stringResource(R.string.restart),
            onConfirm = vm::reboot,
            onDismiss = vm::cancelReboot,
        )
    }
}

// Shared pieces

private val PAGE_MARGIN = 28.dp

@Composable
private fun Page(
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
    /** Part of the page margin that the content draws itself (a focus ring needs room), so the header joins it. */
    inset: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    // TV overscan-safe padding.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = PAGE_MARGIN - inset, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = inset)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), content = actions)
        }
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun rememberInitialFocus(key: Any? = Unit): FocusRequester {
    val fr = remember { FocusRequester() }
    LaunchedEffect(key) { runCatching { fr.requestFocus() } }
    return fr
}

@Composable
private fun StatusLine(text: String, ok: Boolean?) {
    val (mark, color) = when (ok) {
        true -> "✓" to Good
        false -> "✗" to Bad
        null -> "•" to Muted
    }
    Row(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(mark, color = color, modifier = Modifier.width(28.dp), style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text = text,
        color = Color.Black,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier
            .background(color, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun RebootBanner(onRestart: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(stringResource(R.string.reboot_banner), modifier = Modifier.weight(1f))
        Button(onClick = onRestart) { Text(stringResource(R.string.restart)) }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        val focus = rememberInitialFocus()
        Surface(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.width(560.dp),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp))
                Text(body, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onConfirm, modifier = Modifier.focusRequester(focus)) { Text(confirm) }
                    OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 0 -> "?"
    bytes < 1024 * 1024 -> "%.0f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

@Composable
private fun failureText(f: Failure): String = when (f.kind) {
    FailureKind.NETWORK -> stringResource(R.string.failure_network, f.detail)
    FailureKind.SERVER -> stringResource(R.string.failure_server, f.detail)
    FailureKind.CERTIFICATE -> stringResource(R.string.failure_certificate, f.detail)
    FailureKind.CHECKSUM -> stringResource(R.string.checksum_failed)
    FailureKind.OTHER -> f.detail
}

@Composable
private fun categoryLabel(category: String): String = when (category) {
    "video" -> stringResource(R.string.cat_video)
    "audio" -> stringResource(R.string.cat_audio)
    "launcher" -> stringResource(R.string.cat_launcher)
    "system" -> stringResource(R.string.cat_system)
    "tools" -> stringResource(R.string.cat_tools)
    else -> stringResource(R.string.cat_other)
}

private val CATEGORY_ORDER = listOf("video", "audio", "launcher", "system", "tools", "other")

// Checks

@Composable
private fun ChecksScreen(state: UiState, onRequestRoot: () -> Unit, onContinue: () -> Unit) {
    val env = state.env
    val focus = rememberInitialFocus(state.checking to env?.rootResult)
    Page(title = stringResource(R.string.checks_title)) {
        if (env == null) return@Page
        // Status on the left, help on the right, so long help still fits on a TV screen.
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp), modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.weight(0.45f)) {
                StatusLine(stringResource(R.string.check_device, env.device), env.deviceOk)
                if (!env.deviceOk) Text(stringResource(R.string.check_device_bad), color = Bad)
                val app = env.magiskApp
                if (app != null) {
                    StatusLine(stringResource(R.string.check_magisk_app_version, app.toString()), !env.versionMismatch)
                } else {
                    StatusLine(stringResource(R.string.check_magisk_app_off), null)
                }
                // Before root, show the core only if it answered without root.
                if (!env.root && env.core != null) {
                    StatusLine(stringResource(R.string.check_magisk_core, env.core.toString()), !env.versionMismatch)
                }
                StatusLine(stringResource(R.string.check_firmware, env.firmware), null)

                Spacer(Modifier.height(12.dp))
                when {
                    state.checking -> StatusLine(stringResource(R.string.root_waiting), null)
                    env.rootResult == null -> StatusLine(stringResource(R.string.check_root), null)
                    else -> {
                        StatusLine(stringResource(R.string.check_root), env.root)
                        if (env.root) {
                            StatusLine(
                                stringResource(
                                    R.string.check_magisk,
                                    env.core?.toString() ?: stringResource(R.string.check_magisk_missing),
                                ),
                                env.magiskOk && !env.versionMismatch,
                            )
                            StatusLine(stringResource(if (env.zygisk) R.string.check_zygisk_on else R.string.check_zygisk_off), null)
                            // The driver is only for the Cube.
                            if ("gazelle" in SUPPORTED_DEVICES) StatusLine(stringResource(if (env.dvfel) R.string.check_dvfel_on else R.string.check_dvfel_off), null)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!env.root) {
                        Button(
                            onClick = onRequestRoot,
                            enabled = !state.checking,
                            modifier = Modifier.focusRequester(focus),
                        ) {
                            Text(stringResource(if (env.rootResult == null) R.string.root_request else R.string.root_request_again))
                        }
                    } else if (env.canEnter) {
                        Button(onClick = onContinue, modifier = Modifier.focusRequester(focus)) {
                            Text(stringResource(R.string.open_store))
                        }
                    } else {
                        Button(onClick = onRequestRoot, enabled = !state.checking, modifier = Modifier.focusRequester(focus)) {
                            Text(stringResource(R.string.check_again))
                        }
                    }
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(0.55f)
                    .verticalScroll(rememberScrollState()),
            ) {
                ChecksHelp(state, env)
            }
        }
    }
}

@Composable
private fun HelpText(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(text, color = color, style = MaterialTheme.typography.bodyMedium)
}

/** The explanation next to the checks: what to do now, or why root failed and how to fix it. */
@Composable
private fun ChecksHelp(state: UiState, env: EnvInfo) {
    val app = env.magiskApp
    val core = env.core
    if (env.versionMismatch && app != null && core != null) {
        HelpText(stringResource(R.string.magisk_mismatch, app.name, core.name), Bad)
    }
    if (env.root && env.magiskOk.not()) HelpText(stringResource(R.string.check_magisk_bad), Bad)
    if (state.checking || env.rootResult == null) {
        HelpText(stringResource(R.string.root_explain), Muted)
        return
    }
    when (env.rootResult) {
        RootResult.DENIED -> {
            HelpText(stringResource(R.string.root_denied), Bad)
            HelpText(stringResource(R.string.root_denied_steps))
            HelpText(stringResource(R.string.root_denied_adb, env.uid), Muted)
            Text(
                text = "adb shell \"magisk --sqlite 'REPLACE INTO policies (uid,policy,until,logging,notification) VALUES(${env.uid},2,0,1,1)'\"",
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    .padding(10.dp),
            )
        }
        RootResult.TIMED_OUT -> {
            HelpText(stringResource(R.string.root_timed_out), Bad)
            // With a known mismatch the red text above already says why; otherwise point at it.
            if (!env.versionMismatch) HelpText(stringResource(R.string.root_timed_out_versions), Muted)
        }
        RootResult.NO_SU -> HelpText(stringResource(R.string.root_no_su), Bad)
        RootResult.GRANTED, null -> Unit
    }
}

// Store

private val CARD_ROW_INSET = 6.dp

@Composable
private fun StoreScreen(state: UiState, vm: StoreViewModel) {
    val catalog = state.catalog
    val focus = rememberInitialFocus(catalog?.modules?.size)
    Page(
        title = stringResource(R.string.app_name),
        actions = {
            Button(onClick = { vm.open(Screen.Installed) }) { Text(stringResource(R.string.installed_modules)) }
            OutlinedButton(onClick = vm::refresh) { Text(stringResource(R.string.refresh)) }
        },
        inset = CARD_ROW_INSET,
    ) {
        if (state.rebootNeeded) Box(Modifier.padding(horizontal = CARD_ROW_INSET)) { RebootBanner(vm::askReboot) }
        state.appUpdate?.let { rel ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = CARD_ROW_INSET, end = CARD_ROW_INSET, bottom = 12.dp)) {
                Text(stringResource(R.string.app_update_available, rel.versionName), modifier = Modifier.weight(1f))
                Button(onClick = vm::installAppUpdate, enabled = !state.appUpdateBusy) {
                    Text(stringResource(if (state.appUpdateBusy) R.string.app_update_busy else R.string.app_update_install))
                }
            }
            state.appUpdateError?.let {
                Text(stringResource(R.string.app_update_failed, failureText(it)), color = Bad, modifier = Modifier.padding(horizontal = CARD_ROW_INSET))
            }
        }
        when {
            state.loadingCatalog && catalog == null ->
                Text(stringResource(R.string.loading_catalog), modifier = Modifier.padding(horizontal = CARD_ROW_INSET))
            catalog == null ->
                Text(
                    stringResource(R.string.catalog_error, state.catalogError?.let { failureText(it) } ?: ""),
                    color = Bad,
                    modifier = Modifier.padding(horizontal = CARD_ROW_INSET),
                )
            catalog.modules.isEmpty() ->
                Text(stringResource(R.string.catalog_empty), modifier = Modifier.padding(horizontal = CARD_ROW_INSET))
            else -> {
                if (state.catalogFromCache) {
                    Text(stringResource(R.string.catalog_offline), color = Muted, modifier = Modifier.padding(horizontal = CARD_ROW_INSET))
                    Spacer(Modifier.height(8.dp))
                }
                val groups = catalog.modules
                    .groupBy { if (it.category in CATEGORY_ORDER) it.category else "other" }
                    .toSortedMap(compareBy { CATEGORY_ORDER.indexOf(it) })
                val firstId = groups.values.first().first().id
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    groups.forEach { (category, modules) ->
                        item(key = "cat-$category") {
                            Column {
                                // Same start inset as the card row so the heading lines up with the cards.
                                Text(
                                    categoryLabel(category),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(start = CARD_ROW_INSET),
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    // Room for the focused card to grow without being clipped by the row.
                                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = CARD_ROW_INSET),
                                ) {
                                    items(modules, key = { it.id }) { m ->
                                        ModuleCard(
                                            module = m,
                                            installed = state.installedModule(m.id),
                                            onClick = { vm.open(Screen.Detail(m.id)) },
                                            modifier = if (m.id == firstId) Modifier.focusRequester(focus) else Modifier,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleCard(
    module: CatalogModule,
    installed: InstalledModule?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // No focus zoom: the default 1.1x growth pushed the focused card out past the left margin.
    Card(
        onClick = onClick,
        modifier = modifier.width(280.dp),
        scale = CardDefaults.scale(focusedScale = 1f),
    ) {
        // Minimum height, not fixed: a name that still wraps makes only its own row taller.
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).heightIn(min = 80.dp)) {
            Text(
                module.name.get(lang),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.by_author, module.author),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(stringResource(R.string.version_label, module.version), style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(Requirements.status(module, installed))
                if (module.status == "experimental") Badge(stringResource(R.string.badge_experimental), Muted)
            }
        }
    }
}

@Composable
private fun StatusBadge(status: ModuleStatus) {
    when (status) {
        ModuleStatus.INSTALLED -> Badge(stringResource(R.string.badge_installed), Good)
        ModuleStatus.UPDATE_AVAILABLE -> Badge(stringResource(R.string.badge_update), Accent)
        ModuleStatus.PENDING_REBOOT -> Badge(stringResource(R.string.badge_pending), Accent)
        ModuleStatus.NOT_INSTALLED -> Unit
    }
}

// Detail

@Composable
private fun requirementText(r: Requirement): String = when (r) {
    is Requirement.Device -> stringResource(R.string.req_device, r.allowed.joinToString())
    is Requirement.Magisk -> stringResource(R.string.req_magisk, r.min)
    Requirement.Zygisk -> stringResource(R.string.req_zygisk)
    Requirement.Dvfel -> stringResource(R.string.req_dvfel)
    is Requirement.Module -> stringResource(R.string.req_module, r.id)
    is Requirement.Conflict -> stringResource(R.string.req_conflict, r.id)
}

@Composable
private fun DetailScreen(state: UiState, module: CatalogModule, vm: StoreViewModel) {
    val installed = state.installedModule(module.id)
    val status = Requirements.status(module, installed)
    val checks: List<RequirementCheck> = Requirements.evaluate(module, state.deviceState)
    val blocked = Requirements.blocking(checks).isNotEmpty()
    val upstream: UpdateJson? = state.upstream[module.id]
    val focus = rememberInitialFocus(module.id)

    Page(title = module.name.get(lang)) {
        if (state.rebootNeeded) RebootBanner(vm::askReboot)
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1.4f)
                    .verticalScroll(rememberScrollState())
                    .padding(end = 32.dp),
            ) {
                Text(module.description.get(lang), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                InfoRow(stringResource(R.string.label_author), module.author)
                InfoRow(stringResource(R.string.label_license), module.license)
                InfoRow(stringResource(R.string.label_source), module.source)
                if (!module.credits.isBlank) InfoRow(stringResource(R.string.label_credits), module.credits.get(lang))
                if (!module.notes.isBlank) InfoRow(stringResource(R.string.label_notes), module.notes.get(lang))
                if (module.firmware.isNotEmpty()) {
                    InfoRow(stringResource(R.string.label_firmware), module.firmware.joinToString(", "))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.version_label, module.version), style = MaterialTheme.typography.titleMedium)
                installed?.let {
                    Text(stringResource(R.string.label_installed_version, it.version), color = Muted)
                    if (it.disabled) Text(stringResource(R.string.state_disabled), color = Accent)
                    if (it.removePending) Text(stringResource(R.string.state_remove), color = Accent)
                }
                if (checks.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.label_requirements), style = MaterialTheme.typography.titleSmall)
                    checks.forEach { StatusLine(requirementText(it.requirement), it.ok) }
                }
                if (module.ownUpdater && installed != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.own_updater_note), color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                if (upstream != null && upstream.versionCode > module.versionCode) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.upstream_newer, upstream.version), color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val installLabel = when (status) {
                        ModuleStatus.NOT_INSTALLED -> stringResource(R.string.install)
                        ModuleStatus.UPDATE_AVAILABLE -> stringResource(R.string.update_to, module.version)
                        else -> stringResource(R.string.reinstall)
                    }
                    Button(
                        onClick = { vm.requestInstall(module.id) },
                        enabled = !blocked && !state.busy,
                        modifier = Modifier.focusRequester(focus),
                    ) { Text(installLabel) }
                    if (installed != null) {
                        ManageButtons(installed, state.busy, vm)
                    }
                    OutlinedButton(onClick = { vm.back() }) { Text(stringResource(R.string.back)) }
                }
            }
        }
    }
}

@Composable
private fun ManageButtons(m: InstalledModule, busy: Boolean, vm: StoreViewModel) {
    OutlinedButton(onClick = { vm.setDisabled(m.id, !m.disabled) }, enabled = !busy) {
        Text(stringResource(if (m.disabled) R.string.enable else R.string.disable))
    }
    OutlinedButton(onClick = { vm.setRemove(m.id, !m.removePending) }, enabled = !busy) {
        Text(stringResource(if (m.removePending) R.string.undo_remove else R.string.remove))
    }
    if (m.hasAction && m.active) {
        OutlinedButton(onClick = { vm.runAction(m.id) }, enabled = !busy) {
            Text(stringResource(R.string.run_action))
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    if (value.isBlank()) return
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Muted)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

// Install / action progress

@Composable
private fun InstallScreen(state: UiState, vm: StoreViewModel) {
    val p = state.install ?: return
    val isAction = p.isAction
    val finished = p.phase == InstallPhase.DONE || p.phase == InstallPhase.FAILED
    val focus = rememberInitialFocus(finished)
    val listState = rememberLazyListState()
    LaunchedEffect(p.log.size) {
        if (p.log.isNotEmpty()) listState.scrollToItem(p.log.size - 1)
    }

    Page(title = stringResource(if (isAction) R.string.action_title else R.string.installing_title, p.moduleName)) {
        val statusText = when (p.phase) {
            InstallPhase.DOWNLOADING ->
                if (p.retryAttempt > 0) {
                    stringResource(R.string.phase_retrying, p.retryAttempt, vm.downloadAttempts)
                } else {
                    stringResource(R.string.phase_downloading, formatBytes(p.downloaded), formatBytes(p.total))
                }
            InstallPhase.INSTALLING -> stringResource(R.string.phase_installing)
            InstallPhase.DONE -> stringResource(if (isAction) R.string.phase_action_done else R.string.phase_done)
            InstallPhase.FAILED -> when {
                p.failure?.kind == FailureKind.CHECKSUM -> failureText(p.failure)
                p.failure != null -> stringResource(R.string.phase_failed, failureText(p.failure))
                else -> stringResource(R.string.phase_failed_log)
            }
        }
        Text(
            statusText,
            style = MaterialTheme.typography.titleMedium,
            color = when (p.phase) {
                InstallPhase.DONE -> Good
                InstallPhase.FAILED -> Bad
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF0A0D14), RoundedCornerShape(8.dp))
                .padding(12.dp),
        ) {
            LazyColumn(state = listState) {
                itemsIndexed(p.log) { _, line ->
                    Text(line, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = Color(0xFFCFD6E4))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (p.phase == InstallPhase.DOWNLOADING) {
            OutlinedButton(onClick = { vm.back() }, modifier = Modifier.focusRequester(focus)) {
                Text(stringResource(R.string.cancel))
            }
        }
        if (finished) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (p.phase == InstallPhase.DONE && !isAction) {
                    Button(onClick = vm::askReboot, modifier = Modifier.focusRequester(focus)) {
                        Text(stringResource(R.string.restart_now))
                    }
                    OutlinedButton(onClick = { vm.back() }) { Text(stringResource(R.string.later)) }
                } else {
                    Button(onClick = { vm.back() }, modifier = Modifier.focusRequester(focus)) {
                        Text(stringResource(R.string.back))
                    }
                }
            }
        }
    }
}

// Installed list

@Composable
private fun InstalledScreen(state: UiState, vm: StoreViewModel) {
    val focus = rememberInitialFocus(state.installed.size)
    Page(
        title = stringResource(R.string.installed_title),
        actions = {
            OutlinedButton(onClick = { vm.back() }) { Text(stringResource(R.string.back)) }
        },
    ) {
        if (state.rebootNeeded) RebootBanner(vm::askReboot)
        if (state.installed.isEmpty()) {
            Text(stringResource(R.string.installed_empty))
            return@Page
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            itemsIndexed(state.installed, key = { _, m -> m.id }) { index, m ->
                val inStore = state.module(m.id) != null
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                        .padding(16.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(m.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${m.id} · ${m.version}", color = Muted, style = MaterialTheme.typography.bodySmall)
                        when {
                            m.removePending -> Text(stringResource(R.string.state_remove), color = Accent)
                            m.disabled -> Text(stringResource(R.string.state_disabled), color = Accent)
                            m.updatePending -> Text(stringResource(R.string.badge_pending), color = Accent)
                        }
                        if (!inStore) Text(stringResource(R.string.not_in_store), color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (inStore) {
                            Button(
                                onClick = { vm.open(Screen.Detail(m.id)) },
                                modifier = if (index == 0) Modifier.focusRequester(focus) else Modifier,
                            ) { Text(stringResource(R.string.details)) }
                        }
                        OutlinedButton(
                            onClick = { vm.setDisabled(m.id, !m.disabled) },
                            enabled = !state.busy,
                            modifier = if (index == 0 && !inStore) Modifier.focusRequester(focus) else Modifier,
                        ) {
                            Text(stringResource(if (m.disabled) R.string.enable else R.string.disable))
                        }
                        OutlinedButton(onClick = { vm.setRemove(m.id, !m.removePending) }, enabled = !state.busy) {
                            Text(stringResource(if (m.removePending) R.string.undo_remove else R.string.remove))
                        }
                    }
                }
            }
        }
    }
}
