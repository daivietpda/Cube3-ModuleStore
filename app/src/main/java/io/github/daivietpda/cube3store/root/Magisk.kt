package io.github.daivietpda.cube3store.root

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import io.github.daivietpda.cube3store.data.CatalogParser
import io.github.daivietpda.cube3store.data.InstalledModule
import io.github.daivietpda.cube3store.data.MagiskVersion
import io.github.daivietpda.cube3store.data.MagiskVersions
import io.github.daivietpda.cube3store.data.ModulePropParser
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/** Outcome of asking Magisk for root. */
enum class RootResult {
    GRANTED,

    /** Magisk said no quickly: a saved deny, or Superuser access set to ADB only or off. */
    DENIED,

    /** Nobody answered Magisk's prompt in time. */
    TIMED_OUT,

    /** No su binary: Magisk is not installed or not active. */
    NO_SU,
}

/** Everything that needs root goes through here. All calls block: run them off the main thread. */
object Magisk {
    private const val MODULES = "/data/adb/modules"
    private const val MODULES_UPDATE = "/data/adb/modules_update"
    private const val EXIT_MARK = "@@EXIT "

    private val LIST_SCRIPT = """
        for d in $MODULES/*; do
          [ -f "${'$'}d/module.prop" ] || continue
          echo "${ModulePropParser.MODULE_MARK}${'$'}{d##*/}"
          cat "${'$'}d/module.prop"
          echo
          [ -f "${'$'}d/disable" ] && echo "${ModulePropParser.FLAG_MARK}disable"
          [ -f "${'$'}d/remove" ] && echo "${ModulePropParser.FLAG_MARK}remove"
          [ -f "${'$'}d/update" ] && echo "${ModulePropParser.FLAG_MARK}update"
          [ -f "${'$'}d/action.sh" ] && echo "${ModulePropParser.FLAG_MARK}action"
        done
        for d in $MODULES_UPDATE/*; do
          [ -d "${'$'}d" ] && echo "${ModulePropParser.PENDING_MARK}${'$'}{d##*/}"
        done
        true
    """.trimIndent()

    /** Runs callbacks on the shell's reader thread, so every line is handled before exec() returns. */
    private val direct = Executor { it.run() }

    private fun requireId(id: String) = require(CatalogParser.isValidId(id)) { "Invalid module id: $id" }

    private val SU_PATHS = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su")

    /** Magisk's prompt auto-denies after about 10 seconds; a refusal that slow means nobody answered. */
    private const val PROMPT_TIMEOUT_MS = 8_000L

    /** How long to wait for someone to answer Magisk's prompt before giving up. */
    private const val PROBE_TIMEOUT_MS = 20_000L

    fun suPresent(): Boolean = SU_PATHS.any { File(it).exists() }

    /** Paths where the magisk binary may be visible to a normal app. "magisk" alone uses PATH. */
    private val MAGISK_BINS = listOf("magisk", "/system/bin/magisk", "/debug_ramdisk/magisk", "/sbin/magisk")

    /**
     * The Magisk app's version, when it is installed under its normal package name
     * (a hidden Magisk is not found, so this returns null).
     */
    fun magiskApp(context: Context): MagiskVersion? =
        try {
            val info = context.packageManager.getPackageInfo("com.topjohnwu.magisk", 0)
            val code = info.longVersionCode
            MagiskVersion(info.versionName?.ifBlank { null } ?: MagiskVersions.nameFromCode(code), code)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }

    /** This app's Linux user id, which Magisk uses to store its root decision. */
    val appUid: Int get() = android.os.Process.myUid()

    /**
     * Asks the running Magisk core for its version without root, so it works even when the
     * root prompt never appears. Best effort: returns null when no magisk binary is visible
     * to this app or the core does not answer. Never asks Magisk for root.
     */
    fun coreVersionWithoutRoot(): MagiskVersion? {
        for (bin in MAGISK_BINS) {
            val code = runPlain(bin, "-V") ?: continue
            val version = MagiskVersions.fromOutput(runPlain(bin, "-v").orEmpty(), code)
            if (version != null) return version
        }
        return null
    }

    /** Runs one command without root and returns its output, or null on error or after 3 seconds. */
    private fun runPlain(vararg cmd: String): String? =
        runCatching {
            val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
            if (!p.waitFor(3, TimeUnit.SECONDS)) {
                p.destroy()
                return@runCatching null
            }
            val text = p.inputStream.bufferedReader().use { it.readText() }
            if (p.exitValue() == 0) text else null
        }.getOrNull()

