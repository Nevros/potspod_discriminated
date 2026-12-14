package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.ble.ThresholdNotificationHelper
import com.example.data.local.PotsDatabase
import com.example.data.local.PotsLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home screen widget that records timestamped POTS trigger & symptom markers directly into
 * the local Room database in the background — without opening MainActivity.
 */
class QuickTriggerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        val lastStatus = prefs.getString(KEY_LAST_STATUS, "Tap any pill to log") ?: "Tap any pill to log"
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId, lastStatus)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_LOG_TRIGGER) {
            val triggerNote = intent.getStringExtra(EXTRA_TRIGGER_NOTE)?.trim().orEmpty()
            if (triggerNote.isEmpty()) return

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = PotsDatabase.getInstance(context.applicationContext)
                    val latestSensor = db.potsLogDao().getLatestSensorLog()
                    val now = System.currentTimeMillis()
                    val timeLabel = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(now))

                    val entity = PotsLogEntity(
                        ts = now,
                        time = timeLabel,
                        isTriggerOnly = true,
                        trigger = triggerNote,
                        bpm = latestSensor?.bpm ?: 0.0,
                        still = 1,
                        bat = latestSensor?.bat ?: 0,
                        outTempF = latestSensor?.outTempF,
                        humidity = latestSensor?.humidity,
                        pressure = latestSensor?.pressure
                    )
                    db.potsLogDao().insertLog(entity)

                    ThresholdNotificationHelper.triggerHaptic(context.applicationContext)

                    val shortLabel = triggerNote.substringBefore(" /")
                    val statusText = "✓ $shortLabel • $timeLabel"
                    refreshAllWidgets(context.applicationContext, statusText, isPreformatted = true)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_LOG_TRIGGER = "com.example.widget.ACTION_LOG_TRIGGER"
        const val EXTRA_TRIGGER_NOTE = "extra_trigger_note"
        private const val WIDGET_PREFS = "potspod_widget_prefs"
        private const val KEY_LAST_STATUS = "last_status"

        private val BUTTON_MAPPINGS = listOf(
            R.id.btn_trigger_dizzy to "Dizzy / Lightheaded",
            R.id.btn_trigger_stood_up to "Stood Up",
            R.id.btn_trigger_overheated to "Overheated / Hot",
            R.id.btn_trigger_fog to "Fatigue / Brain Fog",
            R.id.btn_trigger_heart_racing to "Heart Racing",
            R.id.btn_trigger_hydrated to "Hydrated / Salt"
        )

        fun refreshAllWidgets(
            context: Context,
            triggerOrStatus: String?,
            isPreformatted: Boolean = false
        ) {
            val statusText = when {
                triggerOrStatus == null -> "Tap any pill to log"
                isPreformatted -> triggerOrStatus
                else -> {
                    val timeLabel = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                    "✓ ${triggerOrStatus.substringBefore(" /")} • $timeLabel"
                }
            }

            context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_STATUS, statusText)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, QuickTriggerWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            for (id in ids) {
                updateSingleWidget(context, manager, id, statusText)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            statusText: String
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_triggers)
            views.setTextViewText(R.id.widget_status, statusText)

            // Tapping header opens the full app if desired
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_header, openAppPending)

            // Tapping any of the 6 preset trigger pills broadcasts silently to Room in background
            BUTTON_MAPPINGS.forEachIndexed { idx, (viewId, note) ->
                val triggerIntent = Intent(context, QuickTriggerWidgetProvider::class.java).apply {
                    action = ACTION_LOG_TRIGGER
                    putExtra(EXTRA_TRIGGER_NOTE, note)
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    100 + idx,
                    triggerIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(viewId, pending)
            }

            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
