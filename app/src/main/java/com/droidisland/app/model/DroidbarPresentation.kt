package com.droidisland.app.model

enum class DroidbarEdgeSide { LEFT, RIGHT }

enum class DroidbarLayoutMode { LIST, GRID_2, GRID_3, HORIZONTAL }

enum class DroidbarElementShape { CIRCLE, SQUIRCLE, CLOVER, COOKIE6, FLOWER, COOKIE }

fun decodeDroidbarEdgeSide(key: String?): DroidbarEdgeSide =
    DroidbarEdgeSide.entries.firstOrNull { it.name == key } ?: DroidbarEdgeSide.RIGHT

fun decodeDroidbarLayoutMode(
    key: String?,
    threeColumnEnabled: Boolean,
): DroidbarLayoutMode {
    val mode = DroidbarLayoutMode.entries.firstOrNull { it.name == key } ?: DroidbarLayoutMode.LIST
    return resolveDroidbarLayoutMode(mode, threeColumnEnabled)
}

fun resolveDroidbarLayoutMode(
    mode: DroidbarLayoutMode,
    threeColumnEnabled: Boolean,
): DroidbarLayoutMode = if (mode == DroidbarLayoutMode.GRID_3 && !threeColumnEnabled) DroidbarLayoutMode.LIST else mode

fun decodeDroidbarElementShape(key: String?): DroidbarElementShape =
    DroidbarElementShape.entries.firstOrNull { it.name == key } ?: DroidbarElementShape.COOKIE
