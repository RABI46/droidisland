package com.droidisland.app.island

import com.droidisland.app.island.charging.IslandChargeTelemetry
import com.droidisland.app.island.media.LyricsManager
import com.droidisland.app.island.clock.ClockTarget
import com.droidisland.app.island.clock.IslandClockTools
import com.droidisland.app.island.clock.alarmCountdownText
import com.droidisland.app.island.clock.rememberClockDuoEnabled
import com.droidisland.app.island.clock.showExpandedClockDuo
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.island.IslandStateManager.RingerMode
import com.droidisland.app.island.quicktools.IslandToolModes
import com.droidisland.app.island.quicktools.QuickToolsActivity
import com.droidisland.app.island.quicktools.displayIslandCall
import com.droidisland.app.island.quicktools.displayIslandNotification
import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.service.IslandAccessibilityService
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun IslandOverlayRoot(
    settings: IslandSettings,
    onBoundsChange: (widthPx: Int, heightPx: Int) -> Unit = { _, _ -> },
    onCompactRectsChange: (rects: List<android.graphics.Rect>) -> Unit = {},
) {
    val toolModes by IslandToolModes.state.collectAsState()
    androidx.compose.runtime.CompositionLocalProvider(
        LocalIslandHapticsEnabled provides settings.hapticsEnabled,
        LocalIslandGlassEnabled provides settings.isGlass,
        LocalIslandDiscreet provides toolModes.discreet,
    ) {
        val isExpanded by IslandStateManager.isExpanded.collectAsState()
        val isPopIn by IslandStateManager.isPopInActive.collectAsState()
        val media by IslandStateManager.activeMedia.collectAsState()
        val notification by IslandStateManager.activeNotification.collectAsState()
        val installationPreview by IslandStateManager.installationPreview.collectAsState()
        val conversations by IslandStateManager.conversations.collectAsState()
        val progressNotification by IslandStateManager.activeProgress.collectAsState()
        val progressActivities by IslandStateManager.activeProgressActivities.collectAsState()
        val recording by IslandStateManager.screenRecordingState.collectAsState()
        val observedCall by IslandStateManager.activeCallState.collectAsState()
        val activeTimer by IslandStateManager.activeTimerState.collectAsState()
        val temporaryCharging by IslandStateManager.activeCharging.collectAsState()
        val persistentChargingInfo by IslandStateManager.persistentCharging.collectAsState()
        val isUnlocked by IslandStateManager.isUnlocked.collectAsState()
        val isDeviceLocked by IslandStateManager.isDeviceLocked.collectAsState()
        val systemAlert by com.droidisland.app.island.alerts.SystemAlertCenter.active
            .collectAsState()
        val isBluetoothConnected by IslandStateManager.isBluetoothConnected.collectAsState()
        val activeRingerMode by IslandStateManager.activeRingerMode.collectAsState()
        val isFlashlightOn by IslandStateManager.isFlashlightOn.collectAsState()
        val flashlightLevel by IslandStateManager.flashlightLevel.collectAsState()
        val maxFlashlightLevel by IslandStateManager.maxFlashlightLevel.collectAsState()
        val isKeyboardFocused by IslandStateManager.isKeyboardFocused.collectAsState()
        val fpsInfo by IslandStateManager.fpsInfo.collectAsState()
        val ramInfo by IslandStateManager.ramInfo.collectAsState()
        val weatherInfo by IslandStateManager.weatherInfo.collectAsState()
        val networkSpeedInfo by IslandStateManager.networkSpeedInfo.collectAsState()

        val view = LocalView.current
        val context = LocalContext.current
        val activeAirplaneMode by IslandStateManager.activeAirplaneMode.collectAsState()
        val activeClipboardEvent by IslandStateManager.activeClipboardEvent.collectAsState()
        val activeTaskConfirmation by IslandStateManager.activeTaskConfirmation.collectAsState()
        val alarmInfo by IslandStateManager.alarmInfo.collectAsState()
        val localCountdown by IslandClockTools.countdown.collectAsState()
        val lapStopwatch by IslandClockTools.stopwatch.collectAsState()
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val presentation = IslandPresentation(
            settings,
            IslandPresentationSignals(
                expanded = isExpanded,
                landscape = isLandscape,
                locked = isDeviceLocked,
                modeHidden = toolModes.hideIsland(),
                discreet = toolModes.discreet,
                call = observedCall.isActive,
                recording = recording.isRecording,
                externalTimer = activeTimer.isActive,
                localTimer = localCountdown.active,
                stopwatch = lapStopwatch.active,
                notification = notification != null,
                installationPreview = installationPreview != null,
                mediaPlaying = media?.isPlaying == true,
                mediaHasTitle = media?.title?.isNotBlank() == true,
                progress = progressNotification != null,
                flashlight = isFlashlightOn,
                temporaryCharging = temporaryCharging != null,
                persistentCharging = persistentChargingInfo != null,
                unlock = isUnlocked,
                bluetooth = isBluetoothConnected,
                ringer = activeRingerMode != null,
                airplane = activeAirplaneMode != null,
                clipboard = activeClipboardEvent != null,
                taskConfirmation = activeTaskConfirmation != null,
                alarm = alarmInfo != null,
                alertAllowed = systemAlert?.let { alert ->
                    alert.preview || com.droidisland.app.island.alerts.SystemAlertPreferences.enabled(context, alert.kind, settings)
                } == true,
            ),
        )
        val activeCall = displayIslandCall(observedCall, presentation.redactPrivateContent, stringResource(R.string.quick_tools_private_call))
        val charging = temporaryCharging.takeIf { presentation.temporaryCharging }
            ?: persistentChargingInfo.takeIf { presentation.persistentCharging }
        val allowedAlert = systemAlert.takeIf { presentation.alert }
        val visibleAlert = allowedAlert.takeIf { presentation.compactAlert }
        val expandedAlert = allowedAlert?.takeIf { isExpanded && !isKeyboardFocused }
        val coroutineScope = rememberCoroutineScope()

        fun triggerHaptic() {
            if (settings.hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
        }
        var lastRingerMode by remember { mutableStateOf(RingerMode.RING) }
        LaunchedEffect(activeRingerMode) {
            if (activeRingerMode != null) {
                lastRingerMode = activeRingerMode!!
            }
        }
        val displayRingerMode = activeRingerMode ?: lastRingerMode
        var lastAirplaneMode by remember { mutableStateOf(false) }
        LaunchedEffect(activeAirplaneMode) {
            if (activeAirplaneMode != null) {
                lastAirplaneMode = activeAirplaneMode!!
            }
        }
        val displayAirplaneMode = activeAirplaneMode ?: lastAirplaneMode

        val idleBounceY = remember { Animatable(0f) }
        val idleBounceScale = remember { Animatable(1f) }

        val serviceDisplayRotation by IslandStateManager.displayRotation.collectAsState()
        if (!presentation.allowed) {
            return@CompositionLocalProvider
        }

        val currentMedia = media
        val currentLyrics by LyricsManager.currentLyrics.collectAsState()
        val hasAvailableLyrics = settings.showMediaLyrics && currentLyrics.isNotEmpty()
        val privateLabel = stringResource(R.string.quick_tools_private_notification)
        val currentNotif = displayIslandNotification(notification, presentation.redactPrivateContent, privateLabel) ?: installationPreview
        val currentProgress = displayIslandNotification(progressNotification, presentation.redactPrivateContent, privateLabel)
        val mediaArt = currentMedia?.albumArt ?: currentMedia?.appIcon
        val mediaAccentColor = remember(mediaArt) { extractMediaAccentColor(mediaArt) }
        val blurredMediaArt =
            remember(mediaArt, settings.blurredAlbumArtBackground) {
                if (settings.blurredAlbumArtBackground && mediaArt != null) {
                    createBlurredBitmap(mediaArt)
                } else {
                    null
                }
            }
        val isCall = presentation.call
        val isRecording = presentation.recording
        val selectedClock = presentation.clock
        val localClock = selectedClock?.takeUnless { it == ClockTarget.EXTERNAL_TIMER }
        val showClockDuo = showExpandedClockDuo(selectedClock, lapStopwatch.active, rememberClockDuoEnabled().value)
        val isTimer = selectedClock != null
        val isCharging = presentation.temporaryCharging
        val isUnlock = presentation.unlock
        val isBluetooth = presentation.bluetooth
        val isRingerMode = presentation.ringer
        val isAirplaneMode = presentation.airplane

        var lastClipboardTimestamp by remember { mutableStateOf<Long?>(null) }
        LaunchedEffect(activeClipboardEvent) {
            if (activeClipboardEvent != null) {
                lastClipboardTimestamp = activeClipboardEvent
            }
        }
        val displayClipboardTimestamp = activeClipboardEvent ?: lastClipboardTimestamp
        val isClipboard = presentation.clipboard

        var lastTaskConfirmation by remember { mutableStateOf<IslandStateManager.TaskConfirmation?>(null) }
        LaunchedEffect(activeTaskConfirmation) {
            if (activeTaskConfirmation != null) {
                lastTaskConfirmation = activeTaskConfirmation
            }
        }
        val displayTaskConfirmation = activeTaskConfirmation ?: lastTaskConfirmation
        val isTaskConfirmation = presentation.taskConfirmation

        fun expandedActivity(
            priority: IslandPriority,
            notification: com.droidisland.app.model.NotificationInfo?,
        ): ExpandedActivity =
            when (priority) {
                IslandPriority.CALL -> {
                    ExpandedActivity.Call(activeCall)
                }

                IslandPriority.SCREEN_RECORDING -> {
                    ExpandedActivity.Recording(recording)
                }

                IslandPriority.TIMER -> {
                    localClock?.let {
                        ExpandedActivity.Clock(it, showClockDuo)
                    } ?: ExpandedActivity.Timer(activeTimer)
                }

                IslandPriority.POP_NOTIFICATION -> {
                    ExpandedActivity.Notification(notification, settings.notificationMaxLines)
                }

                IslandPriority.CHARGING -> {
                    ExpandedActivity.Charging(charging)
                }

                IslandPriority.PROGRESS -> {
                    ExpandedActivity.Progress(notification)
                }

                IslandPriority.MEDIA -> {
                    ExpandedActivity.Media(
                        currentMedia,
                        settings.spinningAlbumArt,
                        settings.wavyProgressBar,
                        settings.showMediaLyrics,
                        settings.mediaControlAlignment,
                        settings.mediaLayersOrder,
                        settings.mediaControlsScale,
                        settings.mediaLyricsScale,
                    )
                }

                IslandPriority.FLASHLIGHT -> {
                    ExpandedActivity.Flashlight(flashlightLevel)
                }

                IslandPriority.FPS -> {
                    ExpandedActivity.Fps(fpsInfo)
                }

                IslandPriority.RAM -> {
                    ExpandedActivity.Ram(ramInfo)
                }

                IslandPriority.WEATHER -> {
                    ExpandedActivity.Weather(weatherInfo)
                }

                IslandPriority.NETWORK_SPEED -> {
                    ExpandedActivity.NetworkSpeed(networkSpeedInfo)
                }

                IslandPriority.ALARM -> {
                    ExpandedActivity.Alarm(alarmInfo)
                }

                IslandPriority.IDLE -> {
                    ExpandedActivity.Idle
                }
            }
        fun launchTarget(
            priority: IslandPriority?,
            notificationPayload: com.droidisland.app.model.NotificationInfo? =
                when (priority) {
                    IslandPriority.POP_NOTIFICATION -> currentNotif
                    IslandPriority.PROGRESS -> currentProgress
                    else -> null
                },
        ): PriorityLaunchTarget? =
            when (priority) {
                IslandPriority.IDLE -> PriorityLaunchTarget.QuickTools
                IslandPriority.CALL -> PriorityLaunchTarget.App(activeCall.packageName, activeCall.contentIntent)
                IslandPriority.TIMER ->
                    if (localClock != null) {
                        PriorityLaunchTarget.Expand(IslandPriority.TIMER)
                    } else {
                        IslandStateManager.activeTimerState.value.takeIf { it.isActive }?.let {
                            PriorityLaunchTarget.App(it.packageName.ifBlank { null }, it.contentIntent)
                        }
                    }

                IslandPriority.POP_NOTIFICATION ->
                    if (IslandStateManager.conversations.value.size > 1) {
                        PriorityLaunchTarget.Expand(IslandPriority.POP_NOTIFICATION)
                    } else {
                        notificationContentRequest(
                            notificationPayload, NotificationCardKind.NOTIFICATION,
                            NotificationOpenOrder.APP_FIRST, dismissOnAccepted = true,
                        )?.let { PriorityLaunchTarget.Notification(it) }
                    }

                IslandPriority.PROGRESS ->
                    notificationContentRequest(
                        notificationPayload, NotificationCardKind.PROGRESS, NotificationOpenOrder.APP_FIRST,
                    )?.let { PriorityLaunchTarget.Notification(it) }

                IslandPriority.MEDIA ->
                    currentMedia?.let { PriorityLaunchTarget.App(it.packageName, it.sessionActivity) }

                IslandPriority.FPS -> PriorityLaunchTarget.SystemSettings.DISPLAY
                IslandPriority.NETWORK_SPEED -> PriorityLaunchTarget.SystemSettings.WIFI
                else -> null
            }

        val alarmCompactLabel =
            if (settings.alarmCompactCountdown) {
                alarmInfo?.remainingMinutes?.let { alarmCountdownText(it, compact = true) }
            } else {
                null
            }

        val isFps = presentation.fps
        val isRam = presentation.ram
        val isWeather = presentation.weather
        val isNetworkSpeed = presentation.networkSpeed
        val hasPersistent = presentation.hasPersistent
        val isOccupied = presentation.occupied

        val activitySelection =
            IslandActivitySelection(
                settings = settings,
                presentation = presentation,
                installationPreview = installationPreview != null,
                navigationProgress = progressNotification?.isNavigation == true,
                popIn = isPopIn,
            )

        val multiEntries =
            activitySelection.multiPriorities.flatMap { priority ->
                if (priority == IslandPriority.PROGRESS) {
                    val visibleProgress =
                        progressActivities
                            .mapNotNull { item ->
                                displayIslandNotification(item, presentation.redactPrivateContent, privateLabel)
                            }.ifEmpty { listOfNotNull(currentProgress) }
                    visibleProgress.distinctBy { it.key }.map { item ->
                        MultiActivityEntry("progress:${item.key}", priority, item)
                    }
                } else {
                    listOf(
                        MultiActivityEntry(
                            priority.name,
                            priority,
                            if (priority == IslandPriority.POP_NOTIFICATION) currentNotif else null,
                        ),
                    )
                }
            }
        val multiMode =
            activitySelection.useMultiMode(
                multiEntries.size,
                multiEntries.count { it.priority == IslandPriority.PROGRESS },
            )
        val multiCompact = multiMode && settings.showDualActivityInCompact
        var selectedMultiId by remember { mutableStateOf<String?>(null) }

        val activeCount = activitySelection.orderedPriorities.size
        val isDual = activitySelection.dual
        val isCompactDual = isDual && settings.showDualActivityInCompact
        val speed = settings.animationSpeed.coerceIn(0.5f, 2.0f)
        val speedSq = speed * speed

        val primaryPriority = activitySelection.primary
        val secondaryPriority = activitySelection.secondary

        var isSwappedCompactActivities by remember { mutableStateOf(false) }
        var isSwapMerging by remember { mutableStateOf(false) }
        var isSwappingActivities by remember { mutableStateOf(false) }
        val bubbleSwapScale = remember { Animatable(1f) }
        val swapContentAlpha = remember { Animatable(1f) }

        LaunchedEffect(secondaryPriority) {
            if (secondaryPriority == null) {
                isSwappedCompactActivities = false
                isSwapMerging = false
                isSwappingActivities = false
            }
        }

        val (compactPrimaryPriority, compactSecondaryPriority) =
            compactActivityPriorities(primaryPriority, secondaryPriority, isCompactDual, isSwappedCompactActivities)

        fun compactActivity(
            priority: IslandPriority?,
            ordinaryNotification: com.droidisland.app.model.NotificationInfo? = currentNotif,
            progressNotification: com.droidisland.app.model.NotificationInfo? = currentProgress,
        ): CompactActivity =
            when (priority) {
                IslandPriority.CALL -> CompactActivity.Call(activeCall.durationSeconds)
                IslandPriority.SCREEN_RECORDING -> CompactActivity.Recording(recording.durationSeconds)
                IslandPriority.TIMER -> compactTimerActivity(localClock, activeTimer)
                IslandPriority.POP_NOTIFICATION,
                IslandPriority.PROGRESS,
                -> compactNotificationActivity(priority, ordinaryNotification, progressNotification)
                IslandPriority.MEDIA -> CompactActivity.Media(mediaArt, currentMedia?.isPlaying == true, settings.spinningAlbumArt)
                IslandPriority.FLASHLIGHT -> CompactActivity.Flashlight
                IslandPriority.CHARGING -> CompactActivity.Charging(charging?.wattage)
                IslandPriority.FPS -> CompactActivity.Fps(fpsInfo.fps, fpsInfo.isSmooth)
                IslandPriority.RAM -> CompactActivity.Ram(ramInfo.usedPercent)
                IslandPriority.WEATHER -> CompactActivity.Weather(weatherInfo.condition, weatherInfo.temperatureC)
                IslandPriority.NETWORK_SPEED -> CompactActivity.NetworkSpeed(networkSpeedInfo.isWifi, networkSpeedInfo.downloadSpeedFormatted)
                IslandPriority.ALARM -> CompactActivity.Alarm(alarmCompactLabel ?: alarmInfo?.formattedTime.orEmpty())
                IslandPriority.IDLE, null -> CompactActivity.Idle
            }

        fun triggerSwapActivities() {
            if (!isCompactDual || secondaryPriority == null || isSwappingActivities) return
            triggerHaptic()
            coroutineScope.launch {
                isSwappingActivities = true
                isSwapMerging = true
                launch {
                    bubbleSwapScale.animateTo(
                        0.7f,
                        animationSpec = tween((140 / speed).toInt().coerceAtLeast(50), easing = FastOutSlowInEasing),
                    )
                }
                delay((150L / speed).toLong().coerceAtLeast(60L))

                swapContentAlpha.animateTo(0f, animationSpec = tween((60 / speed).toInt().coerceAtLeast(30)))
                isSwappedCompactActivities = !isSwappedCompactActivities
                swapContentAlpha.animateTo(1f, animationSpec = tween((80 / speed).toInt().coerceAtLeast(40)))

                isSwapMerging = false
                launch {
                    bubbleSwapScale.animateTo(
                        1f,
                        animationSpec =
                            spring(
                                dampingRatio = settings.splitDamping,
                                stiffness =
                                    settings.splitStiffness * speedSq,
                            ),
                    )
                }
                delay((350L / speed).toLong().coerceAtLeast(120L))
                isSwappingActivities = false
            }
        }

        // Dynamic non-customizable outline colors (around 15% opacity):
        val greenCallOutline = Color(0xFF30D158).copy(alpha = 0.15f)
        val redRecordingOutline = Color(0xFFFF3B30).copy(alpha = 0.15f)
        val defaultTaskOutline = Color.White.copy(alpha = 0.15f)
        val mediaOutline =
            if (mediaAccentColor != Color.Transparent) {
                mediaAccentColor.copy(alpha = 0.15f)
            } else {
                defaultTaskOutline
            }
        val flashlightOutline = Color.White.copy(alpha = 0.25f)

        // Card 1 (Main Island):
        val primaryOutlineColor =
            when {
                isCharging -> defaultTaskOutline
                compactPrimaryPriority == IslandPriority.CALL -> greenCallOutline
                compactPrimaryPriority == IslandPriority.SCREEN_RECORDING -> redRecordingOutline
                compactPrimaryPriority == IslandPriority.MEDIA -> mediaOutline
                compactPrimaryPriority == IslandPriority.FLASHLIGHT -> flashlightOutline
                compactPrimaryPriority == IslandPriority.CHARGING -> defaultTaskOutline
                else -> defaultTaskOutline
            }

        // Card 2 / Auxiliary Bubble (Secondary Island):
        val secondaryOutlineColor =
            when {
                compactSecondaryPriority == IslandPriority.CALL -> greenCallOutline
                compactSecondaryPriority == IslandPriority.SCREEN_RECORDING -> redRecordingOutline
                compactSecondaryPriority == IslandPriority.MEDIA -> mediaOutline
                compactSecondaryPriority == IslandPriority.FLASHLIGHT -> flashlightOutline
                compactSecondaryPriority == IslandPriority.CHARGING -> defaultTaskOutline
                else -> defaultTaskOutline
            }

        // Animation Specs (dynamically scaled by settings.animationSpeed):
        val sizeAnimSpecDp =
            when {
                isCharging || isUnlock || isBluetooth || isRingerMode || isAirplaneMode || isClipboard || isTaskConfirmation -> {
                    spring<androidx.compose.ui.unit.Dp>(
                        dampingRatio = settings.appearDamping,
                        stiffness = settings.appearStiffness * speedSq,
                    )
                }

                isExpanded -> {
                    spring<androidx.compose.ui.unit.Dp>(
                        dampingRatio = settings.expandDamping,
                        stiffness = settings.expandStiffness * speedSq,
                    )
                }

                else -> {
                    tween<androidx.compose.ui.unit.Dp>(
                        durationMillis = (190 / speed).roundToInt(),
                        easing = CubicBezierEasing(0.28f, 0.0f, 0.20f, 1.0f),
                    )
                }
            }

        val sizeAnimSpecFloat =
            when {
                isCharging || isUnlock || isBluetooth || isRingerMode || isAirplaneMode || isClipboard || isTaskConfirmation -> {
                    spring<Float>(
                        dampingRatio = settings.appearDamping,
                        stiffness = settings.appearStiffness * speedSq,
                    )
                }

                isExpanded -> {
                    spring<Float>(
                        dampingRatio = settings.expandDamping,
                        stiffness = settings.expandStiffness * speedSq,
                    )
                }

                else -> {
                    tween<Float>(
                        durationMillis = (190 / speed).roundToInt(),
                        easing = CubicBezierEasing(0.28f, 0.0f, 0.20f, 1.0f),
                    )
                }
            }

        val positionAnimSpecDp =
            if (isExpanded) {
                spring<androidx.compose.ui.unit.Dp>(
                    dampingRatio = settings.expandDamping,
                    stiffness = settings.expandStiffness * speedSq,
                )
            } else {
                tween<androidx.compose.ui.unit.Dp>(
                    durationMillis = (200 / speed).roundToInt(),
                    easing = CubicBezierEasing(0.28f, 0.0f, 0.20f, 1.0f),
                )
            }

        // Dedicated spec for compact pill width:
        // When expanding: crisp spring shrinking into 0 width without overshoot
        // When emerging back: subtle horizontal bounce of a few pixels (dampingRatio = 0.63f)!
        val compactPillWidthAnimSpec =
            if (isExpanded) {
                spring<androidx.compose.ui.unit.Dp>(
                    dampingRatio = 0.82f,
                    stiffness = 380f * speedSq,
                )
            } else {
                spring<androidx.compose.ui.unit.Dp>(
                    dampingRatio = settings.splitDamping,
                    stiffness = settings.splitStiffness * speedSq,
                )
            }

        val expandProgress by animateFloatAsState(
            targetValue = if (isExpanded && !isCharging && !isUnlock && !isBluetooth && !isRingerMode) 1f else 0f,
            animationSpec = sizeAnimSpecFloat,
            label = "expandProgress",
        )

        val chargingContentAlpha by animateFloatAsState(
            targetValue = if (isCharging) 1f else 0f,
            animationSpec = tween(durationMillis = (130 / speed).roundToInt(), easing = FastOutSlowInEasing),
            label = "chargingContentAlpha",
        )

        val unlockContentAlpha by animateFloatAsState(
            targetValue = if (isUnlock) 1f else 0f,
            animationSpec = tween(durationMillis = (130 / speed).roundToInt(), easing = FastOutSlowInEasing),
            label = "unlockContentAlpha",
        )

        val (unlockCheckmarkAlphaState, unlockCheckmarkScaleState) =
            rememberSecondaryIconReveal(isUnlock, speed, 110L, "unlockCheckmark")
        val unlockCheckmarkAlpha by unlockCheckmarkAlphaState
        val unlockCheckmarkScale by unlockCheckmarkScaleState

        val bluetoothContentAlpha by animateFloatAsState(
            targetValue = if (isBluetooth) 1f else 0f,
            animationSpec = tween(durationMillis = (130 / speed).roundToInt(), easing = FastOutSlowInEasing),
            label = "bluetoothContentAlpha",
        )

        val (bluetoothCheckmarkAlphaState, bluetoothCheckmarkScaleState) =
            rememberSecondaryIconReveal(isBluetooth, speed, 110L, "bluetoothCheckmark")
        val bluetoothCheckmarkAlpha by bluetoothCheckmarkAlphaState
        val bluetoothCheckmarkScale by bluetoothCheckmarkScaleState

        // Ringer Mode (Silent, Vibrate, Ring) animations:
        val ringerContentAlpha by animateFloatAsState(
            targetValue = if (isRingerMode) 1f else 0f,
            animationSpec = tween(durationMillis = (130 / speed).roundToInt(), easing = FastOutSlowInEasing),
            label = "ringerContentAlpha",
        )

        val (ringerSecondaryAlphaState, ringerSecondaryScaleState) =
            rememberSecondaryIconReveal(isRingerMode, speed, 110L, "ringerSecondary")
        val ringerSecondaryAlpha by ringerSecondaryAlphaState
        val ringerSecondaryScale by ringerSecondaryScaleState

        val bellShakeRotation = remember { Animatable(0f) }

        LaunchedEffect(isRingerMode, activeRingerMode) {
            if (isRingerMode && activeRingerMode == RingerMode.RING) {
                launch {
                    if (settings.hapticsEnabled) {
                        try {
                            val vibrator =
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                                    vm?.defaultVibrator
                                } else {
                                    @Suppress("DEPRECATION")
                                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                                }
                            if (vibrator != null && vibrator.hasVibrator()) {
                                val timings = longArrayOf(0, 25, 100, 25, 100, 25)
                                val amplitudes = intArrayOf(0, 180, 0, 200, 0, 220)
                                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
                            } else {
                                for (i in 0 until 3) {
                                    if (i > 0) delay(100)
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                }
                            }
                        } catch (_: Throwable) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                    }
                }
                bellShakeRotation.snapTo(0f)
                val animDuration = (1000 / speed).roundToInt()
                val rotSpec =
                    keyframes<Float> {
                        durationMillis = animDuration
                        0f at 0 using FastOutSlowInEasing
                        -24f at (animDuration * 0.06f).roundToInt() using FastOutSlowInEasing
                        24f at (animDuration * 0.13f).roundToInt() using FastOutSlowInEasing
                        -18f at (animDuration * 0.22f).roundToInt() using FastOutSlowInEasing
                        14f at (animDuration * 0.33f).roundToInt() using FastOutSlowInEasing
                        -10f at (animDuration * 0.46f).roundToInt() using FastOutSlowInEasing
                        6f at (animDuration * 0.60f).roundToInt() using FastOutSlowInEasing
                        -3f at (animDuration * 0.75f).roundToInt() using FastOutSlowInEasing
                        1f at (animDuration * 0.88f).roundToInt() using FastOutSlowInEasing
                        0f at animDuration using FastOutSlowInEasing
                    }
                bellShakeRotation.animateTo(0f, animationSpec = rotSpec)
            } else {
                bellShakeRotation.snapTo(0f)
            }
        }

        val vibrateShakeOffset = remember { Animatable(0f) }
        LaunchedEffect(isRingerMode, activeRingerMode) {
            if (isRingerMode && activeRingerMode == RingerMode.VIBRATE) {
                vibrateShakeOffset.snapTo(0f)
                val vibDuration = (600 / speed).roundToInt()
                val vibSpec =
                    keyframes<Float> {
                        durationMillis = vibDuration
                        0f at 0 using FastOutSlowInEasing
                        -3f at (vibDuration * 0.08f).roundToInt() using FastOutSlowInEasing
                        3f at (vibDuration * 0.16f).roundToInt() using FastOutSlowInEasing
                        -3f at (vibDuration * 0.25f).roundToInt() using FastOutSlowInEasing
                        3f at (vibDuration * 0.35f).roundToInt() using FastOutSlowInEasing
                        -2f at (vibDuration * 0.48f).roundToInt() using FastOutSlowInEasing
                        2f at (vibDuration * 0.62f).roundToInt() using FastOutSlowInEasing
                        -1f at (vibDuration * 0.78f).roundToInt() using FastOutSlowInEasing
                        0f at vibDuration using FastOutSlowInEasing
                    }
                vibrateShakeOffset.animateTo(0f, animationSpec = vibSpec)
            } else {
                vibrateShakeOffset.snapTo(0f)
            }
        }

        val chargingPct = charging?.percentage ?: 0
        val targetChargingFraction = if (isCharging) (chargingPct.toFloat() / 100f).coerceIn(0f, 1f) else 0f
        val animatedChargingProgress by animateFloatAsState(
            targetValue = targetChargingFraction,
            animationSpec =
                if (isCharging) {
                    tween(
                        durationMillis = (750 / speed).roundToInt(),
                        delayMillis = (60 / speed).roundToInt(),
                        easing = FastOutSlowInEasing,
                    )
                } else {
                    tween(
                        durationMillis = (150 / speed).roundToInt(),
                        easing = FastOutLinearInEasing,
                    )
                },
            label = "chargingProgress",
        )

        val taskConfirmationAlpha by animateFloatAsState(
            targetValue = if (isTaskConfirmation) 1f else 0f,
            animationSpec = tween(durationMillis = (130 / speed).roundToInt(), easing = FastOutSlowInEasing),
            label = "taskConfirmationAlpha",
        )

        val clipboardContentAlpha by animateFloatAsState(
            targetValue = if (isClipboard) 1f else 0f,
            animationSpec = tween(durationMillis = (130 / speed).roundToInt(), easing = FastOutSlowInEasing),
            label = "clipboardContentAlpha",
        )

        // Airplane Mode animations:
        val airplaneContentAlpha by animateFloatAsState(
            targetValue = if (isAirplaneMode) 1f else 0f,
            animationSpec = tween(durationMillis = (130 / speed).roundToInt(), easing = FastOutSlowInEasing),
            label = "airplaneContentAlpha",
        )

        val (airplaneSecondaryAlphaState, airplaneSecondaryScaleState) =
            rememberSecondaryIconReveal(isAirplaneMode, speed, 100L, "airplaneSecondary")
        val airplaneSecondaryAlpha by airplaneSecondaryAlphaState
        val airplaneSecondaryScale by airplaneSecondaryScaleState

        val airplaneFlightProgress = remember { Animatable(0f) }
        LaunchedEffect(isAirplaneMode, activeAirplaneMode) {
            if (isAirplaneMode && activeAirplaneMode != null) {
                airplaneFlightProgress.snapTo(0f)
                airplaneFlightProgress.animateTo(
                    targetValue = 1f,
                    animationSpec =
                        if (activeAirplaneMode == true) {
                            tween(durationMillis = (500 / speed).roundToInt(), easing = FastOutSlowInEasing)
                        } else {
                            tween(durationMillis = (450 / speed).roundToInt(), easing = FastOutLinearInEasing)
                        },
                )
            }
        }

        val teardropEarRadius = if (settings.isTeardropCutout) 11.dp else 0.dp
        var mainPillRect by remember { mutableStateOf<android.graphics.Rect?>(null) }
        var auxBubbleRect by remember { mutableStateOf<android.graphics.Rect?>(null) }
        LaunchedEffect(multiCompact) {
            if (multiCompact) {
                mainPillRect = null
                auxBubbleRect = null
            }
        }
        LaunchedEffect(isCompactDual, multiCompact) {
            if (!multiCompact && !isCompactDual && auxBubbleRect != null) {
                auxBubbleRect = null
                onCompactRectsChange(listOfNotNull(mainPillRect))
            }
        }
        val isCallActive = isCall && primaryPriority == IslandPriority.CALL
        val isRecordingActive = isRecording && primaryPriority == IslandPriority.SCREEN_RECORDING
        val isTimerActive = isTimer && primaryPriority == IslandPriority.TIMER
        val isFpsActive = isFps && primaryPriority == IslandPriority.FPS
        val isRamActive = isRam && primaryPriority == IslandPriority.RAM
        val isWeatherActive = isWeather && primaryPriority == IslandPriority.WEATHER
        val isNetworkSpeedActive = isNetworkSpeed && primaryPriority == IslandPriority.NETWORK_SPEED

        val isSideCutout = settings.isLeftCutout || settings.isRightCutout
        val callIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(104.dp, 190.dp)
            } else {
                (75.dp + (settings.widthDp * 0.35f).dp).coerceIn(116.dp, 190.dp) + (teardropEarRadius * 2f)
            }
        val recordingIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(98.dp, 190.dp)
            } else {
                (75.dp + (settings.widthDp * 0.35f).dp).coerceIn(116.dp, 190.dp) + (teardropEarRadius * 2f)
            }
        val chargingIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(124.dp, 215.dp)
            } else {
                (115.dp + (settings.widthDp * 0.35f).dp).coerceIn(156.dp, 215.dp) + (teardropEarRadius * 2f)
            }
        val unlockIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(94.dp, 180.dp)
            } else {
                (settings.widthDp * 0.82f).dp.coerceAtLeast(96.dp) + (teardropEarRadius * 2f)
            }
        val ringerIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(114.dp, 200.dp)
            } else {
                (110.dp + (settings.widthDp * 0.35f).dp).coerceIn(150.dp, 205.dp) + (teardropEarRadius * 2f)
            }
        val airplaneIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(98.dp, 190.dp)
            } else {
                (105.dp + (settings.widthDp * 0.35f).dp).coerceIn(148.dp, 200.dp) + (teardropEarRadius * 2f)
            }
        val taskConfirmationIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(96.dp, 190.dp)
            } else {
                (115.dp + (settings.widthDp * 0.35f).dp).coerceIn(150.dp, 205.dp) + (teardropEarRadius * 2f)
            }
        val clipboardIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(96.dp, 190.dp)
            } else {
                (115.dp + (settings.widthDp * 0.35f).dp).coerceIn(150.dp, 205.dp) + (teardropEarRadius * 2f)
            }
        val fpsIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(90.dp, 190.dp)
            } else {
                (75.dp + (settings.widthDp * 0.35f).dp).coerceIn(120.dp, 195.dp) + (teardropEarRadius * 2f)
            }
        val ramIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(90.dp, 190.dp)
            } else {
                (75.dp + (settings.widthDp * 0.35f).dp).coerceIn(120.dp, 195.dp) + (teardropEarRadius * 2f)
            }
        val weatherIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(90.dp, 185.dp)
            } else {
                (70.dp + (settings.widthDp * 0.35f).dp).coerceIn(102.dp, 185.dp) + (teardropEarRadius * 2f)
            }
        val networkSpeedIslandWidth =
            if (isSideCutout) {
                settings.widthDp.dp.coerceIn(116.dp, 205.dp)
            } else {
                (85.dp + (settings.widthDp * 0.35f).dp).coerceIn(132.dp, 205.dp) + (teardropEarRadius * 2f)
            }

        val minDualCenter =
            when (compactPrimaryPriority) {
                IslandPriority.NETWORK_SPEED -> 114.dp
                IslandPriority.FPS, IslandPriority.RAM -> 108.dp
                IslandPriority.CHARGING -> 112.dp
                IslandPriority.CALL, IslandPriority.SCREEN_RECORDING, IslandPriority.TIMER -> 104.dp
                IslandPriority.WEATHER -> 98.dp
                IslandPriority.ALARM -> 98.dp
                else -> 96.dp
            }
        val minDualLeft =
            when (compactPrimaryPriority) {
                IslandPriority.NETWORK_SPEED -> 116.dp
                IslandPriority.CHARGING -> 120.dp
                IslandPriority.CALL -> 104.dp
                IslandPriority.SCREEN_RECORDING, IslandPriority.TIMER -> 98.dp
                IslandPriority.FPS, IslandPriority.RAM -> 90.dp
                IslandPriority.WEATHER -> 90.dp
                IslandPriority.ALARM -> 98.dp
                else -> 92.dp
            }

        val bubbleSize = settings.heightDp.dp
        val dualMainShiftLeft = if (!isSideCutout) (-1).dp else 0.dp
        // Dual activity compact main pill width: clamped at a safe squash floor individually tailored per indicator
        // so indicators like call timer, recording timer, fps, weather, and wifi speed never get squashed.
        val compactMainFull =
            if (isSideCutout) {
                MultiActivitySlots.legacyWidth(settings.widthDp.toFloat(), minDualLeft.value, 190f).dp
            } else {
                MultiActivitySlots.legacyWidth(settings.widthDp.toFloat(), minDualCenter.value, 160f).dp
            }
        val compactMainHalf = compactMainFull / 2f
        val compactSurfaceColor = Color(islandSurfacePalette(settings).top)

        // Minimised Island Pill: sits docked at settings.topOffsetDp.dp (or flush at 0.dp in Tear-drop mode).
        // When expanding, it animates from its compact width down to 0.dp.
        // When minimising, it animates from 0.dp back to its compact width.
        val targetCompactWidth =
            when {
                !presentation.compactPill -> {
                    0.dp
                }

                isExpanded -> {
                    0.dp
                }

                // Shrinks horizontally into 0 width while card expands!
                isCharging || (!isCompactDual && primaryPriority == IslandPriority.CHARGING) -> {
                    chargingIslandWidth
                }

                isTaskConfirmation -> {
                    taskConfirmationIslandWidth
                }

                isRingerMode -> {
                    ringerIslandWidth
                }

                isAirplaneMode -> {
                    airplaneIslandWidth
                }

                isClipboard -> {
                    clipboardIslandWidth
                }

                isUnlock || isBluetooth -> {
                    unlockIslandWidth
                }

                isCompactDual && !isSwapMerging -> {
                    compactMainFull + (teardropEarRadius * 2f)
                }

                isCallActive -> {
                    callIslandWidth
                }

                isRecordingActive -> {
                    recordingIslandWidth
                }

                isTimerActive -> {
                    recordingIslandWidth
                }

                isNetworkSpeedActive -> {
                    networkSpeedIslandWidth
                }

                isFpsActive -> {
                    fpsIslandWidth
                }

                isRamActive -> {
                    ramIslandWidth
                }

                isWeatherActive -> {
                    weatherIslandWidth
                }

                isOccupied || hasPersistent -> {
                    if (isSideCutout) {
                        val minWidth = if (primaryPriority == IslandPriority.MEDIA) 92.dp else settings.heightDp.dp
                        settings.widthDp.dp.coerceAtLeast(minWidth)
                    } else {
                        settings.widthDp.dp.coerceAtLeast(80.dp) + (teardropEarRadius * 2f)
                    }
                }

                else -> {
                    if (isSideCutout) {
                        settings.widthDp.dp.coerceAtLeast(settings.heightDp.dp)
                    } else {
                        settings.widthDp.dp.coerceAtLeast(80.dp) + (teardropEarRadius * 2f)
                    }
                }
            }

        // Expanded Cards: Card 1 (and Card 2 if dual mode).
        // When expanded, Card 1 slides down to (settings.topOffsetDp + 52).dp, widening to 340.dp * scale.
        // When minimising, Card 1 shrinks back to 0.dp width (transitioning into the small circle at the punch hole) as it slides back up.
        val portraitScreenWidthDp = minOf(configuration.screenWidthDp, configuration.screenHeightDp).dp
        val portraitScreenHeightDp = maxOf(configuration.screenWidthDp, configuration.screenHeightDp).dp
        val screenWidth = portraitScreenWidthDp
        var card1SizeExpanded by remember { mutableStateOf(false) }
        val expandedCardFullWidth = (340.dp * settings.expandedScale).coerceAtMost(screenWidth - 16.dp)
        val targetCard1Width =
            when {
                card1SizeExpanded && isExpanded && !isCharging && !isUnlock && !isBluetooth && !isRingerMode && !isAirplaneMode &&
                    !isClipboard &&
                    !isTaskConfirmation -> {
                    expandedCardFullWidth
                }

                isExpanded && !isCharging && !isUnlock && !isBluetooth && !isRingerMode && !isAirplaneMode && !isClipboard &&
                    !isTaskConfirmation -> {
                    (
                        settings.heightDp *
                            1.35f
                    ).dp
                }

                else -> {
                    0.dp
                }
            }

        val notifText = currentNotif?.text ?: ""
        val isLongNotif = notifText.length > 55 || notifText.contains('\n')
        val notifExtraHeight = ((settings.notificationMaxLines - 2).coerceAtLeast(0) * 18).dp
        val notifBaseHeight =
            (if (conversations.size > 1) 44.dp else 0.dp) +
                when {
                    isKeyboardFocused -> 188.dp + notifExtraHeight
                    isLongNotif -> 168.dp + notifExtraHeight
                    else -> 144.dp + notifExtraHeight
                }

        val expandedCard1FullHeight =
            expandedCardHeightDp(
                priority = primaryPriority,
                scale = settings.expandedScale,
                notificationBaseDp = notifBaseHeight.value,
                showClockDuo = showClockDuo,
                stopwatch = localClock == ClockTarget.STOPWATCH,
                hasLyrics = hasAvailableLyrics,
                primaryCard = true,
            ).dp
        val targetCard1Height = if (card1SizeExpanded && isExpanded) expandedCard1FullHeight else settings.heightDp.dp

        val targetCornerRadius =
            when {
                card1SizeExpanded && isExpanded && !isCharging && !isUnlock && !isBluetooth && !isRingerMode -> 28.dp
                else -> settings.cornerRadiusDp.dp
            }

        fun getExpandedHeightForPriority(priority: IslandPriority?): Dp =
            expandedCardHeightDp(
                priority = priority,
                scale = settings.expandedScale,
                notificationBaseDp = notifBaseHeight.value,
                showClockDuo = showClockDuo,
                stopwatch = localClock == ClockTarget.STOPWATCH,
                hasLyrics = hasAvailableLyrics,
                primaryCard = false,
            ).dp

        val leftCutoutAnchorCenterX = (-screenWidth / 2f) + 28.dp + settings.horizontalOffsetDp.dp
        val rightCutoutAnchorCenterX = (screenWidth / 2f) - 28.dp + settings.horizontalOffsetDp.dp
        val pillOriginX =
            when {
                settings.isLeftCutout -> leftCutoutAnchorCenterX
                settings.isRightCutout -> rightCutoutAnchorCenterX
                else -> settings.horizontalOffsetDp.dp
            }
        val pillOriginY = if (settings.isTeardropCutout) 0.dp else settings.topOffsetDp.dp
        val compactPillHeightDp =
            if (settings.isTeardropCutout) {
                settings.heightDp.dp + (settings.topOffsetDp.dp * 0.25f)
            } else {
                settings.heightDp.dp
            }
        val densityForScreen = LocalDensity.current
        val displayRotation =
            remember(configuration, serviceDisplayRotation) {
                serviceDisplayRotation.takeIf {
                    !isLandscape || it == android.view.Surface.ROTATION_90 || it == android.view.Surface.ROTATION_270
                } ?: runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        view.display?.rotation ?: serviceDisplayRotation
                    } else {
                        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager
                        @Suppress("DEPRECATION")
                        wm?.defaultDisplay?.rotation ?: serviceDisplayRotation
                    }
                }.getOrDefault(serviceDisplayRotation)
            }
        val isRotated270 = isLandscape && displayRotation == android.view.Surface.ROTATION_270

        val (fullScreenWidthDp, fullScreenHeightDp) =
            remember(configuration, displayRotation, densityForScreen) {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager
                val bounds =
                    if (wm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        wm.currentWindowMetrics.bounds
                    } else if (wm != null) {
                        val metrics = android.util.DisplayMetrics()
                        @Suppress("DEPRECATION")
                        wm.defaultDisplay?.getRealMetrics(metrics)
                        android.graphics.Rect(0, 0, metrics.widthPixels, metrics.heightPixels)
                    } else {
                        null
                    }
                if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                    with(densityForScreen) { bounds.width().toDp() to bounds.height().toDp() }
                } else {
                    configuration.screenWidthDp.dp to configuration.screenHeightDp.dp
                }
            }
        val expandedOriginX =
            if (isLandscape) {
                val pillCenterFromEdge = pillOriginY + (compactPillHeightDp / 2f)
                if (isRotated270) (fullScreenWidthDp / 2f) - pillCenterFromEdge else (-fullScreenWidthDp / 2f) + pillCenterFromEdge
            } else {
                pillOriginX
            }
        val expandedOriginY =
            if (isLandscape) {
                if (isRotated270) {
                    (fullScreenHeightDp / 2f) + pillOriginX - (settings.heightDp.dp / 2f)
                } else {
                    (fullScreenHeightDp / 2f) - pillOriginX - (settings.heightDp.dp / 2f)
                }
            } else {
                pillOriginY
            }

        val expandedCard1Y =
            when {
                isLandscape -> 16.dp
                settings.isTeardropCutout -> (settings.topOffsetDp + 44).dp
                else -> (settings.topOffsetDp + 52).dp
            }
        val cardSpacing = 10.dp

        val showSecondaryCard = !isCharging && !isUnlock && !isBluetooth && !isRingerMode && isDual && secondaryPriority != null
        val fullCard2Height = if (showSecondaryCard) getExpandedHeightForPriority(secondaryPriority) else 0.dp
        val expandedCard2Y = expandedCard1Y + expandedCard1FullHeight + cardSpacing

        // Card 2 independently emerges from the island pill: Y position moves first, then sizing blooms open!
        var card2PosExpanded by remember { mutableStateOf(false) }
        var card2SizeExpanded by remember { mutableStateOf(false) }
        LaunchedEffect(isExpanded) {
            if (isExpanded) {
                launch {
                    kotlinx.coroutines.delay((48L / speed).toLong().coerceIn(20L, 85L))
                    card1SizeExpanded = true
                }
                launch {
                    kotlinx.coroutines.delay((15L / speed).toLong().coerceAtLeast(8L))
                    card2PosExpanded = true
                    kotlinx.coroutines.delay((50L / speed).toLong().coerceIn(20L, 85L))
                    card2SizeExpanded = true
                }
            } else {
                card1SizeExpanded = false
                card2SizeExpanded = false
                card2PosExpanded = false
            }
        }

        val targetCard2X = if (card2PosExpanded && showSecondaryCard) 0.dp else expandedOriginX
        val targetCard2Y = if (card2PosExpanded && showSecondaryCard) expandedCard2Y else expandedOriginY
        val targetCard2Width =
            when {
                card2SizeExpanded && showSecondaryCard -> expandedCardFullWidth
                card2PosExpanded && showSecondaryCard -> (settings.heightDp * 1.25f).dp
                else -> 0.dp
            }
        val targetCard2Height = if (card2SizeExpanded && showSecondaryCard) fullCard2Height else settings.heightDp.dp
        val targetCard2CornerRadius = if (card2SizeExpanded && showSecondaryCard) 28.dp else settings.cornerRadiusDp.dp
        val targetCard2Alpha = if (card2PosExpanded && showSecondaryCard) 1f else 0f
        val targetCard2ContentAlpha = if (card2SizeExpanded && showSecondaryCard) 1f else 0f

        val targetDualMainShiftX =
            if (!isCharging && !isUnlock && !isBluetooth && !isRingerMode && isCompactDual && !isExpanded &&
                !isSideCutout &&
                !isSwapMerging
            ) {
                -dualMainShiftLeft
            } else {
                0.dp
            }
        val animatedDualMainShiftX by animateDpAsState(
            targetValue = targetDualMainShiftX,
            animationSpec = compactPillWidthAnimSpec,
            label = "dualMainShiftX",
        )
        val bubbleGap = 5.dp
        val restingBubbleCenterX =
            if (isSideCutout) {
                compactMainFull + bubbleGap + (bubbleSize / 2f)
            } else {
                (compactMainHalf - dualMainShiftLeft) + bubbleGap + (bubbleSize / 2f)
            }

        val shouldEmergeSecondary =
            !isCharging && !isUnlock && !isBluetooth && !isRingerMode && isCompactDual && !isExpanded && (isOccupied || hasPersistent) &&
                !isSwapMerging
        var secondaryBubbleEmerged by remember { mutableStateOf(false) }
        val bubbleEmergeDir = if (settings.isRightCutout) -1f else 1f
        val mainRecoilOffsetX = remember { Animatable(0f) }
        LaunchedEffect(shouldEmergeSecondary) {
            if (shouldEmergeSecondary) {
                kotlinx.coroutines.delay((30L / speed).toLong().coerceAtLeast(10L))
                mainRecoilOffsetX.animateTo(
                    targetValue = -bubbleEmergeDir * 7.5f,
                    animationSpec =
                        tween(
                            durationMillis = (75 / speed).roundToInt().coerceIn(35, 130),
                            easing = FastOutSlowInEasing,
                        ),
                )
                secondaryBubbleEmerged = true
                launch {
                    mainRecoilOffsetX.animateTo(
                        targetValue = 0f,
                        animationSpec =
                            spring(
                                dampingRatio = 0.54f,
                                stiffness = 430f * speedSq,
                            ),
                    )
                }
            } else {
                secondaryBubbleEmerged = false
                mainRecoilOffsetX.animateTo(
                    targetValue = 0f,
                    animationSpec =
                        spring(
                            dampingRatio = 0.85f,
                            stiffness = 380f * speedSq,
                        ),
                )
            }
        }
        val recoilDp = mainRecoilOffsetX.value.dp

        val targetBubbleOffsetX =
            when {
                secondaryBubbleEmerged && shouldEmergeSecondary -> restingBubbleCenterX
                isSideCutout -> bubbleSize / 2f
                else -> 0.dp
            }

        val bubbleOffsetAnimSpec =
            if (secondaryBubbleEmerged && shouldEmergeSecondary) {
                spring<Dp>(
                    dampingRatio = settings.splitDamping, // Slight bounce! Gently overshoots by ~3-4dp and bounces back
                    stiffness = settings.splitStiffness * speedSq,
                )
            } else {
                spring<Dp>(
                    dampingRatio = 0.85f, // Smooth retraction back inside the punch hole
                    stiffness = 380f * speedSq,
                )
            }

        val targetHorizontalOffset =
            if (isExpanded && !isCharging && !isUnlock && !isBluetooth && !isRingerMode) {
                0.dp
            } else {
                expandedOriginX
            }

        val targetTopOffset =
            if (isExpanded && !isCharging && !isUnlock && !isBluetooth && !isRingerMode) {
                expandedCard1Y
            } else {
                expandedOriginY
            }

        val animatedCompactWidth by animateDpAsState(
            targetValue = targetCompactWidth,
            animationSpec = compactPillWidthAnimSpec,
            label = "compactWidth",
        )
        val animatedCard1Width by animateDpAsState(targetValue = targetCard1Width, animationSpec = sizeAnimSpecDp, label = "card1Width")
        val animatedCard1Height by animateDpAsState(targetValue = targetCard1Height, animationSpec = sizeAnimSpecDp, label = "card1Height")
        val animatedCornerRadius by animateDpAsState(
            targetValue = targetCornerRadius,
            animationSpec = sizeAnimSpecDp,
            label = "cornerRadius",
        )
        val animatedCard2X by animateDpAsState(targetValue = targetCard2X, animationSpec = positionAnimSpecDp, label = "card2X")
        val animatedCard2Y by animateDpAsState(targetValue = targetCard2Y, animationSpec = positionAnimSpecDp, label = "card2Y")
        val animatedCard2Width by animateDpAsState(targetValue = targetCard2Width, animationSpec = sizeAnimSpecDp, label = "card2Width")
        val animatedCard2Height by animateDpAsState(targetValue = targetCard2Height, animationSpec = sizeAnimSpecDp, label = "card2Height")
        val animatedCard2CornerRadius by animateDpAsState(
            targetValue = targetCard2CornerRadius,
            animationSpec = sizeAnimSpecDp,
            label = "card2CornerRadius",
        )
        val animatedCard2Alpha by animateFloatAsState(
            targetValue = targetCard2Alpha,
            animationSpec = sizeAnimSpecFloat,
            label = "card2Alpha",
        )
        val animatedCard2ContentAlpha by animateFloatAsState(
            targetValue = targetCard2ContentAlpha,
            animationSpec = sizeAnimSpecFloat,
            label = "card2ContentAlpha",
        )
        val animatedBubbleOffsetX by animateDpAsState(
            targetValue = targetBubbleOffsetX,
            animationSpec = bubbleOffsetAnimSpec,
            label = "bubbleOffsetX",
        )
        val animatedHorizontalOffset by animateDpAsState(
            targetValue = targetHorizontalOffset,
            animationSpec = positionAnimSpecDp,
            label = "horizontalOffset",
        )
        val animatedTopOffset by animateDpAsState(targetValue = targetTopOffset, animationSpec = positionAnimSpecDp, label = "topOffset")

        val cardContainerAlpha = if (isExpanded) 1f else ((expandProgress - 0.05f) / 0.95f).coerceIn(0f, 1f)

        var card1OffsetX by remember { mutableFloatStateOf(0f) }
        var card2OffsetX by remember { mutableFloatStateOf(0f) }

        val animatedCard1OffsetX by animateFloatAsState(
            targetValue = card1OffsetX,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = 420f * speedSq),
            label = "card1OffsetX",
        )
        val animatedCard2OffsetX by animateFloatAsState(
            targetValue = card2OffsetX,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = 420f * speedSq),
            label = "card2OffsetX",
        )
        LaunchedEffect(isExpanded) {
            if (!isExpanded) {
                card1OffsetX = 0f
                card2OffsetX = 0f
            }
        }

        // Parentheses overshoot animation: curve shoots out with dynamic spring physics and settles
        val parenthesisExtraShoot = remember { Animatable(0f) }
        var wasExpanded by remember { mutableStateOf(isExpanded) }
        var wasOccupied by remember { mutableStateOf(isOccupied) }

        LaunchedEffect(isExpanded, isOccupied, settings.bubbleEffectEnabled) {
            val justMinimised = wasExpanded && !isExpanded
            val justAppeared = !wasOccupied && isOccupied && !isExpanded
            wasExpanded = isExpanded
            wasOccupied = isOccupied

            if (settings.bubbleEffectEnabled && (justMinimised || justAppeared)) {
                parenthesisExtraShoot.snapTo(0f)
                // Wait for minimised island pill to expand close to punch hole exit (~70ms at 1x speed)
                kotlinx.coroutines.delay((70L / speed).toLong().coerceAtLeast(10L))
                // Shoot outward from the main island with spring bounce and settle back to 0
                parenthesisExtraShoot.animateTo(
                    targetValue = 0f,
                    initialVelocity = 240f * speed,
                    animationSpec =
                        spring(
                            dampingRatio = 0.65f,
                            stiffness = 260f * speedSq,
                        ),
                )
            } else {
                parenthesisExtraShoot.snapTo(0f)
            }
        }

        LaunchedEffect(charging?.timestamp) {
            if (charging != null && settings.hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
        }

        val selectedExpandedPriority by IslandStateManager.expandedPriority.collectAsState()
        LaunchedEffect(isExpanded, selectedExpandedPriority, activitySelection.orderedPriorities) {
            if (isExpanded) {
                IslandStateManager.reconcileExpansion(activitySelection.orderedPriorities)
            }
        }

        val compactReady =
            !isExpanded && (isOccupied || hasPersistent) &&
                animatedCompactWidth >= (targetCompactWidth * 0.72f).coerceAtLeast(36.dp) &&
                expandProgress < 0.25f
        val compactBlurTarget = if (compactReady) 0f else 1f
        val compactBlurFraction by animateFloatAsState(
            targetValue = compactBlurTarget,
            animationSpec =
                if (compactBlurTarget == 0f) {
                    tween(durationMillis = (240 / speed).roundToInt(), easing = FastOutSlowInEasing)
                } else {
                    tween(durationMillis = (110 / speed).roundToInt(), easing = FastOutSlowInEasing)
                },
            label = "compactBlurFraction",
        )
        val compactBlurDp = (compactBlurFraction * 10f).dp

        // Completely idle and collapsed: nothing is visible on screen. Skip rendering the view hierarchy to preserve CPU & battery.
        if (visibleAlert == null && !presentation.compactPill && animatedCompactWidth <= 0.1.dp && !isExpanded &&
            expandProgress <= 0.001f
        ) {
            return@CompositionLocalProvider
        }

        val swipeToSwapModifier =
            if (!isExpanded && isCompactDual && settings.swapActivitiesOnSwipe) {
                Modifier.pointerInput(isSwappingActivities) {
                    var totalDragX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDragX = 0f },
                        onDragEnd = {
                            if (!isSwappingActivities && kotlin.math.abs(totalDragX) > 18f) {
                                triggerSwapActivities()
                            }
                            totalDragX = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            totalDragX += dragAmount
                            if (kotlin.math.abs(totalDragX) > 10f) {
                                change.consume()
                            }
                        },
                    )
                }
            } else {
                Modifier
            }

        val screenDensity = LocalDensity.current.density

        // Outer container: full touch bounds when expanded to capture outside tap, or exact bounds when minimised.
        // When in landscape, locks compact Droidisland to portrait orientation along the physical top cutout edge,
        // while expanded cards always display upright in landscape orientation at the top-center of the screen!
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            // Tap outside backdrop when expanded (active during whole expand and collapse animation)
            if (expandProgress > 0.05f) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                triggerHaptic()
                                IslandStateManager.collapse()
                            },
                )
            }

            // All active cards remain reachable when more than two activities are active.
            if (isExpanded && multiMode) {
                MultiExpandedPanel(
                    entries = multiEntries,
                    selectedId = selectedMultiId,
                    onSelectionHandled = { selectedMultiId = null },
                    settings = settings,
                    modifier =
                        Modifier
                            .offset(y = expandedCard1Y)
                            .width(expandedCardFullWidth)
                            .heightIn(
                                max =
                                    (fullScreenHeightDp - expandedCard1Y - 24.dp -
                                        (if (expandedAlert != null) 50.dp else 0.dp)).coerceAtLeast(96.dp),
                            ).navigationBarsPadding(),
                    heightForPriority = { getExpandedHeightForPriority(it) },
                    activityForEntry = { expandedActivity(it.priority, it.notification) },
                    showQuickTools = !isKeyboardFocused,
                    onCollapse = {
                        triggerHaptic()
                        IslandStateManager.collapse()
                    },
                    onOpenQuickTools = {
                        triggerHaptic()
                        if (QuickToolsActivity.open(context)) IslandStateManager.collapse()
                    },
                )
            }
            if (isExpanded && multiMode) {
                expandedAlert?.let { alert ->
                    com.droidisland.app.island.alerts.SystemAlertCapsule(
                        alert,
                        settings,
                        presentation.redactPrivateContent,
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 6.dp),
                    )
                }
            }
            // Keep the original animation and controls for one or two activities.
            if (!multiMode && (expandProgress > 0.001f || isExpanded || animatedCard2Alpha > 0.01f)) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val card1BlurTarget = if (isExpanded && expandProgress > 0.32f) 0f else 1f
                    val card1BlurFraction by animateFloatAsState(
                        targetValue = card1BlurTarget,
                        animationSpec =
                            if (card1BlurTarget == 0f) {
                                tween(durationMillis = (145 / speed).roundToInt(), easing = FastOutSlowInEasing)
                            } else {
                                tween(durationMillis = (140 / speed).roundToInt(), easing = FastOutSlowInEasing)
                            },
                        label = "card1BlurFraction",
                    )
                    val card2BlurTarget = if (card2SizeExpanded && animatedCard2ContentAlpha > 0.25f) 0f else 1f
                    val card2BlurFraction by animateFloatAsState(
                        targetValue = card2BlurTarget,
                        animationSpec =
                            if (card2BlurTarget == 0f) {
                                tween(durationMillis = (145 / speed).roundToInt(), easing = FastOutSlowInEasing)
                            } else {
                                tween(durationMillis = (140 / speed).roundToInt(), easing = FastOutSlowInEasing)
                            },
                        label = "card2BlurFraction",
                    )
                    val card1Liquid = rememberLiquidCardTouchState(settings.liquidTouchEffect && isExpanded)
                    val card2Liquid = rememberLiquidCardTouchState(settings.liquidTouchEffect && isExpanded)
                    val swipeUpToCollapseModifier =
                        if (isExpanded) {
                            Modifier.pointerInput(Unit) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    if (dragAmount < -15f) {
                                        triggerHaptic()
                                        IslandStateManager.collapse()
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }

                    // Card 2: Secondary Action Card (independently emerges from the island pill to its Y location, then blooms open!)
                    if (animatedCard2Width > 1.dp && animatedCard2Height > 1.dp && animatedCard2Alpha > 0.01f) {
                        Box(
                            modifier =
                                Modifier
                                    .offset {
                                        IntOffset(
                                            x = animatedCard2X.roundToPx() + animatedCard2OffsetX.roundToInt(),
                                            y = animatedCard2Y.roundToPx(),
                                        )
                                    }.width(animatedCard2Width.coerceAtLeast(0.dp))
                                    .height(animatedCard2Height.coerceAtLeast(0.dp))
                                    .graphicsLayer {
                                        alpha = animatedCard2Alpha
                                        scaleX = card2Liquid.scale
                                        scaleY = card2Liquid.scale
                                    }.then(swipeUpToCollapseModifier)
                                    .then(card2Liquid.modifier)
                                    .clip(RoundedCornerShape(animatedCard2CornerRadius))
                                    .islandSurface(settings, RoundedCornerShape(animatedCard2CornerRadius), includeOutline = false)
                                    .then(
                                        if (settings.showOutline && settings.designLanguage != DesignLanguage.MATERIAL3 &&
                                            animatedCard2Width > 8.dp
                                        ) {
                                            Modifier.border(
                                                width = settings.outlineThicknessDp.dp,
                                                color = secondaryOutlineColor,
                                                shape = RoundedCornerShape(animatedCard2CornerRadius),
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ).then(
                                        if (isExpanded && secondaryPriority != null) {
                                            Modifier.expandedCardSwipe(
                                                priority = secondaryPriority,
                                                primary = false,
                                                activeCount = activeCount,
                                                readOffset = { card2OffsetX },
                                                writeOffset = { card2OffsetX = it },
                                                onHaptic = ::triggerHaptic,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ),
                        ) {
                            if (isExpanded) {
                                LegacyExpandedCardBackground(
                                    priority = secondaryPriority,
                                    settings = settings,
                                    mediaArt = mediaArt,
                                    blurredMediaArt = blurredMediaArt,
                                    mediaPlaying = currentMedia?.isPlaying == true,
                                    mediaAccentColor = mediaAccentColor,
                                    alpha = animatedCard2ContentAlpha,
                                    cornerRadius = animatedCard2CornerRadius,
                                    flashlightBrightnessFraction =
                                        (flashlightLevel.toFloat() / maxFlashlightLevel.coerceAtLeast(1)).coerceIn(0.2f, 1f),
                                )
                            }

                            if (animatedCard2ContentAlpha > 0.12f && secondaryPriority != null) {
                                LegacyExpandedCardContent(
                                    priority = secondaryPriority,
                                    settings = settings,
                                    activity =
                                        expandedActivity(
                                            secondaryPriority,
                                            if (secondaryPriority == IslandPriority.PROGRESS) currentProgress else currentNotif,
                                        ),
                                    contentAlpha = animatedCard2ContentAlpha,
                                    blurFraction = card2BlurFraction,
                                    onCollapse = {
                                        triggerHaptic()
                                        IslandStateManager.collapse()
                                    },
                                )
                            }
                            LiquidTouchGlowOverlay(touchState = card2Liquid)
                            GlassEdgeHighlight(
                                glassEnabled = settings.isGlass,
                                glassOpacity = settings.glassOpacity,
                                cornerRadius = animatedCard2CornerRadius,
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                            GlassEdgeHighlight(
                                glassEnabled = settings.isGlass,
                                glassOpacity = settings.glassOpacity,
                                cornerRadius = animatedCard2CornerRadius,
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }

                    // Card 1: Primary Expanded Card (rendered on top)
                    if (animatedCard1Width > 1.dp && (expandProgress > 0.001f || isExpanded)) {
                        Box(
                            modifier =
                                Modifier
                                    .offset {
                                        IntOffset(
                                            x = animatedHorizontalOffset.roundToPx() + animatedCard1OffsetX.roundToInt(),
                                            y = animatedTopOffset.roundToPx(),
                                        )
                                    }.width(animatedCard1Width)
                                    .height(animatedCard1Height)
                                    .graphicsLayer {
                                        alpha = cardContainerAlpha
                                        scaleX = card1Liquid.scale
                                        val baseScaleY =
                                            if (settings.isTeardropCutout) {
                                                transformOrigin = TransformOrigin(0.5f, 0f)
                                                0.88f + 0.12f * expandProgress.coerceIn(0f, 1f)
                                            } else {
                                                1f
                                            }
                                        scaleY = baseScaleY * card1Liquid.scale
                                    }.then(swipeUpToCollapseModifier)
                                    .then(card1Liquid.modifier)
                                    .clip(RoundedCornerShape(animatedCornerRadius))
                                    .then(
                                        if (animatedCard1Width > 2.dp) {
                                            Modifier.islandSurface(
                                                settings,
                                                RoundedCornerShape(animatedCornerRadius),
                                                includeOutline = false,
                                            )
                                        } else {
                                            Modifier.background(Color.Transparent)
                                        },
                                    ).then(
                                        if (settings.showOutline && settings.designLanguage != DesignLanguage.MATERIAL3 &&
                                            animatedCard1Width > 8.dp
                                        ) {
                                            Modifier.border(
                                                width = settings.outlineThicknessDp.dp,
                                                color = primaryOutlineColor,
                                                shape = RoundedCornerShape(animatedCornerRadius),
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ).then(
                                        if (isExpanded) {
                                            Modifier.expandedCardSwipe(
                                                priority = primaryPriority,
                                                primary = true,
                                                activeCount = activeCount,
                                                readOffset = { card1OffsetX },
                                                writeOffset = { card1OffsetX = it },
                                                onHaptic = ::triggerHaptic,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isExpanded) {
                                LegacyExpandedCardBackground(
                                    priority = primaryPriority,
                                    settings = settings,
                                    mediaArt = mediaArt,
                                    blurredMediaArt = blurredMediaArt,
                                    mediaPlaying = currentMedia?.isPlaying == true,
                                    mediaAccentColor = mediaAccentColor,
                                    alpha = expandProgress,
                                    cornerRadius = animatedCornerRadius,
                                    flashlightBrightnessFraction =
                                        (flashlightLevel.toFloat() / maxFlashlightLevel.coerceAtLeast(1)).coerceIn(0.2f, 1f),
                                )
                            }

                            val expandedAlpha =
                                if (isExpanded) {
                                    ((expandProgress - 0.30f) / 0.70f).coerceIn(0f, 1f)
                                } else {
                                    ((expandProgress - 0.45f) / 0.55f).coerceIn(0f, 1f)
                                }

                            if (!isCharging && expandedAlpha > 0.01f) {
                                LegacyExpandedCardContent(
                                    priority = primaryPriority,
                                    settings = settings,
                                    activity =
                                        expandedActivity(
                                            primaryPriority,
                                            if (primaryPriority == IslandPriority.PROGRESS) currentProgress else currentNotif,
                                        ),
                                    contentAlpha = expandedAlpha,
                                    blurFraction = card1BlurFraction,
                                    onCollapse = {
                                        triggerHaptic()
                                        IslandStateManager.collapse()
                                    },
                                )
                            }
                            LiquidTouchGlowOverlay(touchState = card1Liquid)
                            GlassEdgeHighlight(
                                glassEnabled = settings.isGlass,
                                glassOpacity = settings.glassOpacity,
                                cornerRadius = animatedCornerRadius,
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                            GlassEdgeHighlight(
                                glassEnabled = settings.isGlass,
                                glassOpacity = settings.glassOpacity,
                                cornerRadius = animatedCornerRadius,
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }
            }

            // Camera-locked container for the Minimised Island Pill (rotates to lock to the physical camera cutout in landscape)
            val alertExtra = if (visibleAlert != null) com.droidisland.app.island.alerts.SYSTEM_ALERT_EXTRA_DP else 0
            val compactThicknessDp = (settings.topOffsetDp + settings.heightDp + 12 + alertExtra).dp
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment =
                    when {
                        !isLandscape -> Alignment.TopCenter
                        isRotated270 -> Alignment.CenterEnd
                        else -> Alignment.CenterStart
                    },
            ) {
                Box(
                    modifier =
                        (
                            if (isLandscape) {
                                Modifier.layout { measurable, constraints ->
                                    val thicknessPx = compactThicknessDp.roundToPx().coerceAtMost(constraints.maxWidth.coerceAtLeast(1))
                                    val spanPx = constraints.maxHeight.coerceAtLeast(1)
                                    val placeable =
                                        measurable.measure(
                                            Constraints.fixed(width = spanPx, height = thicknessPx),
                                        )
                                    layout(width = placeable.height, height = placeable.width) {
                                        val dx = (placeable.height - placeable.width) / 2
                                        val dy = (placeable.width - placeable.height) / 2
                                        placeable.placeWithLayer(x = dx, y = dy) {
                                            rotationZ = if (isRotated270) 90f else -90f
                                        }
                                    }
                                }
                            } else {
                                Modifier.fillMaxSize()
                            }
                        ).then(
                            if (!isExpanded && expandProgress <= 0.05f && !isLandscape) {
                                Modifier.pointerInput(Unit) {
                                    detectVerticalDragGestures { change, dragAmount ->
                                        if (dragAmount > 15f) {
                                            change.consume()
                                            val isRightSide = change.position.x > (screenWidth.value * screenDensity * 0.72f)
                                            if (isRightSide) {
                                                if (!IslandAccessibilityService.openQuickSettings()) {
                                                    IslandStateManager.expand(primaryPriority)
                                                }
                                            } else {
                                                if (!IslandAccessibilityService.openNotificationShade()) {
                                                    IslandStateManager.expand(primaryPriority)
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    // Minimised Island Container: Positioned strictly at camera cutout level (settings.topOffsetDp.dp, or 0.dp in Tear-drop mode)
                    // Shrinks horizontally to 0 width while the card expands downwards, and blossoms from 0 width when minimising!
                    val compactContainerOffsetX =
                        when {
                            settings.isLeftCutout -> leftCutoutAnchorCenterX
                            settings.isRightCutout -> rightCutoutAnchorCenterX
                            else -> pillOriginX
                        }
                    val compactContainerOffsetY =
                        if (settings.isTeardropCutout) {
                            0.dp
                        } else {
                            settings.topOffsetDp.dp
                        }
                    val compactPillHeight =
                        if (settings.isTeardropCutout) {
                            settings.heightDp.dp + (settings.topOffsetDp.dp * 0.25f)
                        } else {
                            settings.heightDp.dp
                        }
                    if (multiCompact && !isExpanded && expandProgress <= 0.05f) {
                        MultiCompactPanel(
                            entries = multiEntries,
                            anchor = compactContainerOffsetX,
                            top = compactContainerOffsetY,
                            height = compactPillHeight,
                            physicalSpan = portraitScreenWidthDp,
                            settings = settings,
                            cutoutSide =
                                when {
                                    settings.isLeftCutout -> MultiActivitySlots.CameraSide.LEFT
                                    settings.isRightCutout -> MultiActivitySlots.CameraSide.RIGHT
                                    else -> MultiActivitySlots.CameraSide.CENTER
                                },
                            pinnedCount =
                                multiEntries
                                    .takeWhile {
                                        it.priority == IslandPriority.CALL || (isPopIn && it.priority == IslandPriority.POP_NOTIFICATION)
                                    }.size,
                            onBounds = onCompactRectsChange,
                            onOpen = { entry ->
                                triggerHaptic()
                                selectedMultiId = entry.id
                                IslandStateManager.expand(entry.priority)
                            },
                            onLongOpen = { entry ->
                                triggerHaptic()
                                openPriorityTarget(
                                    context,
                                    launchTarget(
                                        entry.priority,
                                        entry.notification,
                                    ),
                                )
                            },
                        ) { entry ->
                            AuxiliaryBubbleContent(
                                activity =
                                    compactActivity(
                                        entry.priority,
                                        ordinaryNotification = entry.notification.takeIf { entry.priority == IslandPriority.POP_NOTIFICATION },
                                        progressNotification = entry.notification.takeIf { entry.priority == IslandPriority.PROGRESS },
                                    ),
                                designLanguage = settings.designLanguage,
                            )
                        }
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .offset {
                                        IntOffset(
                                            x = compactContainerOffsetX.roundToPx(),
                                            y = compactContainerOffsetY.roundToPx(),
                                        )
                                    },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            // Smoothly fade in over the first frames where it is barely a circle emerging from the punch hole,
                            // and smoothly fade out when shrinking back into the punch hole.
                            // Applies to both single and dual activities!
                            val circleThreshold = (settings.heightDp.dp * 0.95f).coerceAtLeast(10.dp)
                            val emergenceProgress = (animatedCompactWidth / circleThreshold).coerceIn(0f, 1f)
                            val compactPillAlpha = emergenceProgress * emergenceProgress * (3f - 2f * emergenceProgress)

                            val mainPillOffsetXPx =
                                with(LocalDensity.current) {
                                    val base =
                                        when {
                                            settings.isLeftCutout -> ((animatedCompactWidth - settings.heightDp.dp) / 2f)
                                            settings.isRightCutout -> -((animatedCompactWidth - settings.heightDp.dp) / 2f)
                                            else -> animatedDualMainShiftX
                                        }
                                    (base + recoilDp).roundToPx()
                                }

                            val metaballDetachedRef = remember { BooleanArray(1) }
                            val metaballPath = remember { Path() }

                            // 1. Auxiliary Circular Island Bubble: Placed on the LAYER BELOW (rendered first so main pill covers it!)
                            // Fixed circular shape & size; emerges and retracts purely along the X axis from the punch hole
                            if (isCompactDual || animatedBubbleOffsetX > 1.dp) {
                                val bubbleCenterRelativeToAnchor =
                                    when {
                                        settings.isLeftCutout -> animatedBubbleOffsetX - (bubbleSize / 2f)
                                        settings.isRightCutout -> -(animatedBubbleOffsetX - (bubbleSize / 2f))
                                        else -> animatedBubbleOffsetX
                                    }
                                val bubbleOffsetXPx = with(LocalDensity.current) { bubbleCenterRelativeToAnchor.roundToPx() }
                                val bubbleOffsetYPx =
                                    with(LocalDensity.current) {
                                        if (settings.isTeardropCutout) {
                                            ((compactPillHeight - bubbleSize) / 2f).coerceAtLeast(2.dp).roundToPx()
                                        } else {
                                            0
                                        }
                                    }
                                val baseBubbleAlpha =
                                    if (isExpanded) {
                                        ((1f - expandProgress * 4f).coerceIn(0f, 1f))
                                    } else if (!isOccupied && !hasPersistent) {
                                        0f
                                    } else if (isSwapMerging) {
                                        (animatedBubbleOffsetX / restingBubbleCenterX.coerceAtLeast(1.dp)).coerceIn(0f, 1f)
                                    } else {
                                        1f
                                    }
                                // When emerging from the punch hole, the secondary bubble also fades in with the main island
                                // so no opaque circle sits exposed at the punch hole during the initial frames!
                                val bubbleAlpha = baseBubbleAlpha * compactPillAlpha

                                if (bubbleAlpha > 0.01f) {
                                    val densityLocal = LocalDensity.current
                                    val dir = if (settings.isRightCutout) -1f else 1f
                                    val rPx = with(densityLocal) { (bubbleSize / 2f).toPx() }
                                    val halfPillWPx = with(densityLocal) { (animatedCompactWidth / 2f).toPx() }
                                    val pillCenterXPx = mainPillOffsetXPx + dir * (halfPillWPx - rPx)
                                    val bubbleCenterXPx = bubbleOffsetXPx.toFloat()
                                    val centerDist = (bubbleCenterXPx - pillCenterXPx) * dir
                                    val gapPx = centerDist - 2f * rPx
                                    val maxGapPx = with(densityLocal) { 4.8.dp.toPx() }
                                    val reattachGapPx = with(densityLocal) { 0.5.dp.toPx() }

                                    if (!shouldEmergeSecondary || isSwapMerging || gapPx <= reattachGapPx) {
                                        metaballDetachedRef[0] = false
                                    } else if (gapPx >= maxGapPx) {
                                        metaballDetachedRef[0] = true
                                    }

                                    if (!settings.isTeardropCutout && !isExpanded) {
                                        val midCenterXPx = ((pillCenterXPx + bubbleCenterXPx) / 2f).roundToInt()
                                        val bridgeCanvasWDp = with(densityLocal) { (rPx * 2f + maxGapPx + 4.dp.toPx()).toDp() }
                                        Canvas(
                                            modifier =
                                                Modifier
                                                    .offset { IntOffset(x = midCenterXPx, y = bubbleOffsetYPx) }
                                                    .width(bridgeCanvasWDp)
                                                    .height(bubbleSize),
                                        ) {
                                            if (metaballDetachedRef[0] || compactPillAlpha <= 0.15f || bubbleAlpha <= 0.05f) return@Canvas
                                            if (!(secondaryBubbleEmerged || animatedBubbleOffsetX > bubbleSize * 0.5f)) return@Canvas
                                            if (gapPx <= -rPx * 0.35f || gapPx >= maxGapPx) return@Canvas

                                            val w = size.width
                                            val h = size.height
                                            val cy = h / 2f
                                            val midX = w / 2f
                                            val halfDist = (centerDist / 2f).coerceAtLeast(1f)
                                            val c1x = midX - halfDist
                                            val c2x = midX + halfDist

                                            val t = (gapPx / maxGapPx).coerceIn(0f, 1f)
                                            val smoothT = t * t * (3f - 2f * t)
                                            val theta = 0.98f - 0.70f * smoothT
                                            val cosT = cos(theta)
                                            val sinT = sin(theta)

                                            val p1x = c1x + rPx * cosT
                                            val p2x = c2x - rPx * cosT
                                            val p1yTop = cy - rPx * sinT
                                            val p1yBot = cy + rPx * sinT
                                            val p2yTop = p1yTop
                                            val p2yBot = p1yBot

                                            val dx = (midX - p1x).coerceAtLeast(1f)
                                            val tangentReach = 0.58f + 0.36f * smoothT
                                            val step = (dx * tangentReach) / sinT.coerceAtLeast(0.15f)
                                            val cp1x = p1x + step * sinT
                                            val cp2x = p2x - step * sinT
                                            val cpYTop = (p1yTop + step * cosT).coerceAtMost(cy)
                                            val cpYBot = (p1yBot - step * cosT).coerceAtLeast(cy)

                                            metaballPath.reset()
                                            metaballPath.moveTo(c1x, cy)
                                            metaballPath.lineTo(p1x, p1yTop)
                                            metaballPath.cubicTo(cp1x, cpYTop, cp2x, cpYTop, p2x, p2yTop)
                                            metaballPath.lineTo(c2x, cy)
                                            metaballPath.lineTo(p2x, p2yBot)
                                            metaballPath.cubicTo(cp2x, cpYBot, cp1x, cpYBot, p1x, p1yBot)
                                            metaballPath.close()

                                            drawPath(
                                                path = metaballPath,
                                                color =
                                                    compactSurfaceColor.copy(
                                                        alpha =
                                                            (compactSurfaceColor.alpha * bubbleAlpha * (1f - smoothT * smoothT)).coerceIn(
                                                                0f,
                                                                1f,
                                                            ),
                                                    ),
                                            )
                                        }
                                    }

                                    val mainRightEdgeFromOrigin =
                                        if (isSideCutout) {
                                            compactMainFull
                                        } else {
                                            (
                                                compactMainHalf +
                                                    animatedDualMainShiftX
                                            )
                                        }
                                    val emergedDistance = animatedBubbleOffsetX - (mainRightEdgeFromOrigin - bubbleSize / 2f)
                                    val contentAlpha =
                                        ((emergedDistance - bubbleSize * 0.35f) / (bubbleSize * 0.55f)).coerceIn(0f, 1f) * bubbleAlpha

                                    Box(
                                        modifier =
                                            Modifier
                                                .offset { IntOffset(x = bubbleOffsetXPx, y = bubbleOffsetYPx) }
                                                .size(bubbleSize)
                                                .onGloballyPositioned { coordinates ->
                                                    if (coordinates.isAttached) {
                                                        val b = coordinates.boundsInWindow()
                                                        val r =
                                                            android.graphics.Rect(
                                                                b.left.toInt(),
                                                                b.top.toInt(),
                                                                b.right.toInt(),
                                                                b.bottom.toInt(),
                                                            )
                                                        if (auxBubbleRect != r) {
                                                            auxBubbleRect = r
                                                            onCompactRectsChange(listOfNotNull(mainPillRect, r))
                                                        }
                                                    }
                                                }.graphicsLayer {
                                                    alpha = bubbleAlpha
                                                    scaleX = bubbleSwapScale.value
                                                    scaleY = bubbleSwapScale.value
                                                }.then(swipeToSwapModifier)
                                                .clip(CircleShape)
                                                .islandSurface(settings, CircleShape, includeOutline = false)
                                                .then(
                                                    if (settings.showOutline && settings.designLanguage != DesignLanguage.MATERIAL3 &&
                                                        animatedBubbleOffsetX > mainRightEdgeFromOrigin * 0.7f
                                                    ) {
                                                        Modifier.border(
                                                            width = settings.outlineThicknessDp.dp,
                                                            color = secondaryOutlineColor,
                                                            shape = CircleShape,
                                                        )
                                                    } else {
                                                        Modifier
                                                    },
                                                ).combinedClickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = {
                                                        secondaryPriority?.let { priority ->
                                                            triggerHaptic()
                                                            IslandStateManager.expand(priority)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        triggerHaptic()
                                                        openPriorityTarget(context, launchTarget(secondaryPriority))
                                                    },
                                                ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (contentAlpha > 0.05f) {
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .fillMaxSize()
                                                        .graphicsLayer { alpha = contentAlpha * swapContentAlpha.value },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                AuxiliaryBubbleContent(
                                                    activity = compactActivity(compactSecondaryPriority),
                                                    designLanguage = settings.designLanguage,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Main Compact Pill: Rendered on top of the bubble (covers it when sliding near x = 0)
                            if (animatedCompactWidth > 0.5.dp) {
                                val compactPillShape: Shape =
                                    if (settings.isTeardropCutout) {
                                        TeardropIslandShape(
                                            topEarRadius = teardropEarRadius,
                                            bottomCornerRadius = settings.cornerRadiusDp.dp,
                                        )
                                    } else {
                                        RoundedCornerShape(settings.cornerRadiusDp.dp)
                                    }
                                val teardropScaleY =
                                    if (settings.isTeardropCutout) {
                                        (0.32f + 0.68f * emergenceProgress) * idleBounceScale.value
                                    } else {
                                        idleBounceScale.value
                                    }
                                Box(
                                    modifier =
                                        Modifier
                                            .offset { IntOffset(x = mainPillOffsetXPx, y = 0) }
                                            .width(animatedCompactWidth)
                                            .height(compactPillHeight)
                                            .onGloballyPositioned { coordinates ->
                                                if (coordinates.isAttached) {
                                                    val b = coordinates.boundsInWindow()
                                                    val r =
                                                        android.graphics.Rect(
                                                            b.left.toInt(),
                                                            b.top.toInt(),
                                                            b.right.toInt(),
                                                            b.bottom.toInt(),
                                                        )
                                                    if (mainPillRect != r) {
                                                        mainPillRect = r
                                                        onCompactRectsChange(listOfNotNull(r, if (isCompactDual) auxBubbleRect else null))
                                                    }
                                                }
                                            }.graphicsLayer {
                                                alpha = compactPillAlpha
                                                if (settings.isTeardropCutout) {
                                                    transformOrigin = TransformOrigin(0.5f, 0f)
                                                }
                                                translationY = idleBounceY.value.dp.toPx()
                                                scaleX = idleBounceScale.value
                                                scaleY = teardropScaleY
                                            }.then(swipeToSwapModifier)
                                            .clip(compactPillShape)
                                            .then(
                                                if (animatedCompactWidth > 2.dp) {
                                                    Modifier.islandSurface(settings, compactPillShape, includeOutline = false)
                                                } else {
                                                    Modifier.background(Color.Transparent)
                                                },
                                            ).then(
                                                if (settings.showOutline && settings.designLanguage != DesignLanguage.MATERIAL3 &&
                                                    animatedCompactWidth > 8.dp
                                                ) {
                                                    val outlineAlpha = primaryOutlineColor.alpha * compactPillAlpha
                                                    if (settings.isTeardropCutout) {
                                                        Modifier.drawWithContent {
                                                            drawContent()
                                                            drawTeardropOutline(
                                                                topEarRadius = teardropEarRadius,
                                                                bottomCornerRadius = settings.cornerRadiusDp.dp,
                                                                strokeWidth = settings.outlineThicknessDp.dp,
                                                                color = primaryOutlineColor.copy(alpha = outlineAlpha),
                                                            )
                                                        }
                                                    } else {
                                                        Modifier.border(
                                                            width = settings.outlineThicknessDp.dp,
                                                            color = primaryOutlineColor.copy(alpha = outlineAlpha),
                                                            shape = RoundedCornerShape(settings.cornerRadiusDp.dp),
                                                        )
                                                    }
                                                } else {
                                                    Modifier
                                                },
                                            ).combinedClickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {
                                                    if (!isExpanded && (isOccupied || hasPersistent) && !isUnlock && !isBluetooth &&
                                                        !isRingerMode &&
                                                        !isAirplaneMode &&
                                                        !isClipboard &&
                                                        !isTaskConfirmation
                                                    ) {
                                                        triggerHaptic()
                                                        IslandStateManager.expand(primaryPriority)
                                                    } else if (!isExpanded && !isOccupied && !hasPersistent && settings.alwaysShowPill) {
                                                        if (settings.hapticsEnabled) {
                                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                                            } else {
                                                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                            }
                                                        }
                                                        coroutineScope.launch {
                                                            launch {
                                                                idleBounceY.snapTo(0f)
                                                                idleBounceY.animateTo(
                                                                    targetValue = 3.5f,
                                                                    animationSpec = tween(70, easing = FastOutSlowInEasing),
                                                                )
                                                                idleBounceY.animateTo(
                                                                    targetValue = -1.5f,
                                                                    animationSpec = tween(90, easing = FastOutSlowInEasing),
                                                                )
                                                                idleBounceY.animateTo(
                                                                    targetValue = 0f,
                                                                    animationSpec =
                                                                        spring(
                                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                            stiffness = Spring.StiffnessLow,
                                                                        ),
                                                                )
                                                            }
                                                            launch {
                                                                idleBounceScale.snapTo(1f)
                                                                idleBounceScale.animateTo(
                                                                    targetValue = 0.95f,
                                                                    animationSpec = tween(70, easing = FastOutSlowInEasing),
                                                                )
                                                                idleBounceScale.animateTo(
                                                                    targetValue = 1.04f,
                                                                    animationSpec = tween(90, easing = FastOutSlowInEasing),
                                                                )
                                                                idleBounceScale.animateTo(
                                                                    targetValue = 1.0f,
                                                                    animationSpec =
                                                                        spring(
                                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                            stiffness = Spring.StiffnessLow,
                                                                        ),
                                                                )
                                                            }
                                                        }
                                                    }
                                                },
                                                onLongClick = {
                                                    if (!isExpanded && !isUnlock && !isBluetooth && !isRingerMode && !isAirplaneMode &&
                                                        !isClipboard &&
                                                        !isTaskConfirmation
                                                    ) {
                                                        triggerHaptic()
                                                        openPriorityTarget(context, launchTarget(primaryPriority))
                                                    }
                                                },
                                            ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val compactAlpha =
                                        if (isExpanded) {
                                            (1f - (expandProgress * 3.0f)).coerceIn(0f, 1f)
                                        } else {
                                            (1f - (expandProgress * 1.8f)).coerceIn(0f, 1f)
                                        }

                                    // 1. Compact Content or Charging Content: strictly clear 36dp center over punch-hole
                                    if (isCharging || chargingContentAlpha > 0.01f) {
                                        val wattage = charging?.wattage
                                        val chargingLabel =
                                            if (wattage != null && wattage >= 0.5) {
                                                "${wattage.roundToInt().coerceAtLeast(1)}W"
                                            } else {
                                                stringResource(R.string.cd_charging)
                                            }
                                        val isM3 = settings.designLanguage == DesignLanguage.MATERIAL3
                                        val chargingAccent = if (isM3) MaterialTheme.colorScheme.primary else Color(0xFF7CE8A0)
                                        val chargingTextColor = if (isM3) MaterialTheme.colorScheme.onSurface else Color.White
                                        val chargingBoltTint = if (isM3) MaterialTheme.colorScheme.primary else Color(0xFFB8FFD0)
                                        val chargingBoltGlow = if (isM3) MaterialTheme.colorScheme.primary else Color(0xFF7CE8A0)

                                        if (settings.isLeftCutout || settings.isRightCutout) {
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxSize()
                                                        .padding(
                                                            start = if (settings.isLeftCutout) 38.dp else 10.dp,
                                                            end = if (settings.isRightCutout) 38.dp else 10.dp,
                                                        ).graphicsLayer { alpha = chargingContentAlpha },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement =
                                                    Arrangement.spacedBy(
                                                        8.dp,
                                                        if (settings.isLeftCutout) Alignment.End else Alignment.Start,
                                                    ),
                                            ) {
                                                Text(
                                                    text = chargingLabel,
                                                    color = chargingTextColor,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.End,
                                                ) {
                                                    Text(
                                                        text =
                                                            IslandChargeTelemetry.state
                                                                .collectAsState()
                                                                .value
                                                                ?.percent
                                                                ?.let { "$it%" } ?: "—",
                                                        color = chargingAccent,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Box(
                                                        modifier = Modifier.size(22.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Box(
                                                            modifier =
                                                                Modifier
                                                                    .size(22.dp)
                                                                    .background(
                                                                        Brush.radialGradient(
                                                                            colors =
                                                                                listOf(
                                                                                    chargingBoltGlow.copy(alpha = 0.52f),
                                                                                    chargingBoltGlow.copy(alpha = 0.20f),
                                                                                    Color.Transparent,
                                                                                ),
                                                                        ),
                                                                        shape = CircleShape,
                                                                    ),
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Default.Bolt,
                                                            contentDescription = stringResource(R.string.cd_charging),
                                                            tint = chargingBoltTint,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxSize()
                                                        .padding(start = 15.dp + teardropEarRadius, end = 10.dp + teardropEarRadius)
                                                        .graphicsLayer { alpha = chargingContentAlpha },
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier.weight(1f),
                                                    contentAlignment = Alignment.CenterStart,
                                                ) {
                                                    Text(
                                                        text = chargingLabel,
                                                        color = chargingTextColor,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }

                                                // Center: 36dp deadzone strictly over camera cutout
                                                Spacer(modifier = Modifier.width(36.dp))

                                                Box(
                                                    modifier = Modifier.weight(1f),
                                                    contentAlignment = Alignment.CenterEnd,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.End,
                                                    ) {
                                                        Text(
                                                            text =
                                                                IslandChargeTelemetry.state
                                                                    .collectAsState()
                                                                    .value
                                                                    ?.percent
                                                                    ?.let { "$it%" } ?: "—",
                                                            color = chargingAccent,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Box(
                                                            modifier = Modifier.size(22.dp),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Box(
                                                                modifier =
                                                                    Modifier
                                                                        .size(22.dp)
                                                                        .background(
                                                                            Brush.radialGradient(
                                                                                colors =
                                                                                    listOf(
                                                                                        chargingBoltGlow.copy(alpha = 0.52f),
                                                                                        chargingBoltGlow.copy(alpha = 0.20f),
                                                                                        Color.Transparent,
                                                                                    ),
                                                                            ),
                                                                            shape = CircleShape,
                                                                        ),
                                                            )
                                                            Icon(
                                                                imageVector = Icons.Default.Bolt,
                                                                contentDescription = stringResource(R.string.cd_charging),
                                                                tint = chargingBoltTint,
                                                                modifier = Modifier.size(16.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else if (isUnlock || unlockContentAlpha > 0.01f) {
                                        val unlockIconTint =
                                            if (settings.designLanguage ==
                                                DesignLanguage.MATERIAL3
                                            ) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.White
                                            }
                                        if (settings.isLeftCutout || settings.isRightCutout) {
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxSize()
                                                        .padding(
                                                            start = if (settings.isLeftCutout) 38.dp else 12.dp,
                                                            end = if (settings.isRightCutout) 38.dp else 12.dp,
                                                        ).graphicsLayer { alpha = unlockContentAlpha },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement =
                                                    Arrangement.spacedBy(
                                                        8.dp,
                                                        if (settings.isLeftCutout) Alignment.End else Alignment.Start,
                                                    ),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.LockOpen,
                                                    contentDescription = stringResource(R.string.cd_unlocked),
                                                    tint = unlockIconTint,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                if (unlockCheckmarkAlpha > 0.01f) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = stringResource(R.string.cd_success),
                                                        tint = unlockIconTint,
                                                        modifier =
                                                            Modifier
                                                                .graphicsLayer {
                                                                    alpha = unlockCheckmarkAlpha
                                                                    scaleX = unlockCheckmarkScale
                                                                    scaleY = unlockCheckmarkScale
                                                                }.size(18.dp),
                                                    )
                                                }
                                            }
                                        } else {
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 8.dp + teardropEarRadius)
                                                        .graphicsLayer { alpha = unlockContentAlpha },
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier.weight(1f),
                                                    contentAlignment = Alignment.CenterStart,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.LockOpen,
                                                        contentDescription = stringResource(R.string.cd_unlocked),
                                                        tint = unlockIconTint,
                                                        modifier = Modifier.size(19.dp),
                                                    )
                                                }

                                                // Center: 36dp deadzone strictly over camera cutout
                                                Spacer(modifier = Modifier.width(36.dp))

                                                Box(
                                                    modifier = Modifier.weight(1f),
                                                    contentAlignment = Alignment.CenterEnd,
                                                ) {
                                                    if (unlockCheckmarkAlpha > 0.01f) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = stringResource(R.string.cd_success),
                                                            tint = unlockIconTint,
                                                            modifier =
                                                                Modifier
                                                                    .graphicsLayer {
                                                                        alpha = unlockCheckmarkAlpha
                                                                        scaleX = unlockCheckmarkScale
                                                                        scaleY = unlockCheckmarkScale
                                                                    }.size(19.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else if (isBluetooth || bluetoothContentAlpha > 0.01f) {
                                        BluetoothModePill(
                                            isLeftCutout = settings.isLeftCutout,
                                            isRightCutout = settings.isRightCutout,
                                            bluetoothContentAlpha = bluetoothContentAlpha,
                                            bluetoothCheckmarkAlpha = bluetoothCheckmarkAlpha,
                                            bluetoothCheckmarkScale = bluetoothCheckmarkScale,
                                            teardropEarRadius = teardropEarRadius,
                                            designLanguage = settings.designLanguage,
                                        )
                                    } else if (isRingerMode || ringerContentAlpha > 0.01f) {
                                        RingerModePill(
                                            displayRingerMode = displayRingerMode,
                                            isLeftCutout = settings.isLeftCutout,
                                            isRightCutout = settings.isRightCutout,
                                            ringerContentAlpha = ringerContentAlpha,
                                            ringerSecondaryAlpha = ringerSecondaryAlpha,
                                            ringerSecondaryScale = ringerSecondaryScale,
                                            bellShakeRotation = bellShakeRotation.value,
                                            vibrateShakeOffset = vibrateShakeOffset.value.dp,
                                            teardropEarRadius = teardropEarRadius,
                                            designLanguage = settings.designLanguage,
                                        )
                                    } else if (isAirplaneMode || airplaneContentAlpha > 0.01f) {
                                        AirplaneModePill(
                                            displayAirplaneMode = displayAirplaneMode,
                                            isLeftCutout = settings.isLeftCutout,
                                            isRightCutout = settings.isRightCutout,
                                            airplaneContentAlpha = airplaneContentAlpha,
                                            airplaneSecondaryAlpha = airplaneSecondaryAlpha,
                                            airplaneSecondaryScale = airplaneSecondaryScale,
                                            flightProgress = airplaneFlightProgress.value,
                                            teardropEarRadius = teardropEarRadius,
                                            designLanguage = settings.designLanguage,
                                        )
                                    } else if (isClipboard || clipboardContentAlpha > 0.01f) {
                                        ClipboardPill(
                                            timestamp = displayClipboardTimestamp,
                                            isLeftCutout = settings.isLeftCutout,
                                            isRightCutout = settings.isRightCutout,
                                            contentAlpha = clipboardContentAlpha,
                                            teardropEarRadius = teardropEarRadius,
                                            designLanguage = settings.designLanguage,
                                        )
                                    } else if (isTaskConfirmation || taskConfirmationAlpha > 0.01f) {
                                        TaskConfirmationPill(
                                            confirmation = displayTaskConfirmation,
                                            isLeftCutout = settings.isLeftCutout,
                                            isRightCutout = settings.isRightCutout,
                                            contentAlpha = taskConfirmationAlpha,
                                            teardropEarRadius = teardropEarRadius,
                                            designLanguage = settings.designLanguage,
                                        )
                                    } else if (compactAlpha > 0.01f && animatedCompactWidth > 24.dp) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxSize()
                                                    .then(
                                                        if (compactBlurDp > 0.2.dp) {
                                                            Modifier.blur(
                                                                radius = compactBlurDp,
                                                                edgeTreatment = BlurredEdgeTreatment.Unbounded,
                                                            )
                                                        } else {
                                                            Modifier
                                                        },
                                                    ).graphicsLayer { alpha = compactAlpha * swapContentAlpha.value },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            CompactContent(
                                                activity = compactActivity(compactPrimaryPriority),
                                                isCompactDual = isCompactDual,
                                                isLeftCutout = settings.isLeftCutout,
                                                isRightCutout = settings.isRightCutout,
                                                isTeardropCutout = settings.isTeardropCutout,
                                                teardropEarInset = teardropEarRadius,
                                                designLanguage = settings.designLanguage,
                                            )
                                        }
                                    }
                                }
                            }

                            // 3. Parentheses Accents: Neat parentheses-shaped brackets on each side of the island
                            // Shorter than the height of the island, smoothly positioning symmetrically around 1 or 2 activities, and neatly close to the edges.
                            val targetParenthesisAlpha =
                                if (!isOccupied &&
                                    !hasPersistent
                                ) {
                                    0f
                                } else {
                                    ((1f - expandProgress * 3.5f).coerceIn(0f, 1f))
                                }
                            val parenthesisAlphaAnim by animateFloatAsState(
                                targetValue = targetParenthesisAlpha,
                                animationSpec = tween(durationMillis = (130 / speed).roundToInt(), easing = FastOutSlowInEasing),
                                label = "parenthesisAlpha",
                            )

                            // Fades in a split second earlier as the island begins emerging from the punch hole
                            val parenthesisEmergenceAlpha = (animatedCompactWidth / 14.dp).coerceIn(0f, 1f)
                            val effectiveParenthesisAlpha = parenthesisAlphaAnim * parenthesisEmergenceAlpha

                            if (settings.bubbleEffectEnabled && effectiveParenthesisAlpha > 0.01f && animatedCompactWidth > 3.dp) {
                                val parenthesisHeight = (settings.heightDp.dp * 0.52f).coerceIn(16.dp, 21.dp)
                                val extraShootDp = parenthesisExtraShoot.value.coerceAtLeast(0f).dp
                                val parenthesisWidth = 5.0.dp + (extraShootDp * 0.20f)
                                val parenthesisGap = 3.5.dp
                                val parenthesisStroke = 2.25.dp
                                val density = LocalDensity.current

                                val pYPx = with(density) { ((compactPillHeight - parenthesisHeight) / 2f).roundToPx() }
                                val tipOffsetFromCenter = (parenthesisWidth - parenthesisStroke) / 2f

                                // Left parenthesis `(`: tips facing right are at centerX + tipOffsetFromCenter.
                                // Sits at islandLeft - parenthesisGap - extraShootDp.
                                val mainPillLeftEdge =
                                    when {
                                        settings.isLeftCutout -> {
                                            -settings.heightDp.dp / 2f
                                        }

                                        settings.isRightCutout -> {
                                            -(animatedCompactWidth - settings.heightDp.dp / 2f)
                                        }

                                        settings.isTeardropCutout -> {
                                            -(animatedCompactWidth / 2f - teardropEarRadius) +
                                                animatedDualMainShiftX
                                        }

                                        else -> {
                                            -animatedCompactWidth / 2f + animatedDualMainShiftX
                                        }
                                    } + recoilDp
                                val bubbleLeftEdge = -animatedBubbleOffsetX
                                val islandLeftDp =
                                    if (settings.isRightCutout && !isCharging && !isUnlock && !isBluetooth && !isRingerMode &&
                                        !isAirplaneMode &&
                                        !isClipboard &&
                                        !isTaskConfirmation &&
                                        animatedBubbleOffsetX > 1.dp
                                    ) {
                                        minOf(mainPillLeftEdge, bubbleLeftEdge)
                                    } else {
                                        mainPillLeftEdge
                                    }
                                val leftCenterXPx =
                                    with(density) {
                                        (islandLeftDp - parenthesisGap - extraShootDp - tipOffsetFromCenter).roundToPx()
                                    }

                                // Right parenthesis `)`: tips facing left are at centerX - tipOffsetFromCenter.
                                // Sits at rightContentEdgeDp + parenthesisGap + extraShootDp.
                                // When emerging, curve shoots out slightly further from the island and settles back.
                                val mainPillRightEdge =
                                    when {
                                        settings.isLeftCutout -> {
                                            animatedCompactWidth - settings.heightDp.dp / 2f
                                        }

                                        settings.isRightCutout -> {
                                            settings.heightDp.dp / 2f
                                        }

                                        settings.isTeardropCutout -> {
                                            (animatedCompactWidth / 2f - teardropEarRadius) +
                                                animatedDualMainShiftX
                                        }

                                        else -> {
                                            animatedCompactWidth / 2f + animatedDualMainShiftX
                                        }
                                    } + recoilDp
                                val bubbleRightEdge =
                                    if (settings.isLeftCutout) {
                                        animatedBubbleOffsetX
                                    } else {
                                        animatedBubbleOffsetX + (bubbleSize / 2f)
                                    }
                                val rightContentEdgeDp =
                                    if (!settings.isRightCutout && !isCharging && !isUnlock && !isBluetooth && !isRingerMode &&
                                        !isAirplaneMode &&
                                        !isClipboard &&
                                        !isTaskConfirmation &&
                                        animatedBubbleOffsetX > 1.dp
                                    ) {
                                        maxOf(mainPillRightEdge, bubbleRightEdge)
                                    } else {
                                        mainPillRightEdge
                                    }
                                val rightCenterXPx =
                                    with(density) {
                                        (rightContentEdgeDp + parenthesisGap + extraShootDp + tipOffsetFromCenter).roundToPx()
                                    }

                                val bracketColor = compactSurfaceColor

                                ParenthesisBracket(
                                    isLeft = true,
                                    width = parenthesisWidth,
                                    height = parenthesisHeight,
                                    strokeWidth = parenthesisStroke,
                                    color = bracketColor,
                                    modifier =
                                        Modifier
                                            .offset { IntOffset(x = leftCenterXPx, y = pYPx) }
                                            .graphicsLayer { alpha = effectiveParenthesisAlpha },
                                )

                                ParenthesisBracket(
                                    isLeft = false,
                                    width = parenthesisWidth,
                                    height = parenthesisHeight,
                                    strokeWidth = parenthesisStroke,
                                    color = bracketColor,
                                    modifier =
                                        Modifier
                                            .offset { IntOffset(x = rightCenterXPx, y = pYPx) }
                                            .graphicsLayer { alpha = effectiveParenthesisAlpha },
                                )
                            }
                        }
                    }
                    // A non-interactive second row never claims one of the compact live-activity slots.
                    visibleAlert?.let { alert ->
                        // Even when otherwise idle, stay below the physical camera cutout.
                        val alertTop = compactContainerOffsetY + compactPillHeight + 4.dp
                        com.droidisland.app.island.alerts.SystemAlertCapsule(
                            alert = alert,
                            settings = settings,
                            discreet = presentation.redactPrivateContent,
                            modifier = Modifier.align(Alignment.TopCenter).offset(y = alertTop),
                        )
                    }
                }
            }
            if (isExpanded && !isKeyboardFocused && !multiMode) {
                val activeTools = rememberOverlayQuickToolLabels()
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    expandedAlert?.let { alert ->
                        com.droidisland.app.island.alerts.SystemAlertCapsule(
                            alert,
                            settings,
                            presentation.redactPrivateContent,
                            Modifier.padding(bottom = 6.dp),
                        )
                    }
                    OverlayQuickToolsButton(activeTools, onOpen = {
                        triggerHaptic()
                        if (QuickToolsActivity.open(context)) {
                            IslandStateManager.collapse()
                        }
                    })
                }
            }
        }
    }
}
