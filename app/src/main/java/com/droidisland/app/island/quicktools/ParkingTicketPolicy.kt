package com.droidisland.app.island.quicktools

import java.util.Locale

internal fun isParkingPoint(
    latitude: Double,
    longitude: Double,
): Boolean = latitude in -90.0..90.0 && longitude in -180.0..180.0

private val imageMime = Regex("image/[a-z0-9][a-z0-9.+_-]*")

internal fun ticketMimeAllowed(mime: String?): Boolean {
    val safe = mime?.trim()?.lowercase(Locale.ROOT) ?: return false
    return safe == "application/pdf" || imageMime.matches(safe)
}
