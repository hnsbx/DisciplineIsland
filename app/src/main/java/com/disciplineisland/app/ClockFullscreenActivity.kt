package com.disciplineisland.app

import android.content.SharedPreferences
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Fullscreen landscape desk clock: keeps the screen on, tap twice (or Back) to leave. */
class ClockFullscreenActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = IslandPrefs.prefs(this)
        if (prefs.getBoolean(IslandPrefs.KEY_CLOCK_KEEP_ON, true)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        setContent {
            ClockFullscreenScreen(prefs, onExit = { finish() })
        }
    }
}

@Composable
private fun ClockFullscreenScreen(prefs: SharedPreferences, onExit: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(200)
        }
    }
    val bg = prefs.getInt(IslandPrefs.KEY_CLOCK_BG, IslandPrefs.DEFAULT_CLOCK_BG)
    val photoPath = prefs.getString(IslandPrefs.KEY_CLOCK_PHOTO, "") ?: ""
    val showSeconds = prefs.getBoolean(IslandPrefs.KEY_CLOCK_SHOW_SECONDS, true)
    val showDate = prefs.getBoolean(IslandPrefs.KEY_CLOCK_SHOW_DATE, true)
    val photo = remember(photoPath) {
        if (photoPath.isNotEmpty()) PhotoStore.load(photoPath, 2048) else null
    }
    val darkInk = photo == null && Color(bg).luminance() > 0.45f
    val ink = if (darkInk) Color(0xFF182124) else Color(0xFFF2F7F4)

    Box(
        Modifier.fillMaxSize()
            .background(Color(bg))
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onExit() }) },
        contentAlignment = Alignment.Center
    ) {
        if (photo != null) {
            Image(
                bitmap = photo.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)))
        }
        val hhmm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
        val ss = SimpleDateFormat("ss", Locale.getDefault()).format(Date(now))
        val dateText = SimpleDateFormat("M月d日 EEEE", Locale.CHINA).format(Date(now))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    hhmm,
                    color = ink,
                    fontSize = 148.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 4.sp,
                    lineHeight = 148.sp
                )
                if (showSeconds) {
                    Text(
                        ss,
                        color = ink.copy(alpha = 0.72f),
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 10.dp, bottom = 22.dp)
                    )
                }
            }
            if (showDate) {
                Text(
                    dateText,
                    color = ink.copy(alpha = 0.66f),
                    fontSize = 20.sp,
                    letterSpacing = 3.sp,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
        Text(
            "双击屏幕退出",
            color = ink.copy(alpha = 0.42f),
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp)
        )
    }
}
