package com.example.focushydrate

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.focushydrate.data.*
import com.example.focushydrate.reminders.*
import com.example.focushydrate.ui.screens.ReminderSettings
import com.example.focushydrate.ui.theme.FocusHydrateTheme
import org.junit.*
import org.junit.Assert.*

class ReminderSettingsTest {
    @get:Rule val compose = createComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val base = instrumentation.targetContext
    private val names = mutableSetOf<String>()
    private val prefix = "reminder_ui_${System.nanoTime()}_"
    private val isolated = object : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            names.add(prefix + name)
            return base.getSharedPreferences(prefix + name, mode)
        }
    }
    private lateinit var profile: AccountProfile
    @Before fun register() {
        if (Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.grantRuntimePermission(base.packageName, Manifest.permission.POST_NOTIFICATIONS)
        profile = (LocalAccounts(PreferencesAccountStorage(isolated)).register("ui@example.invalid", "Tester", "TestPassword123", false) as AccountResult.Success).profile!!
    }
    @After fun cleanUp() {
        LocalAccounts(PreferencesAccountStorage(isolated)).logout()
        DrinkReminders.refresh(isolated)
        names.forEach { base.deleteSharedPreferences(it) }
    }
    @Test fun savedIntervalIsSelectedAndCancellingTimeEditPreservesSchedule() {
        val store = ReminderStore(isolated)
        compose.setContent {
            val registry = requireNotNull(androidx.activity.compose.LocalActivityResultRegistryOwner.current)
            CompositionLocalProvider(
                LocalContext provides isolated,
                androidx.activity.compose.LocalActivityResultRegistryOwner provides registry
            ) {
                FocusHydrateTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) { ReminderSettings(profile.id) }
                }
            }
        }
        val title = base.getString(R.string.drink_reminders)
        val toggle = compose.onNode(hasText(title) and hasClickAction())
        compose.waitUntil(10000) {
            compose.onAllNodes(hasText(title) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        toggle.performScrollTo().performClick()
        compose.waitUntil(10000) { store.load(profile.id).enabled }

        val interval = compose.onNodeWithText(base.getString(R.string.reminder_minutes, 30))
        val start = compose.onNode(hasText(base.getString(R.string.reminder_start)) and hasClickAction())
        // Keep the save in flight while checking the controls.
        synchronized(DrinkReminders) {
            interval.performScrollTo().performClick()
            interval.assertIsEnabled().assertIsSelected()
            start.assertIsEnabled()
            toggle.assertIsEnabled()
        }
        compose.waitUntil(10000) { store.load(profile.id).intervalMinutes == 30 }
        interval.assertIsSelected()

        val plan = store.load(profile.id)
        for (resId in listOf(R.string.reminder_start, R.string.reminder_end)) {
            val label = base.getString(resId)
            val button = compose.onNode(hasText(label) and hasClickAction())
            button.performScrollTo().assertIsNotSelected().performClick()
            compose.onNode(hasText(label) and hasAnyAncestor(isDialog())).assertIsDisplayed()
            compose.onNodeWithText(base.getString(R.string.cancel)).performClick()
            button.assertIsNotSelected()
            assertEquals(plan, store.load(profile.id))
        }

        val startLabel = base.getString(R.string.reminder_start)
        val end = compose.onNode(hasText(base.getString(R.string.reminder_end)) and hasClickAction())
        start.performClick()
        compose.onNodeWithText(base.getString(R.string.save)).performClick()
        compose.waitUntil(10000) {
            compose.onAllNodes(isSelected() and hasText(startLabel)).fetchSemanticsNodes().isNotEmpty()
        }
        start.assertIsSelected()

        end.performClick()
        compose.onNodeWithText(base.getString(R.string.cancel)).performClick()
        start.assertIsSelected()
        end.assertIsNotSelected()
    }
}
