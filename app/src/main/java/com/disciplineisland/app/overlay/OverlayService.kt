package com.disciplineisland.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.disciplineisland.app.DisplayFormat
import com.disciplineisland.app.Growth
import com.disciplineisland.app.IslandArtDrawable
import com.disciplineisland.app.IslandBackgroundDrawable
import com.disciplineisland.app.IslandFonts
import com.disciplineisland.app.IslandPrefs
import com.disciplineisland.app.OverlayState
import com.disciplineisland.app.PhotoStore
import com.disciplineisland.app.TaskStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class OverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private var overlayView: FrameLayout? = null
    private var content: LinearLayout? = null
    private var artView: View? = null
    private var capsuleView: TextView? = null
    private var clockView: TextView? = null
    private var textView: TextView? = null
    private var countdownView: TextView? = null
    private var checkinView: TextView? = null
    private var dotView: TextView? = null
    private var handleBox: FrameLayout? = null
    private var handleDot: View? = null
    private var collapsed = false
    private lateinit var params: WindowManager.LayoutParams
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var settingsListener: SharedPreferences.OnSharedPreferenceChangeListener
    private var cachedPhotoPath: String? = null
    private var cachedPhoto: Bitmap? = null

    private val ticker = object : Runnable {
        override fun run() {
            refreshDynamicText()
            handler.postDelayed(this, 1000L)
        }
    }

    private val resumeRunnable = Runnable {
        applyAppearance()
        syncTicker()
    }

    private var lastQuotaCheck = 0L

    /** Checks the screen-usage reminder once a second (usage stats itself at most every 15 s). */
    private val reminderTicker = object : Runnable {
        override fun run() {
            checkReminder()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        OverlayState.running = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            handler.post {
                applyAppearance()
                applyPositionFromFrac()
                syncTicker()
            }
        }
        IslandPrefs.prefs(this).registerOnSharedPreferenceChangeListener(settingsListener)
        handler.postDelayed(reminderTicker, 1200L)
    }

    /**
     * Screen-usage reminder: 今日额度 (fired once per day when today's usage reaches the quota)
     * and 倒计时 (fired when the chosen duration ends). Firing turns the overlay deep red with 「时间到」.
     */
    private fun checkReminder() {
        val prefs = IslandPrefs.prefs(this)
        if (!prefs.getBoolean(IslandPrefs.KEY_REMIND_ON, false)) return
        if (prefs.getBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false)) return
        val mode = prefs.getString(IslandPrefs.KEY_REMIND_MODE, "quota") ?: "quota"
        val now = System.currentTimeMillis()
        val minutes = prefs.getInt(IslandPrefs.KEY_REMIND_MINUTES, 60).coerceIn(1, 600)
        if (mode == "countdown") {
            val end = prefs.getLong(IslandPrefs.KEY_REMIND_CD_END, 0L)
            if (end > 0L && now >= end) {
                prefs.edit()
                    .putLong(IslandPrefs.KEY_REMIND_CD_END, 0L)
                    .putBoolean(IslandPrefs.KEY_REMIND_ON, false)
                    .putBoolean(IslandPrefs.KEY_ALERT_ACTIVE, true)
                    .apply()
                vibrateReminder(prefs)
            }
            return
        }
        val today = TaskStore.today()
        if (prefs.getString(IslandPrefs.KEY_QUOTA_ALERT_DAY, "") == today) return
        if (now - lastQuotaCheck < 15_000L) return
        lastQuotaCheck = now
        if (!com.disciplineisland.app.UsageStore.granted(this)) return
        val used = com.disciplineisland.app.UsageStore.todayTotal(this, now)
        if (used >= minutes * 60_000L) {
            prefs.edit()
                .putString(IslandPrefs.KEY_QUOTA_ALERT_DAY, today)
                .putBoolean(IslandPrefs.KEY_ALERT_ACTIVE, true)
                .apply()
            vibrateReminder(prefs)
        }
    }

    private fun vibrateReminder(prefs: SharedPreferences) {
        if (!prefs.getBoolean(IslandPrefs.KEY_REMIND_VIBRATE, true)) return
        try {
            val pattern = longArrayOf(0L, 600L, 200L, 600L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                vm?.defaultVibrator?.vibrate(android.os.VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                if (v != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        v.vibrate(android.os.VibrationEffect.createWaveform(pattern, -1))
                    } else {
                        @Suppress("DEPRECATION")
                        v.vibrate(pattern, -1)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                applyAppearance()
                applyPositionFromFrac()
                syncTicker()
                return START_STICKY
            }
            else -> if (overlayView == null) showOverlay()
        }
        return START_STICKY
    }

    private fun showOverlay() {
        if (overlayView != null) return
        val prefs = IslandPrefs.prefs(this)
        val initForm = prefs.getString(IslandPrefs.KEY_FORM, IslandPrefs.FORM_CARD) ?: IslandPrefs.FORM_CARD
        val (savedW, savedH) = savedFormSize(prefs, initForm)
        val fracX = prefs.getFloat(IslandPrefs.KEY_POS_FRAC_X, -1f)
        val fracY = prefs.getFloat(IslandPrefs.KEY_POS_FRAC_Y, -1f)
        val startX: Int
        val startY: Int
        if (fracX >= 0f && fracY >= 0f) {
            val (sw, sh) = screenSize()
            startX = (fracX * (sw - savedW)).toInt().coerceAtLeast(0)
            startY = (fracY * (sh - savedH)).toInt().coerceAtLeast(0)
        } else {
            startX = prefs.getInt(IslandPrefs.KEY_X, dp(24))
            startY = prefs.getInt(IslandPrefs.KEY_Y, dp(160))
        }
        params = WindowManager.LayoutParams(
            savedW, savedH,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = startX; y = startY }

        val root = FrameLayout(this)
        root.setPadding(dp(10), dp(6), dp(10), dp(6))

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(2), dp(4), dp(2))
        }
        artView = View(this).apply { visibility = View.GONE }
        column.addView(
            artView,
            LinearLayout.LayoutParams(dp(64), dp(46)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(3)
            }
        )
        clockView = makeTextView()
        textView = makeTextView()
        countdownView = makeTextView()
        checkinView = makeTextView()
        listOf(clockView, textView, countdownView, checkinView).forEach { tv ->
            column.addView(tv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        capsuleView = makeTextView().apply {
            visibility = View.GONE
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        root.addView(capsuleView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply { gravity = Gravity.CENTER })

        dotView = makeTextView().apply {
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        root.addView(dotView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        handleBox = buildHandle()
        root.addView(
            handleBox,
            FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP or Gravity.END)
        )

        overlayView = root
        content = column
        attachDragAndResize(root)
        windowManager.addView(root, params)
        applyAppearance()
        syncTicker()
    }

    private fun makeTextView(): TextView = TextView(this).apply {
        gravity = Gravity.CENTER
        includeFontPadding = false
        setTextColor(Color.WHITE)
        setLineSpacing(0f, 1.05f)
    }

    /** Tiny semi-transparent handle at the top-right corner. Long-press toggles position lock. */
    private fun buildHandle(): FrameLayout {
        val box = FrameLayout(this)
        val dot = View(this)
        box.addView(dot, FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER))
        val ink = IslandPrefs.prefs(this).getInt(IslandPrefs.KEY_TEXT, Color.WHITE)
        styleHandle(dot, IslandPrefs.prefs(this).getBoolean(IslandPrefs.KEY_LOCKED, false), ink)
        handleDot = dot

        var downX = 0f
        var downY = 0f
        var longFired = false
        var longPress: Runnable? = null
        val slop = dp(10).toFloat()
        box.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    longFired = false
                    box.alpha = 1f
                    val r = Runnable {
                        if (!longFired) {
                            longFired = true
                            toggleLock(v)
                        }
                    }
                    longPress = r
                    handler.postDelayed(r, 450L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(event.rawX - downX) > slop || abs(event.rawY - downY) > slop) {
                        longPress?.let { handler.removeCallbacks(it) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    longPress?.let { handler.removeCallbacks(it) }
                    box.alpha = handleRestAlpha()
                    true
                }
                else -> true
            }
        }
        return box
    }

    private fun handleRestAlpha(): Float =
        if (IslandPrefs.prefs(this).getBoolean(IslandPrefs.KEY_LOCKED, false)) 0.9f else 0.42f

    private fun styleHandle(dot: View, locked: Boolean, ink: Int) {
        val r = Color.red(ink)
        val g = Color.green(ink)
        val b = Color.blue(ink)
        dot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            if (locked) {
                setColor(Color.argb(160, r, g, b))
                setStroke(dp(1).coerceAtLeast(1), Color.argb(230, r, g, b))
            } else {
                setColor(Color.argb(70, 255, 255, 255))
                setStroke(dp(1).coerceAtLeast(1), Color.argb(145, 255, 255, 255))
            }
        }
    }

    private fun toggleLock(view: View) {
        val prefs = IslandPrefs.prefs(this)
        val locked = !prefs.getBoolean(IslandPrefs.KEY_LOCKED, false)
        prefs.edit().putBoolean(IslandPrefs.KEY_LOCKED, locked).apply()
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        Toast.makeText(
            this,
            if (locked) "位置已锁定 · 长按小按钮解锁" else "已解锁 · 可以拖动和缩放",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun defaultFormSize(form: String): Pair<Int, Int> = when (form) {
        IslandPrefs.FORM_CAPSULE -> dp(220) to dp(56)
        IslandPrefs.FORM_STICKER -> dp(150) to dp(132)
        IslandPrefs.FORM_DOT -> dp(60) to dp(60)
        else -> dp(200) to dp(96)
    }

    private fun clampFormSize(form: String, w: Int, h: Int): Pair<Int, Int> = when (form) {
        IslandPrefs.FORM_DOT -> {
            val d = w.coerceIn(dp(40), dp(120)); d to d
        }
        IslandPrefs.FORM_CAPSULE -> w.coerceIn(dp(120), dp(360)) to h.coerceIn(dp(44), dp(120))
        IslandPrefs.FORM_STICKER -> w.coerceIn(dp(132), dp(360)) to h.coerceIn(dp(124), dp(220))
        else -> w.coerceIn(dp(120), dp(360)) to h.coerceIn(dp(48), dp(220))
    }

    /** Size remembered for each form separately; falls back to the legacy shared size for old installs. */
    private fun savedFormSize(prefs: SharedPreferences, form: String): Pair<Int, Int> {
        val (dw, dh) = defaultFormSize(form)
        var w = prefs.getInt(IslandPrefs.formWidthKey(form), -1)
        var h = prefs.getInt(IslandPrefs.formHeightKey(form), -1)
        if (w < 0 || h < 0) {
            val legacyW = prefs.getInt(IslandPrefs.KEY_W, -1)
            val legacyH = prefs.getInt(IslandPrefs.KEY_H, -1)
            when (form) {
                IslandPrefs.FORM_CARD, IslandPrefs.FORM_STICKER -> {
                    if (w < 0) w = if (legacyW > 0) legacyW else dw
                    if (h < 0) h = if (legacyH > 0) legacyH else dh
                }
                IslandPrefs.FORM_CAPSULE -> {
                    if (w < 0) w = if (legacyW > 0) legacyW else dw
                    if (h < 0) h = dh
                }
                else -> {
                    if (w < 0) w = dw
                    if (h < 0) h = dh
                }
            }
        }
        return clampFormSize(form, w, h)
    }

    /** Keeps the window size in step with the selected form (card / capsule / sticker / dot). */
    private fun applyWindowSize(collapsedFlag: Boolean, form: String) {
        val root = overlayView ?: return
        val prefs = IslandPrefs.prefs(this)
        val (w, h) = if (collapsedFlag && form != IslandPrefs.FORM_DOT) {
            dp(60) to dp(60)
        } else {
            savedFormSize(prefs, form)
        }
        if ((params.width != w || params.height != h) && root.isAttachedToWindow) {
            params.width = w
            params.height = h
            windowManager.updateViewLayout(root, params)
        }
    }

    private fun applyAppearance() {
        val root = overlayView ?: return
        val prefs = IslandPrefs.prefs(this)

        // Paused: hide without stopping the service, wake up when the pause ends.
        handler.removeCallbacks(resumeRunnable)
        val pauseUntil = prefs.getLong(IslandPrefs.KEY_PAUSE_UNTIL, 0L)
        val nowMs = System.currentTimeMillis()
        if (pauseUntil > nowMs) {
            root.visibility = View.INVISIBLE
            handler.removeCallbacks(ticker)
            val delayMs = (pauseUntil - nowMs).coerceAtMost(24L * 3600_000L) + 50L
            handler.postDelayed(resumeRunnable, delayMs)
            return
        }
        root.visibility = View.VISIBLE

        // Reminder fired: every form turns deep red with 「时间到」 until tapped.
        if (prefs.getBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false)) {
            showAlertState(root, prefs)
            return
        }

        val bg = prefs.getInt(IslandPrefs.KEY_BG, 0xFF20272B.toInt())
        val text = prefs.getInt(IslandPrefs.KEY_TEXT, Color.WHITE)
        val alpha = prefs.getFloat(IslandPrefs.KEY_ALPHA, 0.90f).coerceIn(0.05f, 1f)
        val size = prefs.getFloat(IslandPrefs.KEY_TEXT_SIZE, 18f).coerceIn(10f, 40f)
        val font = prefs.getString(IslandPrefs.KEY_FONT, "sans") ?: "sans"
        val radius = prefs.getFloat(IslandPrefs.KEY_RADIUS, 18f).coerceIn(0f, 40f)
        val typeface = IslandFonts.typeface(this, font)

        val form = prefs.getString(IslandPrefs.KEY_FORM, IslandPrefs.FORM_CARD) ?: IslandPrefs.FORM_CARD
        val locked = prefs.getBoolean(IslandPrefs.KEY_LOCKED, false)
        val showHandle = prefs.getBoolean(IslandPrefs.KEY_SHOW_HANDLE, true)
        val isDot = collapsed || form == IslandPrefs.FORM_DOT

        handleBox?.visibility = if (showHandle) View.VISIBLE else View.GONE
        handleBox?.alpha = if (locked) 0.9f else 0.42f
        handleDot?.let { styleHandle(it, locked, text) }

        applyWindowSize(collapsed, form)

        if (isDot) {
            val drawable = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(60).toFloat() / 2f
                setColor(Color.argb((alpha * 255f).toInt(), Color.red(bg), Color.green(bg), Color.blue(bg)))
            }
            root.background = drawable
            content?.visibility = View.GONE
            capsuleView?.visibility = View.GONE
            dotView?.visibility = View.VISIBLE
            dotView?.apply {
                setTextColor(text)
                val dotScale = if (form == IslandPrefs.FORM_DOT && !collapsed) {
                    (params.width.toFloat() / dp(60)).coerceIn(0.75f, 2f)
                } else 1f
                textSize = (size.coerceAtMost(15f) * dotScale).coerceAtMost(30f)
                this.typeface = typeface
                this.text = DisplayFormat.dotText(prefs)
            }
            return
        }

        dotView?.visibility = View.GONE
        val picture = prefs.getString(IslandPrefs.KEY_PICTURE, IslandPrefs.PICTURE_NONE) ?: IslandPrefs.PICTURE_NONE
        val pattern = prefs.getInt(IslandPrefs.KEY_PATTERN, 0)
        val scrim = prefs.getFloat(IslandPrefs.KEY_SCRIM, 0.35f)
        val growthPhoto = ensurePhoto(prefs, picture)
        val stage = Growth.stageForDays(TaskStore.bestCurrentStreak(TaskStore.load(prefs)))
        val density = resources.displayMetrics.density

        when (form) {
            IslandPrefs.FORM_CAPSULE -> {
                root.background = IslandBackgroundDrawable(
                    bgColor = bg, bgAlpha = alpha, cornerPx = dp(100).toFloat(),
                    mode = picture, pattern = pattern, stage = stage, photo = growthPhoto,
                    scrim = scrim, ink = text, density = density
                )
                content?.visibility = View.GONE
                capsuleView?.visibility = View.VISIBLE
                capsuleView?.apply {
                    setTextColor(text)
                    val capScale = (savedFormSize(prefs, form).second.toFloat() / dp(56)).coerceIn(0.85f, 1.9f)
                    textSize = (size.coerceAtMost(22f) * capScale).coerceAtMost(36f)
                    this.typeface = typeface
                    val padEnd = if (picture == IslandPrefs.PICTURE_GROWTH) dp(56) else dp(14)
                    setPadding(dp(14), 0, padEnd, 0)
                    this.text = DisplayFormat.capsuleText(prefs)
                }
            }
            IslandPrefs.FORM_STICKER -> {
                // Sticker: plain card behind, artwork lives in its own tile above the text.
                root.background = IslandBackgroundDrawable(
                    bgColor = bg, bgAlpha = alpha, cornerPx = dpF(radius),
                    mode = IslandPrefs.PICTURE_NONE, pattern = pattern, stage = stage,
                    photo = null, scrim = 0f, ink = text, density = density
                )
                content?.visibility = View.VISIBLE
                capsuleView?.visibility = View.GONE
                artView?.visibility = View.VISIBLE
                val artMode = if (picture == IslandPrefs.PICTURE_NONE) IslandPrefs.PICTURE_GROWTH else picture
                artView?.background = IslandArtDrawable(
                    bgColor = bg, bgAlpha = alpha, mode = artMode, pattern = pattern,
                    stage = stage, photo = growthPhoto, ink = text, density = density
                )
                styleTextViews(text, size.coerceAtMost(28f) * 0.92f, typeface)
                applyContent()
            }
            else -> {
                root.background = IslandBackgroundDrawable(
                    bgColor = bg, bgAlpha = alpha, cornerPx = dpF(radius),
                    mode = picture, pattern = pattern, stage = stage, photo = growthPhoto,
                    scrim = scrim, ink = text, density = density
                )
                content?.visibility = View.VISIBLE
                capsuleView?.visibility = View.GONE
                artView?.visibility = View.GONE
                styleTextViews(text, size, typeface)
                applyContent()
            }
        }
    }

    /** Deep-red 「时间到」 state shared by all four forms. Tapping the window dismisses it. */
    private fun showAlertState(root: FrameLayout, prefs: SharedPreferences) {
        val form = prefs.getString(IslandPrefs.KEY_FORM, IslandPrefs.FORM_CARD) ?: IslandPrefs.FORM_CARD
        val radiusPx = when {
            collapsed || form == IslandPrefs.FORM_DOT -> dp(120).toFloat()
            form == IslandPrefs.FORM_CAPSULE -> dp(120).toFloat()
            else -> dpF(prefs.getFloat(IslandPrefs.KEY_RADIUS, 18f).coerceIn(0f, 40f))
        }
        root.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(Color.rgb(0x7A, 0x12, 0x12))
            setStroke(dp(1).coerceAtLeast(1), Color.rgb(0x56, 0x0B, 0x0B))
        }
        handleBox?.visibility = View.GONE
        content?.visibility = View.GONE
        capsuleView?.visibility = View.GONE
        artView?.visibility = View.GONE
        dotView?.visibility = View.VISIBLE
        dotView?.apply {
            setTextColor(Color.WHITE)
            this.typeface = android.graphics.Typeface.DEFAULT_BOLD
            textSize = when {
                collapsed || form == IslandPrefs.FORM_DOT -> 12f
                form == IslandPrefs.FORM_CAPSULE -> 16f
                else -> 24f
            }
            text = "时间到"
        }
    }

    private fun styleTextViews(color: Int, size: Float, typeface: android.graphics.Typeface) {
        listOf(clockView, textView, countdownView, checkinView).forEach { tv ->
            tv?.apply {
                setTextColor(color)
                textSize = size
                this.typeface = typeface
            }
        }
    }

    private fun ensurePhoto(prefs: SharedPreferences, picture: String): Bitmap? {
        if (picture != IslandPrefs.PICTURE_PHOTO) return null
        val path = prefs.getString(IslandPrefs.KEY_PHOTO_PATH, "") ?: ""
        if (path != cachedPhotoPath) {
            cachedPhotoPath = path
            cachedPhoto = PhotoStore.load(path, 720)
        }
        return cachedPhoto
    }

    /** Visibility and static text of each module, driven by the switches in the app. */
    private fun applyContent() {
        val prefs = IslandPrefs.prefs(this)
        val showClock = prefs.getBoolean(IslandPrefs.KEY_SHOW_CLOCK, true)
        val showText = prefs.getBoolean(IslandPrefs.KEY_SHOW_TEXT, false)
        val customText = prefs.getString(IslandPrefs.KEY_CUSTOM_TEXT, "")?.trim().orEmpty()
        val showCountdown = prefs.getBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, false)
        val showCheckin = prefs.getBoolean(IslandPrefs.KEY_SHOW_CHECKIN, false)
        val countdownTarget = prefs.getLong(IslandPrefs.KEY_COUNTDOWN_TARGET, 0L)

        val hasCustom = showText && customText.isNotEmpty()

        clockView?.visibility = if (showClock) View.VISIBLE else View.GONE
        textView?.apply {
            if (hasCustom) {
                visibility = View.VISIBLE
                text = customText
            } else {
                visibility = View.GONE
            }
        }
        countdownView?.apply {
            if (showCountdown) {
                visibility = View.VISIBLE
                text = DisplayFormat.countdownText(countdownTarget)
            } else {
                visibility = View.GONE
            }
        }
        checkinView?.apply {
            if (showCheckin) {
                visibility = View.VISIBLE
                text = DisplayFormat.checkinText(prefs)
            } else {
                visibility = View.GONE
            }
        }

        // Nothing selected yet: show the placeholder prompt so the floating window never looks empty.
        if (!showClock && !hasCustom && !showCountdown && !showCheckin) {
            textView?.apply {
                visibility = View.VISIBLE
                text = "点击输入文字"
            }
        }
        capsuleView?.text = DisplayFormat.capsuleText(prefs)
        refreshDynamicText()
    }

    /** Text that changes with time: clock, countdown and the single-value forms. */
    private fun refreshDynamicText() {
        val prefs = IslandPrefs.prefs(this)
        if (prefs.getBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false)) return
        val now = System.currentTimeMillis()
        val form = prefs.getString(IslandPrefs.KEY_FORM, IslandPrefs.FORM_CARD) ?: IslandPrefs.FORM_CARD
        if (collapsed || form == IslandPrefs.FORM_DOT) {
            dotView?.text = DisplayFormat.dotText(prefs, now)
            return
        }
        if (form == IslandPrefs.FORM_CAPSULE) {
            capsuleView?.text = DisplayFormat.capsuleText(prefs, now)
            return
        }
        val showClock = prefs.getBoolean(IslandPrefs.KEY_SHOW_CLOCK, true)
        val showCountdown = prefs.getBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, false)
        val target = prefs.getLong(IslandPrefs.KEY_COUNTDOWN_TARGET, 0L)
        if (showClock) {
            clockView?.text = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(now))
        }
        if (showCountdown) {
            countdownView?.text = DisplayFormat.countdownText(target, now)
        }
    }

    /** Only keep a 1-second timer when a live module is actually visible. */
    private fun syncTicker() {
        handler.removeCallbacks(ticker)
        val prefs = IslandPrefs.prefs(this)
        if (prefs.getLong(IslandPrefs.KEY_PAUSE_UNTIL, 0L) > System.currentTimeMillis()) return
        val needsTick = prefs.getBoolean(IslandPrefs.KEY_SHOW_CLOCK, true) ||
            prefs.getBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, false)
        refreshDynamicText()
        if (needsTick) handler.postDelayed(ticker, 1000L)
    }

    /**
     * The in-app stage drags the preview and saves a 0..1 fraction of the free screen area.
     * Convert that fraction back to real pixels so the phone window jumps to the same spot.
     */
    private fun applyPositionFromFrac() {
        val root = overlayView ?: return
        val prefs = IslandPrefs.prefs(this)
        val fx = prefs.getFloat(IslandPrefs.KEY_POS_FRAC_X, -1f)
        val fy = prefs.getFloat(IslandPrefs.KEY_POS_FRAC_Y, -1f)
        if (fx < 0f || fy < 0f) return
        val (sw, sh) = screenSize()
        val nx = (fx * (sw - params.width)).toInt().coerceAtLeast(0)
        val ny = (fy * (sh - params.height)).toInt().coerceAtLeast(0)
        if (nx != params.x || ny != params.y) {
            params.x = nx
            params.y = ny
            windowManager.updateViewLayout(root, params)
        }
    }

    private fun screenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    private fun attachDragAndResize(view: View) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var lastTapAt = 0L
        var initialWidth = params.width
        var initialHeight = params.height
        var downAt = 0L
        var resizing = false
        var moved = false
        view.setOnTouchListener { v, event ->
            val prefs = IslandPrefs.prefs(this)
            // 「时间到」深红状态：轻点一下即解除提醒，不做拖动或折叠。
            if (prefs.getBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false)) {
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    prefs.edit().putBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false).apply()
                }
                return@setOnTouchListener true
            }
            if (prefs.getBoolean(IslandPrefs.KEY_LOCKED, false)) return@setOnTouchListener true
            val form = prefs.getString(IslandPrefs.KEY_FORM, IslandPrefs.FORM_CARD) ?: IslandPrefs.FORM_CARD
            val isDot = collapsed || form == IslandPrefs.FORM_DOT
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialWidth = params.width
                    initialHeight = params.height
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    downAt = System.currentTimeMillis()
                    moved = false
                    // All four forms can be resized from the bottom-right grip; a folded dot is temporary and move-only.
                    val gripPx = if (form == IslandPrefs.FORM_DOT) {
                        (v.width * 0.42f).toInt().coerceAtLeast(dp(16))
                    } else dp(30)
                    resizing = !collapsed &&
                        event.x >= v.width - gripPx && event.y >= v.height - gripPx
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > dp(3) || abs(dy) > dp(3)) moved = true
                    if (resizing) {
                        if (form == IslandPrefs.FORM_DOT) {
                            // Dot scales proportionally to stay a perfect circle (diameter 40–120 dp).
                            val d = (initialWidth + maxOf(dx, dy)).coerceIn(dp(40), dp(120))
                            params.width = d
                            params.height = d
                        } else {
                            val (nw, nh) = clampFormSize(form, initialWidth + dx, initialHeight + dy)
                            params.width = nw
                            params.height = nh
                        }
                    } else {
                        params.x = initialX + dx
                        params.y = initialY + dy
                    }
                    windowManager.updateViewLayout(v, params)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val now = System.currentTimeMillis()
                    val doubleTap = !moved && !resizing && now - downAt < 280L && now - lastTapAt < 380L &&
                        !isDot && form != IslandPrefs.FORM_DOT
                    if (doubleTap) {
                        toggleCollapsed()
                        lastTapAt = 0L
                    } else {
                        if (!moved && !resizing) lastTapAt = now
                        persistWindowState()
                    }
                    true
                }
                else -> true
            }
        }
    }

    private fun toggleCollapsed() {
        val prefs = IslandPrefs.prefs(this)
        if (prefs.getBoolean(IslandPrefs.KEY_LOCKED, false)) return
        val form = prefs.getString(IslandPrefs.KEY_FORM, IslandPrefs.FORM_CARD) ?: IslandPrefs.FORM_CARD
        if (form == IslandPrefs.FORM_DOT) return
        collapsed = !collapsed
        applyAppearance()
        syncTicker()
    }

    private fun persistWindowState() {
        val prefs = IslandPrefs.prefs(this)
        val form = prefs.getString(IslandPrefs.KEY_FORM, IslandPrefs.FORM_CARD) ?: IslandPrefs.FORM_CARD
        // Manual drag wins over the fraction saved from the in-app stage.
        val editor = prefs.edit()
            .putInt(IslandPrefs.KEY_X, params.x).putInt(IslandPrefs.KEY_Y, params.y)
            .putFloat(IslandPrefs.KEY_POS_FRAC_X, -1f).putFloat(IslandPrefs.KEY_POS_FRAC_Y, -1f)
        if (!collapsed) {
            // Every form keeps its own size so switching forms never overwrites another form's size.
            val (w, h) = clampFormSize(form, params.width, params.height)
            editor.putInt(IslandPrefs.formWidthKey(form), w).putInt(IslandPrefs.formHeightKey(form), h)
            if (form == IslandPrefs.FORM_CARD || form == IslandPrefs.FORM_STICKER) {
                editor.putInt(IslandPrefs.KEY_W, w).putInt(IslandPrefs.KEY_H, h)
            }
        }
        editor.apply()
    }

    private fun buildNotification(): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("自律岛正在运行")
        .setContentText("悬浮窗已开启，点击回应用调整内容")
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setOngoing(true)
        .build()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "悬浮窗服务", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun dpF(value: Float): Float = value * resources.displayMetrics.density

    override fun onDestroy() {
        OverlayState.running = false
        handler.removeCallbacks(ticker)
        handler.removeCallbacks(resumeRunnable)
        handler.removeCallbacks(reminderTicker)
        if (::settingsListener.isInitialized) {
            IslandPrefs.prefs(this).unregisterOnSharedPreferenceChangeListener(settingsListener)
        }
        overlayView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        overlayView = null
        content = null
        artView = null
        capsuleView = null
        clockView = null
        textView = null
        countdownView = null
        checkinView = null
        dotView = null
        handleBox = null
        handleDot = null
        cachedPhoto = null
        cachedPhotoPath = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.disciplineisland.action.START"
        const val ACTION_UPDATE = "com.disciplineisland.action.UPDATE"
        const val ACTION_STOP = "com.disciplineisland.action.STOP"
        private const val CHANNEL_ID = "discipline_island_overlay"
        private const val NOTIFICATION_ID = 1001
    }
}
