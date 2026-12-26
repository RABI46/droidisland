package com.droidisland.app.island.quicktools

import org.junit.Assert.*
import org.junit.Test

class ParkingTicketPolicyTest {
    @Test fun acceptsRealCoordinatesAndRejectsImpossibleValues() {
        assertTrue(isParkingPoint(44.4475, 1.444))
        assertTrue(isParkingPoint(0.0, 0.0))
        assertFalse(isParkingPoint(92.0, 0.0))
        assertFalse(isParkingPoint(1.0, -181.0))
        assertFalse(isParkingPoint(Double.NaN, 0.0))
        assertFalse(isParkingPoint(0.0, Double.POSITIVE_INFINITY))
    }

    @Test fun pinAllowsPdfAndQrImagesButNotArbitraryDocuments() {
        assertTrue(ticketMimeAllowed("application/pdf"))
        assertTrue(ticketMimeAllowed("image/png"))
        assertTrue(ticketMimeAllowed("image/jpeg"))
        assertFalse(ticketMimeAllowed("application/vnd.android.package-archive"))
        assertFalse(ticketMimeAllowed("text/html"))
        assertFalse(ticketMimeAllowed("image/*"))
        assertFalse(ticketMimeAllowed(null))
    }
}
