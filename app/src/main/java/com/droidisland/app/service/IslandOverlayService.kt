package com.droidisland.app.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.droidisland.app.MainActivity
import com.droidisland.app.R
import com.droidisland.app.data.SettingsRepository
import com.droidisland.app.data.attemptSettingsWrite
import com.droidisland.app.data.safeSettingsOnReadFailure
import com.droidisland.app.droidbar.BarGroup
import com.droidisland.app.droidbar.ContextBarStore
import com.droidisland.app.droidbar.DroidbarOverlay
import com.droidisland.app.droidbar.toDroidbarRenderConfig
import com.droidisland.app.island.INSTALLATION_PREVIEW_KEY
import com.droidisland.app.island.charging.IslandChargeTelemetry
import com.droidisland.app.island.clock.IslandClockTools
import com.droidisland.app.island.IslandOverlayRoot
import com.droidisland.app.island.IslandPresentation
import com.droidisland.app.island.IslandPresentationSignals
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.island.alerts.SYSTEM_ALERT_EXTRA_DP
import com.droidisland.app.island.alerts.SystemAlertCenter
import com.droidisland.app.island.alerts.SystemAlertMonitor
import com.droidisland.app.island.alerts.SystemAlertPreferences
import com.droidisland.app.island.charging.batteryPercentage
import com.droidisland.app.island.quicktools.power.ChargeSleepTools
import com.droidisland.app.island.quicktools.IslandToolModes
import com.droidisland.app.island.quicktools.QuickToolsActivity
import com.droidisland.app.model.DroidbarEdgeSide
import com.droidisland.app.model.IslandScene
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.NotificationInfo
import com.droidisland.app.tasks.TaskAutomationRuntime
import com.droidisland.app.tasks.TaskDeviceTransitions
import com.droidisland.app.tasks.TaskRingerMode
import com.droidisland.app.tasks.TaskExecutor
import com.droidisland.app.tasks.TasksRepository
import com.droidisland.app.updates.AppUpdateRuntime
import com.droidisland.app.util.StartupGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.math.roundToInt

class IslandOverlayService : Service() {
    companion object {
        const val CHANNEL_ID = "droidbubble_silent_service_v2"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.droidisland.app.START_OVERLAY"
        const val ACTION_STOP = "com.droidisland.app.STOP_OVERLAY"

        private var serviceInstance: IslandOverlayService? = null

        // Called only by the installation dialog in this process. No broadcast or system alert.
        internal fun showInstallationPreview(): Int? {
            val service = serviceInstance ?: return R.string.installation_check_preview_unavailable
            return service.renderInstallationPreview()
        }

        /** OEMs may omit the volume broadcast; read actual level after a physical key event. */
        internal fun onPhysicalVolumeKey() {
            serviceInstance?.systemAlertMonitor?.scheduleVolumeReadback()
        }

        fun onAccessibilityServiceChanged(accessibilityService: IslandAccessibilityService?) {
            serviceInstance?.handleAccessibilityServiceChanged(accessibilityService)
        }

        fun start(context: Context) {
            // Do not request a foreground start while the crash-loop guard is active.
            if (!StartupGuard.shouldStart(context)) return
            val intent =
                Intent(context, IslandOverlayService::class.java).apply {
                    action = ACTION_START
                }
            try {
                context.startForegroundService(intent)
            } catch (e: SecurityException) {
                Log.w("IslandOverlayService", "Android refused the overlay service permissions", e)
            } catch (e: IllegalStateException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    e is ForegroundServiceStartNotAllowedException
                ) {
                    Log.w("IslandOverlayService", "Android refused a foreground start", e)
                } else {
                    throw e
                }
            }
        }

        fun stop(context: Context) {
            val intent =
                Intent(context, IslandOverlayService::class.java).apply {
                    action = ACTION_STOP
                }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val taskInvocationScope = CoroutineScope(serviceScope.coroutineContext + SupervisorJob(serviceScope.coroutineContext[Job]))
    private lateinit var settingsRepository: SettingsRepository
    private var windowManager: WindowManager? = null
    private var displayManager: android.hardware.display.DisplayManager? = null
    private var displayListener: android.hardware.display.DisplayManager.DisplayListener? = null
    private var lastDisplayRotation: Int = android.view.Surface.ROTATION_0
    private var lastIsLandscape: Boolean = false
    private var composeView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private fun <V : View> auxiliaryWindow(name: String) =
        AuxiliaryWindowOwner<WindowManager, V, WindowManager.LayoutParams>(
            add = { manager, view, params -> manager.addView(view, params) },
            update = { manager, view, params -> manager.updateViewLayout(view, params) },
            remove = { manager, view ->
                try {
                    manager.removeView(view)
                } catch (_: IllegalArgumentException) {
                    // Android reports an unregistered view this way. It is already gone.
                }
            },
            onAttachFailure = { view -> (view as? ComposeView)?.disposeComposition() },
            onError = { operation, error ->
                Log.w("IslandOverlayService", "Could not $operation $name overlay", error)
            },
        )

    private val droidbarWindow = auxiliaryWindow<ComposeView>("droidbar")
    private val droidbarView get() = droidbarWindow.view
    private var isDroidbarExpanded: Boolean = false
    private val pixelGridWindow = auxiliaryWindow<com.droidisland.app.tools.PixelGridOverlayView>("pixel grid")
    private val lightingWindow = auxiliaryWindow<ComposeView>("lighting")
    private val duoStatusWindow = auxiliaryWindow<ComposeView>("duo status")
    private val screenTintWindow = auxiliaryWindow<com.droidisland.app.tools.ScreenTintOverlayView>("screen tint")
    private var sensorManager: android.hardware.SensorManager? = null
    private var shakeSensorListener: android.hardware.SensorEventListener? = null

    private val lifecycleOwner = CustomLifecycleOwner()
    private var currentSettings = IslandSettings()

    private var cameraManager: CameraManager? = null
    private var torchCameraId: String? = null
    private var maxTorchStrengthLevel: Int = 1
    private var torchCallback: CameraManager.TorchCallback? = null
    private var persistentTelemetryManager: PersistentWidgetTelemetryManager? = null
    private var systemAlertMonitor: SystemAlertMonitor? = null

    override fun onBind(intent: Intent?): IBinder? = null

    private var lastBatteryPercentage: Int? = null
    private var lastWifiConnectedState: Boolean? = null
    private val taskDeviceTransitions = TaskDeviceTransitions()
    private val taskAutomationRuntime = TaskAutomationRuntime(
        shortcuts = { TasksRepository.getInstance(applicationContext).shortcuts.value },
        execute = { TaskExecutor.executeIn(taskInvocationScope, this, it) },
    )

    private fun emitDeviceTransition(event: com.droidisland.app.tasks.DeviceEventType?) {
        event?.let(taskAutomationRuntime::onDeviceEvent)
    }

    private fun bluetoothAutomationIdentity(intent: Intent): String? {
        if (!com.droidisland.app.permissions.PermissionHelper.isBluetoothConnectGranted(this)) return null
        return runCatching {
            val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE, android.bluetooth.BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<android.bluetooth.BluetoothDevice>(android.bluetooth.BluetoothDevice.EXTRA_DEVICE)
            }
            device?.address?.takeUnless { it.isBlank() || it == "02:00:00:00:00:00" || it == "00:00:00:00:00:00" }
        }.getOrNull()
    }

    private fun ringerMode(mode: Int): TaskRingerMode? = when (mode) {
        AudioManager.RINGER_MODE_SILENT -> TaskRingerMode.SILENT
        AudioManager.RINGER_MODE_VIBRATE -> TaskRingerMode.VIBRATE
        AudioManager.RINGER_MODE_NORMAL -> TaskRingerMode.NORMAL
        else -> null
    }

    private fun observedRingerMode(): TaskRingerMode? = runCatching {
        getSystemService(AudioManager::class.java)?.ringerMode?.let(::ringerMode)
    }.getOrNull()

