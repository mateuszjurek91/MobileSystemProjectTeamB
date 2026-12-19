package com.example.focushydrate

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.focushydrate.data.*
import com.example.focushydrate.localization.AppLanguage
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalPrototypeInstrumentedTest {
    private lateinit var base: Context
    private lateinit var isolated: Context
    private val names = mutableSetOf<String>()
    private val prefix = "test_${System.nanoTime()}_"
    @Before fun setUp() {
        base = InstrumentationRegistry.getInstrumentation().targetContext
        isolated = object : ContextWrapper(base) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                names.add(prefix + name)
                return base.getSharedPreferences(prefix + name, mode)
            }
        }
    }
    @After fun cleanUp() { names.forEach { base.deleteSharedPreferences(it) } }

    @Test fun accountAndConsentSurviveRepositoryRecreation() {
        val accounts = LocalAccounts(PreferencesAccountStorage(isolated))
        val registered = accounts.register("test@example.com", "Tester", "testpassword123", true) as AccountResult.Success
        val restored = LocalAccounts(PreferencesAccountStorage(isolated))
        assertEquals(registered.profile, restored.current())
        restored.logout()
        assertTrue(restored.login("test@example.com", "testpassword123") is AccountResult.Success)
    }
    @Test fun hydrationIsPersistentAndSeparatedBetweenAccounts() {
        val store = HydrationStore(isolated)
        assertTrue(store.save("first", listOf(DailyIntake("2026-11-05", 1500), DailyIntake("2026-11-06", 250))))
        assertEquals(250, HydrationStore(isolated).load("first").last().millilitres)
        assertTrue(store.load("second").isEmpty())
        assertTrue(store.delete("first")); assertTrue(store.load("first").isEmpty())
    }

    @Test fun undoPortionsSurviveReopeningAndStayWithTheirAccountAndDay() {
        val day = "2026-11-06"
        val total = DailyIntake(day, 650)
        val store = HydrationStore(isolated)
        assertTrue(store.saveWithUndoPortions("first", listOf(total), day, listOf(250, 400)))

        val reopened = HydrationStore(isolated)
        assertEquals(listOf(250, 400), reopened.loadUndoPortions("first", day, 650))
        assertTrue(reopened.loadUndoPortions("second", day, 650).isEmpty())
        assertEquals(listOf(250, 400), reopened.loadUndoPortions("first", day, 750))

        val remaining = total.copy(millilitres = 250)
        assertTrue(reopened.saveWithUndoPortions("first", listOf(remaining), day, listOf(250)))
        assertEquals(listOf(remaining), HydrationStore(isolated).load("first"))
        assertEquals(listOf(250), HydrationStore(isolated).loadUndoPortions("first", day, 250))
        assertTrue(reopened.loadUndoPortions("first", "2026-11-07", 0).isEmpty())
        assertTrue(reopened.loadUndoPortions("first", day, 250).isEmpty())
    }

    @Test fun undoDoesNotUseLegacyTotalsOrInferredPortions() {
        val day = "2026-11-06"
        val store = HydrationStore(isolated)
        assertTrue(store.save("first", listOf(DailyIntake(day, 650))))
        isolated.getSharedPreferences("hydration_history", Context.MODE_PRIVATE).edit()
            .putString("undo_portions_first", """["2026-11-06",650]""")
            .commit()

        assertTrue(store.loadUndoPortions("first", day, 650).isEmpty())
        assertEquals(650, store.load("first").single().millilitres)
        assertTrue(store.saveWithUndoPortions("first", listOf(DailyIntake(day, 900)), day, listOf(250)))
        assertEquals(listOf(250), HydrationStore(isolated).loadUndoPortions("first", day, 900))
    }
    @Test fun confirmedBackupSurvivesReopeningAndPreservesOfflineReset() {
        val first = DailyIntake("2026-11-05", 500)
        val second = DailyIntake("2026-11-06", 250)
        val reset = second.copy(millilitres = 0)
        val remoteUpdate = first.copy(millilitres = 750)
        val store = HydrationStore(isolated)
        store.saveConfirmedBackup("first", listOf(first, second))
        assertTrue(store.save("first", listOf(first, reset)))

        val reopened = HydrationStore(isolated)
        assertNull(reopened.loadConfirmedBackup("other"))
        assertEquals(
            listOf(remoteUpdate, reset),
            reconcileBackup(reopened.load("first"), reopened.loadConfirmedBackup("first"), listOf(remoteUpdate, second))
        )
        assertTrue(reopened.delete("first"))
        assertNull(reopened.loadConfirmedBackup("first"))
    }

    @Test fun deletingOwnerRemovesOwnedSpotsAndTheirReportsOnly() {
        val store = WaterSpotStore(isolated)
        store.save(listOf(WaterSpot("first", "First", 52.0, 19.0, "owner1"), WaterSpot("second", "Second", 51.0, 20.0, "owner2")))
        store.saveFeedback(listOf(
            SpotFeedback("first", "owner2", "Two", FeedbackStatus.NOT_WORKING, "Broken", 1),
            SpotFeedback("second", "owner1", "One", FeedbackStatus.NO_WATER, "Empty", 2),
            SpotFeedback("second", "owner2", "Two", FeedbackStatus.WORKING, "", 3)))
        assertTrue(store.deleteAccountData("owner1"))
        assertEquals(listOf("second"), WaterSpotStore(isolated).load().map { it.id })
        assertEquals(listOf("owner2"), WaterSpotStore(isolated).loadFeedback().map { it.authorId })
    }
    @Test fun switchingLanguageIsPersistedAndSelectsTranslatedResources() {
        assertTrue(AppLanguage.set(isolated, "pl"))
        assertEquals("pl", AppLanguage.current(isolated))
        assertEquals("Ustawienia", AppLanguage.wrap(isolated).getString(R.string.nav_settings))
        assertTrue(AppLanguage.set(isolated, "en"))
        assertEquals("Settings", AppLanguage.wrap(isolated).getString(R.string.nav_settings))
    }
}
