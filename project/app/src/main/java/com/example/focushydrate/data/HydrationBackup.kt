package com.example.focushydrate.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

// The app profile ID alone is not a Firebase authentication credential.
class HydrationBackup(accountId: String) {
    private val uid = checkNotNull(FirebaseAuth.getInstance().currentUser).uid
    private val root = FirebaseFirestore.getInstance()
        .collection("hydration").document(uid)
    private val document = root.collection("profiles").document(accountId)

    // Keep the parent visible in document queries. Never put profile data here.
    suspend fun markRoot() {
        root.set(mapOf("schemaVersion" to 1)).await()
    }

    suspend fun load(): List<DailyIntake>? {
        val snapshot = document.get(Source.SERVER).await()
        if (!snapshot.exists()) return null
        val days = requireNotNull(snapshot.get("days"))
        return (days as Map<*, *>).map { (key, value) ->
            val day = key as String
            require(day.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")))
            Days.calendar(day)
            val fields = value as Map<*, *>
            DailyIntake(day, (fields["ml"] as Long).toInt(), (fields["goal"] as Long).toInt())
        }.sortedBy { it.day }
    }

    suspend fun save(history: List<DailyIntake>) {
        val days = history.associate { it.day to mapOf("ml" to it.millilitres, "goal" to it.goal) }
        document.set(mapOf("days" to days)).await()
    }

    suspend fun delete() {
        document.delete().await()
    }
}
