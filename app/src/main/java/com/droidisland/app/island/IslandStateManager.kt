package com.droidisland.app.island

import com.droidisland.app.island.clock.IslandClockTools
import com.droidisland.app.island.live.ProgressRegistry
import com.droidisland.app.model.ActiveCallState
import com.droidisland.app.model.ActiveTimerState
import com.droidisland.app.model.FpsInfo
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.MediaInfo
import com.droidisland.app.model.NetworkSpeedInfo
import com.droidisland.app.model.NotificationInfo
import com.droidisland.app.model.NotificationAction
import com.droidisland.app.model.RamInfo
import com.droidisland.app.model.ScreenRecordingState
import com.droidisland.app.model.WeatherInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal const val INSTALLATION_PREVIEW_KEY = "droidisland:installation-preview"

object IslandStateManager {
    private const val TRANSIENT_EVENT_DURATION_MS = 1_500L
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var popInJob: Job? = null
    private var chargingJob: Job? = null

    data class ChargingInfo(
        val percentage: Int,
        val wattage: Double? = null,
        val timestamp: Long = System.currentTimeMillis(),
    )

    private val _activeCharging = MutableStateFlow<ChargingInfo?>(null)
    val activeCharging: StateFlow<ChargingInfo?> = _activeCharging.asStateFlow()

    private val _persistentCharging = MutableStateFlow<ChargingInfo?>(null)
    val persistentCharging: StateFlow<ChargingInfo?> = _persistentCharging.asStateFlow()

    val isPersistentChargingActive: Boolean
        get() = _persistentCharging.value != null

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()
    private var unlockJob: Job? = null

    private val _isDeviceLocked = MutableStateFlow(false)
    val isDeviceLocked: StateFlow<Boolean> = _isDeviceLocked.asStateFlow()

    private val _displayRotation = MutableStateFlow(android.view.Surface.ROTATION_0)
    val displayRotation: StateFlow<Int> = _displayRotation.asStateFlow()

    fun updateDisplayRotation(rotation: Int) {
        if (_displayRotation.value != rotation) {
            _displayRotation.value = rotation
        }
    }

    fun setDeviceLocked(locked: Boolean) {
        if (_isDeviceLocked.value != locked) {
            _isDeviceLocked.value = locked
            if (locked) {
                clearInstallationPreview()
                updateNotification(null)
            }
            if (locked && _isExpanded.value) {
                collapse()
            }
        }
    }

    private val _isBluetoothConnected = MutableStateFlow(false)
    val isBluetoothConnected: StateFlow<Boolean> = _isBluetoothConnected.asStateFlow()
    private var bluetoothJob: Job? = null

    enum class RingerMode {
        SILENT,
        VIBRATE,
        RING,
    }

    private val _activeRingerMode = MutableStateFlow<RingerMode?>(null)
    val activeRingerMode: StateFlow<RingerMode?> = _activeRingerMode.asStateFlow()
    private var ringerJob: Job? = null

    private val _activeAirplaneMode = MutableStateFlow<Boolean?>(null)
    val activeAirplaneMode: StateFlow<Boolean?> = _activeAirplaneMode.asStateFlow()

    private val _activeClipboardEvent = MutableStateFlow<Long?>(null)
    val activeClipboardEvent: StateFlow<Long?> = _activeClipboardEvent.asStateFlow()
    private var clipboardJob: Job? = null
    private var lastClipboardTriggerMs: Long = 0L
    private var airplaneJob: Job? = null

    private val _activeMedia = MutableStateFlow<MediaInfo?>(null)
    val activeMedia: StateFlow<MediaInfo?> = _activeMedia.asStateFlow()

    private val burst = ConversationBurst()
    private val _conversations = MutableStateFlow<List<NotificationInfo>>(emptyList())
    val conversations = _conversations.asStateFlow()

    private val _activeNotification = MutableStateFlow<NotificationInfo?>(null)
    val activeNotification: StateFlow<NotificationInfo?> = _activeNotification.asStateFlow()

    private val installationPreviewState = MutableStateFlow<NotificationInfo?>(null)
    internal val installationPreview = installationPreviewState.asStateFlow()
    private var installationPreviewJob: Job? = null

