package id.byremote.tv.ac

import id.byremote.tv.driver.ir.BroadlinkIr
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AcModelTest {
    private fun model(json: String) = AcModel("x", JSONObject(json))
    private val sample = """{"manufacturer":"Acme","supportedModels":["A1","A2"],"minTemperature":16,"maxTemperature":30,"precision":1,
        "commands":{"off":"OFF","cool":{"low":{"16":"C16L","24":"C24L","30":"C30L"},"auto":{"16":"C16A","25":"C25A"}},
        "fan_only":{"high":"FANH"},"heat":{"auto":{"20":"H20"}}}}"""

    @Test fun nullJsonBukanKodeIr() {
        val m = model("""{"commands":{"off":null,"cool":{"auto":{"24":null}},"fan_only":{"auto":null}}}""")
        assertNull(m.off()); assertNull(m.command("cool", "auto", 24)); assertNull(m.command("fan_only", "auto", null))
    }

    @Test fun parsesBasicsAndOrdersModesAndFans() {
        val m = model(sample)
        assertEquals("Acme", m.brand); assertEquals("A1, A2", m.models)
        assertEquals(listOf("cool", "heat", "fan_only"), m.modes)
        assertEquals(listOf("auto", "low"), m.fans("cool"))
        assertEquals(listOf(16, 24, 30), m.temps("cool", "low"))
        assertEquals("OFF", m.off())
    }
    @Test fun commandLookupHandlesTempsAndTemperatureLessModes() {
        val m = model(sample)
        assertEquals("C24L", m.command("cool", "low", 24)); assertNull(m.command("cool", "low", 99))
        assertEquals("FANH", m.command("fan_only", "high", null)); assertEquals(emptyList<Int>(), m.temps("fan_only", "high"))
    }
    @Test fun trialCodePrefersCoolAutoFanNear24() { assertEquals("C25A", model(sample).trialCode()) }
    @Test fun fahrenheitRangeIsDetected() {
        val m = model("""{"minTemperature":61,"maxTemperature":86,"commands":{"cool":{"auto":{"74":"A","75":"B","76":"C"}}}}""")
        assertTrue(m.fahrenheit); assertEquals("B", m.trialCode())
    }

    /** Data nyata hasil impor: setiap model punya kode uji yang bisa didekode, dan tidak ada galat saat memuat. */
    @Test fun everyImportedModelHasADecodableTrialCodeOrIsSkippedCleanly() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "ir-db/ac-smartir") }.first { it.isDirectory }
        val files = root.walkTopDown().filter { it.extension == "json" }.toList()
        assertTrue("berkas: ${files.size}", files.size >= 300)
        var withTrial = 0; val undecodable = ArrayList<String>()
        for (f in files) {
            val t = AcModel(f.path, JSONObject(f.readText())).trialCode() ?: continue
            if (BroadlinkIr.decode(t) == null) undecodable += f.name else withTrial++
        }
        assertTrue("model dengan kode uji valid: $withTrial", withTrial >= 250)
        // Segelintir berkas sumber memuat kode bukan-Broadlink; AcCatalog.candidates melewatinya. Batasi agar regresi dekoder terlihat.
        assertTrue("tak terdekode (${undecodable.size}): $undecodable", undecodable.size * 100 <= (withTrial + undecodable.size) * 3)
    }
}
