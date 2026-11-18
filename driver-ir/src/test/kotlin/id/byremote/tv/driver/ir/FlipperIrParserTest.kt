package id.byremote.tv.driver.ir

import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FlipperIrParserTest {
    private val header = "Filetype: IR signals file\nVersion: 1\n"

    @Test fun parsesParsedSignalWithLittleEndianBytes() {
        val r = FlipperIrParser.parse(header + "#\nname: Power\ntype: parsed\nprotocol: Samsung32\naddress: 07 00 00 00\ncommand: 02 01 00 00\n")
        assertTrue(r.issues.isEmpty())
        assertEquals(IrSignal.Parsed("Power", "Samsung32", address = 7, command = 0x0102), r.signals.single())
    }

    @Test fun parsesRawSignal() {
        val r = FlipperIrParser.parse(header + "#\nname: X\ntype: raw\nfrequency: 38000\nduty_cycle: 0.330000\ndata: 9000 4500 560\n")
        val s = assertIs<IrSignal.Raw>(r.signals.single())
        assertEquals(38000, s.frequencyHz)
        assertContentEquals(intArrayOf(9000, 4500, 560), s.durationsUs)
    }

    @Test fun wrongFiletypeOrVersionRejectsWholeFile() {
        assertFalse(FlipperIrParser.parse("Filetype: something\nVersion: 1\n").isFileValid)
        assertFalse(FlipperIrParser.parse("Filetype: IR signals file\nVersion: 2\n").isFileValid)
        assertFalse(FlipperIrParser.parse("").isFileValid)
    }

    @Test fun badBlocksAreSkippedAndReportedWithoutLosingGoodOnes() {
        val text = header +
            "#\nname: Good\ntype: parsed\nprotocol: NEC\naddress: 04 00 00 00\ncommand: 08 00 00 00\n" +
            "#\nname: BadHex\ntype: parsed\nprotocol: NEC\naddress: 4 00 00\ncommand: 08 00 00 00\n" +
            "#\nname: BadRaw\ntype: raw\nfrequency: 38000\nduty_cycle: 0.33\ndata: 100 -5 200\n" +
            "#\nname: BadType\ntype: weird\n" +
            "#\nname: NoFreq\ntype: raw\nduty_cycle: 0.33\ndata: 1 2\n"
        val r = FlipperIrParser.parse(text)
        assertEquals(listOf("Good"), r.signals.map { it.name })
        assertEquals(4, r.issues.size)
        assertTrue(r.isFileValid)
    }

    @Test fun windowsLineEndingsAreAccepted() {
        val r = FlipperIrParser.parse((header + "#\nname: P\ntype: parsed\nprotocol: NEC\naddress: 04 00 00 00\ncommand: 08 00 00 00\n").replace("\n", "\r\n"))
        assertEquals(1, r.signals.size)
    }

    @Test fun oversizedRawIsRejected() {
        val data = (1..5000).joinToString(" ") { "500" }
        val r = FlipperIrParser.parse(header + "#\nname: Big\ntype: raw\nfrequency: 38000\nduty_cycle: 0.33\ndata: $data\n")
        assertTrue(r.signals.isEmpty())
    }

    // Seluruh berkas yang kami kirim harus bisa diparse bersih dan dipakai wizard.
    @Test fun everyShippedIrFileParsesCleanlyAndEncodes() {
        val files = File("../ir-db/tv").walkTopDown().filter { it.extension == "ir" }.toList()
        assertTrue(files.size >= 50, "ir-db terlalu kecil: ${files.size}")
        for (f in files) {
            val r = FlipperIrParser.parse(f.readText())
            assertTrue(r.isFileValid, "${f.name} tidak valid")
            assertTrue(r.issues.isEmpty(), "${f.name}: ${r.issues}")
            for (s in r.signals.filterIsInstance<IrSignal.Parsed>()) {
                val e = IrEncoder.encode(s)
                assertTrue(e is EncodeResult.Encoded || (e is EncodeResult.Invalid), "${f.name}/${s.name} (${s.protocol}) → $e")
            }
            assertTrue(IrCandidates.from(listOf(f.name to r)).size == 1, "${f.name} tidak menghasilkan kandidat wizard")
            // Penjagaan (review): bukan hanya "Encoded atau Invalid"; setiap sinyal parsed berkas yang dikirim harus Encoded dan <2 s.
            for (sig in r.signals.filterIsInstance<IrSignal.Parsed>()) {
                val e = IrEncoder.encode(sig)
                assertTrue(e is EncodeResult.Encoded, "${f.name}/${sig.name} (${sig.protocol}) → $e")
                assertTrue((e as EncodeResult.Encoded).pattern.totalUs < IrPattern.MAX_TOTAL_US)
            }
        }
    }
}

class FlipperIrParserRegressionTest {
    private val header = "Filetype: IR signals file\nVersion: 1\n"

    // Regresi: "-1"/"+1" lolos toIntOrNull(16) dan merusak alamat dengan tanda negatif.
    @Test fun signedOrNonHexBytesAreRejected() {
        for (bad in listOf("-1 00 00 00", "+1 00 00 00", "0x 00 00 00", "zz 00 00 00", "1g 00 00 00")) {
            val r = FlipperIrParser.parse(header + "#\nname: X\ntype: parsed\nprotocol: NEC\naddress: $bad\ncommand: 08 00 00 00\n")
            assertTrue(r.signals.isEmpty(), "diterima: $bad")
            assertEquals(1, r.issues.size)
        }
    }

    @Test fun randomGarbageNeverThrows() {
        val rnd = kotlin.random.Random(11)
        val alphabet = "abcXYZ019 :#\n\r\tnametyp-.+protocolfrequencydata"
        repeat(2_000) {
            val text = (if (it % 2 == 0) header else "") + (1..rnd.nextInt(0, 400)).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
            FlipperIrParser.parse(text)
        }
    }

    // Regresi (review): BOM UTF-8 dan komentar sebelum header menolak seluruh berkas.
    @Test fun bomAndLeadingCommentsAreTolerated() {
        val body = "name: P\ntype: parsed\nprotocol: NEC\naddress: 04 00 00 00\ncommand: 08 00 00 00\n"
        for (text in listOf("\uFEFF" + header + "#\n" + body, "# komentar\n" + header + "#\n" + body, "\uFEFF# c\n" + header + "# \n" + body)) {
            val r = FlipperIrParser.parse(text)
            assertTrue(r.isFileValid, text.take(30))
            assertEquals(1, r.signals.size)
        }
    }
}
