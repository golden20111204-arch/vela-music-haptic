package com.xiaomi.vela.hapticmusic.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.xiaomi.vela.hapticmusic.R
import com.xiaomi.vela.hapticmusic.ui.MainActivity

/**
 * 同步前台服务
 * 保持蓝牙连接存活，显示同步进度通知
 */
class SyncForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "haptic_music_sync"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START_SYNC = "ACTION_START_SYNC"
        const val ACTION_STOP_SYNC = "ACTION_STOP_SYNC"
        const val ACTION_UPDATE_PROGRESS = "ACTION_UPDATE_PROGRESS"
    }

    private var notificationManager: NotificationManager? = null
    private var bluetoothManager: BluetoothConnectionManager? = null
    private var syncManager: SyncManager? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        when (action) {
            ACTION_START_SYNC -> {
                startForegroundSync()
            }
            ACTION_STOP_SYNC -> {
                stopForegroundSync()
            }
            ACTION_UPDATE_PROGRESS -> {
                val progress = intent.getIntExtra("progress", 0)
                val trackName = intent.getStringExtra("trackName") ?: ""
                updateProgressNotification(progress, trackName)
            }
        }

        return START_STICKY
    }

    private fun startForegroundSync() {
        val notification = buildNotification("准备同步...", 0, "")
        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)

        // 初始化管理器
        bluetoothManager = BluetoothConnectionManager(this)
        syncManager = SyncManager(this, bluetoothManager!!)

        // 监听同步状态
        syncManager?.syncState?.onEach { state ->
            when (state) {
                is SyncManager.SyncState.Syncing -> updateNotification("同步中...")
                is SyncManager.SyncState.Completed -> {
                    updateNotification("同步完成")
                    stopSelf()
                }
                is SyncManager.SyncState.Error -> updateNotification("同步失败: ${state.message}")
            }
        }.launchIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main))

        syncManager?.syncProgress?.onEach { progress ->
            val track = syncManager?.currentSyncTrack?.value?.title ?: ""
            updateProgressNotification(progress, track)
        }.launchIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main))
    }

    private fun stopForegroundSync() {
        syncManager?.shutdown()
        bluetoothManager?.shutdown()
        stopForeground(true)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "触觉音乐同步",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "手表音乐同步进度和连接状态"
                setShowBadge(false)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String, progress: Int, trackName: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("触觉音乐同步")
            .setContentText(text)
            .setSubText(trackName)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .apply {
                if (progress > 0) {
                    setProgress(100, progress, false)
                }
            }
            .build()
    }

    private fun updateNotification(text: String) {
        val notification = buildNotification(text, 0, "")
        notificationManager?.notify(NOTIFICATION_ID, notification)
    }

    private fun updateProgressNotification(progress: Int, trackName: String) {
        val notification = buildNotification("同步进度: $progress%", progress, trackName)
        notificationManager?.notify(NOTIFICATION_ID, notification)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        syncManager?.shutdown()
        bluetoothManager?.shutdown()
        super.onDestroy()
    }
}