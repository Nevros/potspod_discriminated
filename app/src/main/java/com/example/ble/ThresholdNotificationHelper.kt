package com.example.ble

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Manages the ongoing silent BLE foreground channel and high-priority local threshold alert notifications.
 */
object ThresholdNotificationHelper {

    const val CHANNEL_BLE_FOREGROUND = "potspod_ble_sync_channel"
    const val CHANNEL_THRESHOLD_ALERTS = "potspod_threshold_alerts_channel"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val syncChannel = NotificationChannel(
            CHANNEL_BLE_FOREGROUND,
            "POTS Pod Background Monitor",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent status notification while continuously scanning or connected to laurs_pots_pod."
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_THRESHOLD_ALERTS,
            "POTS & Vital Threshold Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "High-priority alerts when Heart Rate, Stand Jump ΔBPM, SpO2, or Pod Battery crosses your defined limits."
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 260, 140, 260)
        }

        nm.createNotificationChannel(syncChannel)
        nm.createNotificationChannel(alertChannel)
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

    fun dispatchThresholdNotification(
        context: Context,
        event: ThresholdAlertEvent
    ): Boolean {
        ensureChannels(context)
        triggerHaptic(context)

        if (!hasNotificationPermission(context)) {
            return false
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            event.type.notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_THRESHOLD_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(event.title)
            .setContentText(event.detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(event.detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(event.type.notificationId, notification)
        return true
    }

    fun triggerHaptic(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 220), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Vibrator::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(
                        VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 220), -1)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(250L)
                }
            }
        }
    }
}
