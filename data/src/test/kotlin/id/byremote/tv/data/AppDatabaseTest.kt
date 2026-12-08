package id.byremote.tv.data

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseTest {
    private lateinit var db: AppDatabase

    @get:Rule val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    private fun tv(roomId: Long, name: String, used: Long = 0, fp: String? = "fp-$name") =
        TvEntity(roomId = roomId, name = name, brand = "Sharp", os = "Google TV", lastIp = "192.168.1.9", macWifi = null, macLan = null, mdnsId = "mdns-$name", certFingerprint = fp, lastUsedAt = used)

    private fun channel(tvId: Long, type: String, priority: Int) = ChannelEntity(tvId, type, priority, true, null, 0, null)

    @Test fun hierarchyRoundTripsAndEachTvKeepsItsOwnChannels() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "Ruang Tamu"))
        val a = db.tvs().insert(tv(room, "A")); val b = db.tvs().insert(tv(room, "B"))
        db.channels().upsert(channel(a, "REMOTE_V2", 0)); db.channels().upsert(channel(a, "IR", 2))
        db.channels().upsert(channel(b, "BT_HID", 1))
        assertEquals(listOf("A", "B"), db.tvs().observeByRoom(room).first().map { it.name })
        assertEquals(listOf("REMOTE_V2", "IR"), db.channels().forTv(a).map { it.type })
        assertEquals(listOf("BT_HID"), db.channels().forTv(b).map { it.type })
    }

    @Test fun bluetoothOnlyListsPureBluetoothEntriesNewestFirst() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "R"))
        val wifi = db.tvs().insert(tv(room, "W")); db.channels().upsert(channel(wifi, "REMOTE_V2", 0)); db.channels().upsert(channel(wifi, "BT_HID", 1))
        val old = db.tvs().insert(tv(room, "B1", used = 1, fp = null).copy(mdnsId = null)); db.channels().upsert(channel(old, "BT_HID", 1))
        val new = db.tvs().insert(tv(room, "B2", used = 5, fp = null).copy(mdnsId = null)); db.channels().upsert(channel(new, "BT_HID", 1))
        assertEquals(listOf(new, old), db.tvs().bluetoothOnly().map { it.id })
    }

    @Test fun byRoomRecentPutsMostRecentlyTouchedFirstAndKeepsAllRows() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "R"))
        val a = db.tvs().insert(tv(room, "A", used = 1)); val b = db.tvs().insert(tv(room, "B", used = 2)); val c = db.tvs().insert(tv(room, "C", used = 0))
        assertEquals(listOf(b, a, c), db.tvs().byRoomRecent(room).map { it.id })
        db.tvs().touch(c, 99) // "Pindah ke atas"
        assertEquals(listOf(c, b, a), db.tvs().byRoomRecent(room).map { it.id })
        assertEquals(3, db.tvs().byRoom(room).size) // memindahkan tidak menghapus atau mengubah baris lain
    }

    @Test fun upsertReplacesTheSameChannelOfATv() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "R")); val a = db.tvs().insert(tv(room, "A"))
        db.channels().upsert(channel(a, "IR", 2)); db.channels().upsert(channel(a, "IR", 0).copy(failCount = 3))
        val rows = db.channels().forTv(a)
        assertEquals(1, rows.size); assertEquals(3, rows.single().failCount); assertEquals(0, rows.single().priority)
    }

    @Test fun deletingATvCascadesToItsChannelsOnly() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "R"))
        val a = db.tvs().insert(tv(room, "A")); val b = db.tvs().insert(tv(room, "B"))
        db.channels().upsert(channel(a, "IR", 2)); db.channels().upsert(channel(b, "IR", 2))
        db.tvs().delete(a)
        assertNull(db.tvs().get(a))
        assertTrue(db.channels().forTv(a).isEmpty())
        assertEquals(1, db.channels().forTv(b).size)
    }

    @Test fun deletingARoomCascadesToTvsAndChannels() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "R")); val a = db.tvs().insert(tv(room, "A"))
        db.channels().upsert(channel(a, "IR", 2))
        db.rooms().delete(room)
        assertNull(db.tvs().get(a)); assertTrue(db.channels().forTv(a).isEmpty())
    }

    // FR-ROOM-002: aplikasi dibuka ke TV yang terakhir dipakai.
    @Test fun mostRecentlyUsedFollowsTouch() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "R"))
        val a = db.tvs().insert(tv(room, "A", used = 10)); val b = db.tvs().insert(tv(room, "B", used = 20))
        assertEquals("B", db.tvs().mostRecentlyUsed()?.name)
        db.tvs().touch(a, 30)
        assertEquals("A", db.tvs().mostRecentlyUsed()?.name)
        assertEquals(b, db.tvs().get(b)?.id)
    }

    @Test fun updateIpKeepsOtherColumns() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "R")); val a = db.tvs().insert(tv(room, "A"))
        db.tvs().updateIp(a, "192.168.1.77")
        val t = db.tvs().get(a)!!
        assertEquals("192.168.1.77", t.lastIp); assertEquals("fp-A", t.certFingerprint); assertEquals("mdns-A", t.mdnsId)
    }

    @Test fun emptyDatabaseHasNoMostRecentTv() = runBlocking { assertNull(db.tvs().mostRecentlyUsed()) }

    // Skema v1 yang diekspor harus sama dengan yang dihasilkan entitas. Belum ada migrasi (v1 = rilis pertama);
    // tes ini menjaga agar perubahan entitas tanpa menaikkan versi + migrasi langsung gagal.
    @Test fun exportedSchemaV1MatchesEntities() {
        migrations.createDatabase("migrasi-test", 1).close()
        migrations.runMigrationsAndValidate("migrasi-test", 1, true).close()
    }
}
