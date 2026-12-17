package com.example

import com.example.data.preferences.UserSettingsState
import com.example.util.BanglaFormatters
import com.example.util.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsLogicTest {

    @Test
    fun privacyMaskingHidesAmountsWhenEnabledAndFormatsNormallyWhenDisabled() {
        val maskedBn = BanglaFormatters.formatTakaMaybeMasked(
            value = 125000.0,
            isBangla = true,
            hideBalances = true
        )
        assertEquals("৳ ••••••", maskedBn)

        val maskedEn = BanglaFormatters.formatTakaMaybeMasked(
            value = 125000.0,
            isBangla = false,
            hideBalances = true
        )
        assertEquals("৳ ••••••", maskedEn)

        val visibleEn = BanglaFormatters.formatTakaMaybeMasked(
            value = 125000.0,
            isBangla = false,
            hideBalances = false
        )
        assertEquals("৳ 1,25,000", visibleEn)
    }

    @Test
    fun byteSizeFormattingSupportsBytesKbAndMbInEnglishAndBangla() {
        assertEquals("512 B", BanglaFormatters.formatByteSize(512L, isBangla = false))
        assertEquals("2.0 KB", BanglaFormatters.formatByteSize(2048L, isBangla = false))
        assertEquals("1.50 MB", BanglaFormatters.formatByteSize(1_572_864L, isBangla = false))

        assertEquals("৫১২ B", BanglaFormatters.formatByteSize(512L, isBangla = true))
        assertEquals("২.০ KB", BanglaFormatters.formatByteSize(2048L, isBangla = true))
    }

    @Test
    fun activeSnoozedRemindersFiltersExpiredEntriesAndPreservesActive() {
        val now = 10_000_000L
        val settings = UserSettingsState(
            snoozedReminders = mapOf(
                "acc1" to now + 3_600_000L,
                "acc2" to now - 5_000L,
                "acc3" to now
            )
        )
        val active = settings.activeSnoozedReminders(nowMillis = now)
        assertEquals(1, active.size)
        assertTrue(active.containsKey("acc1"))
        assertFalse(active.containsKey("acc2"))
        assertFalse(active.containsKey("acc3"))
    }

    @Test
    fun pinHashingSaltVerificationAndBanglaDigitNormalizationWork() {
        val salt = SecurityUtils.generateSalt()
        val normalized = BanglaFormatters.toAsciiDigits("১২৩৪")
        assertEquals("1234", normalized)

        val hash = SecurityUtils.hashPin(normalized, salt)
        assertTrue(SecurityUtils.verifyPin("1234", hash, salt))
        assertFalse(SecurityUtils.verifyPin("0000", hash, salt))
        assertFalse(SecurityUtils.verifyPin("1234", "", salt))
        assertNotEquals(hash, SecurityUtils.hashPin("1234", SecurityUtils.generateSalt()))
    }

    @Test
    fun userSettingsDefaultsAreSafeAndConsistent() {
        val defaults = UserSettingsState()
        assertFalse(defaults.hideBalances)
        assertFalse(defaults.screenshotBlocked)
        assertEquals(0, defaults.autoLockTimeoutMinutes)
        assertEquals(10.0, defaults.defaultSourceTaxRate, 0.001)
        assertEquals(9, defaults.reminderHourOfDay)
        assertEquals(0L, defaults.lastBackupMillis)
    }
}
