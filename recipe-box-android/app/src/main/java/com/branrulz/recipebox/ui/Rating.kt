package com.branrulz.recipebox.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.branrulz.recipebox.data.Profile
import com.google.android.play.core.review.ReviewManagerFactory

/** Asking for a rating on Google Play: a link in Settings, and Google's own rating box once. */
object Rating {
    /** The real app's id (debug builds add ".test", which has no Play page). */
    private const val PLAY_ID = "com.northstarsoftware.recipebox"

    /** How many cards someone has before we ask, once, after they save a new one. */
    private const val ASK_AFTER_CARDS = 3

    /** Opens Recipe Box in the Play Store app, or on the web if there's no Play Store. */
    fun openListing(context: Context) {
        val play = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PLAY_ID"))
            .setPackage("com.android.vending")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(play)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$PLAY_ID"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    /**
     * After a new card is saved: once someone has [ASK_AFTER_CARDS] cards, show Google's rating box,
     * only ever once. Google decides whether it actually appears (it never does for sideloaded copies).
     */
    fun askOnce(activity: Activity, profile: Profile, cardCount: Int) {
        if (profile.reviewAsked || cardCount < ASK_AFTER_CARDS) return
        profile.reviewAsked = true
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful) manager.launchReviewFlow(activity, task.result)
        }
    }
}
