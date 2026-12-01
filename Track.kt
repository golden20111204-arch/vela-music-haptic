package com.xiaomi.vela.hapticmusic.model

import android.os.Parcel
import android.os.Parcelable
import com.google.gson.annotations.SerializedName
import java.io.Serializable

/**
 * 音乐曲目数据模型
 * 对应手表端的 currentTrack 结构
 */
data class Track(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String,
    @SerializedName("artist") val artist: String,
    @SerializedName("album") val album: String? = null,
    @SerializedName("duration") val duration: Int, // 秒
    @SerializedName("bpm") val bpm: Int? = null,
    @SerializedName("coverUrl") val coverUrl: String? = null,
    @SerializedName("localPath") val localPath: String? = null, // 手机本地路径
    @SerializedName("watchPath") val watchPath: String? = null, // 手表存储路径
    @SerializedName("synced") val synced: Boolean = false,
    @SerializedName("syncProgress") val syncProgress: Int = 0 // 0-100
) : Parcelable {

    constructor(parcel: Parcel) : this(
        id = parcel.readLong(),
        title = parcel.readString()!!,
        artist = parcel.readString()!!,
        album = parcel.readString(),
        duration = parcel.readInt(),
        bpm = parcel.readInt(),
        coverUrl = parcel.readString(),
        localPath = parcel.readString(),
        watchPath = parcel.readString(),
        synced = parcel.readByte() != 0.toByte(),
        syncProgress = parcel.readInt()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeLong(id)
        parcel.writeString(title)
        parcel.writeString(artist)
        parcel.writeString(album)
        parcel.writeInt(duration)
        parcel.writeInt(bpm ?: -1)
        parcel.writeString(coverUrl)
        parcel.writeString(localPath)
        parcel.writeString(watchPath)
        parcel.writeByte(if (synced) 1 else 0)
        parcel.writeInt(syncProgress)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<Track> {
        override fun createFromParcel(parcel: Parcel): Track = Track(parcel)
        override fun newArray(size: Int): Array<Track?> = arrayOfNulls(size)
    }

    /**
     * 格式化时长为 MM:SS
     */
    fun formattedDuration(): String {
        val mins = duration / 60
        val secs = duration % 60
        return String.format("%d:%02d", mins, secs)
    }

    /**
     * 转换为手表端同步格式
     */
    fun toWatchSyncFormat(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "title" to title,
            "artist" to artist,
            "album" to album ?: "",
            "duration" to duration,
            "bpm" to bpm ?: 120,
            "cover" to coverUrl ?: "",
            "src" to watchPath ?: localPath ?: ""
        )
    }
}

/**
 * 播放状态模型
 */
data class PlaybackState(
    val isPlaying: Boolean = false,
    val currentTime: Float = 0f,
    val trackId: Long? = null,
    val volume: Float = 1f,
    val hapticEnabled: Boolean = true,
    val hapticMode: String = "rhythm",
    val hapticIntensity: Int = 70
) : Serializable

/**
 * 同步配置模型
 */
data class SyncConfig(
    val syncPlaylist: Boolean = true,
    val syncHapticConfig: Boolean = true,
    val autoSync: Boolean = false,
    val wifiOnlySync: Boolean = true
) : Serializable

/**
 * 手表设备信息
 */
data class WatchDevice(
    val nodeId: String,
    val displayName: String,
    val isConnected: Boolean = false,
    val batteryLevel: Int = -1,
    val firmwareVersion: String? = null
) : Parcelable {

    constructor(parcel: Parcel) : this(
        nodeId = parcel.readString()!!,
        displayName = parcel.readString()!!,
        isConnected = parcel.readByte() != 0.toByte(),
        batteryLevel = parcel.readInt(),
        firmwareVersion = parcel.readString()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(nodeId)
        parcel.writeString(displayName)
        parcel.writeByte(if (isConnected) 1 else 0)
        parcel.writeInt(batteryLevel)
        parcel.writeString(firmwareVersion)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<WatchDevice> {
        override fun createFromParcel(parcel: Parcel): WatchDevice = WatchDevice(parcel)
        override fun newArray(size: Int): Array<WatchDevice?> = arrayOfNulls(size)
    }
}

/**
 * 同步消息类型（与手表端 interconnect 协议对应）
 */
sealed class SyncMessage {
    @SerialName("type") abstract val type: String

    data class SyncRequest(
        override val type: String = "sync_request",
        val options: SyncOptions
    ) : SyncMessage()

    data class TrackList(
        override val type: String = "track_list",
        val tracks: List<Track>
    ) : SyncMessage()

    data class CurrentTrack(
        override val type: String = "current_track",
        val track: Track,
        val autoPlay: Boolean = true
    ) : SyncMessage()

    data class PlaybackControl(
        override val type: String = "playback_control",
        val action: String // play, pause, prev, next
    ) : SyncMessage()

    data class PlaybackStateMsg(
        override val type: String = "playback_state",
        val state: PlaybackState
    ) : SyncMessage()

    data class SyncRequestFromWatch(
        override val type: String = "sync_request"
    ) : SyncMessage()

    data class RequestTrackList(
        override val type: String = "request_track_list"
    ) : SyncMessage()

    data class PairingCode(
        override val type: String = "pairing_code",
        val code: String
    ) : SyncMessage()

    data class Error(
        override val type: String = "error",
        val code: Int,
        val message: String
    ) : SyncMessage()

    data class SyncProgress(
        override val type: String = "sync_progress",
        val trackId: Long,
        val progress: Int,
        val status: String // "downloading", "transferring", "completed", "failed"
    ) : SyncMessage()

    companion object {
        fun fromJson(json: String): SyncMessage? {
            return try {
                com.google.gson.Gson().fromJson(json, SyncMessage::class.java)
            } catch (e: Exception) {
                null
            }
        }
    }
}

data class SyncOptions(
    val playlist: Boolean = true,
    val hapticConfig: Boolean = true,
    val wifiOnly: Boolean = true
) : Serializable