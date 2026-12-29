package com.example.data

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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Periodically scans active subscriptions and unpaid EMI loans due soon (within 3 days or overdue)
 * and posts deduplicated local reminder notifications via Android WorkManager.
 * Uses zero exact-alarm permissions and persists across device reboots automatically.
 */
class BillReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefsRepo = UserPreferencesRepository(ctx)
        val userPrefs = prefsRepo.prefsFlow.first()
        CurrencyConfig.current = userPrefs.currency
        if (!userPrefs.autoBillReminders) return Result.success()
        if (!PaymentReminderHelper.hasNotificationPermission(ctx)) return Result.success()

        val account = prefsRepo.accountFlow.first()
        val db = HisabDatabase.getInstance(ctx, account)
        val dao = db.dao()

        val subs = dao.observeSubscriptions().first()
        val loans = dao.observeLoans().first()

        val sentPrefs = ctx.getSharedPreferences(SENT_PREFS_NAME, Context.MODE_PRIVATE)
        val sentKeys = sentPrefs.getStringSet(SENT_KEYS_PREF, emptySet())?.toMutableSet() ?: mutableSetOf()
        val newlySent = mutableListOf<String>()

        ensureChannel(ctx)

        subs.filter { !it.paused && it.currencyCode.isNotBlank() }.forEach { sub ->
            val days = daysUntilIso(sub.nextDue) ?: return@forEach
            if (days <= REMIND_WINDOW_DAYS) {
                val dedupKey = "sub_${sub.id}_${sub.nextDue}"
                if (dedupKey !in sentKeys) {
                    val title = "${sub.name} renewal ${duePhrase(days)}"
                    val body = "${formatInr(sub.amount, userPrefs.hideAmounts, cur = AppCurrency.entries.firstOrNull { it.code == sub.currencyCode } ?: userPrefs.currency)} due on ${formatDisplayDate(sub.nextDue)}."
                    if (postNotification(ctx, dedupKey.hashCode(), title, body)) {
                        sentKeys.add(dedupKey)
                        newlySent.add(dedupKey)
                    }
                }
            }
        }

        loans.filter { it.currencyCode.isNotBlank() }.forEach { loan ->
            val schedule = loan.schedule()
            val nextRow = schedule.rows.getOrNull(loan.paidCount) ?: return@forEach
            val days = daysUntilIso(nextRow.date) ?: return@forEach
            if (days <= REMIND_WINDOW_DAYS) {
                val dedupKey = "emi_${loan.id}_${nextRow.index}_${nextRow.date}"
                if (dedupKey !in sentKeys) {
                    val title = "${loan.name} EMI #${nextRow.index} ${duePhrase(days)}"
                    val body = "${formatInr(nextRow.emi - loan.installmentPaid, userPrefs.hideAmounts, cur = AppCurrency.entries.firstOrNull { it.code == loan.currencyCode } ?: userPrefs.currency)} due on ${formatDisplayDate(nextRow.date)}."
                    if (postNotification(ctx, dedupKey.hashCode(), title, body)) {
                        sentKeys.add(dedupKey)
                        newlySent.add(dedupKey)
                    }
                }
            }
        }

        if (newlySent.isNotEmpty()) {
            // Keep dedup set compact (latest 150 entries)
            val trimmed = if (sentKeys.size > 150) sentKeys.toList().takeLast(150).toSet() else sentKeys
            sentPrefs.edit().putStringSet(SENT_KEYS_PREF, trimmed).apply()
        }

        return Result.success()
    }

    private fun duePhrase(days: Int): String = when {
        days < 0 -> "overdue"
        days == 0 -> "due today"
        days == 1 -> "due tomorrow"
        else -> "due in ${days}d"
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(NotificationManager::class.java) ?: return
            if (mgr.getNotificationChannel(PaymentReminderHelper.CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    PaymentReminderHelper.CHANNEL_ID,
                    "Payment reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Automatic reminders for upcoming EMIs, subscriptions, and pending dues."
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    private fun postNotification(context: Context, id: Int, title: String, body: String): Boolean {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, PaymentReminderHelper.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return try {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "hisab_auto_bill_reminders"
        private const val SENT_PREFS_NAME = "bill_reminder_sent_keys"
        private const val SENT_KEYS_PREF = "sent_keys"
        private const val REMIND_WINDOW_DAYS = 3

        fun sync(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (enabled) {
                val req = PeriodicWorkRequestBuilder<BillReminderWorker>(12, TimeUnit.HOURS).build()
                wm.enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    req
                )
            } else {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }
    }
}
