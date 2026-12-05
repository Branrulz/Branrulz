package com.branrulz.recipebox

import com.branrulz.recipebox.ui.AppTheme
import com.branrulz.recipebox.ui.CardFont
import com.branrulz.recipebox.ui.DarkMode
import com.branrulz.recipebox.ui.TextSize
import org.junit.Assert.assertEquals
import org.junit.Test

/** Look settings are saved by key; unknown or missing keys fall back to the classic look. */
class LookTest {
    @Test fun savedKeysRoundTrip() {
        AppTheme.entries.forEach { assertEquals(it, AppTheme.fromKey(it.key)) }
        CardFont.entries.forEach { assertEquals(it, CardFont.fromKey(it.key)) }
        TextSize.entries.forEach { assertEquals(it, TextSize.fromKey(it.key)) }
        DarkMode.entries.forEach { assertEquals(it, DarkMode.fromKey(it.key)) }
    }

    @Test fun anythingUnknownFallsBackToTheDefaults() {
        assertEquals(AppTheme.CLASSIC, AppTheme.fromKey(null))
        assertEquals(AppTheme.CLASSIC, AppTheme.fromKey("halloween")) // a theme from a newer version
        assertEquals(CardFont.HANDWRITTEN, CardFont.fromKey(""))
        assertEquals(TextSize.NORMAL, TextSize.fromKey("huge"))
        assertEquals(DarkMode.SYSTEM, DarkMode.fromKey(null))
    }

    @Test fun textSizesOnlyGrow() {
        assertEquals(listOf(1f, 1.15f, 1.3f), TextSize.entries.map { it.scale })
    }
}