    internal fun showInstallationPreview(sample: NotificationInfo) {
        installationPreviewState.value = sample
        expand(IslandPriority.POP_NOTIFICATION)
        installationPreviewJob?.cancel()
        installationPreviewJob =
            scope.launch {
                delay(6000)
                clearInstallationPreview()
            }
    }

    internal fun clearInstallationPreview() {
        if (installationPreviewState.value == null) return
        dropInstallationPreview()
        collapse()
    }

    private fun dropInstallationPreview() {
        installationPreviewState.value = null
        installationPreviewJob?.cancel()
        installationPreviewJob = null
    }

    private val _activeProgress = MutableStateFlow<NotificationInfo?>(null)
    val activeProgress: StateFlow<NotificationInfo?> = _activeProgress.asStateFlow()
    private val _activeProgressActivities = MutableStateFlow<List<NotificationInfo>>(emptyList())
    val activeProgressActivities: StateFlow<List<NotificationInfo>> = _activeProgressActivities.asStateFlow()

    private val recordingActivity = OwnedRenderedActivity<ScreenRecordingState, RecordingActionCallbacks>(
        ScreenRecordingState(), { it.activityPublication }, { state, token -> state.copy(activityPublication = token) },
    )
    val screenRecordingState: StateFlow<ScreenRecordingState> = recordingActivity.state

    private val callActivity = OwnedCallActivity()
    val activeCallState: StateFlow<ActiveCallState> = callActivity.state

    private val _isExpanded = MutableStateFlow(false)
    val isExpanded: StateFlow<Boolean> = _isExpanded.asStateFlow()

    private val _fpsInfo = MutableStateFlow(FpsInfo())
    val fpsInfo: StateFlow<FpsInfo> = _fpsInfo.asStateFlow()

    fun updateFps(info: FpsInfo) {
        if (_fpsInfo.value != info) {
            _fpsInfo.value = info
        }
    }

    private val _ramInfo = MutableStateFlow(RamInfo())
    val ramInfo: StateFlow<RamInfo> = _ramInfo.asStateFlow()

    fun updateRam(info: RamInfo) {
        if (_ramInfo.value != info) {
            _ramInfo.value = info
        }
    }

    private val _weatherInfo = MutableStateFlow(WeatherInfo())
    val weatherInfo: StateFlow<WeatherInfo> = _weatherInfo.asStateFlow()

    fun updateWeather(info: WeatherInfo) {
        if (_weatherInfo.value != info) {
            _weatherInfo.value = info
        }
    }

    private val _networkSpeedInfo = MutableStateFlow(NetworkSpeedInfo())
    val networkSpeedInfo: StateFlow<NetworkSpeedInfo> = _networkSpeedInfo.asStateFlow()

    fun updateNetworkSpeed(info: NetworkSpeedInfo) {
        if (_networkSpeedInfo.value != info) {
            _networkSpeedInfo.value = info
        }
    }

    data class AlarmInfo(
        val triggerTimeMs: Long = 0L,
        val formattedTime: String = "",
        val remainingMinutes: Long? = null,
        val showIntent: android.app.PendingIntent? = null,
    )

    private val _alarmInfo = MutableStateFlow<AlarmInfo?>(null)
    val alarmInfo: StateFlow<AlarmInfo?> = _alarmInfo.asStateFlow()

    fun updateAlarm(info: AlarmInfo?) {
        if (_alarmInfo.value != info) {
            _alarmInfo.value = info
        }
    }

    data class TaskConfirmation(
        val iconName: String,
        val taskName: String,
        val timestamp: Long = System.currentTimeMillis(),
    )

    private val _activeTaskConfirmation = MutableStateFlow<TaskConfirmation?>(null)
    val activeTaskConfirmation: StateFlow<TaskConfirmation?> = _activeTaskConfirmation.asStateFlow()
    private var taskConfirmationJob: Job? = null

    val isTaskConfirmationActive: Boolean
        get() = _activeTaskConfirmation.value != null

