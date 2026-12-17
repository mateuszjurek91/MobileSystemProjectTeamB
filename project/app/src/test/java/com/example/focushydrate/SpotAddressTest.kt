package com.example.focushydrate

import com.example.focushydrate.data.SpotAddress
import org.junit.Assert.*
import org.junit.Test

class SpotAddressTest {
    @Test fun formatsPolishAddressForExistingFirestoreField() {
        assertEquals("3 Maja 12A, Bielsko-Biała", SpotAddress("  3   Maja ", " 12a ", "Bielsko-Biała ").formatted)
        assertEquals("al. Jana Pawła II 2, Łódź", SpotAddress("al. Jana Pawła II", "2", "Łódź").formatted)
    }

    @Test fun acceptsCommonBuildingNumbers() {
        for (number in listOf("1", "12A", "3/5", "10-12", "9a/2", "12A-14B")) {
            assertNotNull(number, SpotAddress("Polna", number, "Nowy Sącz").formatted)
        }
    }

    @Test fun rejectsBadNumbers() {
        for (number in listOf("", " ", "0", "-2", "X", "1.5", "12//3", "12/", "12-0", "1".repeat(17))) {
            assertNull(number, SpotAddress("Polna", number, "Łódź").formatted)
        }
    }

    @Test fun requiresStreetAndCityNames() {
        for (bad in listOf("", "  ", "123", "!!!", "X", "ul@ica", "a".repeat(81))) {
            assertNull(SpotAddress(bad, "3", "Łódź").formatted)
            assertNull(SpotAddress("Polna", "3", bad).formatted)
        }
        assertNull(SpotAddress("Polna", "3", "Łódź 2").formatted)
        assertNull(SpotAddress("Polna", "3", "a".repeat(61)).formatted)
    }

    @Test fun longestAddressFitsFirestoreLimit() {
        val value = SpotAddress("a".repeat(80), "1".repeat(16), "b".repeat(60))
        assertEquals(159, value.formatted?.length)
    }
}
