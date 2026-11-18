package id.byremote.tv.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Hierarki Ruang > TV > Saluran (FR-ROOM-001, §9.4). Hapus ruang/TV menghapus turunannya. */
@Entity(tableName = "room")
data class RoomEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(
    tableName = "tv",
    foreignKeys = [ForeignKey(RoomEntity::class, parentColumns = ["id"], childColumns = ["roomId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("roomId"), Index("mdnsId")],
)
data class TvEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roomId: Long,
    val name: String,
    val brand: String,
    val os: String,
    val lastIp: String?,
    val macWifi: String?,
    val macLan: String?,
    val mdnsId: String?,
    val certFingerprint: String?,
    val lastUsedAt: Long = 0,
)

@Entity(
    tableName = "channel",
    primaryKeys = ["tvId", "type"],
    foreignKeys = [ForeignKey(TvEntity::class, parentColumns = ["id"], childColumns = ["tvId"], onDelete = ForeignKey.CASCADE)],
)
data class ChannelEntity(
    val tvId: Long,
    val type: String,
    val priority: Int,
    val enabled: Boolean,
    val lastOkAtMs: Long?,
    val failCount: Int,
    val config: String?,
)
