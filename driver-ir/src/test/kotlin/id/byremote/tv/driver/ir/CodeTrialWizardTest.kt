package id.byremote.tv.driver.ir

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CodeTrialWizardTest {
    private fun cand(label: String, n: Int) = IrCandidate(label, IrPattern(38_000, intArrayOf(n, 1)), IrPattern(38_000, intArrayOf(n, 2)))
    private val a = cand("a", 1)
    private val b = cand("b", 2)
    private val c = cand("c", 3)

    @Test fun powerThenVolumeBothConfirmedSavesFirstCandidate() {
        val w = CodeTrialWizard(listOf(a, b))
        assertSame(a.power, w.currentPattern())
        w.answer(true)
        assertSame(a.volUp, w.currentPattern())
        w.answer(true)
        assertSame(a, assertIs<CodeTrialWizard.State.Found>(w.state).candidate)
        assertNull(w.currentPattern())
    }

    @Test fun failedPowerSkipsToNextCandidate() {
        val w = CodeTrialWizard(listOf(a, b))
        w.answer(false)
        assertEquals(CodeTrialWizard.State.Testing(1, CodeTrialWizard.Step.POWER, 2), w.state)
        assertSame(b.power, w.currentPattern())
    }

    @Test fun powerWorkedButVolumeFailedMovesOn() {
        val w = CodeTrialWizard(listOf(a, b, c))
        w.answer(true); w.answer(false)
        assertEquals(CodeTrialWizard.State.Testing(1, CodeTrialWizard.Step.POWER, 3), w.state)
        w.answer(true); w.answer(true)
        assertSame(b, assertIs<CodeTrialWizard.State.Found>(w.state).candidate)
    }

    @Test fun allFailingExhaustsWizardAndFurtherAnswersAreIgnored() {
        val w = CodeTrialWizard(listOf(a, b))
        w.answer(false); w.answer(false)
        assertEquals(CodeTrialWizard.State.Exhausted, w.state)
        w.answer(true)
        assertEquals(CodeTrialWizard.State.Exhausted, w.state)
        assertNull(w.currentPattern())
    }

    @Test fun emptyCandidateListIsImmediatelyExhausted() {
        assertEquals(CodeTrialWizard.State.Exhausted, CodeTrialWizard(emptyList()).state)
    }

    @Test fun identicalCodeSetsAcrossFilesAreOfferedOnce() {
        val text = "Filetype: IR signals file\nVersion: 1\n#\nname: Power\ntype: parsed\nprotocol: Samsung32\naddress: 07 00 00 00\ncommand: 02 00 00 00\n#\nname: Vol_up\ntype: parsed\nprotocol: Samsung32\naddress: 07 00 00 00\ncommand: 07 00 00 00\n"
        val other = text.replace("command: 07", "command: 08")
        val files = listOf("f1" to FlipperIrParser.parse(text), "f2" to FlipperIrParser.parse(text), "f3" to FlipperIrParser.parse(other),
            "no-power" to FlipperIrParser.parse("Filetype: IR signals file\nVersion: 1\n#\nname: Mute\ntype: parsed\nprotocol: NEC\naddress: 01 00 00 00\ncommand: 01 00 00 00\n"))
        assertEquals(listOf("f1", "f3"), IrCandidates.from(files).map { it.label })
    }

    private fun parse(vararg blocks: String) = FlipperIrParser.parse("Filetype: IR signals file\nVersion: 1\n" + blocks.joinToString("") { "#\n$it" })

    // Regresi (review): hanya sinyal "Power" pertama dipertimbangkan; alias "PWR" tidak dikenali.
    @Test fun firstEncodablePowerSignalIsUsedAndAliasesAreRecognised() {
        val f = parse(
            "name: Power\ntype: parsed\nprotocol: Kaseikyo\naddress: 01 00 00 00\ncommand: 01 00 00 00\n",
            "name: PWR\ntype: parsed\nprotocol: NEC\naddress: 04 00 00 00\ncommand: 08 00 00 00\n",
            "name: Volume_up\ntype: parsed\nprotocol: NEC\naddress: 04 00 00 00\ncommand: 02 00 00 00\n",
        )
        assertEquals(1, IrCandidates.from(listOf("x" to f)).size)
    }

    // Regresi (review): toggle RC5 tetap membuat tekanan ulang dianggap pengulangan oleh TV.
    @Test fun rc5ToggleAlternatesBetweenSuccessiveSends() {
        val f = parse(
            "name: Power\ntype: parsed\nprotocol: RC5\naddress: 00 00 00 00\ncommand: 0C 00 00 00\n",
            "name: Vol_up\ntype: parsed\nprotocol: RC5\naddress: 00 00 00 00\ncommand: 10 00 00 00\n",
        )
        val w = CodeTrialWizard(IrCandidates.from(listOf("x" to f)))
        val a = w.currentPattern()!!; val b = w.currentPattern()!!; val c = w.currentPattern()!!
        assertTrue(a != b && a == c)
    }
}
