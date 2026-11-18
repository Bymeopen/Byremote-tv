package id.byremote.tv.driver.ir

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.controller.RemoteKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IrDiagLoggingTest {
    private class Tx(override val hasEmitter: Boolean = true) : IrTransmitter {
        override val carrierRangesHz = listOf(30_000..60_000)
        override fun transmit(carrierHz: Int, durationsUs: IntArray) = Unit
    }

    private val pattern = IrPattern(38_000, intArrayOf(9123, 4567, 561))
    private fun log() = DiagLog().apply { minLevel = LogLevel.DEBUG }

    @Test fun sendLogsCarrierSizeAndResultButNotTheWaveform() = runTest {
        val l = log()
        IrSender(Tx(), Dispatchers.Unconfined, log = l).send(pattern)
        val line = l.lines().single()
        assertTrue(line.contains("ir_send") && line.contains("result=Sent") && line.contains("carrier_hz=38000") && line.contains("pulses=3") && line.contains(" DEBUG "), line)
        assertFalse(l.export().contains("9123") || l.export().contains("4567")) // pola gelombang tidak dicatat
    }

    @Test fun failuresAreWarnings() = runTest {
        val l = log()
        IrSender(Tx(hasEmitter = false), Dispatchers.Unconfined, log = l).send(pattern)
        IrSender(Tx(), Dispatchers.Unconfined, log = l).send(IrPattern(38_000, intArrayOf(1_000_000, 1_000_000)))
        assertEquals(listOf("result=NoEmitter", "result=TooLong"), l.lines().map { Regex("""result=\w+""").find(it)!!.value })
        assertTrue(l.lines().all { it.contains(" WARN ") })
    }

    @Test fun driverReadyAndUnsupportedReasonsAreLoggedAndDigitButtonsAreMasked() = runTest {
        val l = log()
        val codes = mapOf(RemoteKey.POWER to IrSignal.Parsed("Power", "NEC", 4, 8), RemoteKey.DIGIT_5 to IrSignal.Parsed("5", "Kaseikyo", 1, 2))
        val d = IrTvDriver(IrSender(Tx(), Dispatchers.Unconfined, log = l), { true }, codes, l)
        assertTrue(l.lines().first().let { it.contains("ir_driver_ready") && it.contains("signals=2") && it.contains("emitter=true") }, l.lines().first())
        assertEquals(CommandResult.Unsupported, d.send(Command(Cap.NAV, "x", RemoteKey.HOME))) // tidak ada kodenya
        assertEquals(CommandResult.Unsupported, d.send(Command(Cap.NAV, "x", RemoteKey.DIGIT_5))) // protokol belum didukung encoder
        val unsupported = l.lines().filter { it.contains("ir_cmd_unsupported") }
        assertTrue(unsupported[0].contains("reason=no_code") && unsupported[0].contains("button=HOME"), l.export())
        assertTrue(unsupported[1].contains("reason=encode_Unsupported") && unsupported[1].contains("button=DIGIT") && unsupported[1].contains("protocol=Kaseikyo"), unsupported[1])
        assertFalse(l.export().contains("DIGIT_5"))
    }

    @Test fun senderFailureIsLoggedByTheDriverWithTheButtonName() = runTest {
        val l = log()
        val d = IrTvDriver(IrSender(Tx(hasEmitter = false), Dispatchers.Unconfined, log = l), { false }, mapOf(RemoteKey.POWER to IrSignal.Parsed("Power", "NEC", 4, 8)), l)
        assertTrue(d.send(Command(Cap.POWER_OFF, "p", RemoteKey.POWER)) is CommandResult.Failed)
        assertTrue(l.lines().any { it.contains("ir_cmd_failed") && it.contains("result=NoEmitter") && it.contains("button=POWER") })
    }
}
