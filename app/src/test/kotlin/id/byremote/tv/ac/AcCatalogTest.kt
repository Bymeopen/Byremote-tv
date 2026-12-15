package id.byremote.tv.ac

import java.io.File
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AcCatalogTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "ir-db") }.first { it.isDirectory }
    private val catalog = AcCatalog(object : AcFiles {
        override fun list(path: String): List<String> = File(root, path).list()?.toList().orEmpty()
        override fun open(path: String): InputStream = File(root, path).inputStream()
    })

    @Test fun listsBrandsFromAssets() {
        val b = catalog.brands()
        assertTrue("merek: ${b.size}", b.size >= 100)
        assertTrue(b.containsKey("Hisense") && b.containsKey("Midea") && b.containsKey("Gree"))
        assertTrue(b.getValue("Hisense").all { it.startsWith("ac-smartir/Hisense/") && it.endsWith(".json") })
    }
    @Test fun candidatesAreDedupedAndAllDecodable() {
        val paths = catalog.brands().getValue("Hisense")
        val c = catalog.candidates(paths)
        assertTrue(c.isNotEmpty() && c.size <= paths.size)
        assertEquals(c.size, c.map { it.trialCode() }.toSet().size) // tidak ada kode uji kembar
        assertNotNull(catalog.load(paths.first()))
    }
    @Test fun missingFileLoadsAsNull() { assertEquals(null, catalog.load("ac-smartir/Tidak_ada/0.json")) }
}
