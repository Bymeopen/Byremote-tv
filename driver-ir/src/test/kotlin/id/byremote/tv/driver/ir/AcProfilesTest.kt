package id.byremote.tv.driver.ir

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AcProfilesTest {
    private fun raw(name: String) = IrSignal.Raw(name, 38000, 0.33, intArrayOf(9000, 4500, 600, 600, 600, 1600))

    @Test fun trialPrefersAnOnSignalByName() {
        assertEquals("Power_on", AcProfiles.trialSignal(listOf(raw("Off"), raw("Mode_cool"), raw("Power_on")))?.name)
        assertEquals("On", AcProfiles.trialSignal(listOf(raw("Off"), raw("On")))?.name)
        assertEquals("On_off", AcProfiles.trialSignal(listOf(raw("Up_temp"), raw("On_off")))?.name)
    }
    @Test fun trialFallsBackToTheFirstEncodableSignal() {
        assertEquals("Cool_16", AcProfiles.trialSignal(listOf(raw("Cool_16"), raw("Cool_17")))?.name)
        assertEquals(null, AcProfiles.trialSignal(emptyList()))
    }
    @Test fun priorityBrandsComeFirstAndOthersKeepOrder() {
        val f = listOf("ac/Daikin/a.ir", "ac/Hisense/b.ir", "ac/Lloyd/c.ir").map { it to ParseResult(listOf(raw("Power")), emptyList()) }
        assertEquals(listOf("ac/Hisense/b.ir", "ac/Daikin/a.ir", "ac/Lloyd/c.ir"), AcProfiles.from(f, listOf("Hisense")).map { it.label })
    }
    @Test fun buttonsAreUniqueAndOrdered() {
        val p = AcProfile("x", listOf(raw("A"), raw("B"), raw("A")), raw("A"))
        assertEquals(listOf("A", "B"), p.buttons)
    }

    /** Berkas AC nyata hasil impor (ir-db/ac): semuanya harus terurai dan punya sinyal uji yang bisa dikirim. */
    @Test fun everyImportedAcFileHasAnEncodableTrialSignal() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "ir-db/ac") }.first { it.isDirectory }
        val files = root.walkTopDown().filter { it.extension == "ir" }.toList()
        assertTrue(files.size >= 10, "berkas AC: ${files.size}")
        for (f in files) {
            val parsed = FlipperIrParser.parse(f.readText())
            val trial = AcProfiles.trialSignal(parsed.signals)
            assertNotNull(trial, "tanpa sinyal uji: ${f.name}")
            assertNotNull(AcProfiles.pattern(trial), f.name)
        }
    }
}
