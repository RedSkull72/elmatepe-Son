package com.elmatepe.son

import android.Manifest
import android.annotation.SuppressLint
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
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private val bgMain = Color.parseColor("#181A1F")
    private val bgCard = Color.parseColor("#23262F")
    private val bgInput = Color.parseColor("#131519")
    private val borderGray = Color.parseColor("#323744")
    private val redPrimary = Color.parseColor("#DC2626")
    private val redSoft = Color.parseColor("#EF4444")
    private val textLight = Color.parseColor("#F8FAFC")
    private val textMuted = Color.parseColor("#94A3B8")

    private lateinit var rootFrame: FrameLayout
    private lateinit var animOverlay: FrameLayout
    private lateinit var tabSendBtn: Button
    private lateinit var tabInboxBtn: Button
    private lateinit var tabSharedBtn: Button
    private lateinit var sendContainer: LinearLayout
    private lateinit var inboxContainer: LinearLayout
    private lateinit var sharedContainer: LinearLayout

    private lateinit var pinInput: EditText
    private lateinit var statusBanner: TextView

    private lateinit var previewBox: LinearLayout
    private lateinit var previewTitle: TextView
    private lateinit var previewBadge: TextView
    private lateinit var previewImg: ImageView
    private lateinit var previewText: TextView
    private lateinit var titleInput: EditText
    private lateinit var msgInput: EditText
    private lateinit var animSpinner: Spinner
    private lateinit var fontSpinner: Spinner
    private lateinit var recordBtn: Button
    private lateinit var audioStatusText: TextView
    private lateinit var geoToggleBtn: Button
    private lateinit var geoInfoText: TextView

    private var selectedPhotoB64 = ""
    private var recordedAudioB64 = ""
    private var selectedBgHex = "#23262F"
    private var selectedFgHex = "#F8FAFC"
    private var selectedAnim = "none"
    private var selectedFont = "default"
    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    private var isRecording = false
    private val recHandler = Handler(Looper.getMainLooper())

    private lateinit var inboxCard: LinearLayout
    private lateinit var inboxTitle: TextView
    private lateinit var inboxImg: ImageView
    private lateinit var inboxText: TextView
    private lateinit var playVoiceBtn: Button
    private lateinit var replayAnimBtn: Button
    private lateinit var seenBtn: Button

    private lateinit var flowerStateText: TextView
    private lateinit var flowerSubText: TextView
    private lateinit var nostalgiaToggleBtn: Button

    private val galleryPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) handleSelectedUri(uri)
    }

    private val cameraPicker = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        if (bmp != null) compressAndSetBitmap(bmp)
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
            setPadding(dp(16), dp(18), dp(16), dp(36))
        }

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
        pinInput = EditText(this).apply {
            hint = "PIN"
            setHintTextColor(textMuted)
            setTextColor(textLight)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(8))
            setText(AppConfig.getSavedPin(this@MainActivity))
            gravity = Gravity.CENTER
            textSize = 14f
            background = roundRect(bgInput, 10, borderGray)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val p = s?.toString()?.trim() ?: ""
                    if (p.length >= 4) AppConfig.savePin(this@MainActivity, p)
                }
            })
        }
        headerRow.addView(logoIcon)
        headerRow.addView(appTitle)
        headerRow.addView(pinInput)
        mainCol.addView(headerRow)

        statusBanner = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#4ADE80"))
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(6))
        }
        mainCol.addView(statusBanner)

        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundRect(bgCard, 14, borderGray)
            setPadding(dp(4), dp(4), dp(4), dp(4))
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

        refreshInboxUI()
        refreshSharedUI()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        AppConfig.pushBatteryNow(this)
        refreshInboxUI()
        refreshSharedUI()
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
        previewBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = roundRect(Color.parseColor(selectedBgHex), 20, borderGray)
            setPadding(dp(16), dp(14), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }
        val topPreviewRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        previewTitle = TextView(this).apply {
            text = "ELMATEPE"
            textSize = 11f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        previewBadge = TextView(this).apply {
            text = "✨ Dokun"
            textSize = 10f
            setTextColor(Color.WHITE)
            background = roundRect(redPrimary, 12, 0)
            setPadding(dp(8), dp(2), dp(8), dp(2))
            visibility = View.GONE
        }
        topPreviewRow.addView(previewTitle)
        topPreviewRow.addView(previewBadge)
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
            text = "Notun burada görünecek..."
            textSize = 18f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(6))
        }
        previewBox.addView(previewText)
        sendContainer.addView(previewBox)

        val formCard = makeCard()
        titleInput = EditText(this).apply {
            setText("ELMATEPE")
            hint = "Üst Başlık"
            setHintTextColor(textMuted)
            setTextColor(textLight)
            background = roundRect(bgInput, 10, borderGray)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) { previewTitle.text = s?.toString()?.ifBlank { "ELMATEPE" } }
            })
        }
        formCard.addView(titleInput)

        msgInput = EditText(this).apply {
            hint = "${AppConfig.PARTNER_LABEL} için not yaz..."
            setHintTextColor(textMuted)
            setTextColor(textLight)
            minLines = 2
            background = roundRect(bgInput, 10, borderGray)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) { previewText.text = s?.toString()?.ifBlank { "Notun burada görünecek..." } }
            })
        }
        formCard.addView(msgInput)

        val photoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        photoRow.addView(makeGrayButton("🖼️ Galeri") { galleryPicker.launch("image/*") })
        photoRow.addView(makeGrayButton("📸 Kamera") { cameraPicker.launch(null) }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(8)
        })
        photoRow.addView(makeGrayButton("✖") {
            selectedPhotoB64 = ""
            previewImg.visibility = View.GONE
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) }
        })
        formCard.addView(photoRow)

        recordBtn = Button(this).apply {
            text = "🎙️ Basılı Tut Sesli Not Kaydet (10 sn)"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 12, 0)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { startVoiceRecording(); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { stopVoiceRecording(); true }
                    else -> false
                }
            }
        }
        formCard.addView(recordBtn)

        audioStatusText = TextView(this).apply {
            text = ""
            textSize = 12f
            setTextColor(Color.parseColor("#FCA5A5"))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        formCard.addView(audioStatusText)

        val spinRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val animKeys = listOf("none", "hearts", "flowers", "sparkles", "envelope")
        val animLabels = listOf("❌ Efekt Yok", "❤️ Kalpler", "🌺 Çiçekler", "✨ Yıldızlar", "💌 Mektup")
        animSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, animLabels)
            background = roundRect(bgInput, 10, borderGray)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    (v as? TextView)?.setTextColor(textLight)
                    selectedAnim = animKeys[pos]
                    updatePreviewBadge()
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        val fontKeys = listOf("default", "serif", "cursive", "mono")
        val fontLabels = listOf("Aa Düz", "Aa Klasik", "Aa El Yazısı", "Aa Modern")
        fontSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, fontLabels)
            background = roundRect(bgInput, 10, borderGray)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(8) }
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    (v as? TextView)?.setTextColor(textLight)
                    selectedFont = fontKeys[pos]
                    previewText.typeface = WidgetData.getTypeface(selectedFont)
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        spinRow.addView(animSpinner)
        spinRow.addView(fontSpinner)
        formCard.addView(spinRow)

        val colorScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
        }
        val colorRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val swatches = listOf(
            "#23262F" to "#F8FAFC",
            "#7F1D1D" to "#FEF2F2",
            "#B91C1C" to "#FFFFFF",
            "#111317" to "#F8FAFC",
            "#374151" to "#F9FAFB",
            "#4C0519" to "#FFE4E6",
            "#F1F5F9" to "#181A1F",
            "#FEF2F2" to "#7F1D1D"
        )
        swatches.forEach { (bg, fg) ->
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(bg))
                    setStroke(dp(2), Color.parseColor("#64748B"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) }
                setOnClickListener {
                    selectedBgHex = bg
                    selectedFgHex = fg
                    previewBox.background = roundRect(Color.parseColor(bg), 20, borderGray)
                    previewTitle.setTextColor(Color.parseColor(fg))
                    previewText.setTextColor(Color.parseColor(fg))
                }
            }
            colorRow.addView(dot)
        }
        colorScroll.addView(colorRow)
        formCard.addView(colorScroll)

        val sendBtn = Button(this).apply {
            text = "Gönder 🚀"
            textSize = 16f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 14, 0)
            setPadding(dp(16), dp(15), dp(16), dp(15))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
            setOnClickListener { pushWidgetMessage() }
        }
        formCard.addView(sendBtn)
        sendContainer.addView(formCard)

        val statusCard = makeCard()
        statusCard.addView(TextView(this).apply {
            text = "1x2 Durum Kartını Güncelle"
            textSize = 14f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
        })
        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        AppConfig.STATUS_OPTIONS.filter { it.isNotBlank() }.forEach { st ->
            val chip = Button(this).apply {
                text = st
                textSize = 12f
                setTextColor(textLight)
                isAllCaps = false
                background = roundRect(bgInput, 18, borderGray)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
                setOnClickListener { pushQuickStatus(st) }
            }
            chipRow.addView(chip)
        }
        chipScroll.addView(chipRow)
        statusCard.addView(chipScroll)
        sendContainer.addView(statusCard)

        val geoCard = makeCard()
        val geoHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        geoHeader.addView(TextView(this).apply {
            text = "📍 Otomatik Konum Durumu"
            textSize = 14f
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
            setPadding(0, dp(6), 0, dp(8))
        }
        geoCard.addView(geoInfoText)

        val geoBtnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        geoBtnRow.addView(makeGrayButton("🏠 Evi Kaydet") { savePresetZone("home") })
        geoBtnRow.addView(makeGrayButton("🎓 Okul / İşi Kaydet") { savePresetZone("work") }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(8)
        })
        geoCard.addView(geoBtnRow)
        sendContainer.addView(geoCard)
        refreshGeoUI()
    }

    private fun buildInboxTab() {
        inboxCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = roundRect(bgCard, 20, borderGray)
            setPadding(dp(18), dp(16), dp(18), dp(18))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
        }
        inboxTitle = TextView(this).apply {
            text = "ELMATEPE"
            textSize = 12f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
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
            textSize = 20f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(10))
        }
        inboxCard.addView(inboxText)

        playVoiceBtn = Button(this).apply {
            text = "🔊 Sesli Notu Dinle"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 12, 0)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            setOnClickListener { playIncomingVoice() }
        }
        inboxCard.addView(playVoiceBtn)

        replayAnimBtn = Button(this).apply {
            text = "✨ Efekti Tekrar Oynat"
            setTextColor(textLight)
            isAllCaps = false
            background = roundRect(bgInput, 12, borderGray)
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
            textSize = 16f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 14, 0)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
            setOnClickListener { markAsSeen(autoTriggered = false) }
        }
        inboxCard.addView(seenBtn)
        inboxContainer.addView(inboxCard)

        val pinCard = makeCard()
        pinCard.addView(TextView(this).apply {
            text = "Ana Ekrana Widget Ekle"
            textSize = 14f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        })
        pinCard.addView(makeRedOutlineButton("+ Ana Mesaj Kartı Ekle") { requestPinWidget(ElmatepeWidgetProvider::class.java) })
        pinCard.addView(makeRedOutlineButton("+ 1x2 Durum Kartı Ekle") { requestPinWidget(StatusWidgetProvider::class.java) }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
        })
        pinCard.addView(makeRedOutlineButton("+ 2x2 Aile Çerçevesi Ekle") { requestPinWidget(PhotoWidgetProvider::class.java) }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
        })
        inboxContainer.addView(pinCard)
    }

    private fun buildSharedTab() {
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
            background = roundRect(redPrimary, 14, 0)
            setPadding(dp(18), dp(15), dp(18), dp(15))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener { waterSharedFlower() }
        }
        flowerCard.addView(waterBtn)
        sharedContainer.addView(flowerCard)

        val ringCard = makeCard()
        ringCard.addView(TextView(this).apply {
            text = "🔔 Telefonuna Bak Uyarısı"
            textSize = 15f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
        })
        ringCard.addView(TextView(this).apply {
            text = "${AppConfig.PARTNER_LABEL} telefonu sessizde veya çantadayken ulaşamazsan yumuşak yükselen uyarı zili çaldırır."
            textSize = 12f
            setTextColor(textMuted)
            setPadding(0, dp(4), 0, dp(10))
        })
        val ringBtn = Button(this).apply {
            text = "🔔 ${AppConfig.PARTNER_LABEL} Telefonuna Baksın"
            textSize = 15f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = roundRect(redPrimary, 14, 0)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener { sendRingPhoneEvent() }
        }
        ringCard.addView(ringBtn)
        sharedContainer.addView(ringCard)

        val settingsCard = makeCard()
        val nostRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        nostRow.addView(TextView(this).apply {
            text = "🖼️ 2x2 Nostalji Döngüsü"
            textSize = 14f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        nostalgiaToggleBtn = Button(this).apply {
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setOnClickListener {
                val next = !WidgetData.isNostalgiaEnabled(this@MainActivity)
                WidgetData.setNostalgiaEnabled(this@MainActivity, next)
                PhotoWidgetProvider.updateAll(this@MainActivity)
                refreshSharedUI()
            }
        }
        nostRow.addView(nostalgiaToggleBtn)
        settingsCard.addView(nostRow)

        settingsCard.addView(makeFullGrayButton("🔓 Kilit Ekranı Üstü İzni (Zil İçin)") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                showBanner("Kilit ekranı izni zaten aktif ✅", false)
            }
        }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(10) })

        settingsCard.addView(makeFullGrayButton("🔋 Pil Kısıtlamasını Kaldır") {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            startActivity(intent)
        }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8) })

        sharedContainer.addView(settingsCard)
    }

    private fun resolvePin(): String? {
        val p = pinInput.text.toString().trim().ifBlank { AppConfig.getSavedPin(this) }
        if (p.isBlank()) {
            showBanner("Önce sağ üstten PIN gir!", true)
            return null
        }
        AppConfig.savePin(this, p)
        return p
    }

    private fun pushWidgetMessage() {
        val pin = resolvePin() ?: return
        val title = titleInput.text.toString().trim().ifBlank { "ELMATEPE" }
        val msg = msgInput.text.toString().trim()
        if (msg.isBlank() && selectedPhotoB64.isBlank() && recordedAudioB64.isBlank()) {
            showBanner("Mesaj, fotoğraf veya ses ekle.", true)
            return
        }

        val db = FirebaseDatabase.getInstance()
        val payload = mapOf(
            "pin" to pin,
            "title" to title,
            "message" to msg,
            "imageBase64" to selectedPhotoB64,
            "audioBase64" to recordedAudioB64,
            "animation" to selectedAnim,
            "bgColor" to selectedBgHex,
            "fgColor" to selectedFgHex,
            "font" to selectedFont,
            "updatedAt" to System.currentTimeMillis()
        )
        db.getReference(AppConfig.SEND_WIDGET_NODE).setValue(payload)
            .addOnSuccessListener {
                showBanner("Gönderildi! Ana ekrana düştü ✅", false)
                if (selectedPhotoB64.isNotBlank()) {
                    db.getReference(AppConfig.GALLERY_NODE).push().setValue(
                        mapOf("imageBase64" to selectedPhotoB64, "ts" to System.currentTimeMillis(), "pin" to pin)
                    )
                }
                recordedAudioB64 = ""
                audioStatusText.text = ""
                updatePreviewBadge()
            }
            .addOnFailureListener { showBanner("Hata: ${it.message}", true) }
    }

    private fun pushQuickStatus(statusStr: String) {
        val pin = resolvePin() ?: return
        val (pct, chg) = AppConfig.readBattery(this)
        val map = mutableMapOf<String, Any>("status" to statusStr, "pin" to pin, "updatedAt" to System.currentTimeMillis())
        if (pct >= 0) { map["battery"] = pct; map["charging"] = chg }
        FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE).updateChildren(map)
            .addOnSuccessListener { showBanner("1x2 Durum güncellendi: $statusStr", false) }
            .addOnFailureListener { showBanner("Hata: ${it.message}", true) }
    }

    private fun waterSharedFlower() {
        val pin = resolvePin() ?: return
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
                showBanner("Çiçeğimiz sulandı 🌺💧", false)
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun sendRingPhoneEvent() {
        val pin = resolvePin() ?: return
        FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
            .setValue(mapOf("type" to "ring_phone", "ts" to System.currentTimeMillis(), "pin" to pin))
            .addOnSuccessListener { showBanner("🔔 ${AppConfig.PARTNER_LABEL} telefonuna uyarı zili gönderildi!", false) }
    }

    private fun markAsSeen(autoTriggered: Boolean) {
        val pin = resolvePin() ?: return
        val incoming = WidgetData.loadIncoming(this)
        val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
        val lastSeenAt = prefs.getLong("last_seen_updated_at", 0L)
        if (autoTriggered && incoming.updatedAt <= lastSeenAt) return
        prefs.edit().putLong("last_seen_updated_at", incoming.updatedAt).apply()

        FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
            .setValue(mapOf("type" to "seen", "ts" to System.currentTimeMillis(), "pin" to pin))
            .addOnSuccessListener {
                seenBtn.text = "Görüldü Onayı Gönderildi ✓"
                if (!autoTriggered) showBanner("${AppConfig.PARTNER_LABEL} bilgilendirildi ❤️", false)
            }
    }

    private fun toggleAutoGeo() {
        val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
        val cur = prefs.getBoolean("auto_geo_enabled", false)
        if (!cur) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 44)
                return
            }
        }
        prefs.edit().putBoolean("auto_geo_enabled", !cur).apply()
        refreshGeoUI()
        startSyncService()
    }

    @SuppressLint("MissingPermission")
    private fun savePresetZone(zoneKey: String) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 44)
            return
        }
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val loc: Location? = try {
            lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        } catch (_: Exception) { null }
        if (loc == null) {
            showBanner("Konum alınamadı, GPS'i açıp tekrar dene.", true)
            return
        }
        getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
            .putFloat("${zoneKey}_lat", loc.latitude.toFloat())
            .putFloat("${zoneKey}_lng", loc.longitude.toFloat())
            .apply()
        refreshGeoUI()
        showBanner(if (zoneKey == "home") "🏠 Ev konumu kaydedildi!" else "🎓 Okul/İş konumu kaydedildi!", false)
    }

    private fun refreshGeoUI() {
        val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean("auto_geo_enabled", false)
        val hasHome = prefs.getFloat("home_lat", 0f) != 0f
        val hasWork = prefs.getFloat("work_lat", 0f) != 0f

        geoToggleBtn.text = if (enabled) "AÇIK" else "KAPALI"
        geoToggleBtn.setTextColor(Color.WHITE)
        geoToggleBtn.background = roundRect(if (enabled) redPrimary else bgInput, 10, borderGray)

        val homeSt = if (hasHome) "Ev ✓" else "Ev —"
        val workSt = if (hasWork) "Okul/İş ✓" else "Okul/İş —"
        geoInfoText.text = if (enabled) {
            "Aktif ($homeSt | $workSt): Kayıtlı bölgeye girince 1x2 kart otomatik güncellenir."
        } else {
            "Kapalı ($homeSt | $workSt): Sadece sen açtığında bölge durumunu günceller."
        }
    }

    private fun refreshInboxUI() {
        val data = WidgetData.loadIncoming(this)
        val bg = try { Color.parseColor(data.bgColor) } catch (_: Exception) { bgCard }
        val fg = try { Color.parseColor(data.fgColor) } catch (_: Exception) { textLight }

        inboxCard.background = roundRect(bg, 20, borderGray)
        inboxTitle.setTextColor(fg)
        inboxTitle.text = data.title.ifBlank { "ELMATEPE" }
        inboxText.setTextColor(fg)
        inboxText.typeface = WidgetData.getTypeface(data.font)
        inboxText.text = data.message.ifBlank { "Henüz mesaj gelmedi ❤️" }

        val bmp = WidgetData.decodeBitmap(data.imageBase64)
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
    }

    private fun refreshSharedUI() {
        val (label, count, byWho) = WidgetData.getFlowerInfo(this)
        flowerStateText.text = label
        flowerSubText.text = if (byWho.isNotBlank()) "Toplam sulama: $count • Son sulayan: $byWho" else "Toplam sulama: $count"

        val nostOn = WidgetData.isNostalgiaEnabled(this)
        val galCount = WidgetData.loadGallery(this).size
        nostalgiaToggleBtn.text = if (nostOn) "AÇIK ($galCount)" else "KAPALI"
        nostalgiaToggleBtn.setTextColor(Color.WHITE)
        nostalgiaToggleBtn.background = roundRect(if (nostOn) redPrimary else bgInput, 10, borderGray)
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
        recordBtn.text = "🎙️ Basılı Tut Sesli Not Kaydet (10 sn)"
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        } catch (_: Exception) {}
        mediaRecorder = null

        val f = audioFile ?: return
        if (f.exists() && f.length() > 500) {
            recordedAudioB64 = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
            audioStatusText.text = "✅ Sesli not hazır (Gönder'e bas)"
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
            showBanner("Ses oynatılamadı.", true)
        }
    }

    private fun handleSelectedUri(uri: Uri) {
        try {
            val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri))
            } else {
                @Suppress("DEPRECATION")
                BitmapFactory.decodeStream(contentResolver.openInputStream(uri))
            }
            if (bmp != null) compressAndSetBitmap(bmp)
        } catch (_: Exception) {}
    }

    private fun compressAndSetBitmap(raw: Bitmap) {
        val maxDim = 500f
        val ratio = minOf(maxDim / raw.width, maxDim / raw.height, 1f)
        val scaled = Bitmap.createScaledBitmap(raw, (raw.width * ratio).toInt(), (raw.height * ratio).toInt(), true)
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 75, baos)
        selectedPhotoB64 = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        previewImg.setImageBitmap(scaled)
        previewImg.visibility = View.VISIBLE
    }

    private fun updatePreviewBadge() {
        when {
            recordedAudioB64.isNotBlank() -> { previewBadge.text = "🔊 Sesli"; previewBadge.visibility = View.VISIBLE }
            selectedAnim != "none" -> { previewBadge.text = "✨ Dokun"; previewBadge.visibility = View.VISIBLE }
            else -> previewBadge.visibility = View.GONE
        }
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

    private fun showBanner(msg: String, isError: Boolean) {
        statusBanner.setTextColor(if (isError) redSoft else Color.parseColor("#4ADE80"))
        statusBanner.text = msg
    }

    private fun makeCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = roundRect(bgCard, 16, borderGray)
        setPadding(dp(14), dp(14), dp(14), dp(14))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
    }

    private fun makeTabButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        textSize = 13f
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
        background = roundRect(bgInput, 10, borderGray)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        setOnClickListener { onClick() }
    }

    private fun makeFullGrayButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        textSize = 13f
        setTextColor(textLight)
        isAllCaps = false
        background = roundRect(bgInput, 10, borderGray)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setOnClickListener { onClick() }
    }

    private fun makeRedOutlineButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        textSize = 14f
        setTextColor(Color.parseColor("#FCA5A5"))
        setTypeface(null, Typeface.BOLD)
        isAllCaps = false
        background = roundRect(bgInput, 12, redPrimary)
        setPadding(dp(14), dp(12), dp(14), dp(12))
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