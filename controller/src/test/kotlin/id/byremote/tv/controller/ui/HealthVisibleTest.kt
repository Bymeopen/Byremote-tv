package id.byremote.tv.controller.ui

import id.byremote.tv.controller.ChannelType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HealthVisibleTest {
    private fun row(i: HealthItem, s: HealthStatus) = HealthRow(i, s, FixAction.NONE)
    private val all = listOf(
        row(HealthItem.WIFI, HealthStatus.OK), row(HealthItem.BLUETOOTH_ENABLED, HealthStatus.PROBLEM), row(HealthItem.MICROPHONE, HealthStatus.WARNING),
        row(HealthItem.IR_EMITTER, HealthStatus.OK), row(HealthItem.NOTIFICATIONS, HealthStatus.WARNING), row(HealthItem.HID_PROFILE, HealthStatus.OK),
    )

    @Test fun irOnlyHidesBluetoothAndMicrophoneRowsButKeepsUniversalOnes() {
        val shown = HealthChecks.visible(all, setOf(ChannelType.IR)).map { it.item }
        assertEquals(setOf(HealthItem.IR_EMITTER, HealthItem.NOTIFICATIONS), shown.toSet())
        assertFalse(HealthItem.BLUETOOTH_ENABLED in shown || HealthItem.MICROPHONE in shown)
    }

    @Test fun nullChannelsShowsEverythingAndSortsProblemsFirst() {
        val shown = HealthChecks.visible(all, null)
        assertEquals(all.size, shown.size)
        assertEquals(HealthStatus.PROBLEM, shown.first().status)
        assertEquals(shown.map { it.status.ordinal }.sortedDescending(), shown.map { it.status.ordinal })
    }

    @Test fun orderWithinAStatusGroupIsStable() {
        val warnings = HealthChecks.visible(all, null).filter { it.status == HealthStatus.WARNING }.map { it.item }
        assertEquals(listOf(HealthItem.MICROPHONE, HealthItem.NOTIFICATIONS), warnings)
    }

    @Test fun summaryCountsProblemsAndWarnings() {
        val s = HealthChecks.summarize(all)
        assertEquals(1, s.problems); assertEquals(2, s.warnings); assertFalse(s.allGood)
        assertTrue(HealthChecks.summarize(listOf(row(HealthItem.WIFI, HealthStatus.OK))).allGood)
    }

    private fun inputs(networkChecksApply: Boolean) = HealthInputs(
        wifiConnected = true, phoneIp = "192.168.1.20", tvIp = null, tvFoundByDiscovery = null, notificationsGranted = true, bluetoothPermissionGranted = true,
        microphoneGranted = true, bluetoothEnabled = true, hidProfileAvailable = true, hidRegisterConflict = false, irEmitterPresent = true,
        batteryOptimizationIgnored = true, networkChecksApply = networkChecksApply,
    )

    @Test fun peerWithoutWifiChannelHasNoWifiSubnetOrDiscoveryRows() {
        val items = HealthChecks.evaluate(inputs(networkChecksApply = false)).map { it.item }
        assertFalse(HealthItem.WIFI in items || HealthItem.SAME_SUBNET in items || HealthItem.DISCOVERY in items)
        assertTrue(HealthItem.BLUETOOTH_ENABLED in items && HealthItem.HID_PROFILE in items)
    }

    @Test fun wifiEntryKeepsNetworkRowsByDefault() {
        val items = HealthChecks.evaluate(inputs(networkChecksApply = true)).map { it.item }
        assertTrue(HealthItem.WIFI in items && HealthItem.SAME_SUBNET in items && HealthItem.DISCOVERY in items)
    }
}
