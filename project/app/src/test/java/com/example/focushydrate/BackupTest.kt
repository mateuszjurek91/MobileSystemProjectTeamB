package com.example.focushydrate

import com.example.focushydrate.data.*
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupTest {
    @Test fun restorePreservesOfflineResetAndDoesNotDuplicateDays() {
        val old = DailyIntake("2026-01-01", 500)
        val reset = DailyIntake("2026-01-02", 0, 2500)
        val remote = listOf(old, reset.copy(millilitres = 750))
        val merged = mergeHistory(listOf(reset), remote)
        assertEquals(listOf(old, reset), merged)
        assertEquals(merged, mergeHistory(merged, remote))
    }
    @Test fun legacySpotHasNoAddress() {
        assertEquals("", WaterSpot("id", "Park", 52.0, 21.0).address)
    }
    @Test(expected = IllegalArgumentException::class)
    fun addressLengthIsLimited() {
        WaterSpot("id", "Park", 52.0, 21.0, address = "x".repeat(161))
    }
}
