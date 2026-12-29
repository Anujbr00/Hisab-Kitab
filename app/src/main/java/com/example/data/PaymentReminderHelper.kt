package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import com.example.R
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

data class ReminderSummary(
    val senderName: String,
    val senderUpiId: String,
    val person: PersonEntity,
    val confirmedOwedToYou: Double,
    val pendingUnconfirmedAmount: Double,
    val pendingUnconfirmedCount: Int,
    val unpaidEntries: List<DebtEntity>
) {
    val hasReminder: Boolean
        get() = confirmedOwedToYou > 0L || pendingUnconfirmedCount > 0

    val headlineAmount: Double
        get() = if (confirmedOwedToYou > 0L) confirmedOwedToYou else pendingUnconfirmedAmount
}

fun buildReminderSummary(
    senderName: String,
    senderUpiId: String,
    person: PersonEntity,
    debts: List<DebtEntity>
): ReminderSummary {
    val personDebts = debts
        .filter { it.personId == person.id }
        .sortedByDescending { it.date + it.id }
    val stats = computePersonStats(person.id, debts)
    val confirmedOwed = stats.confirmed.coerceAtLeast(0.0)
    val unconfirmed = personDebts.filter {
        it.verifiedStatus == "pending" && (it.dir == "they_owe" || it.dir == "i_returned")
    }
    val unconfirmedTotal = unconfirmed.sumOf { minorUnits(it.amount) } / 100.0
    val unpaidEntries = personDebts.filter {
        it.dir == "they_owe" || (it.dir == "i_returned" && it.verifiedStatus == "pending")
    }
    return ReminderSummary(
        senderName = senderName.ifBlank { "HisabKitab" },
        senderUpiId = senderUpiId.trim(),
        person = person,
        confirmedOwedToYou = confirmedOwed,
        pendingUnconfirmedAmount = unconfirmedTotal,
        pendingUnconfirmedCount = unconfirmed.size,
        unpaidEntries = unpaidEntries
    )
}

object PaymentReminderHelper {
    const val CHANNEL_ID = "payment_reminders"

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

