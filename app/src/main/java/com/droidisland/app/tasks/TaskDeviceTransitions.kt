package com.droidisland.app.tasks

/** Normalize physical broadcast evidence, not the user's independently configured trigger definitions. */
internal class TaskDeviceTransitions {
    private var plugged: Boolean? = null
    private var airplane: Boolean? = null
    private var ringer: TaskRingerMode? = null
    private var screenOn: Boolean? = null
    private var unlockDelivered = false

    private data class BluetoothState(
        var aclKnown: Boolean = false,
        var connected: Boolean? = null,
        val profiles: MutableSet<String> = mutableSetOf(),
    )
    private val devices = LinkedHashMap<String, BluetoothState>(16, 0.75f, true)

    fun seedPower(connected: Boolean?) {
        plugged = connected
    }

    /** Broadcast claims do not advance state unless supported by a current native observation. */
    fun powerChanged(observed: Boolean?, reported: Boolean? = null): DeviceEventType? {
        if (observed == null || (reported != null && observed != reported)) return null
        val previous = plugged
        plugged = observed
        if (previous == null || previous == observed) return null
        return if (observed) DeviceEventType.CHARGING_CONNECTED else DeviceEventType.CHARGING_DISCONNECTED
    }

    fun seedAirplane(observed: Boolean?) { airplane = observed }

    fun airplaneChanged(observed: Boolean?, reported: Boolean? = null): DeviceEventType? {
        if (observed == null || (reported != null && observed != reported)) return null
        val previous = airplane
        airplane = observed
        if (previous == null || previous == observed) return null
        return if (observed) DeviceEventType.AIRPLANE_MODE_ON else DeviceEventType.AIRPLANE_MODE_OFF
    }

    fun seedRinger(observed: TaskRingerMode?) { ringer = observed }

    fun ringerChanged(observed: TaskRingerMode?, reported: TaskRingerMode? = null): DeviceEventType? {
        if (observed == null || (reported != null && observed != reported)) return null
        val previous = ringer
        ringer = observed
        if (previous == null || previous == observed) return null
        return when (observed) {
            TaskRingerMode.SILENT -> DeviceEventType.RINGER_SILENT
            TaskRingerMode.VIBRATE -> DeviceEventType.RINGER_VIBRATE
            TaskRingerMode.NORMAL -> DeviceEventType.RINGER_NORMAL
        }
    }

    /** The initial sticky screen state is a baseline rather than a user action. */
    fun seedScreen(interactive: Boolean?, locked: Boolean?) {
        screenOn = interactive
        unlockDelivered = interactive == true && locked == false
    }

    fun screenTurnedOff(interactive: Boolean?): DeviceEventType? {
        if (interactive != false) return null
        val changed = screenOn != false
        screenOn = false
        unlockDelivered = false
        return DeviceEventType.SCREEN_OFF.takeIf { changed }
    }

    fun screenTurnedOn(interactive: Boolean?, locked: Boolean?): DeviceEventType? {
        if (interactive != true) return null
        if (screenOn != true) unlockDelivered = false
        screenOn = true
        if (locked == true) {
            unlockDelivered = false
            return null
        }
        return userPresent(interactive, locked)
    }

    fun userPresent(interactive: Boolean?, locked: Boolean?): DeviceEventType? {
        if (interactive != true || locked != false || unlockDelivered) return null
        screenOn = true
        unlockDelivered = true
        return DeviceEventType.SCREEN_UNLOCKED
    }

    /** A confirmed lock can precede a later unlock even if the display remained interactive. */
    fun locked() {
        unlockDelivered = false
    }

    /**
     * ACL is the physical-link authority once observed for a device. Device-scoped
     * profile broadcasts are a fallback for devices that expose only profile events.
     * With no readable device identity, accept canonical ACL only; never merge
     * unknown profiles into a guessed device.
     */
    fun bluetooth(deviceIdentity: String?, source: String, connected: Boolean): DeviceEventType? {
        val acl = source == ACL
        if (deviceIdentity.isNullOrBlank()) {
            return if (acl) bluetoothEvent(connected) else null
        }
        val state = devices.getOrPut(deviceIdentity) { BluetoothState() }
        val previous = state.connected
        if (acl) {
            state.aclKnown = true
            state.connected = connected
            if (!connected) state.profiles.clear()
        } else if (state.aclKnown) {
            return null
        } else {
            if (connected) {
                state.profiles.add(source)
                state.connected = true
            } else {
                state.profiles.remove(source)
                // A profile-only device remains connected while any observed profile is active.
                state.connected = state.profiles.isNotEmpty()
            }
        }
        // Keep bounded disconnected observations while retaining currently connected devices.
        if (devices.size > MAX_DEVICES) {
            val iterator = devices.entries.iterator()
            while (devices.size > MAX_DEVICES && iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.value.connected == false && entry.key != deviceIdentity) iterator.remove()
            }
        }
        val current = state.connected ?: return null
        return if (previous != current) bluetoothEvent(current) else null
    }

    private fun bluetoothEvent(connected: Boolean) =
        if (connected) DeviceEventType.BLUETOOTH_CONNECTED else DeviceEventType.BLUETOOTH_DISCONNECTED

    companion object {
        const val ACL = "acl"
        private const val MAX_DEVICES = 128
    }
}

internal enum class TaskRingerMode { SILENT, VIBRATE, NORMAL }
