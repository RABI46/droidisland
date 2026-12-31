package com.droidisland.app.island.alerts

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.island.islandSurface
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.permissions.PermissionHelper
import com.droidisland.app.theme.CleanSwitch

/** Reserve exactly this amount below compact activities, no competing touch target. */
internal const val SYSTEM_ALERT_EXTRA_DP = 50

private fun SystemAlertKind.icon(): ImageVector =
    when (this) {
        SystemAlertKind.BLUETOOTH -> Icons.Default.Bluetooth
        SystemAlertKind.HEADSET -> Icons.Default.Headset
        SystemAlertKind.RINGER -> Icons.Default.NotificationsActive
        SystemAlertKind.VOLUME -> Icons.Default.VolumeUp
        SystemAlertKind.AIRPLANE -> Icons.Default.AirplanemodeActive
        SystemAlertKind.WIFI -> Icons.Default.Wifi
        SystemAlertKind.VPN -> Icons.Default.VpnKey
        SystemAlertKind.HOTSPOT -> Icons.Default.WifiTethering
        SystemAlertKind.POWER_SAVE -> Icons.Default.BatterySaver
        SystemAlertKind.LOW_BATTERY -> Icons.Default.BatteryAlert
        SystemAlertKind.USB -> Icons.Default.Usb
        SystemAlertKind.ROTATION -> Icons.Default.ScreenRotation
        SystemAlertKind.DND -> Icons.Default.DoNotDisturbOn
        SystemAlertKind.BRIGHTNESS, SystemAlertKind.ADAPTIVE_BRIGHTNESS -> Icons.Default.Brightness6
    }

@Composable
private fun SystemAlert.detail(discreet: Boolean): String {
    val statusText =
        if (status == SystemAlertStatus.LEVEL) {
            percent?.let { stringResource(R.string.sa_percent, it) }.orEmpty()
        } else {
            stringResource(
                when (status) {
                    SystemAlertStatus.ON -> R.string.sa_on
                    SystemAlertStatus.OFF -> R.string.sa_off
                    SystemAlertStatus.CONNECTED -> R.string.sa_connected
                    SystemAlertStatus.DISCONNECTED -> R.string.sa_disconnected
                    SystemAlertStatus.SOUND -> R.string.sa_sound
                    SystemAlertStatus.VIBRATE -> R.string.sa_vibrate
                    SystemAlertStatus.SILENT -> R.string.sa_silent
                    SystemAlertStatus.LEVEL -> R.string.sa_level
                },
            )
        }
    val stream = streamName?.let { stringResource(it) }
    val batteryText = battery?.takeIf { !discreet }?.let { stringResource(R.string.sa_device_battery, it) }
    return listOfNotNull(stream, statusText.takeIf { it.isNotBlank() }, deviceName?.takeIf { !discreet }, batteryText)
        .joinToString(" · ")
}

@Composable
internal fun SystemAlertCapsule(
    alert: SystemAlert,
    settings: IslandSettings,
    discreet: Boolean,
    modifier: Modifier = Modifier,
) {
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(alert.kind, alert.status) {
        alpha.snapTo(0.55f)
        alpha.animateTo(1f, tween(160))
    }
    val accent =
        if (alert.kind == SystemAlertKind.LOW_BATTERY) {
            Color(0xFFFFB4AB)
        } else {
            Color(0xFF8FDFC9)
        }
    val title =
        if (alert.preview) {
            stringResource(R.string.sa_preview_title, stringResource(alert.kind.label))
        } else {
            stringResource(alert.kind.label)
        }
    Row(
        modifier =
            modifier
                .widthIn(max = 228.dp)
                .height(42.dp)
                .graphicsLayer { this.alpha = alpha.value }
                .islandSurface(settings, RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(alert.kind.icon(), contentDescription = null, modifier = Modifier.size(19.dp), tint = accent)
        Column(Modifier.widthIn(max = 182.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                alert.detail(discreet),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SystemAlertsSettingsCard(
    settings: IslandSettings,
    onSettingsChange: ((IslandSettings) -> IslandSettings) -> Unit,
) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(PermissionHelper.isBluetoothConnectGranted(context)) }
    val grantLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed -> granted = allowed }
    val prefStates =
        remember {
            mutableStateMapOf<SystemAlertKind, Boolean>().apply {
                SystemAlertKind.entries.forEach { put(it, SystemAlertPreferences.enabled(context, it)) }
            }
        }
    var duration by remember { mutableIntStateOf(SystemAlertPreferences.durationSeconds(context)) }
    val activeAlert by SystemAlertCenter.active.collectAsState()

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.sa_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.sa_hint), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.sa_duration), style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(2, 4, 6, 10).forEach { seconds ->
                    FilterChip(selected = duration == seconds, onClick = {
                        duration = seconds
                        SystemAlertPreferences.setDuration(context, seconds)
                    }, label = { Text(stringResource(R.string.sa_seconds, seconds)) })
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !granted) {
                Text(stringResource(R.string.sa_bluetooth_permission), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { grantLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) }) {
                    Text(stringResource(R.string.sa_grant_bluetooth))
                }
            }
            activeAlert?.takeIf { it.preview }?.let {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    SystemAlertCapsule(it, settings, discreet = true)
                }
            }
            HorizontalDivider()
            SystemAlertKind.entries.forEach { kind ->
                val isEnabled =
                    when (kind) {
                        SystemAlertKind.BLUETOOTH -> settings.showBluetooth
                        SystemAlertKind.RINGER -> settings.showRingerMode
                        SystemAlertKind.AIRPLANE -> settings.showAirplaneMode
                        else -> prefStates[kind] ?: true
                    }
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(kind.label), style = MaterialTheme.typography.bodyMedium) },
                    leadingContent = { Icon(kind.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = { SystemAlertCenter.preview(kind, duration) }) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = stringResource(R.string.sa_preview_title, stringResource(kind.label)),
                                )
                            }
                            CleanSwitch(checked = isEnabled, onCheckedChange = { enabled ->
                                when (kind) {
                                    SystemAlertKind.BLUETOOTH -> {
                                        onSettingsChange { it.copy(showBluetooth = enabled) }
                                    }

                                    SystemAlertKind.RINGER -> {
                                        onSettingsChange { it.copy(showRingerMode = enabled) }
                                    }

                                    SystemAlertKind.AIRPLANE -> {
                                        onSettingsChange { it.copy(showAirplaneMode = enabled) }
                                    }

                                    else -> {
                                        prefStates[kind] = enabled
                                        SystemAlertPreferences.setEnabled(context, kind, enabled)
                                    }
                                }
                                if (!enabled) SystemAlertCenter.clearKind(kind)
                            })
                        }
                    },
                )
            }
        }
    }
}
