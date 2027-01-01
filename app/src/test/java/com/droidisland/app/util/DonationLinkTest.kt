package com.droidisland.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DonationLinkTest {
    @Test fun donationOpensTheMaintainersOneTimeCustomAmountPage() {
        assertEquals("https://github.com/sponsors/RABI46?frequency=one-time", AppLinks.DONATE)
    }
    @Test fun donationOptionsUseOnlyTheVerifiedPublicRecipients() {
        assertEquals(
            listOf(
                "GitHub Sponsors" to "https://github.com/sponsors/RABI46?frequency=one-time",
                "Ko-fi" to "https://ko-fi.com/rabi46",
                "PayPal.Me" to "https://paypal.me/kahlaouiM?locale.x=fr_FR&country.x=FR",
            ),
            AppLinks.donationOptions,
        )
    }
}
