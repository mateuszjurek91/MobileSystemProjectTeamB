package com.example.focushydrate

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.focushydrate.data.*
import com.example.focushydrate.ui.screens.AuthScreen
import com.example.focushydrate.ui.screens.StatisticsScreen
import com.example.focushydrate.ui.screens.TrackerScreen
import com.example.focushydrate.ui.theme.FocusHydrateTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class PrototypeUiTest {
    @get:Rule val compose = createComposeRule()
    private class MemoryStorage : AccountStorage {
        var snapshot = AccountsSnapshot()
        override fun read() = snapshot
        override fun write(snapshot: AccountsSnapshot): Boolean { this.snapshot = snapshot; return true }
    }
    @Test fun registrationValidatesConfirmationAndCreatesAccount() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val authenticated = AtomicReference<AccountProfile?>(null)
        val accounts = LocalAccounts(MemoryStorage())
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                FocusHydrateTheme { AuthScreen(accounts, "en", {}, { authenticated.set(it) }) }
            }
        }
        compose.onNodeWithText(context.getString(R.string.email)).performScrollTo().performTextInput("ui@example.invalid")
        compose.onNodeWithText(context.getString(R.string.username)).performScrollTo().performTextInput("UI Tester")
        compose.onNodeWithText(context.getString(R.string.password)).performScrollTo().performTextInput("TestPassword123")
        compose.onNodeWithText(context.getString(R.string.confirm_password)).performScrollTo().performTextInput("DifferentPassword123")
        val submit = compose.onNode(hasText(context.getString(R.string.create_account)) and hasClickAction())
        submit.performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.error_confirm)).performScrollTo().assertIsDisplayed()
        assertNull(authenticated.get())
        compose.onNodeWithText(context.getString(R.string.confirm_password))
            .performScrollTo().performTextReplacement("TestPassword123")
        compose.onNode(hasText(context.getString(R.string.create_account)) and hasClickAction()).performScrollTo().performClick()
        compose.waitUntil(30_000) { authenticated.get() != null }
        assertEquals("ui@example.invalid", authenticated.get()?.email)
        assertEquals(false, authenticated.get()?.emailNotifications)
    }
    @Test fun statisticsShowCalendarProgressAndSwitchChartRanges() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val history = listOf(DailyIntake("2026-11-05", 1000), DailyIntake("2026-11-06", 1500))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                FocusHydrateTheme { StatisticsScreen(history, "2026-11-06", {}) }
            }
        }
        compose.onNodeWithContentDescription(context.getString(R.string.day_progress, "2026-11-06", 1500, "2000 ml", 75)).assertExists()
        saveScreenshot("calendar.png")
        compose.onNodeWithText(context.getString(R.string.year)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.chart_monthly, "ml")).assertExists()
        compose.onNodeWithText(context.getString(R.string.all_time)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.chart_monthly, "ml")).performScrollTo().assertIsDisplayed()
        saveScreenshot("chart.png")
    }
    @Test fun trackerAnnouncesActualPortionAndUpdatedProgress() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent {
            val intake = remember { mutableIntStateOf(0) }
            FocusHydrateTheme {
                TrackerScreen(
                    intake = intake.intValue, goal = 2000, defaultAmount = 400,
                    canUndo = false, lastAddedAmount = null,
                    onAddWater = { intake.intValue += it }, onUndoWater = {},
                    onResetData = {}, onStatistics = {}
                )
            }
        }
        compose.onNodeWithContentDescription(context.getString(R.string.add_water, "400 ml"))
            .performScrollTo().performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.tracker_intake_announcement, 400, "2000 ml", 20))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test fun trackerKeepsButtonColorsDuringSaveAndRejectsDuplicateTap() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val saving = mutableStateOf(false)
        var adds = 0
        compose.setContent {
            FocusHydrateTheme {
                TrackerScreen(
                    intake = 0, goal = 2000, canUndo = true, lastAddedAmount = 250,
                    onAddWater = { adds++; saving.value = true }, onUndoWater = {},
                    onResetData = {}, onStatistics = {}, busy = saving.value
                )
            }
        }
        val add = compose.onNodeWithContentDescription(context.getString(R.string.add_water, "250 ml"))
        val custom = compose.onNodeWithContentDescription(context.getString(R.string.custom_water))
        val undo = compose.onNodeWithContentDescription(context.getString(R.string.undo_water))
        add.performScrollTo()
        val controls = listOf(add, custom, undo)
        val before = controls.map { it.captureToImage().asAndroidBitmap() }
        add.performSemanticsAction(SemanticsActions.OnClick)
        controls.zip(before).forEachIndexed { index, (control, image) ->
            control.assertIsNotEnabled()
            val after = control.captureToImage().asAndroidBitmap()
            assertEquals(image.width, after.width)
            assertEquals(image.height, after.height)
            val changes = (0 until image.height).sumOf { y ->
                (0 until image.width).count { x ->
                    val old = image.getPixel(x, y)
                    val new = after.getPixel(x, y)
                    abs(Color.red(old) - Color.red(new)) > 4 ||
                        abs(Color.green(old) - Color.green(new)) > 4 ||
                        abs(Color.blue(old) - Color.blue(new)) > 4
                }
            }
            val fractionChanged = changes.toDouble() / (image.width * image.height)
            assertTrue("Button $index changed $fractionChanged of its pixels", fractionChanged < 0.02)
        }
        add.performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, adds) }
    }

    @Test fun tappingUndoAtZeroShowsWhyUndoIsUnavailable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent {
            FocusHydrateTheme {
                TrackerScreen(
                    intake = 0, goal = 2000, canUndo = false, lastAddedAmount = null,
                    onAddWater = {}, onUndoWater = { fail("Undo must not run at zero intake") },
                    onResetData = {}, onStatistics = {}
                )
            }
        }
        compose.onNodeWithContentDescription(context.getString(R.string.undo))
            .performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.nothing_to_undo)).assertIsDisplayed()
        saveScreenshot("undo-at-zero.png")
    }

    private fun saveScreenshot(name: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(context.externalCacheDir, name).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
