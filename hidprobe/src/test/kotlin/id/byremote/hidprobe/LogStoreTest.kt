package id.byremote.hidprobe

import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LogStoreTest {
    @Test fun newestFirstInSnapshotAndOldestFirstInText() {
        val s = LogStore()
        s.add("satu"); s.add("dua"); s.add("tiga")
        assertEquals(listOf("tiga", "dua", "satu"), s.snapshot())
        assertEquals("satu\ndua\ntiga", s.text())
    }

    @Test fun oldestLinesAreDroppedBeyondTheLimit() {
        val s = LogStore(maxLines = 3)
        (1..5).forEach { s.add("baris $it") }
        assertEquals(3, s.size())
        assertEquals(listOf("baris 5", "baris 4", "baris 3"), s.snapshot())
        s.clear(); assertEquals(0, s.size())
    }

    @Test fun logFileAppendsRotatesAndClears() {
        val dir = kotlin.io.path.createTempDirectory("hidprobe-log").toFile()
        try {
            val f = LogFile(File(dir, "log.txt"), maxBytes = 20)
            f.append("0123456789"); f.append("0123456789")
            assertEquals("0123456789\n0123456789\n", f.file.readText())
            f.append("baru") // berkas sudah melewati batas: yang lama dipindah ke .1
            assertEquals("baru\n", f.file.readText())
            assertEquals("0123456789\n0123456789\n", File(dir, "log.txt.1").readText())
            f.clear()
            assertFalse(f.file.exists()); assertFalse(File(dir, "log.txt.1").exists())
        } finally { dir.deleteRecursively() }
    }

    @Test fun logFileNeverThrowsWhenTheDiskIsUnwritable() {
        val dir = kotlin.io.path.createTempDirectory("hidprobe-log2").toFile()
        try {
            val blocker = File(dir, "bukan-folder").apply { writeText("x") }
            val f = LogFile(File(blocker, "log.txt")) // induknya berkas biasa: mkdirs dan tulis akan gagal
            f.append("tidak boleh melempar")
            assertTrue(f.failures >= 1)
        } finally { dir.deleteRecursively() }
    }
}
