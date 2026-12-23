package com.disciplineisland.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.disciplineisland.app.DisplayFormat
import com.disciplineisland.app.IslandPrefs
import com.disciplineisland.app.OverlayState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private var overlayView: FrameLayout? = null
    private var content: LinearLayout? = null
    private var clockView: TextView? = null
    private var textView: TextView? = null
    private var countdownView: TextView? = null
    private var checkinView: TextView? = null
    private var dotView: TextView? = null
    private var collapsed = false
    private lateinit var params: WindowManager.LayoutParams
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var settingsListener: SharedPreferences.OnSharedPreferenceChangeListener

    private val ticker = object : Runnable {
        override fun run() {
            refreshDynamicText()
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
                syncTicker()
            }
        }
        IslandPrefs.prefs(this).registerOnSharedPreferenceChangeListener(settingsListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                applyAppearance()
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
        val savedX = prefs.getInt(IslandPrefs.KEY_X, dp(24))
        val savedY = prefs.getInt(IslandPrefs.KEY_Y, dp(160))
        val savedW = prefs.getInt(IslandPrefs.KEY_W, dp(200))
        val savedH = prefs.getInt(IslandPrefs.KEY_H, dp(96))
        params = WindowManager.LayoutParams(
            savedW, savedH,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = savedX; y = savedY }

        val root = FrameLayout(this)
        root.setPadding(dp(10), dp(6), dp(10), dp(6))

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(2), dp(4), dp(2))
        }
        clockView = makeTextView()
        textView = makeTextView()
        countdownView = makeTextView()
        checkinView = makeTextView()
        listOf(clockView, textView, countdownView, checkinView).forEach { tv ->
            column.addView(tv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        dotView = makeTextView().apply {
            gravity = Gravity.CENTER
            text = "●"
            visibility = View.GONE
        }
        root.addView(dotView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        overlayView = root
        content = column
        applyAppearance()
        attachDragAndResize(root)
        windowManager.addView(root, params)
        syncTicker()
    }

    private fun makeTextView(): TextView = TextView(this).apply {
        gravity = Gravity.CENTER
        includeFontPadding = false
        setTextColor(Color.WHITE)
        setLineSpacing(0f, 1.05f)
        ellipsize = null
    }

    private fun applyAppearance() {
        val root = overlayView ?: return
        val prefs = IslandPrefs.prefs(this)
        val bg = prefs.getInt(IslandPrefs.KEY_BG, 0xE620272B.toInt())
        val text = prefs.getInt(IslandPrefs.KEY_TEXT, Color.WHITE)
        val alpha = prefs.getFloat(IslandPrefs.KEY_ALPHA, 0.90f).coerceIn(0.2f, 1f)
        val size = prefs.getFloat(IslandPrefs.KEY_TEXT_SIZE, 18f).coerceIn(10f, 36f)
        val font = prefs.getString(IslandPrefs.KEY_FONT, "sans") ?: "sans"
        val baseColor = Color.argb((Color.alpha(bg) * alpha).toInt(), Color.red(bg), Color.green(bg), Color.blue(bg))
        val typeface = when (font) {
            "serif" -> Typeface.create("serif", Typeface.NORMAL)
            "mono" -> Typeface.create("monospace", Typeface.NORMAL)
            else -> Typeface.create("sans-serif", Typeface.NORMAL)
        }
        if (collapsed) {
            root.setBackgroundColor(Color.argb(230, 25, 35, 38))
            content?.visibility = View.GONE
            dotView?.visibility = View.VISIBLE
            dotView?.apply {
                setTextColor(text)
                textSize = size
                this.typeface = typeface
            }
            return
        }
        root.setBackgroundColor(baseColor)
        dotView?.visibility = View.GONE
        content?.visibility = View.VISIBLE
        listOf(clockView, textView, countdownView, checkinView).forEach { tv ->
            tv?.apply {
                setTextColor(text)
                textSize = size
                this.typeface = typeface
            }
        }
        applyContent()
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
        val hasClock = showClock
        val hasCountdown = showCountdown
        val hasCheckin = showCheckin

        clockView?.visibility = if (hasClock) View.VISIBLE else View.GONE
        textView?.apply {
            if (hasCustom) {
                visibility = View.VISIBLE
                text = customText
            } else {
                visibility = View.GONE
            }
        }
        countdownView?.apply {
            if (hasCountdown) {
                visibility = View.VISIBLE
                text = DisplayFormat.countdownText(countdownTarget)
            } else {
                visibility = View.GONE
            }
        }
        checkinView?.apply {
            if (hasCheckin) {
                visibility = View.VISIBLE
                text = DisplayFormat.checkinText(prefs)
            } else {
                visibility = View.GONE
            }
        }

        // Nothing selected yet: show the app name so the floating window never looks empty.
        if (!hasClock && !hasCustom && !hasCountdown && !hasCheckin) {
            textView?.apply {
                visibility = View.VISIBLE
                text = "自律岛"
            }
        }
        refreshDynamicText()
    }

    /** Text that changes with time: clock and countdown. */
    private fun refreshDynamicText() {
        if (collapsed) return
        val prefs = IslandPrefs.prefs(this)
        val showClock = prefs.getBoolean(IslandPrefs.KEY_SHOW_CLOCK, true)
        val showCountdown = prefs.getBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, false)
        val target = prefs.getLong(IslandPrefs.KEY_COUNTDOWN_TARGET, 0L)
        if (showClock) {
            clockView?.text = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        }
        if (showCountdown) {
            countdownView?.text = DisplayFormat.countdownText(target)
        }
    }

    /** Only keep a 1-second timer when a live module is actually visible. */
    private fun syncTicker() {
        handler.removeCallbacks(ticker)
        if (collapsed) return
        val prefs = IslandPrefs.prefs(this)
        val needsTick = prefs.getBoolean(IslandPrefs.KEY_SHOW_CLOCK, true) ||
            prefs.getBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, false)
        refreshDynamicText()
        if (needsTick) handler.postDelayed(ticker, 1000L)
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
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x; initialY = params.y
                    initialWidth = params.width; initialHeight = params.height
                    initialTouchX = event.rawX; initialTouchY = event.rawY
                    downAt = System.currentTimeMillis(); moved = false
                    resizing = !collapsed && event.x >= v.width - dp(30) && event.y >= v.height - dp(30)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(dx) > dp(3) || kotlin.math.abs(dy) > dp(3)) moved = true
                    if (resizing) {
                        params.width = (initialWidth + dx).coerceIn(dp(120), dp(360))
                        params.height = (initialHeight + dy).coerceIn(dp(48), dp(200))
                    } else {
                        params.x = initialX + dx
                        params.y = initialY + dy
                    }
                    windowManager.updateViewLayout(v, params)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val now = System.currentTimeMillis()
                    if (!moved && !resizing && now - downAt < 280L && now - lastTapAt < 380L) {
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
        val root = overlayView ?: return
        collapsed = !collapsed
        if (collapsed) {
            handler.removeCallbacks(ticker)
            params.width = dp(54); params.height = dp(54)
        } else {
            val prefs = IslandPrefs.prefs(this)
            params.width = prefs.getInt(IslandPrefs.KEY_W, dp(200)).coerceAtLeast(dp(120))
            params.height = prefs.getInt(IslandPrefs.KEY_H, dp(96)).coerceAtLeast(dp(48))
        }
        applyAppearance()
        syncTicker()
        windowManager.updateViewLayout(root, params)
        persistWindowState()
    }

    private fun persistWindowState() {
        if (collapsed) return
        IslandPrefs.prefs(this).edit()
            .putInt(IslandPrefs.KEY_X, params.x).putInt(IslandPrefs.KEY_Y, params.y)
            .putInt(IslandPrefs.KEY_W, params.width).putInt(IslandPrefs.KEY_H, params.height).apply()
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

    override fun onDestroy() {
        OverlayState.running = false
        handler.removeCallbacks(ticker)
        if (::settingsListener.isInitialized) {
            IslandPrefs.prefs(this).unregisterOnSharedPreferenceChangeListener(settingsListener)
        }
        overlayView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        overlayView = null
        content = null
        clockView = null
        textView = null
        countdownView = null
        checkinView = null
        dotView = null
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
