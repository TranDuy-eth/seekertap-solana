package com.seekertap.solana

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

data class PriceAlertRule(
    val id: String,
    val symbol: String,
    val mint: String,
    val condition: String,
    val thresholdValue: Double,
    val active: Boolean = true,
)

object AlertNotifications {
    private const val CHANNEL_ID = "seekertap_alerts"
    private const val WORK_NAME = "seekertap_price_watcher"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SeekerTap Price & Liquidity Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description =
                    "Real-time CoinGecko token price and Solana liquidity alerts with one-tap Tap & Pay checkout"
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    fun sendPushAlert(
        context: Context,
        title: String,
        body: String,
        mint: String,
    ) {
        ensureChannel(context)
        val deepLinkIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("seekertap://alert?mint=$mint"),
            context,
            MainActivity::class.java,
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            mint.hashCode(),
            deepLinkIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_more)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(
                android.R.drawable.ic_menu_send,
                "Open Tap & Pay",
                pendingIntent,
            )
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(mint.hashCode(), notification)
    }

    fun scheduleBackgroundWatcher(context: Context) {
        val workRequest = PeriodicWorkRequestBuilder<AlertCheckWorker>(
            15,
            TimeUnit.MINUTES,
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest,
        )
    }
}

class AlertCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("seekertap_alerts", Context.MODE_PRIVATE)
        val watchedMint = prefs.getString("watched_mint", "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263")
            ?: return Result.success()
        val targetMinLiquidity = prefs.getFloat("min_liquidity_usd", 25000f).toDouble()

        val inspect = SeekerTapRepository.inspectToken(watchedMint).getOrNull()
        if (inspect != null) {
            SeekerTapWidgetProvider.saveSnapshotAndRefresh(
                context = applicationContext,
                headline = "${inspect.symbol}: $${String.format(java.util.Locale.US, "%.6f", inspect.priceUsd)}",
                subtext = "24h ${inspect.change24hPct}% · Liq $${inspect.liquidityUsd.toInt()} · Powered by CoinGecko API",
            )
            if (inspect.liquidityUsd in 1.0..targetMinLiquidity) {
                AlertNotifications.sendPushAlert(
                    context = applicationContext,
                    title = "Liquidity Guardrail: ${inspect.symbol}",
                    body = "Pool liquidity $${inspect.liquidityUsd.toInt()} crossed threshold. Tap to inspect.",
                    mint = inspect.address,
                )
            }
        }
        return Result.success()
    }
}
