package id.byremote.tv.protocol

import remote.Remotemessage.RemoteAppInfo
import remote.Remotemessage.RemoteConfigure
import remote.Remotemessage.RemoteDeviceInfo
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteImeBatchEdit
import remote.Remotemessage.RemoteImeKeyInject
import remote.Remotemessage.RemoteImeShowRequest
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemotePingRequest
import remote.Remotemessage.RemoteSetActive
import remote.Remotemessage.RemoteSetVolumeLevel
import remote.Remotemessage.RemoteStart
import remote.Remotemessage.RemoteTextFieldStatus
import remote.Remotemessage.RemoteVoiceBegin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RemoteEngineTest {
    private val all = RemoteFeature.PING or RemoteFeature.KEY or RemoteFeature.IME or RemoteFeature.VOICE or
        RemoteFeature.POWER or RemoteFeature.VOLUME or RemoteFeature.APP_LINK

    private fun inject(appCounter: Int, fieldCounter: Int, pkg: String = "com.app") =
        RemoteMessage.newBuilder().setRemoteImeKeyInject(
            RemoteImeKeyInject.newBuilder()
                .setAppInfo(RemoteAppInfo.newBuilder().setCounter(appCounter).setAppPackage(pkg))
                .setTextFieldStatus(RemoteTextFieldStatus.newBuilder().setCounterField(fieldCounter)),
        ).build()

    private fun batch(ime: Int, field: Int) = RemoteMessage.newBuilder().setRemoteImeBatchEdit(
        RemoteImeBatchEdit.newBuilder().setImeCounter(ime).setFieldCounter(field),
    ).build()

    @Test fun configureReplyIsIntersectionOfRequestedAndSupported() {
        val e = RemoteEngine(all)
        val tvCfg = RemoteMessage.newBuilder().setRemoteConfigure(
            RemoteConfigure.newBuilder().setCode1(RemoteFeature.KEY or RemoteFeature.PING or RemoteFeature.POWER)
                .setDeviceInfo(RemoteDeviceInfo.newBuilder().setVendor("Sharp").setModel("X1").setAppVersion("9")),
        ).build()
        val out = e.onMessage(tvCfg)
        assertEquals(RemoteFeature.KEY or RemoteFeature.PING or RemoteFeature.POWER, out.replies.single().remoteConfigure.code1)
        assertEquals(TvDeviceInfo("Sharp", "X1", "9"), e.state.deviceInfo)
    }

    @Test fun setActiveIsAnsweredWithActiveFeatures() {
        val e = RemoteEngine(all)
        val out = e.onMessage(RemoteMessage.newBuilder().setRemoteSetActive(RemoteSetActive.newBuilder().setActive(622)).build())
        assertEquals(all, out.replies.single().remoteSetActive.active)
    }

    @Test fun pingIsEchoed() {
        val out = RemoteEngine(all).onMessage(
            RemoteMessage.newBuilder().setRemotePingRequest(RemotePingRequest.newBuilder().setVal1(42)).build(),
        )
        assertEquals(42, out.replies.single().remotePingResponse.val1)
    }

    @Test fun startSetsPowerAndEmitsStartedOnce() {
        val e = RemoteEngine(all)
        val start = { on: Boolean -> RemoteMessage.newBuilder().setRemoteStart(RemoteStart.newBuilder().setStarted(on)).build() }
        assertEquals(listOf(RemoteEvent.Started, RemoteEvent.PowerChanged(true)), e.onMessage(start(true)).events)
        assertEquals(listOf(RemoteEvent.PowerChanged(false)), e.onMessage(start(false)).events)
        assertFalse(e.state.isOn)
    }

    @Test fun volumeUpdatesStateAndEmitsEvent() {
        val e = RemoteEngine(all)
        val out = e.onMessage(
            RemoteMessage.newBuilder().setRemoteSetVolumeLevel(
                RemoteSetVolumeLevel.newBuilder().setVolumeLevel(7).setVolumeMax(15).setVolumeMuted(true),
            ).build(),
        )
        assertEquals(VolumeInfo(7, 15, true), e.state.volume)
        assertEquals(listOf<RemoteEvent>(RemoteEvent.VolumeChanged(VolumeInfo(7, 15, true))), out.events)
    }

    // FR-KBD-002: teks memakai counter terbaru dari TV.
    @Test fun textCarriesLatestCountersFromTv() {
        val e = RemoteEngine(all)
        e.onMessage(inject(appCounter = 5, fieldCounter = 9))
        e.onMessage(inject(appCounter = 6, fieldCounter = 10))
        val msg = RemoteCommands.text("halo", e.state.imeCounter, e.state.imeFieldCounter)
        val b = msg.remoteImeBatchEdit
        assertEquals(6, b.imeCounter)
        assertEquals(10, b.fieldCounter)
        assertEquals("halo", b.getEditInfo(0).textFieldStatus.value)
        assertEquals(4, b.getEditInfo(0).textFieldStatus.start)
        assertEquals(4, b.getEditInfo(0).textFieldStatus.end)
        assertEquals(1, b.getEditInfo(0).insert)
    }

    @Test fun batchEditCountersDoNotOverrideNonZeroCountersFromTv() {
        val e = RemoteEngine(all)
        e.onMessage(inject(5, 9))
        e.onMessage(batch(100, 200))
        assertEquals(5, e.state.imeCounter)
        assertEquals(9, e.state.imeFieldCounter)
    }

    // YouTube mengirim counter 0: counter dari batch_edit dipakai sebagai cadangan [Komunitas].
    @Test fun batchEditCountersAreFallbackWhenTvSendsZero() {
        val e = RemoteEngine(all)
        e.onMessage(inject(0, 0, "com.google.android.youtube.tv"))
        e.onMessage(batch(11, 22))
        assertEquals(11, e.state.imeCounter)
        assertEquals(22, e.state.imeFieldCounter)
    }

    @Test fun showRequestEmitsEventAndTakesFieldCounter() {
        val e = RemoteEngine(all)
        val out = e.onMessage(
            RemoteMessage.newBuilder().setRemoteImeShowRequest(
                RemoteImeShowRequest.newBuilder().setRemoteTextFieldStatus(RemoteTextFieldStatus.newBuilder().setCounterField(33)),
            ).build(),
        )
        assertEquals(listOf<RemoteEvent>(RemoteEvent.ImeShowRequested), out.events)
        assertEquals(33, e.state.imeFieldCounter)
    }

    @Test fun appChangeEmitsEventOnlyWhenPackageChanges() {
        val e = RemoteEngine(all)
        assertEquals(listOf<RemoteEvent>(RemoteEvent.AppChanged("com.a")), e.onMessage(inject(1, 1, "com.a")).events)
        assertTrue(e.onMessage(inject(2, 2, "com.a")).events.isEmpty())
    }

    @Test fun voiceBeginIsSurfacedAsEvent() {
        val out = RemoteEngine(all).onMessage(
            RemoteMessage.newBuilder().setRemoteVoiceBegin(RemoteVoiceBegin.newBuilder().setSessionId(3)).build(),
        )
        assertEquals(listOf<RemoteEvent>(RemoteEvent.VoiceBegan(3)), out.events)
    }

    @Test fun keyBuilderRoundTripsThroughWireFormat() {
        val parsed = RemoteMessage.parseFrom(RemoteCommands.key(RemoteKeyCode.KEYCODE_HOME, RemoteDirection.START_LONG).toByteArray())
        assertEquals(RemoteKeyCode.KEYCODE_HOME, parsed.remoteKeyInject.keyCode)
        assertEquals(RemoteDirection.START_LONG, parsed.remoteKeyInject.direction)
    }

    @Test fun voiceChunksAreSplitAndPaddedAfterSplitting() {
        val chunks = RemoteCommands.voiceChunks(ByteArray(20 * 1024 + 100) { 1 }, sessionId = 7)
        assertEquals(2, chunks.size)
        assertEquals(20 * 1024, chunks[0].remoteVoicePayload.samples.size())
        assertEquals(8 * 1024, chunks[1].remoteVoicePayload.samples.size()) // 100 byte -> diisi nol sampai minimum
        assertEquals(7, chunks[1].remoteVoicePayload.sessionId)
        assertEquals(1, chunks[1].remoteVoicePayload.samples.byteAt(99).toInt())
        assertEquals(0, chunks[1].remoteVoicePayload.samples.byteAt(100).toInt())
    }

    @Test fun launchAppAndVoiceEndBuild() {
        assertEquals("https://www.youtube.com", RemoteCommands.launchApp("https://www.youtube.com").remoteAppLinkLaunchRequest.appLink)
        assertEquals(4, RemoteCommands.voiceEnd(4).remoteVoiceEnd.sessionId)
        assertEquals(4, RemoteCommands.voiceBegin(4).remoteVoiceBegin.sessionId)
    }
}
