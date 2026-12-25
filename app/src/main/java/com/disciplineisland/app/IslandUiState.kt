package com.disciplineisland.app

import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

/** Holds every piece of UI state and mirrors it into SharedPreferences. */
@Stable
class IslandUiState(val prefs: SharedPreferences) {
    var backgroundColor by mutableIntStateOf(prefs.getInt(IslandPrefs.KEY_BG, 0xFF20272B.toInt()))
        private set
    var textColor by mutableIntStateOf(prefs.getInt(IslandPrefs.KEY_TEXT, 0xFFFFFFFF.toInt()))
        private set
    var opacity by mutableFloatStateOf(prefs.getFloat(IslandPrefs.KEY_ALPHA, 0.90f))
        private set
    var textSize by mutableFloatStateOf(prefs.getFloat(IslandPrefs.KEY_TEXT_SIZE, 18f))
        private set
    var font by mutableStateOf(prefs.getString(IslandPrefs.KEY_FONT, "sans") ?: "sans")
        private set
    var radius by mutableFloatStateOf(prefs.getFloat(IslandPrefs.KEY_RADIUS, 18f))
        private set

    var showClock by mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_SHOW_CLOCK, true))
        private set
    var showText by mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_SHOW_TEXT, false))
        private set
    var customText by mutableStateOf(prefs.getString(IslandPrefs.KEY_CUSTOM_TEXT, "") ?: "")
        private set
    var showCountdown by mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, false))
        private set
    var countdownTarget by mutableLongStateOf(prefs.getLong(IslandPrefs.KEY_COUNTDOWN_TARGET, 0L))
        private set
    var showCheckin by mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_SHOW_CHECKIN, false))
        private set

    var pauseUntil by mutableLongStateOf(prefs.getLong(IslandPrefs.KEY_PAUSE_UNTIL, 0L))
        private set

    // Overlay form, small handle and picture settings
    var form by mutableStateOf(prefs.getString(IslandPrefs.KEY_FORM, IslandPrefs.FORM_CARD) ?: IslandPrefs.FORM_CARD)
        private set
    var showHandle by mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_SHOW_HANDLE, true))
        private set
    var picture by mutableStateOf(prefs.getString(IslandPrefs.KEY_PICTURE, IslandPrefs.PICTURE_NONE) ?: IslandPrefs.PICTURE_NONE)
        private set
    var pattern by mutableIntStateOf(prefs.getInt(IslandPrefs.KEY_PATTERN, 0))
        private set
    var photoPath by mutableStateOf(prefs.getString(IslandPrefs.KEY_PHOTO_PATH, "") ?: "")
        private set
    var scrim by mutableFloatStateOf(prefs.getFloat(IslandPrefs.KEY_SCRIM, 0.35f))
        private set

    /** Highest active check-in streak; drives the growth picture stages. */
    val streakDays: Int get() = TaskStore.bestCurrentStreak(tasks)

    /** App UI background (not the floating window). Defaults to a light paper tone. */
    var appBg by mutableIntStateOf(prefs.getInt(IslandPrefs.KEY_APP_BG, DEFAULT_APP_BG))
        private set

    /** Index into Quotes.all for the home-page "每日一句". */
    var quoteIndex by mutableIntStateOf(0)
        private set

    // Normalized (0..1) position inside the in-app stage; -1 means not set yet.
    var fracX by mutableFloatStateOf(prefs.getFloat(IslandPrefs.KEY_POS_FRAC_X, -1f).let { if (it < 0f) 0.5f else it })
        private set
    var fracY by mutableFloatStateOf(prefs.getFloat(IslandPrefs.KEY_POS_FRAC_Y, -1f).let { if (it < 0f) 0.15f else it })
        private set

    val tasks = mutableStateListOf<TaskItem>()

    /** 待办页清单：未完成在前、已完成在后，由 PlanTab 按 done 过滤后分别展示。 */
    val plans = mutableStateListOf<PlanItem>()

    init {
        tasks.addAll(TaskStore.load(prefs))
        plans.addAll(PlanStore.load(prefs))
        ensureDailyQuote()
    }

    fun addPlan(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        plans.add(0, PlanItem(PlanStore.newId(), t, done = false))
        PlanStore.save(prefs, plans)
    }

    fun togglePlan(id: String) {
        val i = plans.indexOfFirst { it.id == id }
        if (i < 0) return
        val updated = plans[i].copy(done = !plans[i].done)
        plans.removeAt(i)
        if (updated.done) {
            val firstDone = plans.indexOfFirst { it.done }.let { if (it < 0) plans.size else it }
            plans.add(firstDone, updated)
        } else {
            plans.add(0, updated)
        }
        PlanStore.save(prefs, plans)
    }

    fun deletePlans(ids: Set<String>) {
        if (ids.isEmpty()) return
        plans.removeAll { it.id in ids }
        PlanStore.save(prefs, plans)
    }

    fun updateAppBg(v: Int) {
        appBg = v
        prefs.edit().putInt(IslandPrefs.KEY_APP_BG, v).apply()
    }

    /** Pick a fresh random quote when the calendar day changes. */
    fun ensureDailyQuote() {
        val today = TaskStore.today()
        val savedDay = prefs.getString(IslandPrefs.KEY_QUOTE_DAY, null)
        val savedIndex = prefs.getInt(IslandPrefs.KEY_QUOTE_INDEX, -1)
        if (savedDay != today || savedIndex !in Quotes.all.indices) {
            quoteIndex = Quotes.randomIndex(savedIndex)
            prefs.edit()
                .putString(IslandPrefs.KEY_QUOTE_DAY, today)
                .putInt(IslandPrefs.KEY_QUOTE_INDEX, quoteIndex)
                .apply()
        } else {
            quoteIndex = savedIndex
        }
    }

    fun nextQuote() {
        quoteIndex = Quotes.randomIndex(quoteIndex)
        prefs.edit().putInt(IslandPrefs.KEY_QUOTE_INDEX, quoteIndex).apply()
    }

    fun toggleTaskDate(index: Int, day: String) {
        val t = tasks.getOrNull(index) ?: return
        tasks[index] = TaskStore.toggleDate(t, day)
        TaskStore.save(prefs, tasks)
    }

    fun updateBackground(v: Int) {
        backgroundColor = v
        prefs.edit().putInt(IslandPrefs.KEY_BG, v).apply()
    }

    fun updateTextColor(v: Int) {
        textColor = v
        prefs.edit().putInt(IslandPrefs.KEY_TEXT, v).apply()
    }

    fun updateOpacity(v: Float) {
        opacity = v.coerceIn(0.05f, 1f)
        prefs.edit().putFloat(IslandPrefs.KEY_ALPHA, opacity).apply()
    }

    fun updateTextSize(v: Float) {
        textSize = v.coerceIn(10f, 40f)
        prefs.edit().putFloat(IslandPrefs.KEY_TEXT_SIZE, textSize).apply()
    }

    fun updateFont(v: String) {
        font = v
        prefs.edit().putString(IslandPrefs.KEY_FONT, v).apply()
    }

    fun updateRadius(v: Float) {
        radius = v.coerceIn(0f, 28f)
        prefs.edit().putFloat(IslandPrefs.KEY_RADIUS, radius).apply()
    }

    fun updateShowClock(v: Boolean) {
        showClock = v
        prefs.edit().putBoolean(IslandPrefs.KEY_SHOW_CLOCK, v).apply()
    }

    fun updateShowText(v: Boolean) {
        showText = v
        prefs.edit().putBoolean(IslandPrefs.KEY_SHOW_TEXT, v).apply()
    }

    fun updateCustomText(v: String) {
        customText = v
        prefs.edit().putString(IslandPrefs.KEY_CUSTOM_TEXT, v).apply()
    }

    fun updateShowCountdown(v: Boolean) {
        showCountdown = v
        prefs.edit().putBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, v).apply()
    }

    fun updateCountdownTarget(v: Long) {
        countdownTarget = v
        prefs.edit().putLong(IslandPrefs.KEY_COUNTDOWN_TARGET, v).apply()
    }

    fun updateShowCheckin(v: Boolean) {
        showCheckin = v
        prefs.edit().putBoolean(IslandPrefs.KEY_SHOW_CHECKIN, v).apply()
    }

    fun updateForm(v: String) {
        form = v
        prefs.edit().putString(IslandPrefs.KEY_FORM, v).apply()
    }

    fun updateShowHandle(v: Boolean) {
        showHandle = v
        prefs.edit().putBoolean(IslandPrefs.KEY_SHOW_HANDLE, v).apply()
    }

    fun updatePicture(v: String) {
        picture = v
        prefs.edit().putString(IslandPrefs.KEY_PICTURE, v).apply()
    }

    fun updatePattern(v: Int) {
        pattern = v.coerceIn(0, OverlayOptions.patterns.lastIndex)
        prefs.edit().putInt(IslandPrefs.KEY_PATTERN, pattern).apply()
    }

    fun updatePhotoPath(v: String) {
        photoPath = v
        prefs.edit().putString(IslandPrefs.KEY_PHOTO_PATH, v).apply()
    }

    fun updateScrim(v: Float) {
        scrim = v.coerceIn(0f, 0.85f)
        prefs.edit().putFloat(IslandPrefs.KEY_SCRIM, scrim).apply()
    }

    fun pauseFor(millis: Long) {
        pauseUntil = System.currentTimeMillis() + millis
        prefs.edit().putLong(IslandPrefs.KEY_PAUSE_UNTIL, pauseUntil).apply()
    }

    fun resume() {
        pauseUntil = 0L
        prefs.edit().putLong(IslandPrefs.KEY_PAUSE_UNTIL, 0L).apply()
    }

    fun isPaused(): Boolean = pauseUntil > System.currentTimeMillis()

    fun setFrac(x: Float, y: Float) {
        fracX = x.coerceIn(0f, 1f)
        fracY = y.coerceIn(0f, 1f)
        prefs.edit()
            .putFloat(IslandPrefs.KEY_POS_FRAC_X, fracX)
            .putFloat(IslandPrefs.KEY_POS_FRAC_Y, fracY)
            .apply()
    }

    fun applySkin(skin: Skin) {
        backgroundColor = skin.bg
        textColor = skin.text
        font = skin.font
        radius = skin.radius
        opacity = skin.alpha
        prefs.edit()
            .putInt(IslandPrefs.KEY_BG, skin.bg)
            .putInt(IslandPrefs.KEY_TEXT, skin.text)
            .putString(IslandPrefs.KEY_FONT, skin.font)
            .putFloat(IslandPrefs.KEY_RADIUS, skin.radius)
            .putFloat(IslandPrefs.KEY_ALPHA, skin.alpha)
            .apply()
    }

    fun isSkinActive(skin: Skin): Boolean =
        (backgroundColor and 0xFFFFFF) == (skin.bg and 0xFFFFFF) &&
            (textColor and 0xFFFFFF) == (skin.text and 0xFFFFFF) &&
            font == skin.font &&
            abs(radius - skin.radius) < 0.5f &&
            abs(opacity - skin.alpha) < 0.02f

    fun toggleTask(index: Int) {
        val t = tasks.getOrNull(index) ?: return
        tasks[index] = TaskStore.toggleToday(t)
        TaskStore.save(prefs, tasks)
    }

    fun addTask(name: String, weekly: Boolean, weeklyTarget: Int = 3) {
        tasks.add(
            TaskItem(
                id = TaskStore.newId(),
                name = name,
                dates = emptyList(),
                freq = if (weekly) "weekly" else "daily",
                weeklyTarget = weeklyTarget.coerceIn(1, 7)
            )
        )
        TaskStore.save(prefs, tasks)
    }

    fun removeTask(index: Int) {
        if (index in tasks.indices) {
            tasks.removeAt(index)
            TaskStore.save(prefs, tasks)
        }
    }

    fun setTaskRedMode(index: Int, mode: String) {
        val t = tasks.getOrNull(index) ?: return
        tasks[index] = TaskStore.setRedMode(t, mode)
        TaskStore.save(prefs, tasks)
    }

    fun toggleTaskRedDate(index: Int, day: String) {
        val t = tasks.getOrNull(index) ?: return
        tasks[index] = TaskStore.toggleRedDate(t, day)
        TaskStore.save(prefs, tasks)
    }
}
