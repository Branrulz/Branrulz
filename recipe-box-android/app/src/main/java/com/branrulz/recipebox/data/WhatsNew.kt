package com.branrulz.recipebox.data

/** One version of the app and what changed in it, shown once after updating. */
data class Release(val code: Int, val name: String, val notes: List<String>)

/**
 * Release notes, newest first. Add one for every Google Play upload (the code is
 * the app's versionCode); the app shows the new ones once, after it updates.
 */
object WhatsNew {
    val releases = listOf(
        Release(
            6, "1.3",
            listOf(
                "A fresh welcome, and the tour now shows you exactly where Send is.",
                "Hide the Breakfast, Lunch and Dinner tabs if you like: Settings, under Meal tabs.",
                "Enjoying Recipe Box? You can rate it from Settings.",
            ),
        ),
        Release(
            5, "1.2",
            listOf(
                "Getting a card by tap is simpler: no Receive button. With Recipe Box open, touch the backs of your phones while the other person taps Send.",
                "If nobody touches the screen for two minutes, Recipe Box stops listening so tap-to-pay works. Touch the screen and it's ready again.",
            ),
        ),
        Release(
            2, "1.1",
            listOf(
                "New Modern theme: clean, rounded and easy to read, with a dark mode. Turn it on in Settings, under Theme.",
                "New Year's theme with gold confetti on midnight blue.",
                "Lunch and Sides categories, with one-tap category picks when writing a card.",
                "A quick welcome for new people: add your name and pick your style, then a short tour lights up each part of the app, starting with tap-to-trade.",
                "And this note: after each update, you'll see what's new. Find it again any time in Settings.",
            ),
        ),
        Release(
            1, "1.0",
            listOf("First release: recipe cards with photos, cookbooks, recipe scanning and tap-to-trade."),
        ),
    )

    /** What's new since [lastSeen], up to the version that's running ([current]). */
    fun since(lastSeen: Int, current: Int): List<Release> = releases.filter { it.code > lastSeen && it.code <= current }

    /** Everything up to the running version, for Settings → What's new. */
    fun upTo(current: Int): List<Release> = releases.filter { it.code <= current }
}

/** What to show when the app opens: the welcome tour for new people, or what's new after an update. */
object Startup {
    data class Plan(
        val showTour: Boolean,
        val whatsNew: List<Release>,
        /** This phone had Recipe Box before the tour existed: skip the tour for good. */
        val skipTourForOldInstall: Boolean,
        /** What to treat as already seen, for a phone updating from before notes were kept. */
        val lastSeen: Int,
    )

    fun plan(tourDone: Boolean, tourStarted: Boolean, hadAppBefore: Boolean, lastSeen: Int, current: Int): Plan {
        if (!tourDone && (tourStarted || !hadAppBefore)) return Plan(showTour = true, whatsNew = emptyList(), skipTourForOldInstall = false, lastSeen = lastSeen)
        val oldInstall = !tourDone
        // Updating from a version that didn't keep track: just show this update's notes.
        val seen = if (oldInstall && lastSeen == 0) current - 1 else lastSeen
        return Plan(showTour = false, whatsNew = WhatsNew.since(seen, current), skipTourForOldInstall = oldInstall, lastSeen = seen)
    }
}
