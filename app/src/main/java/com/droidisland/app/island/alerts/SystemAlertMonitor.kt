package com.droidisland.app.island.alerts

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.hardware.usb.UsbManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import com.droidisland.app.R
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.island.quicktools.IslandToolModes
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.permissions.PermissionHelper
import kotlin.math.roundToInt

/** Callback-driven observation only. No settings mutation, scanning, private APIs or polling loop. */
internal class SystemAlertMonitor(
    context: Context,
    private val settings: () -> IslandSettings,
) {
    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val logic = SystemAlertLogic()
    private val audio = app.getSystemService(AudioManager::class.java)
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val power = app.getSystemService(PowerManager::class.java)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private var started = false
    private var receiverRegistered = false
    private var audioRegistered = false
    private var networkRegistered = false
    private var previousBattery = -1
    private var previousHeadsetState: Boolean? = null

    private data class BatterySample(
        val percent: Int,
        val time: Long,
    )

    private data class Endpoint(
        val key: String,
        val product: String?,
        val bluetooth: Boolean,
        val address: String?,
    )

    private val batteryReports = LinkedHashMap<String, BatterySample>()
    private val pendingBluetooth = mutableMapOf<String, Runnable>()
    private var endpoints = emptyMap<String, Endpoint>()
    private val watchedStreams =
        listOf(
            AudioManager.STREAM_MUSIC to R.string.sa_stream_media,
            AudioManager.STREAM_RING to R.string.sa_stream_ring,
            AudioManager.STREAM_ALARM to R.string.sa_stream_alarm,
            AudioManager.STREAM_NOTIFICATION to R.string.sa_stream_notification,
            AudioManager.STREAM_VOICE_CALL to R.string.sa_stream_call,
        )
    private val volumeValues = mutableMapOf<Int, Int>()
    private val refreshLevels = Runnable { observeLevels() }

    fun start() {
        if (started) return
        started = true
        // Sticky broadcasts and initial readings establish state, not "connected" announcements.
        observeSettings()
        observeNetworks()
        observePower()
        observeRinger()
        observeDnd()
        observeLevels()
        endpoints = readEndpoints() ?: emptyMap()
        runCatching { app.getSystemService(UsbManager::class.java)?.deviceList?.size }
            .getOrNull()
            ?.let { logic.stateChanged("usbHost", it.toString(), false) }
        readBluetoothAdapterState()?.let { state ->
            when (state) {
                BluetoothAdapter.STATE_ON -> logic.stateChanged("btAdapter", "true", false)
                BluetoothAdapter.STATE_OFF -> logic.stateChanged("btAdapter", "false", false)
            }
        }
        runCatching { app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }
            .getOrNull()
            ?.let { observeBattery(it) }

        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                addAction("android.media.INTERNAL_RINGER_MODE_CHANGED_ACTION")
                addAction("android.media.VOLUME_CHANGED_ACTION")
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction("android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED")
                addAction("android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED")
                addAction("android.bluetooth.le_audio.profile.action.LE_AUDIO_CONNECTION_STATE_CHANGED")
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
                addAction(Intent.ACTION_HEADSET_PLUG)
                addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
                addAction("android.net.wifi.WIFI_AP_STATE_CHANGED")
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            }
        receiverRegistered =
            runCatching {
                // Bluetooth is sent by a highly privileged non-system-UID component on some builds.
                androidx.core.content.ContextCompat.registerReceiver(
                    app,
                    receiver,
                    filter,
                    androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
                )
                true
            }.getOrDefault(false)
        runCatching {
            listOf(
                Settings.Global.getUriFor(Settings.Global.AIRPLANE_MODE_ON),
                Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
                Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE),
                Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
            ).forEach { app.contentResolver.registerContentObserver(it, false, observer) }
            // Volume changes may be reflected in a system setting without the vendor broadcast.
            app.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, levelObserver)
            true
        }.getOrDefault(false)
        audioRegistered =
            runCatching {
                audio?.registerAudioDeviceCallback(audioCallback, handler) ?: error("No audio manager")
                true
            }.getOrDefault(false)
        networkRegistered =
            runCatching {
                val request =
                    NetworkRequest
                        .Builder()
                        .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                        .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
                        .removeCapability(NetworkCapabilities.NET_CAPABILITY_TRUSTED)
                        .build()
                connectivity?.registerNetworkCallback(request, networkCallback, handler) ?: error("No connectivity manager")
                true
            }.getOrDefault(false)
    }

    fun stop() {
        started = false
        if (receiverRegistered) runCatching { app.unregisterReceiver(receiver) }
        // Unregister even if registration partially succeeded.
        runCatching { app.contentResolver.unregisterContentObserver(observer) }
        runCatching { app.contentResolver.unregisterContentObserver(levelObserver) }
        if (audioRegistered) runCatching { audio?.unregisterAudioDeviceCallback(audioCallback) }
        if (networkRegistered) runCatching { connectivity?.unregisterNetworkCallback(networkCallback) }
        handler.removeCallbacksAndMessages(null)
        receiverRegistered = false
        audioRegistered = false
        networkRegistered = false
        endpoints = emptyMap()
        batteryReports.clear()
        pendingBluetooth.clear()
        SystemAlertCenter.clear()
    }

    private fun emit(alert: SystemAlert) {
        val config = settings()
        if (!started || !config.isEnabled || IslandStateManager.isDeviceLocked.value ||
            IslandToolModes.state.value.hideIsland() ||
            !SystemAlertPreferences.enabled(app, alert.kind, config)
        ) {
            return
        }
        SystemAlertCenter.publish(alert, SystemAlertPreferences.durationSeconds(app))
    }

    private fun observeSwitch(
        kind: SystemAlertKind,
        key: String,
        value: Boolean?,
        connectivityEvent: Boolean = false,
    ) {
        if (value == null || !logic.stateChanged(key, value.toString(), false)) return
        emit(
            SystemAlert(
                kind,
                if (connectivityEvent) {
                    if (value) SystemAlertStatus.CONNECTED else SystemAlertStatus.DISCONNECTED
                } else {
                    if (value) SystemAlertStatus.ON else SystemAlertStatus.OFF
                },
            ),
        )
    }

    private fun setting(key: String): Int? =
        runCatching {
            Settings.System.getInt(app.contentResolver, key)
        }.getOrNull()

    private fun observeSettings() {
        observeSwitch(
            SystemAlertKind.AIRPLANE,
            "airplane",
            runCatching { Settings.Global.getInt(app.contentResolver, Settings.Global.AIRPLANE_MODE_ON) != 0 }.getOrNull(),
        )
        observeSwitch(SystemAlertKind.ROTATION, "rotate", setting(Settings.System.ACCELEROMETER_ROTATION)?.let { it != 0 })
        observeSwitch(
            SystemAlertKind.ADAPTIVE_BRIGHTNESS,
            "adaptive",
            setting(Settings.System.SCREEN_BRIGHTNESS_MODE)?.let { it == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC },
        )
    }

    private fun observeLevels(preferredStream: Int? = null) {
        if (!started) return
        val changed = mutableListOf<SystemAlert>()
        for ((stream, label) in watchedStreams) {
            val level =
                runCatching {
                    val manager = audio ?: return@runCatching null
                    val max = manager.getStreamMaxVolume(stream)
                    val current = manager.getStreamVolume(stream)
                    if (max > 0) (100f * current / max).roundToInt().coerceIn(0, 100) else null
                }.getOrNull() ?: continue
            val previous = volumeValues.put(stream, level)
            if (previous != null && previous != level) {
                val alert = SystemAlert(SystemAlertKind.VOLUME, SystemAlertStatus.LEVEL, percent = level, streamName = label)
                if (stream == preferredStream) changed.add(0, alert) else changed.add(alert)
            }
        }
        // Avoid multiple linked streams (ringer/notifications) overwriting one another.
        changed.firstOrNull()?.let(::emit)
        if (setting(Settings.System.SCREEN_BRIGHTNESS_MODE) != Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
            // Standard public brightness range; invalid/OEM-unknown ranges are omitted.
            setting(Settings.System.SCREEN_BRIGHTNESS)?.takeIf { it in 0..255 }?.let {
                val pct = (it * 100f / 255f).roundToInt()
                if (logic.stateChanged("brightness", pct.toString(), false)) {
                    emit(SystemAlert(SystemAlertKind.BRIGHTNESS, SystemAlertStatus.LEVEL, percent = pct))
                }
            }
        }
    }

    private fun observePower() = observeSwitch(SystemAlertKind.POWER_SAVE, "power", power?.isPowerSaveMode)

    private fun observeRinger() {
        val mode = runCatching { audio?.ringerMode }.getOrNull() ?: return
        if (!logic.stateChanged("ringer", mode.toString(), false)) return
        val status =
            when (mode) {
                AudioManager.RINGER_MODE_SILENT -> SystemAlertStatus.SILENT
                AudioManager.RINGER_MODE_VIBRATE -> SystemAlertStatus.VIBRATE
                AudioManager.RINGER_MODE_NORMAL -> SystemAlertStatus.SOUND
                else -> return
            }
        emit(SystemAlert(SystemAlertKind.RINGER, status))
    }

    private fun observeDnd() {
        val mode = runCatching { notifications?.currentInterruptionFilter }.getOrNull() ?: return
        if (mode == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) return
        observeSwitch(SystemAlertKind.DND, "dnd", mode != NotificationManager.INTERRUPTION_FILTER_ALL)
    }

    @Suppress("DEPRECATION")
    private fun observeNetworks() {
        val transports =
            runCatching {
                val manager = connectivity ?: return@runCatching null
                val all = manager.allNetworks.mapNotNull(manager::getNetworkCapabilities)
                Pair(
                    all.any { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) },
                    all.any { it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) },
                )
            }.getOrNull() ?: return
        observeSwitch(SystemAlertKind.WIFI, "wifi", transports.first, true)
        observeSwitch(SystemAlertKind.VPN, "vpn", transports.second)
    }

    private fun observeBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (scale <= 0 || level !in 0..scale) return
        val pct = (100f * level / scale).roundToInt()
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
        // If plug status is unknown, do not claim a discharging warning.
        val threshold = SystemAlertLogic.lowBatteryThreshold(previousBattery, pct, plugged != 0)
        previousBattery = pct
        if (threshold >= 0) emit(SystemAlert(SystemAlertKind.LOW_BATTERY, SystemAlertStatus.LEVEL, percent = pct))
    }

    private fun endpoint(info: AudioDeviceInfo): Endpoint? {
        // These are actual routed audio endpoints; never infer a device type from its name.
        val bluetooth =
            when (info.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_HEARING_AID, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_BLE_BROADCAST,
                -> true

                else -> false
            }
        val headset =
            bluetooth || info.type in
                listOf(
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    AudioDeviceInfo.TYPE_LINE_ANALOG,
                )
        if (!headset) return null
        val name =
            runCatching {
                info.productName
                    ?.toString()
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?.take(60)
            }.getOrNull()
        val address =
            runCatching { info.address?.takeIf { it.isNotBlank() } }
                .getOrNull()
                ?.takeUnless { bluetooth && (it == "02:00:00:00:00:00" || it == "00:00:00:00:00:00") }
        val key = if (bluetooth) "bt:${address ?: name ?: info.id}" else "wired:${address ?: info.type}"
        return Endpoint(key, name, bluetooth, address)
    }

    private fun readEndpoints(): Map<String, Endpoint>? =
        runCatching {
            val manager = audio ?: return@runCatching null
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).mapNotNull(::endpoint).associateBy { it.key }
        }.getOrNull()

    private fun refreshEndpoints() {
        if (!started) return
        val current = readEndpoints() ?: return
        val previous = endpoints
        endpoints = current
        (previous.keys - current.keys).mapNotNull(previous::get).forEach {
            if (it.bluetooth) {
                publishBluetoothTransition(it.address, it.product, connected = false, audioDevice = true)
            } else {
                emit(SystemAlert(SystemAlertKind.HEADSET, SystemAlertStatus.DISCONNECTED, deviceName = it.product))
            }
        }
        (current.keys - previous.keys).mapNotNull(current::get).forEach {
            if (it.bluetooth) {
                publishBluetoothTransition(it.address, it.product, connected = true, audioDevice = true)
            } else {
                emit(SystemAlert(SystemAlertKind.HEADSET, SystemAlertStatus.CONNECTED, deviceName = it.product))
            }
        }
    }

    private fun publishBluetoothTransition(
        address: String?,
        name: String?,
        connected: Boolean,
        audioDevice: Boolean,
    ) {
        if (!started || !settings().showBluetooth ||
            logic.bluetoothDuplicate(address, name, connected, SystemClock.elapsedRealtime())
        ) {
            return
        }
        emit(
            SystemAlert(
                if (audioDevice) SystemAlertKind.HEADSET else SystemAlertKind.BLUETOOTH,
                if (connected) SystemAlertStatus.CONNECTED else SystemAlertStatus.DISCONNECTED,
                deviceName = name,
                battery = if (connected) address?.let(::batteryFor) else null,
                deviceKey = address,
            ),
        )
    }

    private fun bluetoothAllowed(): Boolean = PermissionHelper.isBluetoothConnectGranted(app)

    private fun readBluetoothAdapterState(): Int? =
        if (bluetoothAllowed()) {
            runCatching { app.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter?.state }.getOrNull()
        } else {
            null
        }

    @Suppress("DEPRECATION")
    private fun bluetoothDevice(intent: Intent): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

    private fun batteryFor(key: String): Int? =
        batteryReports[key]
            ?.takeIf {
                SystemClock.elapsedRealtime() - it.time in 0..300_000
            }?.percent

    @android.annotation.SuppressLint("MissingPermission") // bluetoothAllowed() checks BLUETOOTH_CONNECT; all platform calls are guarded.
    private fun observeBluetooth(intent: Intent, connected: Boolean, profile: Boolean = false) {
        if (!bluetoothAllowed()) return
        val device = runCatching { bluetoothDevice(intent) }.getOrNull() ?: return
        val address = runCatching { device.address }.getOrNull() ?: return
        val audioDevice =
            profile ||
                runCatching { device.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO }.getOrDefault(false)
        val name =
            runCatching {
                device.name
                    ?.trim()
                    ?.take(60)
                    ?.takeIf(String::isNotBlank)
            }.getOrNull()
        if (!logic.stateChanged("${if (profile) intent.action else "acl"}:$address", connected.toString(), true)) return
        if (!settings().showBluetooth) return
        // ACL and audio-profile connection broadcasts are a fallback when a device is
        // connected but not yet selected as the media route. Coalesce them with actual routes.
        // Profile disconnect alone isn't proof of physical disconnection (other profiles may stay).
        if (profile && !connected) return
        if (audioDevice) {
            pendingBluetooth.remove(address)?.let(handler::removeCallbacks)
            val task =
                Runnable {
                    pendingBluetooth.remove(address)
                    publishBluetoothTransition(address, name, connected, true)
                }
            pendingBluetooth[address] = task
            handler.postDelayed(task, 300)
        } else {
            publishBluetoothTransition(address, name, connected, false)
        }
    }

    private fun observeBluetoothBattery(intent: Intent) {
        if (!bluetoothAllowed()) return
        val device = runCatching { bluetoothDevice(intent) }.getOrNull() ?: return
        val address = runCatching { device.address }.getOrNull() ?: return
        val level = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
        if (!SystemAlertLogic.validPercent(level)) return
        batteryReports[address] = BatterySample(level, SystemClock.elapsedRealtime())
        if (batteryReports.size > 64) batteryReports.remove(batteryReports.keys.first())
        SystemAlertCenter.batteryReported(address, level)
    }

    private val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                if (!started) return
                runCatching {
                    when (intent.action) {
                        Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                            observeSettings()
                        }

                        AudioManager.RINGER_MODE_CHANGED_ACTION, "android.media.INTERNAL_RINGER_MODE_CHANGED_ACTION" -> {
                            observeRinger()
                        }

                        "android.media.VOLUME_CHANGED_ACTION" -> {
                            observeLevels(intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1))
                        }

                        BluetoothDevice.ACTION_ACL_CONNECTED -> {
                            observeBluetooth(intent, true)
                        }

                        BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                            observeBluetooth(intent, false)
                        }

                        "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED",
                        "android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED",
                        "android.bluetooth.le_audio.profile.action.LE_AUDIO_CONNECTION_STATE_CHANGED",
                        -> {
                            when (intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)) {
                                BluetoothProfile.STATE_CONNECTED -> observeBluetooth(intent, true, profile = true)
                                BluetoothProfile.STATE_DISCONNECTED -> observeBluetooth(intent, false, profile = true)
                            }
                        }

                        BluetoothAdapter.ACTION_STATE_CHANGED -> {
                            val real = readBluetoothAdapterState()
                            val on =
                                when (real) {
                                    BluetoothAdapter.STATE_ON -> true
                                    BluetoothAdapter.STATE_OFF -> false
                                    else -> return@runCatching
                                }
                            if (!on) batteryReports.clear()
                            if (logic.stateChanged("btAdapter", on.toString(), !isInitialStickyBroadcast)) {
                                emit(SystemAlert(SystemAlertKind.BLUETOOTH, if (on) SystemAlertStatus.ON else SystemAlertStatus.OFF))
                            }
                        }

                        "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                            observeBluetoothBattery(intent)
                        }

                        Intent.ACTION_HEADSET_PLUG -> {
                            val current = intent.getIntExtra("state", -1).takeIf { it in 0..1 }?.let { it == 1 } ?: return@runCatching
                            val previous = previousHeadsetState
                            previousHeadsetState = current
                            if (!audioRegistered && previous != null && previous != current) {
                                emit(
                                    SystemAlert(
                                        SystemAlertKind.HEADSET,
                                        if (current) SystemAlertStatus.CONNECTED else SystemAlertStatus.DISCONNECTED,
                                    ),
                                )
                            }
                        }

                        WifiManager.NETWORK_STATE_CHANGED_ACTION -> {
                            observeNetworks()
                        }

                        "android.net.wifi.WIFI_AP_STATE_CHANGED" -> {
                            // This transition is exposed by some OEMs; never guess when it is absent.
                            val state = intent.getIntExtra("wifi_state", -1)
                            if (state == 13 || state == 11) {
                                val on = state == 13
                                if (logic.stateChanged("hotspot", on.toString(), !isInitialStickyBroadcast)) {
                                    emit(SystemAlert(SystemAlertKind.HOTSPOT, if (on) SystemAlertStatus.ON else SystemAlertStatus.OFF))
                                }
                            }
                        }

                        PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                            observePower()
                        }

                        Intent.ACTION_BATTERY_CHANGED -> {
                            observeBattery(intent)
                        }

                        NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                            observeDnd()
                        }

                        UsbManager.ACTION_USB_DEVICE_ATTACHED, UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                            // Read actual host inventory, not arbitrary fields of an external broadcast.
                            val count =
                                runCatching { app.getSystemService(UsbManager::class.java)?.deviceList?.size }.getOrNull()
                                    ?: return@runCatching
                            if (logic.stateChanged("usbHost", count.toString(), !isInitialStickyBroadcast)) {
                                emit(
                                    SystemAlert(
                                        SystemAlertKind.USB,
                                        if (intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED &&
                                            count > 0
                                        ) {
                                            SystemAlertStatus.CONNECTED
                                        } else {
                                            SystemAlertStatus.DISCONNECTED
                                        },
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

    private val observer =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                if (started) {
                    observeSettings()
                    scheduleLevels()
                }
            }
        }

    private val levelObserver =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                if (started) scheduleLevels()
            }
        }

    /** Accessibility only supplies a wakeup, never a guessed volume percentage. */
    fun scheduleVolumeReadback() {
        if (!started) return
        handler.removeCallbacks(refreshLevels)
        handler.postDelayed(refreshLevels, 140)
    }

    private fun scheduleLevels() {
        handler.removeCallbacks(refreshLevels)
        handler.postDelayed(refreshLevels, 80)
    }

    private val audioCallback =
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refreshEndpoints()

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refreshEndpoints()
        }

    private val networkCallback =
        object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (started) observeNetworks()
            }

            override fun onLost(network: Network) {
                if (started) observeNetworks()
            }

            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities,
            ) {
                if (started) observeNetworks()
            }
        }
}
