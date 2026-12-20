package io.github.daivietpda.cube3store.root

import android.os.Build
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import io.github.daivietpda.cube3store.data.CatalogParser
import io.github.daivietpda.cube3store.data.InstalledModule
import io.github.daivietpda.cube3store.data.ModulePropParser
import java.io.File
import java.util.concurrent.Executor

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

    /** Opens the shell. The first call shows Magisk's root prompt. */
    fun hasRoot(): Boolean = runCatching { Shell.getShell().isRoot }.getOrDefault(false)

    private fun out(cmd: String): List<String> = Shell.cmd(cmd).exec().out

    fun versionName(): String? = out("magisk -v").firstOrNull()?.trim()?.ifBlank { null }

    fun versionCode(): Int = out("magisk -V").firstOrNull()?.trim()?.toIntOrNull() ?: 0

    fun zygiskEnabled(): Boolean =
        out("magisk --sqlite \"SELECT value FROM settings WHERE key='zygisk'\"")
            .any { it.trim() == "value=1" }

    fun dvfelPresent(): Boolean = Shell.cmd("[ -e /dev/dvfel ]").exec().isSuccess

    val device: String get() = Build.DEVICE

    fun firmware(): String {
        val name = runCatching { out("getprop ro.build.version.name").firstOrNull()?.trim() }.getOrNull()
        return name?.ifBlank { null } ?: Build.DISPLAY
    }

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
