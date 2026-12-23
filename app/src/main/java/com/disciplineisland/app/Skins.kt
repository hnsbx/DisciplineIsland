package com.disciplineisland.app

/** One-tap look presets: background, text color, font, corner radius and transparency. */
data class Skin(
    val id: String,
    val name: String,
    val bg: Int,
    val text: Int,
    val font: String,
    val radius: Float,
    val alpha: Float
)

object Skins {
    val all = listOf(
        Skin("mint_night", "薄荷夜", 0xFF20272B.toInt(), 0xFFFFFFFF.toInt(), "sans", 18f, 0.90f),
        Skin("paper", "纸白", 0xFFF5F0E6.toInt(), 0xFF1B1F22.toInt(), "serif", 14f, 0.95f),
        Skin("amber", "暗金", 0xFF2F2A1E.toInt(), 0xFFFFD180.toInt(), "serif", 12f, 0.90f),
        Skin("sakura", "樱粉", 0xFFFDE2E4.toInt(), 0xFF7A2E4A.toInt(), "medium", 18f, 0.92f),
        Skin("cyber", "赛博紫", 0xFF292238.toInt(), 0xFFB3C7FF.toInt(), "mono", 8f, 0.88f),
        Skin("glass", "极简透明", 0xFF000000.toInt(), 0xFFFFFFFF.toInt(), "light", 12f, 0.35f)
    )
}
