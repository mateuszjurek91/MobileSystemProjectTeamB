package com.example.focushydrate

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.focushydrate.data.Days
import com.example.focushydrate.data.HydrationStore
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

@RequiresFirebaseEmulators
class FirebaseAppFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun registrationSavesWaterAndDeletionRequiresCorrectPassword() {
        assumeTrue(BuildConfig.FIREBASE_ACCOUNTS)
        assumeTrue(InstrumentationRegistry.getArguments().getString("firebaseEmulators") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val launchPrefs = context.getSharedPreferences("app_launch_prefs", Context.MODE_PRIVATE)
        val previousLocation = launchPrefs.all["asked_location"] as? Boolean
        val hadPrompt = launchPrefs.contains("asked_notification_permission")
        val previousPrompt = launchPrefs.getBoolean("asked_notification_permission", false)
        val original = FirebaseApp.getInstance()
        val originalOptions = original.options
        original.delete()
        val demo = FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder()
                .setApplicationId("1:123456789:android:1234567890")
                .setApiKey("fake-emulator-key")
                .setProjectId("demo-focushydrate")
                .build()
        )
        val auth = FirebaseAuth.getInstance(demo).apply {
            useEmulator("127.0.0.1", 9099)
            signOut()
        }
        FirebaseFirestore.getInstance(demo).useEmulator("127.0.0.1", 8080)
        launchPrefs.edit().putBoolean("asked_location", true).putBoolean("asked_notification_permission", true).commit()
        val store = HydrationStore(context)
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                val emailLabel = context.getString(R.string.email)
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithText(emailLabel).fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText(emailLabel).performScrollTo().performTextInput("${UUID.randomUUID()}@example.invalid")
                compose.onNodeWithText(context.getString(R.string.username)).performScrollTo().performTextInput("Tester")
                compose.onNodeWithText(context.getString(R.string.password)).performScrollTo().performTextInput("LocalTest123!")
                compose.onNodeWithText(context.getString(R.string.confirm_password)).performScrollTo().performTextInput("LocalTest123!")
                compose.onNode(hasText(context.getString(R.string.create_account)) and hasClickAction())
                    .performScrollTo().performClick()
                compose.waitUntil(15_000) {
                    compose.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty() ||
                        compose.onAllNodesWithText("Pomiń").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNode(hasText("Skip") or hasText("Pomiń")).performClick()
                compose.onNodeWithContentDescription(context.getString(R.string.add_water, "250 ml")).performScrollTo().performClick()
                val uid = requireNotNull(auth.currentUser).uid
                compose.waitUntil(10_000) {
                    store.load(uid).any { it.day == Days.key() && it.millilitres == 250 }
                }
                compose.onNodeWithText(context.getString(R.string.nav_settings)).performClick()
                compose.onNodeWithText(context.getString(R.string.delete_account)).performScrollTo().performClick()
                val password = compose.onNodeWithText(context.getString(R.string.current_password))
                val delete = compose.onNode(hasText(context.getString(R.string.delete)) and hasClickAction())
                password.performTextInput("Incorrect123!")
                delete.performClick()
                val wrongPassword = context.getString(R.string.error_current_password)
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithText(wrongPassword).fetchSemanticsNodes().isNotEmpty()
                }
                check(store.load(uid).single().millilitres == 250)
                password.performTextReplacement("LocalTest123!")
                delete.performClick()
                compose.waitUntil(15_000) {
                    compose.onAllNodesWithText(emailLabel).fetchSemanticsNodes().isNotEmpty() &&
                        auth.currentUser == null
                }
                check(store.load(uid).isEmpty())

            }
        } finally {
            auth.currentUser?.uid?.let { store.delete(it) }
            auth.signOut()
            demo.delete()
            FirebaseApp.initializeApp(context, originalOptions)
            val edit = launchPrefs.edit()
            if (previousLocation == null) edit.remove("asked_location")
            else edit.putBoolean("asked_location", previousLocation)
            if (hadPrompt) edit.putBoolean("asked_notification_permission", previousPrompt)
            else edit.remove("asked_notification_permission")
            edit.commit()
        }
    }
}
