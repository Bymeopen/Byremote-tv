package id.byremote.tv.driver.atv.adb

import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdbKeyTest {
    private fun res(name: String) = AdbKeyTest::class.java.getResourceAsStream("/adb/$name")!!.readBytes()

    private fun referenceKey(): AdbKey {
        val pem = String(res("vector-key.pem")).lines().filter { !it.startsWith("-----") }.joinToString("")
        return AdbKey.fromPkcs8(Base64.getMimeDecoder().decode(pem))
    }

    // Vektor dari pustaka referensi adb-shell (Google/Apache-2.0): kunci yang sama harus menghasilkan struct publik dan tanda tangan IDENTIK.
    @Test fun publicKeyBlobMatchesTheReferenceImplementationByteForByte() {
        val expected = String(res("vector-pub.txt")).trim()
        val ours = String(referenceKey().publicKeyMessage("unknown@unknown")).trimEnd('\u0000')
        assertEquals(expected.substringBefore(' '), ours.substringBefore(' '))
        assertEquals(524, Base64.getDecoder().decode(ours.substringBefore(' ')).size)
        assertTrue(ours.endsWith(" unknown@unknown"))
    }

    @Test fun tokenSignatureMatchesTheReferenceImplementation() {
        val token = ByteArray(20) { (it + 1).toByte() }
        val expected = Base64.getDecoder().decode(String(res("vector-sig.b64")).trim())
        assertContentEquals(expected, referenceKey().signToken(token))
    }

    @Test fun generatedKeysRoundTripThroughPkcs8() {
        val k = AdbKey.generate()
        val again = AdbKey.fromPkcs8(k.pkcs8())
        val token = ByteArray(20) { 7 }
        assertContentEquals(k.signToken(token), again.signToken(token)) // PKCS#1 v1.5 deterministik
        assertContentEquals(k.publicKeyMessage(), again.publicKeyMessage())
    }

    @Test fun publicKeyHeaderFieldsAreConsistent() {
        val blob = Base64.getDecoder().decode(String(AdbKey.generate().publicKeyMessage()).substringBefore(' '))
        val bb = java.nio.ByteBuffer.wrap(blob).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        assertEquals(64, bb.int)
        val n0inv = bb.int.toLong() and 0xFFFFFFFFL
        val n0 = bb.int.toLong() and 0xFFFFFFFFL
        assertEquals(0xFFFFFFFFL and (n0 * n0inv + 1), 0L) // n0 * n0inv ≡ -1 (mod 2^32)
        assertEquals(65537, java.nio.ByteBuffer.wrap(blob, 520, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).int)
    }
}
