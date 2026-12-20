package io.github.daivietpda.cube3store.data

/** What the app knows about the device. */
data class DeviceState(
    val device: String,
    val magiskVersionCode: Int,
    val zygiskEnabled: Boolean,
    val dvfelPresent: Boolean,
    val installed: List<InstalledModule>,
)

sealed interface Requirement {
    data class Device(val allowed: List<String>) : Requirement
    data class Magisk(val min: Int) : Requirement
    data object Zygisk : Requirement
    data object Dvfel : Requirement
    data class Module(val id: String) : Requirement
    data class Conflict(val id: String) : Requirement
}

data class RequirementCheck(val requirement: Requirement, val ok: Boolean)

enum class ModuleStatus { NOT_INSTALLED, INSTALLED, UPDATE_AVAILABLE, PENDING_REBOOT }

object Requirements {
    const val FIRETV_AV_ID = "firetv_passthrough"

    fun evaluate(m: CatalogModule, s: DeviceState): List<RequirementCheck> {
        val active = s.installed.filter { it.active }.map { it.id }.toSet()
        val checks = mutableListOf<RequirementCheck>()
        if (m.devices.isNotEmpty()) {
            checks += RequirementCheck(Requirement.Device(m.devices), s.device in m.devices)
        }
        if (m.minMagisk > 0) {
            checks += RequirementCheck(Requirement.Magisk(m.minMagisk), s.magiskVersionCode >= m.minMagisk)
        }
        for (r in m.requires) {
            checks += when (r) {
                CatalogParser.REQ_ZYGISK -> RequirementCheck(Requirement.Zygisk, s.zygiskEnabled)
                // dvfel.ko comes from Fire TV AV; count it as present once that module is active.
                CatalogParser.REQ_DVFEL ->
                    RequirementCheck(Requirement.Dvfel, s.dvfelPresent || FIRETV_AV_ID in active)
                else -> RequirementCheck(Requirement.Module(r), r in active)
            }
        }
        for (c in m.conflicts) {
            checks += RequirementCheck(Requirement.Conflict(c), c !in active)
        }
        return checks
    }

    /** Device and Magisk checks block installing; the rest are shown as warnings. */
    fun blocking(checks: List<RequirementCheck>): List<RequirementCheck> =
        checks.filter { !it.ok && (it.requirement is Requirement.Device || it.requirement is Requirement.Magisk) }

    fun status(m: CatalogModule, installed: InstalledModule?): ModuleStatus = when {
        installed == null -> ModuleStatus.NOT_INSTALLED
        installed.updatePending -> ModuleStatus.PENDING_REBOOT
        m.versionCode > installed.versionCode -> ModuleStatus.UPDATE_AVAILABLE
        else -> ModuleStatus.INSTALLED
    }
}
