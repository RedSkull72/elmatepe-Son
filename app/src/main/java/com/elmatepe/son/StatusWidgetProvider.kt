package com.elmatepe.son

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews

class StatusWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, StatusWidgetProvider::class.java))
            for (id in ids) updateSingle(context, mgr, id)
        }

        fun updateSingle(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_status_layout)
            views.setInt(R.id.status_widget_bg, "setColorFilter", Color.parseColor("#23262F"))

            val (pStatus, pBat, pChg) = WidgetData.loadPartnerStatus(context)
            val batLabel = when {
                pBat < 0 -> "🔋 --"
                pChg -> "⚡ %$pBat"
                pBat <= 15 -> "🪫 %$pBat"
                else -> "🔋 %$pBat"
            }

            views.setTextViewText(R.id.status_widget_text, pStatus.ifBlank { "🏠 Çevrimiçi" })
            views.setTextViewText(R.id.status_widget_battery, batLabel)
            views.setTextViewText(R.id.status_widget_sub, WidgetData.getFlowerInfo(context).first)

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", "shared")
            }
            val pi = PendingIntent.getActivity(context, appWidgetId + 500, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.status_widget_root, pi)
            mgr.updateAppWidget(appWidgetId, views)
        }
    }
}