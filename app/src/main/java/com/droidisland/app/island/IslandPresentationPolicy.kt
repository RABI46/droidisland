package com.droidisland.app.island

import com.droidisland.app.island.clock.clockTarget
import com.droidisland.app.model.IslandSettings

/** Raw activity presence; no Android window, Compose or mutable singleton dependencies. */
internal data class IslandPresentationSignals(
    val expanded: Boolean = false,
    val landscape: Boolean = false,
    val locked: Boolean = false,
    val modeHidden: Boolean = false,
    val discreet: Boolean = false,
    val call: Boolean = false,
    val recording: Boolean = false,
    val externalTimer: Boolean = false,
    val localTimer: Boolean = false,
    val stopwatch: Boolean = false,
    val notification: Boolean = false,
    val installationPreview: Boolean = false,
    val mediaPlaying: Boolean = false,
    val mediaHasTitle: Boolean = false,
    val progress: Boolean = false,
    val flashlight: Boolean = false,
    val temporaryCharging: Boolean = false,
    val persistentCharging: Boolean = false,
    val unlock: Boolean = false,
    val bluetooth: Boolean = false,
    val ringer: Boolean = false,
    val airplane: Boolean = false,
    val clipboard: Boolean = false,
    val taskConfirmation: Boolean = false,
    val alarm: Boolean = false,
    val alertAllowed: Boolean = false,
)

/** The same eligibility and presence drive rendering, window sizing and compact touch interception. */
internal class IslandPresentation(
    settings: IslandSettings,
    signals: IslandPresentationSignals,
) {
    val allowed = settings.isEnabled && (settings.showInLandscape || !signals.landscape || signals.expanded) &&
        !signals.locked && !signals.modeHidden
    // Discreet mode changes exposed content, not whether the activity exists.
    val redactPrivateContent = signals.discreet
    val call = settings.showCalls && signals.call
    val recording = settings.showScreenRecording && signals.recording
    val clock = clockTarget(settings.showTimer, signals.externalTimer, signals.localTimer, signals.stopwatch)
    val notification = (settings.showNotifications && signals.notification) || signals.installationPreview
    val media = settings.showMedia && islandMediaPresent(signals.mediaPlaying, signals.mediaHasTitle, settings.dismissMediaOnPause)
    val progress = settings.showLiveProgress && signals.progress
    val flashlight = settings.showFlashlight && signals.flashlight
    val temporaryCharging = settings.showCharging && signals.temporaryCharging
    val persistentCharging = settings.persistentCharging && signals.persistentCharging
    val unlock = signals.unlock && !temporaryCharging
    val bluetooth = settings.showBluetooth && signals.bluetooth && !temporaryCharging && !unlock
    val ringer = settings.showRingerMode && signals.ringer && !temporaryCharging && !unlock && !bluetooth
    val airplane = settings.showAirplaneMode && signals.airplane && !temporaryCharging && !unlock && !bluetooth && !ringer
    val clipboard = settings.showClipboard && signals.clipboard && !temporaryCharging && !unlock && !bluetooth && !ringer && !airplane
    val taskConfirmation = signals.taskConfirmation && !temporaryCharging && !unlock
    val alarm = settings.showAlarm && signals.alarm
    val fps = settings.showFps
    val ram = settings.showRam
    val weather = settings.showWeather
    val networkSpeed = settings.showNetworkSpeed
    val hasPersistent = fps || ram || weather || networkSpeed || alarm
    val occupied = call || recording || clock != null || notification || media || progress || flashlight ||
        temporaryCharging || persistentCharging || unlock || bluetooth || ringer || airplane || clipboard || taskConfirmation || hasPersistent
    val alert = allowed && signals.alertAllowed
    val compactAlert = alert && !signals.expanded
    val compactPill = occupied || settings.alwaysShowPill
    val compactVisible = allowed && !signals.expanded && (compactPill || compactAlert)
    // The existing idle pill and standalone non-interactive alerts remain click-through.
    val compactTouchable = allowed && !signals.expanded && occupied
    val expandedTouchable = allowed && signals.expanded
}

internal fun islandMediaPresent(playing: Boolean, hasTitle: Boolean, dismissOnPause: Boolean): Boolean =
    playing || (hasTitle && !dismissOnPause)