    private fun observedAirplaneMode(): Boolean? = runCatching {
        when (Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON)) {
            0 -> false
            1 -> true
            else -> null
        }
    }.getOrNull()

    private fun observedBatteryIntent(): Intent? = runCatching {
        registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()

    /** BATTERY_STATUS_FULL alone cannot distinguish plugged from unplugged. */
    private fun observedPlugged(battery: Intent?): Boolean? =
        battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)?.takeIf { it >= 0 }?.let { it > 0 }

    private val powerReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context?,
                intent: Intent?,
            ) {
                val action = intent?.action ?: return
                if (action == AudioManager.RINGER_MODE_CHANGED_ACTION || action == "android.media.INTERNAL_RINGER_MODE_CHANGED_ACTION") {
                    val reported = if (intent.hasExtra(AudioManager.EXTRA_RINGER_MODE)) {
                        ringerMode(intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)) ?: return
                    } else null
                    emitDeviceTransition(taskDeviceTransitions.ringerChanged(observedRingerMode(), reported))
                    return
                }
                if (action == Intent.ACTION_AIRPLANE_MODE_CHANGED) {
                    @Suppress("DEPRECATION")
                    val reported = if (intent.hasExtra("state")) intent.extras?.get("state") as? Boolean ?: return else null
                    emitDeviceTransition(taskDeviceTransitions.airplaneChanged(observedAirplaneMode(), reported))
                    return
                }
                if (action == Intent.ACTION_USER_PRESENT) {
                    val visibility = observeDeviceVisibility(this@IslandOverlayService)
                    IslandAccessibilityService.publishDeviceVisibility(this@IslandOverlayService, visibility)
                    if (!visibility.unlocked) return
                    IslandStateManager.triggerUnlockEvent()
                    emitDeviceTransition(taskDeviceTransitions.userPresent(visibility.interactive, visibility.keyguardLocked))
                    return
                }
                if (action == Intent.ACTION_SCREEN_OFF) {
                    val visibility = observeDeviceVisibility(this@IslandOverlayService)
                    IslandAccessibilityService.publishDeviceVisibility(this@IslandOverlayService, visibility)
                    if (visibility.interactive != false) return
                    IslandClockTools.setInteractive(false)
                    persistentTelemetryManager?.onScreenInteractiveChanged(false)
                    IslandStateManager.setKeyboardFocused(false)
                    IslandStateManager.collapse()
                    emitDeviceTransition(taskDeviceTransitions.screenTurnedOff(visibility.interactive))
                    return
                }
                if (action == Intent.ACTION_SCREEN_ON) {
                    val visibility = observeDeviceVisibility(this@IslandOverlayService)
                    IslandAccessibilityService.publishDeviceVisibility(this@IslandOverlayService, visibility)
                    if (visibility.interactive != true) return
                    ChargeSleepTools.onScreenOn()
                    IslandClockTools.setInteractive(true)
                    persistentTelemetryManager?.onScreenInteractiveChanged(true)
                    if (visibility.unlocked) {
                        IslandStateManager.triggerUnlockEvent()
                    }
                    emitDeviceTransition(taskDeviceTransitions.screenTurnedOn(visibility.interactive, visibility.keyguardLocked))
                    return
                }
                if (action == android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED ||
                    action == android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED
                ) {
                    emitDeviceTransition(
                        taskDeviceTransitions.bluetooth(
                            bluetoothAutomationIdentity(intent),
                            TaskDeviceTransitions.ACL,
                            action == android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED,
                        ),
                    )
                    return
                }
                if (action == "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED" ||
                    action == "android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED"
                ) {
                    val state = intent.getIntExtra(android.bluetooth.BluetoothProfile.EXTRA_STATE, -1)
                    if (state == android.bluetooth.BluetoothProfile.STATE_CONNECTED ||
                        state == android.bluetooth.BluetoothProfile.STATE_DISCONNECTED
                    ) {
                        emitDeviceTransition(
                            taskDeviceTransitions.bluetooth(
                                bluetoothAutomationIdentity(intent), action,
                                state == android.bluetooth.BluetoothProfile.STATE_CONNECTED,
                            ),
                        )
                    }
                    return
                }
                if (action == android.net.wifi.WifiManager.NETWORK_STATE_CHANGED_ACTION ||
                    action == android.net.ConnectivityManager.CONNECTIVITY_ACTION
                ) {
                    val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                    val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                    val wifiConnected = caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
                    val prev = lastWifiConnectedState
                    lastWifiConnectedState = wifiConnected
                    if (prev != null && prev != wifiConnected) {
                        taskAutomationRuntime.onDeviceEvent(
                            if (wifiConnected) {
                                com.droidisland.app.tasks.DeviceEventType.WIFI_CONNECTED
                            } else {
                                com.droidisland.app.tasks.DeviceEventType.WIFI_DISCONNECTED
                            },
                        )
                    }
                    return
                }
                if (action == Intent.ACTION_POWER_CONNECTED || action == "android.os.action.CHARGING") {
                    val ctx = context ?: return
                    val batteryIntent = observedBatteryIntent()
                    IslandChargeTelemetry.observe(ctx, batteryIntent)
                    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                    val pct = batteryPercentage(level, scale) ?: lastBatteryPercentage ?: 100
                    IslandClockTools.batterySample(
                        plugged = true,
                        connectedEvent = action == Intent.ACTION_POWER_CONNECTED,
                        percent = batteryPercentage(level, scale),
                    )
                    val wattage = BatteryUtils.getChargingWattage(ctx, batteryIntent)
                    if (currentSettings.showCharging) {
                        IslandStateManager.triggerChargingEvent(pct, wattage)
                    }
                    IslandStateManager.updatePersistentCharging(true, pct, wattage)
                    // CHARGING can follow POWER_CONNECTED; trust the currently observed physical plug state.
                    emitDeviceTransition(taskDeviceTransitions.powerChanged(observedPlugged(batteryIntent), reported = true))

                    // Poll charging wattage at 400ms, 1000ms, 1700ms, and 2400ms so fast-charging negotiation updates live
                    serviceScope.launch {
                        val sampleDelays = longArrayOf(400L, 600L, 700L, 700L)
                        for (waitMs in sampleDelays) {
                            delay(waitMs)
                            if (!IslandStateManager.isChargingActive && !IslandStateManager.isPersistentChargingActive) break
                            val updated = BatteryUtils.getChargingWattage(this@IslandOverlayService)
                            if (updated != null && updated > 0.0) {
                                IslandStateManager.updateChargingWattage(updated)
                            }
                        }
                    }
                    return
                }
                if (action == Intent.ACTION_POWER_DISCONNECTED) {
                    IslandChargeTelemetry.disconnect()
                    ChargeSleepTools.onPowerDisconnected()
                    IslandClockTools.batterySample(false, false, null)
                    IslandStateManager.updatePersistentCharging(false, 0, null)
                    emitDeviceTransition(taskDeviceTransitions.powerChanged(observedPlugged(observedBatteryIntent()), reported = false))
                    return
                }
                if (action == Intent.ACTION_BATTERY_CHANGED) {
                    // Re-read the authoritative sticky sample rather than using reported battery fields for automation.
                    val battery = observedBatteryIntent() ?: return
                    val plugTransition = taskDeviceTransitions.powerChanged(observedPlugged(battery))
                    emitDeviceTransition(plugTransition)
                    IslandChargeTelemetry.observe(this@IslandOverlayService, battery)
                    ChargeSleepTools.onBatteryIntent(battery)
                    val status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                    val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                    val validPct = batteryPercentage(level, scale)
                    val pct = validPct ?: lastBatteryPercentage ?: 100
                    val plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
                    IslandClockTools.batterySample(
                        plugged > 0 || (plugged < 0 && isCharging),
                        plugTransition == com.droidisland.app.tasks.DeviceEventType.CHARGING_CONNECTED,
                        validPct,
                    )
                    if (validPct != null) {
                        val prevPct = lastBatteryPercentage
                        lastBatteryPercentage = validPct
                        taskAutomationRuntime.onBatteryTransition(prevPct, validPct)
                    }

                    val wattage = BatteryUtils.getChargingWattage(this@IslandOverlayService, battery)
                    IslandStateManager.updatePersistentCharging(isCharging, pct, wattage)
                    if (validPct != null) {
                        com.droidisland.app.tools.SystemToolsManager
                            .getInstance(this@IslandOverlayService)
                            .onBatteryChanged(validPct, isCharging)
                    }
                    return
                }
            }
        }

    private var ownedSetFlashlight: ((Int) -> Boolean)? = null
    private var ownedOffFlashlight: (() -> Boolean)? = null

    private fun initCameraTorch() {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            cameraManager = cm
            for (id in cm.cameraIdList) {
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    torchCameraId = id
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        maxTorchStrengthLevel = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                    }
                    break
                }
            }
            if (torchCameraId == null) {
                for (id in cm.cameraIdList) {
                    val chars = cm.getCameraCharacteristics(id)
                    if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) {
                        torchCameraId = id
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            maxTorchStrengthLevel = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                        }
                        break
                    }
                }
            }

            val setLevel: (Int) -> Boolean = set@{ level1to4 ->
                val id = torchCameraId ?: return@set false
                if (serviceInstance !== this) return@set false
                val supportsStrength = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxTorchStrengthLevel > 1
                // A plain on/off flashlight cannot accept a strength adjustment.
                if (!supportsStrength && level1to4 != 1) return@set false
                dispatchExternalAction(true, {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxTorchStrengthLevel > 1) {
                        val scaled = ((level1to4 - 1f) / 3f * (maxTorchStrengthLevel - 1) + 1).roundToInt()
                            .coerceIn(1, maxTorchStrengthLevel)
                        cm.turnOnTorchWithStrengthLevel(id, scaled)
                    } else {
                        cm.setTorchMode(id, true)
                    }
                }) { failure -> Log.w("IslandOverlayService", "Torch level request failed", failure) }
            }

            val turnOff: () -> Boolean = off@{
                val id = torchCameraId ?: return@off false
                dispatchExternalAction(serviceInstance === this, { cm.setTorchMode(id, false) }) { failure ->
                    Log.w("IslandOverlayService", "Torch off request failed", failure)
                }
            }

            val cb =
                object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(
                        cameraId: String,
                        enabled: Boolean,
                    ) {
                        super.onTorchModeChanged(cameraId, enabled)
                        if (serviceInstance !== this@IslandOverlayService) return
                        if (torchCameraId == null && enabled) {
                            torchCameraId = cameraId
                        }
                        if (cameraId == torchCameraId || torchCameraId == null) {
                            IslandStateManager.updateFlashlightState(
                                enabled = enabled,
                                maxLevel = 4,
                            )
                        }
                    }

                    override fun onTorchStrengthLevelChanged(
                        cameraId: String,
                        newStrengthLevel: Int,
                    ) {
                        super.onTorchStrengthLevelChanged(cameraId, newStrengthLevel)
                        if (serviceInstance !== this@IslandOverlayService) return
                        if (cameraId == torchCameraId) {
                            val level1to4 =
                                if (maxTorchStrengthLevel <= 1) {
                                    1
                                } else if (maxTorchStrengthLevel == 4) {
                                    newStrengthLevel.coerceIn(1, 4)
                                } else {
                                    ((newStrengthLevel - 1f) / (maxTorchStrengthLevel - 1).toFloat() * 3f + 1).roundToInt().coerceIn(1, 4)
                                }
                            IslandStateManager.updateFlashlightLevel(level1to4)
                        }
                    }
                }
            cm.registerTorchCallback(cb, Handler(Looper.getMainLooper()))
            torchCallback = cb
            ownedSetFlashlight = setLevel
            ownedOffFlashlight = turnOff
            IslandStateManager.onSetFlashlightLevel = setLevel
            IslandStateManager.onTurnOffFlashlight = turnOff
        } catch (e: Exception) {
            Log.w("IslandOverlayService", "Torch registration failed (${e.javaClass.simpleName})")
        }
    }

    override fun onCreate() {
        super.onCreate()
        serviceInstance = this
        settingsRepository = SettingsRepository(this)
        currentSettings =
            runBlocking(Dispatchers.IO) {
                try {
                    settingsRepository.effectiveSettingsFlow.first()
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    Log.e("IslandOverlayService", "Settings read failed", e)
                    safeSettingsOnReadFailure()
                }
            }
        IslandStateManager.dismissMediaOnPause = currentSettings.dismissMediaOnPause
        IslandStateManager.autoDismissNotifications = currentSettings.autoDismissNotifications
        IslandStateManager.autoDismissNotificationSeconds = currentSettings.notificationAutoDismissSeconds
        val initialBattery = observedBatteryIntent()
        IslandChargeTelemetry.observe(this, initialBattery)
        ChargeSleepTools.attach(this, serviceScope, initialBattery)
        IslandClockTools.setInteractive(getSystemService(android.os.PowerManager::class.java)?.isInteractive ?: true)
        val initialStatus = initialBattery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val initialCharging = initialStatus == BatteryManager.BATTERY_STATUS_CHARGING || initialStatus == BatteryManager.BATTERY_STATUS_FULL
        val pluggedAtStartup = initialBattery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        taskDeviceTransitions.seedPower(observedPlugged(initialBattery))
        taskDeviceTransitions.seedAirplane(observedAirplaneMode())
        taskDeviceTransitions.seedRinger(observedRingerMode())
        val initialLevel = initialBattery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val initialScale = initialBattery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        IslandClockTools.batterySample(
            pluggedAtStartup > 0 || (pluggedAtStartup < 0 && initialCharging),
            false,
            batteryPercentage(initialLevel, initialScale),
        )
        if (initialCharging) {
            val level = initialBattery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = initialBattery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val pct = batteryPercentage(level, scale) ?: lastBatteryPercentage ?: 100
            val wattage = BatteryUtils.getChargingWattage(this, initialBattery)
            IslandStateManager.updatePersistentCharging(true, pct, wattage)
        }
        val initialVisibility = observeDeviceVisibility(this)
        IslandAccessibilityService.publishDeviceVisibility(this, initialVisibility)
        taskDeviceTransitions.seedScreen(initialVisibility.interactive, initialVisibility.keyguardLocked)
        serviceScope.launch {
            IslandStateManager.isDeviceLocked.collectLatest { locked ->
                if (locked && observeDeviceVisibility(this@IslandOverlayService).confirmedLocked) taskDeviceTransitions.locked()
            }
        }
        lifecycleOwner.performRestore(null)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        createNotificationChannel()
        initCameraTorch()
        initClipboardListener()
        initDisplayRotationListener()
        AppUpdateRuntime(applicationContext).start(serviceScope)
        startSystemToolsScheduleChecker()
        initSystemToolsOverlaysObserver()
        serviceScope.launch {
            IslandToolModes.state.collectLatest { modes ->
                if (modes.hideIsland()) {
                    SystemAlertCenter.clear()
                    IslandStateManager.setKeyboardFocused(false)
                    IslandStateManager.collapse()
                }
                updateWindowState(IslandStateManager.isExpanded.value)
                val remaining = modes.remaining()
                if (modes.pauseDeadlineElapsed > 0) {
                    if (remaining > 0) delay(remaining)
                    IslandToolModes.expirePause(modes.pauseDeadlineElapsed)
                }
            }
        }

        persistentTelemetryManager = PersistentWidgetTelemetryManager(this).apply { start(currentSettings) }

        val powerFilter =
            IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction("android.os.action.CHARGING")
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction("android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED")
                addAction("android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED")
                addAction(android.net.wifi.WifiManager.NETWORK_STATE_CHANGED_ACTION)
                @Suppress("DEPRECATION")
                addAction(android.net.ConnectivityManager.CONNECTIVITY_ACTION)
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                addAction("android.media.INTERNAL_RINGER_MODE_CHANGED_ACTION")
                addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(powerReceiver, powerFilter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(powerReceiver, powerFilter)
        }
        systemAlertMonitor = SystemAlertMonitor(this) { currentSettings }.also { it.start() }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            removeOverlay()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        // An accepted foreground-service request must be promoted even if a permission
        // changes, or the crash-loop guard trips, before the request is delivered.
        promoteToForeground()

        if (!Settings.canDrawOverlays(this) || !StartupGuard.shouldStart(this)) {
            Log.w("IslandOverlayService", "Overlay start skipped (permission or startup guard)")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        if (composeView == null) {
            initOverlay()
        }
        startOverlayObserversOnce()

        return START_STICKY
    }

    private fun getCurrentDisplayRotation(): Int {
        val dm =
            displayManager ?: (getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager)?.also {
                displayManager = it
            }
        val displayRot = dm?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.rotation
        if (displayRot != null) return displayRot
        return composeView?.display?.rotation ?: run {
            @Suppress("DEPRECATION")
            windowManager?.defaultDisplay?.rotation ?: android.view.Surface.ROTATION_0
        }
    }

    private fun initDisplayRotationListener() {
        val dm = getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager ?: return
        displayManager = dm
        lastDisplayRotation = getCurrentDisplayRotation()
        lastIsLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        IslandStateManager.updateDisplayRotation(lastDisplayRotation)

        val listener =
            object : android.hardware.display.DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) = Unit

                override fun onDisplayRemoved(displayId: Int) = Unit

                override fun onDisplayChanged(displayId: Int) {
                    if (displayId != android.view.Display.DEFAULT_DISPLAY) return
                    val newRotation = getCurrentDisplayRotation()
                    if (newRotation != lastDisplayRotation) {
                        lastDisplayRotation = newRotation
                        IslandStateManager.updateDisplayRotation(newRotation)
                        collapseJob?.cancel()
                        isCollapsing = false
                        updateWindowState(IslandStateManager.isExpanded.value)
                    }
                }
            }
        displayListener = listener
        dm.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val newIsLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        val newRotation = getCurrentDisplayRotation()
        lastDisplayRotation = newRotation
        IslandStateManager.updateDisplayRotation(newRotation)
        if (newIsLandscape != lastIsLandscape) {
            lastIsLandscape = newIsLandscape
            collapseJob?.cancel()
            isCollapsing = false
        }
        updateWindowState(IslandStateManager.isExpanded.value)
    }

    private fun promoteToForeground() {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent =
            PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_IMMUTABLE,
            )

        val toolsIntent =
            PendingIntent.getActivity(
                this,
                119,
                QuickToolsActivity.launchIntent(this),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_island)
                .setContentTitle("Droidisland is active")
                .setContentText("Dynamic Island is running")
                .setContentIntent(pendingIntent)
                .addAction(R.drawable.ic_notification_island, getString(R.string.quick_tools_title), toolsIntent)
                .setOngoing(true)
                .setSilent(true)
                .setShowWhen(false)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setVisibility(NotificationCompat.VISIBILITY_SECRET)
                .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private var touchManager: IslandTouchManager? = null

    private fun disableMoveAnimation(params: WindowManager.LayoutParams) {
        try {
            val field = WindowManager.LayoutParams::class.java.getField("privateFlags")
            val current = field.getInt(params)
            field.setInt(params, current or 0x00000040)
        } catch (_: Exception) {
        }
    }

    fun handleAccessibilityServiceChanged(accessibilityService: IslandAccessibilityService?) {
        if (composeView != null) {
            removeOverlay()
            if (Settings.canDrawOverlays(this) && currentSettings.isEnabled) {
                initOverlay()
            }
        }
    }

    private fun renderInstallationPreview(): Int? {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (!currentSettings.isEnabled || composeView?.isAttachedToWindow != true ||
            overlaysLocked() || (landscape && !currentSettings.showInLandscape) ||
            IslandToolModes.state.value.hideIsland()
        ) {
            return R.string.installation_check_preview_unavailable
        }
        if (IslandStateManager.isCallActive || IslandStateManager.activeNotification.value != null ||
            IslandStateManager.isExpanded.value
        ) {
            return R.string.installation_check_preview_busy
        }

        IslandStateManager.showInstallationPreview(
            NotificationInfo(
                key = INSTALLATION_PREVIEW_KEY,
                packageName = "",
                appName = "DroidIsland",
                title = getString(R.string.installation_check_sample_title),
                text = getString(R.string.installation_check_sample_body),
            ),
        )
        return null
    }

    private fun overlaysLocked(): Boolean = observeDeviceVisibility(this).lockedForPrivacy

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    private fun initOverlay() {
        if (composeView != null || !currentSettings.isEnabled || !Settings.canDrawOverlays(this) || !StartupGuard.shouldStart(this)) return
        StartupGuard.registerStart(this)

        val aService = IslandAccessibilityService.overlayContext()
        windowManager =
            if (aService != null) {
                aService.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            } else {
                getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            }

        val manager = windowManager ?: return
        val density = resources.displayMetrics.density
        val flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val visibility = observeDeviceVisibility(this)
        IslandAccessibilityService.publishDeviceVisibility(this, visibility)
        val isDeviceLocked = visibility.lockedForPrivacy
        val presentation = readPresentation(locked = isDeviceLocked)

        val mainHalf = (currentSettings.widthDp * 0.90f).coerceAtLeast(80f) / 2f
        val dualRightEdge = mainHalf + 8f + currentSettings.heightDp + 44f
        val chargingEdge = ((currentSettings.widthDp + 20f).coerceAtLeast(156f) + 80f) / 2f
        val totalWidthDp = (maxOf(dualRightEdge, chargingEdge) * 2f).coerceAtLeast(232f)

        val (compactWidth, compactHeight, compactGravity) = getCompactWindowSpec(density, isLandscape, totalWidthDp, presentation.compactAlert)
        val initialWidth = if (presentation.compactVisible) compactWidth else 1
        val initialHeight = if (presentation.compactVisible) compactHeight else 1
        val initialGravity = if (presentation.compactVisible) compactGravity else (Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        val initialFlags = if (presentation.compactTouchable) flags else (flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)

        val windowType =
            if (aService != null) {
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            }

        layoutParams =
            WindowManager
                .LayoutParams(
                    initialWidth,
                    initialHeight,
                    windowType,
                    initialFlags,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = initialGravity
                    x = 0
                    y = 0
                    windowAnimations = 0
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
        disableMoveAnimation(layoutParams!!)

        val view =
            ComposeView(aService ?: this).apply {
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(lifecycleOwner)
                setViewTreeViewModelStoreOwner(lifecycleOwner)
                fitsSystemWindows = false

                setContent {
                    val liveSettings by settingsRepository.effectiveSettingsFlow.collectAsState(initial = currentSettings)

                    val activeFont =
                        remember(liveSettings.fontKey) {
                            com.droidisland.app.theme
                                .getIslandFontFamily(liveSettings.fontKey)
                        }
                    val overlayColorScheme =
                        remember(liveSettings.designLanguage) {
                            if (liveSettings.isMaterial3 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                dynamicDarkColorScheme(this@IslandOverlayService)
                            } else if (liveSettings.isMaterial3) {
                                darkColorScheme()
                            } else {
                                darkColorScheme(
                                    primary =
                                        androidx.compose.ui.graphics
                                            .Color(0xFFE5E5EA),
                                    onPrimary = androidx.compose.ui.graphics.Color.Black,
                                    surface =
                                        androidx.compose.ui.graphics
                                            .Color(0xFF17171A),
                                    surfaceVariant =
                                        androidx.compose.ui.graphics
                                            .Color(0xFF2C2C2E),
                                    onSurface = androidx.compose.ui.graphics.Color.White,
                                    onSurfaceVariant =
                                        androidx.compose.ui.graphics
                                            .Color(0xFFB8B8C0),
                                )
                            }
                        }
                    MaterialExpressiveTheme(
                        colorScheme = overlayColorScheme,
                        typography =
                            com.droidisland.app.theme
                                .createTypography(activeFont),
                        motionScheme = MotionScheme.expressive(),
                    ) {
                        IslandOverlayRoot(
                            settings = liveSettings,
                            onBoundsChange = { _, _ -> },
                            onCompactRectsChange = { rects ->
                                val current = readPresentation(settings = liveSettings, locked = overlaysLocked())
                                touchManager?.updateCompactBounds(
                                    rects = rects,
                                    occupied = current.compactTouchable,
                                    expanded = current.expandedTouchable,
                                )
                            },
                        )
                    }
                }
            }

        val candidateTouch = IslandTouchManager(view)
        try {
            manager.addView(view, layoutParams)
            candidateTouch.attach()
            touchManager = candidateTouch
            composeView = view
            updateWindowState(IslandStateManager.isExpanded.value)
            updateOverlayKeyboardFocus(IslandStateManager.isKeyboardFocused.value)
            StartupGuard.markHealthy(this)
        } catch (e: Exception) {
            runCatching { candidateTouch.detach() }
            runCatching { manager.removeView(view) }
            runCatching { view.disposeComposition() }
            touchManager = null
            composeView = null
            layoutParams = null
            Log.e("IslandOverlayService", "Could not attach island overlay", e)
        }
    }

    private var overlayObserversStarted = false

    private fun startOverlayObserversOnce() {
        if (overlayObserversStarted) return
        overlayObserversStarted = true
        // Listen for expansion and state changes to resize WindowManager touch bounds
        serviceScope.launch {
            kotlinx.coroutines.flow
                .combine(
                    IslandStateManager.isExpanded,
                    kotlinx.coroutines.flow.combine(
                        IslandStateManager.activeMedia,
                        kotlinx.coroutines.flow.combine(
                            IslandStateManager.activeNotification,
                            IslandStateManager.installationPreview,
                        ) { _, _ -> Unit },
                        IslandStateManager.activeProgress,
                        IslandStateManager.screenRecordingState,
                        IslandStateManager.activeCallState,
                    ) { _, _, _, _, _ -> Unit },
                    kotlinx.coroutines.flow.combine(
                        kotlinx.coroutines.flow.combine(
                            IslandStateManager.activeCharging,
                            IslandStateManager.persistentCharging,
                        ) { _, _ -> Unit },
                        IslandStateManager.isUnlocked,
                        kotlinx.coroutines.flow.combine(
                            IslandStateManager.isBluetoothConnected,
                            IslandStateManager.activeAirplaneMode,
                            SystemAlertCenter.active,
                        ) { _, _, _ -> Unit },
                        IslandStateManager.activeRingerMode,
                        IslandStateManager.isFlashlightOn,
                    ) { _, _, _, _, _ -> Unit },
                    kotlinx.coroutines.flow.combine(
                        IslandStateManager.isDeviceLocked,
                        IslandStateManager.alarmInfo,
                        IslandStateManager.activeTaskConfirmation,
                        IslandStateManager.activeClipboardEvent,
                        kotlinx.coroutines.flow.combine(
                            IslandStateManager.activeTimerState,
                            IslandClockTools.countdown,
                            IslandClockTools.stopwatch,
                        ) { _, _, _ -> Unit },
                    ) { _, _, _, _, _ -> Unit },
                ) { expanded, _, _, _ -> expanded }
                .collectLatest { expanded ->
                    updateWindowState(expanded)
                }
        }

        // Listen for keyboard focus state to enable soft keyboard for inline replies
        serviceScope.launch {
            IslandStateManager.isKeyboardFocused.collectLatest { focused ->
                updateOverlayKeyboardFocus(focused)
            }
        }

        // Listen for settings changes
        serviceScope.launch {
            settingsRepository.effectiveSettingsFlow.collectLatest { settings ->
                currentSettings = settings
                persistentTelemetryManager?.updateSettings(settings)
                IslandStateManager.dismissMediaOnPause = settings.dismissMediaOnPause
                IslandStateManager.autoDismissNotifications = settings.autoDismissNotifications
                IslandStateManager.autoDismissNotificationSeconds = settings.notificationAutoDismissSeconds
                if (!settings.isEnabled) {
                    removeOverlay()
                } else if (composeView == null) {
                    initOverlay()
                } else {
                    updateWindowState(IslandStateManager.isExpanded.value)
                }
                if (droidbarView != null && !isDroidbarExpanded) updateDroidbarLayoutParams(false)
            }
        }

        // Recreate the edge window only when needed. A hidden app gets no touch window.
        serviceScope.launch {
            combine(
                settingsRepository.effectiveSettingsFlow,
                ContextBarStore.get(applicationContext).rules,
                IslandAccessibilityService.foregroundPackage,
                IslandStateManager.isDeviceLocked,
            ) { settings, rules, app, locked ->
                settings.droidbarEnabled && !locked && rules.groupFor(app) != BarGroup.HIDDEN
            }.collectLatest { visible ->
                if (visible &&
                    com.droidisland.app.permissions.PermissionHelper
                        .isOverlayGranted(this@IslandOverlayService)
                ) {
                    if (droidbarView == null) initDroidbar()
                } else {
                    removeDroidbar()
                }
            }
        }
    }

    private fun updateOverlayKeyboardFocus(focused: Boolean) {
        val view = composeView ?: return
        val params = layoutParams ?: return
        params.flags =
            if (focused && IslandStateManager.isExpanded.value && !overlaysLocked()) {
                params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            } else {
                params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            }
        disableMoveAnimation(params)
        runCatching { windowManager?.updateViewLayout(view, params) }
    }

    private var isCollapsing = false
    private var collapseJob: kotlinx.coroutines.Job? = null
    private var wasExpanded = false

    /** Snapshot the same raw activity signals used by IslandOverlayRoot's collected state. */
    private fun readPresentation(
        settings: IslandSettings = currentSettings,
        expanded: Boolean = IslandStateManager.isExpanded.value,
        locked: Boolean = overlaysLocked(),
    ): IslandPresentation {
        val modes = IslandToolModes.state.value
        val media = IslandStateManager.activeMedia.value
        val alert = SystemAlertCenter.active.value
        return IslandPresentation(
            settings,
            IslandPresentationSignals(
                expanded = expanded,
                landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
                locked = locked,
                modeHidden = modes.hideIsland(),
                discreet = modes.discreet,
                call = IslandStateManager.isCallActive,
                recording = IslandStateManager.isRecordingActive,
                externalTimer = IslandStateManager.isTimerActive,
                localTimer = IslandStateManager.isLocalTimerActive,
                stopwatch = IslandStateManager.isStopwatchActive,
                notification = IslandStateManager.isNotificationActive,
                installationPreview = IslandStateManager.installationPreview.value != null,
                mediaPlaying = media?.isPlaying == true,
                mediaHasTitle = media?.title?.isNotBlank() == true,
                progress = IslandStateManager.isProgressActive,
                flashlight = IslandStateManager.isFlashlightActive,
                temporaryCharging = IslandStateManager.isChargingActive,
                persistentCharging = IslandStateManager.isPersistentChargingActive,
                unlock = IslandStateManager.isUnlockActive,
                bluetooth = IslandStateManager.isBluetoothActive,
                ringer = IslandStateManager.isRingerModeActive,
                airplane = IslandStateManager.isAirplaneModeActive,
                clipboard = IslandStateManager.isClipboardActive,
                taskConfirmation = IslandStateManager.isTaskConfirmationActive,
                alarm = IslandStateManager.isAlarmActive,
                alertAllowed = alert != null && (alert.preview || SystemAlertPreferences.enabled(this, alert.kind, settings)),
            ),
        )
    }

    private fun getCompactWindowSpec(
        density: Float,
        isLandscape: Boolean,
        totalWidthDp: Float,
        compactAlert: Boolean,
    ): Triple<Int, Int, Int> {
        val extra = if (compactAlert) SYSTEM_ALERT_EXTRA_DP else 0
        val thicknessPx = ((currentSettings.topOffsetDp + currentSettings.heightDp + 12 + extra) * density).toInt()
        val spanPx =
            if (currentSettings.isLeftCutout || currentSettings.isRightCutout) {
                WindowManager.LayoutParams.MATCH_PARENT
            } else {
                ((totalWidthDp + 2f * kotlin.math.abs(currentSettings.horizontalOffsetDp)) * density).toInt()
            }
        return if (isLandscape) {
            val rotation = getCurrentDisplayRotation()
            val gravity =
                if (rotation == android.view.Surface.ROTATION_270) {
                    Gravity.RIGHT or Gravity.CENTER_VERTICAL
                } else {
                    Gravity.LEFT or Gravity.CENTER_VERTICAL
                }
            Triple(thicknessPx, spanPx, gravity)
        } else {
            Triple(spanPx, thicknessPx, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        }
    }

    private fun applyLayoutParams(
        view: View,
        params: WindowManager.LayoutParams,
        width: Int,
        height: Int,
        x: Int,
        y: Int,
        gravity: Int,
        flags: Int,
    ) {
        if (params.width == width &&
            params.height == height &&
            params.x == x &&
            params.y == y &&
            params.gravity == gravity &&
            params.flags == flags
        ) {
            return
        }
        params.width = width
        params.height = height
        params.x = x
        params.y = y
        params.gravity = gravity
        params.flags = flags
        disableMoveAnimation(params)
        runCatching { windowManager?.updateViewLayout(view, params) }
    }

    private fun updateWindowState(expanded: Boolean) {
        val view = composeView ?: return
        val params = layoutParams ?: return
        val density = resources.displayMetrics.density
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val visibility = observeDeviceVisibility(this)
        IslandAccessibilityService.publishDeviceVisibility(this, visibility)
        val isDeviceLocked = visibility.lockedForPrivacy
        val presentation = readPresentation(expanded = expanded, locked = isDeviceLocked)
        touchManager?.isExpanded = presentation.expandedTouchable
        touchManager?.isOccupied = presentation.compactTouchable

        if (!presentation.allowed) {
            if (isDeviceLocked || !currentSettings.isEnabled || IslandToolModes.state.value.hideIsland()) SystemAlertCenter.clear()
            collapseJob?.cancel()
            isCollapsing = false
            wasExpanded = false
            IslandStateManager.clearInstallationPreview()
            applyLayoutParams(
                view = view,
                params = params,
                width = 1,
                height = 1,
                x = 0,
                y = 0,
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL,
                flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            )
            return
        }

        if (presentation.expandedTouchable) {
            collapseJob?.cancel()
            isCollapsing = false
            wasExpanded = true
            // Full screen touch area to allow tapping outside to dismiss
            applyLayoutParams(
                view = view,
                params = params,
                width = WindowManager.LayoutParams.MATCH_PARENT,
                height = WindowManager.LayoutParams.MATCH_PARENT,
                x = 0,
                y = 0,
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL,
                flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv(),
            )
        } else {
            fun applyCompactBounds() {
                collapseJob?.cancel()
                // A collapse animation may span settings or activity changes; size the current
                // presentation, not the snapshot taken when the animation began.
                val current = readPresentation(expanded = false)
                touchManager?.isOccupied = current.compactTouchable
                if (current.compactVisible) {
                    val targetFlags =
                        if (current.compactTouchable) {
                            params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                        } else {
                            params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        }
                    val mainHalf = (currentSettings.widthDp * 0.90f).coerceAtLeast(80f) / 2f
                    val dualRightEdge = mainHalf + 8f + currentSettings.heightDp + 44f
                    val chargingEdge = ((currentSettings.widthDp + 20f).coerceAtLeast(156f) + 80f) / 2f
                    val totalWidthDp = (maxOf(dualRightEdge, chargingEdge) * 2f).coerceAtLeast(232f)
                    val (compactWindowWidth, compactWindowHeight, compactGravity) = getCompactWindowSpec(
                        density, isLandscape, totalWidthDp, current.compactAlert,
                    )
                    applyLayoutParams(
                        view = view,
                        params = params,
                        width = compactWindowWidth,
                        height = compactWindowHeight,
                        x = 0,
                        y = 0,
                        gravity = compactGravity,
                        flags = targetFlags,
                    )
                } else {
                    applyLayoutParams(
                        view = view,
                        params = params,
                        width = 1,
                        height = 1,
                        x = 0,
                        y = 0,
                        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL,
                        flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    )
                }
            }

            if (presentation.temporaryCharging || presentation.unlock || presentation.bluetooth || presentation.ringer ||
                presentation.airplane || presentation.clipboard || presentation.compactAlert
            ) {
                isCollapsing = false
                collapseJob?.cancel()
            } else if (isCollapsing) {
                return
            }

            val speedFactor = currentSettings.animationSpeed.coerceIn(0.4f, 2.5f)
            val collapseDelayMs = (560f / speedFactor).toLong().coerceIn(380L, 950L)

            if (wasExpanded) {
                wasExpanded = false
                isCollapsing = true
                // Keep MATCH_PARENT until the spring collapse animation has completely settled!
                collapseJob =
                    serviceScope.launch {
                        kotlinx.coroutines.delay(collapseDelayMs)
                        if (composeView !== view || layoutParams !== params) return@launch
                        isCollapsing = false
                        if (!IslandStateManager.isExpanded.value) {
                            applyCompactBounds()
                        }
                    }
            } else if (!presentation.compactVisible) {
                // When unoccupied and not always showing pill and no persistent widgets, keep bounds briefly for the smooth shrink-to-middle animation, then collapse
                collapseJob?.cancel()
                collapseJob =
                    serviceScope.launch {
                        kotlinx.coroutines.delay((420f / speedFactor).toLong().coerceIn(320L, 750L))
                        if (composeView !== view || layoutParams !== params) return@launch
                        if (!IslandStateManager.isExpanded.value && !readPresentation(expanded = false).compactVisible) {
                            applyLayoutParams(
                                view = view,
                                params = params,
                                width = 1,
                                height = 1,
                                x = 0,
                                y = 0,
                                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL,
                                flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                            )
                        }
                    }
            } else {
                applyCompactBounds()
            }
        }
    }

    private fun removeOverlay() {
        collapseJob?.cancel()
        collapseJob = null
        isCollapsing = false
        wasExpanded = false
        IslandStateManager.clearInstallationPreview()
        touchManager?.detach()
        touchManager = null
        composeView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (e: Exception) {
                Log.w("IslandOverlayService", "Overlay removal failed (${e.javaClass.simpleName})")
            }
        }
        composeView = null
        layoutParams = null
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    private fun initDroidbar() {
        if (droidbarView != null) return
        val wm = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManager = wm

        val density = resources.displayMetrics.density
        val realScreenHeight = getRealScreenHeight(wm)
        val initialWidth = (32 * density).toInt()
        val initialHeight = (72 * density).toInt()
        val yOffsetPx = (currentSettings.droidbarYOffsetDp * density).toInt()
        val initialY = (realScreenHeight / 2) - (initialHeight / 2) + yOffsetPx

        val flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        val type =
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

        val params =
            WindowManager
                .LayoutParams(
                    initialWidth,
                    initialHeight,
                    type,
                    flags,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    val edgeGravity = if (currentSettings.droidbarEdgeSide == DroidbarEdgeSide.LEFT) Gravity.START else Gravity.END
                    gravity = Gravity.TOP or edgeGravity
                    x = 0
                    y = initialY
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
        disableMoveAnimation(params)

        val v =
            ComposeView(this).apply {
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(lifecycleOwner)
                setContent {
                    val liveSettings by settingsRepository.effectiveSettingsFlow.collectAsState(initial = currentSettings)
                    val overlayColorScheme =
                        remember {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                dynamicDarkColorScheme(this@IslandOverlayService)
                            } else {
                                darkColorScheme()
                            }
                        }
                    MaterialExpressiveTheme(
                        colorScheme = overlayColorScheme,
                    ) {
                        DroidbarOverlay(
                            context = this@IslandOverlayService,
                            config = liveSettings.toDroidbarRenderConfig(),
                            activeScene = liveSettings.activeScene,
                            onToggleScene = {
                                attemptSettingsWrite {
                                    settingsRepository.updateSettings { base ->
                                        base.copy(activeScene = if (base.activeScene == null) IslandScene.TRIP else null)
                                    }
                                }
                            },
                            onExpandChanged = { isExpanded ->
                                updateDroidbarLayoutParams(isExpanded)
                            },
                        )
                    }
                }
            }
        droidbarWindow.attach(wm, v, params)
    }

    private fun getRealScreenHeight(wm: WindowManager): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wm.currentWindowMetrics.bounds.height()
        } else {
            val display = wm.defaultDisplay
            val size = android.graphics.Point()
            @Suppress("DEPRECATION")
            display.getRealSize(size)
            size.y
        }

    private fun updateDroidbarLayoutParams(isExpanded: Boolean) {
        val params = droidbarWindow.params ?: return
        val wm = windowManager ?: return
        val density = resources.displayMetrics.density
        val realScreenHeight = getRealScreenHeight(wm)

        if (isExpanded) {
            params.gravity = Gravity.TOP or Gravity.START
            params.width = WindowManager.LayoutParams.MATCH_PARENT
            params.height = WindowManager.LayoutParams.MATCH_PARENT
            params.x = 0
            params.y = 0
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        } else {
            val edgeGravity = if (currentSettings.droidbarEdgeSide == DroidbarEdgeSide.LEFT) Gravity.START else Gravity.END
            params.gravity = Gravity.TOP or edgeGravity
            params.width = (32 * density).toInt()
            params.height = (72 * density).toInt()
            params.x = 0
            val yOffsetPx = (currentSettings.droidbarYOffsetDp * density).toInt()
            params.y = (realScreenHeight / 2) - (params.height / 2) + yOffsetPx
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        }
        disableMoveAnimation(params)
        if (droidbarWindow.update(params)) {
            isDroidbarExpanded = isExpanded
        }
    }

    private fun removeDroidbar() {
        droidbarWindow.remove()
        isDroidbarExpanded = false
    }

    override fun onDestroy() {
        // Stop automatic shortcuts before releasing the service's platform resources.
        taskInvocationScope.cancel()
        systemAlertMonitor?.stop()
        systemAlertMonitor = null
        ChargeSleepTools.detach(this)
        removeDroidbar()
        removePixelGridOverlay()
        removeLightingOverlay()
        removeDuoStatusOverlay()
        removeScreenTintOverlay()
        unregisterShakeFlashlightListener()
        super.onDestroy()
        if (serviceInstance === this) {
            serviceInstance = null
        }
        persistentTelemetryManager?.stop()
        persistentTelemetryManager = null
        runCatching { unregisterReceiver(powerReceiver) }
        torchCallback?.let { cb ->
            runCatching { cameraManager?.unregisterTorchCallback(cb) }
        }
        torchCallback = null
        if (IslandStateManager.onSetFlashlightLevel === ownedSetFlashlight) {
            IslandStateManager.onSetFlashlightLevel = null
        }
        if (IslandStateManager.onTurnOffFlashlight === ownedOffFlashlight) {
            IslandStateManager.onTurnOffFlashlight = null
        }
        ownedSetFlashlight = null
        ownedOffFlashlight = null
        cameraManager = null
        primaryClipListener?.let { listener ->
            runCatching { clipboardManager?.removePrimaryClipChangedListener(listener) }
        }
        primaryClipListener = null
        clipboardManager = null
        displayListener?.let { listener ->
            runCatching { displayManager?.unregisterDisplayListener(listener) }
        }
        displayListener = null
        displayManager = null
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        removeOverlay()
        serviceScope.cancel()
    }

    private var clipboardManager: android.content.ClipboardManager? = null
    private var primaryClipListener: android.content.ClipboardManager.OnPrimaryClipChangedListener? = null

    private fun initClipboardListener() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager ?: return
        clipboardManager = cm
        val listener =
            android.content.ClipboardManager.OnPrimaryClipChangedListener {
                if (currentSettings.showClipboard) {
                    IslandStateManager.triggerClipboardEvent()
                }
            }
        primaryClipListener = listener
        runCatching { cm.addPrimaryClipChangedListener(listener) }
    }

    private fun initSystemToolsOverlaysObserver() {
        val toolsManager =
            com.droidisland.app.tools.SystemToolsManager
                .getInstance(applicationContext)
        serviceScope.launch {
            toolsManager.batteryPowerConfig.collectLatest { cfg ->
                if (cfg.pixelGridOverlayEnabled && Settings.canDrawOverlays(this@IslandOverlayService)) {
                    showOrUpdatePixelGridOverlay(cfg.pixelGridSpacing)
                } else {
                    removePixelGridOverlay()
                }
            }
        }
        serviceScope.launch {
            toolsManager.activeLightingEvent.collectLatest { event ->
                if (event != null && Settings.canDrawOverlays(this@IslandOverlayService)) {
                    ensureLightingOverlayShown()
                } else if (event == null) {
                    delay(400L)
                    if (toolsManager.activeLightingEvent.value == null) {
                        removeLightingOverlay()
                    }
                }
            }
        }
        serviceScope.launch {
            kotlinx.coroutines.flow
                .combine(
                    toolsManager.statusBarHidden,
                    toolsManager.duoStatusEnabled,
                    toolsManager.duoStatusConfig,
                ) { hidden, duo, cfg -> Triple(hidden == true && duo, cfg.xOffsetDp, cfg.yOffsetDp) }
                .collectLatest { (showDuo, xDp, yDp) ->
                    if (showDuo && Settings.canDrawOverlays(this@IslandOverlayService)) {
                        ensureDuoStatusOverlayShown(xDp, yDp)
                    } else {
                        removeDuoStatusOverlay()
                    }
                }
        }
        serviceScope.launch {
            toolsManager.screenTintConfig.collectLatest { cfg ->
                if (cfg.enabled && Settings.canDrawOverlays(this@IslandOverlayService)) {
                    showOrUpdateScreenTintOverlay(cfg.preset.colorArgb, cfg.intensityPercent)
                } else {
                    removeScreenTintOverlay()
                }
            }
        }
        serviceScope.launch {
            toolsManager.shakeFlashlightConfig.collectLatest { cfg ->
                if (cfg.enabled) {
                    registerShakeFlashlightListener(cfg.sensitivity, cfg.onlyWhenScreenOn)
                } else {
                    unregisterShakeFlashlightListener()
                }
            }
        }
    }

    private fun showOrUpdatePixelGridOverlay(spacing: Int) {
        val wm = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManager = wm
        val existing = pixelGridWindow.view
        if (existing != null) {
            existing.updateSpacing(spacing)
            return
        }
        val flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        val type =
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

        val params =
            WindowManager
                .LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    type,
                    flags,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = 0
                    y = 0
                    windowAnimations = 0
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
        disableMoveAnimation(params)

        val v =
            com.droidisland.app.tools.PixelGridOverlayView(this).apply {
                updateSpacing(spacing)
            }
        pixelGridWindow.attach(wm, v, params)
    }

    private fun removePixelGridOverlay() {
        pixelGridWindow.remove()
    }

    private fun ensureLightingOverlayShown() {
        if (lightingWindow.view != null) return
        val wm = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManager = wm

        val flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        val type =
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

        val params =
            WindowManager
                .LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    type,
                    flags,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = 0
                    y = 0
                    windowAnimations = 0
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
        disableMoveAnimation(params)

        val toolsManager =
            com.droidisland.app.tools.SystemToolsManager
                .getInstance(applicationContext)
        val v =
            ComposeView(this).apply {
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(lifecycleOwner)
                setViewTreeViewModelStoreOwner(lifecycleOwner)
                fitsSystemWindows = false
                setContent {
                    val activeEvent by toolsManager.activeLightingEvent.collectAsState()
                    com.droidisland.app.tools
                        .ActiveNotificationLightingOverlay(event = activeEvent)
                }
            }
        lightingWindow.attach(wm, v, params)
    }

    private fun removeLightingOverlay() {
        lightingWindow.remove()
    }

    private fun ensureDuoStatusOverlayShown(
        xOffsetDp: Int,
        yOffsetDp: Int,
    ) {
        val wm = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManager = wm
        val density = resources.displayMetrics.density

        val existing = duoStatusWindow.view
        if (existing != null) {
            val lp = duoStatusWindow.params
            if (lp != null) {
                lp.x = (xOffsetDp * density).toInt()
                lp.y = (yOffsetDp * density).toInt()
                duoStatusWindow.update(lp)
            }
            return
        }

        val flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        val type =
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

        val params =
            WindowManager
                .LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    type,
                    flags,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.END
                    x = (xOffsetDp * density).toInt()
                    y = (yOffsetDp * density).toInt()
                    windowAnimations = 0
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
        disableMoveAnimation(params)

        val toolsManager =
            com.droidisland.app.tools.SystemToolsManager
                .getInstance(applicationContext)
        val v =
            ComposeView(this).apply {
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(lifecycleOwner)
                setViewTreeViewModelStoreOwner(lifecycleOwner)
                fitsSystemWindows = false
                setContent {
                    val cfg by toolsManager.duoStatusConfig.collectAsState()
                    com.droidisland.app.tools.DuoStatusOverlay(
                        sizeDp = cfg.sizeDp,
                        showBatteryNumber = cfg.showBatteryNumber,
                        showNetworkIcon = cfg.showNetworkIcon,
                        showSignalDots = cfg.showSignalDots,
                    )
                }
            }
        duoStatusWindow.attach(wm, v, params)
    }

    private fun removeDuoStatusOverlay() {
        duoStatusWindow.remove()
    }

    private fun applyCutoutMode(params: WindowManager.LayoutParams) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun showOrUpdateScreenTintOverlay(
        colorArgb: Long,
        intensityPercent: Int,
    ) {
        val wm = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManager = wm
        val existing = screenTintWindow.view
        if (existing != null) {
            existing.updateTint(colorArgb, intensityPercent)
            return
        }
        val flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        val params =
            WindowManager
                .LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    flags,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    windowAnimations = 0
                    applyCutoutMode(this)
                }
        disableMoveAnimation(params)
        val v =
            com.droidisland.app.tools.ScreenTintOverlayView(this).apply {
                updateTint(colorArgb, intensityPercent)
            }
        screenTintWindow.attach(wm, v, params)
    }

    private fun removeScreenTintOverlay() {
        screenTintWindow.remove()
    }

    private fun registerShakeFlashlightListener(
        sensitivity: Int,
        onlyWhenScreenOn: Boolean,
    ) {
        unregisterShakeFlashlightListener()
        val sm = sensorManager ?: (getSystemService(Context.SENSOR_SERVICE) as? android.hardware.SensorManager) ?: return
        sensorManager = sm
        val linearSensor = sm.getDefaultSensor(android.hardware.Sensor.TYPE_LINEAR_ACCELERATION)
        val accelSensor = sm.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)
        val targetSensor = linearSensor ?: accelSensor ?: return
        val isLinear = linearSensor != null
        val threshold = 26f - (sensitivity.coerceIn(10, 100) / 100f) * 13f

        val listener =
            object : android.hardware.SensorEventListener {
                private var lastPeakMs = 0L
                private var lastTriggerMs = 0L

                override fun onSensorChanged(event: android.hardware.SensorEvent?) {
                    if (event == null) return
                    if (onlyWhenScreenOn) {
                        val pm = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                        if (pm?.isInteractive != true) return
                    }
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    val rawMag = kotlin.math.sqrt(x * x + y * y + z * z)
                    val mag = if (isLinear) rawMag else kotlin.math.abs(rawMag - 9.81f)
                    if (mag < threshold) return

                    val now = System.currentTimeMillis()
                    if (now - lastTriggerMs < 1200L) return
                    if (lastPeakMs == 0L || (now - lastPeakMs) > 650L) {
                        lastPeakMs = now
                    } else if ((now - lastPeakMs) >= 120L) {
                        lastPeakMs = 0L
                        lastTriggerMs = now
                        toggleTorchFromShake()
                    }
                }

                override fun onAccuracyChanged(
                    sensor: android.hardware.Sensor?,
                    accuracy: Int,
                ) {}
            }
        shakeSensorListener = listener
        runCatching {
            sm.registerListener(listener, targetSensor, android.hardware.SensorManager.SENSOR_DELAY_GAME)
        }
    }

    private fun unregisterShakeFlashlightListener() {
        shakeSensorListener?.let { listener ->
            runCatching { sensorManager?.unregisterListener(listener) }
        }
        shakeSensorListener = null
    }

    private fun toggleTorchFromShake() {
        val cm = cameraManager ?: (getSystemService(Context.CAMERA_SERVICE) as? CameraManager) ?: return
        val id = torchCameraId ?: return
        val currentlyOn = IslandStateManager.isFlashlightOn.value
        runCatching {
            cm.setTorchMode(id, !currentlyOn)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                vm?.defaultVibrator?.vibrate(
                    android.os.VibrationEffect.createOneShot(45L, android.os.VibrationEffect.DEFAULT_AMPLITUDE),
                )
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                v?.vibrate(
                    android.os.VibrationEffect.createOneShot(45L, android.os.VibrationEffect.DEFAULT_AMPLITUDE),
                )
            }
        }
    }

    private fun startSystemToolsScheduleChecker() {
        serviceScope.launch(Dispatchers.Default) {
            val toolsManager =
                com.droidisland.app.tools.SystemToolsManager
                    .getInstance(applicationContext)
            while (isActive) {
                val report: (ScheduleCheckKind, ScheduleCheckFailure) -> Unit = { kind, failure ->
                    // Diagnostics deliberately omit exception messages, task/rule names and command data.
                    Log.w("IslandOverlayService", "Schedule check failed: ${kind.name}/${failure.name}")
                }
                runScheduleCheck(
                    ScheduleCheckKind.SYSTEM_TOOLS,
                    check = { kotlinx.coroutines.withContext(Dispatchers.Main.immediate) { toolsManager.checkSchedulesNow() } },
                    report = report,
                )
                runScheduleCheck(ScheduleCheckKind.TASK_AUTOMATION, { taskAutomationRuntime.checkSchedules() }, report)
                delay(20_000L)
            }
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        runCatching {
            manager?.deleteNotificationChannel("droidbubble_overlay_channel")
            manager?.deleteNotificationChannel("droidbubble_overlay_service")
        }
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                "Droidisland Service",
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = "Keeps Dynamic Island running smoothly"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_SECRET
            }
        manager?.createNotificationChannel(channel)
    }
}

// Custom LifecycleOwner for Compose in WindowManager Service
class CustomLifecycleOwner :
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    fun handleLifecycleEvent(event: Lifecycle.Event) {
        lifecycleRegistry.handleLifecycleEvent(event)
    }

    fun performRestore(savedState: Bundle?) {
        savedStateRegistryController.performRestore(savedState)
    }
}
