package com.disciplineisland.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Default app background: a soft light paper tone instead of the old near-black. */
const val DEFAULT_APP_BG = 0xFFF2F5F2.toInt()

/** Every colour used by the app UI, derived from the user-chosen app background. */
data class IslandColors(
    val pageBg: Color,
    val cardBg: Color,
    val fieldBg: Color,
    val accent: Color,
    val accentContainer: Color,
    val muted: Color,
    val subtle: Color,
    val onBg: Color,
    val outline: Color,
    val outlineSoft: Color,
    val stageBg: Color,
    val stageTile: Color,
    val stageHint: Color,
    val futureCell: Color,
    val uncheckedTrack: Color,
    val isLight: Boolean
)

fun islandColorsFor(appBg: Int): IslandColors {
    val bg = Color(appBg)
    val light = bg.luminance() > 0.45f
    return if (light) {
        val card = lerp(bg, Color.White, 0.78f)
        val field = lerp(card, Color(0xFF22302A), 0.08f)
        val stage = lerp(bg, Color(0xFF95A79F), 0.42f)
        IslandColors(
            pageBg = bg,
            cardBg = card,
            fieldBg = field,
            accent = Color(0xFF167D62),
            accentContainer = Color(0xFFCDEFE2),
            muted = Color(0xFF55656A),
            subtle = Color(0xFF7C8D92),
            onBg = Color(0xFF182124),
            outline = Color(0xFF1E2A2D).copy(alpha = 0.22f),
            outlineSoft = Color(0xFF1E2A2D).copy(alpha = 0.12f),
            stageBg = stage,
            stageTile = lerp(stage, Color.White, 0.34f),
            stageHint = lerp(stage, Color(0xFF182124), 0.58f),
            futureCell = lerp(bg, Color(0xFF6F837B), 0.22f),
            uncheckedTrack = lerp(field, Color(0xFF182124), 0.16f),
            isLight = true
        )
    } else {
        val card = lerp(bg, Color.White, 0.075f)
        val field = lerp(bg, Color.White, 0.135f)
        IslandColors(
            pageBg = bg,
            cardBg = card,
            fieldBg = field,
            accent = Color(0xFFA7F3D0),
            accentContainer = Color(0xFF1E3B33),
            muted = Color(0xFFADB7BC),
            subtle = Color(0xFF8F9B9F),
            onBg = Color(0xFFF3F6F5),
            outline = Color.White.copy(alpha = 0.20f),
            outlineSoft = Color.White.copy(alpha = 0.12f),
            stageBg = lerp(bg, Color.White, 0.028f),
            stageTile = lerp(bg, Color.White, 0.09f),
            stageHint = lerp(bg, Color.White, 0.36f),
            futureCell = lerp(bg, Color.White, 0.04f),
            uncheckedTrack = lerp(bg, Color.White, 0.17f),
            isLight = false
        )
    }
}

/** Single source of truth for the active app palette, observed by Compose. */
object IslandPalette {
    var colors by mutableStateOf(islandColorsFor(DEFAULT_APP_BG))
}
