package com.droidisland.app.tasks

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.droidisland.app.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

enum class ToggleActionType {
    TOGGLE,
    TURN_ON,
    TURN_OFF,
}

enum class RingerActionType {
    SET_RING,
    SET_VIBRATE,
    TOGGLE,
}

enum class MediaActionType {
    PLAY,
    PAUSE,
    TOGGLE_PLAYBACK,
    SKIP,
}

enum class VariableScope {
    LOCAL,
    GLOBAL,
}

enum class MathOperator(
    val symbol: String,
    @StringRes val labelRes: Int,
) {
    ADD("+", R.string.math_add),
    SUBTRACT("-", R.string.math_subtract),
    MULTIPLY("×", R.string.math_multiply),
    DIVIDE("÷", R.string.math_divide),
    MODULO("%", R.string.math_modulo),
}

enum class DeviceEventType(
    @StringRes val displayNameRes: Int,
    @StringRes val descriptionRes: Int,
) {
    WIFI_CONNECTED(R.string.event_wifi_connected, R.string.event_wifi_connected_desc),
    WIFI_DISCONNECTED(R.string.event_wifi_disconnected, R.string.event_wifi_disconnected_desc),
    CHARGING_CONNECTED(R.string.event_charging_started, R.string.event_charging_started_desc),
    CHARGING_DISCONNECTED(R.string.event_charging_stopped, R.string.event_charging_stopped_desc),
    BATTERY_AT_LEVEL(R.string.event_battery_at_level, R.string.event_battery_at_level_desc),
    BATTERY_BELOW_LEVEL(R.string.event_battery_below, R.string.event_battery_below_desc),
    BATTERY_ABOVE_LEVEL(R.string.event_battery_above, R.string.event_battery_above_desc),
    BLUETOOTH_CONNECTED(R.string.event_bluetooth_connected, R.string.event_bluetooth_connected_desc),
    BLUETOOTH_DISCONNECTED(R.string.event_bluetooth_disconnected, R.string.event_bluetooth_disconnected_desc),
    SCREEN_UNLOCKED(R.string.event_unlocked, R.string.event_unlocked_desc),
    SCREEN_OFF(R.string.event_screen_off, R.string.event_screen_off_desc),
    AIRPLANE_MODE_ON(R.string.event_airplane_on, R.string.event_airplane_on_desc),
    AIRPLANE_MODE_OFF(R.string.event_airplane_off, R.string.event_airplane_off_desc),
    RINGER_SILENT(R.string.event_ringer_silent, R.string.event_ringer_silent_desc),
    RINGER_VIBRATE(R.string.event_ringer_vibrate, R.string.event_ringer_vibrate_desc),
    RINGER_NORMAL(R.string.event_ringer_normal, R.string.event_ringer_normal_desc),
    ;

    val requiresBatteryThreshold: Boolean
        get() = this == BATTERY_AT_LEVEL || this == BATTERY_BELOW_LEVEL || this == BATTERY_ABOVE_LEVEL
}

sealed class TaskTrigger {
    abstract val id: String

    data class TimeSchedule(
        override val id: String =
            java.util.UUID
                .randomUUID()
                .toString(),
        val hour: Int = 8,
        val minute: Int = 0,
        // ISO days of week: 1 = Mon, 2 = Tue, 3 = Wed, 4 = Thu, 5 = Fri, 6 = Sat, 7 = Sun
        val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    ) : TaskTrigger()

    data class SpecificDate(
        override val id: String =
            java.util.UUID
                .randomUUID()
                .toString(),
        val year: Int = 2026,
        val month: Int = 1, // 1..12
        val dayOfMonth: Int = 1,
        val hour: Int = 9,
        val minute: Int = 0,
    ) : TaskTrigger()

    data class DeviceEvent(
        override val id: String =
            java.util.UUID
                .randomUUID()
                .toString(),
        val eventType: DeviceEventType = DeviceEventType.WIFI_CONNECTED,
        val batteryThreshold: Int = 20,
    ) : TaskTrigger()

