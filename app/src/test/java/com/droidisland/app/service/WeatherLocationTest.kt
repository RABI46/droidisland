package com.droidisland.app.service

import org.junit.Assert.*
import org.junit.Test

class WeatherLocationTest {
    @Test fun unsupportedTimeZonesDoNotReturnAnUnrelatedCity() {
        assertNull(approximateCoordsForTimeZone("UTC"))
        assertNull(approximateCoordsForTimeZone("America/Sao_Paulo"))
        assertNull(approximateCoordsForTimeZone("Asia/Dubai"))
    }

    @Test fun supportedTimeZonesKeepTheirCityAndCoordinates() {
        assertEquals(Triple(48.85, 2.35, "Paris"), approximateCoordsForTimeZone("Europe/Paris"))
        assertEquals(Triple(40.71, -74.00, "New York"), approximateCoordsForTimeZone("America/New_York"))
    }
}