    fun triggerTaskConfirmation(
        iconName: String,
        taskName: String,
    ) {
        _activeTaskConfirmation.value = TaskConfirmation(iconName, taskName)
        taskConfirmationJob?.cancel()
        taskConfirmationJob =
            scope.launch {
                delay(2200)
                _activeTaskConfirmation.value = null
            }
    }

    private val _expandedPriority = MutableStateFlow<IslandPriority?>(null)
    val expandedPriority: StateFlow<IslandPriority?> = _expandedPriority.asStateFlow()

    private val _isPopInActive = MutableStateFlow(false)
    val isPopInActive: StateFlow<Boolean> = _isPopInActive.asStateFlow()

    private val _isKeyboardFocused = MutableStateFlow(false)
    val isKeyboardFocused: StateFlow<Boolean> = _isKeyboardFocused.asStateFlow()

    fun setKeyboardFocused(focused: Boolean) {
        _isKeyboardFocused.value = focused
    }

    private var lastMediaPlayingTime = 0L

    // A media session owner installs and releases the whole callback group.
    private val mediaActions = OwnedActionSlot<MediaActionCallbacks>()
    val onPlayPause: (() -> Boolean)? get() = mediaActions.actions?.playPause
    val onPauseMedia: (() -> Boolean)? get() = mediaActions.actions?.pause
    val onSkipNext: (() -> Boolean)? get() = mediaActions.actions?.skipNext
    val onSkipPrevious: (() -> Boolean)? get() = mediaActions.actions?.skipPrevious
    val onSeekTo: ((Long) -> Unit)? get() = mediaActions.actions?.seekTo
    val onToggleLike: (() -> Unit)? get() = mediaActions.actions?.toggleLike

    internal fun bindMediaActions(owner: Any, actions: MediaActionCallbacks) = mediaActions.bind(owner, actions)

    internal fun ownsMediaActions(owner: Any): Boolean = mediaActions.isOwner(owner)

    internal fun releaseMediaActions(owner: Any): Boolean = mediaActions.release(owner)

    var dismissedMediaPackage: String? = null
        private set

    // Local capture and observed external recordings have distinct identity-bound owners.
    internal fun publishRecording(owner: Any, state: ScreenRecordingState, actions: RecordingActionCallbacks) =
        recordingActivity.publish(owner, state, actions)

    internal fun ownsRecordingActions(owner: Any): Boolean = recordingActivity.owns(owner)
    internal fun releaseRecordingActions(owner: Any): Boolean = recordingActivity.release(owner)
    internal fun updateRecordingState(owner: Any, state: ScreenRecordingState): Boolean = recordingActivity.update(owner, state)

    internal fun stopRecording(recording: ScreenRecordingState): Boolean =
        recordingActivity.dispatch(recording, { it.isRecording }) { it.stop() }

    internal fun togglePauseRecording(recording: ScreenRecordingState): Boolean =
        recordingActivity.dispatch(recording, { it.isRecording && it.isPaused == recording.isPaused }) { it.togglePause() }

    internal fun ownsCall(owner: Any): Boolean = callActivity.owns(owner)
    internal fun releaseCall(owner: Any): Boolean = callActivity.release(owner)
    internal fun tickCall(owner: Any, elapsedSeconds: Long): Boolean = callActivity.tick(owner, elapsedSeconds)
    internal fun isCurrentCall(call: ActiveCallState): Boolean = callActivity.isCurrent(call)
    internal fun endCall(call: ActiveCallState): Boolean = callActivity.end(call)
    internal fun toggleCallAudio(call: ActiveCallState): Boolean = callActivity.toggleAudio(call)

    // Callbacks for persistent widget actions
    var onRefreshWeather: (() -> Unit)? = null
    var onResetNetworkSession: (() -> Unit)? = null
    var onRecalibrateFps: (() -> Unit)? = null

    private data class NotificationCardActions(
        val button: (NotificationButtonRequest) -> Boolean,
        val content: (NotificationContentRequest) -> Boolean,
    )

    private val notificationCardActions = OwnedActionSlot<NotificationCardActions>()

