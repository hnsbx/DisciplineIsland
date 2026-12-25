package com.disciplineisland.app

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** One line on the 待办 page: 未完成 / 已完成 by [done]. */
data class PlanItem(
    val id: String,
    val text: String,
    val done: Boolean = false
)

/** Persists the todo checklist shown on the 待办 page. */
object PlanStore {
    fun newId(): String = UUID.randomUUID().toString()

    fun load(prefs: SharedPreferences): List<PlanItem> {
        val raw = prefs.getString(IslandPrefs.KEY_PLANS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PlanItem(
                    id = o.optString("id").ifEmpty { newId() },
                    text = o.optString("text", ""),
                    done = o.optBoolean("done", false)
                )
            }.filter { it.text.isNotBlank() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(prefs: SharedPreferences, items: List<PlanItem>) {
        val arr = JSONArray()
        items.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("text", p.text)
                    .put("done", p.done)
            )
        }
        prefs.edit().putString(IslandPrefs.KEY_PLANS, arr.toString()).apply()
    }
}
