package com.curlyahn.personalos.sync

import android.Manifest
import android.annotation.SuppressLint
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
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.curlyahn.personalos.App
import com.curlyahn.personalos.MainActivity
import com.curlyahn.personalos.R
import com.curlyahn.personalos.data.DateUtil
import com.curlyahn.personalos.data.Repository
import com.curlyahn.personalos.data.Schema
import com.curlyahn.personalos.data.of
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as App).repo
        if (repo.token.isBlank()) return Result.success()
        val ok = repo.sync()
        Notifier.checkDue(applicationContext, repo)
        return if (ok || runAttemptCount >= 3) Result.success() else Result.retry()
    }
}

object SyncScheduler {
    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Notion → 앱 자동 가져오기 (안드로이드 최소 주기 15분) */
    fun schedulePeriodic(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(network)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("periodic-sync", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** 앱에서 수정한 직후 Notion으로 전송 (연속 수정은 한 번에 묶음) */
    fun kick(ctx: Context) {
        val req = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(network)
            .setInitialDelay(2, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("kick-sync", ExistingWorkPolicy.REPLACE, req)
    }
}

/** 하루 한 번(오전 7시 이후) 오늘 마감인 할 일·과제 알림 */
object Notifier {
    private const val CHANNEL = "due"

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "마감 알림", NotificationManager.IMPORTANCE_DEFAULT))
    }

    @SuppressLint("MissingPermission")
    fun checkDue(ctx: Context, repo: Repository) {
        val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val today = DateUtil.today()
        if (prefs.getString("notified_day", "") == today.toString()) return
        if (LocalTime.now().hour < 7) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val all = repo.records.value
        val tasks = all.of(Schema.TASK).filter {
            it.get("STATUS") != "DONE" && DateUtil.parseDate(it.get("DUE DATE")) == today
        }
        val assigns = all.of(Schema.ASSIGN).filter {
            val d = DateUtil.parseDate(it.get("마감일"))
            !it.bool("완료") && d != null && !d.isBefore(today) && !d.isAfter(today.plusDays(1))
        }
        prefs.edit().putString("notified_day", today.toString()).apply()
        if (tasks.isEmpty() && assigns.isEmpty()) return

        val lines = tasks.map { "✅ " + it.get("TASK") } + assigns.map {
            val d = DateUtil.parseDate(it.get("마감일"))!!
            "📝 ${it.get("제목")} (${it.get("종류")} ${DateUtil.dday(d)})"
        }
        val style = NotificationCompat.InboxStyle()
        lines.take(6).forEach { style.addLine(it) }
        val intent = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("오늘 챙길 일 ${lines.size}개")
            .setContentText(lines.first())
            .setStyle(style)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(1, n)
    }
}
