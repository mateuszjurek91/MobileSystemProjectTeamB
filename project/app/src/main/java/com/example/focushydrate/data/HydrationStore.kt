package com.example.focushydrate.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class HydrationStore(context: Context) {
    private val prefs = context.getSharedPreferences("hydration_history", Context.MODE_PRIVATE)
    fun load(accountId: String): List<DailyIntake> =
        decode(prefs.getString(accountId, "[]") ?: "[]")

    fun loadUndoPortions(accountId: String, day: String, total: Int): List<Int> {
        val key = "undo_portions_$accountId"
        val encoded = prefs.getString(key, null) ?: return emptyList()
        // The old array could include inferred portions reconstructed from the daily total.
        val saved = runCatching { JSONObject(encoded) }.getOrNull()
        val entries = saved?.optJSONArray("additions")
        if (saved?.optString("day") != day || entries == null) {
            prefs.edit().remove(key).apply()
            return emptyList()
        }
        val portions = (0 until entries.length()).map { entries.optInt(it) }
        if (portions.any { it <= 0 } || portions.sumOf(Int::toLong) > total.toLong()) {
            prefs.edit().remove(key).apply()
            return emptyList()
        }
        return portions
    }

    fun loadConfirmedBackup(accountId: String): List<DailyIntake>? =
        prefs.getString("confirmed_backup_$accountId", null)?.let(::decode)

    fun saveConfirmedBackup(accountId: String, history: List<DailyIntake>) {
        val encoded = encode(history)
        prefs.edit()
            .putString(accountId, encoded)
            .putString("confirmed_backup_$accountId", encoded)
            .apply()
    }

    private fun decode(encoded: String): List<DailyIntake> {
        val list = JSONArray(encoded)
        return (0 until list.length()).map { index ->
            val item = list.getJSONObject(index)
            DailyIntake(item.getString("day"), item.getInt("amount"), item.getInt("goal"))
        }.sortedBy { it.day }
    }
    private fun encode(history: List<DailyIntake>): String {
        val list = JSONArray()
        history.forEach { list.put(JSONObject().put("day", it.day).put("amount", it.millilitres).put("goal", it.goal)) }
        return list.toString()
    }

    fun save(accountId: String, history: List<DailyIntake>, drinkAt: Long? = null, async: Boolean = false): Boolean {
        val editor = editHistory(accountId, history, drinkAt)
        if (!async) return editor.commit()
        editor.apply()
        return true
    }

    fun saveWithUndoPortions(
        accountId: String,
        history: List<DailyIntake>,
        day: String,
        portions: List<Int>,
        drinkAt: Long? = null
    ): Boolean {
        val editor = editHistory(accountId, history, drinkAt)
        val key = "undo_portions_$accountId"
        if (portions.isEmpty()) {
            editor.remove(key)
        } else {
            val entries = JSONArray()
            portions.forEach { entries.put(it) }
            val encoded = JSONObject().put("day", day).put("additions", entries)
            editor.putString(key, encoded.toString())
        }
        return editor.commit()
    }

    private fun editHistory(accountId: String, history: List<DailyIntake>, drinkAt: Long?) =
        prefs.edit().putString(accountId, encode(history)).apply {
            if (drinkAt != null) putLong("last_drink_$accountId", drinkAt)
        }
    fun loadGoal(accountId: String): Int = prefs.getInt("goal_$accountId", 2000)
    fun hasGoal(accountId: String) = prefs.contains("goal_$accountId")
    fun pendingGoal(accountId: String) = prefs.getBoolean("pending_goal_$accountId", false)

    fun saveGoal(accountId: String, goal: Int, history: List<DailyIntake>? = null): Boolean {
        val editor = if (history == null) prefs.edit() else editHistory(accountId, history, null)
        return editor.putInt("goal_$accountId", goal).putBoolean("pending_goal_$accountId", true).commit()
    }

    fun confirmGoal(accountId: String, goal: Int, history: List<DailyIntake>) {
        editHistory(accountId, history, null).putInt("goal_$accountId", goal)
            .remove("pending_goal_$accountId").apply()
    }
    fun lastDrink(accountId: String): Long = prefs.getLong("last_drink_$accountId", 0)
    fun delete(accountId: String): Boolean = prefs.edit()
        .remove(accountId)
        .remove("last_drink_$accountId")
        .remove("goal_$accountId")
        .remove("pending_goal_$accountId")
        .remove("confirmed_backup_$accountId")
        .remove("undo_portions_$accountId")
        .commit()
}
