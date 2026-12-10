package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object StickyNoteNotificationHelper {
  const val CHANNEL_ID = "veil_sticky_notes"
  const val ACTION_UNPIN_STICKY_NOTE = "com.example.action.UNPIN_STICKY_NOTE"
  private const val EXTRA_STICKY_NOTE_ID = "sticky_note_id"

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
      if (manager.getNotificationChannel(CHANNEL_ID) == null) {
        val channel = NotificationChannel(
          CHANNEL_ID,
          "Pinned Notes",
          NotificationManager.IMPORTANCE_LOW
        ).apply {
          description = "Silent ongoing notifications for pinned notes"
          setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
      }
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  private fun notificationIdFor(noteId: Long): Int {
    val base = ((noteId xor (noteId ushr 32)).toInt() and 0x3FFFFFFF)
    return 0x40000000 or base
  }

  fun postOrUpdateStickyNote(
    context: Context,
    noteId: Long,
    title: String,
    content: String,
    extras: NoteExtrasData
  ) {
    if (noteId <= 0L || !extras.isPinnedNotification) {
      cancelStickyNote(context, noteId)
      return
    }
    if (!hasNotificationPermission(context)) return
    ensureChannel(context)

    val displayTitle = if (extras.isBiometricLocked) {
      title.ifBlank { "Locked note" }
    } else {
      title.ifBlank { "Pinned Note" }
    }

    val previewText = if (extras.isBiometricLocked) {
      "Biometric locked note · Tap to open"
    } else {
      when {
        content.isNotBlank() -> content.trim().take(240)
        extras.checklist.isNotEmpty() ->
          extras.checklist.take(4).joinToString(" · ") { it.text }.take(240)
        extras.codeBlocks.isNotEmpty() ->
          extras.codeBlocks.firstOrNull { it.text.isNotBlank() }?.text?.trim()?.take(240)
            ?: "Pinned prompt block"
        else -> "Tap to open note"
      }
    }

    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(NoteReminderScheduler.EXTRA_NOTE_ID, noteId)
    }
    val openPendingIntent = PendingIntent.getActivity(
      context,
      notificationIdFor(noteId),
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val unpinIntent = Intent(context, StickyNoteActionReceiver::class.java).apply {
      action = ACTION_UNPIN_STICKY_NOTE
      putExtra(EXTRA_STICKY_NOTE_ID, noteId)
    }
    val unpinPendingIntent = PendingIntent.getBroadcast(
      context,
      notificationIdFor(noteId),
      unpinIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(displayTitle)
      .setContentText(previewText)
      .setStyle(NotificationCompat.BigTextStyle().bigText(previewText))
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setCategory(NotificationCompat.CATEGORY_STATUS)
      .setOngoing(true)
      .setAutoCancel(false)
      .setSilent(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(openPendingIntent)
      .addAction(0, "Unpin", unpinPendingIntent)
      .build()

    runCatching {
      NotificationManagerCompat.from(context).notify(notificationIdFor(noteId), notification)
    }
  }

  fun cancelStickyNote(context: Context, noteId: Long) {
    if (noteId <= 0L) return
    runCatching {
      NotificationManagerCompat.from(context).cancel(notificationIdFor(noteId))
    }
  }

  fun cancelAllStickyNotes(context: Context, noteIds: Collection<Long>) {
    noteIds.forEach { cancelStickyNote(context, it) }
  }
}

class StickyNoteActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != StickyNoteNotificationHelper.ACTION_UNPIN_STICKY_NOTE) return
    val noteId = intent.getLongExtra("sticky_note_id", 0L)
    if (noteId <= 0L) return

    StickyNoteNotificationHelper.cancelStickyNote(context, noteId)
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val dao = VeilDatabase.getDatabase(context).noteDao()
        val note = dao.getNoteById(noteId)
        if (note != null) {
          val extras = NoteExtrasCodec.decode(note.checklistJson)
          if (extras.isPinnedNotification) {
            val encoded = NoteExtrasCodec.encode(extras.copy(isPinnedNotification = false))
            dao.updateNote(
              note.copy(
                checklistJson = encoded,
                updatedAt = System.currentTimeMillis()
              )
            )
          }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}
