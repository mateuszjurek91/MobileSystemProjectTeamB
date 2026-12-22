package com.example.focushydrate.data

import com.google.firebase.firestore.SetOptions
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
    private val authenticatedProfile = uid == accountId && auth.currentUser?.isAnonymous == false
    private val goalDocument = if (authenticatedProfile) document
        else firestore.collection("accounts").document(accountId)

    suspend fun reconcileGoal(local: Int?, pending: Boolean): Int? =
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(goalDocument)
            if (!authenticatedProfile) check(snapshot.exists())
            val remote = snapshot.getLong("dailyGoalMl")?.takeIf { it in 1000L..5000L }?.toInt()
            val resolved = resolveGoal(local, pending, remote)
            if (resolved != null && resolved != remote) {
                transaction.set(goalDocument, mapOf("dailyGoalMl" to resolved), SetOptions.merge())
            }
            resolved
        }.await()

    // Keep the parent visible in document queries. Never put profile data here.
    suspend fun markRoot() {
        root.set(mapOf("schemaVersion" to 1)).await()
    }

    private fun readDays(snapshot: DocumentSnapshot): List<DailyIntake> {
        if (!snapshot.exists()) return emptyList()
        val days = snapshot.get("days") ?: return emptyList()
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
                transaction.set(document, mapOf("days" to days), SetOptions.mergeFields("days"))
            }
            merged
        }.await()

    suspend fun delete() {
        document.delete().await()
    }
}



internal fun resolveGoal(local: Int?, pending: Boolean, remote: Int?): Int? =
    if (pending && local != null) local else remote ?: local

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
