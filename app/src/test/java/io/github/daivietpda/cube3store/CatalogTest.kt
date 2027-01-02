package io.github.daivietpda.cube3store

import io.github.daivietpda.cube3store.data.CatalogParser
import io.github.daivietpda.cube3store.data.DeviceState
import io.github.daivietpda.cube3store.data.InstalledModule
import io.github.daivietpda.cube3store.data.ModulePropParser
import io.github.daivietpda.cube3store.data.ModuleStatus
import io.github.daivietpda.cube3store.data.Requirement
import io.github.daivietpda.cube3store.data.Requirements
import io.github.daivietpda.cube3store.ui.compareVersions
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogTest {
    private val shippedCatalog = File("../catalog/index.json").readText()

    @Test
    fun shippedCatalogParsesAndKeepsAllModules() {
        val rawCount = CatalogParser.json.parseToJsonElement(shippedCatalog)
            .jsonObject.getValue("modules").jsonArray.size
        val catalog = CatalogParser.parse(shippedCatalog)
        assertEquals(rawCount, catalog.modules.size)
        assertTrue(catalog.modules.any { it.id == "firetv_passthrough" })
    }

    /** Every store shows only its own device's modules, also when a catalog has others too. */
    @Test
    fun catalogsAreForTheirOwnDevice() {
        val box = CatalogParser.parse(File("../catalog/sei500vt.json").readText())
        assertTrue(box.modules.isNotEmpty())
        assertEquals(box.modules, box.forDevice("SEI500VT").modules)
        assertEquals(listOf("sei500vt_google_voice", "sei500vt_recent_apps"), box.forDevice("tai").modules.map { it.id })
        assertTrue(box.forDevice("gazelle").modules.isEmpty())
        val cube = CatalogParser.parse(shippedCatalog)
        assertEquals(cube.modules, cube.forDevice("gazelle").modules)
        assertTrue(cube.forDevice("SEI500VT").modules.isEmpty())
        assertTrue(cube.forDevice("tai").modules.isEmpty())
        val viettel = CatalogParser.parse(File("../catalog/dv8535.json").readText())
        assertEquals(listOf("dv8535_google_voice", "dv8535_recent_apps"), viettel.forDevice("VTTV-SD4K-20").modules.map { it.id })
        assertTrue(viettel.forDevice("SEI500VT").modules.isEmpty())
        assertTrue(viettel.forDevice("gazelle").modules.isEmpty())
        assertTrue(box.forDevice("VTTV-SD4K-20").modules.isEmpty())
        assertTrue(cube.forDevice("VTTV-SD4K-20").modules.isEmpty())
    }

    /** The store that is being built has modules for every name of its device. */
    @Test
    fun everyDeviceOfThisStoreHasModules() {
        val own = CatalogParser.parse(File("../catalog/" + BuildConfig.CATALOG_URL.substringAfterLast('/')).readText())
        assertTrue(BuildConfig.DEVICES.isNotEmpty())
        for (device in BuildConfig.DEVICES) assertTrue(device, own.forDevice(device).modules.isNotEmpty())
    }

    /** Whoever may enter the store can install its modules: none asks for a newer Magisk than some box has. */
    @Test
    fun oldestMagiskOfThisStoreIsEnough() {
        val own = CatalogParser.parse(File("../catalog/" + BuildConfig.CATALOG_URL.substringAfterLast('/')).readText())
        val device = BuildConfig.DEVICES.first()
        val state = DeviceState(device, BuildConfig.MIN_MAGISK, zygiskEnabled = false, dvfelPresent = false, installed = emptyList())
        for (m in own.forDevice(device).modules) {
            assertTrue(m.id, Requirements.blocking(Requirements.evaluate(m, state)).isEmpty())
        }
    }

    @Test
    fun invalidEntriesAreDropped() {
        val text = """
            {"schema":1,"modules":[
              {"id":"good_one","name":{"en":"A"},"version":"1","versionCode":1,
               "zipUrl":"https://example.com/a.zip","sha256":"${"a".repeat(64)}"},
              {"id":"bad;rm -rf","name":{"en":"B"},"version":"1","versionCode":1,
               "zipUrl":"https://example.com/b.zip","sha256":"${"b".repeat(64)}"},
              {"id":"no_https","name":{"en":"C"},"version":"1","versionCode":1,
               "zipUrl":"http://example.com/c.zip","sha256":"${"c".repeat(64)}"},
              {"id":"bad_sha","name":{"en":"D"},"version":"1","versionCode":1,
               "zipUrl":"https://example.com/d.zip","sha256":"xyz"}
            ]}
        """.trimIndent()
        assertEquals(listOf("good_one"), CatalogParser.parse(text).modules.map { it.id })
    }

    @Test
    fun listingIsParsed() {
        val lines = listOf(
            "@@MODULE cube3_nuvio_fel",
            "id=cube3_nuvio_fel",
            "name=Fire TV Cube 3 Nuvio DV FEL",
            "version=2026.12.15.1",
            "versionCode=2026121501",
            "",
            "@@FLAG disable",
            "@@MODULE firetv_passthrough",
            "id=firetv_passthrough",
            "name=Fire TV AV",
            "versionCode=30",
            "@@FLAG action",
            "@@PENDING cube3_nuvio_fel",
        )
        val list = ModulePropParser.parseListing(lines)
        assertEquals(2, list.size)
        val nuvio = list.first { it.id == "cube3_nuvio_fel" }
        assertTrue(nuvio.disabled)
        assertTrue(nuvio.updatePending)
        assertEquals(2026121501L, nuvio.versionCode)
        val av = list.first { it.id == "firetv_passthrough" }
        assertTrue(av.hasAction)
        assertTrue(av.active)
    }

    @Test
    fun requirementsAndStatus() {
        val catalog = CatalogParser.parse(shippedCatalog)
        val nuvio = catalog.modules.first { it.id == "cube3_nuvio_fel" }
        val av = InstalledModule("firetv_passthrough", "Fire TV AV", "0.2.10", 30, "signde", "", false, false, false, true)
        val state = DeviceState("gazelle", 30700, zygiskEnabled = false, dvfelPresent = false, installed = listOf(av))
        val checks = Requirements.evaluate(nuvio, state)
        assertFalse(checks.first { it.requirement == Requirement.Zygisk }.ok)
        assertTrue(checks.first { it.requirement == Requirement.Dvfel }.ok)
        assertTrue(Requirements.blocking(checks).isEmpty())

        val wrongDevice = Requirements.evaluate(nuvio, state.copy(device = "raven"))
        assertEquals(1, Requirements.blocking(wrongDevice).size)

        val old = av.copy(id = "cube3_nuvio_fel", versionCode = 2026121501)
        assertEquals(ModuleStatus.UPDATE_AVAILABLE, Requirements.status(nuvio, old))
        assertEquals(ModuleStatus.NOT_INSTALLED, Requirements.status(nuvio, null))
        assertEquals(ModuleStatus.PENDING_REBOOT, Requirements.status(nuvio, old.copy(updatePending = true)))
    }

    @Test
    fun versionsCompare() {
        assertTrue(compareVersions("1.2.10", "1.2.9") > 0)
        assertTrue(compareVersions("0.1.0", "0.1.0") == 0)
        assertTrue(compareVersions("0.9", "1.0.0") < 0)
    }
}
