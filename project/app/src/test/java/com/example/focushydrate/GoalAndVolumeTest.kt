package com.example.focushydrate

import com.example.focushydrate.data.resolveGoal
import com.example.focushydrate.ui.screens.VolumeUnit
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class GoalAndVolumeTest {
    @Test fun roundTripEveryPortion() {
        for (unit in VolumeUnit.entries) {
            for (ml in 1..5000) {
                val shown = unit.number(ml, Locale.US)
                assertEquals(ml, unit.parse(shown))
                assertEquals(ml, unit.parse(shown.replace('.', ',')))
            }
        }
    }

    @Test fun usFluidOuncesAndLimits() {
        assertEquals("33.81", VolumeUnit.US_OZ.number(1000, Locale.US))
        assertEquals(250, VolumeUnit.L.parse("0,25"))
        assertNull(VolumeUnit.L.parse("5.001"))
        assertNull(VolumeUnit.US_OZ.parse("0"))
    }

    @Test fun migrateOnlyWhenMissingAndKeepOfflineEdits() {
        assertNull(resolveGoal(null, false, null))
        assertEquals(2250, resolveGoal(2250, false, null))
        assertEquals(2500, resolveGoal(null, false, 2500))
        assertEquals(2500, resolveGoal(2250, false, 2500))
        assertEquals(2000, resolveGoal(2000, true, 2500))
    }
}
