package com.droidisland.app.util

/** Public project links shown in the app. */
object AppLinks {
    const val REPOSITORY = "https://github.com/RABI46/droidisland"
    const val ISSUES = "$REPOSITORY/issues/new"
    const val DONATE = "https://github.com/sponsors/RABI46?frequency=one-time"
    const val KO_FI = "https://ko-fi.com/rabi46"
    const val PAYPAL_ME = "https://paypal.me/kahlaouiM?locale.x=fr_FR&country.x=FR"

    /** Verified recipient pages only; no payment credentials are stored in the app. */
    val donationOptions = listOf("GitHub Sponsors" to DONATE, "Ko-fi" to KO_FI, "PayPal.Me" to PAYPAL_ME)
}
