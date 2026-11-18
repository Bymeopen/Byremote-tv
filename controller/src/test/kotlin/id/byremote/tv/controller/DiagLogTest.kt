package id.byremote.tv.controller

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiagLogTest {
    private fun log(max: Int = DiagLog.DEFAULT_MAX_BYTES) = DiagLog(max) { 1L }

    // FR-SEC-001: kunci, token, kode pairing, teks ketikan, audio tidak pernah masuk log.
    @Test fun sensitiveFieldsAreRedactedWhateverTheValue() {
        val l = log()
        val rnd = Random(7)
        val secrets = (1..200).map { (1..24).map { rnd.nextInt(33, 126).toChar() }.joinToString("") }
        val names = listOf("client_key", "access_token", "pairing_code", "typed_text", "audio_samples", "pcm", "cert_fingerprint", "pin", "secret", "wifi_password", "ime_payload")
        secrets.forEachIndexed { i, s -> l.log("evt", mapOf(names[i % names.size] to s)) }
        val out = l.export()
        for (s in secrets) assertFalse(out.contains(s), "rahasia bocor: $s")
        assertEquals(secrets.size, Regex("\\[REDACTED]").findAll(out).count())
    }

    @Test fun ipAndMacAreMasked() {
        val l = log()
        l.log("connect 192.168.1.23 mac AA:BB:CC:DD:EE:FF", mapOf("host" to "10.0.0.7", "mac" to "aa-bb-cc-dd-ee-ff"))
        val out = l.export()
        assertTrue(out.contains("192.168.1.x"))
        assertTrue(out.contains("host=10.0.0.x"))
        assertTrue(out.contains("AA:BB:CC:xx:xx:xx"))
        assertTrue(out.contains("mac=aa-bb-cc:xx:xx:xx"))
        for (raw in listOf("192.168.1.23", "10.0.0.7", "DD:EE:FF", "dd-ee-ff")) assertFalse(out.contains(raw), raw)
    }

    // Regresi: IPv6 (mis. dari NSD) tidak disamarkan.
    @Test fun ipv6AddressesAreMaskedAndMacIsNotMistakenForIpv6() {
        val l = log()
        l.log("host fe80::1ff:fe23:4567:890a and 2001:db8:85a3:0:0:8a2e:370:7334 mac AA:BB:CC:DD:EE:FF", mapOf("h" to "::1"))
        val out = l.export()
        for (raw in listOf("fe80", "4567", "2001:db8", "8a2e", "::1")) assertFalse(out.contains(raw), raw)
        assertTrue(out.contains("AA:BB:CC:xx:xx:xx"))
        assertTrue(out.contains("ipv6:x"))
    }

    @Test fun longHexBlobsAreHiddenButShortHexSurvives() {
        val l = log()
        l.log("seen", mapOf("note" to "ab".repeat(32) + " code-ish 1A2B3C"))
        val out = l.export()
        assertFalse(out.contains("ab".repeat(32)))
        assertTrue(out.contains("1A2B3C")) // 6 hex bukan pola kunci; mengandalkan penamaan field untuk kode pairing
    }

    @Test fun usefulDiagnosticsRemain() {
        val l = log()
        l.log("state", mapOf("driver" to "BT_HID", "from" to "CONNECTING", "to" to "REGISTERED", "durationMs" to 15000, "model" to "Mock TV"))
        val out = l.export()
        for (v in listOf("BT_HID", "CONNECTING", "REGISTERED", "15000", "Mock TV")) assertTrue(out.contains(v), v)
    }

    @Test fun ringBufferNeverExceedsLimitAndKeepsNewest() {
        val l = log(max = 500)
        repeat(200) { l.log("event-$it", mapOf("n" to it)) }
        assertTrue(l.sizeBytes() <= 500, "ukuran ${l.sizeBytes()}")
        val out = l.export()
        assertTrue(out.contains("event-199"))
        assertFalse(out.contains("event-0 "))
    }

    @Test fun clearEmptiesTheBuffer() {
        val l = log()
        l.log("x")
        l.clear()
        assertEquals("", l.export())
        assertEquals(0, l.sizeBytes())
    }

    @Test fun defaultLimitIsFiveMegabytes() = assertEquals(5 * 1024 * 1024, DiagLog.DEFAULT_MAX_BYTES)
}
