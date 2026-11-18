package id.byremote.tv.controller

import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

class ControlAvailabilityTest {
    private val all = Cap.entries.toSet()
    private fun v2(h: Health = Health.OK, on: Boolean = true) = ChannelStatus(ChannelType.REMOTE_V2, all - Cap.MOUSE - Cap.VOICE, RemoteKey.entries.toSet(), h, on)
    private fun hid(h: Health = Health.OK) = ChannelStatus(
        ChannelType.BT_HID, setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF, Cap.TEXT, Cap.MOUSE),
        RemoteKey.entries.filter { it !in setOf(RemoteKey.CHANNEL_UP, RemoteKey.CHANNEL_DOWN, RemoteKey.REWIND, RemoteKey.FAST_FORWARD, RemoteKey.GUIDE, RemoteKey.INPUT, RemoteKey.INFO) }.toSet(), h, true,
    )
    private fun ir(keys: Set<RemoteKey> = setOf(RemoteKey.POWER, RemoteKey.VOL_UP, RemoteKey.VOL_DOWN), h: Health = Health.OK) =
        ChannelStatus(ChannelType.IR, keys.map { it.cap }.toSet() + (if (RemoteKey.POWER in keys) setOf(Cap.POWER_ON) else emptySet()), keys, h, true)

    private fun enabled(t: ChannelType) = Availability.Enabled(t)
    private fun disabled(r: DisabledReason) = Availability.Disabled(r)

    @Test fun prefersRemoteV2ThenHidThenIrByPriority() {
        assertEquals(enabled(ChannelType.REMOTE_V2), ControlAvailability.resolve(RemoteKey.VOL_UP, listOf(v2(), hid(), ir())))
        assertEquals(enabled(ChannelType.BT_HID), ControlAvailability.resolve(RemoteKey.VOL_UP, listOf(v2(Health.FAILED), hid(), ir())))
        assertEquals(enabled(ChannelType.IR), ControlAvailability.resolve(RemoteKey.VOL_UP, listOf(v2(Health.FAILED), hid(Health.FAILED), ir())))
    }

    @Test fun degradedChannelsStillCount() {
        assertEquals(enabled(ChannelType.REMOTE_V2), ControlAvailability.resolve(RemoteKey.HOME, listOf(v2(Health.DEGRADED))))
    }

    @Test fun nothingConnectedMeansNotConnected() {
        for (k in listOf(RemoteKey.VOL_UP, RemoteKey.UP, RemoteKey.POWER)) {
            assertEquals(disabled(DisabledReason.NOT_CONNECTED), ControlAvailability.resolve(k, listOf(v2(Health.FAILED), hid(Health.FAILED), ir(h = Health.FAILED))))
        }
        assertEquals(disabled(DisabledReason.NOT_CONNECTED), ControlAvailability.resolve(RemoteKey.UP, emptyList()))
    }

    @Test fun killSwitchedChannelIsIgnored() {
        assertEquals(enabled(ChannelType.BT_HID), ControlAvailability.resolve(RemoteKey.VOL_UP, listOf(v2(on = false), hid())))
        assertEquals(disabled(DisabledReason.NOT_CONNECTED), ControlAvailability.resolve(RemoteKey.VOL_UP, listOf(v2(on = false))))
    }

    @Test fun channelKeysNeedNetworkOrIrNotBluetooth() {
        assertEquals(disabled(DisabledReason.KEY_UNAVAILABLE), ControlAvailability.resolve(RemoteKey.CHANNEL_UP, listOf(hid())))
        assertEquals(enabled(ChannelType.REMOTE_V2), ControlAvailability.resolve(RemoteKey.CHANNEL_UP, listOf(v2(), hid())))
        assertEquals(disabled(DisabledReason.KEY_UNAVAILABLE), ControlAvailability.resolve(RemoteKey.GUIDE, listOf(hid())))
    }

    @Test fun irConnectedWithoutTheCodeReportsMissingCode() {
        assertEquals(disabled(DisabledReason.IR_CODE_MISSING), ControlAvailability.resolve(RemoteKey.HOME, listOf(ir())))
        assertEquals(enabled(ChannelType.IR), ControlAvailability.resolve(RemoteKey.VOL_UP, listOf(ir())))
    }

    @Test fun textNeedsV2OrHidAndExplainsIr() {
        assertEquals(disabled(DisabledReason.TEXT_NOT_ON_IR), ControlAvailability.resolve(Cap.TEXT, null, listOf(ir())))
        assertEquals(enabled(ChannelType.BT_HID), ControlAvailability.resolve(Cap.TEXT, null, listOf(hid(), ir())))
        assertEquals(enabled(ChannelType.REMOTE_V2), ControlAvailability.resolve(Cap.TEXT, null, listOf(v2(), hid())))
    }

    @Test fun appsAndVoiceNeedWifiMouseNeedsBluetooth() {
        assertEquals(disabled(DisabledReason.NEEDS_WIFI), ControlAvailability.resolve(Cap.APP_LAUNCH, null, listOf(hid(), ir())))
        assertEquals(enabled(ChannelType.REMOTE_V2), ControlAvailability.resolve(Cap.APP_LAUNCH, null, listOf(v2(), hid())))
        assertEquals(disabled(DisabledReason.NEEDS_BLUETOOTH), ControlAvailability.resolve(Cap.MOUSE, null, listOf(v2(), ir())))
        assertEquals(enabled(ChannelType.BT_HID), ControlAvailability.resolve(Cap.MOUSE, null, listOf(v2(), hid())))
    }

    @Test fun powerOnOnlyViaV2OrIr() {
        assertEquals(disabled(DisabledReason.POWER_ON_UNAVAILABLE), ControlAvailability.resolve(Cap.POWER_ON, RemoteKey.POWER, listOf(hid())))
        assertEquals(enabled(ChannelType.IR), ControlAvailability.resolve(Cap.POWER_ON, RemoteKey.POWER, listOf(hid(), ir())))
        assertEquals(enabled(ChannelType.REMOTE_V2), ControlAvailability.resolve(Cap.POWER_ON, RemoteKey.POWER, listOf(v2(), ir())))
    }

    // "Terputus" bagi pengguna: saluran yang mendukung ada tetapi tidak terhubung, bukan "tidak didukung".
    @Test fun supportingButDisconnectedChannelIsReportedAsNotConnected() {
        assertEquals(disabled(DisabledReason.NOT_CONNECTED), ControlAvailability.resolve(Cap.APP_LAUNCH, null, listOf(v2(Health.FAILED), hid())))
        assertEquals(disabled(DisabledReason.NOT_CONNECTED), ControlAvailability.resolve(RemoteKey.CHANNEL_UP, listOf(v2(Health.FAILED), hid())))
    }

    @Test fun controllerExposesStatusesFromDrivers() {
        class D(override val channel: ChannelType, override val capabilities: Set<Cap>, override val supportedKeys: Set<RemoteKey>?) : TvDriver {
            override val health = MutableStateFlow(Health.OK)
            override suspend fun send(command: Command) = CommandResult.Ok
        }
        val c = RemoteController(listOf(D(ChannelType.IR, setOf(Cap.NAV), setOf(RemoteKey.UP))), DiagLog(), { DriverFlags.STABLE.withChannel(ChannelType.IR, false) }, clock = { 0 })
        val s = c.statuses().single()
        assertEquals(ChannelStatus(ChannelType.IR, setOf(Cap.NAV), setOf(RemoteKey.UP), Health.OK, enabled = false), s)
        assertEquals(false, s.connected)
    }

    @Test fun everyRemoteKeyResolvesToSomethingWhenAllChannelsAreUp() {
        val up = listOf(v2(), hid(), ir(RemoteKey.entries.toSet()))
        for (k in RemoteKey.entries) assertEquals(true, ControlAvailability.resolve(k, up) is Availability.Enabled, "$k")
    }
}
