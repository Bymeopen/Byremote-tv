package id.byremote.tv

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.Health
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DemoTvTest {
    private val log = DiagLog().also { it.minLevel = id.byremote.tv.controller.LogLevel.DEBUG }
    private val demo = DemoTv(log)

    @Test fun everyChannelStartsHealthyAndAnswersOk() = runTest {
        for ((type, driver) in demo.drivers) {
            assertEquals(type, driver.channel); assertEquals(Health.OK, driver.health.value)
            assertEquals(CommandResult.Ok, driver.send(Command(Cap.NAV, "up")))
        }
    }

    @Test fun irHasNoTextAndV2HasNoMouseSoTheUiReasonsAreExercised() {
        assertFalse(Cap.TEXT in demo.drivers.getValue(ChannelType.IR).capabilities)
        assertFalse(Cap.MOUSE in demo.drivers.getValue(ChannelType.REMOTE_V2).capabilities)
        assertTrue(Cap.MOUSE in demo.drivers.getValue(ChannelType.BT_HID).capabilities)
    }

    @Test fun switchingAChannelOffFailsItsSendsAndReportsFailedHealth() = runTest {
        demo.setChannelUp(ChannelType.IR, false)
        val ir = demo.drivers.getValue(ChannelType.IR)
        assertEquals(Health.FAILED, ir.health.value); assertEquals(false, demo.channelsUp.value[ChannelType.IR])
        assertTrue(ir.send(Command(Cap.VOLUME, "up")) is CommandResult.Failed)
        demo.setChannelUp(ChannelType.IR, true)
        assertEquals(CommandResult.Ok, ir.send(Command(Cap.VOLUME, "up")))
    }

    @Test fun failSendsFailsEveryChannelAndLogsOnlyCapabilityNeverPayload() = runTest {
        demo.failSends.value = true
        val secret = Command(Cap.TEXT, "type", "rahasia-123")
        assertTrue(demo.drivers.getValue(ChannelType.REMOTE_V2).send(secret) is CommandResult.Failed)
        val text = log.export()
        assertTrue("demo_send" in text); assertFalse("rahasia" in text)
    }
}
