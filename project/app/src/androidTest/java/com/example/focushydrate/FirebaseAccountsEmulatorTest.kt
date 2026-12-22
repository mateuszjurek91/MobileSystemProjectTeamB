package com.example.focushydrate

import androidx.test.platform.app.InstrumentationRegistry
import com.example.focushydrate.data.AccountIssue
import com.example.focushydrate.data.AccountResult
import com.example.focushydrate.data.DailyIntake
import com.example.focushydrate.data.FirebaseAccounts
import com.example.focushydrate.data.HydrationBackup
import com.example.focushydrate.data.FirestoreWaterSpotStore
import com.example.focushydrate.data.FeedbackStatus
import com.example.focushydrate.data.SpotFeedback
import com.example.focushydrate.data.WaterSpot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

@RequiresFirebaseEmulators
class FirebaseAccountsEmulatorTest {
    @Test fun registrationLoginAndDeletionUseLocalFirebase() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("firebaseEmulators") == "true")
        val runId = UUID.randomUUID().toString()
        val app = FirebaseApp.initializeApp(
            instrumentation.targetContext,
            FirebaseOptions.Builder()
                .setApplicationId("1:123456789:android:1234567890")
                .setApiKey("fake-emulator-key")
                .setProjectId("demo-focushydrate")
                .build(),
            "auth-test-$runId"
        )
        try {
            val auth = FirebaseAuth.getInstance(app).apply { useEmulator("127.0.0.1", 9099) }
            val db = FirebaseFirestore.getInstance(app).apply { useEmulator("127.0.0.1", 8080) }
            val accounts = FirebaseAccounts(auth, db)
            val email = "$runId@example.invalid"
            val password = "LocalTest123!"
            val result = accounts.register(email, "Tester", password, false)
            assertTrue(result.toString(), result is AccountResult.Success)
            val profile = requireNotNull((result as AccountResult.Success).profile)
            assertEquals(auth.currentUser?.uid, profile.id)
            val requestedEmail = "new-$runId@example.invalid"
            assertEquals(
                AccountResult.Success(profile, pendingEmail = requestedEmail),
                accounts.update(profile.id, email = requestedEmail, currentPassword = password)
            )
            assertEquals(email, accounts.current()?.email)


            val history = listOf(DailyIntake("2026-01-01", 750))
            val backup = HydrationBackup(profile.id, auth, db)
            assertEquals(2250, runBlocking { backup.reconcileGoal(2250, false) })
            assertEquals(history, runBlocking { backup.reconcile(history, null) })
            accounts.logout()
            assertNull(accounts.current())
            assertEquals(AccountResult.Failure(AccountIssue.CREDENTIALS), accounts.login(email, "WrongPassword"))
            assertEquals(result, accounts.login(email, password))
            assertEquals(history, runBlocking { backup.reconcile(emptyList(), emptyList()) })
            val secondApp = FirebaseApp.initializeApp(
                instrumentation.targetContext, app.options, "auth-test-second-$runId"
            )
            try {
                val secondAuth = FirebaseAuth.getInstance(secondApp).apply { useEmulator("127.0.0.1", 9099) }
                val secondDb = FirebaseFirestore.getInstance(secondApp).apply { useEmulator("127.0.0.1", 8080) }
                val secondAccounts = FirebaseAccounts(secondAuth, secondDb)
                assertEquals(result, secondAccounts.login(email, password))
                val secondBackup = HydrationBackup(profile.id, secondAuth, secondDb)
                assertEquals(2250, runBlocking { secondBackup.reconcileGoal(null, false) })
                assertEquals(2750, runBlocking { secondBackup.reconcileGoal(2750, true) })
                assertEquals(2750, runBlocking { backup.reconcileGoal(2250, false) })
                val reset = history.single().copy(millilitres = 0)
                val nextDay = DailyIntake("2026-01-02", 300)
                assertEquals(listOf(reset), runBlocking { backup.reconcile(listOf(reset), history) })
                assertEquals(
                    listOf(reset, nextDay),
                    runBlocking { secondBackup.reconcile(history + nextDay, history) }
                )
                assertEquals(
                    listOf(reset, nextDay),
                    runBlocking { backup.reconcile(listOf(reset), listOf(reset)) }
                )
                secondAccounts.logout()
                val guest = secondAccounts.register("guest-$runId@example.invalid", "Guest", password, false)
                    as AccountResult.Success
                val guestId = requireNotNull(guest.profile).id
                val ownerStore = FirestoreWaterSpotStore(db, auth)
                val guestStore = FirestoreWaterSpotStore(secondDb, secondAuth)
                runBlocking {
                    for (n in 0..30) {
                        val point = WaterSpot("$runId-$n", "Fixture $n", 52.0, 21.0, profile.id)
                        ownerStore.addSpot(point)
                        guestStore.saveFeedback(
                            SpotFeedback(point.id, guestId, "Guest", FeedbackStatus.WORKING, "", 1)
                        )
                    }
                    ownerStore.deleteAccountData(profile.id)
                    assertTrue(db.collection("water_spots").whereEqualTo("ownerId", profile.id).get(Source.SERVER).await().isEmpty)
                    assertTrue(secondDb.collection("spot_feedback").whereEqualTo("authorId", guestId).get(Source.SERVER).await().isEmpty)
                }
                secondAccounts.logout()
            } finally {
                secondApp.delete()
            }

            assertEquals(AccountResult.Success(null), accounts.delete(profile.id, password))
            assertNull(accounts.current())
            assertEquals(AccountResult.Failure(AccountIssue.CREDENTIALS), accounts.login(email, password))
        } finally {
            app.delete()
        }
    }
}
