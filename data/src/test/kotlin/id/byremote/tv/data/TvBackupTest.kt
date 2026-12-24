package id.byremote.tv.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TvBackupTest {
    private lateinit var db: AppDatabase
    private lateinit var other: AppDatabase
    private fun open() = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build()
    @Before fun setUp() { db = open(); other = open() }
    @After fun tearDown() { db.close(); other.close() }

    private fun tv(room: Long, name: String, mdns: String? = null, fp: String? = "SECRET") =
        TvEntity(roomId = room, name = name, brand = "B", os = "ATV", lastIp = "192.168.1.5", macWifi = null, macLan = null, mdnsId = mdns, certFingerprint = fp, lastUsedAt = 7)

    private suspend fun seed() {
        val room = db.rooms().insert(RoomEntity(name = "Ruang Tamu"))
        val a = db.tvs().insert(tv(room, "310 Polytron", mdns = "poly"))
        db.channels().upsert(ChannelEntity(a, "REMOTE_V2", 0, true, 123, 2, null))
        val b = db.tvs().insert(tv(room, "Bluetooth", fp = null))
        db.channels().upsert(ChannelEntity(b, "BT_HID", 1, true, null, 0, "mac=AA:BB:CC:DD:EE:FF"))
    }

    @Test fun exportThenImportRestoresEverythingButPairingSecrets() = runBlocking {
        seed()
        val (json, count) = TvBackup.export(db)
        assertEquals(2, count)
        assertFalse("SECRET" in json)
        val r = TvBackup.import(other, json)
        assertEquals(2, r.added); assertEquals(0, r.skipped)
        val room = other.rooms().all().single()
        val tvs = other.tvs().byRoom(room.id)
        assertEquals(listOf("310 Polytron", "Bluetooth"), tvs.map { it.name }.sorted())
        assertNull(tvs.first { it.name == "310 Polytron" }.certFingerprint)
        assertEquals("mac=AA:BB:CC:DD:EE:FF", other.channels().forTv(tvs.first { it.name == "Bluetooth" }.id).single().config)
    }

    @Test fun reimportOfLongNameDoesNotDuplicate() = runBlocking {
        val room = db.rooms().insert(RoomEntity(name = "Ruang Tamu"))
        db.tvs().insert(tv(room, "TV ".repeat(40).trim(), fp = null))
        val (json, _) = TvBackup.export(db)
        assertEquals(0, TvBackup.import(db, json).added)
        assertEquals(1, db.tvs().count())
    }

    @Test fun importingTwiceNeverDuplicatesOrOverwrites() = runBlocking {
        seed()
        val (json, _) = TvBackup.export(db)
        val r = TvBackup.import(db, json) // ke database yang sama
        assertEquals(0, r.added); assertEquals(2, r.skipped)
        assertEquals(2, db.tvs().count())
        assertEquals("SECRET", db.tvs().byRoom(db.rooms().all().single().id).first { it.name == "310 Polytron" }.certFingerprint)
    }

    @Test fun duplicateIdentityIsDetectedAcrossRoomsAndLastUsedIsClamped() = runBlocking {
        seed()
        val (json, _) = TvBackup.export(db)
        val moved = db.rooms().insert(RoomEntity(name = "Kamar"))
        val bt = db.tvs().byRoom(db.rooms().all().first { it.name == "Ruang Tamu" }.id).first { it.name == "Bluetooth" }
        db.tvs().update(bt.copy(roomId = moved)) // TV dipindah ke ruang lain setelah ekspor
        val r = TvBackup.import(db, json)
        assertEquals(0, r.added); assertEquals(2, r.skipped) // MAC Bluetooth dan mDNS dikenali lintas ruang
        val future = """{"format":"byremote-tv-backup","version":1,"rooms":[{"name":"Baru","tvs":[{"name":"Z","brand":"B","channels":[],"lastUsedAt":9999999999999999}]}]}"""
        TvBackup.import(other, future)
        assertTrue(other.tvs().mostRecentlyUsed()!!.lastUsedAt <= System.currentTimeMillis())
    }

    @Test fun oversizedOrTooManyTvsAreRejected() = runBlocking {
        assertFailsWith<TvBackup.InvalidBackup> { TvBackup.import(other, " ".repeat(TvBackup.MAX_BYTES + 1)) }
        val tvs = (1..501).joinToString(",") { """{"name":"T$it","channels":[]}""" }
        assertFailsWith<TvBackup.InvalidBackup> { TvBackup.import(other, """{"format":"byremote-tv-backup","version":1,"rooms":[{"name":"R","tvs":[$tvs]}]}""") }
        assertEquals(0, other.tvs().count())
        Unit
    }

    @Test fun invalidFilesAreRejectedWithoutWritingAnything() = runBlocking {
        assertFailsWith<TvBackup.InvalidBackup> { TvBackup.import(other, "bukan json") }
        assertFailsWith<TvBackup.InvalidBackup> { TvBackup.import(other, """{"format":"lain","version":1,"rooms":[]}""") }
        assertFailsWith<TvBackup.InvalidBackup> { TvBackup.import(other, """{"format":"byremote-tv-backup","version":9,"rooms":[]}""") }
        // TV kedua rusak (tanpa nama): ditolak saat validasi, sebelum transaksi dibuka (rollback transaksi sendiri tidak diuji di sini).
        val bad = """{"format":"byremote-tv-backup","version":1,"rooms":[{"name":"R","tvs":[{"name":"OK","channels":[]},{"channels":[]}]}]}"""
        assertFailsWith<TvBackup.InvalidBackup> { TvBackup.import(other, bad) }
        assertEquals(0, other.tvs().count()); assertEquals(0, other.rooms().all().size)
        assertFailsWith<TvBackup.InvalidBackup> { TvBackup.import(other, """{"format":"byremote-tv-backup","version":1,"rooms":[{"name":"R","tvs":[{"name":"X","channels":[{"type":"RACUN"}]}]}]}""") }
        Unit
    }
}
