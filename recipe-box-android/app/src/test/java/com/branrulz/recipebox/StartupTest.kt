package com.branrulz.recipebox

import com.branrulz.recipebox.data.Startup
import com.branrulz.recipebox.data.WhatsNew
import com.branrulz.recipebox.ui.AppLook
import com.branrulz.recipebox.ui.AppTheme
import com.branrulz.recipebox.ui.CardFont
import com.branrulz.recipebox.ui.DarkMode
import com.branrulz.recipebox.ui.showsDark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Who sees the welcome tour, who sees "What's new", and how themes switch. */
class StartupTest {
    @Test fun newInstallGetsTheTourAndNoNotes() {
        val p = Startup.plan(tourDone = false, tourStarted = false, hadAppBefore = false, lastSeen = 0, current = 2)
        assertTrue(p.showTour)
        assertTrue(p.whatsNew.isEmpty())
    }

    @Test fun turningThePhoneMidTourKeepsTheTour() {
        // The recipes file may exist by now, but the tour had already started.
        val p = Startup.plan(tourDone = false, tourStarted = true, hadAppBefore = true, lastSeen = 0, current = 2)
        assertTrue(p.showTour)
    }

    @Test fun updatingFromBeforeTheTourShowsOnlyThisUpdate() {
        val p = Startup.plan(tourDone = false, tourStarted = false, hadAppBefore = true, lastSeen = 0, current = 2)
        assertFalse(p.showTour)
        assertTrue(p.skipTourForOldInstall)
        assertEquals(listOf(2), p.whatsNew.map { it.code })
        assertEquals(1, p.lastSeen)
    }

    @Test fun laterUpdatesShowEverythingMissed() {
        val p = Startup.plan(tourDone = true, tourStarted = true, hadAppBefore = true, lastSeen = 0, current = 2)
        assertEquals(listOf(2, 1), p.whatsNew.map { it.code })
    }

    @Test fun nothingNewMeansNoNote() {
        val p = Startup.plan(tourDone = true, tourStarted = true, hadAppBefore = true, lastSeen = 2, current = 2)
        assertTrue(p.whatsNew.isEmpty())
    }

    @Test fun everyReleaseHasNotesAndTheNewestMatchesTheApp() {
        assertEquals(BuildConfig.VERSION_CODE, WhatsNew.releases.first().code)
        assertEquals(BuildConfig.VERSION_NAME, WhatsNew.releases.first().name)
        assertTrue(WhatsNew.releases.all { it.notes.isNotEmpty() })
        assertEquals(WhatsNew.releases.map { it.code }.sortedDescending(), WhatsNew.releases.map { it.code })
    }

    @Test fun pickingAThemePicksItsLettering() {
        val modern = AppLook().withTheme(AppTheme.MODERN)
        assertEquals(CardFont.MODERN, modern.font)
        assertEquals(CardFont.HANDWRITTEN, modern.withTheme(AppTheme.CHRISTMAS).font)
        // A lettering you chose yourself stays when switching between paper themes.
        assertEquals(CardFont.TYPEWRITER, AppLook(font = CardFont.TYPEWRITER).withTheme(AppTheme.NEW_YEARS).font)
    }

    @Test fun onlyModernHasADarkMode() {
        assertTrue(AppLook(theme = AppTheme.MODERN, dark = DarkMode.SYSTEM).showsDark(phoneDark = true))
        assertFalse(AppLook(theme = AppTheme.MODERN, dark = DarkMode.LIGHT).showsDark(phoneDark = true))
        assertTrue(AppLook(theme = AppTheme.MODERN, dark = DarkMode.DARK).showsDark(phoneDark = false))
        assertFalse(AppLook(theme = AppTheme.CLASSIC, dark = DarkMode.DARK).showsDark(phoneDark = true))
    }
}
