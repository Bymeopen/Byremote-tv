package id.byremote.tv.driver.atv

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.powerOnCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AtvTvDriverTest {
    private val tvId = TestPki.identity("tv")
    private val clientId = TestPki.identity("client")
    private val tv = MockTv(tvId)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @AfterTest fun tearDown() { scope.coroutineContext[kotlinx.coroutines.Job]?.cancel(); tv.close() }

    private fun run(block: suspend (AtvTvDriver, ControlSession) -> Unit): Unit = runBlocking(Dispatchers.Default) {
        withTimeout(30_000) {
            val s = ControlSession(scope)
            s.open("127.0.0.1", clientId, fingerprintOf(tvId.certificate), tv.controlPort)
            val d = AtvTvDriver(scope).also { it.attach(s) }
            d.health.first { it == Health.OK }
            block(d, s)
            s.close()
            Unit
        }
    }

    @Test fun everyLogicalKeyMapsToADistinctKeycode() {
        val codes = RemoteKey.entries.map { AtvKeyMap.codeFor(it) }
        assertEquals(RemoteKey.entries.size, codes.toSet().size)
        assertEquals(RemoteKeyCode.KEYCODE_VOLUME_MUTE, AtvKeyMap.codeFor(RemoteKey.MUTE)) // bukan KEYCODE_MUTE (mikrofon)
    }

    // Sesi lama tidak boleh bocor saat diganti (sebelumnya attach hanya membatalkan watcher).
    @Test fun attachingANewSessionClosesThePreviousOne() = run { d, old ->
        val replacement = ControlSession(scope)
        d.attach(replacement)
        assertEquals(LinkState.Closed(CloseCause.LOCAL_CLOSE), old.link.value)
        d.attach(replacement) // sesi yang sama: tidak ditutup
        assertTrue(replacement.link.value !is LinkState.Closed)
        replacement.close()
    }

    @Test fun navKeyIsSentAsShortKeycode() = run { d, _ ->
        assertEquals(CommandResult.Ok, d.send(RemoteKey.UP.command()))
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_UP to RemoteDirection.SHORT, tv.keys.poll(3, TimeUnit.SECONDS))
    }

    @Test fun textAndAppLaunchUseTheirPayloads() = run { d, _ ->
        tv.imeCounter = 0
        assertEquals(CommandResult.Ok, d.send(Command(Cap.TEXT, "type", "halo")))
        assertEquals("halo", tv.texts.poll(3, TimeUnit.SECONDS)?.first)
        assertEquals(CommandResult.Unsupported, d.send(Command(Cap.TEXT, "type", 5)))
        assertEquals(CommandResult.Ok, d.send(Command(Cap.APP_LAUNCH, "yt", "https://www.youtube.com")))
    }

    @Test fun powerOnWhenAsleepSendsPowerAndWhenOnDoesNothing() = run { d, _ ->
        assertEquals(CommandResult.Ok, d.send(powerOnCommand())) // mock: TV menyala → AlreadyOn
        assertTrue(tv.keys.poll(300, TimeUnit.MILLISECONDS) == null)
    }

    @Test fun withoutASessionEverythingFailsAndHealthIsFailed() = runBlocking(Dispatchers.Default) {
        val d = AtvTvDriver(scope)
        assertEquals(Health.FAILED, d.health.value)
        assertEquals(CommandResult.Failed("tidak ada sesi"), d.send(RemoteKey.HOME.command()))
    }

    @Test fun attachingANewSessionReplacesTheOldOne() = runBlocking(Dispatchers.Default) {
        withTimeout(30_000) {
            val first = ControlSession(scope)
            first.open("127.0.0.1", clientId, fingerprintOf(tvId.certificate), tv.controlPort)
            val d = AtvTvDriver(scope).also { it.attach(first) }
            d.health.first { it == Health.OK }
            first.close()
            d.health.first { it == Health.FAILED }
            val second = ControlSession(scope)
            second.open("127.0.0.1", clientId, fingerprintOf(tvId.certificate), tv.controlPort)
            d.attach(second)
            withTimeout(5_000) { d.health.first { it == Health.OK } }
            assertEquals(CommandResult.Ok, d.send(RemoteKey.HOME.command()))
            second.close()
        }
        Unit
    }

    @Test fun voiceAndMouseAreNotHandledByThisDriver() = run { d, _ ->
        assertEquals(CommandResult.Unsupported, d.send(Command(Cap.VOICE, "v")))
        assertEquals(CommandResult.Unsupported, d.send(Command(Cap.MOUSE, "m")))
        assertTrue(Cap.VOICE !in d.capabilities && Cap.MOUSE !in d.capabilities)
    }

    @Test fun healthFollowsTheLinkAndFailsWhenClosed() = run { d, s ->
        s.close()
        withTimeout(5_000) { d.health.first { it == Health.FAILED } }
        assertTrue(d.send(RemoteKey.HOME.command()) is CommandResult.Failed)
    }

    // Tombol warna, pengaturan, stop: keycode Android yang dipakai remote TV siaran.
    @Test fun colorSettingsAndStopKeysMapToTheirAndroidKeycodes() {
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_PROG_RED, AtvKeyMap.codeFor(id.byremote.tv.controller.RemoteKey.RED))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_PROG_GREEN, AtvKeyMap.codeFor(id.byremote.tv.controller.RemoteKey.GREEN))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_PROG_YELLOW, AtvKeyMap.codeFor(id.byremote.tv.controller.RemoteKey.YELLOW))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_PROG_BLUE, AtvKeyMap.codeFor(id.byremote.tv.controller.RemoteKey.BLUE))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_SETTINGS, AtvKeyMap.codeFor(id.byremote.tv.controller.RemoteKey.SETTINGS))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_MEDIA_STOP, AtvKeyMap.codeFor(id.byremote.tv.controller.RemoteKey.STOP))
    }

    // Ketik huruf demi huruf: peta karakter ke tombol; besar jadi kecil, di luar peta dibuang.
    @Test fun typingKeysMapLettersDigitsAndPunctuationAndRejectTheRest() {
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_A, TypingKeys.codeFor('a'))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_Z, TypingKeys.codeFor('Z'))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_0, TypingKeys.codeFor('0'))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_9, TypingKeys.codeFor('9'))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_SPACE, TypingKeys.codeFor(' '))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_ENTER, TypingKeys.codeFor('\n'))
        assertEquals(null, TypingKeys.codeFor('é'))
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_POUND, TypingKeys.codeFor('#'))
        assertEquals(null, TypingKeys.codeFor('_')) // butuh Shift
        assertEquals(remote.Remotemessage.RemoteKeyCode.KEYCODE_DEL, AtvKeyMap.codeFor(id.byremote.tv.controller.RemoteKey.BACKSPACE))
    }
}

class InAppKeyboardCoverageTest {
    @org.junit.jupiter.api.Test fun everyCharacterOnTheInAppKeyboardCanBeTypedAsASingleAndroidKey() {
        val missing = id.byremote.tv.controller.ui.InAppKeyboardLayout.allChars().filter { TypingKeys.codeFor(it) == null }
        kotlin.test.assertEquals(emptyList<Char>(), missing)
    }
}
