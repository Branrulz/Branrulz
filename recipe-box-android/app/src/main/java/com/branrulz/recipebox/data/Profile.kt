package com.branrulz.recipebox.data

import android.content.Context

/** The name shown on cards you share ("From Sam"). Stored only on this phone. */
class Profile(context: Context) {
    private val prefs = context.getSharedPreferences("profile", Context.MODE_PRIVATE)

    var name: String
        get() = prefs.getString("name", "") ?: ""
        set(value) = prefs.edit().putString("name", Provenance.cleanName(value)).apply()
}
