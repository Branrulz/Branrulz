package com.branrulz.recipebox.data

import android.content.Context
import com.branrulz.recipebox.ui.AppLook
import com.branrulz.recipebox.ui.AppTheme
import com.branrulz.recipebox.ui.CardFont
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
        )
        set(value) = prefs.edit()
            .putString("theme", value.theme.key)
            .putString("font", value.font.key)
            .putString("textSize", value.size.key)
            .apply()
}
