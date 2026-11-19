package id.byremote.tv.controller

import kotlin.test.Test
import kotlin.test.assertEquals

class EnvDedupTest {
    private fun snap(uptime: String = "1", transport: String = "WIFI", mem: String = "5000") = mapOf(
        "device" to mapOf("sdk" to "37", "uptime_ms" to uptime),
        "power" to mapOf("power_save" to "true", "mem_avail_mb" to mem),
        "network" to mapOf("net_transports" to transport, "wifi_rssi_bucket" to "2"),
    )

    @Test fun firstCallReportsEveryGroup() = assertEquals(setOf("device", "power", "network"), EnvDedup().changedGroups(snap()))

    @Test fun onlyVolatileFieldsChangingReportsNothing() {
        val d = EnvDedup(); d.changedGroups(snap())
        assertEquals(emptySet(), d.changedGroups(snap(uptime = "999", mem = "123")))
    }

    @Test fun aStableFieldChangeReportsOnlyItsGroup() {
        val d = EnvDedup(); d.changedGroups(snap())
        assertEquals(setOf("network"), d.changedGroups(snap(transport = "CELLULAR")))
        assertEquals(emptySet(), d.changedGroups(snap(transport = "CELLULAR"))) // keadaan terbaru diingat
    }
}
