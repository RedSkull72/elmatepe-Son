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
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class SyncService : Service() {

    private var inboxListener: ValueEventListener? = null
    private var partnerStatusListener: ValueEventListener? = null
    private var flowerListener: ValueEventListener? = null
    private var galleryListener: ValueEventListener? = null
    private var eventListener: ValueEventListener? = null

    private var lastPushedBat = -1
    private var lastPushedCharging = false
    private val geoHandler = Handler(Looper.getMainLooper())

    private val geoCheckRunnable = object : Runnable {
        override fun run() {
            checkControlledGeofence()
            geoHandler.postDelayed(this, 600_000L)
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
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppConfig.ensureFirebase(this)
        try {
            registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotif()
        val (p, c) = AppConfig.readBattery(this)
        if (p >= 0 && lastPushedBat < 0) pushBattery(p, c)
        attachListeners()
        geoHandler.removeCallbacks(geoCheckRunnable)
        geoHandler.postDelayed(geoCheckRunnable, 5_000L)
        return START_STICKY
    }

    private fun startForegroundNotif() {
        val chSync = "elmatepe_sync"
        val chAlert = "elmatepe_alerts"
        val chRing = "elmatepe_ring"
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            mgr.createNotificationChannel(NotificationChannel(chSync, "Elmatepe Bağlantısı", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
            mgr.createNotificationChannel(NotificationChannel(chAlert, "Elmatepe Bildirimleri", NotificationManager.IMPORTANCE_HIGH))
            mgr.createNotificationChannel(NotificationChannel(chRing, "Telefonuna Bak Zili", NotificationManager.IMPORTANCE_HIGH))
        }

        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, chSync)
            .setContentTitle("Elmatepe")
            .setContentText("Aile panosu aktif")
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
            .setSmallIcon(R.drawable.ic_elmatepe)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        mgr.notify((System.currentTimeMillis() % 10000).toInt() + 300, notif)
    }

    private fun launchRingAlert() {
        val ringIntent = Intent(this, RingAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(this, 88, ringIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(this, "elmatepe_ring")
            .setContentTitle("🔔 Telefonuna Bak!")
            .setContentText("${AppConfig.PARTNER_LABEL} sana ulaşmaya çalışıyor")
            .setSmallIcon(R.drawable.ic_elmatepe)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(pi, true)
            .setAutoCancel(true)
            .build()
        mgr.notify(888, notif)
        try { startActivity(ringIntent) } catch (_: Exception) {}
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

        val homeLat = prefs.getFloat("home_lat", 0f).toDouble()
        val homeLng = prefs.getFloat("home_lng", 0f).toDouble()
        val workLat = prefs.getFloat("work_lat", 0f).toDouble()
        val workLng = prefs.getFloat("work_lng", 0f).toDouble()
        if (homeLat == 0.0 && workLat == 0.0) return

        try {
            val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            var bestLoc: Location? = null
            for (prov in providers) {
                val loc = try { lm.getLastKnownLocation(prov) } catch (_: Exception) { null }
                if (loc != null && (bestLoc == null || loc.time > bestLoc.time)) {
                    bestLoc = loc
                }
            }
            val cur = bestLoc ?: return
            val dist = FloatArray(1)
            var detectedZone = "road"

            if (homeLat != 0.0) {
                Location.distanceBetween(cur.latitude, cur.longitude, homeLat, homeLng, dist)
                if (dist[0] <= 220f) detectedZone = "home"
            }
            if (detectedZone == "road" && workLat != 0.0) {
                Location.distanceBetween(cur.latitude, cur.longitude, workLat, workLng, dist)
                if (dist[0] <= 250f) detectedZone = "work"
            }

            val lastZone = prefs.getString("last_geo_zone", "") ?: ""
            if (detectedZone != lastZone) {
                prefs.edit().putString("last_geo_zone", detectedZone).apply()
                val newStatus = when (detectedZone) {
                    "home" -> if (AppConfig.IS_SON) "🏠 Eve geçtim" else "🏠 Evdeyim"
                    "work" -> if (AppConfig.IS_SON) "🎓 Okulda / İşte" else "🛒 Dışarıda / İşte"
                    else -> "🚌 Yoldayım"
                }
                val pin = AppConfig.getSavedPin(this)
                if (pin.isNotBlank()) {
                    FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE)
                        .updateChildren(mapOf("status" to newStatus, "pin" to pin, "updatedAt" to System.currentTimeMillis()))
                }
            }
        } catch (_: Exception) {}
    }

    private fun attachListeners() {
        val db = FirebaseDatabase.getInstance()

        if (inboxListener == null) {
            inboxListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    val data = WidgetData(
                        title = snapshot.child("title").getValue(String::class.java) ?: "ELMATEPE",
                        message = snapshot.child("message").getValue(String::class.java) ?: "",
                        imageBase64 = snapshot.child("imageBase64").getValue(String::class.java) ?: "",
                        audioBase64 = snapshot.child("audioBase64").getValue(String::class.java) ?: "",
                        animation = snapshot.child("animation").getValue(String::class.java) ?: "none",
                        bgColor = snapshot.child("bgColor").getValue(String::class.java) ?: "#23262F",
                        fgColor = snapshot.child("fgColor").getValue(String::class.java) ?: "#F8FAFC",
                        font = snapshot.child("font").getValue(String::class.java) ?: "default",
                        updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
                    )
                    val prev = WidgetData.loadIncoming(this@SyncService)
                    WidgetData.saveIncoming(this@SyncService, data)
                    ElmatepeWidgetProvider.updateAll(this@SyncService)
                    if (data.updatedAt > prev.updatedAt && prev.updatedAt > 0L) {
                        val preview = if (data.audioBase64.isNotBlank()) "Yeni sesli not 🔊" else data.message.ifBlank { "Yeni fotoğraf 📸" }
                        showAlert("${AppConfig.PARTNER_LABEL}: $preview")
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.RECV_WIDGET_NODE).addValueEventListener(inboxListener!!)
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
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.FLOWER_NODE).addValueEventListener(flowerListener!!)
        }

        if (galleryListener == null) {
            galleryListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val list = mutableListOf<String>()
                    for (child in snapshot.children) {
                        val b64 = child.child("imageBase64").getValue(String::class.java) ?: ""
                        if (b64.isNotBlank()) list.add(b64)
                    }
                    WidgetData.saveGallery(this@SyncService, list)
                    PhotoWidgetProvider.updateAll(this@SyncService)
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.GALLERY_NODE).limitToLast(8).addValueEventListener(galleryListener!!)
        }

        if (eventListener == null) {
            eventListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    val ts = snapshot.child("ts").getValue(Long::class.java) ?: return
                    val type = snapshot.child("type").getValue(String::class.java) ?: return
                    val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
                    val lastTs = prefs.getLong("last_event_ts", 0L)
                    if (ts <= lastTs) return
                    prefs.edit().putLong("last_event_ts", ts).apply()

                    when (type) {
                        "seen" -> showAlert("${AppConfig.PARTNER_LABEL} mesajını gördü ❤️")
                        "ring_phone" -> launchRingAlert()
                        "looked_phone" -> showAlert("${AppConfig.PARTNER_LABEL} telefonuna baktı 👋")
                        "watered_flower" -> showAlert("${AppConfig.PARTNER_LABEL} çiçeğimizi suladı 🌺💧")
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.RECV_EVENT_NODE).addValueEventListener(eventListener!!)
        }
    }

    override fun onDestroy() {
        geoHandler.removeCallbacks(geoCheckRunnable)
        try { unregisterReceiver(batteryReceiver) } catch (_: Exception) {}
        val db = FirebaseDatabase.getInstance()
        inboxListener?.let { db.getReference(AppConfig.RECV_WIDGET_NODE).removeEventListener(it) }
        partnerStatusListener?.let { db.getReference(AppConfig.PARTNER_STATUS_NODE).removeEventListener(it) }
        flowerListener?.let { db.getReference(AppConfig.FLOWER_NODE).removeEventListener(it) }
        galleryListener?.let { db.getReference(AppConfig.GALLERY_NODE).removeEventListener(it) }
        eventListener?.let { db.getReference(AppConfig.RECV_EVENT_NODE).removeEventListener(it) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}