    fun sendAppUserNotification(context: Context, summary: ReminderSummary): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val parts = buildList {
            if (summary.confirmedOwedToYou > 0L) {
                add("${formatInr(summary.confirmedOwedToYou)} due to you")
            }
            if (summary.pendingUnconfirmedCount > 0) {
                val label = if (summary.pendingUnconfirmedCount == 1) "entry awaiting confirmation" else "entries awaiting confirmation"
                add("${summary.pendingUnconfirmedCount} $label (${formatInr(summary.pendingUnconfirmedAmount)})")
            }
        }
        val body = if (parts.isNotEmpty()) {
            "Reminder sent to ${summary.person.name}: ${parts.joinToString(" · ")}."
        } else {
            "Reminder sent to ${summary.person.name}."
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            summary.person.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Payment reminder · ${summary.person.name}")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return try {
            NotificationManagerCompat.from(context).notify(summary.person.id.hashCode(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(NotificationManager::class.java) ?: return
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Payment reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Reminders for pending dues and unconfirmed payments."
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    /** Renders a crisp high-resolution shareable PNG due card and returns its FileProvider URI. */
    fun renderReminderCardToUri(context: Context, summary: ReminderSummary): Uri? {
        val visibleEntries = summary.unpaidEntries.take(4)
        val extraCount = (summary.unpaidEntries.size - visibleEntries.size).coerceAtLeast(0)

        val width = 1080
        val baseHeight = 980
        val entryBlockH = if (visibleEntries.isEmpty()) 0 else 120 + visibleEntries.size * 116 + if (extraCount > 0) 56 else 0
        val upiH = if (summary.senderUpiId.isNotBlank()) 88 else 0
        val pendingH = if (summary.pendingUnconfirmedCount > 0) 90 else 0
        val height = (baseHeight + entryBlockH + upiH + pendingH).coerceAtLeast(980)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Deep obsidian gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.parseColor("#0B0C10"), Color.parseColor("#13151B"), Color.parseColor("#0B0C10")),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle emerald glow orb top right
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2234D399")
        }
        canvas.drawCircle(width - 110f, 120f, 240f, glowPaint)

        // Outer card container
        val cardRect = RectF(64f, 64f, width - 64f, height - 64f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#16181F")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A2E39")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)
        canvas.drawRoundRect(cardRect, 48f, 48f, borderPaint)

        val leftX = 124f
        val rightX = width - 124f
        var y = 160f

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FCA5A5")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("HisabKitab", leftX, y, brandPaint)

        // Status pill top right
        val pillRect = RectF(rightX - 280f, y - 44f, rightX, y + 16f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2B1418")
        }
        canvas.drawRoundRect(pillRect, 30f, 30f, pillPaint)
        canvas.drawText("Not yet returned", pillRect.centerX(), pillRect.centerY() + 10f, badgeTextPaint)

        y += 84f
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9BA1B0")
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val strongPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("PAYMENT REMINDER", leftX, y, mutedPaint.apply { textSize = 26f; letterSpacing = 0.08f })
        mutedPaint.letterSpacing = 0f
        mutedPaint.textSize = 32f

        y += 58f
        canvas.drawText("Hi ${summary.person.name},", leftX, y, strongPaint.apply { textSize = 48f })
        y += 48f
        canvas.drawText("Gentle reminder of your pending dues with ${summary.senderName}.", leftX, y, mutedPaint.apply { textSize = 30f })

        // Total due hero box
        y += 56f
        val heroRect = RectF(leftX, y, rightX, y + 210f)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#101218")
        }
        canvas.drawRoundRect(heroRect, 32f, 32f, heroPaint)
        canvas.drawRoundRect(heroRect, 32f, 32f, borderPaint)

        val heroLabel = if (summary.confirmedOwedToYou > 0L) "TOTAL AMOUNT DUE" else "AWAITING CONFIRMATION"
        canvas.drawText(heroLabel, leftX + 44f, y + 66f, mutedPaint.apply { textSize = 24f; letterSpacing = 0.08f })
        mutedPaint.letterSpacing = 0f

        val heroAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (summary.confirmedOwedToYou > 0L) Color.parseColor("#34D399") else Color.parseColor("#FBBF24")
            textSize = 86f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(formatInr(summary.headlineAmount), leftX + 44f, y + 162f, heroAmountPaint)
        y += 252f

        if (summary.pendingUnconfirmedCount > 0) {
            val warnRect = RectF(leftX, y, rightX, y + 72f)
            val warnBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2110") }
            val warnTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FBBF24")
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawRoundRect(warnRect, 20f, 20f, warnBg)
            val msg = if (summary.pendingUnconfirmedCount == 1) {
                "1 entry awaiting confirmation (${formatInr(summary.pendingUnconfirmedAmount)})"
            } else {
                "${summary.pendingUnconfirmedCount} entries awaiting confirmation (${formatInr(summary.pendingUnconfirmedAmount)})"
            }
            canvas.drawText(msg, leftX + 28f, warnRect.centerY() + 10f, warnTxt)
            y += 98f
        }

        // Breakdown of entries (date taken + reason + amount)
        if (visibleEntries.isNotEmpty()) {
            y += 24f
            canvas.drawText("DETAILS", leftX, y, mutedPaint.apply { textSize = 24f; letterSpacing = 0.08f })
            mutedPaint.letterSpacing = 0f
            y += 28f

            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#252833")
                strokeWidth = 2f
            }
            val amtRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 36f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 32f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#9BA1B0")
                textSize = 26f
            }

            visibleEntries.forEachIndexed { idx, entry ->
                y += 46f
                val entryTitle = entry.note.ifBlank {
                    if (entry.dir == "i_returned") "Payment returned (unconfirmed)" else "Amount lent"
                }.take(26)
                val statusTag = if (entry.verifiedStatus == "pending") " · Unconfirmed" else " · Not returned"
                canvas.drawText(entryTitle, leftX, y, notePaint)
                canvas.drawText(formatInr(abs(entry.amount)), rightX, y, amtRightPaint)
                y += 38f
                canvas.drawText("Taken on ${formatDisplayDate(entry.date)}$statusTag", leftX, y, datePaint)
                y += 30f
                if (idx < visibleEntries.lastIndex) {
                    canvas.drawLine(leftX, y, rightX, y, dividerPaint)
                }
            }
            if (extraCount > 0) {
                y += 36f
                canvas.drawText("+$extraCount more pending entries", leftX, y, datePaint)
            }
        }

        // UPI footer if present
        if (summary.senderUpiId.isNotBlank()) {
            val upiY = height - 210f
            val upiRect = RectF(leftX, upiY, rightX, upiY + 76f)
            val upiBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D212C") }
            val upiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#60A5FA")
                textSize = 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawRoundRect(upiRect, 22f, 22f, upiBg)
            canvas.drawText("Pay via UPI: ${summary.senderUpiId}", upiRect.centerX(), upiRect.centerY() + 10f, upiPaint)
        }

        // Footer signature
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6C7282")
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("From ${summary.senderName} · Shared via HisabKitab", width / 2f, height - 98f, footerPaint)

        return runCatching {
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val safeName = summary.person.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "contact" }
            val file = File(dir, "reminder_${safeName}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }
}
