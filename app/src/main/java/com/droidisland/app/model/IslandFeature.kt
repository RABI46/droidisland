package com.droidisland.app.model

/** Stable feature IDs are also the persisted names. Keep enum names and order compatible. */
enum class IslandFeature(
    val priority: IslandPriority,
    val enabled: (IslandSettings) -> Boolean,
    val withEnabled: (IslandSettings, Boolean) -> IslandSettings,
) {
    CALL(IslandPriority.CALL, { it.showCalls }, { settings, checked -> settings.copy(showCalls = checked) }),
    MEDIA(IslandPriority.MEDIA, { it.showMedia }, { settings, checked -> settings.copy(showMedia = checked) }),
    PROGRESS(IslandPriority.PROGRESS, { it.showLiveProgress }, { settings, checked -> settings.copy(showLiveProgress = checked) }),
    RECORDING(IslandPriority.SCREEN_RECORDING, { it.showScreenRecording }, {
        settings,
        checked,
        ->
        settings.copy(showScreenRecording = checked)
    }),
    TIMER(IslandPriority.TIMER, { it.showTimer }, { settings, checked -> settings.copy(showTimer = checked) }),
    NOTIFICATION(IslandPriority.POP_NOTIFICATION, { it.showNotifications }, {
        settings,
        checked,
        ->
        settings.copy(showNotifications = checked)
    }),
    FLASHLIGHT(IslandPriority.FLASHLIGHT, { it.showFlashlight }, { settings, checked -> settings.copy(showFlashlight = checked) }),
    PERSISTENT_CHARGING(IslandPriority.CHARGING, { it.persistentCharging }, {
        settings,
        checked,
        ->
        settings.copy(persistentCharging = checked)
    }),
    ALARM(IslandPriority.ALARM, { it.showAlarm }, { settings, checked -> settings.copy(showAlarm = checked) }),
    FPS(IslandPriority.FPS, { it.showFps }, { settings, checked -> settings.copy(showFps = checked) }),
    RAM(IslandPriority.RAM, { it.showRam }, { settings, checked -> settings.copy(showRam = checked) }),
    WEATHER(IslandPriority.WEATHER, { it.showWeather }, { settings, checked -> settings.copy(showWeather = checked) }),
    NETWORK_SPEED(IslandPriority.NETWORK_SPEED, { it.showNetworkSpeed }, {
        settings,
        checked,
        ->
        settings.copy(showNetworkSpeed = checked)
    }),
}

val DEFAULT_FEATURE_PRIORITIES: List<IslandFeature> = IslandFeature.entries.toList()

fun canonicalFeatureOrder(stored: List<IslandFeature>): List<IslandFeature> = (stored + DEFAULT_FEATURE_PRIORITIES).distinct()

fun decodeFeatureOrder(stored: List<String>): List<IslandFeature> =
    canonicalFeatureOrder(stored.mapNotNull { key -> IslandFeature.entries.firstOrNull { it.name == key.trim() } })
