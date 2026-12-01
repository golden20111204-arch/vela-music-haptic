package com.xiaomi.vela.hapticmusic.service

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.xiaomi.vela.hapticmusic.model.SyncMessage
import com.xiaomi.vela.hapticmusic.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * 同步管理器
 * 负责协调手机与手表之间的音乐同步、触觉配置同步
 */
class SyncManager(
    private val context: Context,
    private val bluetoothManager: BluetoothConnectionManager
) {

    private val scope = CoroutineScope(Dispatchers.IO)

    // 状态流
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState = _syncState.asStateFlow()

    private val _syncedTracks = MutableStateFlow<List<Track>>(emptyList())
    val syncedTracks = _syncedTracks.asStateFlow()

    private val _syncProgress = MutableStateFlow<Int>(0)
    val syncProgress = _syncProgress.asStateFlow()

    private val _currentSyncTrack = MutableStateFlow<Track?>()
    val currentSyncTrack = _currentSyncTrack.asStateFlow()

    // 配置
    private var syncConfig = SyncConfig()
    private var isSyncing = false

    // 消息监听
    init {
        bluetoothManager.addMessageListener { message ->
            scope.launch { handleMessage(message) }
        }
    }

    /**
     * 更新同步配置
     */
    fun updateConfig(config: SyncConfig) {
        syncConfig = config
    }

    /**
     * 开始同步
     */
    fun startSync(tracks: List<Track> = emptyList()) {
        if (isSyncing || !bluetoothManager.isConnected()) return

        isSyncing = true
        _syncState.value = SyncState.Syncing
        _syncProgress.value = 0

        // 发送同步请求
        val options = SyncMessage.SyncOptions(
            playlist = syncConfig.syncPlaylist,
            hapticConfig = syncConfig.syncHapticConfig,
            wifiOnly = syncConfig.wifiOnlySync
        )
        bluetoothManager.sendMessage(SyncMessage.SyncRequest(options = options))

        // 如果有指定曲目，发送曲目列表
        if (tracks.isNotEmpty()) {
            scope.launch { sendTrackList(tracks) }
        }
    }

    /**
     * 发送曲目列表到手表
     */
    private suspend fun sendTrackList(tracks: List<Track>) {
        val message = SyncMessage.TrackList(tracks = tracks)
        bluetoothManager.sendMessage(message)

        // 逐个发送音频文件（如果需要）
        if (syncConfig.syncPlaylist) {
            for ((index, track) in tracks.withIndex()) {
                if (!isSyncing) break
                _currentSyncTrack.value = track
                _syncProgress.value = ((index + 1) * 100 / tracks.size)

                // 发送单个曲目信息
                bluetoothManager.sendMessage(SyncMessage.CurrentTrack(track = track))

                // 模拟文件传输延迟
                kotlinx.coroutines.delay(200)
            }
        }

        _syncState.value = SyncState.Completed
        _syncProgress.value = 100
        _currentSyncTrack.value = null
        isSyncing = false
    }

    /**
     * 处理来自手表的消息
     */
    private suspend fun handleMessage(message: SyncMessage) {
        when (message) {
            is SyncMessage.SyncRequestFromWatch -> {
                // 手表请求同步
                if (syncConfig.autoSync) {
                    val tracks = getLocalTracks()
                    startSync(tracks)
                }
            }
            is SyncMessage.RequestTrackList -> {
                // 手表请求曲目列表
                val tracks = getLocalTracks()
                bluetoothManager.sendMessage(SyncMessage.TrackList(tracks = tracks))
            }
            is SyncMessage.PlaybackStateMsg -> {
                // 手表播放状态更新
                // 可以同步到手机端播放器
            }
            is SyncMessage.Error -> {
                Log.e("SyncManager", "Watch error: ${message.code} - ${message.message}")
                _syncState.value = SyncState.Error(message.message)
            }
            is SyncMessage.SyncProgress -> {
                _syncProgress.value = message.progress
                if (message.status == "completed") {
                    // 更新本地同步状态
                    updateTrackSynced(message.trackId, true)
                }
            }
        }
    }

    /**
     * 获取本地音乐曲目
     */
    private fun getLocalTracks(): List<Track> {
        // 实际应用中从 MediaStore 查询
        // 这里返回模拟数据
        return generateMockTracks()
    }

    /**
     * 生成模拟曲目数据
     */
    private fun generateMockTracks(): List<Track> {
        return listOf(
            Track(1, "Summer Breeze", "Chillhop Music", "Chillhop Essentials", 210, 90,
                "https://example.com/cover1.jpg", null, null, true),
            Track(2, "Neon Dreams", "Synthwave Collective", "Retrowave", 195, 120,
                "https://example.com/cover2.jpg", null, null, true),
            Track(3, "Rainy Days", "Lo-fi Girl", "Lo-fi Beats", 240, 75,
                "https://example.com/cover3.jpg", null, null, true),
            Track(4, "Electric Pulse", "EDM Producer", "Festival Anthems", 180, 128,
                "https://example.com/cover4.jpg", null, null, false),
            Track(5, "Acoustic Morning", "Indie Folk", "Coffee Shop Vibes", 225, 85,
                "https://example.com/cover5.jpg", null, null, false)
        )
    }

    /**
     * 更新曲目同步状态
     */
    private fun updateTrackSynced(trackId: Long, synced: Boolean) {
        val current = _syncedTracks.value
        val updated = current.map { track ->
            if (track.id == trackId) track.copy(synced = synced) else track
        }
        _syncedTracks.value = updated
    }

    /**
     * 发送播放控制命令
     */
    fun sendPlaybackControl(action: String) {
        bluetoothManager.sendMessage(SyncMessage.PlaybackControl(action = action))
    }

    /**
     * 发送当前播放曲目
     */
    fun sendCurrentTrack(track: Track, autoPlay: Boolean = true) {
        bluetoothManager.sendMessage(SyncMessage.CurrentTrack(track = track, autoPlay = autoPlay))
    }

    /**
     * 取消同步
     */
    fun cancelSync() {
        isSyncing = false
        _syncState.value = SyncState.Idle
        _syncProgress.value = 0
        _currentSyncTrack.value = null
    }

    /**
     * 同步触觉配置
     */
    fun syncHapticConfig(hapticEnabled: Boolean, hapticMode: String, hapticIntensity: Int) {
        if (!syncConfig.syncHapticConfig) return
        // 通过播放状态消息同步配置
        val state = SyncMessage.PlaybackState(
            hapticEnabled = hapticEnabled,
            hapticMode = hapticMode,
            hapticIntensity = hapticIntensity
        )
        bluetoothManager.sendMessage(SyncMessage.PlaybackStateMsg(state))
    }

    /**
     * 同步状态枚举
     */
    sealed class SyncState {
        object Idle : SyncState()
        object Syncing : SyncState()
        object Completed : SyncState()
        data class Error(val message: String) : SyncState()
    }

    /**
     * 关闭管理器
     */
    fun shutdown() {
        scope.cancel()
        cancelSync()
    }
}