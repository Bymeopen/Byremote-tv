package id.byremote.tv.protocol

import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PairingSecretTest {
    // Vektor dihitung terpisah dengan Python hashlib dari rumus protokol; modulus berbit teratas 1
    // supaya BigInteger.toByteArray() menghasilkan byte tanda yang harus dibuang.
    private val client = RsaPublic(
        BigInteger.ONE.shiftLeft(2047).or(BigInteger("1234567890abcdef1234567890abcdef1", 16)),
        BigInteger.valueOf(65537),
    )
    private val server = RsaPublic(
        BigInteger.ONE.shiftLeft(2047).or(BigInteger("fedcba0987654321fedcba0987654321f", 16)),
        BigInteger.valueOf(3),
    )
    private val expectedDigest = "23a60b3fb16fe645b82dc2badbcacb715e49f4089931f2191fd30bd199ca9088"

    @Test fun correctCodeYieldsReferenceDigest() {
        val r = assertIs<SecretResult.Accepted>(PairingSecret.evaluate("23a1b2", client, server))
        assertEquals(expectedDigest, r.secret.joinToString("") { "%02x".format(it) })
    }

    @Test fun uppercaseCodeAccepted() {
        assertIs<SecretResult.Accepted>(PairingSecret.evaluate("23A1B2", client, server))
    }

    @Test fun wrongChecksumByteIsRejectedLocally() {
        assertEquals(SecretResult.ChecksumMismatch, PairingSecret.evaluate("24a1b2", client, server))
    }

    @Test fun wrongPayloadIsRejected() {
        assertEquals(SecretResult.ChecksumMismatch, PairingSecret.evaluate("23a1b3", client, server))
    }

    @Test fun swappingClientAndServerChangesResult() {
        assertEquals(SecretResult.ChecksumMismatch, PairingSecret.evaluate("23a1b2", server, client))
    }

    @Test fun badFormatsAreRejected() {
        for (code in listOf("", "23a1b", "23a1b22", "23a1bz", "23 1b2", "٢٣a1b2")) {
            assertEquals(SecretResult.BadFormat, PairingSecret.evaluate(code, client, server), "kode '$code'")
        }
    }

    @Test fun unsignedBytesStripsSignByteAndHandlesZero() {
        assertContentEquals(byteArrayOf(0x80.toByte()), PairingSecret.unsignedBytes(BigInteger.valueOf(0x80)))
        assertContentEquals(byteArrayOf(0x01, 0x00, 0x01), PairingSecret.unsignedBytes(BigInteger.valueOf(65537)))
        assertTrue(PairingSecret.unsignedBytes(BigInteger.ZERO).isEmpty())
    }
}
