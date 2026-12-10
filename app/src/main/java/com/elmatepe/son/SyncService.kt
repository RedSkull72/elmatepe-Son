package com.elmatepe.son

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.util.function.Consumer

class SyncService : Service() {

    companion object {
        const val ACTION_STOP_ALARM = "com.elmatepe.ACTION_STOP_ALARM"
        @Volatile var isAlarmRinging: Boolean = false
        var onAlarmStopped: (() -> Unit)? = null
        var onDataUpdated: (() -> Unit)? = null
        private var activeInstance: SyncService? = null

        fun stopAlarmAndAck(context: Context) {
            val svc = activeInstance
            if (svc != null) {
                svc.stopAlarmInternal(sendAck = true)
            } else {
                isAlarmRinging = false
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                mgr.cancel(888)
                sendLookedAck(context)
                onAlarmStopped?.invoke()
                onDataUpdated?.invoke()
            }
        }

        private fun sendLookedAck(context: Context) {
            val pin = AppConfig.getSavedPin(context)
            if (pin.isBlank()) return
            AppConfig.ensureFirebase(context)
            FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
                .setValue(mapOf("type" to "looked_phone", "ts" to System.currentTimeMillis(), "pin" to pin))
        }

        fun evaluateZone(context: Context, loc: Location): Pair<String, String> {
            val prefs = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            val campLat = prefs.getFloat("campus_lat", 0f).toDouble()
            val campLng = prefs.getFloat("campus_lng", 0f).toDouble()
            val auntLat = prefs.getFloat("aunt_lat", 0f).toDouble()
            val auntLng = prefs.getFloat("aunt_lng", 0f).toDouble()
            val dist = FloatArray(1)

            if (campLat != 0.0 || campLng != 0.0) {
                Location.distanceBetween(loc.latitude, loc.longitude, campLat, campLng, dist)
                if (dist[0] <= 400f) return "campus" to "🎓 Kampüste"
            }
            if (auntLat != 0.0 || auntLng != 0.0) {
                Location.distanceBetween(loc.latitude, loc.longitude, auntLat, auntLng, dist)
                if (dist[0] <= 200f) return "aunt" to "🏠 Teyzesinde"
            }
            return "outside" to "🚶 Dışarıda"
        }

        @SuppressLint("MissingPermission")
        fun getBestCachedLocation(context: Context): Location? {
            return try {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val providers = listOf(
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
                )
                var best: Location? = null
                for (p in providers) {
                    val loc = try { lm.getLastKnownLocation(p) } catch (_: Exception) { null }
                    if (loc != null && (best == null || loc.time > best.time)) {
                        best = loc
                    }
                }
                best
            } catch (_: Exception) {
                null
            }
        }
    }

    private var inboxListener: ValueEventListener? = null
    private var instantPhotoListener: ValueEventListener? = null
    private var homecomingListener: ValueEventListener? = null
    private var partnerStatusListener: ValueEventListener? = null
    private var flowerListener: ValueEventListener? = null
    private var eventListener: ValueEventListener? = null

    private var lastPushedBat = -1
    private var lastPushedCharging = false

    private val geoHandler = Handler(Looper.getMainLooper())
    private val alarmHandler = Handler(Looper.getMainLooper())
    private var alarmPlayer: MediaPlayer? = null
    private var alarmVolume = 0.25f

    private val alarmPulseRunnable = object : Runnable {
        override fun run() {
            if (!isAlarmRinging) return
            alarmVolume = (alarmVolume + 0.12f).coerceAtMost(1.0f)
            try { alarmPlayer?.setVolume(alarmVolume, alarmVolume) } catch (_: Exception) {}
            pulseAlarmVibration()
            alarmHandler.postDelayed(this, 900L)
        }
    }

