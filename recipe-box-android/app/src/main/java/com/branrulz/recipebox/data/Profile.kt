package com.branrulz.recipebox.data

import android.content.Context
import com.branrulz.recipebox.ui.AppLook
import com.branrulz.recipebox.ui.AppTheme
import com.branrulz.recipebox.ui.CardFont
import com.branrulz.recipebox.ui.DarkMode
import com.branrulz.recipebox.ui.TextSize

/** Your settings, stored only on this phone: your name on shared cards and the app's look. */
class Profile(context: Context) {
    private val prefs = context.getSharedPreferences("profile", Context.MODE_PRIVATE)

    var name: String
        get() = prefs.getString("name", "") ?: ""
        set(value) = prefs.edit().putString("name", Provenance.cleanName(value)).apply()

    var look: AppLook
        get() = AppLook(
            theme = AppTheme.fromKey(prefs.getString("theme", null)),
            font = CardFont.fromKey(prefs.getString("font", null)),
            size = TextSize.fromKey(prefs.getString("textSize", null)),
            dark = DarkMode.fromKey(prefs.getString("dark", null)),
            showMeals = prefs.getBoolean("showMeals", true),
        )
        set(value) = prefs.edit()
            .putString("theme", value.theme.key)
            .putString("font", value.font.key)
            .putString("textSize", value.size.key)
            .putString("dark", value.dark.key)
            .putBoolean("showMeals", value.showMeals)
            .apply()

    /** The welcome tour has been finished or skipped. */
    var tourDone: Boolean
        get() = prefs.getBoolean("tourDone", false)
        set(value) = prefs.edit().putBoolean("tourDone", value).apply()

    /** The welcome tour has started on this install (so turning the phone mid-tour keeps it going). */
    var tourStarted: Boolean
        get() = prefs.getBoolean("tourStarted", false)
        set(value) = prefs.edit().putBoolean("tourStarted", value).apply()

    /** The newest version whose "What's new" note has been seen (0 for none). */
    var lastSeenVersion: Int
        get() = prefs.getInt("lastSeenVersion", 0)
        set(value) = prefs.edit().putInt("lastSeenVersion", value).apply()

    /** Google's rating box has been offered (it's only ever offered once). */
    var reviewAsked: Boolean
        get() = prefs.getBoolean("reviewAsked", false)
        set(value) = prefs.edit().putBoolean("reviewAsked", value).apply()

    /** Anything saved before: a sign this phone had Recipe Box before this version. */
    val hasSavedSettings: Boolean get() = prefs.contains("theme") || prefs.contains("name")
}
