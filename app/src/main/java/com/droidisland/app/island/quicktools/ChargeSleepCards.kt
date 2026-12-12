package com.droidisland.app.island.quicktools

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.droidisland.app.R
import com.droidisland.app.island.formatClock
import com.droidisland.app.service.NotificationReceiverService
import kotlinx.coroutines.delay

@Composable
private fun OnToolsResume(action: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) action()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickPowerAlertCard() {
    val context = LocalContext.current
    val current by ChargeSleepTools.state.collectAsState()
    var notificationsAllowed by remember { mutableStateOf(ChargeSleepTools.canPostNotifications(context)) }
    var triedEnable by remember { mutableStateOf(false) }
    LaunchedEffect(context) { ChargeSleepTools.loadPreferences(context) }
    OnToolsResume { notificationsAllowed = ChargeSleepTools.canPostNotifications(context) }
    val requestNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsAllowed = granted && ChargeSleepTools.canPostNotifications(context)
        if (notificationsAllowed) ChargeSleepTools.enableChargeAlert(context, true)
    }
    val label = stringResource(R.string.island_charge_alert_title)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Switch(
                    checked = current.chargeAlertEnabled,
                    modifier = Modifier.semantics { contentDescription = label },
                    onCheckedChange = { enabled ->
                        when {
                            !enabled -> {
                                triedEnable = false
                                ChargeSleepTools.enableChargeAlert(context, false)
                            }
                            ChargeSleepTools.canPostNotifications(context) -> {
                                notificationsAllowed = true
                                ChargeSleepTools.enableChargeAlert(context, true)
                            }
                            else -> {
                                triedEnable = true
                                notificationsAllowed = false
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    androidx.core.content.ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.POST_NOTIFICATIONS
                                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                                ) requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                )
            }
            Text(stringResource(R.string.island_charge_alert_description), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                chargeThresholds.forEach { threshold ->
                    FilterChip(
                        selected = current.threshold == threshold,
                        onClick = { ChargeSleepTools.changeThreshold(context, threshold) },
                        label = { Text(stringResource(R.string.island_charge_alert_percent, threshold)) }
                    )
                }
            }
            if ((current.chargeAlertEnabled || triedEnable) && !notificationsAllowed) {
                Text(
                    stringResource(R.string.island_charge_alert_permission),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = {
                    runCatching { context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    ) }
                }) { Text(stringResource(R.string.island_charge_alert_settings)) }
            }
            if (current.chargeAlertEnabled && !current.serviceRunning) {
                Text(stringResource(R.string.island_power_keep_running), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickSleepTimerCard() {
    val context = LocalContext.current
    val current by ChargeSleepTools.state.collectAsState()
    fun hasMediaAccess() = context.getSystemService(NotificationManager::class.java)
        ?.isNotificationListenerAccessGranted(ComponentName(context, NotificationReceiverService::class.java)) == true
    var mediaAllowed by remember { mutableStateOf(hasMediaAccess()) }
    OnToolsResume { mediaAllowed = hasMediaAccess() }
    var elapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(current.remainingDeadline) {
        elapsed = SystemClock.elapsedRealtime()
        while (current.remainingDeadline?.let { it > elapsed } == true) {
            delay(1000)
            elapsed = SystemClock.elapsedRealtime()
        }
    }
    val remaining = current.remainingDeadline?.let { (it - elapsed).coerceAtLeast(0L) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.island_sleep_timer_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.island_sleep_timer_description), style = MaterialTheme.typography.bodyMedium)
            if (remaining != null) {
                Text(
                    stringResource(R.string.island_sleep_timer_remaining, formatClock(remaining + 999)),
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = ChargeSleepTools::cancelSleep) {
                    Text(stringResource(R.string.island_clock_stop))
                }
            } else {
                val result = when (current.sleepResult) {
                    SleepResult.PAUSE_REQUESTED -> R.string.island_sleep_timer_paused
                    SleepResult.NO_MEDIA -> R.string.island_sleep_timer_no_media
                    SleepResult.UNAVAILABLE -> R.string.island_sleep_timer_access
                    null -> null
                }
                result?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                sleepPresets.forEach { duration ->
                    TextButton(
                        enabled = current.serviceRunning && mediaAllowed,
                        onClick = { ChargeSleepTools.startSleep(duration) }
                    ) {
                        Text(stringResource(R.string.island_clock_duration_minutes, duration))
                    }
                }
            }
            if (!current.serviceRunning) {
                Text(stringResource(R.string.island_power_keep_running), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (!mediaAllowed && current.sleepResult != SleepResult.UNAVAILABLE) {
                Text(stringResource(R.string.island_sleep_timer_access), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
