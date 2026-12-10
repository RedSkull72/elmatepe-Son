package com.elmatepe.son

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.util.Base64
import java.util.Calendar

data class WidgetData(
    val title: String = "BAŞLIK",
    val message: String = "Henüz mesaj gelmedi ❤️",
    val imageBase64: String = "",
    val audioBase64: String = "",
    val animation: String = "none",
    val bgColor: String = "#1E222D",
    val fgColor: String = "#FFFFFF",
    val font: String = "default",
    val updatedAt: Long = 0L
) {
    companion object {
        fun saveIncoming(context: Context, data: WidgetData) {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            val edit = p.edit()
                .putString("title", data.title)
                .putString("message", data.message)
                .putString("imageBase64", data.imageBase64)
                .putString("audioBase64", data.audioBase64)
                .putString("animation", data.animation)
                .putString("bgColor", data.bgColor)
                .putString("fgColor", data.fgColor)
                .putString("font", data.font)
                .putLong("updatedAt", data.updatedAt)
            if (data.imageBase64.isNotBlank() && p.getString("instantPhotoBase64", "").isNullOrBlank()) {
                edit.putString("instantPhotoBase64", data.imageBase64)
            }
            edit.apply()
        }

        fun loadIncoming(context: Context): WidgetData {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            return WidgetData(
                title = p.getString("title", "BAŞLIK") ?: "BAŞLIK",
                message = p.getString("message", "Henüz mesaj gelmedi ❤️") ?: "",
                imageBase64 = p.getString("imageBase64", "") ?: "",
                audioBase64 = p.getString("audioBase64", "") ?: "",
                animation = p.getString("animation", "none") ?: "none",
                bgColor = p.getString("bgColor", "#1E222D") ?: "#1E222D",
                fgColor = p.getString("fgColor", "#FFFFFF") ?: "#FFFFFF",
                font = p.getString("font", "default") ?: "default",
                updatedAt = p.getLong("updatedAt", 0L)
            )
        }

        fun saveInstantPhoto(context: Context, base64: String, ts: Long) {
            context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
                .putString("instantPhotoBase64", base64)
                .putLong("instantPhotoTs", ts)
                .apply()
        }

        fun loadInstantPhoto(context: Context): Pair<String, Long> {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            return (p.getString("instantPhotoBase64", "") ?: "") to p.getLong("instantPhotoTs", 0L)
        }

        fun saveHomecomingDate(context: Context, millis: Long) {
            context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
                .putLong("homecomingMillis", millis)
                .apply()
        }

        fun getHomecomingText(context: Context): String {
            val targetMillis = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
                .getLong("homecomingMillis", 0L)
            if (targetMillis <= 0L) return ""
            val today = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val target = Calendar.getInstance().apply {
                timeInMillis = targetMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val diffDays = ((target.timeInMillis - today.timeInMillis) / 86_400_000L).toInt()
            return when {
                diffDays > 0 -> "🏡 Eve dönüşe $diffDays gün kaldı"
                diffDays == 0 -> "🎉 Bugün eve geliyorum!"
                else -> ""
            }
        }

        fun savePartnerStatus(context: Context, status: String, battery: Int, charging: Boolean) {
            context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
                .putString("partnerStatus", status)
                .putInt("partnerBattery", battery)
                .putBoolean("partnerCharging", charging)
                .apply()
        }

        fun loadPartnerStatus(context: Context): Triple<String, Int, Boolean> {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            return Triple(
                p.getString("partnerStatus", "") ?: "",
                p.getInt("partnerBattery", -1),
                p.getBoolean("partnerCharging", false)
            )
        }

        fun saveFlowerState(context: Context, lastWateredAt: Long, count: Int, byWho: String) {
            context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
                .putLong("flowerWateredAt", lastWateredAt)
                .putInt("flowerCount", count)
                .putString("flowerBy", byWho)
                .apply()
        }

        fun getFlowerInfo(context: Context): Triple<String, Int, String> {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            val last = p.getLong("flowerWateredAt", 0L)
            val count = p.getInt("flowerCount", 0)
            val byWho = p.getString("flowerBy", "") ?: ""
            if (last <= 0L) return Triple("🌱 Su Bekliyor 💧", count, byWho)
            val hours = (System.currentTimeMillis() - last) / 3600_000L
            val label = when {
                hours < 8 -> "🌺 Çiçek Çok Canlı 💧"
                hours < 20 -> "🌷 Çiçek Keyifli 🌿"
                else -> "🥀 Su Bekliyor 💧"
            }
            return Triple(label, count, byWho)
        }

        fun getTypeface(fontKey: String): Typeface {
            return when (fontKey) {
                "cursive" -> Typeface.create("cursive", Typeface.BOLD)
                "serif" -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
                "mono" -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                else -> Typeface.DEFAULT_BOLD
            }
        }

        fun roundBitmap(src: Bitmap, radiusPx: Float = 36f): Bitmap {
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, src.width, src.height)
            canvas.drawRoundRect(RectF(rect), radiusPx, radiusPx, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(src, rect, rect, paint)
            return out
        }

        fun centerCropSquare(src: Bitmap): Bitmap {
            val size = minOf(src.width, src.height)
            val x = (src.width - size) / 2
            val y = (src.height - size) / 2
            return Bitmap.createBitmap(src, x, y, size, size)
        }

        fun decodeBitmap(base64Str: String, roundedCorners: Boolean = false, squareCrop: Boolean = false): Bitmap? {
            if (base64Str.isBlank()) return null
            return try {
                val clean = base64Str.substringAfter(",")
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                val cropped = if (squareCrop) centerCropSquare(raw) else raw
                val scaled = if (cropped.width > 480 || cropped.height > 480) {
                    val ratio = minOf(480f / cropped.width, 480f / cropped.height)
                    Bitmap.createScaledBitmap(cropped, (cropped.width * ratio).toInt().coerceAtLeast(1), (cropped.height * ratio).toInt().coerceAtLeast(1), true)
                } else cropped
                if (!roundedCorners) scaled else roundBitmap(scaled, 36f)
            } catch (_: Exception) {
                null
            }
        }
    }
}