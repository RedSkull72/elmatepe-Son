package com.elmatepe.son

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.database.FirebaseDatabase

class RingAlertActivity : AppCompatActivity() {

    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var currentVolume = 0.10f
    private var active = true

    private val fadeRunnable = object : Runnable {
        override fun run() {
            if (!active) return
            currentVolume = (currentVolume + 0.09f).coerceAtMost(0.95f)
            try { mediaPlayer?.setVolume(currentVolume, currentVolume) } catch (_: Exception) {}
            pulseVibe()
            handler.postDelayed(this, 850L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#181A1F"))
            setPadding(56, 80, 56, 80)
        }

        root.addView(TextView(this).apply {
            text = "🔔📱"
            textSize = 64f
            gravity = Gravity.CENTER
        })

        root.addView(TextView(this).apply {
            text = "Telefonuna Bak!"
            textSize = 30f
            setTextColor(Color.parseColor("#F8FAFC"))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 26, 0, 12)
        })

        root.addView(TextView(this).apply {
            text = "${AppConfig.PARTNER_LABEL} sana ulaşmaya çalışıyor ❤️"
            textSize = 16f
            setTextColor(Color.parseColor("#CBD5E1"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 60)
        })

        val ackBtn = Button(this).apply {
            text = "Bakıyorum 👋"
            textSize = 22f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            setPadding(48, 38, 48, 38)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#DC2626"))
                cornerRadius = 48f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { stopAndAck() }
        }
        root.addView(ackBtn)

        setContentView(root)
        startRing()
    }

    private fun startRing() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            mediaPlayer = MediaPlayer().apply {
                setDataSource(this@RingAlertActivity, uri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                prepare()
                setVolume(currentVolume, currentVolume)
                start()
            }
            handler.postDelayed(fadeRunnable, 850L)
        } catch (_: Exception) {}
    }

    private fun pulseVibe() {
        val pattern = longArrayOf(0, 220, 140, 220)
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

    private fun stopAndAck() {
        active = false
        handler.removeCallbacks(fadeRunnable)
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null

        val pin = AppConfig.getSavedPin(this)
        if (pin.isNotBlank()) {
            AppConfig.ensureFirebase(this)
            FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
                .setValue(mapOf("type" to "looked_phone", "ts" to System.currentTimeMillis(), "pin" to pin))
        }
        finish()
    }

    override fun onDestroy() {
        active = false
        handler.removeCallbacks(fadeRunnable)
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {}
        super.onDestroy()
    }
}