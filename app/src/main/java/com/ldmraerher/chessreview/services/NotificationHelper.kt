package com.ldmraerher.chessreview.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.ldmraerher.chessreview.MainActivity
import com.ldmraerher.chessreview.R
import com.ldmraerher.chessreview.chess.ChessGameRecord
import java.util.Locale
import java.util.concurrent.TimeUnit

object NotificationHelper {
    const val CHANNEL_ID = "chessreview_games"
    const val WORK_NAME = "chessreview_periodic_check"
    const val EXTRA_GAME_ID = "extra_game_id"
    const val EXTRA_OPEN_LATEST = "extra_open_latest"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Game Alerts",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifications when a new Chess.com game is available to review"
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun schedulePeriodicCheck(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = PeriodicWorkRequestBuilder<GameCheckWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun postNewGameNotification(context: Context, game: ChessGameRecord, username: String, isTR: Boolean) {
        if (!hasPermission(context)) return
        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_GAME_ID, game.id)
        }
        val pi = PendingIntent.getActivity(
            context,
            game.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val opp = if (game.whiteName.equals(username, ignoreCase = true)) game.blackName else game.whiteName
        val outcome = game.perspectiveResult(username, isTR)
        val title = if (isTR) "Maç Analize Hazır" else "Game Ready to Review"
        val body = if (isTR) {
            "$opp karşısındaki ${game.timeClass} maçın ($outcome) — incelemek için dokun."
        } else {
            "${game.timeClass.replaceFirstChar { it.uppercase() }} vs $opp ($outcome) — tap to review."
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(game.id.hashCode(), notif)
        } catch (_: SecurityException) {
        }
    }

    fun sendTestNotification(context: Context, isTR: Boolean) {
        if (!hasPermission(context)) return
        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_LATEST, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            9001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (isTR) "ChessReview Hazır" else "ChessReview Ready")
            .setContentText(if (isTR) "Bildirimler aktif! Dokunarak son maçını açabilirsin." else "Notifications are working! Tap to open your latest game.")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(9001, notif)
        } catch (_: SecurityException) {
        }
    }
}

class GameCheckWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("chessreview_prefs", Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean("notificationsEnabled", true)
        val username = prefs.getString("username", "")?.trim() ?: ""
        if (!enabled || username.isEmpty()) return Result.success()

        val langCode = prefs.getString("appLanguage", AppLanguage.AUTO.code) ?: AppLanguage.AUTO.code
        val isTR = when (langCode) {
            AppLanguage.TURKISH.code -> true
            AppLanguage.ENGLISH.code -> false
            else -> Locale.getDefault().language == "tr"
        }

        return try {
            val games = ChessComApi.fetchRecentGames(username, limit = 3, isTR = isTR)
            val latest = games.firstOrNull() ?: return Result.success()
            val lastId = prefs.getString("lastNotifiedGameId", null)
            if (lastId != latest.id) {
                prefs.edit().putString("lastNotifiedGameId", latest.id).apply()
                NotificationHelper.postNewGameNotification(applicationContext, latest, username, isTR)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
