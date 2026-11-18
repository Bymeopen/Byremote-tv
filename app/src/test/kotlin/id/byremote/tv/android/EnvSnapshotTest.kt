package id.byremote.tv.android

import androidx.test.core.app.ApplicationProvider
import id.byremote.tv.controller.DiagLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EnvSnapshotTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun snapshotCoversAllGroupsAndNeverThrows() {
        val g = EnvSnapshot.groups(ctx)
        assertEquals(listOf("device", "screen", "power", "features", "radio", "network"), g.keys.toList())
        assertTrue(g.values.all { it.isNotEmpty() })
        assertEquals("34", g.getValue("device")["sdk"])
    }

    @Test fun noFieldNameOrValueCanLeakAddressesOrIdentifiers() {
        val ipv4 = Regex("""\b\d{1,3}(\.\d{1,3}){3}\b"""); val mac = Regex("""(?i)\b([0-9a-f]{2}:){5}[0-9a-f]{2}\b""")
        for ((group, fields) in EnvSnapshot.groups(ctx)) for ((k, v) in fields) {
            assertFalse("nama field akan disamarkan DiagLog: $group.$k", DiagLog.isSensitiveName(k))
            assertFalse("nilai mirip IPv4: $group.$k=$v", ipv4.containsMatchIn(v))
            assertFalse("nilai mirip MAC: $group.$k=$v", mac.containsMatchIn(v))
            assertFalse("field pengenal: $k", listOf("ssid", "serial", "address", "imei", "android_id").any { k.contains(it, true) })
        }
    }
}