    fun getDisplayName(context: Context): String =
        when (this) {
            is TimeSchedule -> {
                val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
                val daysStr =
                    when {
                        daysOfWeek.size >= 7 || daysOfWeek.isEmpty() -> {
                            context.getString(R.string.task_every_day)
                        }

                        daysOfWeek == setOf(1, 2, 3, 4, 5) -> {
                            context.getString(R.string.task_weekdays)
                        }

                        daysOfWeek == setOf(6, 7) -> {
                            context.getString(R.string.task_weekends)
                        }

                        else -> {
                            daysOfWeek
                                .sorted()
                                .mapNotNull { day ->
                                    runCatching {
                                        DayOfWeek.of(day).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                    }.getOrNull()
                                }.joinToString(", ")
                        }
                    }
                context.getString(R.string.task_trigger_at, timeStr, daysStr)
            }

            is SpecificDate -> {
                val dateStr =
                    runCatching {
                        LocalDate
                            .of(year, month, dayOfMonth)
                            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
                    }.getOrDefault(String.format(Locale.US, "%04d-%02d-%02d", year, month, dayOfMonth))
                val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
                context.getString(R.string.task_trigger_date, dateStr, timeStr)
            }

            is DeviceEvent -> {
                val name = context.getString(eventType.displayNameRes)
                if (eventType.requiresBatteryThreshold) {
                    context.getString(R.string.task_trigger_battery, name, batteryThreshold)
                } else {
                    name
                }
            }
        }

    fun getIcon(): ImageVector =
        when (this) {
            is TimeSchedule -> {
                Icons.Default.Schedule
            }

            is SpecificDate -> {
                Icons.Default.Event
            }

            is DeviceEvent -> {
                when (eventType) {
                    DeviceEventType.WIFI_CONNECTED, DeviceEventType.WIFI_DISCONNECTED -> Icons.Default.Wifi
                    DeviceEventType.CHARGING_CONNECTED, DeviceEventType.CHARGING_DISCONNECTED -> Icons.Default.Bolt
                    DeviceEventType.BATTERY_AT_LEVEL, DeviceEventType.BATTERY_BELOW_LEVEL, DeviceEventType.BATTERY_ABOVE_LEVEL -> Icons.Default.BatteryStd
                    DeviceEventType.BLUETOOTH_CONNECTED, DeviceEventType.BLUETOOTH_DISCONNECTED -> Icons.Default.Bluetooth
                    DeviceEventType.SCREEN_UNLOCKED, DeviceEventType.SCREEN_OFF -> Icons.Default.LockOpen
                    DeviceEventType.AIRPLANE_MODE_ON, DeviceEventType.AIRPLANE_MODE_OFF -> Icons.Default.AirplanemodeActive
                    DeviceEventType.RINGER_SILENT, DeviceEventType.RINGER_VIBRATE, DeviceEventType.RINGER_NORMAL -> Icons.Default.NotificationsActive
                }
            }
        }
}

internal fun TaskTrigger.DeviceEvent.matchesBatteryTransition(
    previous: Int?,
    current: Int,
): Boolean {
    if (previous == current) return false
    val target = batteryThreshold.coerceIn(1, 100)
    return when (eventType) {
        DeviceEventType.BATTERY_AT_LEVEL -> current == target
        DeviceEventType.BATTERY_BELOW_LEVEL -> current <= target && (previous == null || previous > target)
        DeviceEventType.BATTERY_ABOVE_LEVEL -> current >= target && (previous == null || previous < target)
        else -> false
    }
}

sealed class TaskAction {
    data class OpenApp(
        val packageName: String,
        val appLabel: String,
    ) : TaskAction()

    data class Wifi(
        val type: ToggleActionType,
    ) : TaskAction()

    data class MobileData(
        val type: ToggleActionType,
    ) : TaskAction()

    data class Flashlight(
        val type: ToggleActionType,
    ) : TaskAction()

