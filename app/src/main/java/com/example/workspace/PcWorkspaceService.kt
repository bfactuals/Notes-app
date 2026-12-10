package com.example.workspace

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class PcWorkspaceService : Service() {

  companion object {
    private const val CHANNEL_ID = "veil_pc_workspace_service"
    private const val NOTIFICATION_ID = 4401
    private const val ACTION_START = "com.example.workspace.ACTION_START_PC_WS"
    private const val ACTION_STOP_AND_WIPE = "com.example.workspace.ACTION_STOP_AND_WIPE_PC_WS"
    private const val EXTRA_SERVER_URL = "extra_server_url"
    private const val EXTRA_SESSION_PASSWORD = "extra_session_password"
    private const val EXTRA_SESSION_SEQ = "extra_session_seq"

    @Volatile
    internal var activeSessionSeq: Long = 0L

    @Volatile
    internal var activeStopHandler: (() -> Unit)? = null

    fun start(context: Context, serverUrl: String, sessionPassword: String, sessionSeq: Long = 0L) {
      val intent = Intent(context, PcWorkspaceService::class.java).apply {
        action = ACTION_START
        putExtra(EXTRA_SERVER_URL, serverUrl)
        putExtra(EXTRA_SESSION_PASSWORD, sessionPassword)
        putExtra(EXTRA_SESSION_SEQ, sessionSeq)
      }
      runCatching {
        ContextCompat.startForegroundService(context, intent)
      }
    }

    fun stop(context: Context) {
      runCatching {
        context.stopService(Intent(context, PcWorkspaceService::class.java))
      }
    }
  }

  private var boundSessionSeq: Long = 0L
  private var wifiLock: WifiManager.WifiLock? = null

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    ensureNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP_AND_WIPE) {
      releaseWifiLock()
      val handler = activeStopHandler
      activeStopHandler = null
      activeSessionSeq = 0L
      handler?.invoke()
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
      stopSelf()
      return START_NOT_STICKY
    }

    val seq = intent?.getLongExtra(EXTRA_SESSION_SEQ, 0L) ?: 0L
    if (seq > 0L) {
      boundSessionSeq = seq
    }
    val serverUrl = intent?.getStringExtra(EXTRA_SERVER_URL).orEmpty()
    val sessionPassword = intent?.getStringExtra(EXTRA_SESSION_PASSWORD).orEmpty()
    val notification = buildNotification(serverUrl, sessionPassword)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      ServiceCompat.startForeground(
        this,
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
    acquireWifiLock()
    return START_NOT_STICKY
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    releaseWifiLock()
    val handler = if (boundSessionSeq == 0L || boundSessionSeq == activeSessionSeq) activeStopHandler else null
    if (handler != null) {
      activeStopHandler = null
      activeSessionSeq = 0L
      handler.invoke()
    }
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    stopSelf()
    super.onTaskRemoved(rootIntent)
  }

  override fun onDestroy() {
    releaseWifiLock()
    if (boundSessionSeq == 0L || boundSessionSeq == activeSessionSeq) {
      val handler = activeStopHandler
      activeStopHandler = null
      activeSessionSeq = 0L
      handler?.invoke()
    }
    super.onDestroy()
  }

  @Suppress("DEPRECATION")
  private fun acquireWifiLock() {
    runCatching {
      if (wifiLock?.isHeld == true) return
      val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
      val lock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Veil:PcWorkspaceWifiLock")
      lock.setReferenceCounted(false)
      lock.acquire()
      wifiLock = lock
    }
  }

  private fun releaseWifiLock() {
    runCatching {
      val lock = wifiLock
      wifiLock = null
      if (lock?.isHeld == true) {
        lock.release()
      }
    }
  }

  private fun ensureNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = getSystemService(NotificationManager::class.java) ?: return
      if (nm.getNotificationChannel(CHANNEL_ID) == null) {
        val channel = NotificationChannel(
          CHANNEL_ID,
          "PC Workspace",
          NotificationManager.IMPORTANCE_LOW
        ).apply {
          description = "Keeps the local Veil PC Workspace server active while switching apps"
          setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
      }
    }
  }

  private fun buildNotification(serverUrl: String, sessionPassword: String): Notification {
    val openAppIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openPendingIntent = PendingIntent.getActivity(
      this,
      1,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val stopIntent = Intent(this, PcWorkspaceService::class.java).apply {
      action = ACTION_STOP_AND_WIPE
    }
    val stopPendingIntent = PendingIntent.getService(
      this,
      2,
      stopIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val contentLine = if (serverUrl.isNotBlank() && sessionPassword.isNotBlank()) {
      "$serverUrl · Code: $sessionPassword"
    } else {
      "Local workspace active · Tap to open"
    }

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("Veil PC Workspace is live")
      .setContentText(contentLine)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setCategory(NotificationCompat.CATEGORY_SERVICE)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setContentIntent(openPendingIntent)
      .addAction(0, "Stop & Wipe", stopPendingIntent)
      .build()
  }
}
