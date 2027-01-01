package com.droidisland.app.ui.main

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.droidisland.app.R
import com.droidisland.app.island.charging.batteryPercentage
import com.droidisland.app.island.clock.ClockDigitFlow
import com.droidisland.app.island.clock.IslandClockTools
import com.droidisland.app.island.clock.interactiveElapsed
import com.droidisland.app.island.formatClock
import com.droidisland.app.island.quicktools.time.PomodoroTool
import com.droidisland.app.island.quicktools.time.rememberPomodoroSession
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.theme.HarmonyEmerald
import com.droidisland.app.theme.HarmonyRed

private val GlassLight = Color.White
private val GlassShade = Color(0xFFEDEDED)
private val GlassEdge = Color(0xFFD4D4D4)
private val EmeraldChip = Color(0xFFCFF8E6)
private val RedChip = Color(0xFFFFE0E3)

@Composable
internal fun HarmonyHeader() {
    Row(
        Modifier.fillMaxWidth().background(Color.White).statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(Color(0xFF111111)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(29.dp, 15.dp).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(14.dp, 2.dp).background(Color.White, CircleShape))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.harmony_brand), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.harmony_tagline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (LocalContext.current.packageName.endsWith(".debug")) {
            Text("TEST", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun HarmonyHome(
    settings: IslandSettings,
    permissionsPending: Boolean,
    listState: LazyListState,
    onToggle: (Boolean) -> Unit,
    onIsland: () -> Unit,
    onClocks: () -> Unit,
    onPomodoro: () -> Unit,
    onBattery: () -> Unit,
    onTools: () -> Unit,
    onAppearance: () -> Unit,
    onDonate: () -> Unit,
) {
    val stopwatch by IslandClockTools.stopwatch.collectAsState()
    val timer by IslandClockTools.countdown.collectAsState()
    val focusConfig by PomodoroTool.config.collectAsState()
    val pomodoro = rememberPomodoroSession()
    val now = interactiveElapsed(stopwatch.startedAt != null || timer.deadline != null, until = timer.deadline.takeIf { stopwatch.startedAt == null })
    val battery = rememberBatteryLevel()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFE8E8E8), Color.White, GlassShade))),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { HarmonyIslandCard(settings, permissionsPending, onToggle, onIsland) }
        item {
            OutlinedButton(onClick = onDonate, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.FavoriteBorder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.about_support_button))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.quick_tools_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onTools) { Text(stringResource(R.string.harmony_all_tools)) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HarmonyMetric(Modifier.weight(1f), R.string.harmony_chrono, Icons.Default.Timer, formatClock(stopwatch.elapsedMs(now)), R.string.harmony_elapsed, Color.Black, GlassShade, onClocks)
                val remaining = if (timer.active) timer.remainingAt(now) + 999 else timer.lastDurationMs
                HarmonyMetric(Modifier.weight(1f), R.string.harmony_timer, Icons.Default.HourglassBottom, formatClock(remaining), R.string.harmony_countdown, HarmonyRed, RedChip, onClocks)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HarmonyMetric(Modifier.weight(1f), R.string.pomodoro_title, Icons.Default.Timer, formatClock(pomodoro?.remainingMs ?: focusConfig.focusMinutes * 60_000L), R.string.harmony_focus, Color.Black, GlassShade, onPomodoro)
                HarmonyMetric(Modifier.weight(1f), R.string.island_charge_tracking, Icons.Default.BatteryChargingFull, battery?.let { "$it %" } ?: "—", R.string.harmony_battery, HarmonyEmerald, EmeraldChip, onBattery, battery)
            }
        }
        item {
            GlassPanel(Modifier.fillMaxWidth().clickable(onClick = onAppearance)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HarmonyIcon(Icons.Default.Tune, Color.Black, GlassShade)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.harmony_customize), fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.harmony_customize_detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun HarmonyIslandCard(settings: IslandSettings, permissionsPending: Boolean, onToggle: (Boolean) -> Unit, onIsland: () -> Unit) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.harmony_island_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val status = when {
                        !settings.isEnabled -> R.string.harmony_inactive
                        permissionsPending -> R.string.harmony_permissions
                        else -> R.string.harmony_active
                    }
                    val tint = if (settings.isEnabled && !permissionsPending) HarmonyEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(8.dp).background(tint, CircleShape))
                        Text(stringResource(status), color = tint, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Switch(
                    checked = settings.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(checkedTrackColor = HarmonyEmerald, checkedThumbColor = Color.White),
                )
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFD0D0D0), Color.White, Color(0xFFCDCDCD))))
                    .clickable(onClick = onIsland).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(stringResource(R.string.harmony_preview), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f, fill = false).clip(CircleShape).background(Color(0xFF101010)).padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.MusicNote, null, tint = Color.White, modifier = Modifier.size(24.dp))
                        Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(24.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(8, 15, 23, 11, 17).forEach { size -> Box(Modifier.size(3.dp, size.dp).background(Color.White, CircleShape)) }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Row(Modifier.clip(CircleShape).background(Color.Black).padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.HourglassBottom, null, tint = Color(0xFFFF4854), modifier = Modifier.size(20.dp))
                        Text("04:32", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
                Text(stringResource(R.string.harmony_preview_note), style = MaterialTheme.typography.labelMedium, color = Color(0xFF333333))
                Text(settings.designLanguage.displayName, style = MaterialTheme.typography.labelMedium, color = Color(0xFF333333))
            }
        }
    }
}