    data class LowPower(
        val type: ToggleActionType,
    ) : TaskAction()

    data class AirplaneMode(
        val type: ToggleActionType,
    ) : TaskAction()

    data class Bluetooth(
        val type: ToggleActionType,
    ) : TaskAction()

    data class RingerMode(
        val type: RingerActionType,
    ) : TaskAction()

    data class SetBrightness(
        val level: Int,
    ) : TaskAction()

    data class SetVolume(
        val level: Int,
    ) : TaskAction()

    object TakeScreenshot : TaskAction()

    object GoHome : TaskAction()

    data class MediaControls(
        val type: MediaActionType,
    ) : TaskAction()

    data class SendNotification(
        val title: String,
        val text: String,
    ) : TaskAction()

    // Advanced Task Actions
    data class SetVariable(
        val name: String = "count",
        val value: String = "0",
        val scope: VariableScope = VariableScope.LOCAL,
    ) : TaskAction()

    data class AddToVariable(
        val name: String = "count",
        val amount: String = "1",
        val scope: VariableScope = VariableScope.LOCAL,
    ) : TaskAction()

    data class MathOperation(
        val targetVar: String = "result",
        val targetScope: VariableScope = VariableScope.LOCAL,
        val leftOperand: String = "0",
        val operator: MathOperator = MathOperator.ADD,
        val rightOperand: String = "1",
    ) : TaskAction()

    data class RepeatStart(
        val countExpression: String = "5",
        val blockId: String =
            java.util.UUID
                .randomUUID()
                .toString(),
    ) : TaskAction()

    data class RepeatEnd(
        val blockId: String = "",
    ) : TaskAction()

    data class LiveProgressNotification(
        val notificationId: String = "progress_1",
        val title: String = "Progress",
        val text: String = "{count}%",
        val currentValue: String = "{count}",
        val maxValue: String = "100",
        val dismissWhenComplete: Boolean = false,
    ) : TaskAction()

    data class RemoveNotification(
        val targetTagOrTitle: String = "progress_1",
        val removeAll: Boolean = false,
    ) : TaskAction()

    data class WaitBlock(
        val durationValue: String = "1",
        val isMilliseconds: Boolean = false,
    ) : TaskAction()

    data class RunShortcut(
        val shortcutId: String = "",
        val shortcutName: String = "",
    ) : TaskAction()

    object StopShortcut : TaskAction()

    data class Vibrate(
        val durationMs: Int = 200,
        val intensity: Int = 180,
    ) : TaskAction()

    data class OpenLink(
        val url: String = "https://",
    ) : TaskAction()

    object LockDevice : TaskAction()

    /** These controls can only open Android settings on supported app versions. */
    internal val requiresManualSettings: Boolean
        get() = this is Wifi || this is MobileData || this is LowPower || this is AirplaneMode

    fun getDisplayName(context: Context): String =
        getRequestedDisplayName(context).let { requested ->
            if (requiresManualSettings) context.getString(R.string.task_action_manual_setting, requested) else requested
        }

