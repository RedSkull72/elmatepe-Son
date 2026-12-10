package com.elmatepe.son

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class RingAlertActivity : AppCompatActivity() {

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
            textSize = 68f
            gravity = Gravity.CENTER
        })

        root.addView(TextView(this).apply {
            text = AppConfig.ALARM_TITLE
            textSize = 30f
            setTextColor(Color.parseColor("#F8FAFC"))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 12)
        })

        root.addView(TextView(this).apply {
            text = AppConfig.ALARM_SUBTITLE
            textSize = 17f
            setTextColor(Color.parseColor("#CBD5E1"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 64)
        })

        val stopBtn = Button(this).apply {
            text = "🔕 Bakıyorum / Alarmı Sustur"
            textSize = 20f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            setPadding(40, 40, 40, 40)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#DC2626"))
                cornerRadius = 52f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                SyncService.stopAlarmAndAck(this@RingAlertActivity)
                finish()
            }
        }
        root.addView(stopBtn)

        setContentView(root)

        SyncService.onAlarmStopped = {
            runOnUiThread {
                if (!isFinishing) finish()
            }
        }
    }

    override fun onDestroy() {
        SyncService.onAlarmStopped = null
        super.onDestroy()
    }
}