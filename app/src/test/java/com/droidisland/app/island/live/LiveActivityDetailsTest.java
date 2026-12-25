package com.droidisland.app.island.live;

import org.junit.Test;
import static org.junit.Assert.*;

public class LiveActivityDetailsTest {
    private LiveActivityDetails parse(String pkg, String category, boolean ongoing, boolean summary,
                                      int progress, int max, boolean indeterminate,
                                      String title, String text, String bigText, String subText) {
        return LiveActivityDetails.parse(pkg, category, ongoing, summary, progress, max, indeterminate,
                title, text, bigText, subText, "");
    }

    @Test public void routePreservesOnlyExplicitDirectionDistanceAndArrival() {
        var route = parse("com.google.android.apps.maps", "navigation", true, false,
                -1, 0, false, "Tournez à droite", "300 m", "", "Arrivée : 14 h 20");
        assertEquals(LiveActivityDetails.Kind.NAVIGATION, route.getKind());
        assertEquals("300 m", route.getDistance());
        assertEquals("Arrivée : 14 h 20", route.getArrival());
        assertNull(route.getPercentage());
        assertTrue(route.getDetails().contains("Arrivée : 14 h 20"));
    }

    @Test public void routeWithoutArrivalDoesNotInventOne() {
        var route = parse("com.waze", "navigation", true, false,
                -1, 0, false, "Continuez", "sur la D 674", "", "12:04");
        assertEquals(LiveActivityDetails.Kind.NAVIGATION, route.getKind());
        assertNull(route.getDistance());
        assertNull(route.getArrival());
        assertNull(route.getPercentage());
    }

    @Test public void carrierNotificationUsesActualStatusEvenWithoutProgressBar() {
        var parcel = parse("com.dhl.exp", "status", false, false,
                -1, 0, false, "Votre colis", "En transit", "Colis en transit depuis le centre de tri", "24 décembre");
        assertEquals(LiveActivityDetails.Kind.DELIVERY, parcel.getKind());
        assertTrue(parcel.getDetails().contains("centre de tri"));
        assertNull(parcel.getPercentage());
        assertNull(parcel.getArrival());
    }

    @Test public void parcelWordsInChatAndEmailAreNotTrackingActivities() {
        assertNull(parse("com.whatsapp", "msg", false, false, -1, 0, false, "Colis livré", "Ton colis livré", "", ""));
        assertNull(parse("com.google.android.gm", "email", false, false, -1, 0, false, "Colis livré", "En transit", "", ""));
        assertNull(parse("com.dhl.exp", "status", false, true, -1, 0, false, "Votre colis", "En transit", "", ""));
        assertNull(parse("com.dhl.exp", "promo", false, false, -1, 0, false, "Nouveau coupon", "20% de réduction sur vos envois", "", ""));
    }

    @Test public void downloadUsesAndroidProgressAndDoesNotInventPercentWhenUnknown() {
        var measured = parse("com.android.providers.downloads", "progress", true, false,
                44, 80, false, "Téléchargement", "44 sur 80", "", "");
        assertEquals(LiveActivityDetails.Kind.DOWNLOAD, measured.getKind());
        assertEquals(Integer.valueOf(55), measured.getPercentage());
        var waiting = parse("com.android.vending", "progress", true, false,
                -1, 100, true, "Téléchargement", "En attente", "", "");
        assertNull(waiting.getPercentage());
        assertTrue(waiting.isIndeterminate());
    }

    @Test public void genericTransfersRemainSupportedAndCompletedNonOngoingDownloadsAreNotLive() {
        var transfer = parse("com.example.transfer", "progress", true, false, 1, 10, false, "Copie", "1 fichier sur 10", "", "");
        assertEquals(LiveActivityDetails.Kind.TRANSFER, transfer.getKind());
        assertNull(parse("com.android.providers.downloads", "status", false, false, 100, 100, false, "Téléchargement terminé", "Enregistré", "", ""));
    }
}
