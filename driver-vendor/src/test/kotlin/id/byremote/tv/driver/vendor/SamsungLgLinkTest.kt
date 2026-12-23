package id.byremote.tv.driver.vendor

import id.byremote.tv.controller.RemoteKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SamsungLgLinkTest {
    @Test fun samsungPairsReadsTheTokenAndSendsAKeyFrame() = runBlocking {
        val received = java.util.concurrent.CopyOnWriteArrayList<String>()
        MockWsServer { c ->
            c.sendText("""{"event":"ms.channel.connect","data":{"id":"x","token":"12345678","clients":[]}}""")
            while (true) { val t = c.readClientText() ?: break; received += t }
        }.use { srv ->
            val link = SamsungLink("127.0.0.1", null, ports = listOf(srv.port to false))
            val open = link.open()
            assertEquals(VendorOpen.Ready("12345678"), open)
            assertTrue(link.press(RemoteKey.VOL_UP))
            Thread.sleep(200)
            link.close()
            assertTrue(srv.requests.first().contains("/api/v2/channels/samsung.remote.control?name="), srv.requests.first())
            assertTrue(received.any { it.contains("\"DataOfCmd\":\"KEY_VOLUP\"") && it.contains("\"TypeOfRemote\":\"SendRemoteKey\"") }, received.toString())
        }
    }

    @Test fun samsungUnauthorizedIsRejectedAndUnknownKeysAreNotSent() = runBlocking {
        MockWsServer { c -> c.sendText("""{"event":"ms.channel.unauthorized"}""") }.use { srv ->
            assertEquals(VendorOpen.Rejected, SamsungLink("127.0.0.1", null, ports = listOf(srv.port to false)).open())
        }
        assertTrue(RemoteKey.BACKSPACE !in SamsungLink.KEYS)
    }

    @Test fun samsungNothingListeningFails() = runBlocking {
        val r = SamsungLink("127.0.0.1", null, ports = listOf(1 to false)).open()
        assertTrue(r is VendorOpen.Failed)
    }

    @Test fun lgRegistersWithTheStoredKeyOpensThePointerSocketAndSendsButtons() = runBlocking {
        val buttons = java.util.concurrent.CopyOnWriteArrayList<String>()
        val ptr = MockWsServer { c -> while (true) { val t = c.readClientText() ?: break; buttons += t } }
        val main = java.util.concurrent.CopyOnWriteArrayList<String>()
        MockWsServer { c ->
            val reg = c.readClientText() ?: return@MockWsServer; main += reg
            c.sendText("""{"type":"response","id":"register_0","payload":{"pairingType":"PROMPT","returnValue":true}}""")
            c.sendText("""{"type":"registered","id":"register_0","payload":{"client-key":"KEY-ABC"}}""")
            val req = c.readClientText() ?: return@MockWsServer; main += req
            c.sendText("""{"type":"response","id":"ptr_1","payload":{"returnValue":true,"socketPath":"ws://127.0.0.1:${ptr.port}/resources/pointer"}}""")
            while (true) { val t = c.readClientText() ?: break; main += t }
        }.use { srv -> ptr.use {
            val link = LgLink("127.0.0.1", "OLD-KEY", ports = listOf(srv.port to false))
            assertEquals(VendorOpen.Ready("KEY-ABC"), link.open())
            assertTrue(link.press(RemoteKey.OK)); assertTrue(link.press(RemoteKey.DIGIT_5)); assertTrue(link.press(RemoteKey.POWER))
            Thread.sleep(300); link.close()
            assertTrue(main[0].contains("\"client-key\":\"OLD-KEY\"") && main[0].contains("\"pairingType\":\"PROMPT\"") && main[0].contains("\"CONTROL_POWER\""), main[0])
            assertTrue(main[1].contains("ssap://com.webos.service.networkinput/getPointerInputSocket"))
            assertEquals(listOf("type:button\nname:ENTER\n\n", "type:button\nname:5\n\n"), buttons.toList())
            assertTrue(main.any { it.contains("ssap://system/turnOff") }, main.toString())
        } }
    }

    @Test fun lgAnswersPingOnThePointerSocketWhileWaitingForClose() = runBlocking {
        val pong = java.util.concurrent.CompletableFuture<Int>()
        val ptr = MockWsServer { c -> c.sendFrame(9, "hb".toByteArray()); pong.complete(c.input.read() and 0x0F); while (c.readClientText() != null) { /* tahan sambungan */ } }
        MockWsServer { c ->
            c.readClientText() ?: return@MockWsServer
            c.sendText("""{"type":"registered","id":"register_0","payload":{"client-key":"K"}}""")
            c.readClientText() ?: return@MockWsServer
            c.sendText("""{"type":"response","id":"ptr_1","payload":{"socketPath":"ws://127.0.0.1:${ptr.port}/p"}}""")
            while (c.readClientText() != null) { /* tahan sambungan */ }
        }.use { srv -> ptr.use {
            val link = LgLink("127.0.0.1", "K", ports = listOf(srv.port to false))
            link.open()
            val waiting = launch(Dispatchers.IO) { link.awaitClose() }
            try { assertEquals(0xA, pong.get(5, java.util.concurrent.TimeUnit.SECONDS)) } finally { link.close(); waiting.join() }
        } }
    }

    @Test fun lgWithoutPointerSocketStillSendsVolumeThroughSsap() = runBlocking {
        val main = java.util.concurrent.CopyOnWriteArrayList<String>()
        MockWsServer { c ->
            c.readClientText(); c.sendText("""{"type":"registered","id":"register_0","payload":{"client-key":"K"}}""")
            c.readClientText(); c.sendText("""{"type":"error","id":"ptr_1","error":"401 insufficient permissions"}""")
            while (true) { val t = c.readClientText() ?: break; main += t }
        }.use { srv ->
            val link = LgLink("127.0.0.1", null, ports = listOf(srv.port to false))
            assertEquals(VendorOpen.Ready("K"), link.open())
            assertTrue(link.press(RemoteKey.VOL_UP)); assertEquals(false, link.press(RemoteKey.UP))
            Thread.sleep(200); link.close()
            assertTrue(main.any { it.contains("ssap://audio/volumeUp") })
        }
    }

    @Test fun miniJsonQuotesAndReadsFields() {
        assertEquals("\"a\\\"b\\n\"", MiniJson.quote("a\"b\n"))
        assertEquals("12345678", MiniJson.field("""{"data":{"token":"12345678"}}""", "token"))
        assertEquals("7", MiniJson.field("""{"n":7}""", "n"))
    }
}
