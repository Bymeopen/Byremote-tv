package id.byremote.tv.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomDao {
    @Insert suspend fun insert(room: RoomEntity): Long
    @Query("SELECT * FROM room ORDER BY name") fun observeAll(): Flow<List<RoomEntity>>
    @Query("SELECT * FROM room ORDER BY name") suspend fun all(): List<RoomEntity>
    @Query("DELETE FROM room WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface TvDao {
    @Insert suspend fun insert(tv: TvEntity): Long
    @Update suspend fun update(tv: TvEntity)
    @Query("SELECT * FROM tv WHERE id = :id") suspend fun get(id: Long): TvEntity?
    @Query("SELECT * FROM tv WHERE roomId = :roomId ORDER BY name") fun observeByRoom(roomId: Long): Flow<List<TvEntity>>
    @Query("SELECT * FROM tv WHERE roomId = :roomId ORDER BY name") suspend fun byRoom(roomId: Long): List<TvEntity>
    /** Daftar Pilih TV: yang terakhir dipakai atau dipindah ke atas tampil paling atas; nama menentukan urutan bila waktunya sama. */
    @Query("SELECT * FROM tv WHERE roomId = :roomId ORDER BY lastUsedAt DESC, name") suspend fun byRoomRecent(roomId: Long): List<TvEntity>
    @Query("SELECT * FROM tv ORDER BY lastUsedAt DESC LIMIT 1") suspend fun mostRecentlyUsed(): TvEntity?
    @Query("UPDATE tv SET lastUsedAt = :at WHERE id = :id") suspend fun touch(id: Long, at: Long)
    @Query("SELECT COUNT(*) FROM tv") suspend fun count(): Int
    @Query("UPDATE tv SET lastIp = :ip WHERE id = :id") suspend fun updateIp(id: Long, ip: String)
    @Query("DELETE FROM tv WHERE id = :id") suspend fun delete(id: Long)
    /** Entri perangkat Bluetooth murni (tanpa mDNS/sertifikat Wi-Fi), terbaru dipakai di depan. */
    @Query("SELECT tv.* FROM tv JOIN channel ON channel.tvId = tv.id WHERE channel.type = 'BT_HID' AND tv.mdnsId IS NULL AND tv.certFingerprint IS NULL ORDER BY tv.lastUsedAt DESC, tv.id DESC")
    suspend fun bluetoothOnly(): List<TvEntity>
}

@Dao
interface ChannelDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(channel: ChannelEntity)
    @Query("SELECT * FROM channel WHERE tvId = :tvId ORDER BY priority") suspend fun forTv(tvId: Long): List<ChannelEntity>
    @Query("DELETE FROM channel WHERE tvId = :tvId AND type = :type") suspend fun deleteType(tvId: Long, type: String)
}

@Database(entities = [RoomEntity::class, TvEntity::class, ChannelEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun rooms(): RoomDao
    abstract fun tvs(): TvDao
    abstract fun channels(): ChannelDao
}
