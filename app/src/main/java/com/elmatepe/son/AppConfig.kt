package com.elmatepe.son

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.database.FirebaseDatabase

object AppConfig {
    val IS_SON = true
    val SEND_WIDGET_NODE = if (IS_SON) "elmatepe_widget_mom" else "elmatepe_widget_son"
    val RECV_WIDGET_NODE = if (IS_SON) "elmatepe_widget_son" else "elmatepe_widget_mom"
    val PHOTO_SEND_NODE = if (IS_SON) "elmatepe_gallery/photo_mom" else "elmatepe_gallery/photo_son"
    val PHOTO_RECV_NODE = if (IS_SON) "elmatepe_gallery/photo_son" else "elmatepe_gallery/photo_mom"
    const val HOMECOMING_NODE = "elmatepe_gallery/homecoming"
    val MY_STATUS_NODE = if (IS_SON) "elmatepe_status_son" else "elmatepe_status_mom"
    val PARTNER_STATUS_NODE = if (IS_SON) "elmatepe_status_mom" else "elmatepe_status_son"
    val SEND_EVENT_NODE = if (IS_SON) "elmatepe_events_mom" else "elmatepe_events_son"
    val RECV_EVENT_NODE = if (IS_SON) "elmatepe_events_son" else "elmatepe_events_mom"
    const val FLOWER_NODE = "elmatepe_flower"

    val PREFS_PIN = if (IS_SON) "elmatepe_son_pin" else "elmatepe_mom_pin"
    val PREFS_DATA = if (IS_SON) "elmatepe_son_data" else "elmatepe_mom_data"
    val DEFAULT_TAB = if (IS_SON) 0 else 1
    val WHO_LABEL = if (IS_SON) "İrfan" else "Annen"
    val PARTNER_LABEL = if (IS_SON) "Annen" else "İrfan"

    val RING_BUTTON_LABEL = if (IS_SON) "🔔 Annem telefonuna baksın" else "🔔 İrfan telefonuna bak"
    val ALARM_TITLE = if (IS_SON) "İrfan telefonuna bak!" else "Anne telefonuna bak!"
    val ALARM_SUBTITLE = if (IS_SON) "Annen sana ulaşmaya çalışıyor ❤️" else "İrfan sana ulaşmaya çalışıyor ❤️"

    val STATUS_OPTIONS = if (IS_SON) {
        listOf("🎓 Kampüste", "🏠 Teyzesinde", "🚶 Dışarıda", "📚 Dersteyim", "🍽️ Yemek yedim", "🚌 Yoldayım", "😴 Uyuyorum")
    } else {
        listOf("🏠 Evdeyim", "🛒 Çarşıdayım", "🍳 Yemek yapıyorum", "☕ Dinleniyorum", "🚶 Yürüyüşteyim", "🚌 Yoldayım", "😴 Uyuyorum")
    }

    val QUICK_REPLIES = if (IS_SON) {
        listOf("❤️ Tamam anneciğim", "📞 Müsait olunca ararım", "👍 İyiyim, merak etme")
    } else {
        listOf("📞 Müsait olunca ara", "💐 Dikkat et kendine", "❤️ Aferin oğlum")
    }

    fun ensureFirebase(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setApiKey("AIzaSyC0v5GzJLZ1E0FsmU4TJfztBnxjCsVgxe0")
                .setApplicationId("1:1015974172861:web:d30546189b1003bcbfbfd4")
                .setDatabaseUrl("https://capibara-e1188-default-rtdb.europe-west1.firebasedatabase.app")
                .setProjectId("capibara-e1188")
                .build()
            FirebaseApp.initializeApp(context, options)
        }
    }

    fun getSavedPin(context: Context): String {
        return context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
            .getString("saved_pin", "") ?: ""
    }

    fun savePin(context: Context, pin: String) {
        context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
            .edit().putString("saved_pin", pin).apply()
        pushBatteryNow(context)
    }

    fun readBattery(context: Context): Pair<Int, Boolean> {
        try {
            val intent = context.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                if (level >= 0 && scale > 0) {
                    return ((level * 100) / scale) to charging
                }
            }
        } catch (_: Exception) {}
        return try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            val chg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) bm?.isCharging ?: false else false
            cap to chg
        } catch (_: Exception) {
            -1 to false
        }
    }

    fun pushBatteryNow(context: Context) {
        val pin = getSavedPin(context)
        if (pin.isBlank()) return
        val (pct, charging) = readBattery(context)
        if (pct < 0) return
        ensureFirebase(context)
        FirebaseDatabase.getInstance().getReference(MY_STATUS_NODE)
            .updateChildren(
                mapOf(
                    "battery" to pct,
                    "charging" to charging,
                    "pin" to pin,
                    "updatedAt" to System.currentTimeMillis()
                )
            )
    }
}