    internal fun bindNotificationCardActions(
        owner: Any,
        button: (NotificationButtonRequest) -> Boolean,
        content: (NotificationContentRequest) -> Boolean,
    ) = notificationCardActions.bind(owner, NotificationCardActions(button, content))

    internal fun ownsNotificationCardActions(owner: Any): Boolean = notificationCardActions.isOwner(owner)

    internal fun releaseNotificationCardActions(owner: Any): Boolean = notificationCardActions.release(owner)

    internal fun dispatchNotificationButton(
        notification: NotificationInfo?,
        action: NotificationAction,
        kind: NotificationCardKind,
        replyText: String? = null,
    ): Boolean {
        val request = notificationButtonRequest(notification, action, kind, replyText) ?: return false
        return notificationCardActions.actions?.button?.invoke(request) == true
    }

    @Synchronized
    internal fun currentNotificationButton(request: NotificationButtonRequest): NotificationInfo? =
        currentNotificationButtonCard(
            request,
            listOfNotNull(_activeNotification.value) + _conversations.value,
            _activeProgressActivities.value,
        )

    @Synchronized
    internal fun currentNotificationContent(request: NotificationContentRequest): NotificationInfo? =
        currentNotificationContentCard(
            request,
            listOfNotNull(_activeNotification.value) + _conversations.value,
            _activeProgressActivities.value,
        )

    /** Only the accepted, still-current ordinary publication may be dismissed. */
    @Synchronized
    internal fun dismissOpenedNotification(request: NotificationContentRequest): Boolean {
        if (request.kind != NotificationCardKind.NOTIFICATION || currentNotificationContent(request) == null) return false
        return removeOrdinaryNotification(request.key)
    }

    internal fun dispatchNotificationContent(context: android.content.Context, request: NotificationContentRequest): Boolean =
        when (request.publication) {
            is NotificationContentPublication.Listener -> notificationCardActions.actions?.content?.invoke(request) == true
            is NotificationContentPublication.LocalTask -> synchronized(this) {
                val card = currentNotificationContent(request) ?: return@synchronized false
                // Local task progress has no external content intent or listener authority.
                if (card.packageName != context.packageName || card.contentIntent != null) return@synchronized false
                completeNotificationContentOpen(
                    request, card,
                    allowed = { notificationContentVisible(context) },
                    current = { currentNotificationContent(request) },
                    launch = { launchAppOrIntent(context, context.packageName) },
                    dismiss = {},
                )
            }
        }

    // Callback to dismiss notification from listener
    var onDismissNotification: ((String) -> Unit)? = null

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val _flashlightLevel = MutableStateFlow(1)
    val flashlightLevel: StateFlow<Int> = _flashlightLevel.asStateFlow()

    private val _maxFlashlightLevel = MutableStateFlow(1)
    val maxFlashlightLevel: StateFlow<Int> = _maxFlashlightLevel.asStateFlow()

    // Callbacks for flashlight controls
    var onSetFlashlightLevel: ((Int) -> Boolean)? = null
    var onTurnOffFlashlight: (() -> Boolean)? = null

    private val timerActivity = OwnedRenderedActivity<ActiveTimerState, TimerActionCallbacks>(
        ActiveTimerState(), { it.activityPublication }, { state, token -> state.copy(activityPublication = token) },
    )
    val activeTimerState: StateFlow<ActiveTimerState> = timerActivity.state

    internal fun publishTimer(owner: Any, state: ActiveTimerState, actions: TimerActionCallbacks) =
        timerActivity.publish(owner, state, actions)

    internal fun ownsTimerActions(owner: Any): Boolean = timerActivity.owns(owner)
    internal fun releaseTimerActions(owner: Any): Boolean = timerActivity.release(owner)
    internal fun updateTimerState(owner: Any, state: ActiveTimerState): Boolean = timerActivity.update(owner, state)

    internal fun togglePauseTimer(timer: ActiveTimerState): Boolean =
        timerActivity.dispatch(timer, { it.isActive && !it.isFinished && it.isPaused == timer.isPaused }) { it.togglePause() }

    internal fun endTimer(timer: ActiveTimerState): Boolean =
        timerActivity.dispatch(timer, { it.isActive }) { it.end() }

