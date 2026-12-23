package com.disciplineisland.app

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily

data class FontOption(
    val id: String,
    val label: String,
    /** System font family name passed to Typeface.create */
    val family: String
)

/**
 * Font presets. They are all system families so no font files need to be bundled,
 * which keeps the APK small and works offline.
 */
object IslandFonts {
    val options = listOf(
        FontOption("sans", "默认黑体", "sans-serif"),
        FontOption("medium", "中等", "sans-serif-medium"),
        FontOption("light", "细体", "sans-serif-light"),
        FontOption("thin", "极细", "sans-serif-thin"),
        FontOption("black", "特粗", "sans-serif-black"),
        FontOption("condensed", "窄体", "sans-serif-condensed"),
        FontOption("serif", "宋体", "serif"),
        FontOption("mono", "等宽", "monospace"),
        FontOption("serif_mono", "衬线等宽", "serif-monospace"),
        FontOption("casual", "手写", "casual"),
        FontOption("cursive", "花体", "cursive"),
        FontOption("small", "小号字体", "sans-serif-small")
    )

    fun option(id: String): FontOption = options.firstOrNull { it.id == id } ?: options.first()

    fun typeface(context: Context, id: String): Typeface {
        val opt = option(id)
        return try {
            @Suppress("DEPRECATION")
            Typeface.create(opt.family, Typeface.NORMAL)
        } catch (e: Exception) {
            Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }

    /** Compose-side approximation for the in-app preview. */
    fun composeFamily(id: String): FontFamily = when (option(id).family) {
        "serif" -> FontFamily.Serif
        "monospace", "serif-monospace" -> FontFamily.Monospace
        "casual", "cursive" -> FontFamily.Cursive
        else -> FontFamily.SansSerif
    }
}
