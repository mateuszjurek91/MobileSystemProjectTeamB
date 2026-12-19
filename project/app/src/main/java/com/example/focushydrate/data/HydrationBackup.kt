package com.example.focushydrate.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.tasks.await

// The app profile ID alone is not a Firebase authentication credential.
class HydrationBackup(
    accountId: String,
    auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val uid = checkNotNull(auth.currentUser).uid
    private val root = firestore.collection("hydration").document(uid)
    private val document = root.collection("profiles").document(accountId)

    // Keep the parent visible in document queries. Never put profile data here.
    suspend fun markRoot() {
        root.set(mapOf("schemaVersion" to 1)).await()
    }

    private fun readDays(snapshot: DocumentSnapshot): List<DailyIntake> {
        if (!snapshot.exists()) return emptyList()
        val days = requireNotNull(snapshot.get("days"))
        return (days as Map<*, *>).map { (key, value) ->
            val day = key as String
            require(day.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")))
            Days.calendar(day)
            val fields = value as Map<*, *>
            DailyIntake(day, (fields["ml"] as Long).toInt(), (fields["goal"] as Long).toInt())
        }.sortedBy { it.day }
    }

    suspend fun reconcile(local: List<DailyIntake>, confirmed: List<DailyIntake>?): List<DailyIntake> =
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(document)
            val remote = readDays(snapshot)
            val merged = reconcileBackup(local, confirmed, remote)
            if (merged != remote) {
                val days = merged.associate { it.day to mapOf("ml" to it.millilitres, "goal" to it.goal) }
                transaction.set(document, mapOf("days" to days))
            }
            merged
        }.await()

    suspend fun delete() {
        document.delete().await()
    }
}



internal fun reconcileBackup(
    local: List<DailyIntake>,
    confirmed: List<DailyIntake>?,
    remote: List<DailyIntake>
): List<DailyIntake> {
    if (confirmed == null) return mergeHistory(local, remote)
    val previousByDay = confirmed.associateBy { it.day }
    val changed = local.filter { previousByDay[it.day] != it }
    return mergeHistory(changed, remote)
}
