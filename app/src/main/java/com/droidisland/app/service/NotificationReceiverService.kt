package com.droidisland.app.service

import com.droidisland.app.util.NotificationRemovalScope
import com.droidisland.app.util.notificationRemovalScope
import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import com.droidisland.app.data.SettingsRepository
import com.droidisland.app.island.CallActionCallbacks
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.island.NotificationButtonRequest
import com.droidisland.app.island.NotificationCardKind
import com.droidisland.app.island.NotificationContentPublication
import com.droidisland.app.island.NotificationContentRequest
import com.droidisland.app.island.completeNotificationContentOpen
import com.droidisland.app.island.launchObservedNotificationContent
import com.droidisland.app.island.notificationContentVisible
import com.droidisland.app.island.MediaActionCallbacks
import com.droidisland.app.island.RecordingActionCallbacks
import com.droidisland.app.island.TimerActionCallbacks
import com.droidisland.app.model.ActiveCallState
import com.droidisland.app.model.ActiveTimerState
import com.droidisland.app.model.IslandScene
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.forActiveScene
import com.droidisland.app.model.LiveActivityDetails
import com.droidisland.app.model.MediaInfo
import com.droidisland.app.model.NotificationAction
import com.droidisland.app.model.NotificationInfo
import com.droidisland.app.model.ScreenRecordingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class NotificationReceiverService : NotificationListenerService() {
    companion object {
        @Volatile private var instance: NotificationReceiverService? = null
    }

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var settingsRepository: SettingsRepository
    private var currentSettings = IslandSettings()
    @Volatile private var authorizedSettings: IslandSettings? = null
    private val settingsReady: Boolean get() = authorizedSettings != null
    @Volatile private var listenerConnected = false
    private val pendingSpamDismissals = PendingSpamDismissals()

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeMediaController: MediaController? = null
    private val controllerCallbacks = mutableMapOf<MediaController, MediaController.Callback>()
    private val userLikedTracks = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            refreshMedia()
        }

    override fun onCreate() {
        super.onCreate()
        instance?.takeIf { it !== this }?.let { previous ->
            notificationListenerRequests.release(previous)
            previous.clearOngoingCall()
        }
        instance = this
        settingsRepository = SettingsRepository(this)
        applyListenerSettings(null)
        serviceScope.launch {
            // Raw settings (rather than the overlay's synthetic disabled fallback) keep
            // notification authorization unavailable until a genuine read succeeds.
            observeListenerPolicy(settingsRepository.settingsFlow.map(IslandSettings::forActiveScene))
                .catch { failure ->
                    // A terminal decoding failure also revokes the last authorized snapshot.
                    applyListenerSettings(null)
                    Log.e("NotificationReceiver", "Notification authorization policy unavailable", failure)
                }.collectLatest { settings ->
                    applyListenerSettings(settings)
                }
        }

        IslandStateManager.onDismissNotification = { key ->
            // Intentionally no-op: dismissing only dismisses the island card, not the system notification itself
        }

    }

    private fun notificationCardActionAllowed(packageName: String, kind: NotificationCardKind): Boolean {
        val policy = authorizedSettings ?: return false
        if (!canProcessNotifications() || !IslandStateManager.ownsNotificationCardActions(this) ||
            !policy.isEnabled || !allowsPackage(packageName) || !notificationContentVisible(this)
        ) return false
        return when (kind) {
            NotificationCardKind.NOTIFICATION -> policy.showNotifications
            NotificationCardKind.PROGRESS -> policy.showLiveProgress
        }
    }

    /** Re-resolve the exact posted notification and button in the current listener, not from UI state. */
    private fun dispatchNotificationButton(request: NotificationButtonRequest): Boolean {
        fun allowed() = notificationCardActionAllowed(request.packageName, request.kind)

        if (!allowed()) return false
        val card = IslandStateManager.currentNotificationButton(request) ?: return false
        val expected = card.actions.getOrNull(request.actionIndex) ?: return false
        // Query only this selected key, after package and current-card authorization.
        val posted = runCatching {
            getActiveNotifications(arrayOf(request.key)).orEmpty().firstOrNull {
                it.key == request.key && it.packageName == request.packageName && it.postTime == card.timestamp
            }
        }.getOrNull() ?: return false
        val current = runCatching {
            posted.notification?.let(::readNotificationActions)?.getOrNull(request.actionIndex)
        }.getOrNull() ?: return false
        if (current != expected || current.isReply != (request.replyText != null)) return false
        val pending = current.actionIntent ?: return false
        // State mutations use the same lock: a replaced/removed card cannot be dispatched or removed.
        return synchronized(IslandStateManager) {
            if (!allowed() || IslandStateManager.currentNotificationButton(request) !== card) {
                return@synchronized false
            }
            val accepted = dispatchExternalAction(allowed = true, send = {
                if (request.replyText == null) {
                    pending.send()
                } else {
                    val inputKey = current.remoteInputKey ?: error("Reply input is unavailable")
                    val intent = Intent()
                    val input = android.app.RemoteInput.Builder(inputKey).build()
                    android.app.RemoteInput.addResultsToIntent(
                        arrayOf(input),
                        intent,
                        Bundle().apply { putCharSequence(inputKey, request.replyText) },
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        val options = ActivityOptions.makeBasic().apply {
                            pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                        }.toBundle()
                        pending.send(this@NotificationReceiverService, 0, intent, null, null, null, options)
                    } else {
                        pending.send(this@NotificationReceiverService, 0, intent)
                    }
                }
            })
            if (accepted && request.kind == NotificationCardKind.NOTIFICATION &&
                IslandStateManager.currentNotificationButton(request) === card
            ) {
                IslandStateManager.removeNotification(request.key)
            }
            accepted
        }
    }

    /** Re-resolve selected content and authorize the exact publication before launching. */
    private fun dispatchNotificationContent(request: NotificationContentRequest): Boolean {
        if (request.publication !is NotificationContentPublication.Listener) return false
        fun allowed() = notificationCardActionAllowed(request.packageName, request.kind)
        if (!allowed()) return false
        val card = IslandStateManager.currentNotificationContent(request) ?: return false
        val posted = runCatching {
            getActiveNotifications(arrayOf(request.key)).orEmpty().firstOrNull {
                it.key == request.key && it.packageName == request.packageName && it.postTime == card.timestamp
            }
        }.getOrNull() ?: return false
        val notification = posted.notification ?: return false
        // Never silently switch to a newly published content intent with the same notification key.
        val content = notification.contentIntent
        if (content != card.contentIntent) return false
        return synchronized(IslandStateManager) {
            completeNotificationContentOpen(
                request, card, ::allowed,
                current = { IslandStateManager.currentNotificationContent(request) },
                launch = { launchObservedNotificationContent(this, request.packageName, content, request.order) },
                dismiss = { IslandStateManager.dismissOpenedNotification(request) },
            )
        }
    }

    private fun canProcessNotifications(): Boolean = settingsReady && listenerConnected && instance === this

    private fun allowsPackage(source: String): Boolean {
        val policy = authorizedSettings ?: return false
        return listenerAllowsPackage(true, listenerConnected && instance === this, source, packageName, policy.blockedPackages)
    }

    private fun clearListenerMedia() {
        for ((controller, callback) in controllerCallbacks) runCatching { controller.unregisterCallback(callback) }
        controllerCallbacks.clear()
        activeMediaController = null
        if (IslandStateManager.releaseMediaActions(this) || instance === this) IslandStateManager.updateMedia(null)
        com.droidisland.app.island.media.LyricsManager.clear()
        userLikedTracks.clear()
    }

    private fun applyListenerSettings(settings: IslandSettings?) {
        if (instance !== this) return
        val previous = currentSettings
        val wasReady = settingsReady
        authorizedSettings = null
        val tools = com.droidisland.app.tools.SystemToolsManager.getInstance(this)
        tools.setNotificationHistoryPolicy(settings?.blockedPackages?.takeIf { listenerConnected })
        if (settings == null) {
            pendingSpamDismissals.clear()
            clearListenerMedia()
            clearObservedRecording()
            clearOngoingCall()
            clearObservedTimer()
            IslandStateManager.updateNotification(null)
            IslandStateManager.removeProgressItems { it.packageName != packageName }
            appIconCache.evictAll()
            return
        }
        currentSettings = settings
        val filterChanged = !wasReady || previous.blockedPackages != settings.blockedPackages
        if (filterChanged) {
            pendingSpamDismissals.clear()
            // Do not keep previously allowed content when the policy changes.
            IslandStateManager.updateNotification(null)
            IslandStateManager.removeProgressItems { it.packageName != packageName }
            clearListenerMedia()
            if (systemRecordingPackage?.let { it in settings.blockedPackages } == true) clearObservedRecording()
            appIconCache.evictAll()
        }
        if (!settings.showNotifications) IslandStateManager.updateNotification(null)
        if (!settings.showScreenRecording) clearObservedRecording()
        authorizedSettings = settings
        if (filterChanged || previous.showCalls != settings.showCalls) restoreOngoingCall()
        if (filterChanged || previous.showTimer != settings.showTimer) restoreObservedTimer()
        if (filterChanged || previous.showLiveProgress != settings.showLiveProgress) {
            if (settings.showLiveProgress && listenerConnected) restoreLiveProgress()
            else IslandStateManager.removeProgressItems { it.packageName != packageName }
        }
        IslandStateManager.prioritizeNavigation(settings.activeScene == IslandScene.TRIP)
        if (!settings.showMediaLyrics) com.droidisland.app.island.media.LyricsManager.clear()
        IslandStateManager.dismissMediaOnPause = settings.dismissMediaOnPause
        if (settings.showMedia) refreshMedia() else clearListenerMedia()
    }

    private fun canHandleMediaAction(): Boolean =
        selectedMediaActionAllowed(
            ownerAllowed = canProcessNotifications() && currentSettings.showMedia &&
                activeMediaController?.packageName?.let(::allowsPackage) == true && IslandStateManager.ownsMediaActions(this),
            currentGrant = { MediaTransportGateway.hasListenerMediaAccess(this) },
        )

    private fun requestSelectedMedia(send: (MediaController) -> Unit): Boolean {
        if (!canHandleMediaAction()) return false
        val controller = activeMediaController ?: return false
        return try {
            send(controller)
            true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private val mediaActionCallbacks by lazy {
        MediaActionCallbacks(
            pause = { requestSelectedMedia { it.transportControls.pause() } },
            playPause = {
                requestSelectedMedia { controller ->
                    if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                        controller.transportControls.pause()
                    } else {
                        controller.transportControls.play()
                    }
                }
            },
            skipNext = { requestSelectedMedia { it.transportControls.skipToNext() } },
            skipPrevious = { requestSelectedMedia { it.transportControls.skipToPrevious() } },
            toggleLike = toggleLike@{
                if (!canHandleMediaAction()) return@toggleLike
                val controller = activeMediaController
                val notif = controller?.let { activeMediaNotification(it.packageName) }
                var handled = false

                // 1. Try CustomActions on playbackState
                val customActions = controller?.playbackState?.customActions
                val likeAction =
                    customActions?.firstOrNull { ca ->
                        val a = ca.action.lowercase()
                        val n = ca.name?.toString()?.lowercase() ?: ""
                        a.contains("like") || a.contains("favorite") || a.contains("thumb") ||
                            n.contains("like") || n.contains("favorite") || n.contains("thumb")
                    }
                if (likeAction != null && controller != null && canHandleMediaAction()) {
                    try {
                        controller.transportControls.sendCustomAction(likeAction.action, likeAction.extras)
                        handled = true
                    } catch (e: Exception) {
                        Log.e("NotificationReceiver", "Error sending custom action like", e)
                    }
                }

                // 2. Try Notification Actions
                if (!handled && notif?.notification?.actions != null && canHandleMediaAction()) {
                    val notifLikeAction =
                        notif.notification.actions.firstOrNull { action ->
                            val title = action.title?.toString()?.lowercase() ?: ""
                            title.contains("like") || title.contains("favorite") || title.contains("thumb")
                        }
                    if (notifLikeAction?.actionIntent != null) {
                        try {
                            notifLikeAction.actionIntent.send()
                            handled = true
                        } catch (e: Exception) {
                            Log.e("NotificationReceiver", "Error sending notif like action", e)
                        }
                    }
                }

                // 3. Try TransportControls.setRating
                if (!handled && controller != null && canHandleMediaAction()) {
                    val currentMedia = IslandStateManager.activeMedia.value
                    val newLiked = !(currentMedia?.isLiked ?: false)
                    try {
                        val rating = android.media.Rating.newHeartRating(newLiked)
                        controller.transportControls.setRating(rating)
                        handled = true
                    } catch (e: Exception) {
                        try {
                            if (!canHandleMediaAction()) return@toggleLike
                            val thumb = android.media.Rating.newThumbRating(newLiked)
                            controller.transportControls.setRating(thumb)
                            handled = true
                        } catch (e2: Exception) {
                            Log.e("NotificationReceiver", "Error setting rating", e2)
                        }
                    }
                }

                if (!canHandleMediaAction()) return@toggleLike
                val current = IslandStateManager.activeMedia.value
                if (current != null) {
                    val newLiked = !current.isLiked
                    val trackKey = "${current.packageName}::${current.title}"
                    userLikedTracks[trackKey] = newLiked
                    IslandStateManager.updateMedia(current.copy(isLiked = newLiked))
                }
            },
            seekTo = seekTo@{ pos ->
                if (!canHandleMediaAction()) return@seekTo
                try {
                    activeMediaController?.transportControls?.seekTo(pos)
                } catch (e: Exception) {
                    Log.e("NotificationReceiver", "Error seeking", e)
                }
                val current = IslandStateManager.activeMedia.value
                if (current != null) {
                    IslandStateManager.updateMedia(
                        current.copy(
                            positionMs = pos,
                            lastPositionUpdateTimeMs = android.os.SystemClock.elapsedRealtime(),
                        ),
                    )
                }
            },
        )
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        listenerConnected = true
        if (instance === this) {
            IslandStateManager.bindNotificationCardActions(this, ::dispatchNotificationButton, ::dispatchNotificationContent)
            notificationListenerRequests.bind(this, { refreshMedia() }, ::cancelMatchingNotifications)
        }
        try {
            mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            val componentName = ComponentName(this, NotificationReceiverService::class.java)
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionsChangedListener, componentName)
        } catch (e: Exception) {
            Log.e("NotificationReceiver", "Error registering media session listener", e)
        }
        if (canProcessNotifications()) {
            com.droidisland.app.tools.SystemToolsManager.getInstance(this)
                .setNotificationHistoryPolicy(currentSettings.blockedPackages)
            restoreOngoingCall()
            restoreLiveProgress()
            restoreObservedTimer()
            refreshMedia()
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        listenerConnected = false
        notificationListenerRequests.release(this)
        IslandStateManager.releaseNotificationCardActions(this)
        pendingSpamDismissals.clear()
        clearObservedTimer()
        if (IslandStateManager.releaseMediaActions(this)) IslandStateManager.updateMedia(null)
        clearObservedRecording()
        clearOngoingCall()
        if (instance === this) {
            com.droidisland.app.tools.SystemToolsManager.getInstance(this).setNotificationHistoryPolicy(null)
            IslandStateManager.updateNotification(null)
            IslandStateManager.removeProgressItems { it.packageName != packageName }
        }
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            for ((ctrl, cb) in controllerCallbacks) {
                runCatching { ctrl.unregisterCallback(cb) }
            }
            controllerCallbacks.clear()
            activeMediaController = null
        } catch (e: Exception) {
            Log.e("NotificationReceiver", "Error unregistering listener", e)
        }
    }

    override fun onDestroy() {
        if (instance === this) com.droidisland.app.island.media.LyricsManager.clear()
        super.onDestroy()
        listenerConnected = false
        notificationListenerRequests.release(this)
        IslandStateManager.releaseNotificationCardActions(this)
        pendingSpamDismissals.clear()
        clearObservedTimer()
        if (IslandStateManager.releaseMediaActions(this)) IslandStateManager.updateMedia(null)
        clearObservedRecording()
        clearOngoingCall()
        if (instance === this) {
            IslandStateManager.updateNotification(null)
            IslandStateManager.removeProgressItems { it.packageName != packageName }
            com.droidisland.app.tools.SystemToolsManager.getInstance(this).setNotificationHistoryPolicy(null)
            listenerConnected = false
            instance = null
        }
        for ((ctrl, cb) in controllerCallbacks) {
            runCatching { ctrl.unregisterCallback(cb) }
        }
        controllerCallbacks.clear()
        activeMediaController = null
        recordingTimerJob?.cancel()
        callTimerJob?.cancel()
        timerTickJob?.cancel()
        serviceScope.cancel()
    }

    private fun refreshMedia(candidateController: MediaController? = null) {
        if (!canProcessNotifications() || !currentSettings.showMedia) return
        try {
            val componentName = ComponentName(this, NotificationReceiverService::class.java)
            val controllers = mediaSessionManager?.getActiveSessions(componentName)
                ?.filter { allowsPackage(it.packageName) }?.toMutableList() ?: mutableListOf()
            if (candidateController != null && allowsPackage(candidateController.packageName) && controllers.none { it.packageName == candidateController.packageName }) {
                controllers.add(candidateController)
            }
            syncControllers(controllers)
            updateActiveMediaController(controllers)
        } catch (_: Exception) {
            updateMediaInfo()
        }
    }

    private fun syncControllers(controllers: List<MediaController>) {
        val toRemove =
            controllerCallbacks.keys.filter { existing ->
                controllers.none { it.packageName == existing.packageName }
            }
        for (old in toRemove) {
            val cb = controllerCallbacks.remove(old)
            if (cb != null) {
                runCatching { old.unregisterCallback(cb) }
            }
        }

        for (controller in controllers) {
            val already = controllerCallbacks.keys.any { it.packageName == controller.packageName }
            if (!already) {
                val cb =
                    object : MediaController.Callback() {
                        override fun onPlaybackStateChanged(state: PlaybackState?) {
                            refreshMedia()
                        }

                        override fun onMetadataChanged(metadata: MediaMetadata?) {
                            refreshMedia()
                        }

                        override fun onSessionDestroyed() {
                            refreshMedia()
                        }
                    }
                runCatching { controller.registerCallback(cb) }
                controllerCallbacks[controller] = cb
            }
        }
    }

    private fun isControllerPlayingOrBuffering(controller: MediaController): Boolean {
        val state = controller.playbackState?.state ?: return false
        return state == PlaybackState.STATE_PLAYING ||
            state == PlaybackState.STATE_BUFFERING ||
            state == PlaybackState.STATE_FAST_FORWARDING ||
            state == PlaybackState.STATE_REWINDING
    }

    private fun getControllerTitle(controller: MediaController): String? {
        val meta = controller.metadata
        val rawTitle =
            meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
                ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.takeIf { it.isNotBlank() }
                ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION)?.takeIf { it.isNotBlank() }
                ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.takeIf { it.isNotBlank() }
                ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }
        if (!rawTitle.isNullOrBlank()) return rawTitle

        val notif = activeMediaNotification(controller.packageName)
        val notifTitle =
            notif
                ?.notification
                ?.extras
                ?.getCharSequence(Notification.EXTRA_TITLE)
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?: notif
                    ?.notification
                    ?.extras
                    ?.getCharSequence(Notification.EXTRA_TITLE_BIG)
                    ?.toString()
                    ?.takeIf { it.isNotBlank() }
        return notifTitle
    }

    private fun findBestController(controllers: List<MediaController>?): MediaController? {
        if (controllers.isNullOrEmpty()) return null

        if (currentSettings.dismissMediaOnPause) {
            val playingWithMeta =
                controllers.firstOrNull {
                    isControllerPlayingOrBuffering(it) && !getControllerTitle(it).isNullOrBlank()
                }
            if (playingWithMeta != null) return playingWithMeta
            return controllers.firstOrNull { isControllerPlayingOrBuffering(it) }
        }

        // 1. Prioritize any controller that is currently actively playing/buffering with valid title
        val playingWithMeta =
            controllers.firstOrNull {
                isControllerPlayingOrBuffering(it) && !getControllerTitle(it).isNullOrBlank()
            }
        if (playingWithMeta != null) return playingWithMeta

        // 2. If current active controller is still in the list and playing/buffering, keep it!
        val current = activeMediaController
        if (current != null) {
            val stillPresent = controllers.firstOrNull { it.packageName == current.packageName }
            if (stillPresent != null && isControllerPlayingOrBuffering(stillPresent)) {
                return stillPresent
            }
        }

        // 3. Current active controller if still present and has a valid title (paused)
        if (current != null) {
            val stillPresent = controllers.firstOrNull { it.packageName == current.packageName }
            if (stillPresent != null && !getControllerTitle(stillPresent).isNullOrBlank()) {
                return stillPresent
            }
        }

        // 4. Any controller with valid title (e.g. paused music player like Spotify, YouTube)
        val withMeta =
            controllers.firstOrNull {
                !getControllerTitle(it).isNullOrBlank()
            }
        if (withMeta != null) return withMeta

        // 5. Any controller that is currently actively playing/buffering (even without title yet)
        val playing =
            controllers.firstOrNull {
                isControllerPlayingOrBuffering(it)
            }
        if (playing != null) return playing

        // 6. Keep current controller if still in list
        if (current != null) {
            val stillPresent = controllers.firstOrNull { it.packageName == current.packageName }
            if (stillPresent != null) {
                return stillPresent
            }
        }

        return controllers.firstOrNull()
    }

    private fun updateActiveMediaController(controllers: List<MediaController>?) {
        if (!canProcessNotifications() || !currentSettings.showMedia) return
        val best = findBestController(controllers?.filter { allowsPackage(it.packageName) })
        if (best == null) {
            activeMediaController = null
            IslandStateManager.releaseMediaActions(this)
            IslandStateManager.updateMedia(null)
            return
        }

        activeMediaController = best
        IslandStateManager.bindMediaActions(this, mediaActionCallbacks)
        updateMediaInfo()
    }

    private fun updateMediaInfo() {
        if (!canProcessNotifications() || !currentSettings.showMedia) {
            IslandStateManager.updateMedia(null)
            return
        }

        val controller = activeMediaController
        if (controller == null || !allowsPackage(controller.packageName)) {
            IslandStateManager.updateMedia(null)
            return
        }

        val metadata = controller.metadata
        val playbackState = controller.playbackState

        if (metadata == null && playbackState == null) {
            IslandStateManager.updateMedia(null)
            return
        }

        val isPlaying = isControllerPlayingOrBuffering(controller)
        if (currentSettings.dismissMediaOnPause && !isPlaying) {
            IslandStateManager.updateMedia(null)
            return
        }
        val title = getControllerTitle(controller) ?: if (isPlaying) "Playing Audio" else null
        if (title == null) {
            IslandStateManager.updateMedia(null)
            return
        }

        val rawArtist =
            metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.takeIf { it.isNotBlank() }
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_AUTHOR)?.takeIf { it.isNotBlank() }
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_WRITER)?.takeIf { it.isNotBlank() }
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_COMPOSER)?.takeIf { it.isNotBlank() }
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.takeIf { it.isNotBlank() }

        val notif = activeMediaNotification(controller.packageName)
        val notifArtist =
            notif
                ?.notification
                ?.extras
                ?.getCharSequence(Notification.EXTRA_TEXT)
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?: notif
                    ?.notification
                    ?.extras
                    ?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?.toString()
                    ?.takeIf { it.isNotBlank() }
                ?: notif
                    ?.notification
                    ?.extras
                    ?.getCharSequence(Notification.EXTRA_SUB_TEXT)
                    ?.toString()
                    ?.takeIf { it.isNotBlank() }

        val artist =
            rawArtist ?: notifArtist ?: try {
                val pm = packageManager
                val appInfo = pm.getApplicationInfo(controller.packageName, 0)
                pm.getApplicationLabel(appInfo).toString()
            } catch (_: Exception) {
                controller.packageName
            }

        var artBitmap =
            metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        // If bitmap is not directly available, check if artwork URI is provided
        if (artBitmap == null) {
            val uriStr =
                metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                    ?: metadata?.getString(MediaMetadata.METADATA_KEY_ART_URI)
                    ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            if (!uriStr.isNullOrBlank()) {
                artBitmap =
                    runCatching {
                        val uri = Uri.parse(uriStr)
                        contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }.getOrNull()
            }
        }

        // Also check if an active notification from this app provides large icon art
        if (artBitmap == null) {
            artBitmap =
                runCatching {
                    val notifObj = notif?.notification
                    notifObj?.getLargeIcon()?.loadDrawable(this)?.let { drawableToBitmap(it) }
                        ?: (notifObj?.extras?.getParcelable(Notification.EXTRA_LARGE_ICON) as? Bitmap)
                }.getOrNull()
        }

        val appIconBitmap = getAppIconBitmap(controller.packageName)

        var duration = runCatching { metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L }.getOrDefault(0L)
        if (duration <= 0L && notif != null) {
            val maxProgress = notif.notification.extras?.getInt(Notification.EXTRA_PROGRESS_MAX) ?: 0
            val isIndeterminate = notif.notification.extras?.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) ?: false
            if (!isIndeterminate && maxProgress > 0) {
                duration = if (maxProgress > 1000) maxProgress.toLong() else maxProgress * 1000L
            }
        }

        val position = playbackState?.position ?: 0L
        val speed = playbackState?.playbackSpeed?.takeIf { it > 0f } ?: 1f
        val lastUpdate =
            if (playbackState != null && playbackState.lastPositionUpdateTime > 0L) {
                playbackState.lastPositionUpdateTime
            } else {
                android.os.SystemClock.elapsedRealtime()
            }

        // Determine like capability
        val actions = playbackState?.actions ?: 0L
        val supportsRating = (actions and PlaybackState.ACTION_SET_RATING) != 0L
        val hasCustomLike =
            playbackState?.customActions?.any { ca ->
                val a = ca.action.lowercase()
                val n = ca.name?.toString()?.lowercase() ?: ""
                a.contains("like") || a.contains("favorite") || a.contains("thumb") ||
                    n.contains("like") || n.contains("favorite") || n.contains("thumb")
            } ?: false
        val hasNotifLike =
            notif?.notification?.actions?.any { action ->
                val t = action.title?.toString()?.lowercase() ?: ""
                t.contains("like") || t.contains("favorite") || t.contains("thumb")
            } ?: false

        val isKnownMusicApp =
            controller.packageName in
                setOf(
                    "com.google.android.apps.youtube.music",
                    "com.spotify.music",
                    "com.soundcloud.android",
                    "com.apple.android.music",
                    "com.amazon.mp3",
                    "deezer.android.app",
                    "com.aspiro.tidal",
                )

        val canLike = supportsRating || hasCustomLike || hasNotifLike || isKnownMusicApp

        val trackKey = "${controller.packageName}::$title"
        val userExplicitLike = userLikedTracks[trackKey]

        val userRating = metadata?.getRating(MediaMetadata.METADATA_KEY_USER_RATING)
        val isLikedFromRating =
            if (userRating != null && userRating.isRated) {
                userRating.hasHeart() || userRating.isThumbUp
            } else {
                false
            }

        val isLikedFromAction =
            playbackState?.customActions?.any { ca ->
                val a = ca.action.lowercase()
                val n = ca.name?.toString()?.lowercase() ?: ""
                (
                    a.contains("unlike") || n.contains("unlike") || a.contains("remove_like") || n.contains("remove_like") ||
                        a.contains("remove_favorite")
                ) &&
                    !a.contains("like /") && !n.contains("like /")
            } ?: notif?.notification?.actions?.any { action ->
                val t = action.title?.toString()?.lowercase() ?: ""
                (t.contains("unlike") || t.contains("remove like") || t.contains("remove from favorites")) && !t.contains("like /")
            } ?: false

        val isLiked = userExplicitLike ?: (isLikedFromRating || isLikedFromAction)

        val embeddedLyrics =
            metadata?.getString("android.media.metadata.LYRICS")
                ?: metadata?.getString("lyrics")
        if (currentSettings.showMediaLyrics) {
            com.droidisland.app.island.media.LyricsManager.onTrackChanged(
                title = title,
                artist = artist,
                durationMs = duration,
                embeddedLyrics = embeddedLyrics,
            )
        }

        IslandStateManager.updateMedia(
            MediaInfo(
                packageName = controller.packageName,
                title = title,
                artist = artist,
                albumArt = artBitmap,
                appIcon = appIconBitmap,
                sessionActivity = controller.sessionActivity,
                isPlaying = isPlaying,
                durationMs = duration,
                positionMs = position,
                playbackSpeed = speed,
                lastPositionUpdateTimeMs = lastUpdate,
                canLike = canLike,
                isLiked = isLiked,
            ),
        )
    }

    private var systemRecordingKey: String? = null
    private var systemRecordingPackage: String? = null
    private var recordingActionOwner: Any? = null
    private var recordingTimerJob: Job? = null
    private var recordingStartTimeMs: Long = 0L
    private var recordingPausedAtMs: Long = 0L

    private var systemCallKey: String? = null
    private var callTimerJob: Job? = null
    private var callStartTimeMs: Long = 0L
    private var callOwner: Any? = null

    private var systemTimerKey: String? = null
    private var timerTickJob: Job? = null
    private var timerActionOwner: Any? = null

    private fun isTimerNotification(
        sbn: StatusBarNotification,
        notification: Notification,
    ): Boolean {
        val extras = notification.extras ?: return false
        val isCountdown = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        val isClockPkg = isExternalClockPackage(sbn.packageName)
        if (!isClockPkg && !isCountdown) return false

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.lowercase(java.util.Locale.ROOT) ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.lowercase(java.util.Locale.ROOT) ?: ""
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.lowercase(java.util.Locale.ROOT) ?: ""
        val channelId = notification.channelId?.lowercase(java.util.Locale.ROOT) ?: ""
        val combined = "$title $text $subText $channelId"

        if (combined.contains("stopwatch") || combined.contains("upcoming alarm") || combined.contains("alarm in")) {
            return false
        }

        if (isCountdown) return true

        val actionTitles = notification.actions?.mapNotNull { it?.title?.toString()?.lowercase(java.util.Locale.ROOT) } ?: emptyList()
        val hasTimerAction =
            actionTitles.any {
                it.contains("pause") || it.contains("resume") || it.contains("start") ||
                    it.contains("stop") || it.contains("delete") || it.contains("reset") || it.contains("add 1")
            }
        val hasTimerKeyword = combined.contains("timer") || combined.contains("time's up") || combined.contains("countdown")
        return hasTimerKeyword || (isClockPkg && (hasTimerAction || channelId.contains("timer")))
    }

    private fun extractTimerFromRemoteViews(
        sbn: StatusBarNotification,
        notification: Notification,
        nowElapsed: Long,
    ): TimerRemoteViewsData {
        val remoteViewsList = mutableListOf<RemoteViews>()
        @Suppress("DEPRECATION")
        notification.contentView?.let { remoteViewsList.add(it) }
        @Suppress("DEPRECATION")
        notification.bigContentView?.let { remoteViewsList.add(it) }
        @Suppress("DEPRECATION")
        notification.headsUpContentView?.let { remoteViewsList.add(it) }

        if (remoteViewsList.isEmpty()) {
            runCatching {
                val builder = Notification.Builder.recoverBuilder(this, notification)
                builder.createContentView()?.let { remoteViewsList.add(it) }
                builder.createBigContentView()?.let { remoteViewsList.add(it) }
            }
        }

        if (remoteViewsList.isEmpty()) return TimerRemoteViewsData()

        val pkgContext =
            runCatching {
                createPackageContext(sbn.packageName, Context.CONTEXT_IGNORE_SECURITY)
            }.getOrDefault(this)

        var bestChronoBase = 0L
        var bestChronoCountdown = false
        var bestParsedDuration: Long? = null
        var isNegativeOvertime = false
        val extractedTexts = mutableListOf<String>()
        var labelCandidate: String? = null

        val actionWords =
            setOf(
                "pause",
                "resume",
                "start",
                "stop",
                "delete",
                "reset",
                "dismiss",
                "cancel",
                "end",
                "+1:00",
                "+ 1:00",
                "+1 min",
                "add 1 min",
            )

        fun visitView(view: View) {
            if (view.visibility != View.VISIBLE) return
            when (view) {
                is Chronometer -> {
                    val base = view.base
                    val isCd = view.isCountDown
                    if (base > 0L && (bestChronoBase == 0L || (base > nowElapsed && bestChronoBase <= nowElapsed))) {
                        bestChronoBase = base
                        bestChronoCountdown = isCd
                    }
                    val cText =
                        view.text
                            ?.toString()
                            ?.trim()
                            .orEmpty()
                    if (cText.isNotEmpty()) {
                        extractedTexts.add(cText)
                        if (cText.startsWith("-") || cText.startsWith("−")) {
                            isNegativeOvertime = true
                        } else if (bestParsedDuration == null) {
                            bestParsedDuration = parseDurationMsFromText(cText)
                        }
                    }
                }

                is TextView -> {
                    if (view !is Button) {
                        val t =
                            view.text
                                ?.toString()
                                ?.trim()
                                .orEmpty()
                        val lower = t.lowercase(java.util.Locale.ROOT)
                        if (t.isNotEmpty() && lower !in actionWords && !lower.startsWith("+")) {
                            extractedTexts.add(t)
                            if (t.startsWith("-") || t.startsWith("−")) {
                                isNegativeOvertime = true
                            } else {
                                val parsed = parseDurationMsFromText(t)
                                if (parsed != null && bestParsedDuration == null) {
                                    bestParsedDuration = parsed
                                } else if (parsed == null && labelCandidate == null &&
                                    !lower.equals("timer", ignoreCase = true) &&
                                    !lower.contains("paused") &&
                                    !lower.contains("time's up") &&
                                    !lower.contains("expired")
                                ) {
                                    labelCandidate = t
                                }
                            }
                        }
                    }
                }
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    visitView(view.getChildAt(i))
                }
            }
        }

        for (rv in remoteViewsList) {
            val inflated = runCatching { rv.apply(pkgContext, FrameLayout(pkgContext)) }.getOrNull() ?: continue
            visitView(inflated)
        }

        return TimerRemoteViewsData(
            chronometerBaseElapsedMs = bestChronoBase,
            isChronometerCountDown = bestChronoCountdown,
            parsedDurationMs = bestParsedDuration,
            isNegativeOvertime = isNegativeOvertime,
            extractedTexts = extractedTexts,
            labelCandidate = labelCandidate,
        )
    }

    private fun clearObservedTimer() {
        systemTimerKey = null
        timerTickJob?.cancel()
        timerTickJob = null
        timerActionOwner?.let(IslandStateManager::releaseTimerActions)
        timerActionOwner = null
    }

    private fun restoreObservedTimer(excludingKey: String? = null) {
        clearObservedTimer()
        if (!canProcessNotifications() || !currentSettings.showTimer) return
        val candidates = runCatching { activeNotifications.orEmpty().asIterable() }.getOrDefault(emptyList())
        val timer = selectRestorableTimer(
            candidates = candidates,
            allowed = { it.key != excludingKey && allowsPackage(it.packageName) },
            isTimer = { sbn -> sbn.notification?.let { isTimerNotification(sbn, it) } == true },
            postedAt = { it.postTime },
        )
        if (timer != null) handleTimerNotification(timer)
    }

    private fun handleTimerNotification(sbn: StatusBarNotification) {
        if (!currentSettings.showTimer || !allowsPackage(sbn.packageName)) return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return
        val previous = IslandStateManager.activeTimerState.value.takeIf { systemTimerKey == sbn.key } ?: ActiveTimerState()
        systemTimerKey = sbn.key

        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val rvData = extractTimerFromRemoteViews(sbn, notification, nowElapsed)

        fun textField(key: String) = extras.getCharSequence(key)?.toString()?.trim().orEmpty()
        val title = textField(Notification.EXTRA_TITLE)
        val otherTexts = listOf(
            textField(Notification.EXTRA_TEXT),
            textField(Notification.EXTRA_BIG_TEXT),
            textField(Notification.EXTRA_SUB_TEXT),
            textField(Notification.EXTRA_SUMMARY_TEXT),
            textField(Notification.EXTRA_INFO_TEXT),
        ) + extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty()
            .mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }

        val actions = timerCommands(notification)

        val observed = resolveExternalTimerObservation(
            evidence = TimerNotificationEvidence(
                packageName = sbn.packageName,
                title = title,
                remainingExtraTexts = otherTexts,
                remoteViews = rvData,
                hasResumeAction = actions.resume != null,
                isCountdown = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false),
                showChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false),
                whenWallMs = notification.`when`,
            ),
            previous = previous,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
        ).copy(contentIntent = notification.contentIntent)

        val owner = Any()
        timerActionOwner = owner
        val timerKey = sbn.key
        fun ownsCurrentTimer(): Boolean = currentSettings.showTimer && allowsPackage(sbn.packageName) &&
            systemTimerKey == timerKey && IslandStateManager.ownsTimerActions(owner)
        fun authorized(): Boolean = ownsCurrentTimer() && MediaTransportGateway.hasListenerMediaAccess(this)
        val pauseOrResume = if (observed.isPaused) actions.resume else actions.pause
        IslandStateManager.publishTimer(
            owner, observed,
            TimerActionCallbacks(
                togglePause = {
                    dispatchObservedActivityAction(
                        expected = pauseOrResume,
                        authorized = ::authorized,
                        reread = { currentActivityNotification(sbn)?.let(::timerCommands)?.let { if (observed.isPaused) it.resume else it.pause } },
                        send = { it.send() },
                    ) { failure -> Log.w("NotificationReceiver", "Timer app did not accept its pause or resume action", failure) }
                },
                end = {
                    dispatchObservedActivityAction(
                        expected = actions.end,
                        authorized = ::authorized,
                        reread = { currentActivityNotification(sbn)?.let(::timerCommands)?.end },
                        send = { it.send() },
                    ) { failure -> Log.w("NotificationReceiver", "Timer app did not accept its end action", failure) }
                },
            ),
        )

        timerTickJob?.cancel()
        timerTickJob = null
        // Each authorized notification observation re-evaluates and starts/stops the ticker.
        // In particular a posted running state after resume starts a fresh job, even if the old job ended while paused.
        if (shouldTickExternalTimer(observed.isActive, observed.isPaused, observed.isFinished, observed.endTimeElapsedMs)) {
            timerTickJob =
                serviceScope.launch {
                    while (isActive) {
                        delay(500L)
                        if (!ownsCurrentTimer()) break
                        val cur = IslandStateManager.activeTimerState.value
                        if (!shouldTickExternalTimer(cur.isActive, cur.isPaused, cur.isFinished, cur.endTimeElapsedMs)) break
                        val rem = cur.computeRemainingMs()
                        IslandStateManager.updateTimerState(
                            owner, cur.copy(
                                remainingMs = rem,
                                isFinished = rem <= 0L,
                            ),
                        )
                        if (rem <= 0L) break
                    }
                }
        }
    }

    private fun isOngoingCallNotification(
        sbn: StatusBarNotification,
        notification: Notification,
    ): Boolean {
        val isOngoing =
            sbn.isOngoing ||
                (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                (notification.flags and Notification.FLAG_NO_CLEAR) != 0
        if (!isOngoing) return false

        val extras = notification.extras ?: return false
        val template = extras.getString(Notification.EXTRA_TEMPLATE) ?: ""
        val isCallCategory = notification.category == Notification.CATEGORY_CALL || template.contains("CallStyle")

        val phase =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (extras.getInt(Notification.EXTRA_CALL_TYPE, -1)) {
                    Notification.CallStyle.CALL_TYPE_ONGOING -> CallNotificationPhase.ONGOING
                    Notification.CallStyle.CALL_TYPE_INCOMING -> CallNotificationPhase.INCOMING
                    Notification.CallStyle.CALL_TYPE_SCREENING -> CallNotificationPhase.SCREENING
                    else -> null
                }
            } else {
                null
            }
        val pkg = sbn.packageName.lowercase(java.util.Locale.ROOT)
        val isDialerPkg =
            pkg.contains("dialer") || pkg.contains("incallui") || pkg.contains("telecom") || pkg.contains("phone") ||
                pkg == "com.whatsapp" || pkg == "org.telegram.messenger" || pkg == "com.discord" || pkg == "com.viber.voip" ||
                pkg == "com.facebook.orca"
        return isOngoingCallDetails(
            phase = phase,
            actionTitles = notification.actions.orEmpty().mapNotNull { it?.title?.toString() },
            isCallCategory = isCallCategory,
            isDialer = isDialerPkg,
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
            subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty(),
        )
    }

    private fun restoreOngoingCall(excludingKey: String? = null) {
        if (!canProcessNotifications() || !currentSettings.showCalls) {
            clearOngoingCall()
            return
        }
        val call =
            runCatching { activeNotifications.orEmpty() }
                .getOrDefault(emptyArray())
                .asSequence()
                .filter {
                    it.key != excludingKey && allowsPackage(it.packageName)
                }.filter { sbn -> sbn.notification?.let { isOngoingCallNotification(sbn, it) } == true }
                .maxByOrNull { it.postTime }
        if (call != null) handleOngoingCallNotification(call) else clearOngoingCall()
    }

    private fun handleOngoingCallNotification(sbn: StatusBarNotification) {
        if (!currentSettings.showCalls || !allowsPackage(sbn.packageName)) return
        val notification = sbn.notification ?: return
        val isNewCall = systemCallKey != sbn.key || callOwner?.let(IslandStateManager::ownsCall) != true
        if (isNewCall) {
            clearOngoingCall()
            callOwner = Any()
        }
        systemCallKey = sbn.key
        val owner = checkNotNull(callOwner)
        val extras = notification.extras

        val rawTitle =
            extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() }
                ?: extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.takeIf { it.isNotBlank() }
                ?: run {
                    val person = extras?.getParcelable("android.callPerson") as? android.app.Person
                    person?.name?.toString()?.takeIf { it.isNotBlank() }
                }
                ?: "Active Call"

        val actions = notification.actions.orEmpty().filter { it?.actionIntent != null }
        val callStyleHangUp =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                extras?.getInt(Notification.EXTRA_CALL_TYPE, -1) == Notification.CallStyle.CALL_TYPE_ONGOING
            ) {
                // CallStyle carries the real hang-up PendingIntent independently of its translated label.
                @Suppress("DEPRECATION")
                (extras.getParcelable(Notification.EXTRA_HANG_UP_INTENT) as? PendingIntent)
                    ?.takeIf { it.creatorPackage == sbn.packageName }
            } else {
                null
            }
        val labeledHangUp =
            findHangUpAction(actions.map { it.title?.toString() })
                ?.let { actions[it].actionIntent }
        val activeEndCallIntent = callStyleHangUp ?: labeledHangUp
        val audioActions = actions.filter { it.actionIntent != activeEndCallIntent }
        val activeMuteOrSpeakerAction =
            findCallAudioAction(audioActions.map { it.title?.toString() })?.let(audioActions::get)
        val audioAction = callAudioAction(activeMuteOrSpeakerAction?.title?.toString())

        fun ownsCurrentCall(): Boolean =
            currentSettings.showCalls && allowsPackage(sbn.packageName) &&
                systemCallKey == sbn.key && IslandStateManager.ownsCall(owner)
        val callActions = CallActionCallbacks(
            end = {
                dispatchExternalAction(ownsCurrentCall(), activeEndCallIntent?.let { { it.send() } }) { failure ->
                    Log.w("NotificationReceiver", "Call app did not accept the hang-up action", failure)
                }
            },
            toggleAudio = {
                dispatchExternalAction(ownsCurrentCall(), activeMuteOrSpeakerAction?.actionIntent?.let { { it.send() } }) { failure ->
                    Log.w("NotificationReceiver", "Call app did not accept its audio action", failure)
                }
            },
        )

        val chronometerBase = notification.`when`
        if (isNewCall) {
            callStartTimeMs =
                if (chronometerBase > 0L && chronometerBase <= System.currentTimeMillis()) {
                    chronometerBase
                } else if (sbn.postTime > 0L && sbn.postTime <= System.currentTimeMillis()) {
                    sbn.postTime
                } else {
                    System.currentTimeMillis()
                }
        } else if (chronometerBase > 0L && chronometerBase <= System.currentTimeMillis()) {
            callStartTimeMs = chronometerBase
        }

        val elapsedSeconds = ((System.currentTimeMillis() - callStartTimeMs) / 1000).coerceAtLeast(0L)
        IslandStateManager.publishCall(
            owner,
            ActiveCallState(
                isActive = true,
                callerName = rawTitle,
                packageName = sbn.packageName,
                durationSeconds = elapsedSeconds,
                isMuted = audioAction?.let { !it.isSpeakerControl && it.highlighted } == true,
                isSpeaker = audioAction?.let { it.isSpeakerControl && it.highlighted } == true,
                audioActionIsSpeaker = audioAction?.isSpeakerControl == true,
                audioActionLabel = activeMuteOrSpeakerAction?.title?.toString(),
                contentIntent = notification.contentIntent,
            ),
            callActions,
        )

        if (callTimerJob == null || callTimerJob?.isActive != true) {
            callTimerJob =
                serviceScope.launch {
                    while (isActive) {
                        delay(1000)
                        if (!ownsCurrentCall()) break
                        val elapsed = ((System.currentTimeMillis() - callStartTimeMs) / 1000).coerceAtLeast(0L)
                        if (!IslandStateManager.tickCall(owner, elapsed)) break
                    }
                }
        }
    }

    private fun clearOngoingCall() {
        systemCallKey = null
        callTimerJob?.cancel()
        callTimerJob = null
        callOwner?.let(IslandStateManager::releaseCall)
        callOwner = null
    }

    private fun isScreenRecordingSavedNotification(
        sbn: StatusBarNotification,
        notification: Notification,
    ): Boolean {
        val extras = notification.extras
        val title = (extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "").lowercase()
        val text = (extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: "").lowercase()
        val subText = (extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString() ?: "").lowercase()
        val combined = "$title $text $subText"

        return combined.contains("saved") ||
            combined.contains("finished") ||
            combined.contains("completed") ||
            combined.contains("tap to view") ||
            combined.contains("tap to share") ||
            combined.contains("share") ||
            combined.contains("deleted") ||
            combined.contains("ready")
    }

    private fun isScreenRecordingNotification(
        sbn: StatusBarNotification,
        notification: Notification,
    ): Boolean {
        // 1. If it's a "saved" / completed notification, it's NOT an active screen recording!
        if (isScreenRecordingSavedNotification(sbn, notification)) {
            return false
        }

        // 2. Active screen recording MUST be ongoing (cannot be dismissed while recording)
        val isOngoing =
            sbn.isOngoing ||
                (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                (notification.flags and Notification.FLAG_NO_CLEAR) != 0
        if (!isOngoing) {
            return false
        }

        val pkg = sbn.packageName.lowercase()
        val channelId = notification.channelId?.lowercase() ?: ""
        val extras = notification.extras
        val title = (extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "").lowercase()
        val text = (extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: "").lowercase()
        val subText = (extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString() ?: "").lowercase()

        val isRecordingText =
            title.contains("screen record") ||
                title.contains("recording screen") ||
                title.contains("screen recording") ||
                title.contains("screen recorder") ||
                title.contains("recording display") ||
                text.contains("screen record") ||
                text.contains("recording screen") ||
                text.contains("screen recording") ||
                subText.contains("recording screen")

        val isRecordingPkg =
            pkg.contains("screenrecorder") ||
                pkg.contains("screen_recorder") ||
                pkg.contains("screenrecord") ||
                pkg.contains("hecorat.screenrecorder") ||
                pkg == "com.android.systemui" ||
                pkg == "com.google.android.systemui"

        val isRecordingChannel =
            channelId.contains("screen_record") ||
                channelId.contains("screenrecord") ||
                channelId.contains("screen_capture")

        return (isRecordingChannel && (isRecordingText || isRecordingPkg)) ||
            (isRecordingPkg && isRecordingText) ||
            title.contains("recording screen") ||
            title.contains("screen recording") ||
            title.contains("screen recorder") ||
            text.contains("recording screen") ||
            text.contains("screen recording") ||
            text.contains("screen recorder")
    }

    private fun clearObservedRecording() {
        val owner = recordingActionOwner
        recordingActionOwner = null
        systemRecordingKey = null
        systemRecordingPackage = null
        recordingTimerJob?.cancel()
        recordingTimerJob = null
        if (owner != null) IslandStateManager.releaseRecordingActions(owner)
    }

    private fun handleScreenRecordingNotification(sbn: StatusBarNotification) {
        if (!currentSettings.showScreenRecording || !allowsPackage(sbn.packageName)) return
        val notification = sbn.notification ?: return
        val isNewRecording = systemRecordingKey != sbn.key || recordingActionOwner == null
        if (isNewRecording) {
            clearObservedRecording()
            systemRecordingKey = sbn.key
            systemRecordingPackage = sbn.packageName
            recordingActionOwner = Any()
        }
        val owner = recordingActionOwner ?: return
        // Do not reclaim an older observed recording after the local recorder became the active owner.
        if (!isNewRecording && !IslandStateManager.ownsRecordingActions(owner)) return

        val commands = recordingCommands(notification)
        fun ownsCurrentRecording(): Boolean = currentSettings.showScreenRecording && allowsPackage(sbn.packageName) &&
            systemRecordingKey == sbn.key && IslandStateManager.ownsRecordingActions(owner)
        fun authorized(): Boolean = ownsCurrentRecording() && MediaTransportGateway.hasListenerMediaAccess(this)

        // Dispatch does not prove a remote recording changed. Only notification evidence updates pause state.
        val now = System.currentTimeMillis()
        val previous = IslandStateManager.screenRecordingState.value
        val starting = isNewRecording || recordingTimerJob?.isActive != true || !previous.isRecording
        val observedPaused = observedRecordingPaused(commands.keys, previous = !starting && previous.isPaused)
        if (starting) {
            recordingStartTimeMs = sbn.postTime.takeIf { it > 0 && it <= now } ?: now
            recordingPausedAtMs = if (observedPaused) now else 0L
        } else if (observedPaused != previous.isPaused) {
            if (observedPaused) {
                recordingPausedAtMs = now
            } else if (recordingPausedAtMs > 0) {
                recordingStartTimeMs += (now - recordingPausedAtMs).coerceAtLeast(0L)
                recordingPausedAtMs = 0L
            }
        }
        val state = if (starting) {
            ScreenRecordingState(isRecording = true, durationSeconds = ((now - recordingStartTimeMs) / 1000).coerceAtLeast(0L), isPaused = observedPaused)
        } else previous.copy(isPaused = observedPaused)
        val command = if (observedPaused) RecordingCommand.RESUME else RecordingCommand.PAUSE
        fun dispatch(command: RecordingCommand): Boolean = dispatchObservedActivityAction(
            expected = commands[command],
            authorized = ::authorized,
            reread = { currentActivityNotification(sbn)?.let(::recordingCommands)?.get(command) },
            send = { it.send() },
        ) { failure -> Log.w("NotificationReceiver", "Recording app did not accept its action", failure) }
        IslandStateManager.publishRecording(
            owner, state,
            RecordingActionCallbacks(stop = { dispatch(RecordingCommand.STOP) }, togglePause = { dispatch(command) }),
        )
        if (starting) {
            recordingTimerJob?.cancel()
            recordingTimerJob = serviceScope.launch {
                while (isActive) {
                    delay(1000)
                    if (!ownsCurrentRecording()) break
                    val current = IslandStateManager.screenRecordingState.value
                    if (!current.isPaused) {
                        val elapsed = ((System.currentTimeMillis() - recordingStartTimeMs) / 1000).coerceAtLeast(0L)
                        IslandStateManager.updateRecordingState(owner, current.copy(isRecording = true, durationSeconds = elapsed))
                    }
                }
            }
        }
    }

    /** Re-resolve the exact posted notification, never a different replacement package/key. */
    private fun currentActivityNotification(expected: StatusBarNotification): Notification? =
        runCatching {
            getActiveNotifications(arrayOf(expected.key)).orEmpty().firstOrNull {
                it.key == expected.key && it.packageName == expected.packageName && it.postTime == expected.postTime
            }?.notification
        }.getOrNull()

    private fun timerCommands(notification: Notification): TimerNotificationActions<PendingIntent> =
        timerNotificationActions(
            notification.actions.orEmpty().mapNotNull { action ->
                val label = action?.title?.toString() ?: return@mapNotNull null
                val intent = action.actionIntent ?: return@mapNotNull null
                label to intent
            },
        )

    private fun recordingCommands(notification: Notification): Map<RecordingCommand, PendingIntent> =
        notification.actions.orEmpty().mapNotNull { candidate ->
            val action = candidate ?: return@mapNotNull null
            val command = recordingCommand(action.title?.toString()) ?: return@mapNotNull null
            action.actionIntent?.let { command to it }
        }.toMap()

    private fun liveDetails(
        sbn: StatusBarNotification,
        notification: Notification,
    ): LiveActivityDetails? {
        val extras = notification.extras ?: return null

        fun field(key: String) = extras.getCharSequence(key)?.toString().orEmpty()
        return LiveActivityDetails.parse(
            sbn.packageName,
            notification.category,
            sbn.isOngoing || (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0,
            (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0,
            extras.getInt(Notification.EXTRA_PROGRESS, -1),
            extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0),
            extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false),
            field(Notification.EXTRA_TITLE).ifBlank { field(Notification.EXTRA_TITLE_BIG) },
            field(Notification.EXTRA_TEXT),
            field(Notification.EXTRA_BIG_TEXT),
            field(Notification.EXTRA_SUB_TEXT),
            field(Notification.EXTRA_INFO_TEXT),
        )
    }

    /** Preserve the source's actions without firing them, including after a listener reconnect. */
    private fun readNotificationActions(notification: Notification): List<NotificationAction> {
        val actions = mutableListOf<NotificationAction>()
        notification.actions?.forEach { action ->
            if (action != null && !action.title.isNullOrBlank()) {
                val remoteInput = action.remoteInputs?.firstOrNull()
                val choices = remoteInput?.choices?.map { it.toString() } ?: emptyList()
                actions.add(
                    NotificationAction(
                        title = action.title.toString(),
                        actionIntent = action.actionIntent,
                        remoteInputKey = remoteInput?.resultKey,
                        remoteInputLabel = remoteInput?.label?.toString(),
                        remoteInputChoices = choices,
                    ),
                )
            }
        }
        val isMessage =
            notification.category == Notification.CATEGORY_MESSAGE ||
                notification.extras?.containsKey(Notification.EXTRA_MESSAGES) == true
        return if (isMessage) actions.sortedByDescending { it.isReply }.take(3) else actions.take(3)
    }

    private fun notificationTitle(notification: Notification): String? =
        notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: notification.extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()

    private fun notificationText(notification: Notification): String? =
        notification.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: notification.extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: notification.extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()

    private fun notificationOngoing(sbn: StatusBarNotification, notification: Notification): Boolean =
        sbn.isOngoing || (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0

    private fun buildNotificationInfo(
        sbn: StatusBarNotification,
        notification: Notification,
        appName: String,
        details: LiveActivityDetails?,
        iconBitmap: Bitmap?,
        popupDurationMs: Long? = null,
    ): NotificationInfo {
        val isMessage =
            notification.category == Notification.CATEGORY_MESSAGE ||
                notification.extras?.containsKey(Notification.EXTRA_MESSAGES) == true
        val conversation =
            if (details == null && isMessage) {
                val pkg = sbn.packageName
                notification.shortcutId?.takeIf { it.isNotBlank() }?.let { "${sbn.uid}:$pkg:$it" } ?: sbn.key
            } else {
                null
            }
        return listenerNotificationInfo(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appName,
            title = notificationTitle(notification),
            text = notificationText(notification),
            timestamp = sbn.postTime,
            ongoing = notificationOngoing(sbn, notification),
            details = details,
            actions = readNotificationActions(notification),
            iconBitmap = iconBitmap,
            contentIntent = notification.contentIntent,
            conversationId = conversation,
            popupDurationMs = popupDurationMs,
        ).copy(listenerActionToken = Any())
    }

    /** Restore only currently posted, compatible live activities; never replay ordinary alerts, lighting or history. */
    private fun restoreLiveProgress() {
        IslandStateManager.removeProgressItems { it.packageName != packageName || it.packageName in currentSettings.blockedPackages }
        if (!currentSettings.showLiveProgress || !canProcessNotifications()) return
        runCatching {
            activeNotifications?.sortedBy { it.postTime }?.forEach { sbn ->
                if (!allowsPackage(sbn.packageName)) return@forEach
                val notification = sbn.notification ?: return@forEach
                if (isMediaNotification(sbn, notification) || isTimerNotification(sbn, notification) ||
                    isOngoingCallNotification(sbn, notification) || isScreenRecordingNotification(sbn, notification)
                ) {
                    return@forEach
                }
                val details = liveDetails(sbn, notification) ?: return@forEach
                val label =
                    runCatching {
                        val pm = packageManager
                        pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
                    }.getOrDefault(sbn.packageName)
                IslandStateManager.updateProgress(
                    buildNotificationInfo(sbn, notification, label, details, extractNotificationBitmap(notification, sbn.packageName)),
                )
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null || !allowsPackage(sbn.packageName)) return
        val toolsManager =
            com.droidisland.app.tools.SystemToolsManager
                .getInstance(this)
        val lightingCfg = toolsManager.notificationLightingConfig.value
        val filterCfg = toolsManager.notificationFilterConfig.value
        if (!currentSettings.showNotifications && !currentSettings.showLiveProgress && !currentSettings.showScreenRecording &&
            !currentSettings.showCalls &&
            !currentSettings.showTimer && !currentSettings.showMedia &&
            !lightingCfg.enabled &&
            !filterCfg.historyEnabled &&
            !filterCfg.keywordFilterEnabled
        ) {
            return
        }

        val packageName = sbn.packageName

        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        // 0. If a "screen recording saved" notification arrives, immediately shut down recording state
        if (isScreenRecordingSavedNotification(sbn, notification)) {
            val pkg = sbn.packageName.lowercase()
            val channelId = notification.channelId?.lowercase() ?: ""
            if (pkg.contains("screenrecord") || pkg == "com.android.systemui" || pkg == "com.google.android.systemui" ||
                channelId.contains("screen_record") ||
                systemRecordingKey == sbn.key
            ) {
                if (systemRecordingPackage == sbn.packageName || systemRecordingKey == sbn.key) {
                    clearObservedRecording()
                }
                return
            }
        }

        // 1. Detect system screen recording notifications
        if (isScreenRecordingNotification(sbn, notification)) {
            if (currentSettings.showScreenRecording) {
                handleScreenRecordingNotification(sbn)
            }
            return
        }

        // 1B. Detect active ongoing phone call notifications
        if (isOngoingCallNotification(sbn, notification)) {
            if (settingsReady && currentSettings.showCalls) {
                handleOngoingCallNotification(sbn)
            }
            return
        } else if (systemCallKey == sbn.key) {
            // Another active call may remain (e.g. while switching between calls).
            restoreOngoingCall(excludingKey = sbn.key)
        }

        // 1C. Detect active device timer notifications
        if (isTimerNotification(sbn, notification)) {
            if (currentSettings.showTimer) {
                handleTimerNotification(sbn)
            }
            return
        } else if (systemTimerKey == sbn.key) {
            restoreObservedTimer(excludingKey = sbn.key)
        }

        // 2. Skip media notifications (Media controls are handled exclusively via MediaSessionManager with slider & controls)
        if (isMediaNotification(sbn, notification)) {
            val token: android.media.session.MediaSession.Token? =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, android.media.session.MediaSession.Token::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    extras.getParcelable(Notification.EXTRA_MEDIA_SESSION) as? android.media.session.MediaSession.Token
                } ?: run {
                    @Suppress("DEPRECATION")
                    extras.getParcelable("android.mediaSession") as? android.media.session.MediaSession.Token
                }

            val directController =
                token?.let {
                    runCatching { MediaController(this, it) }.getOrNull()
                }
            refreshMedia(directController)
            return
        }

        // 3. Only display measurements / shipment or route details explicitly provided by source notifications.
        val classified = liveDetails(sbn, notification)
        val details =
            classified?.takeUnless {
                !currentSettings.showLiveProgress && it.kind == LiveActivityDetails.Kind.DELIVERY
            }
        val hasProgress = details != null
        val isOngoing = notificationOngoing(sbn, notification)
        // A notification may be updated from a live download into a completed ordinary notification.
        if (!hasProgress || !currentSettings.showLiveProgress) IslandStateManager.removeProgressItem(sbn.key)

        // Separate check: live progress notifications vs normal notification alerts
        if (hasProgress) {
            if (!currentSettings.showLiveProgress) return
        } else {
            if (!currentSettings.showNotifications && !lightingCfg.enabled && !filterCfg.historyEnabled &&
                !filterCfg.keywordFilterEnabled
            ) {
                return
            }
        }

        // Skip ongoing notifications UNLESS they report live progress (e.g. downloads, navigation)
        if (isOngoing && !hasProgress) return

        val title = notificationTitle(notification)
        val text = notificationText(notification)

        if (title.isNullOrBlank() && text.isNullOrBlank() && !hasProgress) return

        val appName =
            try {
                val pm = packageManager
                val appInfo = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(appInfo).toString()
            } catch (e: Exception) {
                packageName
            }

        if (!hasProgress) {
            val isSpam = filterCfg.keywordFilterEnabled && toolsManager.matchesSpamKeyword(title, text, appName)
            if (isSpam) {
                val historyId = if (filterCfg.historyEnabled) {
                    toolsManager.recordNotificationHistory(
                        packageName = packageName,
                        appName = appName,
                        title = title.orEmpty(),
                        text = text.orEmpty(),
                        autoDismissed = false,
                    )
                } else {
                    null
                }
                if (historyId != null) {
                    pendingSpamDismissals.remember(sbn.key, historyId, sbn.postTime, SystemClock.elapsedRealtime())
                }
                if (runCatching { cancelNotification(sbn.key) }.isFailure) {
                    pendingSpamDismissals.discard(sbn.key)
                }
                return
            } else if (filterCfg.historyEnabled) {
                toolsManager.recordNotificationHistory(
                    packageName = packageName,
                    appName = appName,
                    title = title.orEmpty(),
                    text = text.orEmpty(),
                    autoDismissed = false,
                )
            }
        }

        val iconBitmap = extractNotificationBitmap(notification, packageName)

        if (!hasProgress && lightingCfg.enabled) {
            val extractedColor = extractDominantColorArgb(iconBitmap)
            com.droidisland.app.tools.SystemToolsManager.getInstance(this).triggerNotificationLighting(
                packageName = packageName,
                extractedColorArgb = extractedColor,
                isPreview = false,
                notificationAllowsVibration =
                    runCatching {
                        val ranking = NotificationListenerService.Ranking()
                        val flags = notification.flags
                        (flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONLY_ALERT_ONCE)) == 0 &&
                            currentRanking.getRanking(sbn.key, ranking) &&
                            ranking.matchesInterruptionFilter() &&
                            ranking.importance >= android.app.NotificationManager.IMPORTANCE_DEFAULT &&
                            ranking.channel?.shouldVibrate() == true
                    }.getOrDefault(false),
            )
        }

        if (!hasProgress && !currentSettings.showNotifications) return

        val isMessage =
            notification.category == Notification.CATEGORY_MESSAGE ||
                notification.extras?.containsKey(Notification.EXTRA_MESSAGES) == true
        if (!hasProgress && (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0 &&
            (isMessage || IslandStateManager.conversations.value.any { it.packageName == packageName })
        ) {
            return
        }

        val notifInfo = buildNotificationInfo(
            sbn,
            notification,
            appName,
            details,
            iconBitmap,
            popupDurationMs =
                if (hasProgress) {
                    null
                } else {
                    com.droidisland.app.tools.resolveNotificationPopupDurationMs(
                        lightingCfg,
                        packageName,
                        com.droidisland.app.island.quicktools.IslandToolModes.state.value.discreet,
                    )
                },
        )

        if (hasProgress) {
            IslandStateManager.updateProgress(notifInfo)
        } else {
            IslandStateManager.updateNotification(notifInfo)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        super.onNotificationRemoved(sbn, rankingMap, reason)
        if (sbn == null) return
        val historyId = pendingSpamDismissals.observeRemoval(
            sbn.key, sbn.postTime, SystemClock.elapsedRealtime(), reason == REASON_LISTENER_CANCEL,
        ) ?: return
        if (!allowsPackage(sbn.packageName)) return
        com.droidisland.app.tools.SystemToolsManager.getInstance(this)
            .markNotificationAutoDismissed(historyId, sbn.packageName)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (sbn == null) return
        if (sbn.packageName == packageName) {
            val progressKey = com.droidisland.app.util.taskProgressKeyFromNative(
                sbn.tag, sbn.id, sbn.notification?.channelId, true,
                com.droidisland.app.tasks.TASK_LIVE_PROGRESS_CHANNEL,
            )
            if (progressKey != null) {
                val publication = runCatching {
                    sbn.notification?.extras?.getString(com.droidisland.app.util.TASK_PROGRESS_PUBLICATION_EXTRA)
                }.getOrNull()
                IslandStateManager.removeTaskProgressPublication(progressKey, publication)
            } else {
                IslandStateManager.removeNotification(sbn.key)
            }
            return
        }
        if (!allowsPackage(sbn.packageName)) return
        if (systemRecordingKey == sbn.key) {
            clearObservedRecording()
        }
        if (systemCallKey == sbn.key) {
            restoreOngoingCall(excludingKey = sbn.key)
        }
        if (systemTimerKey == sbn.key) {
            restoreObservedTimer(excludingKey = sbn.key)
        }
        val notifObj = sbn.notification
        if (notifObj != null && (isMediaNotification(sbn, notifObj) || sbn.packageName == activeMediaController?.packageName)) {
            refreshMedia()
        }
        IslandStateManager.removeNotification(sbn.key)
    }

    private fun cancelMatchingNotifications(
        targetQuery: String,
        removeAll: Boolean,
    ) {
        if (!canProcessNotifications()) return
        try {
            val scope = notificationRemovalScope(targetQuery, removeAll)
            if (scope == NotificationRemovalScope.INVALID_TARGET) return
            val query = targetQuery.trim().lowercase()
            val list = activeNotifications ?: emptyArray()
            for (sbn in list) {
                if (!allowsPackage(sbn.packageName)) continue
                val extras = sbn.notification?.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.lowercase() ?: ""
                val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.lowercase() ?: ""
                val pkg = sbn.packageName?.lowercase() ?: ""
                val tag = sbn.tag?.lowercase() ?: ""
                val key = sbn.key?.lowercase() ?: ""

                val matches =
                    scope == NotificationRemovalScope.ALL ||
                        title.contains(query) ||
                        text.contains(query) ||
                        pkg.contains(query) ||
                        tag.contains(query) ||
                        key.contains(query)

                if (matches) {
                    runCatching { cancelNotification(sbn.key) }
                    IslandStateManager.removeNotification(sbn.key)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun extractNotificationBitmap(
        notification: Notification,
        packageName: String,
    ): Bitmap? {
        val largeIcon: Icon? = notification.getLargeIcon()
        if (largeIcon != null) {
            val drawable = largeIcon.loadDrawable(this)
            if (drawable != null) return drawableToBitmap(drawable)
        }
        val smallIcon: Icon? = notification.smallIcon
        if (smallIcon != null) {
            val drawable = smallIcon.loadDrawable(this)
            if (drawable != null) return drawableToBitmap(drawable)
        }
        return getAppIconBitmap(packageName)
    }

    private val appIconCache = android.util.LruCache<String, Bitmap>(30)

    private fun getAppIconBitmap(packageName: String): Bitmap? {
        appIconCache.get(packageName)?.let { return it }
        return try {
            val drawable = packageManager.getApplicationIcon(packageName)
            val bitmap = drawableToBitmap(drawable)
            appIconCache.put(packageName, bitmap)
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            val src = drawable.bitmap
            if (src.config == Bitmap.Config.HARDWARE) {
                src.copy(Bitmap.Config.ARGB_8888, false)?.let { return it }
            } else {
                return src
            }
        }
        val width = (if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96).coerceIn(1, 96)
        val height = (if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96).coerceIn(1, 96)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun extractDominantColorArgb(bitmap: Bitmap?): Long? {
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return null
        return try {
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            val stepX = (bitmap.width / 8).coerceAtLeast(1)
            val stepY = (bitmap.height / 8).coerceAtLeast(1)
            for (x in 0 until bitmap.width step stepX) {
                for (y in 0 until bitmap.height step stepY) {
                    val px = bitmap.getPixel(x, y)
                    val a = (px ushr 24) and 0xFF
                    if (a < 120) continue
                    val r = (px ushr 16) and 0xFF
                    val g = (px ushr 8) and 0xFF
                    val b = px and 0xFF
                    // Skip near-black or near-white neutral pixels
                    val maxC = maxOf(r, g, b)
                    val minC = minOf(r, g, b)
                    if (maxC - minC < 25) continue
                    rSum += r
                    gSum += g
                    bSum += b
                    count++
                }
            }
            if (count == 0L) return null
            val avgR = (rSum / count).coerceIn(0, 255)
            val avgG = (gSum / count).coerceIn(0, 255)
            val avgB = (bSum / count).coerceIn(0, 255)
            (0xFFL shl 24) or (avgR shl 16) or (avgG shl 8) or avgB
        } catch (_: Exception) {
            null
        }
    }

    private fun activeMediaNotification(sourcePackage: String): StatusBarNotification? {
        if (!currentSettings.showMedia || !allowsPackage(sourcePackage)) return null
        return runCatching {
            activeNotifications?.firstOrNull { candidate ->
                candidate.packageName == sourcePackage && candidate.notification?.let { notification ->
                    val extras = notification.extras
                    notification.category == Notification.CATEGORY_TRANSPORT ||
                        extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true ||
                        extras?.containsKey("android.mediaSession") == true ||
                        extras?.getString(Notification.EXTRA_TEMPLATE)?.contains("MediaStyle") == true
                } == true
            }
        }.getOrNull()
    }

    private fun isMediaNotification(
        sbn: StatusBarNotification,
        notification: Notification,
    ): Boolean {
        // 1. Category is TRANSPORT
        if (notification.category == Notification.CATEGORY_TRANSPORT) return true

        // 2. Extras contains media session token or MediaStyle template
        val extras = notification.extras
        if (extras != null) {
            if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
                extras.containsKey("android.mediaSession") ||
                extras.getString(Notification.EXTRA_TEMPLATE)?.contains("MediaStyle") == true
            ) {
                return true
            }
        }

        // 3. Sender is currently active media controller
        if (sbn.packageName == activeMediaController?.packageName) return true
        try {
            val componentName = ComponentName(this, NotificationReceiverService::class.java)
            val activeSessions = mediaSessionManager?.getActiveSessions(componentName)
            if (activeSessions?.any { it.packageName == sbn.packageName } == true) return true
        } catch (_: Exception) {
        }

        // 4. Playback actions present (e.g. Previous, Next, Play, Pause)
        notification.actions?.forEach { action ->
            val actionTitle = action?.title?.toString()?.lowercase(java.util.Locale.ROOT) ?: ""
            if (actionTitle.contains("pause") || actionTitle.contains("play") ||
                actionTitle.contains("skip") || actionTitle.contains("previous") ||
                actionTitle.contains("next") || actionTitle.contains("rewind") ||
                actionTitle.contains("fast forward")
            ) {
                return true
            }
        }

        return false
    }
}
