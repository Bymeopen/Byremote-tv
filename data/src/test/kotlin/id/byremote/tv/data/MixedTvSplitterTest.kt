package id.byremote.tv.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MixedTvSplitterTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build() }
    @After fun tearDown() { db.close() }

    private fun tv(room: Long, name: String, mdns: String? = null, fp: String? = null) =
        TvEntity(roomId = room, name = name, brand = "", os = "", lastIp = null, macWifi = null, macLan = null, mdnsId = mdns, certFingerprint = fp)

    @Test fun splitsABluetoothChannelOutOfAWifiTvWithoutLosingAnything() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "Kamar"))
        val mixed = db.tvs().insert(tv(room, "102 Polytron TV", mdns = "m", fp = "FP"))
        db.channels().upsert(ChannelEntity(mixed, "REMOTE_V2", 0, true, 1, 2, null))
        db.channels().upsert(ChannelEntity(mixed, "BT_HID", 1, true, null, 0, "mac=AA:BB:CC:DD:EE:FF"))
        assertEquals(1, MixedTvSplitter(db).split("Bluetooth"))
        val all = db.tvs().byRoom(room)
        assertEquals(listOf("102 Polytron TV", "102 Polytron TV (Bluetooth)"), all.map { it.name }.sorted())
        val wifi = all.first { it.name == "102 Polytron TV" }; val bt = all.first { it.name.endsWith("(Bluetooth)") }
        assertEquals(listOf("REMOTE_V2"), db.channels().forTv(wifi.id).map { it.type }); assertEquals("FP", wifi.certFingerprint) // pairing Wi-Fi utuh
        assertEquals("mac=AA:BB:CC:DD:EE:FF", db.channels().forTv(bt.id).single().config)
    }

    @Test fun leavesBluetoothOnlyWifiOnlyAndIrCombosAlone() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "Kamar"))
        val btOnly = db.tvs().insert(tv(room, "Bluetooth")); db.channels().upsert(ChannelEntity(btOnly, "BT_HID", 1, true, null, 0, "mac=A"))
        val wifiIr = db.tvs().insert(tv(room, "TV")); db.channels().upsert(ChannelEntity(wifiIr, "REMOTE_V2", 0, true, 1, 2, null)); db.channels().upsert(ChannelEntity(wifiIr, "IR", 2, true, null, 0, "ir=x"))
        assertEquals(0, MixedTvSplitter(db).split("Bluetooth"))
        assertEquals(2, db.tvs().count())
    }

    @Test fun aFailedSplitLeavesNoHalfMadeEntry() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "Kamar"))
        val mixed = db.tvs().insert(tv(room, "TV"))
        db.channels().upsert(ChannelEntity(mixed, "REMOTE_V2", 0, true, 1, 2, null)); db.channels().upsert(ChannelEntity(mixed, "BT_HID", 1, true, null, 0, "mac=A"))
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER gagal BEFORE INSERT ON channel BEGIN SELECT RAISE(ABORT, 'disk penuh'); END")
        assertTrue(runCatching { MixedTvSplitter(db).split("Bluetooth") }.isFailure)
        assertEquals(1, db.tvs().count())
    }

    @Test fun isIdempotent() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "Kamar"))
        val mixed = db.tvs().insert(tv(room, "TV"))
        db.channels().upsert(ChannelEntity(mixed, "VENDOR_LAN", 0, true, 1, 2, null)); db.channels().upsert(ChannelEntity(mixed, "BT_HID", 1, true, null, 0, "mac=A"))
        assertEquals(1, MixedTvSplitter(db).split("Bluetooth")); assertEquals(0, MixedTvSplitter(db).split("Bluetooth"))
        assertTrue(db.tvs().count() == 2)
    }
}
