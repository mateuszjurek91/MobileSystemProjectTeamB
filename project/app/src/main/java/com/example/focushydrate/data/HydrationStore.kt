package com.example.focushydrate.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class HydrationStore(context: Context) {
    private val prefs = context.getSharedPreferences("hydration_history", Context.MODE_PRIVATE)
    fun load(accountId: String): List<DailyIntake> {
        val list = JSONArray(prefs.getString(accountId, "[]") ?: "[]")
        return (0 until list.length()).map { index ->
            val item = list.getJSONObject(index)
            DailyIntake(item.getString("day"), item.getInt("amount"), item.getInt("goal"))
        }.sortedBy { it.day }
    }
    fun save(accountId: String, history: List<DailyIntake>, drinkAt: Long? = null, async: Boolean = false): Boolean {
        val list = JSONArray()
        history.forEach { list.put(JSONObject().put("day", it.day).put("amount", it.millilitres).put("goal", it.goal)) }
        val editor = prefs.edit().putString(accountId, list.toString())
        if (drinkAt != null) editor.putLong("last_drink_$accountId", drinkAt)
        if (!async) return editor.commit()
        editor.apply()
        return true
    }
    fun loadGoal(accountId: String): Int = prefs.getInt("goal_$accountId", 2000)
    fun saveGoal(accountId: String, goal: Int): Boolean = prefs.edit().putInt("goal_$accountId", goal).commit()
    fun lastDrink(accountId: String): Long = prefs.getLong("last_drink_$accountId", 0)
    fun delete(accountId: String): Boolean = prefs.edit()
        .remove(accountId)
        .remove("last_drink_$accountId")
        .remove("goal_$accountId")
        .commit()
}