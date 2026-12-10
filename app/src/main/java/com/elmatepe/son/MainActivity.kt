package com.elmatepe.son

import android.Manifest
import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.Base64
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.function.Consumer
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private val bgMain = Color.parseColor("#181A1F")
    private val bgCard = Color.parseColor("#23262F")
    private val bgInput = Color.parseColor("#131519")
    private val borderGray = Color.parseColor("#323744")
    private val redPrimary = Color.parseColor("#DC2626")
    private val redSoft = Color.parseColor("#EF4444")
    private val greenOk = Color.parseColor("#16A34A")
    private val textLight = Color.parseColor("#F8FAFC")
    private val textMuted = Color.parseColor("#94A3B8")

    private lateinit var rootFrame: FrameLayout
    private lateinit var animOverlay: FrameLayout
    private lateinit var stopAlarmBannerBtn: Button
    private lateinit var pinBar: LinearLayout
    private lateinit var pinInput: EditText
    private lateinit var pinFeedbackText: TextView

    private lateinit var tabSendBtn: Button
    private lateinit var tabInboxBtn: Button
    private lateinit var tabSharedBtn: Button
    private lateinit var sendContainer: LinearLayout
    private lateinit var inboxContainer: LinearLayout
    private lateinit var sharedContainer: LinearLayout

    // Anlik 2x2 Fotograf
    private lateinit var instantPreviewWrap: LinearLayout
    private lateinit var instantPreviewImg: ImageView
    private lateinit var instantFeedbackText: TextView
    private var instantPhotoB64 = ""
    private var pendingCameraUri: Uri? = null
    private var cameraTargetIsInstant = true

    // Mesaj Karti & Buton Alti Geri Bildirimler
    private lateinit var previewBox: LinearLayout
    private lateinit var previewTitle: TextView
    private lateinit var previewVoiceBadge: TextView
    private lateinit var previewAnimBadge: TextView
    private lateinit var previewImg: ImageView
    private lateinit var previewText: TextView
    private lateinit var previewCountdown: TextView
    private lateinit var titleInput: EditText
    private lateinit var msgInput: EditText
    private lateinit var msgFeedbackText: TextView
    private lateinit var recordBtn: Button
    private lateinit var audioStatusText: TextView
    private lateinit var quickSendVoiceBtn: Button
    private lateinit var statusFeedbackText: TextView

    // Konum Karti (Sadece Irfan)
    private var geoToggleBtn: Button? = null
    private var geoInfoText: TextView? = null
    private var geoFeedbackText: TextView? = null

    private var selectedPhotoB64 = ""
    private var recordedAudioB64 = ""
    private var selectedBgHex = "#1E222D"
    private var selectedFgHex = "#FFFFFF"
    private var selectedAnim = "none"
    private var selectedFont = "default"
    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    private var isRecording = false
    private val recHandler = Handler(Looper.getMainLooper())

    private val fonts = listOf(
        "default" to "Modern",
        "cursive" to "El Yazısı",
        "serif" to "Klasik",
        "mono" to "Daktilo"
    )
    private val fontButtons = mutableListOf<TextView>()

    private val animOptions = listOf(
        "none" to "❌",
        "hearts" to "❤️",
        "flowers" to "🌺",
        "sparkles" to "✨",
        "envelope" to "💌"
    )
    private val animButtons = mutableListOf<TextView>()

    private val colorSwatches = listOf(
        "#1E222D" to "#FFFFFF",
        "#14532D" to "#DCFCE7",
        "#1E3A5F" to "#E0F2FE",
        "#3B1D5E" to "#F3E8FF",
        "#4A2C2A" to "#FEF3C7",
        "#7F1D1D" to "#FEF2F2",
        "#0F766E" to "#CCFBF1",
        "#FCE7F3" to "#831843",
        "#FEF3C7" to "#78350F",
        "#DBEAFE" to "#1E3A8A",
        "#DCFCE7" to "#14532D",
        "#F8FAFC" to "#0F172A"
    )
    private val swatchViews = mutableListOf<View>()

    // Gelen Tab
    private lateinit var inboxCard: LinearLayout
    private lateinit var inboxTitle: TextView
    private lateinit var inboxImg: ImageView
    private lateinit var inboxText: TextView
    private lateinit var inboxCountdown: TextView
    private lateinit var playVoiceBtn: Button
    private lateinit var replayAnimBtn: Button
    private lateinit var seenBtn: Button
    private lateinit var inboxFeedbackText: TextView
    private lateinit var inboxInstantPhotoCard: LinearLayout
    private lateinit var inboxInstantPhotoImg: ImageView

    // Ortak Tab
    private lateinit var homecomingCard: LinearLayout
    private lateinit var homecomingStatusText: TextView
    private var homecomingFeedbackText: TextView? = null
    private lateinit var ringFeedbackText: TextView
    private lateinit var flowerStateText: TextView
    private lateinit var flowerSubText: TextView
    private lateinit var flowerFeedbackText: TextView

    private val instantGalleryPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) handleInstantPhotoUri(uri)
    }

    private val msgGalleryPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) handleMessagePhotoUri(uri)
    }

    private val fileCameraLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            if (cameraTargetIsInstant) handleInstantPhotoUri(uri) else handleMessagePhotoUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppConfig.ensureFirebase(this)
        requestRuntimePermissions()
        startSyncService()

        rootFrame = FrameLayout(this).apply { setBackgroundColor(bgMain) }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val mainCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(40))
        }

        stopAlarmBannerBtn = Button(this).apply {
            text = "🔕 ALARMI SUSTUR"
            textSize = 19f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 16, Color.WHITE)
            setPadding(dp(16), dp(18), dp(16), dp(18))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
            setOnClickListener {
                SyncService.stopAlarmAndAck(this@MainActivity)
                refreshAlarmBanner()
            }
        }
        mainCol.addView(stopAlarmBannerBtn)

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logoIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_elmatepe)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
        }
        val appTitle = TextView(this).apply {
            text = "Elmatepe"
            textSize = 23f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val pinToggleBtn = Button(this).apply {
            text = "🔑"
            textSize = 16f
            setTextColor(textLight)
            background = roundRect(bgCard, 12, borderGray)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener {
                pinBar.visibility = if (pinBar.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }
        }
        headerRow.addView(logoIcon)
        headerRow.addView(appTitle)
        headerRow.addView(pinToggleBtn)
        mainCol.addView(headerRow)

        val savedPin = AppConfig.getSavedPin(this)
        pinBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundRect(bgCard, 12, borderGray)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            visibility = if (savedPin.isBlank()) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        pinInput = EditText(this).apply {
            hint = "Şifre (PIN) gir..."
            setHintTextColor(textMuted)
            setTextColor(textLight)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(8))
            setText(savedPin)
            textSize = 15f
            background = roundRect(bgInput, 10, borderGray)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val savePinBtn = Button(this).apply {
            text = "Kaydet"
            textSize = 14f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(greenOk, 10, 0)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(8)
            }
            setOnClickListener {
                val p = pinInput.text.toString().trim()
                if (p.length >= 4) {
                    AppConfig.savePin(this@MainActivity, p)
                    pinBar.visibility = View.GONE
                    showFeedback(pinFeedbackText, "✅ Şifre kaydedildi", false)
                } else {
                    showFeedback(pinFeedbackText, "En az 4 haneli PIN gir.", true)
                }
            }
        }
        pinBar.addView(pinInput)
        pinBar.addView(savePinBtn)
        mainCol.addView(pinBar)

        pinFeedbackText = makeFeedbackView()
        mainCol.addView(pinFeedbackText)

        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundRect(bgCard, 14, borderGray)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        tabSendBtn = makeTabButton("📤 Gönder") { switchTab(0) }
        tabInboxBtn = makeTabButton("📥 Gelen") { switchTab(1) }
        tabSharedBtn = makeTabButton("🌺 Ortak") { switchTab(2) }
        tabBar.addView(tabSendBtn)
        tabBar.addView(tabInboxBtn)
        tabBar.addView(tabSharedBtn)
        mainCol.addView(tabBar)

        sendContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        inboxContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sharedContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        buildSendTab()
        buildInboxTab()
        buildSharedTab()

        mainCol.addView(sendContainer)
        mainCol.addView(inboxContainer)
        mainCol.addView(sharedContainer)

        scroll.addView(mainCol)
        rootFrame.addView(scroll)

        animOverlay = FrameLayout(this).apply {
            visibility = View.GONE
            isClickable = false
        }
        rootFrame.addView(animOverlay)
        setContentView(rootFrame)

        refreshAllUI()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        AppConfig.pushBatteryNow(this)
        SyncService.onDataUpdated = { runOnUiThread { refreshAllUI() } }
        refreshAllUI()
    }

    override fun onPause() {
        SyncService.onDataUpdated = null
        super.onPause()
    }

    private fun refreshAllUI() {
        refreshAlarmBanner()
        refreshInboxUI()
        refreshSharedUI()
        updatePreviewStyle()
        if (AppConfig.IS_SON) refreshGeoUI()
    }

    private fun refreshAlarmBanner() {
        stopAlarmBannerBtn.visibility = if (SyncService.isAlarmRinging) View.VISIBLE else View.GONE
    }

    private fun handleIntent(intent: Intent?) {
        val tab = intent?.getStringExtra("open_tab")
        val fromWidget = intent?.getBooleanExtra("from_widget", false) ?: false
        when (tab) {
            "inbox" -> switchTab(1)
            "shared" -> switchTab(2)
            else -> switchTab(AppConfig.DEFAULT_TAB)
        }
        if (fromWidget) {
            val incoming = WidgetData.loadIncoming(this)
            if (incoming.animation != "none" && incoming.animation.isNotBlank()) {
                playFullScreenAnim(incoming.animation)
            }
            markAsSeen(autoTriggered = true)
        }
    }

    private fun switchTab(idx: Int) {
        sendContainer.visibility = if (idx == 0) View.VISIBLE else View.GONE
        inboxContainer.visibility = if (idx == 1) View.VISIBLE else View.GONE
        sharedContainer.visibility = if (idx == 2) View.VISIBLE else View.GONE

        val tabs = listOf(tabSendBtn, tabInboxBtn, tabSharedBtn)
        tabs.forEachIndexed { i, btn ->
            btn.background = roundRect(if (i == idx) redPrimary else Color.TRANSPARENT, 10, 0)
            btn.setTextColor(if (i == idx) Color.WHITE else textMuted)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildSendTab() {
        // 1. ANLIK 2x2 FOTOGRAF KARTI
        val instantCard = makeCard()
        instantCard.addView(TextView(this).apply {
            text = "📸 Anlık Fotoğraf Gönder (2x2)"
            textSize = 16f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
        })
        instantCard.addView(TextView(this).apply {
            text = "Kameradan anlık çek, önizleyip direkt ana ekrana gönder."
            textSize = 13f
            setTextColor(textMuted)
            setPadding(0, dp(4), 0, dp(10))
        })

        val instBtnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        instBtnRow.addView(Button(this).apply {
            text = "📸 Fotoğraf Çek"
            textSize = 15f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 12, 0)
            setPadding(dp(12), dp(13), dp(12), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f)
            setOnClickListener { launchFullCamera(forInstant = true) }
        })
        instBtnRow.addView(makeGrayButton("🖼️ Galeriden") {
            instantGalleryPicker.launch("image/*")
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(8)
        })
        instantCard.addView(instBtnRow)

        instantPreviewWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        instantPreviewImg = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(dp(210), dp(210))
        }
        instantPreviewWrap.addView(instantPreviewImg)

        val instActionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        instActionRow.addView(Button(this).apply {
            text = "✅ Fotoğrafı Gönder"
            textSize = 15f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(greenOk, 12, 0)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f)
            setOnClickListener { pushInstantPhoto() }
        })
        instActionRow.addView(makeGrayButton("✖ İptal") {
            instantPhotoB64 = ""
            instantPreviewWrap.visibility = View.GONE
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(8)
        })
        instantPreviewWrap.addView(instActionRow)
        instantCard.addView(instantPreviewWrap)

        instantFeedbackText = makeFeedbackView()
        instantCard.addView(instantFeedbackText)
        sendContainer.addView(instantCard)

        // 2. HIZLI SESLI NOT KARTI
        val voiceCard = makeCard()
        voiceCard.addView(TextView(this).apply {
            text = "🎙️ Sesli Not"
            textSize = 16f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        })
        recordBtn = Button(this).apply {
            text = "🎙️ Basılı Tut Konuş (10 sn)"
            textSize = 16f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 14, 0)
            setPadding(dp(14), dp(16), dp(14), dp(16))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { startVoiceRecording(); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { stopVoiceRecording(); true }
                    else -> false
                }
            }
        }
        voiceCard.addView(recordBtn)

        quickSendVoiceBtn = Button(this).apply {
            text = "📤 Sadece Sesi Hemen Gönder"
            textSize = 15f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(greenOk, 12, 0)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
            setOnClickListener { pushWidgetMessage(voiceOnly = true) }
        }
        voiceCard.addView(quickSendVoiceBtn)

        audioStatusText = makeFeedbackView()
        voiceCard.addView(audioStatusText)
        sendContainer.addView(voiceCard)

        // 3. MESAJ KARTI & CANLI ONIZLEME
        previewBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = roundRect(Color.parseColor(selectedBgHex), 22, borderGray)
            setPadding(dp(16), dp(14), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        val topPreviewRow = RelativeLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28))
        }
        previewVoiceBadge = TextView(this).apply {
            text = "🔊 Sesli"
            textSize = 10f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = roundRect(greenOk, 16, 0)
            setPadding(dp(9), dp(3), dp(9), dp(3))
            visibility = View.GONE
            layoutParams = RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                addRule(RelativeLayout.ALIGN_PARENT_START)
                addRule(RelativeLayout.CENTER_VERTICAL)
            }
        }
        previewTitle = TextView(this).apply {
            text = "BAŞLIK"
            textSize = 12f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = true
            maxLines = 1
            gravity = Gravity.CENTER
            setPadding(dp(76), 0, dp(76), 0)
            layoutParams = RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                addRule(RelativeLayout.CENTER_IN_PARENT)
            }
        }
        previewAnimBadge = TextView(this).apply {
            text = "✨ Dokun"
            textSize = 10f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = roundRect(redPrimary, 16, 0)
            setPadding(dp(9), dp(3), dp(9), dp(3))
            visibility = View.GONE
            layoutParams = RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                addRule(RelativeLayout.ALIGN_PARENT_END)
                addRule(RelativeLayout.CENTER_VERTICAL)
            }
        }
        topPreviewRow.addView(previewVoiceBadge)
        topPreviewRow.addView(previewTitle)
        topPreviewRow.addView(previewAnimBadge)
        previewBox.addView(topPreviewRow)

        previewImg = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(160)).apply {
                topMargin = dp(10)
            }
        }
        previewBox.addView(previewImg)

        previewText = TextView(this).apply {
            text = "Mesajın burada görünecek..."
            textSize = 20f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(8))
        }
        previewBox.addView(previewText)

        previewCountdown = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, dp(4), 0, 0)
        }
        previewBox.addView(previewCountdown)
        sendContainer.addView(previewBox)

        val formCard = makeCard()
        formCard.addView(makeSmallLabel("Üst Başlık"))
        titleInput = EditText(this).apply {
            setText("BAŞLIK")
            hint = "BAŞLIK"
            setHintTextColor(textMuted)
            setTextColor(textLight)
            textSize = 15f
            filters = arrayOf(InputFilter.LengthFilter(25))
            background = roundRect(bgInput, 12, borderGray)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) { previewTitle.text = s?.toString()?.ifBlank { "BAŞLIK" } }
            })
        }
        formCard.addView(titleInput)

        formCard.addView(makeSmallLabel("Mesajın", topDp = 12))
        msgInput = EditText(this).apply {
            hint = "Notunu buraya yaz..."
            setHintTextColor(textMuted)
            setTextColor(textLight)
            textSize = 16f
            minLines = 2
            background = roundRect(bgInput, 12, borderGray)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    previewText.text = s?.toString()?.ifBlank { "Mesajın burada görünecek..." }
                    updatePreviewStyle()
                }
            })
        }
        formCard.addView(msgInput)

        formCard.addView(makeSmallLabel("Yazı Tipi (Önizlemeli)", topDp = 14))
        val fontRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fonts.forEachIndexed { idx, (key, label) ->
            val fBtn = TextView(this).apply {
                text = label
                textSize = 14f
                typeface = WidgetData.getTypeface(key)
                setTextColor(textLight)
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(11), dp(6), dp(11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < fonts.lastIndex) marginEnd = dp(6)
                }
                setOnClickListener {
                    selectedFont = key
                    refreshFontSelection(idx)
                    updatePreviewStyle()
                }
            }
            fontButtons.add(fBtn)
            fontRow.addView(fBtn)
        }
        formCard.addView(fontRow)
        refreshFontSelection(0)

        formCard.addView(makeSmallLabel("Efekt", topDp = 14))
        val animRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        animOptions.forEachIndexed { idx, (key, emoji) ->
            val aBtn = TextView(this).apply {
                text = emoji
                textSize = 18f
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(9), dp(6), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < animOptions.lastIndex) marginEnd = dp(6)
                }
                setOnClickListener {
                    selectedAnim = key
                    refreshAnimSelection(idx)
                    updatePreviewBadge()
                }
            }
            animButtons.add(aBtn)
            animRow.addView(aBtn)
        }
        formCard.addView(animRow)
        refreshAnimSelection(0)

        formCard.addView(makeSmallLabel("Kart Rengi", topDp = 14))
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        colorSwatches.forEachIndexed { idx, (bg, fg) ->
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                    marginEnd = dp(8)
                    marginStart = dp(4)
                }
                setOnClickListener {
                    selectedBgHex = bg
                    selectedFgHex = fg
                    refreshSwatchSelection(idx)
                    updatePreviewStyle()
                }
            }
            swatchViews.add(dot)
            if (idx < 6) row1.addView(dot) else row2.addView(dot)
        }
        formCard.addView(row1)
        formCard.addView(row2)
        refreshSwatchSelection(0)

        formCard.addView(makeSmallLabel("Mesaja Fotoğraf Ekle (İsteğe Bağlı)", topDp = 14))
        val photoRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        photoRow.addView(makeGrayButton("🖼️ Galeri") { msgGalleryPicker.launch("image/*") })
        photoRow.addView(makeGrayButton("📸 Kamera") { launchFullCamera(forInstant = false) }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(8)
        })
        photoRow.addView(makeGrayButton("✖") {
            selectedPhotoB64 = ""
            previewImg.visibility = View.GONE
            updatePreviewStyle()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) }
        })
        formCard.addView(photoRow)

        val sendBtn = Button(this).apply {
            text = "Mesajı Gönder 🚀"
            textSize = 17f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 14, 0)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) }
            setOnClickListener { pushWidgetMessage(voiceOnly = false) }
        }
        formCard.addView(sendBtn)

        msgFeedbackText = makeFeedbackView()
        formCard.addView(msgFeedbackText)
        sendContainer.addView(formCard)

        // 4. DURUM ROZETLERI
        val statusCard = makeCard()
        statusCard.addView(TextView(this).apply {
            text = "Durumunu Seç (1x2 Kart)"
            textSize = 15f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
        })
        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        AppConfig.STATUS_OPTIONS.forEach { st ->
            val chip = Button(this).apply {
                text = st
                textSize = 14f
                setTextColor(textLight)
                isAllCaps = false
                background = roundRect(bgInput, 18, borderGray)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
                setOnClickListener { pushQuickStatus(st) }
            }
            chipRow.addView(chip)
        }
        chipScroll.addView(chipRow)
        statusCard.addView(chipScroll)

        statusFeedbackText = makeFeedbackView()
        statusCard.addView(statusFeedbackText)
        sendContainer.addView(statusCard)

        // 5. KONTROLLU 3 DURUMLU OTOMATIK KONUM (Sadece Irfan)
        if (AppConfig.IS_SON) {
            val geoCard = makeCard()
            val geoHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            geoHeader.addView(TextView(this).apply {
                text = "📍 Otomatik Konum Durumu"
                textSize = 15f
                setTextColor(textLight)
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            geoToggleBtn = Button(this).apply {
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(14), dp(6), dp(14), dp(6))
                setOnClickListener { toggleAutoGeo() }
            }
            geoHeader.addView(geoToggleBtn)
            geoCard.addView(geoHeader)

            geoInfoText = TextView(this).apply {
                textSize = 12f
                setTextColor(textMuted)
                setPadding(0, dp(6), 0, dp(10))
            }
            geoCard.addView(geoInfoText)

            geoCard.addView(makeSmallLabel("🎓 Kampüs Konumu (400m alanı)", topDp = 2))
            val campRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            campRow.addView(makeGrayButton("📍 Kampüsteyim") { saveCurrentLocationForZone("campus", "🎓 Kampüs") })
            campRow.addView(makeGrayButton("🗺️ Haritadan Yapıştır") { showCoordinateDialog("campus", "🎓 Kampüs") }.apply {
                (layoutParams as LinearLayout.LayoutParams).marginStart = dp(8)
            })
            geoCard.addView(campRow)

            geoCard.addView(makeSmallLabel("🏠 Teyze Konumu (200m alanı)", topDp = 12))
            val auntRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            auntRow.addView(makeGrayButton("📍 Teyzedeyim") { saveCurrentLocationForZone("aunt", "🏠 Teyze") })
            auntRow.addView(makeGrayButton("🗺️ Haritadan Yapıştır") { showCoordinateDialog("aunt", "🏠 Teyze") }.apply {
                (layoutParams as LinearLayout.LayoutParams).marginStart = dp(8)
            })
            geoCard.addView(auntRow)

            geoCard.addView(Button(this).apply {
                text = "🔄 Şimdi Konumu Kontrol Et"
                textSize = 14f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                isAllCaps = false
                background = roundRect(bgInput, 12, greenOk)
                setPadding(dp(12), dp(12), dp(12), dp(12))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(12)
                }
                setOnClickListener { testGeoNow() }
            })

            geoFeedbackText = makeFeedbackView()
            geoCard.addView(geoFeedbackText)
            sendContainer.addView(geoCard)
            refreshGeoUI()
        }

        updatePreviewStyle()
    }

    private fun buildInboxTab() {
        inboxCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = roundRect(bgCard, 22, borderGray)
            setPadding(dp(18), dp(16), dp(18), dp(18))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
        }
        inboxTitle = TextView(this).apply {
            text = "BAŞLIK"
            textSize = 13f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = true
            gravity = Gravity.CENTER
        }
        inboxCard.addView(inboxTitle)

        inboxImg = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)).apply { topMargin = dp(12) }
        }
        inboxCard.addView(inboxImg)

        inboxText = TextView(this).apply {
            text = "Henüz mesaj gelmedi ❤️"
            textSize = 22f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(8))
        }
        inboxCard.addView(inboxText)

        inboxCountdown = TextView(this).apply {
            textSize = 13f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, dp(4), 0, dp(8))
        }
        inboxCard.addView(inboxCountdown)

        playVoiceBtn = Button(this).apply {
            text = "🔊 Sesli Notu Dinle"
            textSize = 17f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 14, 0)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            setOnClickListener { playIncomingVoice() }
        }
        inboxCard.addView(playVoiceBtn)

        replayAnimBtn = Button(this).apply {
            text = "✨ Efekti Tekrar Oynat"
            textSize = 15f
            setTextColor(textLight)
            isAllCaps = false
            background = roundRect(bgInput, 12, borderGray)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            setOnClickListener {
                val anim = WidgetData.loadIncoming(this@MainActivity).animation
                if (anim != "none") playFullScreenAnim(anim)
            }
        }
        inboxCard.addView(replayAnimBtn)

        seenBtn = Button(this).apply {
            text = "Gördüm ❤️"
            textSize = 17f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(greenOk, 14, 0)
            setPadding(dp(16), dp(15), dp(16), dp(15))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
            setOnClickListener { markAsSeen(autoTriggered = false) }
        }
        inboxCard.addView(seenBtn)

        // Klavyesiz Hizli Yanitlar (Tek Dokunus)
        val quickReplyCard = makeCard()
        quickReplyCard.addView(TextView(this).apply {
            text = "⚡ Tek Tıkla Hızlı Cevap"
            textSize = 15f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        })
        AppConfig.QUICK_REPLIES.forEachIndexed { idx, reply ->
            quickReplyCard.addView(Button(this).apply {
                text = reply
                textSize = 15f
                setTextColor(textLight)
                setTypeface(null, Typeface.BOLD)
                isAllCaps = false
                background = roundRect(bgInput, 12, borderGray)
                setPadding(dp(14), dp(13), dp(14), dp(13))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    if (idx > 0) topMargin = dp(8)
                }
                setOnClickListener { sendQuickReply(reply) }
            })
        }
        inboxFeedbackText = makeFeedbackView()
        quickReplyCard.addView(inboxFeedbackText)

        inboxContainer.addView(inboxCard)
        inboxContainer.addView(quickReplyCard)

        inboxInstantPhotoCard = makeCard().apply {
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        inboxInstantPhotoCard.addView(TextView(this).apply {
            text = "📸 Son Anlık Fotoğraf"
            textSize = 15f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(10))
        })
        inboxInstantPhotoImg = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(dp(250), dp(250))
        }
        inboxInstantPhotoCard.addView(inboxInstantPhotoImg)
        inboxContainer.addView(inboxInstantPhotoCard)

        val pinCard = makeCard()
        pinCard.addView(TextView(this).apply {
            text = "📲 Ana Ekrana Widget Ekle"
            textSize = 15f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(10))
        })
        pinCard.addView(makeRedOutlineButton("+ Mesaj Kartı Ekle") { requestPinWidget(ElmatepeWidgetProvider::class.java) })
        pinCard.addView(makeRedOutlineButton("+ 1x2 Durum Kartı Ekle") { requestPinWidget(StatusWidgetProvider::class.java) }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
        })
        pinCard.addView(makeRedOutlineButton("+ 2x2 Anlık Fotoğraf Ekle") { requestPinWidget(PhotoWidgetProvider::class.java) }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
        })
        inboxContainer.addView(pinCard)
    }

    private fun buildSharedTab() {
        // 1. EVE DONUS SAYACI (Sadece Irfan duzenleyebilir, anne sadece gorur)
        homecomingCard = makeCard().apply { gravity = Gravity.CENTER }
        homecomingCard.addView(TextView(this).apply {
            text = "🏡 Eve Dönüş Sayacı"
            textSize = 16f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        homecomingStatusText = TextView(this).apply {
            text = "Henüz tarih belirlenmedi"
            textSize = 19f
            setTextColor(Color.parseColor("#86EFAC"))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(6))
        }
        homecomingCard.addView(homecomingStatusText)

        if (AppConfig.IS_SON) {
            val hcBtnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(6)
                }
            }
            hcBtnRow.addView(Button(this).apply {
                text = "📅 Tarih Seç"
                textSize = 15f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                isAllCaps = false
                background = roundRect(greenOk, 12, 0)
                setPadding(dp(12), dp(12), dp(12), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f)
                setOnClickListener { openHomecomingDatePicker() }
            })
            hcBtnRow.addView(makeGrayButton("✖ Kaldır") { clearHomecomingDate() }.apply {
                (layoutParams as LinearLayout.LayoutParams).marginStart = dp(8)
            })
            homecomingCard.addView(hcBtnRow)
            homecomingFeedbackText = makeFeedbackView()
            homecomingCard.addView(homecomingFeedbackText)
        }
        sharedContainer.addView(homecomingCard)

        // 2. ACIL ULASIM ALARMI
        val ringCard = makeCard()
        ringCard.addView(TextView(this).apply {
            text = "🔔 Acil Ulaşım Alarmı"
            textSize = 16f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
        })
        ringCard.addView(TextView(this).apply {
            text = "Telefon sessizde bile olsa alarm çalar, tuşa basınca durur."
            textSize = 13f
            setTextColor(textMuted)
            setPadding(0, dp(4), 0, dp(12))
        })
        val ringBtn = Button(this).apply {
            text = AppConfig.RING_BUTTON_LABEL
            textSize = 17f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 14, 0)
            setPadding(dp(16), dp(17), dp(16), dp(17))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener { sendRingPhoneEvent() }
        }
        ringCard.addView(ringBtn)
        ringFeedbackText = makeFeedbackView()
        ringCard.addView(ringFeedbackText)
        sharedContainer.addView(ringCard)

        // 3. ORTAK CICEK SULAMA
        val flowerCard = makeCard().apply { gravity = Gravity.CENTER }
        flowerCard.addView(TextView(this).apply {
            text = "🌺 Ortak Saksı Çiçeğimiz"
            textSize = 16f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        flowerStateText = TextView(this).apply {
            text = "🌺 Çiçek Çok Canlı 💧"
            textSize = 22f
            setTextColor(Color.parseColor("#FCA5A5"))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(4))
        }
        flowerCard.addView(flowerStateText)

        flowerSubText = TextView(this).apply {
            text = "Toplam sulama: 0"
            textSize = 13f
            setTextColor(textMuted)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(14))
        }
        flowerCard.addView(flowerSubText)

        val waterBtn = Button(this).apply {
            text = "💧 Çiçeği Sula"
            textSize = 17f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(greenOk, 14, 0)
            setPadding(dp(18), dp(16), dp(18), dp(16))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener { waterSharedFlower() }
        }
        flowerCard.addView(waterBtn)
        flowerFeedbackText = makeFeedbackView()
        flowerCard.addView(flowerFeedbackText)
        sharedContainer.addView(flowerCard)

        val settingsCard = makeCard()
        settingsCard.addView(makeFullGrayButton("🔋 Arka Plan Pil Kısıtlamasını Kaldır") {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            startActivity(intent)
        })
        sharedContainer.addView(settingsCard)
    }

    private fun openHomecomingDatePicker() {
        val fb = homecomingFeedbackText ?: return
        val pin = resolvePin(fb) ?: return
        val cal = Calendar.getInstance()
        val dialog = DatePickerDialog(this, { _, year, month, day ->
            val millis = Calendar.getInstance().apply { set(year, month, day, 12, 0, 0) }.timeInMillis
            FirebaseDatabase.getInstance().getReference(AppConfig.HOMECOMING_NODE)
                .setValue(mapOf("dateMillis" to millis, "pin" to pin))
                .addOnSuccessListener {
                    WidgetData.saveHomecomingDate(this, millis)
                    ElmatepeWidgetProvider.updateAll(this)
                    refreshAllUI()
                    showFeedback(fb, "✅ Eve dönüş tarihi kaydedildi!", false)
                }
                .addOnFailureListener { showFeedback(fb, "Hata: ${it.message}", true) }
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        dialog.datePicker.minDate = System.currentTimeMillis() - 1000L
        dialog.show()
    }

    private fun clearHomecomingDate() {
        val fb = homecomingFeedbackText ?: return
        val pin = resolvePin(fb) ?: return
        FirebaseDatabase.getInstance().getReference(AppConfig.HOMECOMING_NODE)
            .setValue(mapOf("dateMillis" to 0L, "pin" to pin))
            .addOnSuccessListener {
                WidgetData.saveHomecomingDate(this, 0L)
                ElmatepeWidgetProvider.updateAll(this)
                refreshAllUI()
                showFeedback(fb, "Eve dönüş sayacı kaldırıldı.", false)
            }
            .addOnFailureListener { showFeedback(fb, "Hata: ${it.message}", true) }
    }

    private fun sendQuickReply(replyText: String) {
        val pin = resolvePin(inboxFeedbackText) ?: return
        FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
            .setValue(mapOf("type" to "quick_reply", "msg" to replyText, "ts" to System.currentTimeMillis(), "pin" to pin))
            .addOnSuccessListener {
                showFeedback(inboxFeedbackText, "✅ Gönderildi: $replyText", false)
            }
            .addOnFailureListener { showFeedback(inboxFeedbackText, "Hata: ${it.message}", true) }
    }

    private fun refreshFontSelection(activeIdx: Int) {
        fontButtons.forEachIndexed { i, tv ->
            val selected = i == activeIdx
            tv.background = roundRect(if (selected) bgCard else bgInput, 10, if (selected) redSoft else borderGray)
            tv.setTextColor(if (selected) Color.WHITE else textMuted)
        }
    }

    private fun refreshAnimSelection(activeIdx: Int) {
        animButtons.forEachIndexed { i, tv ->
            val selected = i == activeIdx
            tv.background = roundRect(if (selected) bgCard else bgInput, 10, if (selected) redSoft else borderGray)
        }
    }

    private fun refreshSwatchSelection(activeIdx: Int) {
        swatchViews.forEachIndexed { i, v ->
            val bgHex = colorSwatches[i].first
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(bgHex))
                if (i == activeIdx) setStroke(dp(3), Color.WHITE) else setStroke(dp(1), Color.parseColor("#64748B"))
            }
        }
    }

    private fun updatePreviewStyle() {
        val bgInt = try { Color.parseColor(selectedBgHex) } catch (_: Exception) { bgCard }
        val fgInt = try { Color.parseColor(selectedFgHex) } catch (_: Exception) { Color.WHITE }
        previewBox.background = roundRect(bgInt, 22, borderGray)
        previewTitle.setTextColor(fgInt)
        previewText.setTextColor(fgInt)
        previewCountdown.setTextColor(fgInt)
        previewTitle.typeface = WidgetData.getTypeface(selectedFont)
        previewText.typeface = WidgetData.getTypeface(selectedFont)

        val hcTxt = WidgetData.getHomecomingText(this)
        if (hcTxt.isNotBlank()) {
            previewCountdown.text = hcTxt
            previewCountdown.visibility = View.VISIBLE
        } else {
            previewCountdown.visibility = View.GONE
        }

        val len = msgInput.text.toString().trim().length
        val hasImg = previewImg.visibility == View.VISIBLE
        val sp = if (hasImg) {
            if (len <= 30) 17f else 14f
        } else {
            when {
                len <= 20 -> 23f
                len <= 55 -> 19f
                else -> 16f
            }
        }
        previewText.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
    }

    private fun resolvePin(feedbackTarget: TextView): String? {
        val p = pinInput.text.toString().trim().ifBlank { AppConfig.getSavedPin(this) }
        if (p.isBlank()) {
            pinBar.visibility = View.VISIBLE
            showFeedback(feedbackTarget, "Önce yukarıdan şifre (PIN) girip Kaydet'e bas!", true)
            return null
        }
        AppConfig.savePin(this, p)
        return p
    }

    private fun pushInstantPhoto() {
        val pin = resolvePin(instantFeedbackText) ?: return
        if (instantPhotoB64.isBlank()) {
            showFeedback(instantFeedbackText, "Önce fotoğraf çek veya seç.", true)
            return
        }
        showFeedback(instantFeedbackText, "Gönderiliyor...", false)
        val payload = mapOf(
            "imageBase64" to instantPhotoB64,
            "ts" to System.currentTimeMillis(),
            "pin" to pin
        )
        FirebaseDatabase.getInstance().getReference(AppConfig.PHOTO_SEND_NODE).setValue(payload)
            .addOnSuccessListener {
                showFeedback(instantFeedbackText, "✅ Fotoğraf gönderildi! Ana ekrana düştü.", false)
                instantPhotoB64 = ""
                instantPreviewWrap.visibility = View.GONE
            }
            .addOnFailureListener { showFeedback(instantFeedbackText, "Hata: ${it.message}", true) }
    }

    private fun pushWidgetMessage(voiceOnly: Boolean) {
        val fbView = if (voiceOnly) audioStatusText else msgFeedbackText
        val pin = resolvePin(fbView) ?: return
        val title = titleInput.text.toString().trim().ifBlank { "BAŞLIK" }
        val msg = if (voiceOnly) "🔊 Sesli not gönderdim, dinle ❤️" else msgInput.text.toString().trim()
        val photo = if (voiceOnly) "" else selectedPhotoB64
        if (msg.isBlank() && photo.isBlank() && recordedAudioB64.isBlank()) {
            showFeedback(fbView, "Önce bir mesaj, fotoğraf veya ses ekle.", true)
            return
        }

        showFeedback(fbView, "Gönderiliyor...", false)
        val payload = mapOf(
            "pin" to pin,
            "title" to title,
            "message" to msg,
            "imageBase64" to photo,
            "audioBase64" to recordedAudioB64,
            "animation" to selectedAnim,
            "bgColor" to selectedBgHex,
            "fgColor" to selectedFgHex,
            "font" to selectedFont,
            "updatedAt" to System.currentTimeMillis()
        )
        FirebaseDatabase.getInstance().getReference(AppConfig.SEND_WIDGET_NODE).setValue(payload)
            .addOnSuccessListener {
                showFeedback(fbView, if (voiceOnly) "✅ Sesli not gönderildi!" else "✅ Mesaj gönderildi!", false)
                recordedAudioB64 = ""
                quickSendVoiceBtn.visibility = View.GONE
                if (!voiceOnly) audioStatusText.visibility = View.GONE
                updatePreviewBadge()
            }
            .addOnFailureListener { showFeedback(fbView, "Hata: ${it.message}", true) }
    }

    private fun pushQuickStatus(statusStr: String) {
        val pin = resolvePin(statusFeedbackText) ?: return
        val (pct, chg) = AppConfig.readBattery(this)
        val map = mutableMapOf<String, Any>("status" to statusStr, "pin" to pin, "updatedAt" to System.currentTimeMillis())
        if (pct >= 0) { map["battery"] = pct; map["charging"] = chg }
        FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE).updateChildren(map)
            .addOnSuccessListener { showFeedback(statusFeedbackText, "✅ Durum gönderildi: $statusStr", false) }
            .addOnFailureListener { showFeedback(statusFeedbackText, "Hata: ${it.message}", true) }
    }

    private fun waterSharedFlower() {
        val pin = resolvePin(flowerFeedbackText) ?: return
        val ref = FirebaseDatabase.getInstance().getReference(AppConfig.FLOWER_NODE)
        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val curCount = snapshot.child("waterCount").getValue(Int::class.java) ?: 0
                val now = System.currentTimeMillis()
                val newCount = curCount + 1
                ref.setValue(mapOf("lastWateredAt" to now, "waterCount" to newCount, "byWho" to AppConfig.WHO_LABEL, "pin" to pin))
                FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
                    .setValue(mapOf("type" to "watered_flower", "ts" to now, "pin" to pin))
                WidgetData.saveFlowerState(this@MainActivity, now, newCount, AppConfig.WHO_LABEL)
                StatusWidgetProvider.updateAll(this@MainActivity)
                refreshSharedUI()
                playFullScreenAnim("flowers")
                showFeedback(flowerFeedbackText, "✅ Çiçeğimiz sulandı 🌺💧", false)
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun sendRingPhoneEvent() {
        val pin = resolvePin(ringFeedbackText) ?: return
        FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
            .setValue(mapOf("type" to "ring_phone", "ts" to System.currentTimeMillis(), "pin" to pin))
            .addOnSuccessListener { showFeedback(ringFeedbackText, "✅ Alarm gönderildi! Tuşa basana kadar çalar.", false) }
            .addOnFailureListener { showFeedback(ringFeedbackText, "Hata: ${it.message}", true) }
    }

    private fun markAsSeen(autoTriggered: Boolean) {
        val pin = resolvePin(inboxFeedbackText) ?: return
        val incoming = WidgetData.loadIncoming(this)
        val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
        val lastSeenAt = prefs.getLong("last_seen_updated_at", 0L)
        if (autoTriggered && incoming.updatedAt <= lastSeenAt) return
        prefs.edit().putLong("last_seen_updated_at", incoming.updatedAt).apply()

        FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
            .setValue(mapOf("type" to "seen", "ts" to System.currentTimeMillis(), "pin" to pin))
            .addOnSuccessListener {
                seenBtn.text = "Görüldü Onayı Gönderildi ✓"
                if (!autoTriggered) showFeedback(inboxFeedbackText, "✅ ${AppConfig.PARTNER_LABEL} bilgilendirildi ❤️", false)
            }
    }

    private fun toggleAutoGeo() {
        val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
        val cur = prefs.getBoolean("auto_geo_enabled", false)
        if (!cur) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 44)
                geoFeedbackText?.let { showFeedback(it, "Konum iznini onaylayıp tekrar AÇ'a bas.", true) }
                return
            }
        }
        prefs.edit().putBoolean("auto_geo_enabled", !cur).apply()
        refreshGeoUI()
        startSyncService()
        geoFeedbackText?.let {
            showFeedback(it, if (!cur) "✅ Otomatik konum açıldı." else "Otomatik konum kapatıldı.", false)
        }
    }

    @SuppressLint("MissingPermission")
    private fun fetchFreshLocation(onResult: (Location?) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 44)
            onResult(null)
            return
        }
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val provider = when {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (provider != null) {
                try {
                    lm.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(this), Consumer { fresh ->
                        onResult(fresh ?: SyncService.getBestCachedLocation(this))
                    })
                    return
                } catch (_: Exception) {}
            }
        }
        onResult(SyncService.getBestCachedLocation(this))
    }

    private fun saveCurrentLocationForZone(zoneKey: String, label: String) {
        geoFeedbackText?.let { showFeedback(it, "📍 Konum alınıyor...", false) }
        fetchFreshLocation { loc ->
            if (loc == null) {
                geoFeedbackText?.let { showFeedback(it, "Konum alınamadı; telefonun Konum (GPS) ayarını açıp tekrar dene veya Haritadan Yapıştır kullan.", true) }
                return@fetchFreshLocation
            }
            saveCoordinates(zoneKey, label, loc.latitude, loc.longitude)
        }
    }

    private fun parseLatLng(raw: String): Pair<Double, Double>? {
        val m = Regex("""(-?\d{1,2}\.\d{3,})\s*,\s*(-?\d{1,3}\.\d{3,})""").find(raw) ?: return null
        val lat = m.groupValues[1].toDoubleOrNull() ?: return null
        val lng = m.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        return lat to lng
    }

    private fun showCoordinateDialog(zoneKey: String, label: String) {
        val input = EditText(this).apply {
            hint = "Örn: 41.10552, 29.02521"
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        AlertDialog.Builder(this)
            .setTitle("$label Koordinatı Yapıştır")
            .setMessage("Google Haritalar'da istediğin yere basılı tutup kırmızı iğne bırak, çıkan enlem-boylamı kopyalayıp buraya yapıştır:")
            .setView(input)
            .setPositiveButton("Kaydet") { _, _ ->
                val parsed = parseLatLng(input.text.toString())
                if (parsed == null) {
                    geoFeedbackText?.let { showFeedback(it, "Geçerli koordinat bulunamadı (Örn: 41.1055, 29.0252).", true) }
                } else {
                    saveCoordinates(zoneKey, label, parsed.first, parsed.second)
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun saveCoordinates(zoneKey: String, label: String, lat: Double, lng: Double) {
        getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
            .putFloat("${zoneKey}_lat", lat.toFloat())
            .putFloat("${zoneKey}_lng", lng.toFloat())
            .apply()
        refreshGeoUI()
        val coords = String.format("%.4f, %.4f", lat, lng)
        geoFeedbackText?.let { showFeedback(it, "✅ $label kaydedildi ($coords)", false) }
    }

    private fun testGeoNow() {
        val fb = geoFeedbackText ?: return
        val pin = resolvePin(fb) ?: return
        val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
        if (prefs.getFloat("campus_lat", 0f) == 0f && prefs.getFloat("aunt_lat", 0f) == 0f) {
            showFeedback(fb, "Önce Kampüs veya Teyze konumunu kaydet.", true)
            return
        }
        showFeedback(fb, "🔄 Konum kontrol ediliyor...", false)
        fetchFreshLocation { loc ->
            if (loc == null) {
                showFeedback(fb, "Konum alınamadı, GPS'i açıp tekrar dene.", true)
                return@fetchFreshLocation
            }
            val (zoneKey, statusLabel) = SyncService.evaluateZone(this, loc)
            prefs.edit().putString("last_geo_zone", zoneKey).putString("last_geo_label", statusLabel).apply()
            FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE)
                .updateChildren(mapOf("status" to statusLabel, "pin" to pin, "updatedAt" to System.currentTimeMillis()))
                .addOnSuccessListener {
                    refreshGeoUI()
                    showFeedback(fb, "✅ Algılandı ve gönderildi: $statusLabel", false)
                }
                .addOnFailureListener { showFeedback(fb, "Hata: ${it.message}", true) }
        }
    }

    private fun refreshGeoUI() {
        val btn = geoToggleBtn ?: return
        val info = geoInfoText ?: return
        val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean("auto_geo_enabled", false)
        val hasCamp = prefs.getFloat("campus_lat", 0f) != 0f
        val hasAunt = prefs.getFloat("aunt_lat", 0f) != 0f
        val lastLbl = prefs.getString("last_geo_label", "") ?: ""

        btn.text = if (enabled) "AÇIK" else "KAPALI"
        btn.setTextColor(Color.WHITE)
        btn.background = roundRect(if (enabled) greenOk else bgInput, 10, borderGray)

        val campSt = if (hasCamp) "Kampüs ✓" else "Kampüs —"
        val auntSt = if (hasAunt) "Teyze ✓" else "Teyze —"
        val lastPart = if (lastLbl.isNotBlank()) " • Son: $lastLbl" else ""
        info.text = if (enabled) {
            "Aktif ($campSt | $auntSt$lastPart)\nKayıtlı iki yerin dışındayken otomatik '🚶 Dışarıda' yazar."
        } else {
            "Kapalı ($campSt | $auntSt)\nAçtığında: Kampüste, Teyzesinde veya Dışarıda olarak günceller."
        }
    }

    private fun refreshInboxUI() {
        val data = WidgetData.loadIncoming(this)
        val bg = try { Color.parseColor(data.bgColor) } catch (_: Exception) { bgCard }
        val fg = try { Color.parseColor(data.fgColor) } catch (_: Exception) { textLight }

        inboxCard.background = roundRect(bg, 22, borderGray)
        inboxTitle.setTextColor(fg)
        inboxTitle.typeface = WidgetData.getTypeface(data.font)
        inboxTitle.text = data.title.ifBlank { "BAŞLIK" }
        inboxText.setTextColor(fg)
        inboxText.typeface = WidgetData.getTypeface(data.font)
        inboxText.text = data.message.ifBlank { "Henüz mesaj gelmedi ❤️" }

        val hcTxt = WidgetData.getHomecomingText(this)
        if (hcTxt.isNotBlank()) {
            inboxCountdown.setTextColor(fg)
            inboxCountdown.text = hcTxt
            inboxCountdown.visibility = View.VISIBLE
        } else {
            inboxCountdown.visibility = View.GONE
        }

        val bmp = WidgetData.decodeBitmap(data.imageBase64, roundedCorners = true)
        if (bmp != null) {
            inboxImg.setImageBitmap(bmp)
            inboxImg.visibility = View.VISIBLE
        } else {
            inboxImg.visibility = View.GONE
        }

        playVoiceBtn.visibility = if (data.audioBase64.isNotBlank()) View.VISIBLE else View.GONE
        replayAnimBtn.visibility = if (data.animation != "none" && data.animation.isNotBlank()) View.VISIBLE else View.GONE

        val lastSeenAt = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).getLong("last_seen_updated_at", 0L)
        seenBtn.text = if (data.updatedAt > 0L && data.updatedAt <= lastSeenAt) "Görüldü Onayı Gönderildi ✓" else "Gördüm ❤️"

        val (instB64, _) = WidgetData.loadInstantPhoto(this)
        val instBmp = WidgetData.decodeBitmap(instB64, roundedCorners = true, squareCrop = true)
        if (instBmp != null) {
            inboxInstantPhotoImg.setImageBitmap(instBmp)
            inboxInstantPhotoCard.visibility = View.VISIBLE
        } else {
            inboxInstantPhotoCard.visibility = View.GONE
        }
    }

    private fun refreshSharedUI() {
        val (label, count, byWho) = WidgetData.getFlowerInfo(this)
        flowerStateText.text = label
        flowerSubText.text = if (byWho.isNotBlank()) "Toplam sulama: $count • Son sulayan: $byWho" else "Toplam sulama: $count"

        val hcTxt = WidgetData.getHomecomingText(this)
        if (AppConfig.IS_SON) {
            homecomingCard.visibility = View.VISIBLE
            homecomingStatusText.text = hcTxt.ifBlank { "Henüz tarih seçilmedi" }
        } else {
            if (hcTxt.isNotBlank()) {
                homecomingCard.visibility = View.VISIBLE
                homecomingStatusText.text = hcTxt
            } else {
                homecomingCard.visibility = View.GONE
            }
        }
    }

    private fun launchFullCamera(forInstant: Boolean) {
        try {
            cameraTargetIsInstant = forInstant
            val f = File(cacheDir, "cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
            pendingCameraUri = uri
            fileCameraLauncher.launch(uri)
        } catch (e: Exception) {
            showFeedback(if (forInstant) instantFeedbackText else msgFeedbackText, "Kamera açılamadı: ${e.message}", true)
        }
    }

    private fun decodeSoftwareBitmap(uri: Uri, maxDim: Int = 520): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val big = maxOf(w, h)
                    if (big > maxDim) {
                        val ratio = maxDim.toFloat() / big
                        decoder.setTargetSize((w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1))
                    }
                }
            } else {
                contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream) ?: return null
                    val big = maxOf(raw.width, raw.height)
                    if (big > maxDim) {
                        val ratio = maxDim.toFloat() / big
                        Bitmap.createScaledBitmap(raw, (raw.width * ratio).toInt().coerceAtLeast(1), (raw.height * ratio).toInt().coerceAtLeast(1), true)
                    } else raw
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun handleInstantPhotoUri(uri: Uri) {
        val bmp = decodeSoftwareBitmap(uri, 520) ?: return
        val sq = WidgetData.centerCropSquare(bmp)
        val baos = ByteArrayOutputStream()
        sq.compress(Bitmap.CompressFormat.JPEG, 78, baos)
        instantPhotoB64 = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        instantPreviewImg.setImageBitmap(WidgetData.roundBitmap(sq, 36f))
        instantPreviewWrap.visibility = View.VISIBLE
        instantFeedbackText.visibility = View.GONE
    }

    private fun handleMessagePhotoUri(uri: Uri) {
        val bmp = decodeSoftwareBitmap(uri, 500) ?: return
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 75, baos)
        selectedPhotoB64 = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        previewImg.setImageBitmap(WidgetData.roundBitmap(bmp, 28f))
        previewImg.visibility = View.VISIBLE
        updatePreviewStyle()
    }

    @Suppress("DEPRECATION")
    private fun createSafeRecorder(): MediaRecorder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else MediaRecorder()
    }

    private fun startVoiceRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 55)
            return
        }
        try {
            audioFile = File(cacheDir, "elmatepe_voice.m4a")
            mediaRecorder = createSafeRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(24000)
                setAudioSamplingRate(16000)
                setOutputFile(audioFile!!.absolutePath)
                prepare()
                start()
            }
            isRecording = true
            recordBtn.text = "🔴 Kaydediliyor... (Bırakınca Durur)"
            recHandler.postDelayed({ if (isRecording) stopVoiceRecording() }, 10_000L)
        } catch (_: Exception) {
            isRecording = false
        }
    }

    private fun stopVoiceRecording() {
        if (!isRecording) return
        isRecording = false
        recHandler.removeCallbacksAndMessages(null)
        recordBtn.text = "🎙️ Basılı Tut Konuş (10 sn)"
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        } catch (_: Exception) {}
        mediaRecorder = null

        val f = audioFile ?: return
        if (f.exists() && f.length() > 500) {
            recordedAudioB64 = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
            quickSendVoiceBtn.visibility = View.VISIBLE
            showFeedback(audioStatusText, "✅ Ses kaydı hazır! Yeşil tuşa basıp gönderebilirsin.", false)
            updatePreviewBadge()
        }
    }

    private fun playIncomingVoice() {
        val b64 = WidgetData.loadIncoming(this).audioBase64
        if (b64.isBlank()) return
        try {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            val tmp = File(cacheDir, "play_incoming.m4a")
            FileOutputStream(tmp).use { it.write(bytes) }
            MediaPlayer().apply {
                setDataSource(tmp.absolutePath)
                prepare()
                start()
                setOnCompletionListener { release() }
            }
        } catch (_: Exception) {
            showFeedback(inboxFeedbackText, "Ses oynatılamadı.", true)
        }
    }

    private fun updatePreviewBadge() {
        previewVoiceBadge.visibility = if (recordedAudioB64.isNotBlank()) View.VISIBLE else View.GONE
        previewAnimBadge.visibility = if (selectedAnim != "none") View.VISIBLE else View.GONE
    }

    private fun playFullScreenAnim(type: String) {
        val emoji = when (type) {
            "hearts" -> "❤️"
            "flowers" -> "🌺"
            "sparkles" -> "✨"
            "envelope" -> "💌"
            else -> return
        }
        animOverlay.removeAllViews()
        animOverlay.visibility = View.VISIBLE
        val w = resources.displayMetrics.widthPixels
        val h = resources.displayMetrics.heightPixels

        for (i in 0 until 22) {
            val tv = TextView(this).apply {
                text = emoji
                textSize = Random.nextInt(24, 42).toFloat()
                x = Random.nextInt(20, (w - 80).coerceAtLeast(40)).toFloat()
                y = -120f
            }
            animOverlay.addView(tv)
            tv.animate()
                .translationY(h + 150f)
                .rotation(Random.nextInt(-180, 180).toFloat())
                .setStartDelay((i * 75).toLong())
                .setDuration(Random.nextLong(1400, 2200))
                .withEndAction {
                    if (i == 21) animOverlay.visibility = View.GONE
                }
                .start()
        }
    }

    private fun requestPinWidget(cls: Class<*>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(AppWidgetManager::class.java)
            val provider = ComponentName(this, cls)
            if (mgr.isRequestPinAppWidgetSupported) {
                val cb = PendingIntent.getBroadcast(this, 0, Intent(this, cls), PendingIntent.FLAG_IMMUTABLE)
                mgr.requestPinAppWidget(provider, null, cb)
                return
            }
        }
        Toast.makeText(this, "Ana ekrana basılı tutup Widget'lar menüsünden Elmatepe'yi ekleyin.", Toast.LENGTH_LONG).show()
    }

    private fun startSyncService() {
        val intent = Intent(this, SyncService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
    }

    private fun requestRuntimePermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) ActivityCompat.requestPermissions(this, needed.toTypedArray(), 11)
    }

    private fun makeFeedbackView() = TextView(this).apply {
        textSize = 14f
        setTypeface(null, Typeface.BOLD)
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(0, dp(8), 0, dp(2))
    }

    private fun showFeedback(view: TextView, msg: String, isError: Boolean) {
        view.setTextColor(if (isError) redSoft else Color.parseColor("#4ADE80"))
        view.text = msg
        view.visibility = View.VISIBLE
    }

    private fun makeSmallLabel(txt: String, topDp: Int = 0) = TextView(this).apply {
        text = txt
        textSize = 13f
        setTextColor(textMuted)
        setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(topDp)
            bottomMargin = dp(6)
        }
    }

    private fun makeCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = roundRect(bgCard, 18, borderGray)
        setPadding(dp(15), dp(15), dp(15), dp(15))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
    }

    private fun makeTabButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        textSize = 14f
        setTypeface(null, Typeface.BOLD)
        isAllCaps = false
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        setOnClickListener { onClick() }
    }

    private fun makeGrayButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        textSize = 13f
        setTextColor(textLight)
        isAllCaps = false
        background = roundRect(bgInput, 12, borderGray)
        setPadding(dp(10), dp(12), dp(10), dp(12))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        setOnClickListener { onClick() }
    }

    private fun makeFullGrayButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        textSize = 14f
        setTextColor(textLight)
        isAllCaps = false
        background = roundRect(bgInput, 12, borderGray)
        setPadding(dp(12), dp(12), dp(12), dp(12))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setOnClickListener { onClick() }
    }

    private fun makeRedOutlineButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        textSize = 15f
        setTextColor(Color.parseColor("#FCA5A5"))
        setTypeface(null, Typeface.BOLD)
        isAllCaps = false
        background = roundRect(bgInput, 12, redPrimary)
        setPadding(dp(14), dp(13), dp(14), dp(13))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setOnClickListener { onClick() }
    }

    private fun roundRect(fillColor: Int, radiusDp: Int, strokeColor: Int) = GradientDrawable().apply {
        setColor(fillColor)
        cornerRadius = dp(radiusDp).toFloat()
        if (strokeColor != 0) setStroke(dp(1), strokeColor)
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}