    val isTimerActive: Boolean
        get() = activeTimerState.value.isActive

    val isLocalTimerActive get() = IslandClockTools.countdown.value.active
    val isStopwatchActive get() = IslandClockTools.stopwatch.value.active

    val isRecordingActive: Boolean
        get() = screenRecordingState.value.isRecording

    val isCallActive: Boolean
        get() = activeCallState.value.isActive

    val isNotificationActive: Boolean
        get() = _activeNotification.value != null

    var dismissMediaOnPause: Boolean = false
    var autoDismissNotifications: Boolean = false
    var autoDismissNotificationSeconds: Int = 3
    private var autoDismissNotificationJob: Job? = null

    val isMediaActive: Boolean
        get() {
            val media = _activeMedia.value ?: return false
            return islandMediaPresent(media.isPlaying, media.title.isNotBlank(), dismissMediaOnPause)
        }

    val isProgressActive: Boolean
        get() = _activeProgress.value != null

    val isChargingActive: Boolean
        get() = _activeCharging.value != null

    val isUnlockActive: Boolean
        get() = _isUnlocked.value

    val isBluetoothActive: Boolean
        get() = _isBluetoothConnected.value

    val isFlashlightActive: Boolean
        get() = _isFlashlightOn.value

    val isAirplaneModeActive: Boolean
        get() = _activeAirplaneMode.value != null

    val isClipboardActive: Boolean
        get() = _activeClipboardEvent.value != null

    val isRingerModeActive: Boolean
        get() = _activeRingerMode.value != null

    val isAlarmActive: Boolean
        get() = _alarmInfo.value != null

    fun updateFlashlightState(
        enabled: Boolean,
        level: Int = _flashlightLevel.value,
        maxLevel: Int = 4,
    ) {
        _isFlashlightOn.value = enabled
        _flashlightLevel.value = level.coerceIn(1, 4)
        _maxFlashlightLevel.value = 4
    }

    fun updateFlashlightLevel(level: Int) {
        _flashlightLevel.value = level.coerceIn(1, 4)
    }

    fun setFlashlightBrightness(level: Int): Boolean = onSetFlashlightLevel?.invoke(level.coerceIn(1, 4)) == true

    /** A successful camera request is not an observed state. Torch callbacks own state and automatic collapse. */
    fun turnOffFlashlight(): Boolean = onTurnOffFlashlight?.invoke() == true

    fun triggerUnlockEvent() {
        unlockJob?.cancel()
        _isUnlocked.value = true
        unlockJob =
            scope.launch {
                delay(TRANSIENT_EVENT_DURATION_MS)
                _isUnlocked.value = false
            }
    }

    fun triggerBluetoothEvent() {
        bluetoothJob?.cancel()
        _isBluetoothConnected.value = true
        bluetoothJob =
            scope.launch {
                delay(TRANSIENT_EVENT_DURATION_MS)
                _isBluetoothConnected.value = false
            }
    }

    fun triggerRingerModeEvent(mode: RingerMode) {
        ringerJob?.cancel()
        _activeRingerMode.value = mode
        ringerJob =
            scope.launch {
                delay(TRANSIENT_EVENT_DURATION_MS)
                _activeRingerMode.value = null
            }
    }

    fun triggerAirplaneModeEvent(isOn: Boolean) {
        airplaneJob?.cancel()
        _activeAirplaneMode.value = isOn
        airplaneJob =
            scope.launch {
                delay(TRANSIENT_EVENT_DURATION_MS)
                _activeAirplaneMode.value = null
            }
    }

    fun triggerClipboardEvent() {
        val now = System.currentTimeMillis()
        if (now - lastClipboardTriggerMs < 350L) return
        lastClipboardTriggerMs = now
        clipboardJob?.cancel()
        _activeClipboardEvent.value = now
        clipboardJob =
            scope.launch {
                delay(TRANSIENT_EVENT_DURATION_MS)
                _activeClipboardEvent.value = null
            }
    }