    internal fun getRequestedDisplayName(context: Context): String =
        when (this) {
            is OpenApp -> {
                context.getString(R.string.task_action_open_app, appLabel)
            }

            is Wifi -> {
                context.getString(
                    when (type) {
                        ToggleActionType.TOGGLE -> R.string.task_action_toggle_wifi
                        ToggleActionType.TURN_ON -> R.string.task_action_on_wifi
                        ToggleActionType.TURN_OFF -> R.string.task_action_off_wifi
                    },
                )
            }

            is MobileData -> {
                context.getString(
                    when (type) {
                        ToggleActionType.TOGGLE -> R.string.task_action_toggle_mobile
                        ToggleActionType.TURN_ON -> R.string.task_action_on_mobile
                        ToggleActionType.TURN_OFF -> R.string.task_action_off_mobile
                    },
                )
            }

            is Flashlight -> {
                context.getString(
                    when (type) {
                        ToggleActionType.TOGGLE -> R.string.task_action_toggle_flashlight
                        ToggleActionType.TURN_ON -> R.string.task_action_on_flashlight
                        ToggleActionType.TURN_OFF -> R.string.task_action_off_flashlight
                    },
                )
            }

            is LowPower -> {
                context.getString(
                    when (type) {
                        ToggleActionType.TOGGLE -> R.string.task_action_toggle_low_power
                        ToggleActionType.TURN_ON -> R.string.task_action_on_low_power
                        ToggleActionType.TURN_OFF -> R.string.task_action_off_low_power
                    },
                )
            }

            is AirplaneMode -> {
                context.getString(
                    when (type) {
                        ToggleActionType.TOGGLE -> R.string.task_action_toggle_airplane
                        ToggleActionType.TURN_ON -> R.string.task_action_on_airplane
                        ToggleActionType.TURN_OFF -> R.string.task_action_off_airplane
                    },
                )
            }

            is Bluetooth -> {
                context.getString(
                    when (type) {
                        ToggleActionType.TOGGLE -> R.string.task_action_toggle_bluetooth
                        ToggleActionType.TURN_ON -> R.string.task_action_on_bluetooth
                        ToggleActionType.TURN_OFF -> R.string.task_action_off_bluetooth
                    },
                )
            }

            is RingerMode -> {
                context.getString(
                    when (type) {
                        RingerActionType.SET_RING -> R.string.task_action_ringer_ring
                        RingerActionType.SET_VIBRATE -> R.string.task_action_ringer_vibrate
                        RingerActionType.TOGGLE -> R.string.task_action_ringer_toggle
                    },
                )
            }

            is SetBrightness -> {
                context.getString(R.string.task_action_brightness, level)
            }

            is SetVolume -> {
                context.getString(R.string.task_action_volume, level)
            }

            is TakeScreenshot -> {
                context.getString(R.string.action_take_screenshot)
            }

            is GoHome -> {
                context.getString(R.string.action_home)
            }

            is MediaControls -> {
                context.getString(
                    when (type) {
                        MediaActionType.PLAY -> R.string.task_action_play_media
                        MediaActionType.PAUSE -> R.string.task_action_pause_media
                        MediaActionType.TOGGLE_PLAYBACK -> R.string.task_action_toggle_media
                        MediaActionType.SKIP -> R.string.task_action_skip_track
                    },
                )
            }

            is SendNotification -> {
                context.getString(R.string.action_send_notification)
            }

            is SetVariable -> {
                val scopeLabel =
                    context.getString(
                        if (scope == VariableScope.GLOBAL) R.string.task_scope_global_short else R.string.task_scope_local_short,
                    )
                context.getString(R.string.task_action_variable, scopeLabel, name, value)
            }

            is AddToVariable -> {
                val scopeLabel =
                    context.getString(
                        if (scope == VariableScope.GLOBAL) R.string.task_scope_global_short else R.string.task_scope_local_short,
                    )
                context.getString(R.string.task_action_add_to_variable, amount, name, scopeLabel)
            }

            is MathOperation -> {
                context.getString(R.string.task_action_math, targetVar, leftOperand, operator.symbol, rightOperand)
            }

            is RepeatStart -> {
                context.getString(R.string.task_action_repeat_start, countExpression)
            }

            is RepeatEnd -> {
                context.getString(R.string.task_action_repeat_end)
            }

            is LiveProgressNotification -> {
                context.getString(R.string.task_action_live_progress, currentValue, maxValue)
            }

            is RemoveNotification -> {
                if (removeAll) {
                    context.getString(R.string.task_action_remove_all)
                } else {
                    context.getString(R.string.task_action_remove_one, targetTagOrTitle)
                }
            }

            is WaitBlock -> {
                val unit =
                    context.getString(
                        if (isMilliseconds) R.string.task_unit_ms else R.string.task_unit_seconds_short,
                    )
                context.getString(R.string.task_action_wait, durationValue, unit)
            }

            is RunShortcut -> {
                if (shortcutName.isNotBlank()) {
                    context.getString(R.string.task_action_run, shortcutName)
                } else {
                    context.getString(R.string.action_run_shortcut)
                }
            }

            is StopShortcut -> {
                context.getString(R.string.action_stop_shortcut)
            }

            is Vibrate -> {
                context.getString(R.string.task_action_vibrate, durationMs)
            }

            is OpenLink -> {
                if (url.isNotBlank() && url != "https://") {
                    context.getString(R.string.task_action_open, url)
                } else {
                    context.getString(R.string.action_open_link)
                }
            }

            is LockDevice -> {
                context.getString(R.string.action_lock_device)
            }
        }