    /**
     * Asks Magisk for root. Closes any cached shell first, so pressing the button again after
     * the user allows the app in Magisk really asks again instead of reusing a non-root shell.
     */
    fun requestRoot(): RootResult {
        Shell.getCachedShell()?.let { runCatching { it.close() } }
        val start = SystemClock.elapsedRealtime()
        // Shell.getShell() blocks with no limit when Magisk never shows its prompt (for example
        // when the Magisk app and core differ). Probe with a plain su process we can kill first.
        when (probeSu()) {
            Probe.NO_SU -> return if (suPresent()) RootResult.DENIED else RootResult.NO_SU
            Probe.TIMED_OUT -> return RootResult.TIMED_OUT
            // Magisk auto-denies an unanswered prompt after about 10 seconds: that is a timeout.
            Probe.DENIED -> return if (SystemClock.elapsedRealtime() - start >= PROMPT_TIMEOUT_MS) {
                RootResult.TIMED_OUT
            } else {
                RootResult.DENIED
            }
            Probe.OK -> Unit
        }
        val root = runCatching { Shell.getShell().isRoot }.getOrDefault(false)
        val elapsed = SystemClock.elapsedRealtime() - start
        return when {
            root -> RootResult.GRANTED
            // Only blame a missing su after trying: apps cannot always see Magisk's su path.
            !suPresent() && elapsed < PROMPT_TIMEOUT_MS -> RootResult.NO_SU
            elapsed >= PROMPT_TIMEOUT_MS -> RootResult.TIMED_OUT
            else -> RootResult.DENIED
        }
    }

    private enum class Probe { OK, DENIED, TIMED_OUT, NO_SU }

    /** Runs `su -c id`, giving up (and killing it) after [PROBE_TIMEOUT_MS] if nobody answers. */
    private fun probeSu(): Probe {
        val p = try {
            ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
        } catch (e: java.io.IOException) {
            return Probe.NO_SU
        }
        return try {
            if (!p.waitFor(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                p.destroyForcibly()
                Probe.TIMED_OUT
            } else if (p.exitValue() == 0 && p.inputStream.bufferedReader().readText().contains("uid=0")) {
                Probe.OK
            } else {
                Probe.DENIED
            }
        } finally {
            p.destroy()
        }
    }

    /** Reads a system property without root, so no Magisk prompt is triggered. */
    fun getprop(name: String): String =
        runCatching {
            val p = ProcessBuilder("getprop", name).redirectErrorStream(true).start()
            p.inputStream.bufferedReader().use { it.readText() }.trim().also { p.waitFor() }
        }.getOrDefault("")

    private fun out(cmd: String): List<String> = Shell.cmd(cmd).exec().out

    /** The core's version, read with root. */
    fun coreVersion(): MagiskVersion? =
        MagiskVersions.fromOutput(out("magisk -v").joinToString("\n"), out("magisk -V").joinToString("\n"))

    fun zygiskEnabled(): Boolean =
        out("magisk --sqlite \"SELECT value FROM settings WHERE key='zygisk'\"")
            .any { it.trim() == "value=1" }

    fun dvfelPresent(): Boolean = Shell.cmd("[ -e /dev/dvfel ]").exec().isSuccess

    val device: String get() = Build.DEVICE

    fun firmware(): String = getprop("ro.build.version.name").ifBlank { Build.DISPLAY }

    fun listModules(): List<InstalledModule> = ModulePropParser.parseListing(out(LIST_SCRIPT))

    fun setDisabled(id: String, disabled: Boolean): Boolean {
        requireId(id)
        val cmd = if (disabled) "touch $MODULES/$id/disable" else "rm -f $MODULES/$id/disable"
        return Shell.cmd(cmd).exec().isSuccess
    }

    fun setRemove(id: String, remove: Boolean): Boolean {
        requireId(id)
        val cmd = if (remove) "touch $MODULES/$id/remove" else "rm -f $MODULES/$id/remove"
        return Shell.cmd(cmd).exec().isSuccess
    }

    /** Runs a module's action.sh, streaming its output. Returns true when it exits with 0. */
    fun runAction(id: String, onLine: (String) -> Unit): Boolean {
        requireId(id)
        return streamWithExit(onLine, "cd $MODULES/$id && sh ./action.sh 2>&1")
    }

    /**
     * Installs [zip] with `magisk --install-module`, streaming Magisk's log to [onLine].
     * Returns true when Magisk exits with 0.
     */
    fun installModule(zip: File, id: String, onLine: (String) -> Unit): Boolean {
        requireId(id)
        val tmp = "/data/local/tmp/cube3store-$id.zip"
        Shell.cmd("cp -f '${zip.absolutePath}' '$tmp'", "chmod 644 '$tmp'").exec()
        val ok = streamWithExit(onLine, "magisk --install-module '$tmp' 2>&1")
        Shell.cmd("rm -f '$tmp'").exec()
        return ok
    }

    /** Installs an APK update of this app with `pm install`. */
    fun installApk(apk: File): Boolean {
        val tmp = "/data/local/tmp/cube3store-update.apk"
        val r = Shell.cmd(
            "cp -f '${apk.absolutePath}' '$tmp'",
            "chmod 644 '$tmp'",
            "pm install -r '$tmp'",
        ).exec()
        Shell.cmd("rm -f '$tmp'").exec()
        return r.isSuccess
    }

    fun reboot() {
        Shell.cmd("svc power reboot || reboot").submit()
    }

    private fun streamWithExit(onLine: (String) -> Unit, command: String): Boolean {
        var exit = -1
        val sink = object : CallbackList<String>(direct) {
            override fun onAddElement(e: String) {
                if (e.startsWith(EXIT_MARK)) {
                    exit = e.removePrefix(EXIT_MARK).trim().toIntOrNull() ?: -1
                } else {
                    onLine(e)
                }
            }
        }
        Shell.cmd("$command; echo \"$EXIT_MARK\$?\"").to(sink).exec()
        return exit == 0
    }
}
