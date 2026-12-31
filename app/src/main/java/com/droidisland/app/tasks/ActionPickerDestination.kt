package com.droidisland.app.tasks

internal sealed interface ActionPickerDestination {
    data object Catalog : ActionPickerDestination

    data object OpenApp : ActionPickerDestination

    sealed interface Options : ActionPickerDestination

    data class Toggle(val family: ToggleActionFamily) : Options

    data object Ringer : Options

    data object Media : Options
}

internal enum class ToggleActionFamily(val title: String) {
    WIFI("Wi-Fi Action"),
    MOBILE_DATA("Mobile Data Action"),
    FLASHLIGHT("Flashlight Action"),
    LOW_POWER("Low Power Mode Action"),
    AIRPLANE_MODE("Aeroplane Mode Action"),
    BLUETOOTH("Bluetooth Action"),
    ;

    fun create(operation: ToggleActionType): TaskAction =
        when (this) {
            WIFI -> TaskAction.Wifi(operation)
            MOBILE_DATA -> TaskAction.MobileData(operation)
            FLASHLIGHT -> TaskAction.Flashlight(operation)
            LOW_POWER -> TaskAction.LowPower(operation)
            AIRPLANE_MODE -> TaskAction.AirplaneMode(operation)
            BLUETOOTH -> TaskAction.Bluetooth(operation)
        }
}

internal data class ActionPickerOption(val action: TaskAction, val label: String? = null)

internal fun ActionPickerDestination.Options.options(): List<ActionPickerOption> =
    when (this) {
        is ActionPickerDestination.Toggle -> ToggleActionType.entries.map { ActionPickerOption(family.create(it)) }
        ActionPickerDestination.Ringer ->
            listOf(
                ActionPickerOption(TaskAction.RingerMode(RingerActionType.SET_RING), "Set Ring Mode"),
                ActionPickerOption(TaskAction.RingerMode(RingerActionType.SET_VIBRATE), "Set Vibrate Mode"),
                ActionPickerOption(TaskAction.RingerMode(RingerActionType.TOGGLE), "Toggle Ring / Vibrate"),
            )

        ActionPickerDestination.Media ->
            listOf(
                ActionPickerOption(TaskAction.MediaControls(MediaActionType.PLAY), "Play"),
                ActionPickerOption(TaskAction.MediaControls(MediaActionType.PAUSE), "Pause"),
                ActionPickerOption(TaskAction.MediaControls(MediaActionType.TOGGLE_PLAYBACK), "Toggle Playback"),
                ActionPickerOption(TaskAction.MediaControls(MediaActionType.SKIP), "Skip Next"),
            )
    }

internal fun matchesActionCatalogSearch(query: String, title: String, subtitle: String, category: String): Boolean {
    val trimmed = query.trim()
    return trimmed.isEmpty() || listOf(title, subtitle, category).any { it.contains(trimmed, ignoreCase = true) }
}
