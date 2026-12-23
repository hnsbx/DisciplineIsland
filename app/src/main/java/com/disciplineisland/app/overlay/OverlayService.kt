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
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.disciplineisland.app.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private var overlayView: FrameLayout? = null
    private var timeText: TextView? = null
    private var collapsed = false
    private lateinit var params: WindowManager.LayoutParams
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var settingsListener: SharedPreferences.OnSharedPreferenceChangeListener
    private val clockUpdater = object : Runnable {
        override fun run() {
            timeText?.text = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            handler.post { if (overlayView != null) applyAppearance() }
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).registerOnSharedPreferenceChangeListener(settingsListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACTION_UPDATE -> { applyAppearance(); return START_STICKY }
            else -> if (overlayView == null) showOverlay()
        }
        return START_STICKY
    }

    private fun showOverlay() {
        if (overlayView != null) return
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val savedX = prefs.getInt(KEY_X, dp(24))
        val savedY = prefs.getInt(KEY_Y, dp(160))
        val savedW = prefs.getInt(KEY_W, dp(190))
        val savedH = prefs.getInt(KEY_H, dp(64))
        params = WindowManager.LayoutParams(
            savedW, savedH,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = savedX; y = savedY }

        val root = FrameLayout(this)
        timeText = TextView(this).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            setPadding(dp(14), dp(8), dp(22), dp(8))
        }
        root.addView(timeText, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        overlayView = root
        applyAppearance()
        attachDragAndResize(root)
        windowManager.addView(root, params)
        handler.post(clockUpdater)
    }

    private fun applyAppearance() {
        val root = overlayView ?: return
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val bg = prefs.getInt(KEY_BG, 0xE620272B.toInt())
        val text = prefs.getInt(KEY_TEXT, Color.WHITE)
        val alpha = prefs.getFloat(KEY_ALPHA, 0.90f).coerceIn(0.2f, 1f)
        val size = prefs.getFloat(KEY_TEXT_SIZE, 18f).coerceIn(10f, 36f)
        val font = prefs.getString(KEY_FONT, "sans") ?: "sans"
        val baseColor = Color.argb((Color.alpha(bg) * alpha).toInt(), Color.red(bg), Color.green(bg), Color.blue(bg))
        root.setBackgroundColor(baseColor)
        timeText?.apply {
            setTextColor(text)
            textSize = size
            typeface = when (font) {
                "serif" -> Typeface.create("serif", Typeface.NORMAL)
                "mono" -> Typeface.create("monospace", Typeface.NORMAL)
                else -> Typeface.create("sans-serif", Typeface.NORMAL)
            }
        }
        if (collapsed) {
            root.setBackgroundColor(Color.argb(230, 25, 35, 38))
            timeText?.text = "●"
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
            params.width = dp(54); params.height = dp(54)
            timeText?.text = "●"
        } else {
            val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
            params.width = prefs.getInt(KEY_W, dp(190)).coerceAtLeast(dp(120))
            params.height = prefs.getInt(KEY_H, dp(64)).coerceAtLeast(dp(48))
            applyAppearance()
        }
        windowManager.updateViewLayout(root, params)
        persistWindowState()
    }

    private fun persistWindowState() {
        if (collapsed) return
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putInt(KEY_X, params.x).putInt(KEY_Y, params.y)
            .putInt(KEY_W, params.width).putInt(KEY_H, params.height).apply()
    }

    private fun buildNotification(): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("自律岛正在运行")
        .setContentText("悬浮时钟已开启")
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
        handler.removeCallbacks(clockUpdater)
        if (::settingsListener.isInitialized) getSharedPreferences(PREFS, MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(settingsListener)
        overlayView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        overlayView = null
        timeText = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.disciplineisland.action.START"
        const val ACTION_UPDATE = "com.disciplineisland.action.UPDATE"
        const val ACTION_STOP = "com.disciplineisland.action.STOP"
        private const val PREFS = "island_settings"
        private const val KEY_BG = "overlay_bg"
        private const val KEY_TEXT = "overlay_text"
        private const val KEY_ALPHA = "overlay_alpha"
        private const val KEY_TEXT_SIZE = "overlay_text_size"
        private const val KEY_FONT = "overlay_font"
        private const val KEY_X = "overlay_x"
        private const val KEY_Y = "overlay_y"
        private const val KEY_W = "overlay_width"
        private const val KEY_H = "overlay_height"
        private const val CHANNEL_ID = "discipline_island_overlay"
        private const val NOTIFICATION_ID = 1001
    }
}
