package com.droidisland.app.island.clock

import androidx.compose.ui.graphics.Color

// The floating clock sits on a dark island even when the rest of the app uses a light theme.
internal object ClockOverlayPalette {
    val title = Color(0xFFD8D1EB)
    val time = Color(0xFFFFFBFF)
    val control = Color(0xFFEBE5FA)
    val disabledControl = Color(0xFFAAA4B6)

    // Keep contrast over bright apps when the user has enabled transparent glass.
    val glassScrim = Color(0xE6131315)
}