    fun triggerChargingEvent(
        percentage: Int,
        wattage: Double? = null,
    ) {
        chargingJob?.cancel()
        _activeCharging.value = ChargingInfo(percentage.coerceIn(0, 100), wattage)
        chargingJob =
            scope.launch {
                delay(3000)
                _activeCharging.value = null
            }
    }

    fun updateChargingWattage(wattage: Double?) {
        val current = _activeCharging.value
        if (current != null) {
            _activeCharging.value = current.copy(wattage = wattage)
        }
        val currentPersistent = _persistentCharging.value
        if (currentPersistent != null) {
            _persistentCharging.value = currentPersistent.copy(wattage = wattage)
        }
    }

    fun updatePersistentCharging(
        isCharging: Boolean,
        percentage: Int,
        wattage: Double? = null,
    ) {
        if (isCharging) {
            _persistentCharging.value = ChargingInfo(percentage.coerceIn(0, 100), wattage)
        } else {
            _persistentCharging.value = null
        }
    }

    fun updateMedia(media: MediaInfo?) {
        if (dismissMediaOnPause && media != null && !media.isPlaying) {
            _activeMedia.value = null
            return
        }
        if (media != null && media.packageName == dismissedMediaPackage) {
            if (media.isPlaying) {
                // Playback resumed, un-dismiss!
                dismissedMediaPackage = null
            } else {
                // Still dismissed by user swipe
                _activeMedia.value = null
                return
            }
        }
        _activeMedia.value = media
        if (media?.isPlaying == true) {
            lastMediaPlayingTime = System.currentTimeMillis()
        }
    }

    fun dismissMedia() {
        val current = _activeMedia.value
        dismissedMediaPackage = current?.packageName
        onPauseMedia?.invoke()
        _activeMedia.value = null
        if (_isExpanded.value) {
            collapse()
        }
    }

    fun unDismissMedia(packageName: String? = null) {
        if (packageName == null || dismissedMediaPackage == packageName) {
            dismissedMediaPackage = null
        }
    }

    @Synchronized
    fun updateNotification(notification: NotificationInfo?) {
        if (notification != null && notification.hasProgress) {
            updateProgress(notification)
            return
        }
        autoDismissNotificationJob?.cancel()
        if (_isDeviceLocked.value && notification != null) return
        if (notification != null) clearInstallationPreview()
        burst.post(notification, android.os.SystemClock.elapsedRealtime())
        _conversations.value = burst.entries
        _activeNotification.value = notification
        // A notification key belongs to a single activity kind. Publish the ordinary
        // replacement before removing progress, so a transition never collapses the island.
        if (notification != null) removeProgressItem(notification.key)
        if (notification == null) {
            _isPopInActive.value = false
        } else {
            triggerPopIn(notification.popupDurationMs ?: 4500L)
            scheduleNotificationDismissal()
        }
    }

    private fun scheduleNotificationDismissal() {
        autoDismissNotificationJob?.cancel()
        val active = _activeNotification.value ?: return
        val key = active.key
        if (!autoDismissNotifications) return
        val duration = active.popupDurationMs?.coerceIn(2000L, 12000L) ?: autoDismissNotificationSeconds * 1000L
        autoDismissNotificationJob =
            scope.launch {
                delay(duration)
                val reading = _isExpanded.value && _expandedPriority.value == IslandPriority.POP_NOTIFICATION
                if (autoDismissNotifications && !reading && !_isKeyboardFocused.value && _activeNotification.value?.key == key) {
                    dismissCurrentNotification()
                }
            }
    }

    private val progressRegistry = ProgressRegistry<NotificationInfo>(16, { it.key }, { it.isNavigation })
    private var tripActive = false

    @Synchronized
    fun prioritizeNavigation(enabled: Boolean) {
        tripActive = enabled
        refreshProgress()
    }

    private fun refreshProgress() {
        val entries = progressRegistry.snapshot(tripActive)
        _activeProgressActivities.value = entries
        _activeProgress.value = entries.firstOrNull()
    }

    @Synchronized
    fun updateProgress(progress: NotificationInfo?) {
        if (progress == null) {
            progressRegistry.clear()
        } else {
            progressRegistry.put(progress)
        }
        refreshProgress()
        if (progress != null) {
            removeOrdinaryNotification(progress.key)
        }
    }

