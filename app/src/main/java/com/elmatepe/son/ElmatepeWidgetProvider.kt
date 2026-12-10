package com.elmatepe.son

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import android.widget.RemoteViews

class ElmatepeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ElmatepeWidgetProvider::class.java))
            for (id in ids) updateSingle(context, mgr, id)
            StatusWidgetProvider.updateAll(context)
            PhotoWidgetProvider.updateAll(context)
        }

        private fun renderTextBitmap(context: Context, text: String, colorInt: Int, sizeSp: Float, fontKey: String): Bitmap? {
            if (text.isBlank()) return null
            val density = context.resources.displayMetrics.density
            val widthPx = (260 * density).toInt().coerceIn(480, 720)
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorInt
                textSize = sizeSp * density
                typeface = WidgetData.getTypeface(fontKey)
            }
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, widthPx)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.18f)
                .setIncludePad(false)
                .build()
            val heightPx = (layout.height + (12 * density).toInt()).coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.translate(0f, 6 * density)
            layout.draw(canvas)
            return bmp
        }

        fun updateSingle(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
            val data = WidgetData.loadIncoming(context)
            val views = RemoteViews(context.packageName, R.layout.widget_layout)

            val bgInt = try { Color.parseColor(data.bgColor) } catch (_: Exception) { Color.parseColor("#1E222D") }
            val fgInt = try { Color.parseColor(data.fgColor) } catch (_: Exception) { Color.WHITE }

            views.setInt(R.id.widget_bg_img, "setColorFilter", bgInt)
            views.setTextColor(R.id.widget_title, fgInt)
            views.setTextViewText(R.id.widget_title, data.title.ifBlank { "BAŞLIK" })

            views.setViewVisibility(
                R.id.widget_voice_badge,
                if (data.audioBase64.isNotBlank()) View.VISIBLE else View.GONE
            )
            views.setViewVisibility(
                R.id.widget_anim_badge,
                if (data.animation != "none" && data.animation.isNotBlank()) View.VISIBLE else View.GONE
            )

            val bmp = WidgetData.decodeBitmap(data.imageBase64, roundedCorners = true)
            val len = data.message.trim().length
            val sizeSp: Float
            if (bmp != null) {
                views.setImageViewBitmap(R.id.widget_image, bmp)
                views.setViewVisibility(R.id.widget_image, View.VISIBLE)
                views.setViewVisibility(R.id.spacer_top, View.GONE)
                views.setViewVisibility(R.id.spacer_bottom, View.GONE)
                sizeSp = if (len <= 30) 18f else 15f
            } else {
                views.setViewVisibility(R.id.widget_image, View.GONE)
                views.setViewVisibility(R.id.spacer_top, View.VISIBLE)
                views.setViewVisibility(R.id.spacer_bottom, View.VISIBLE)
                sizeSp = when {
                    len <= 20 -> 26f
                    len <= 55 -> 21f
                    else -> 17f
                }
            }

            val msgBmp = renderTextBitmap(context, data.message, fgInt, sizeSp, data.font)
            if (msgBmp != null) {
                views.setImageViewBitmap(R.id.widget_message_img, msgBmp)
                views.setViewVisibility(R.id.widget_message_img, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_message_img, View.GONE)
            }

            val countdownTxt = WidgetData.getHomecomingText(context)
            if (countdownTxt.isNotBlank()) {
                views.setTextViewText(R.id.widget_countdown, countdownTxt)
                views.setTextColor(R.id.widget_countdown, fgInt)
                views.setViewVisibility(R.id.widget_countdown, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_countdown, View.GONE)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", "inbox")
                putExtra("from_widget", true)
            }
            val pi = PendingIntent.getActivity(context, appWidgetId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            mgr.updateAppWidget(appWidgetId, views)
        }
    }
}