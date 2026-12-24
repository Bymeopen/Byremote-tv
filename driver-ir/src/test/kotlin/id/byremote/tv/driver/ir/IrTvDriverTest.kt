package id.byremote.tv.driver.ir

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.powerOnCommand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class IrTvDriverTest {
    @Test fun aliasSettingsDipetakanKeSettingsBukanMenu() {
        kotlin.test.assertEquals(RemoteKey.SETTINGS, IrKeyNames.keyFor("Settings"))
        kotlin.test.assertEquals(RemoteKey.MENU, IrKeyNames.keyFor("menu"))
    }

    private class FakeTx(var emitter: Boolean = true) : IrTransmitter {
        override val hasEmitter get() = emitter
        override val carrierRangesHz = listOf(30_000..60_000)
        val sent = ArrayList<IntArray>()
        override fun transmit(carrierHz: Int, durationsUs: IntArray) { sent += durationsUs }
    }

    private fun sig(name: String, proto: String, a: Long, c: Long) = IrSignal.Parsed(name, proto, a, c)

    @Test fun aliasNamesMapToLogicalKeys() {
        val expected = mapOf("Power" to RemoteKey.POWER, "Vol_up" to RemoteKey.VOL_UP, "VOL_DN" to RemoteKey.VOL_DOWN, "Volume_down" to RemoteKey.VOL_DOWN,
            "Ok" to RemoteKey.OK, "Return" to RemoteKey.BACK, "5" to RemoteKey.DIGIT_5, " mute " to RemoteKey.MUTE, "Ch_next" to RemoteKey.CHANNEL_UP)
        for ((n, k) in expected) assertEquals(k, IrKeyNames.keyFor(n), n)
        assertEquals(null, IrKeyNames.keyFor("Aspect"))
    }

    @Test fun firstSignalWinsWhenNamesRepeat() {
        val a = sig("Power", "NEC", 1, 1); val b = sig("PWR", "NEC", 2, 2)
        assertEquals(a, IrKeyNames.mapSignals(listOf(a, b))[RemoteKey.POWER])
    }

    @Test fun capabilitiesIncludePowerOnWhenPowerKnown() {
        val d = IrTvDriver(IrSender(FakeTx(), Dispatchers.Unconfined), { true }, mapOf(RemoteKey.POWER to sig("Power", "NEC", 4, 8), RemoteKey.VOL_UP to sig("v", "NEC", 4, 2)))
        assertTrue(Cap.POWER_ON in d.capabilities && Cap.POWER_OFF in d.capabilities && Cap.VOLUME in d.capabilities)
        assertTrue(Cap.TEXT !in d.capabilities)
    }

    @Test fun sendsEncodedPatternAndReportsUnsupportedForUnknownKey() = runTest {
        val tx = FakeTx()
        val d = IrTvDriver(IrSender(tx, Dispatchers.Unconfined), { true }, mapOf(RemoteKey.POWER to sig("Power", "Samsung32", 7, 2)))
        assertEquals(CommandResult.Ok, d.send(powerOnCommand()))
        assertEquals(67, tx.sent.single().size)
        assertEquals(CommandResult.Unsupported, d.send(RemoteKey.HOME.command()))
        assertEquals(1, tx.sent.size)
    }

    @Test fun rc5ToggleAlternatesBetweenPresses() = runTest {
        val tx = FakeTx()
        val d = IrTvDriver(IrSender(tx, Dispatchers.Unconfined), { true }, mapOf(RemoteKey.VOL_UP to sig("Vol_up", "RC5", 5, 16)))
        d.send(RemoteKey.VOL_UP.command()); d.send(RemoteKey.VOL_UP.command()); d.send(RemoteKey.VOL_UP.command())
        assertNotEquals(tx.sent[0].toList(), tx.sent[1].toList())
        assertEquals(tx.sent[0].toList(), tx.sent[2].toList())
    }

    @Test fun noEmitterMeansFailedHealthAndFailedSend() = runTest {
        val tx = FakeTx(emitter = false)
        val d = IrTvDriver(IrSender(tx, Dispatchers.Unconfined), { tx.emitter }, mapOf(RemoteKey.POWER to sig("Power", "NEC", 4, 8)))
        assertEquals(Health.FAILED, d.health.value)
        assertTrue(d.send(powerOnCommand()) is CommandResult.Failed)
    }

    @Test fun mostShippedFilesYieldPowerAndVolumeMappings() {
        val files = File("../ir-db/tv").walkTopDown().filter { it.extension == "ir" }.toList()
        val ok = files.count { f ->
            val m = IrKeyNames.mapSignals(FlipperIrParser.parse(f.readText()).signals)
            RemoteKey.POWER in m && RemoteKey.VOL_UP in m
        }
        assertTrue(files.isNotEmpty(), "ir-db kosong atau path salah")
        assertEquals(files.size, ok) // impor mewajibkan Power + Vol_up; pemetaan nama harus mengenali semuanya
    }

    // Regresi (review): toggle RC5 berganti walau pengiriman gagal.
    @Test fun rc5ToggleDoesNotAdvanceWhenTheSendFails() = runTest {
        val tx = FakeTx()
        val d = IrTvDriver(IrSender(tx, Dispatchers.Unconfined), { true }, mapOf(RemoteKey.VOL_UP to sig("Vol_up", "RC5", 5, 16)))
        d.send(RemoteKey.VOL_UP.command())
        tx.emitter = false
        d.send(RemoteKey.VOL_UP.command()) // gagal: tidak terkirim
        tx.emitter = true
        d.send(RemoteKey.VOL_UP.command())
        assertNotEquals(tx.sent[0].toList(), tx.sent[1].toList()) // tekanan kedua yang benar-benar terkirim memakai toggle berbeda
    }
}
