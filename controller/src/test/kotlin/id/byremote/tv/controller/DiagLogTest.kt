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
        l.log("connect", mapOf("note" to "192.168.1.23 mac AA:BB:CC:DD:EE:FF", "host" to "10.0.0.7", "mac" to "aa-bb-cc-dd-ee-ff"))
        val out = l.export()
        assertTrue(out.contains("192.168.1.x"))
        assertTrue(out.contains("host=10.0.0.x"))
        assertTrue(out.contains("AA:BB:CC:xx:xx:xx"))
        assertTrue(out.contains("mac=aa:bb:cc:xx:xx:xx")) // satu bentuk keluaran: pemisah selalu titik dua
        for (raw in listOf("192.168.1.23", "10.0.0.7", "DD:EE:FF", "dd-ee-ff")) assertFalse(out.contains(raw), raw)
    }

    @Test fun addressMaskKeepsOnlyOuiAndCoversPartialForms() {
        assertEquals("AA:BB:CC:xx:xx:xx", DiagLog.maskAddress("AA:BB:CC:DD:EE:FF"))
        assertEquals("aa:bb:cc:xx:xx:xx", DiagLog.maskAddress("aa-bb-cc-dd-ee-ff"))
        // bentuk lama "..:" + 4 oktet terakhir tidak boleh meloloskan oktet unik
        assertEquals("..:xx:xx:xx", DiagLog.maskAddress("..:7B:0A:11:22"))
        assertEquals("xx:xx:xx", DiagLog.maskAddress("0A:11:22:33:44"))
        assertEquals("dua AA:BB:CC:xx:xx:xx dan 11:22:33:xx:xx:xx", DiagLog.maskAddress("dua AA:BB:CC:DD:EE:FF dan 11:22:33:44:55:66"))
        assertEquals("ipv6:x", DiagLog.mask("fe80::1a:2b:3c:4d")) // IPv6 tidak salah dikira alamat Bluetooth
    }

    @Test fun logNeverContainsFullOrUniqueAddressOctets() {
        val l = log()
        l.log("ble_conn", mapOf("addr" to "AA:BB:CC:DD:EE:FF", "legacy" to "..:CC:DD:EE:FF", "peer" to "11-22-33-44-55-66"))
        val out = l.export()
        for (raw in listOf("DD:EE:FF", "CC:DD", "44:55:66", "44-55-66", "DD:EE")) assertFalse(out.contains(raw), raw)
        assertTrue(out.contains("addr=AA:BB:CC:xx:xx:xx"))
        assertTrue(out.contains("peer=11:22:33:xx:xx:xx"))
    }

    // Regresi: IPv6 (mis. dari NSD) tidak disamarkan.
    @Test fun ipv6AddressesAreMaskedAndMacIsNotMistakenForIpv6() {
        val l = log()
        l.log("host", mapOf("a" to "fe80::1ff:fe23:4567:890a and 2001:db8:85a3:0:0:8a2e:370:7334 mac AA:BB:CC:DD:EE:FF", "h" to "::1"))
        val out = l.export()
        for (raw in listOf("fe80", "4567", "2001:db8", "8a2e", "::1")) assertFalse(out.contains(raw), raw)
        assertTrue(out.contains("AA:BB:CC:xx:xx:xx"))
        assertTrue(out.contains("ipv6:x"))
    }

    @Test fun longHexBlobsAndPairingLikeTokensInStringsAreMasked() {
        val l = log()
        l.log("seen", mapOf("note" to "ab".repeat(32) + " kode 1A2B3C dan 123456", "ok" to "CONNECTING"))
        val out = l.export()
        for (raw in listOf("ab".repeat(32), "1A2B3C", "123456")) assertFalse(out.contains(raw), raw)
        assertTrue(out.contains("CONNECTING"))
    }

    // Regresi (review SEC-001): teks bebas pada nama peristiwa tidak boleh lolos; objek tidak di-toString.
    @Test fun freeTextEventNamesAndArbitraryObjectsNeverLeak() {
        val l = log()
        l.log("user typed: rahasia123 code=1A2B3C")
        class Secret { override fun toString() = "toString-rahasia" }
        l.log("evt", mapOf("obj" to Secret(), "n" to 5, "b" to true, "e" to Health.OK, "nul" to null))
        val out = l.export()
        for (raw in listOf("rahasia123", "1A2B3C", "toString-rahasia", "user typed")) assertFalse(out.contains(raw), raw)
        assertTrue(out.contains("invalid_event"))
        assertTrue(out.contains("obj=Secret") && out.contains("n=5") && out.contains("b=true") && out.contains("e=OK") && out.contains("nul=null"))
    }

    @Test fun fieldNameVariantsAreRedactedAndNamesAreSanitized() {
        val l = log()
        l.log("evt", mapOf("Client_Key" to "x1", "typedText" to "x2", "token2" to "x3", "a b\nc=d" to "ok"))
        val out = l.export()
        for (raw in listOf("x1", "x2", "x3")) assertFalse(out.contains(raw), raw)
        assertTrue(out.contains("abcd=ok"))
    }

    @Test fun valuesAreTruncated() {
        val l = log()
        l.log("evt", mapOf("v" to "z".repeat(500)))
        assertTrue(l.export().length < 150)
    }

    @Test fun usefulDiagnosticsRemain() {
        val l = log()
        l.log("state", mapOf("driver" to "BT_HID", "from" to "CONNECTING", "to" to "REGISTERED", "durationMs" to 15000, "model" to "Mock TV"))
        val out = l.export()
        for (v in listOf("BT_HID", "CONNECTING", "REGISTERED", "15000", "Mock TV")) assertTrue(out.contains(v), v)
    }

    @Test fun ringBufferNeverExceedsLimitAndKeepsNewest() {
        val l = log(max = 500)
        repeat(200) { l.log("event", mapOf("n" to it)) }
        assertTrue(l.sizeBytes() <= 500, "ukuran ${l.sizeBytes()}")
        val out = l.export()
        assertTrue(out.contains("n=199"))
        assertFalse(out.contains("n=0\n") || out.startsWith("1 event n=0"))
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

/** FR-SEC-001 sebagai properti: rahasia acak dalam berbagai bentuk tidak boleh muncul di keluaran log, apa pun levelnya. */
class DiagLogLeakPropertyTest {
    private val rnd = java.util.Random(20_261_118)
    private fun hex(n: Int) = (1..n).map { "0123456789ABCDEF"[rnd.nextInt(16)] }.joinToString("")
    private fun ip() = "${rnd.nextInt(223) + 1}.${rnd.nextInt(256)}.${rnd.nextInt(256)}.${rnd.nextInt(254) + 1}"
    private fun mac() = (1..6).joinToString(":") { hex(2) }
    private fun ipv6() = (1..8).joinToString(":") { hex(4).lowercase() }

    @Test fun randomSecretsInAnyFieldOrValueNeverReachTheExport() {
        val log = DiagLog(maxBytes = 5 * 1024 * 1024).apply { minLevel = LogLevel.DEBUG }
        val secrets = ArrayList<String>()
        val sensitiveNames = listOf("key", "api_key", "authToken", "pairing_code", "pin", "secretValue", "password", "typedText", "audio", "samples", "certDer", "fingerprint", "pcm", "payload")
        repeat(300) { i ->
            val level = LogLevel.entries[i % LogLevel.entries.size]
            val ip = ip(); val mac = mac(); val v6 = ipv6(); val code = hex(6); val fp = hex(64); val free = "kata-${hex(10)}"
            // Bentuk 1: nama field sensitif, nilai apa pun (termasuk teks bebas).
            val sensitive = sensitiveNames[i % sensitiveNames.size]
            log.log("evt_a", mapOf(sensitive to free, "ip" to "tv di $ip port 6466", "mac" to "perangkat $mac", "v6" to "alamat $v6 ok"), level)
            // Bentuk 2: rahasia tertanam di nilai string bernama biasa.
            log.log("evt_b", mapOf("note" to "kode $code lalu sidik $fp selesai", "other" to "x$ip,$mac;$v6"), level)
            secrets += listOf(free, ip, mac, v6, code, fp)
        }
        val out = log.export()
        val leaks = secrets.filter { out.contains(it, ignoreCase = true) }
        assertTrue(leaks.isEmpty(), "bocor: ${leaks.take(5)}")
        assertTrue(out.lines().size >= 600) // log memang terisi; bukan lolos karena kosong
    }

    @Test fun nonStringValuesAndObjectsNeverExposeTheirContents() {
        val log = DiagLog()
        class Secret { override fun toString() = "RAHASIA-TOSTRING" }
        log.log("evt_c", mapOf("obj" to Secret(), "list" to listOf("RAHASIA-LIST"), "n" to 7, "flag" to true, "e" to LogLevel.WARN))
        val out = log.export()
        assertFalse(out.contains("RAHASIA")); assertTrue(out.contains("n=7") && out.contains("flag=true") && out.contains("e=WARN"))
    }

    // Regresi: batas kata (\b) membuat alamat yang menempel pada huruf lolos.
    @Test fun secretsGluedToLettersOrUnderscoresAreStillMasked() {
        val log = DiagLog()
        log.log("evt_d", mapOf(
            "a" to "tv192.168.1.77ok", "b" to "perangkatAA:BB:CC:DD:EE:FF", "c" to "code_ABC123_end", "d" to "sidik" + "F".repeat(64),
            "e" to "ip2001:0db8:0000:0000:0000:ff00:0042:8329x", "f" to "x192.168.1.77", "g" to "pair-ABC123.",
        ))
        val out = log.export()
        for (leak in listOf("192.168.1.77", "DD:EE:FF", "ABC123", "F".repeat(33), "ff00:0042:8329")) assertFalse(out.contains(leak), leak)
        assertTrue(out.contains("192.168.1.x"))
    }
}
