package com.droidisland.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.tools.SystemToolsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class IslandAccessibilityService : AccessibilityService() {
    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected = _isConnected.asStateFlow()

        @Volatile
        private var instance: IslandAccessibilityService? = null

        /** Only the overlay host needs the connected service context for its window type. */
        internal fun overlayContext(): Context? = instance

        private val foregroundPackageState = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
        internal val foregroundPackage = foregroundPackageState.asStateFlow()

        /** The lock producer revokes foreground observations without waiting for another window event. */
        internal fun publishDeviceVisibility(context: Context, visibility: DeviceVisibility) {
            val wasLocked = IslandStateManager.isDeviceLocked.value
            IslandStateManager.setDeviceLocked(visibility.lockedForPrivacy)
            if (visibility.lockedForPrivacy && (!wasLocked || foregroundPackageState.value != null)) {
                foregroundPackageState.value = null
                SystemToolsManager.getInstance(context.applicationContext).onForegroundAppChanged(null)
            }
        }

        fun openNotificationShade(): Boolean =
            accessibilityActions.request(AccessibilityCommand.NOTIFICATION_SHADE) == AccessibilityDispatchResult.REQUESTED

        fun openQuickSettings(): Boolean =
            accessibilityActions.request(AccessibilityCommand.QUICK_SETTINGS) == AccessibilityDispatchResult.REQUESTED

        fun toggleSplitScreen(): Boolean =
            accessibilityActions.request(AccessibilityCommand.SPLIT_SCREEN) == AccessibilityDispatchResult.REQUESTED
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        accessibilityActions.bind(this) { command ->
            if (instance !== this || !_isConnected.value) false else performGlobalAction(
                when (command) {
                    AccessibilityCommand.SCREENSHOT -> GLOBAL_ACTION_TAKE_SCREENSHOT
                    AccessibilityCommand.HOME -> GLOBAL_ACTION_HOME
                    AccessibilityCommand.LOCK_SCREEN -> GLOBAL_ACTION_LOCK_SCREEN
                    AccessibilityCommand.POWER_DIALOG -> GLOBAL_ACTION_POWER_DIALOG
                    AccessibilityCommand.NOTIFICATION_SHADE -> GLOBAL_ACTION_NOTIFICATIONS
                    AccessibilityCommand.QUICK_SETTINGS -> GLOBAL_ACTION_QUICK_SETTINGS
                    AccessibilityCommand.SPLIT_SCREEN -> GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
                },
            )
        }
        publishForegroundObservation(null)
        publishDeviceVisibility(this, observeDeviceVisibility(this))
        IslandOverlayService.onAccessibilityServiceChanged(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (instance === this && event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val visibility = observeDeviceVisibility(this)
            publishDeviceVisibility(this, visibility)
            val pkg =
                runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
                    ?: event.packageName?.toString()
            publishForegroundObservation(pkg?.takeIf { visibility.unlocked })
            if (pkg != null && pkg == IslandStateManager.dismissedMediaPackage) {
                IslandStateManager.unDismissMedia(pkg)
            }
            notificationListenerRequests.refreshMedia()
        }
    }

    private fun publishForegroundObservation(packageName: String?) {
        if (instance !== this) return
        foregroundPackageState.value = packageName
        SystemToolsManager.getInstance(applicationContext).onForegroundAppChanged(packageName)
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (instance === this && event != null && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    IslandOverlayService.onPhysicalVolumeKey()
                    SystemToolsManager
                        .getInstance(applicationContext)
                        .onVolumeKeyPressed(AudioManager.ADJUST_RAISE)
                }

                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    IslandOverlayService.onPhysicalVolumeKey()
                    SystemToolsManager
                        .getInstance(applicationContext)
                        .onVolumeKeyPressed(AudioManager.ADJUST_LOWER)
                }
            }
        }
        return super.onKeyEvent(event)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        accessibilityActions.release(this)
        super.onDestroy()
        if (instance !== this) return
        publishForegroundObservation(null)
        instance = null
        _isConnected.value = false
        IslandOverlayService.onAccessibilityServiceChanged(null)
    }
}
