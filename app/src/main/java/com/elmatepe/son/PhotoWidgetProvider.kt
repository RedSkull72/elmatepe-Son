package com.elmatepe.son

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews

class PhotoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, PhotoWidgetProvider::class.java))
            for (id in ids) updateSingle(context, mgr, id)
        }

        fun updateSingle(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_photo_layout)
            views.setInt(R.id.photo_widget_bg, "setColorFilter", Color.parseColor("#23262F"))

            val (photoB64, _) = WidgetData.loadInstantPhoto(context)
            val bmp = WidgetData.decodeBitmap(photoB64, roundedCorners = true, squareCrop = true)
            if (bmp != null) {
                views.setImageViewBitmap(R.id.photo_widget_img, bmp)
            } else {
                views.setImageViewResource(R.id.photo_widget_img, R.drawable.ic_elmatepe)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", "inbox")
            }
            val pi = PendingIntent.getActivity(context, appWidgetId + 900, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.photo_widget_root, pi)
            mgr.updateAppWidget(appWidgetId, views)
        }
    }
}