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
import org.json.JSONArray

data class WidgetData(
    val title: String = "ELMATEPE",
    val message: String = "Henüz mesaj gelmedi ❤️",
    val imageBase64: String = "",
    val audioBase64: String = "",
    val animation: String = "none",
    val bgColor: String = "#23262F",
    val fgColor: String = "#F8FAFC",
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
            if (data.imageBase64.isNotBlank()) {
                edit.putString("lastPhotoBase64", data.imageBase64)
                edit.putLong("lastPhotoAt", System.currentTimeMillis())
            }
            edit.apply()
        }

        fun loadIncoming(context: Context): WidgetData {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            return WidgetData(
                title = p.getString("title", "ELMATEPE") ?: "ELMATEPE",
                message = p.getString("message", "Henüz mesaj gelmedi ❤️") ?: "",
                imageBase64 = p.getString("imageBase64", "") ?: "",
                audioBase64 = p.getString("audioBase64", "") ?: "",
                animation = p.getString("animation", "none") ?: "none",
                bgColor = p.getString("bgColor", "#23262F") ?: "#23262F",
                fgColor = p.getString("fgColor", "#F8FAFC") ?: "#F8FAFC",
                font = p.getString("font", "default") ?: "default",
                updatedAt = p.getLong("updatedAt", 0L)
            )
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

        fun saveGallery(context: Context, photos: List<String>) {
            val arr = JSONArray()
            photos.takeLast(8).forEach { arr.put(it) }
            context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
                .putString("galleryJson", arr.toString())
                .apply()
        }

        fun loadGallery(context: Context): List<String> {
            val raw = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
                .getString("galleryJson", "[]") ?: "[]"
            return try {
                val arr = JSONArray(raw)
                val out = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "")
                    if (s.isNotBlank()) out.add(s)
                }
                out
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun isNostalgiaEnabled(context: Context): Boolean {
            return context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
                .getBoolean("nostalgiaEnabled", true)
        }

        fun setNostalgiaEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
                .putBoolean("nostalgiaEnabled", enabled)
                .apply()
        }

        fun getFramePhoto(context: Context): String {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            val lastPhoto = p.getString("lastPhotoBase64", "") ?: ""
            val lastPhotoAt = p.getLong("lastPhotoAt", 0L)
            val gallery = loadGallery(context)
            if (lastPhoto.isNotBlank() && System.currentTimeMillis() - lastPhotoAt < 12 * 3600_000L) {
                return lastPhoto
            }
            if (isNostalgiaEnabled(context) && gallery.size >= 2) {
                val dayIndex = ((System.currentTimeMillis() / 86_400_000L) % gallery.size).toInt()
                return gallery[dayIndex]
            }
            return if (lastPhoto.isNotBlank()) lastPhoto else gallery.lastOrNull() ?: ""
        }

        fun getTypeface(fontKey: String): Typeface {
            return when (fontKey) {
                "cursive" -> Typeface.create("cursive", Typeface.BOLD)
                "serif" -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
                "mono" -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                else -> Typeface.DEFAULT_BOLD
            }
        }

        fun decodeBitmap(base64Str: String, roundedCorners: Boolean = false): Bitmap? {
            if (base64Str.isBlank()) return null
            return try {
                val clean = base64Str.substringAfter(",")
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                val scaled = if (raw.width > 480 || raw.height > 480) {
                    val ratio = minOf(480f / raw.width, 480f / raw.height)
                    Bitmap.createScaledBitmap(raw, (raw.width * ratio).toInt(), (raw.height * ratio).toInt(), true)
                } else raw
                if (!roundedCorners) return scaled
                val out = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                val rect = Rect(0, 0, scaled.width, scaled.height)
                canvas.drawRoundRect(RectF(rect), 36f, 36f, paint)
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                canvas.drawBitmap(scaled, rect, rect, paint)
                out
            } catch (_: Exception) {
                null
            }
        }
    }
}