    fun getIcon(): ImageVector =
        when (this) {
            is OpenApp -> {
                Icons.Default.Apps
            }

            is Wifi -> {
                Icons.Default.Wifi
            }

            is MobileData -> {
                Icons.Default.SignalCellularAlt
            }

            is Flashlight -> {
                Icons.Default.FlashlightOn
            }

            is LowPower -> {
                Icons.Default.BatteryChargingFull
            }

            is AirplaneMode -> {
                Icons.Default.AirplanemodeActive
            }

            is Bluetooth -> {
                Icons.Default.Bluetooth
            }

            is RingerMode -> {
                when (type) {
                    RingerActionType.SET_VIBRATE -> Icons.Default.Vibration
                    else -> Icons.Default.NotificationsActive
                }
            }

            is SetBrightness -> {
                Icons.Default.BrightnessMedium
            }

            is SetVolume -> {
                Icons.Default.VolumeUp
            }

            is TakeScreenshot -> {
                Icons.Default.Screenshot
            }

            is GoHome -> {
                Icons.Default.Home
            }

            is MediaControls -> {
                when (type) {
                    MediaActionType.PLAY -> Icons.Default.PlayArrow
                    MediaActionType.PAUSE -> Icons.Default.Pause
                    MediaActionType.TOGGLE_PLAYBACK -> Icons.Default.PlayCircleOutline
                    MediaActionType.SKIP -> Icons.Default.SkipNext
                }
            }

            is SendNotification -> {
                Icons.Default.NotificationAdd
            }

            is SetVariable -> {
                Icons.Default.DataObject
            }

            is AddToVariable -> {
                Icons.Default.ExposurePlus1
            }

            is MathOperation -> {
                Icons.Default.Calculate
            }

            is RepeatStart -> {
                Icons.Default.Repeat
            }

            is RepeatEnd -> {
                Icons.Default.SubdirectoryArrowRight
            }

            is LiveProgressNotification -> {
                Icons.Default.LinearScale
            }

            is RemoveNotification -> {
                Icons.Default.NotificationsOff
            }

            is WaitBlock -> {
                Icons.Default.HourglassBottom
            }

            is RunShortcut -> {
                Icons.Default.PlayCircleOutline
            }

            is StopShortcut -> {
                Icons.Default.StopCircle
            }

            is Vibrate -> {
                Icons.Default.Vibration
            }

            is OpenLink -> {
                Icons.Default.Language
            }

            is LockDevice -> {
                Icons.Default.Lock
            }
        }
}

data class TaskShortcut(
    val id: String =
        java.util.UUID
            .randomUUID()
            .toString(),
    val name: String,
    val iconName: String = "Bolt",
    val showInBubble: Boolean = true,
    val showInDroidbar: Boolean = false,
    val automationEnabled: Boolean = true,
    val triggers: List<TaskTrigger> = emptyList(),
    val actions: List<TaskAction> = emptyList(),
    val invalidSourceJson: String? = null,
)

/** Copy the action list on a valid edit; a stale, out-of-range editor callback is a no-op. */
internal fun List<TaskAction>.replaceActionAt(
    index: Int,
    replacement: TaskAction,
): List<TaskAction> =
    if (index !in indices) this else toMutableList().apply { this[index] = replacement }
