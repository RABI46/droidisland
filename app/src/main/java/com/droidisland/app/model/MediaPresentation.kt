package com.droidisland.app.model

enum class MediaControlAlignment { LEFT, CENTER, RIGHT }

enum class MediaLayer { COVER_AND_TITLE, SLIDER, CONTROLS }

val DEFAULT_MEDIA_LAYERS: List<MediaLayer> = MediaLayer.entries.toList()

fun canonicalMediaLayers(stored: List<MediaLayer>): List<MediaLayer> = (stored + DEFAULT_MEDIA_LAYERS).distinct()

fun decodeMediaLayers(stored: List<String>): List<MediaLayer> =
    canonicalMediaLayers(stored.mapNotNull { key -> MediaLayer.entries.firstOrNull { it.name == key.trim() } })

fun decodeMediaControlAlignment(stored: String?): MediaControlAlignment =
    MediaControlAlignment.entries.firstOrNull { it.name == stored } ?: MediaControlAlignment.CENTER
