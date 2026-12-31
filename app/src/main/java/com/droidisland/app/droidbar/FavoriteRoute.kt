package com.droidisland.app.droidbar

import java.net.URLEncoder

internal const val MAX_FAVORITE_ADDRESS_LENGTH = 180
internal const val WAZE_PACKAGE = "com.waze"
internal const val MAPS_PACKAGE = "com.google.android.apps.maps"

internal fun validFavoriteAddress(value: String): Boolean = value.length <= MAX_FAVORITE_ADDRESS_LENGTH && value.none(Char::isISOControl)

internal data class FavoriteRouteTarget(
    val packageName: String?,
    val uri: String,
)

internal fun favoriteRouteTargets(
    rawAddress: String,
    foregroundApp: String?,
): List<FavoriteRouteTarget> {
    if (!validFavoriteAddress(rawAddress)) return emptyList()
    val address = rawAddress.trim().takeIf { it.isNotEmpty() } ?: return emptyList()
    val query = URLEncoder.encode(address, "UTF-8").replace("+", "%20")
    val maps = FavoriteRouteTarget(MAPS_PACKAGE, "google.navigation:q=$query")
    val waze = FavoriteRouteTarget(WAZE_PACKAGE, "waze://?q=$query&navigate=yes")

    // Use installed native apps rather than a web URL. geo is a place-search fallback,
    // where the user can choose Directions if a routing intent is not available.
    val preferred = if (foregroundApp == WAZE_PACKAGE) listOf(waze, maps) else listOf(maps, waze)
    return preferred + FavoriteRouteTarget(null, "geo:0,0?q=$query")
}
