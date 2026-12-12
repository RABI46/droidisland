package com.droidisland.app.tasks

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.droidisland.app.R
import com.droidisland.app.ui.main.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun SimulationDialog(actions: List<TaskAction>, triggers: List<TaskTrigger>, onClose: () -> Unit) {
    val context = LocalContext.current
    val repo = remember(context) { TasksRepository.getInstance(context) }
    val shortcuts by repo.shortcuts.collectAsState()
    var selected by remember(triggers) { mutableStateOf(triggers.firstOrNull()) }
    var menu by remember { mutableStateOf(false) }
    val battery = (selected as? TaskTrigger.DeviceEvent)?.takeIf { it.eventType.requiresBatteryThreshold }
    val threshold = battery?.batteryThreshold ?: 20
    val ascending = battery?.eventType == DeviceEventType.BATTERY_ABOVE_LEVEL
    var before by remember(battery) { mutableIntStateOf((threshold + if (ascending) -1 else 1).coerceIn(0, 100)) }
    var after by remember(battery) { mutableIntStateOf(when (battery?.eventType) {
        DeviceEventType.BATTERY_BELOW_LEVEL -> threshold - 1
        DeviceEventType.BATTERY_ABOVE_LEVEL -> threshold + 1
        else -> threshold
    }.coerceIn(0, 100)) }
    val matches = battery?.matchesBatteryTransition(before, after) ?: true
    val trace by produceState<TaskExecutor.Simulation?>(null, actions, shortcuts) {
        value = withContext(Dispatchers.Default) { TaskExecutor.simulate(actions, shortcuts, repo.getAllGlobalVariables()) }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.simulate_title)) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.simulate_description))
                Box {
                    OutlinedButton(onClick = { menu = true }) {
                        Text(selected?.getDisplayName(context) ?: stringResource(R.string.simulate_manual))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        (listOf<TaskTrigger?>(null) + triggers).forEach { trigger ->
                            DropdownMenuItem(text = { Text(trigger?.getDisplayName(context) ?: stringResource(R.string.simulate_manual)) },
                                onClick = { selected = trigger; menu = false })
                        }
                    }
                }
                if (battery != null) {
                    Text(stringResource(R.string.simulate_before, before))
                    Slider(value = before.toFloat(), onValueChange = { before = it.roundToInt() }, valueRange = 0f..100f)
                    Text(stringResource(R.string.simulate_after, after))
                    Slider(value = after.toFloat(), onValueChange = { after = it.roundToInt() }, valueRange = 0f..100f)
                }
                if (!matches) {
                    Text(stringResource(R.string.simulate_no_match))
                } else {
                    trace?.actions?.forEachIndexed { index, action ->
                        Text("${index + 1}. ${action.getDisplayName(context)}", style = MaterialTheme.typography.titleSmall)
                        action.simulationNote(context)?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
                    }
                    if (trace?.truncated == true) Text(stringResource(R.string.simulate_limit))
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(android.R.string.ok)) } },
    )
}

private fun TaskAction.simulationNote(context: Context): Int? = when (this) {
    is TaskAction.SetBrightness -> R.string.simulate_write_settings.takeUnless { Settings.System.canWrite(context) }
    TaskAction.TakeScreenshot, TaskAction.LockDevice ->
        R.string.simulate_accessibility.takeUnless { PermissionHelper.isAccessibilityGranted(context) }
    is TaskAction.SendNotification, is TaskAction.LiveProgressNotification -> {
        val channel = if (this is TaskAction.SendNotification) "droidtools_tasks_notifications" else "droidtools_tasks_live_progress"
        val blocked = context.getSystemService(NotificationManager::class.java)?.getNotificationChannel(channel)
            ?.importance == NotificationManager.IMPORTANCE_NONE
        R.string.simulate_notifications.takeIf { blocked || !NotificationManagerCompat.from(context).areNotificationsEnabled() }
    }
    is TaskAction.RemoveNotification -> R.string.simulate_listener.takeUnless { PermissionHelper.isNotificationListenerGranted(context) }
    is TaskAction.Bluetooth -> if (Build.VERSION.SDK_INT >= 31 &&
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
        R.string.simulate_bluetooth else R.string.simulate_panel.takeIf { Build.VERSION.SDK_INT >= 33 }
    is TaskAction.Wifi, is TaskAction.MobileData, is TaskAction.LowPower, is TaskAction.AirplaneMode -> R.string.simulate_panel
    is TaskAction.OpenApp -> R.string.simulate_app_missing.takeIf { context.packageManager.getLaunchIntentForPackage(packageName) == null }
    else -> null
}