    private val geoCheckRunnable = object : Runnable {
        override fun run() {
            if (AppConfig.IS_SON) checkControlledGeofence()
            geoHandler.postDelayed(this, 480_000L)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            if (level < 0 || scale <= 0) return
            val pct = (level * 100) / scale
            val chg = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            if (lastPushedBat < 0 || kotlin.math.abs(pct - lastPushedBat) >= 2 || chg != lastPushedCharging) {
                pushBattery(pct, chg)
            }
            checkLowBatteryNotice(pct, chg)
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        AppConfig.ensureFirebase(this)
        try {
            registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALARM) {
            stopAlarmInternal(sendAck = true)
            return START_STICKY
        }
        startForegroundNotif()
        val (p, c) = AppConfig.readBattery(this)
        if (p >= 0 && lastPushedBat < 0) pushBattery(p, c)
        if (p >= 0) checkLowBatteryNotice(p, c)
        attachListeners()
        if (AppConfig.IS_SON) {
            geoHandler.removeCallbacks(geoCheckRunnable)
            geoHandler.postDelayed(geoCheckRunnable, 5_000L)
        }
        return START_STICKY
    }

    private fun checkLowBatteryNotice(pct: Int, chg: Boolean) {
        if (!AppConfig.IS_SON) return
        val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
        if (chg || pct >= 20) {
            if (prefs.getBoolean("low_bat_alert_sent", false)) {
                prefs.edit().putBoolean("low_bat_alert_sent", false).apply()
            }
            return
        }
        if (pct in 1..12 && !prefs.getBoolean("low_bat_alert_sent", false)) {
            val pin = AppConfig.getSavedPin(this)
            if (pin.isBlank()) return
            prefs.edit().putBoolean("low_bat_alert_sent", true).apply()
            FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
                .setValue(mapOf("type" to "low_battery", "msg" to pct.toString(), "ts" to System.currentTimeMillis(), "pin" to pin))
        }
    }

    private fun startForegroundNotif() {
        val chSync = "elmatepe_sync"
        val chAlert = "elmatepe_alerts"
        val chRing = "elmatepe_ring_v2"
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            mgr.createNotificationChannel(NotificationChannel(chSync, "Elmatepe Bağlantısı", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
            mgr.createNotificationChannel(NotificationChannel(chAlert, "Elmatepe Bildirimleri", NotificationManager.IMPORTANCE_HIGH))
            mgr.createNotificationChannel(NotificationChannel(chRing, "Telefonuna Bak Alarmı", NotificationManager.IMPORTANCE_HIGH).apply {
                setBypassDnd(true)
                enableVibration(true)
            })
        }

        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, chSync)
            .setContentTitle("Elmatepe")
            .setContentText("Canlı bağlantı aktif")
            .setSmallIcon(R.drawable.ic_elmatepe)
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .build()

        val fgId = if (AppConfig.IS_SON) 201 else 202
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(fgId, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(fgId, notif)
        }
    }

    private fun showAlert(text: String) {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val pi = PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java).apply { putExtra("open_tab", "inbox") },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, "elmatepe_alerts")
            .setContentTitle("Elmatepe ❤️")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(R.drawable.ic_elmatepe)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        mgr.notify((System.currentTimeMillis() % 10000).toInt() + 300, notif)
    }

    private fun startAlarmNow() {
        stopAlarmInternal(sendAck = false)
        isAlarmRinging = true
        alarmVolume = 0.25f

        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val curVol = am.getStreamVolume(AudioManager.STREAM_ALARM)
            if (curVol < maxVol / 2) {
                am.setStreamVolume(AudioManager.STREAM_ALARM, (maxVol * 0.75f).toInt().coerceAtLeast(1), 0)
            }
        } catch (_: Exception) {}

        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            alarmPlayer = MediaPlayer().apply {
                setDataSource(this@SyncService, uri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                prepare()
                setVolume(alarmVolume, alarmVolume)
                start()
            }
            alarmHandler.post(alarmPulseRunnable)
            alarmHandler.postDelayed({ if (isAlarmRinging) stopAlarmInternal(sendAck = false) }, 90_000L)
        } catch (_: Exception) {}

        val ringIntent = Intent(this, RingAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val ringPi = PendingIntent.getActivity(this, 88, ringIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stopIntent = Intent(this, SyncService::class.java).apply { action = ACTION_STOP_ALARM }
        val stopPi = PendingIntent.getService(this, 89, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(this, "elmatepe_ring_v2")
            .setContentTitle("🔔 ${AppConfig.ALARM_TITLE}")
            .setContentText(AppConfig.ALARM_SUBTITLE)
            .setSmallIcon(R.drawable.ic_elmatepe)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(ringPi)
            .setFullScreenIntent(ringPi, true)
            .addAction(0, "🔕 Alarmı Sustur", stopPi)
            .build()
        mgr.notify(888, notif)

        try { startActivity(ringIntent) } catch (_: Exception) {}
        onDataUpdated?.invoke()
    }

    private fun pulseAlarmVibration() {
        val pattern = longArrayOf(0, 260, 140, 260)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createWaveform(pattern, -1))
                }
            }
        } catch (_: Exception) {}
    }

    private fun stopAlarmInternal(sendAck: Boolean) {
        val wasRinging = isAlarmRinging
        isAlarmRinging = false
        alarmHandler.removeCallbacksAndMessages(null)
        try {
            alarmPlayer?.stop()
            alarmPlayer?.release()
        } catch (_: Exception) {}
        alarmPlayer = null

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.cancel()
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.cancel()
            }
        } catch (_: Exception) {}

        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.cancel(888)

        if (sendAck && wasRinging) {
            sendLookedAck(this)
        }
        onAlarmStopped?.invoke()
        onDataUpdated?.invoke()
    }

    private fun pushBattery(pct: Int, chg: Boolean) {
        val pin = AppConfig.getSavedPin(this)
        if (pin.isBlank()) return
        FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE)
            .updateChildren(mapOf("battery" to pct, "charging" to chg, "pin" to pin, "updatedAt" to System.currentTimeMillis()))
            .addOnSuccessListener {
                lastPushedBat = pct
                lastPushedCharging = chg
            }
    }

    @SuppressLint("MissingPermission")
    private fun checkControlledGeofence() {
        val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("auto_geo_enabled", false)) return

        val fineOk = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseOk = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fineOk && !coarseOk) return

        val hasCampus = prefs.getFloat("campus_lat", 0f) != 0f
        val hasAunt = prefs.getFloat("aunt_lat", 0f) != 0f
        if (!hasCampus && !hasAunt) return

        val applyLocation: (Location) -> Unit = { loc ->
            val (zoneKey, statusLabel) = evaluateZone(this, loc)
            val lastZone = prefs.getString("last_geo_zone", "") ?: ""
            if (zoneKey != lastZone) {
                prefs.edit().putString("last_geo_zone", zoneKey).putString("last_geo_label", statusLabel).apply()
                val pin = AppConfig.getSavedPin(this)
                if (pin.isNotBlank()) {
                    FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE)
                        .updateChildren(mapOf("status" to statusLabel, "pin" to pin, "updatedAt" to System.currentTimeMillis()))
                }
                onDataUpdated?.invoke()
            }
        }

        val cached = getBestCachedLocation(this)
        if (cached != null && System.currentTimeMillis() - cached.time < 300_000L) {
            applyLocation(cached)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val provider = when {
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                    lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                    else -> null
                }
                if (provider != null) {
                    lm.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(this), Consumer { fresh ->
                        if (fresh != null) applyLocation(fresh) else if (cached != null) applyLocation(cached)
                    })
                    return
                }
            } catch (_: Exception) {}
        }

        if (cached != null) applyLocation(cached)
    }

    private fun attachListeners() {
        val db = FirebaseDatabase.getInstance()

        if (inboxListener == null) {
            inboxListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    val data = WidgetData(
                        title = snapshot.child("title").getValue(String::class.java) ?: "BAŞLIK",
                        message = snapshot.child("message").getValue(String::class.java) ?: "",
                        imageBase64 = snapshot.child("imageBase64").getValue(String::class.java) ?: "",
                        audioBase64 = snapshot.child("audioBase64").getValue(String::class.java) ?: "",
                        animation = snapshot.child("animation").getValue(String::class.java) ?: "none",
                        bgColor = snapshot.child("bgColor").getValue(String::class.java) ?: "#1E222D",
                        fgColor = snapshot.child("fgColor").getValue(String::class.java) ?: "#FFFFFF",
                        font = snapshot.child("font").getValue(String::class.java) ?: "default",
                        updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
                    )
                    val prev = WidgetData.loadIncoming(this@SyncService)
                    WidgetData.saveIncoming(this@SyncService, data)
                    ElmatepeWidgetProvider.updateAll(this@SyncService)
                    if (data.updatedAt > prev.updatedAt && prev.updatedAt > 0L) {
                        val preview = if (data.audioBase64.isNotBlank()) "Yeni sesli not 🔊" else data.message.ifBlank { "Yeni mesaj 💌" }
                        showAlert("${AppConfig.PARTNER_LABEL}: $preview")
                    }
                    onDataUpdated?.invoke()
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.RECV_WIDGET_NODE).addValueEventListener(inboxListener!!)
        }

        if (instantPhotoListener == null) {
            instantPhotoListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    val b64 = snapshot.child("imageBase64").getValue(String::class.java) ?: ""
                    val ts = snapshot.child("ts").getValue(Long::class.java) ?: 0L
                    if (b64.isBlank()) return
                    val (_, prevTs) = WidgetData.loadInstantPhoto(this@SyncService)
                    WidgetData.saveInstantPhoto(this@SyncService, b64, ts)
                    PhotoWidgetProvider.updateAll(this@SyncService)
                    if (ts > prevTs && prevTs > 0L) {
                        showAlert("${AppConfig.PARTNER_LABEL} anlık fotoğraf gönderdi 📸")
                    }
                    onDataUpdated?.invoke()
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.PHOTO_RECV_NODE).addValueEventListener(instantPhotoListener!!)
        }

        if (homecomingListener == null) {
            homecomingListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val millis = snapshot.child("dateMillis").getValue(Long::class.java) ?: 0L
                    WidgetData.saveHomecomingDate(this@SyncService, millis)
                    ElmatepeWidgetProvider.updateAll(this@SyncService)
                    onDataUpdated?.invoke()
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.HOMECOMING_NODE).addValueEventListener(homecomingListener!!)
        }

        if (partnerStatusListener == null) {
            partnerStatusListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    val st = snapshot.child("status").getValue(String::class.java) ?: ""
                    val bat = snapshot.child("battery").getValue(Int::class.java) ?: -1
                    val chg = snapshot.child("charging").getValue(Boolean::class.java) ?: false
                    WidgetData.savePartnerStatus(this@SyncService, st, bat, chg)
                    StatusWidgetProvider.updateAll(this@SyncService)
                    onDataUpdated?.invoke()
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.PARTNER_STATUS_NODE).addValueEventListener(partnerStatusListener!!)
        }

        if (flowerListener == null) {
            flowerListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val last = snapshot.child("lastWateredAt").getValue(Long::class.java) ?: 0L
                    val cnt = snapshot.child("waterCount").getValue(Int::class.java) ?: 0
                    val by = snapshot.child("byWho").getValue(String::class.java) ?: ""
                    WidgetData.saveFlowerState(this@SyncService, last, cnt, by)
                    StatusWidgetProvider.updateAll(this@SyncService)
                    onDataUpdated?.invoke()
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.FLOWER_NODE).addValueEventListener(flowerListener!!)
        }

        if (eventListener == null) {
            eventListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    val ts = snapshot.child("ts").getValue(Long::class.java) ?: return
                    val type = snapshot.child("type").getValue(String::class.java) ?: return
                    val extraMsg = snapshot.child("msg").getValue(String::class.java) ?: ""
                    val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
                    val lastTs = prefs.getLong("last_event_ts", 0L)
                    if (ts <= lastTs) return
                    prefs.edit().putLong("last_event_ts", ts).apply()

                    when (type) {
                        "seen" -> showAlert("${AppConfig.PARTNER_LABEL} mesajını gördü ❤️")
                        "ring_phone" -> startAlarmNow()
                        "looked_phone" -> showAlert("${AppConfig.PARTNER_LABEL} telefonuna baktı 👋")
                        "watered_flower" -> showAlert("${AppConfig.PARTNER_LABEL} çiçeğimizi suladı 🌺💧")
                        "quick_reply" -> if (extraMsg.isNotBlank()) showAlert("${AppConfig.PARTNER_LABEL}: $extraMsg")
                        "low_battery" -> {
                            val pct = extraMsg.ifBlank { "12" }
                            showAlert("🪫 İrfan'ın şarjı %$pct, telefonu kapanırsa merak etme.")
                        }
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.RECV_EVENT_NODE).addValueEventListener(eventListener!!)
        }
    }

    override fun onDestroy() {
        stopAlarmInternal(sendAck = false)
        geoHandler.removeCallbacks(geoCheckRunnable)
        try { unregisterReceiver(batteryReceiver) } catch (_: Exception) {}
        val db = FirebaseDatabase.getInstance()
        inboxListener?.let { db.getReference(AppConfig.RECV_WIDGET_NODE).removeEventListener(it) }
        instantPhotoListener?.let { db.getReference(AppConfig.PHOTO_RECV_NODE).removeEventListener(it) }
        homecomingListener?.let { db.getReference(AppConfig.HOMECOMING_NODE).removeEventListener(it) }
        partnerStatusListener?.let { db.getReference(AppConfig.PARTNER_STATUS_NODE).removeEventListener(it) }
        flowerListener?.let { db.getReference(AppConfig.FLOWER_NODE).removeEventListener(it) }
        eventListener?.let { db.getReference(AppConfig.RECV_EVENT_NODE).removeEventListener(it) }
        activeInstance = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}