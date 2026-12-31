package com.droidisland.app.service

internal data class RecordingDimensions(val width: Int, val height: Int, val densityDpi: Int)

/** Full-screen capture dimensions must be positive and even for the encoder. */
internal fun recordingDimensions(width: Int, height: Int, densityDpi: Int): RecordingDimensions {
    require(width >= 2 && height >= 2 && densityDpi > 0)
    return RecordingDimensions(width / 2 * 2, height / 2 * 2, densityDpi)
}