@Composable
private fun GlassPanel(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(modifier = modifier, shape = RoundedCornerShape(24.dp), color = Color.Transparent, border = androidx.compose.foundation.BorderStroke(1.dp, GlassEdge)) {
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(GlassLight, GlassShade))), content = { content() })
    }
}

@Composable
private fun HarmonyIcon(icon: ImageVector, tint: Color, chip: Color) {
    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(chip), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun HarmonyMetric(modifier: Modifier, title: Int, icon: ImageVector, value: String, subtitle: Int, tint: Color, chip: Color, onClick: () -> Unit, battery: Int? = null) {
    GlassPanel(modifier.clickable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HarmonyIcon(icon, tint, chip)
                Text(stringResource(title), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
            if (value.length <= 6 && battery == null) {
                ClockDigitFlow(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.Black)
            } else {
                Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (battery != null) {
                LinearProgressIndicator(progress = { battery / 100f }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape), color = HarmonyEmerald, trackColor = EmeraldChip)
            }
            Text(stringResource(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun rememberBatteryLevel(): Int? {
    val context = LocalContext.current.applicationContext
    return produceState<Int?>(null, context) {
        fun read(intent: Intent?) {
            value = batteryPercentage(intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1, intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_BATTERY_CHANGED) read(intent)
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val registration = runCatching { ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED) }
        read(registration.getOrNull())
        awaitDispose { if (registration.isSuccess) context.unregisterReceiver(receiver) }
    }.value
}

@Composable
internal fun HarmonyBottomNav(onHome: () -> Unit, onIsland: () -> Unit, onTools: () -> Unit, onSettings: () -> Unit, homeSelected: Boolean, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxWidth().padding(horizontal = 18.dp), shape = RoundedCornerShape(23.dp), color = GlassShade, border = androidx.compose.foundation.BorderStroke(1.dp, GlassEdge)) {
        Row(Modifier.selectableGroup().padding(5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            HarmonyNavItem(Modifier.weight(1f), R.string.harmony_home, Icons.Default.Home, homeSelected, onHome)
            HarmonyNavItem(Modifier.weight(1f), R.string.harmony_island, Icons.Default.Widgets, false, onIsland)
            HarmonyNavItem(Modifier.weight(1f), R.string.harmony_tools, Icons.Default.Apps, false, onTools)
            HarmonyNavItem(Modifier.weight(1f), R.string.harmony_settings, Icons.Default.Settings, !homeSelected, onSettings)
        }
    }
}

@Composable
private fun HarmonyNavItem(modifier: Modifier, label: Int, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val ink = if (selected) Color.White else Color(0xFF505050)
    Column(
        modifier.clip(RoundedCornerShape(17.dp)).background(if (selected) Color(0xFF111111) else Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = onClick).heightIn(min = 54.dp).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(22.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