    @Synchronized
    fun removeProgressItem(key: String): Boolean {
        if (!progressRegistry.remove(key)) return false
        refreshProgress()
        return true
    }

    /** Ignore a delayed removal callback from an older publication of the same logical task. */
    @Synchronized
    internal fun removeTaskProgressPublication(key: String, publication: String?) {
        val tracked = _activeProgressActivities.value.firstOrNull {
            com.droidisland.app.util.taskProgressRemovalMatches(it.key, it.taskProgressPublication, key, publication)
        } ?: return
        removeProgressItem(tracked.key)
    }

    @Synchronized
    fun removeProgressItems(predicate: (NotificationInfo) -> Boolean) {
        progressRegistry.removeIf { predicate(it) }
        refreshProgress()
    }

    // Called only by synchronized activity update/removal methods. Do not remove
    // progress for the same key: a notification may have just changed activity kind.
    private fun removeOrdinaryNotification(key: String): Boolean {
        val contained = burst.entries.any { it.key == key }
        val active = _activeNotification.value?.key == key
        if (!contained && !active) return false
        burst.remove(key)
        _conversations.value = burst.entries
        if (active) {
            _activeNotification.value = burst.entries.firstOrNull()
            scheduleNotificationDismissal()
            _isPopInActive.value = false
        }
        return true
    }

    @Synchronized
    fun removeNotification(key: String) {
        if (installationPreviewState.value?.key == key) {
            clearInstallationPreview()
            return
        }
        removeOrdinaryNotification(key)
        removeProgressItem(key)
    }

    fun triggerPopIn(durationMs: Long = 4500L) {
        _isPopInActive.value = true
        popInJob?.cancel()
        popInJob =
            scope.launch {
                delay(durationMs.coerceIn(2000L, 12000L)) // Per-app timing; default 4.5 seconds.
                _isPopInActive.value = false
            }
    }

    @Synchronized
    fun dismissCurrentNotification(): Boolean {
        if (installationPreviewState.value != null) {
            clearInstallationPreview()
            return true
        }
        autoDismissNotificationJob?.cancel()
        if (_activeNotification.value == null) return false
        burst.post(null, 0L)
        _conversations.value = emptyList()
        // Dismiss card only, without cancelling actual system notification
        _activeNotification.value = null
        _isPopInActive.value = false
        return true
    }

    @Synchronized
    fun dismissProgress(): Boolean = _activeProgress.value?.key?.let { dismissProgress(it) } ?: false

    @Synchronized
    fun dismissProgress(key: String): Boolean {
        // Dismiss only this island item, not the underlying Android notification or unrelated activity.
        return removeProgressItem(key)
    }

    internal fun publishCall(owner: Any, state: ActiveCallState, actions: CallActionCallbacks) {
        if (state.isActive) clearInstallationPreview()
        callActivity.publish(owner, state, actions)
    }

    fun expand(priority: IslandPriority) {
        if (priority == IslandPriority.POP_NOTIFICATION) {
            autoDismissNotificationJob?.cancel()
        }
        _expandedPriority.value = priority
        _isExpanded.value = true
    }

    internal fun reconcileExpansion(eligiblePriorities: List<IslandPriority>) {
        if (!_isExpanded.value) return
        when (reconcileExpandedActivity(_expandedPriority.value, eligiblePriorities)) {
            ExpansionReconciliation.KEEP -> Unit
            ExpansionReconciliation.CLEAR_SELECTION -> {
                val previous = _expandedPriority.value
                _expandedPriority.value = null
                if (previous == IslandPriority.POP_NOTIFICATION) scheduleNotificationDismissal()
            }

            ExpansionReconciliation.COLLAPSE -> collapse()
        }
    }

    fun collapse() {
        dropInstallationPreview()
        val wasExpanded = _isExpanded.value
        _isExpanded.value = false
        _expandedPriority.value = null
        _isKeyboardFocused.value = false
        if (wasExpanded && _activeNotification.value != null) scheduleNotificationDismissal()
    }

}
