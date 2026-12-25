package com.droidisland.app.tools

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.droidbar.BarAppInfo
import com.droidisland.app.R
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.droidbar.MostUsedAppsHelper
import com.droidisland.app.service.BatteryUtils
import com.droidisland.app.service.IslandOverlayService
import com.droidisland.app.ui.main.AppPickerDialog
import com.droidisland.app.ui.main.CookieIconBox
import com.droidisland.app.ui.main.GroupPosition
import com.droidisland.app.ui.main.PermissionHelper
import com.droidisland.app.ui.main.ProgressiveTopBlurBox
import com.droidisland.app.ui.main.SectionHeader
import com.droidisland.app.ui.main.SettingsCardItem
import com.droidisland.app.ui.main.SliderSettingItem
import com.droidisland.app.ui.main.getGroupedShape
import com.droidisland.app.ui.main.getHorizontalSegmentShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private val LIGHTING_PRESET_COLORS = listOf(
    0xFF64D2FFL, // Electric Cyan
    0xFFBF5AF2L, // Neon Violet
    0xFFFF375FL, // Cyber Rose
    0xFF30D158L, // Matrix Emerald
    0xFFFF9F0AL, // Solar Amber
    0xFFFFD60AL, // Laser Gold
    0xFF0A84FFL, // Cobalt Blue
    0xFFFF453AL, // Crimson Red
    0xFF5E5CE6L, // Indigo Pulse
    0xFFFFFFFFL  // Pure White
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatteryAndPowerSavingPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val toolsManager = remember { SystemToolsManager.getInstance(context) }
    val batteryConfig by toolsManager.batteryPowerConfig.collectAsState()

    BackHandler(onBack = onBack)

    var batteryInfo by remember { mutableStateOf(BatteryUtils.getDetailedBatteryInfo(context)) }
    LaunchedEffect(Unit) {
        while (isActive) {
            batteryInfo = withContext(Dispatchers.IO) {
                BatteryUtils.getDetailedBatteryInfo(context)
            }
            delay(2000L)
        }
    }

    val tempFahrenheit = remember(batteryInfo.temperatureC) {
        batteryInfo.temperatureC?.let { (((it * 9.0 / 5.0) + 32.0) * 10.0).roundToInt() / 10.0 }
    }

    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 6
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.nav_battery_power),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        ProgressiveTopBlurBox(
            isScrolled = isScrolled,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Minimalist Battery Info Grouped List
                item {
                    SectionHeader(stringResource(R.string.section_battery_status))
                }

                item {
                    val voltageStr = batteryInfo.voltageVolts?.let { String.format(Locale.US, "%.2f V", it) } ?: "—"
                    val currentStr = batteryInfo.currentMa?.let { "${it} mA" } ?: "—"
                    val wattageSuffix = batteryInfo.wattage?.let { String.format(Locale.US, " • %.1f W", it) } ?: ""
                    val capValue = when {
                        batteryInfo.chargeCounterMah != null && batteryInfo.designCapacityMah != null ->
                            "${batteryInfo.chargeCounterMah} / ${batteryInfo.designCapacityMah} mAh"
                        batteryInfo.designCapacityMah != null -> "${batteryInfo.designCapacityMah} mAh"
                        batteryInfo.chargeCounterMah != null -> "${batteryInfo.chargeCounterMah} mAh"
                        batteryInfo.cycleCount != null -> pluralStringResource(R.plurals.battery_cycles, batteryInfo.cycleCount!!, batteryInfo.cycleCount!!)
                        else -> batteryInfo.technology
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        SettingsCardItem(
                            position = GroupPosition.TOP,
                            isActive = batteryInfo.isCharging
                        ) {
                            MinimalistBatteryInfoRow(
                                label = stringResource(R.string.battery_level_state),
                                subtitle = stringResource(R.string.battery_status_source, stringResource(batteryInfo.statusRes), stringResource(batteryInfo.pluggedRes)) + wattageSuffix,
                                value = "${batteryInfo.levelPercent}%",
                                icon = if (batteryInfo.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryFull,
                                isHighlighted = batteryInfo.isCharging
                            )
                        }

                        SettingsCardItem(position = GroupPosition.MIDDLE) {
                            MinimalistBatteryInfoRow(
                                label = stringResource(R.string.battery_temperature),
                                value = batteryInfo.temperatureC?.let { String.format(Locale.US, "%.1f°C  •  %.1f°F", it, tempFahrenheit) } ?: "—",
                                icon = Icons.Default.Thermostat
                            )
                        }

                        SettingsCardItem(position = GroupPosition.MIDDLE) {
                            MinimalistBatteryInfoRow(
                                label = stringResource(R.string.battery_voltage_current),
                                value = "$voltageStr  •  $currentStr",
                                icon = Icons.Default.ElectricalServices
                            )
                        }

                        SettingsCardItem(position = GroupPosition.MIDDLE) {
                            MinimalistBatteryInfoRow(
                                label = stringResource(R.string.battery_health_chemistry),
                                value = stringResource(R.string.battery_health_technology, stringResource(batteryInfo.healthRes), batteryInfo.technology),
                                icon = Icons.Default.Favorite
                            )
                        }

                        SettingsCardItem(position = GroupPosition.BOTTOM) {
                            MinimalistBatteryInfoRow(
                                label = if (batteryInfo.cycleCount != null && batteryInfo.chargeCounterMah == null && batteryInfo.designCapacityMah == null) stringResource(R.string.battery_charge_cycles) else stringResource(R.string.battery_capacity),
                                subtitle = if (batteryInfo.cycleCount != null && (batteryInfo.chargeCounterMah != null || batteryInfo.designCapacityMah != null)) pluralStringResource(R.plurals.battery_cycles, batteryInfo.cycleCount!!, batteryInfo.cycleCount!!) else null,
                                value = capValue,
                                icon = Icons.Default.BatteryStd
                            )
                        }
                    }
                }

                // 1B. Charge Limit Alert
                item {
                    SectionHeader(stringResource(R.string.section_charge_limit))
                }

                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        SettingsCardItem(
                            position = if (batteryConfig.chargeLimitAlertEnabled) GroupPosition.TOP else GroupPosition.SINGLE,
                            isActive = batteryConfig.chargeLimitAlertEnabled
                        ) {
                            NoSubtitleToggleRow(
                                title = stringResource(R.string.battery_charge_limit_alert),
                                icon = Icons.Default.NotificationsActive,
                                checked = batteryConfig.chargeLimitAlertEnabled,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    toolsManager.updateBatteryPowerConfig { it.copy(chargeLimitAlertEnabled = enabled) }
                                    if (enabled) IslandOverlayService.start(context)
                                }
                            )
                        }

                        if (batteryConfig.chargeLimitAlertEnabled) {
                            SettingsCardItem(position = GroupPosition.MIDDLE) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    SliderSettingItem(
                                        label = stringResource(R.string.battery_target_level),
                                        value = batteryConfig.chargeLimitPercent.toFloat(),
                                        unit = "%",
                                        valueRange = 50f..100f,
                                        onValueChange = { v ->
                                            toolsManager.updateBatteryPowerConfig {
                                                it.copy(chargeLimitPercent = v.roundToInt().coerceIn(50, 100))
                                            }
                                        }
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val presets = listOf(80, 85, 90, 100)
                                        presets.forEachIndexed { idx, pct ->
                                            val isSelected = batteryConfig.chargeLimitPercent == pct
                                            val segShape = getHorizontalSegmentShape(idx, presets.size, isSelected)
                                            Surface(
                                                shape = segShape,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(36.dp)
                                                    .clip(segShape)
                                                    .clickable {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        toolsManager.updateBatteryPowerConfig { it.copy(chargeLimitPercent = pct) }
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "$pct%",
                                                        fontSize = 12.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            SettingsCardItem(
                                position = GroupPosition.BOTTOM,
                                isActive = batteryConfig.chargeLimitSoundEnabled
                            ) {
                                NoSubtitleToggleRow(
                                    title = stringResource(R.string.battery_play_chime),
                                    icon = Icons.Default.VolumeUp,
                                    checked = batteryConfig.chargeLimitSoundEnabled,
                                    onCheckedChange = { enabled ->
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        toolsManager.updateBatteryPowerConfig { it.copy(chargeLimitSoundEnabled = enabled) }
                                    }
                                )
                            }
                        }
                    }
                }

                // 2. Power Saving Controls (No descriptions per user request)
                item {
                    SectionHeader(stringResource(R.string.section_power_saving))
                }

                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Low Power Mode Toggle
                        SettingsCardItem(
                            position = GroupPosition.TOP,
                            isActive = batteryConfig.lowPowerModeEnabled
                        ) {
                            NoSubtitleToggleRow(
                                title = stringResource(R.string.battery_low_power),
                                icon = Icons.Default.BatterySaver,
                                checked = batteryConfig.lowPowerModeEnabled,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    toolsManager.updateBatteryPowerConfig { it.copy(lowPowerModeEnabled = enabled) }
                                }
                            )
                        }

                        // Automatic Low Power Mode Toggle + Threshold Slider
                        SettingsCardItem(
                            position = GroupPosition.MIDDLE,
                            isActive = batteryConfig.autoLowPowerEnabled
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                NoSubtitleToggleRow(
                                    title = stringResource(R.string.battery_auto_low_power),
                                    icon = Icons.Default.AutoMode,
                                    checked = batteryConfig.autoLowPowerEnabled,
                                    onCheckedChange = { enabled ->
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        toolsManager.updateBatteryPowerConfig { it.copy(autoLowPowerEnabled = enabled) }
                                    }
                                )
                                SliderSettingItem(
                                    label = stringResource(R.string.battery_auto_low_threshold),
                                    value = batteryConfig.autoLowPowerThreshold.toFloat(),
                                    unit = "%",
                                    valueRange = 5f..50f,
                                    onValueChange = { v ->
                                        toolsManager.updateBatteryPowerConfig {
                                            it.copy(autoLowPowerThreshold = v.roundToInt().coerceIn(5, 50))
                                        }
                                    }
                                )
                            }
                        }

                        // Automatic Brightness Reduction Toggle + Threshold Slider + Reduction Level Slider
                        SettingsCardItem(
                            position = GroupPosition.BOTTOM,
                            isActive = batteryConfig.brightnessReductionEnabled
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                NoSubtitleToggleRow(
                                    title = stringResource(R.string.battery_auto_brightness),
                                    icon = Icons.Default.BrightnessLow,
                                    checked = batteryConfig.brightnessReductionEnabled,
                                    onCheckedChange = { enabled ->
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        if (enabled && !toolsManager.canWriteSystemSettings() && !toolsManager.hasPrivilegedAccess()) {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(
                                                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                                            Uri.parse("package:${context.packageName}")
                                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                                    )
                                                }
                                            }
                                        } else {
                                            toolsManager.updateBatteryPowerConfig { it.copy(brightnessReductionEnabled = enabled) }
                                        }
                                    }
                                )
                                SliderSettingItem(
                                    label = stringResource(R.string.battery_percent_threshold),
                                    value = batteryConfig.brightnessReductionThreshold.toFloat(),
                                    unit = "%",
                                    valueRange = 5f..50f,
                                    onValueChange = { v ->
                                        toolsManager.updateBatteryPowerConfig {
                                            it.copy(brightnessReductionThreshold = v.roundToInt().coerceIn(5, 50))
                                        }
                                    }
                                )
                                SliderSettingItem(
                                    label = stringResource(R.string.battery_brightness_reduction),
                                    value = batteryConfig.brightnessReductionPercent.toFloat(),
                                    unit = "%",
                                    valueRange = 5f..60f,
                                    onValueChange = { v ->
                                        toolsManager.updateBatteryPowerConfig {
                                            it.copy(brightnessReductionPercent = v.roundToInt().coerceIn(5, 60))
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // 3. 1-Pixel Black Grid Overlay Section
                item {
                    SectionHeader(stringResource(R.string.section_oled_dimming))
                }

                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        SettingsCardItem(
                            position = if (batteryConfig.pixelGridOverlayEnabled) GroupPosition.TOP else GroupPosition.SINGLE,
                            isActive = batteryConfig.pixelGridOverlayEnabled
                        ) {
                            NoSubtitleToggleRow(
                                title = stringResource(R.string.battery_grid_overlay),
                                icon = Icons.Default.GridOn,
                                checked = batteryConfig.pixelGridOverlayEnabled,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    if (enabled && !PermissionHelper.isOverlayGranted(context)) {
                                        runCatching {
                                            context.startActivity(
                                                Intent(
                                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                    Uri.parse("package:${context.packageName}")
                                                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                            )
                                        }
                                    } else {
                                        toolsManager.updateBatteryPowerConfig { it.copy(pixelGridOverlayEnabled = enabled) }
                                        IslandOverlayService.start(context)
                                    }
                                }
                            )
                        }

                        if (batteryConfig.pixelGridOverlayEnabled) {
                            SettingsCardItem(position = GroupPosition.BOTTOM) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.battery_grid_pattern),
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    val modes = listOf(
                                        3 to stringResource(R.string.battery_grid_sparse),
                                        2 to stringResource(R.string.battery_grid_standard),
                                        4 to stringResource(R.string.battery_grid_dense)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        modes.forEachIndexed { idx, (modeVal, label) ->
                                            val isSelected = batteryConfig.pixelGridSpacing == modeVal
                                            val segShape = getHorizontalSegmentShape(idx, modes.size, isSelected)
                                            Surface(
                                                shape = segShape,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(40.dp)
                                                    .clip(segShape)
                                                    .clickable {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        toolsManager.updateBatteryPowerConfig {
                                                            it.copy(pixelGridSpacing = modeVal)
                                                        }
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = label,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Additional Functional Power-Saving Toggles (No descriptions)
                item {
                    SectionHeader(stringResource(R.string.section_power_optimizations))
                }

                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        SettingsCardItem(
                            position = GroupPosition.TOP,
                            isActive = batteryConfig.shortScreenTimeoutEnabled
                        ) {
                            NoSubtitleToggleRow(
                                title = stringResource(R.string.battery_screen_timeout_15),
                                icon = Icons.Default.Timer,
                                checked = batteryConfig.shortScreenTimeoutEnabled,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    if (enabled && !toolsManager.canWriteSystemSettings() && !toolsManager.hasPrivilegedAccess()) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                                        Uri.parse("package:${context.packageName}")
                                                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                                )
                                            }
                                        }
                                    } else {
                                        toolsManager.updateBatteryPowerConfig { it.copy(shortScreenTimeoutEnabled = enabled) }
                                    }
                                }
                            )
                        }

                        SettingsCardItem(
                            position = GroupPosition.MIDDLE,
                            isActive = batteryConfig.darkModeOnPowerSave
                        ) {
                            NoSubtitleToggleRow(
                                title = stringResource(R.string.battery_dark_mode),
                                icon = Icons.Default.DarkMode,
                                checked = batteryConfig.darkModeOnPowerSave,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    toolsManager.updateBatteryPowerConfig { it.copy(darkModeOnPowerSave = enabled) }
                                }
                            )
                        }

                        SettingsCardItem(
                            position = GroupPosition.MIDDLE,
                            isActive = batteryConfig.disableAodOnPowerSave
                        ) {
                            NoSubtitleToggleRow(
                                title = stringResource(R.string.battery_disable_aod),
                                icon = Icons.Default.ScreenLockPortrait,
                                checked = batteryConfig.disableAodOnPowerSave,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    toolsManager.updateBatteryPowerConfig { it.copy(disableAodOnPowerSave = enabled) }
                                }
                            )
                        }

                        SettingsCardItem(
                            position = GroupPosition.MIDDLE,
                            isActive = batteryConfig.disableAnimationsOnPowerSave
                        ) {
                            NoSubtitleToggleRow(
                                title = stringResource(R.string.battery_disable_animations),
                                icon = Icons.Default.Animation,
                                checked = batteryConfig.disableAnimationsOnPowerSave,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    toolsManager.updateBatteryPowerConfig { it.copy(disableAnimationsOnPowerSave = enabled) }
                                }
                            )
                        }

                        SettingsCardItem(
                            position = GroupPosition.BOTTOM,
                            isActive = batteryConfig.restrictAutoSyncOnPowerSave
                        ) {
                            NoSubtitleToggleRow(
                                title = stringResource(R.string.battery_pause_sync),
                                icon = Icons.Default.SyncDisabled,
                                checked = batteryConfig.restrictAutoSyncOnPowerSave,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    toolsManager.updateBatteryPowerConfig { it.copy(restrictAutoSyncOnPowerSave = enabled) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalistBatteryInfoRow(
    label: String,
    value: String,
    icon: ImageVector,
    subtitle: String? = null,
    isHighlighted: Boolean = false
) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = {
            Text(
                text = label,
                fontWeight = FontWeight.Medium,
                fontSize = 14.5.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        supportingContent = if (subtitle != null) {
            {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else null,
        leadingContent = {
            CookieIconBox(
                icon = icon,
                contentDescription = label,
                isChecked = isHighlighted
            )
        },
        trailingContent = {
            Text(
                text = value,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    )
}

@Composable
private fun NoSubtitleToggleRow(
    title: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        modifier = Modifier.clickable { onCheckedChange(!checked) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold
            )
        },
        leadingContent = {
            CookieIconBox(
                icon = icon,
                contentDescription = title,
                isChecked = checked
            )
        },
        trailingContent = {
            CleanSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    )
}

// =============================================================================
// NOTIFICATIONS & NOTIFICATION LIGHTING PAGE
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val toolsManager = remember { SystemToolsManager.getInstance(context) }
    val lightingConfig by toolsManager.notificationLightingConfig.collectAsState()
    val filterConfig by toolsManager.notificationFilterConfig.collectAsState()
    val notificationHistory by toolsManager.notificationHistory.collectAsState()

    var showAddAppPicker by remember { mutableStateOf(false) }
    var editingAppRule by remember { mutableStateOf<PerAppLightingConfig?>(null) }
    var newKeywordInput by remember { mutableStateOf("") }
    var showFullHistorySheet by remember { mutableStateOf(false) }
    var historySearchQuery by remember { mutableStateOf("") }

    val allAppsMap = remember { mutableStateMapOf<String, BarAppInfo>() }
    LaunchedEffect(lightingConfig.perAppConfigs) {
        if (lightingConfig.perAppConfigs.isNotEmpty() && allAppsMap.isEmpty()) {
            val loaded = withContext(Dispatchers.IO) {
                MostUsedAppsHelper.getAllInstalledApps(context)
            }
            loaded.forEach { allAppsMap[it.packageName] = it }
        }
    }

    BackHandler {
        when {
            showFullHistorySheet -> showFullHistorySheet = false
            editingAppRule != null -> editingAppRule = null
            showAddAppPicker -> showAddAppPicker = false
            else -> onBack()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.nav_notifications),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            if (!PermissionHelper.isOverlayGranted(context)) {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                    )
                                }
                            } else {
                                IslandOverlayService.start(context)
                                toolsManager.triggerNotificationLighting(isPreview = true)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.notifications_test_fullscreen), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
    ) { innerPadding ->
        val notifListState = rememberLazyListState()
        val notifIsScrolled by remember {
            derivedStateOf {
                notifListState.firstVisibleItemIndex > 0 || notifListState.firstVisibleItemScrollOffset > 6
            }
        }
        ProgressiveTopBlurBox(
            isScrolled = notifIsScrolled,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
        LazyColumn(
            state = notifListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Interactive Live Preview Phone Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(lightingConfig.cornerRadiusDp.dp.coerceIn(4.dp, 48.dp)))
                                .background(Color(0xFF090A0F))
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(lightingConfig.cornerRadiusDp.dp.coerceIn(4.dp, 48.dp))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // Live animated canvas preview of the currently selected lighting style
                            NotificationLightingEffectCanvas(
                                style = lightingConfig.style,
                                colorArgb = lightingConfig.customColorArgb,
                                isRainbow = lightingConfig.colorMode == LightingColorMode.RAINBOW,
                                cornerRadiusDp = lightingConfig.cornerRadiusDp,
                                thicknessDp = lightingConfig.thicknessDp,
                                animationSpeed = lightingConfig.animationSpeed,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Mock notification pill in the center of the preview screen
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.10f),
                                modifier = Modifier
                                    .width(210.dp)
                                    .padding(horizontal = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(lightingConfig.customColorArgb.toInt())),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = null,
                                            tint = Color.Black,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = stringResource(lightingConfig.style.displayNameRes),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(R.string.notifications_radius_duration, lightingConfig.cornerRadiusDp, lightingConfig.durationSeconds),
                                            color = Color.White.copy(alpha = 0.7f),
                                            fontSize = 10.5.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Master Toggle & Trigger Conditions
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SettingsCardItem(
                        position = GroupPosition.TOP,
                        isActive = lightingConfig.enabled
                    ) {
                        NoSubtitleToggleRow(
                            title = stringResource(R.string.notifications_lighting),
                            icon = Icons.Default.Flare,
                            checked = lightingConfig.enabled,
                            onCheckedChange = { enabled ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                if (enabled && !PermissionHelper.isOverlayGranted(context)) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                Uri.parse("package:${context.packageName}")
                                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        )
                                    }
                                } else {
                                    toolsManager.updateNotificationLightingConfig { it.copy(enabled = enabled) }
                                    if (enabled) {
                                        IslandOverlayService.start(context)
                                    }
                                }
                            }
                        )
                    }

                    SettingsCardItem(
                        position = GroupPosition.MIDDLE,
                        isActive = lightingConfig.showWhenScreenOn
                    ) {
                        NoSubtitleToggleRow(
                            title = stringResource(R.string.notifications_show_screen_on),
                            icon = Icons.Default.Smartphone,
                            checked = lightingConfig.showWhenScreenOn,
                            onCheckedChange = { v ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                toolsManager.updateNotificationLightingConfig { it.copy(showWhenScreenOn = v) }
                            }
                        )
                    }

                    SettingsCardItem(
                        position = GroupPosition.BOTTOM,
                        isActive = lightingConfig.showOnLockScreen
                    ) {
                        NoSubtitleToggleRow(
                            title = stringResource(R.string.notifications_show_lock_screen),
                            icon = Icons.Default.Lock,
                            checked = lightingConfig.showOnLockScreen,
                            onCheckedChange = { v ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                toolsManager.updateNotificationLightingConfig { it.copy(showOnLockScreen = v) }
                            }
                        )
                    }
                }
            }

            // 3. Lighting Styles (10 Functional Styles!)
            item {
                SectionHeader(pluralStringResource(R.plurals.notifications_lighting_styles, NotificationLightingStyle.entries.size, NotificationLightingStyle.entries.size))
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val styles = NotificationLightingStyle.entries
                    styles.forEachIndexed { index, styleOption ->
                        val pos = when {
                            styles.size == 1 -> GroupPosition.SINGLE
                            index == 0 -> GroupPosition.TOP
                            index == styles.lastIndex -> GroupPosition.BOTTOM
                            else -> GroupPosition.MIDDLE
                        }
                        val isSelected = lightingConfig.style == styleOption
                        SettingsCardItem(
                            position = pos,
                            isActive = isSelected
                        ) {
                            ListItem(
                                modifier = Modifier.clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    toolsManager.updateNotificationLightingConfig { it.copy(style = styleOption) }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        text = stringResource(styleOption.displayNameRes),
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    )
                                },
                                leadingContent = {
                                    CookieIconBox(
                                        icon = getStyleIcon(styleOption),
                                        contentDescription = stringResource(styleOption.displayNameRes),
                                        isChecked = isSelected
                                    )
                                },
                                trailingContent = {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            toolsManager.updateNotificationLightingConfig { it.copy(style = styleOption) }
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // 4. Color Mode & Palette
            item {
                SectionHeader(stringResource(R.string.section_color_appearance))
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SettingsCardItem(position = GroupPosition.TOP) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.notifications_color_mode),
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            val modes = LightingColorMode.entries
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                modes.forEachIndexed { idx, mode ->
                                    val isSelected = lightingConfig.colorMode == mode
                                    val segShape = getHorizontalSegmentShape(idx, modes.size, isSelected)
                                    Surface(
                                        shape = segShape,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(segShape)
                                            .clickable {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                toolsManager.updateNotificationLightingConfig {
                                                    it.copy(colorMode = mode)
                                                }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = stringResource(mode.displayNameRes),
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            if (lightingConfig.colorMode != LightingColorMode.RAINBOW) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LIGHTING_PRESET_COLORS.forEach { colorLong ->
                                        val isChosen = lightingConfig.customColorArgb == colorLong
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(Color(colorLong.toInt()))
                                                .border(
                                                    width = if (isChosen) 3.dp else 1.dp,
                                                    color = if (isChosen) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.3f),
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    toolsManager.updateNotificationLightingConfig {
                                                        it.copy(customColorArgb = colorLong)
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isChosen) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Corner Radius Slider
                    SettingsCardItem(position = GroupPosition.MIDDLE) {
                        SliderSettingItem(
                            label = stringResource(R.string.notifications_corner_radius),
                            value = lightingConfig.cornerRadiusDp.toFloat(),
                            unit = "dp",
                            valueRange = 0f..60f,
                            onValueChange = { v ->
                                toolsManager.updateNotificationLightingConfig {
                                    it.copy(cornerRadiusDp = v.roundToInt().coerceIn(0, 60))
                                }
                            }
                        )
                    }

                    // Thickness Slider
                    SettingsCardItem(position = GroupPosition.MIDDLE) {
                        SliderSettingItem(
                            label = stringResource(R.string.notifications_glow_thickness),
                            value = lightingConfig.thicknessDp,
                            unit = "dp",
                            valueRange = 2f..24f,
                            onValueChange = { v ->
                                toolsManager.updateNotificationLightingConfig {
                                    it.copy(thicknessDp = ((v * 2f).roundToInt() / 2f).coerceIn(2f, 24f))
                                }
                            }
                        )
                    }

                    // Duration Slider
                    SettingsCardItem(position = GroupPosition.MIDDLE) {
                        SliderSettingItem(
                            label = stringResource(R.string.notifications_duration),
                            value = lightingConfig.durationSeconds.toFloat(),
                            unit = "s",
                            valueRange = 2f..12f,
                            onValueChange = { v ->
                                toolsManager.updateNotificationLightingConfig {
                                    it.copy(durationSeconds = v.roundToInt().coerceIn(2, 12))
                                }
                            }
                        )
                    }

                    // Speed Slider
                    SettingsCardItem(position = GroupPosition.BOTTOM) {
                        SliderSettingItem(
                            label = stringResource(R.string.anim_speed),
                            value = lightingConfig.animationSpeed,
                            unit = "x",
                            valueRange = 0.5f..2.0f,
                            steps = 14,
                            onValueChange = { v ->
                                toolsManager.updateNotificationLightingConfig {
                                    it.copy(animationSpeed = ((v * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.0f))
                                }
                            }
                        )
                    }
                }
            }

            // 5. Per-App Color & Style Overrides
            item {
                SectionHeader(stringResource(R.string.notifications_per_app_header, lightingConfig.perAppConfigs.size))
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    lightingConfig.perAppConfigs.forEachIndexed { idx, appConfig ->
                        val pos = if (idx == 0) GroupPosition.TOP else GroupPosition.MIDDLE
                        val shape = getGroupedShape(pos)
                        val appIcon = allAppsMap[appConfig.packageName]?.iconBitmap
                        Surface(
                            shape = shape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .clickable { editingAppRule = appConfig }
                        ) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        text = appConfig.appLabel,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = (appConfig.style?.let { stringResource(it.displayNameRes) }
                                            ?: stringResource(R.string.notifications_default_style, stringResource(lightingConfig.style.displayNameRes))) +
                                            " · " + stringResource(R.string.notifications_profile_seconds,
                                                appConfig.durationSeconds ?: lightingConfig.durationSeconds) +
                                            if (appConfig.vibration != LightingVibration.NONE)
                                                " · " + stringResource(appConfig.vibration.displayNameRes) else "",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                leadingContent = {
                                    if (appIcon != null) {
                                        Image(
                                            bitmap = appIcon.asImageBitmap(),
                                            contentDescription = appConfig.appLabel,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    } else {
                                        CookieIconBox(
                                            icon = Icons.Default.Apps,
                                            contentDescription = appConfig.appLabel
                                        )
                                    }
                                },
                                trailingContent = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color(appConfig.colorArgb.toInt()))
                                                .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                        )
                                        IconButton(
                                            onClick = {
                                                toolsManager.removePerAppLighting(appConfig.packageName)
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = stringResource(R.string.cd_remove),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }

                    // Add App Override Item (integrated into the grouped list)
                    val addPos = if (lightingConfig.perAppConfigs.isEmpty()) GroupPosition.SINGLE else GroupPosition.BOTTOM
                    val addShape = getGroupedShape(addPos)
                    Surface(
                        shape = addShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(addShape)
                            .clickable { showAddAppPicker = true }
                    ) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Text(
                                    text = stringResource(R.string.notifications_add_override),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            },
                            leadingContent = {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            },
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        )
                    }
                }
            }

            // 7. Spam Keyword Filter
            item {
                SectionHeader(stringResource(R.string.section_spam_filter))
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SettingsCardItem(
                        position = if (filterConfig.keywordFilterEnabled) GroupPosition.TOP else GroupPosition.SINGLE,
                        isActive = filterConfig.keywordFilterEnabled
                    ) {
                        NoSubtitleToggleRow(
                            title = stringResource(R.string.notifications_spam_autodismiss),
                            icon = Icons.Default.FilterAlt,
                            checked = filterConfig.keywordFilterEnabled,
                            onCheckedChange = { enabled ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                toolsManager.updateNotificationFilterConfig { it.copy(keywordFilterEnabled = enabled) }
                            }
                        )
                    }

                    if (filterConfig.keywordFilterEnabled) {
                        SettingsCardItem(position = GroupPosition.BOTTOM) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = newKeywordInput,
                                        onValueChange = { newKeywordInput = it },
                                        placeholder = { Text(stringResource(R.string.notifications_keyword_hint)) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            if (newKeywordInput.isNotBlank()) {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                toolsManager.addSpamKeyword(newKeywordInput)
                                                newKeywordInput = ""
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text(stringResource(R.string.action_add), fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                if (filterConfig.keywords.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.notifications_no_keywords),
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        filterConfig.keywords.forEach { kw ->
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                modifier = Modifier.clickable {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    toolsManager.removeSpamKeyword(kw)
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = kw,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = stringResource(R.string.cd_remove_keyword, kw),
                                                        modifier = Modifier.size(14.dp),
                                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 8. Notification History
            item {
                SectionHeader(
                    title = stringResource(R.string.notifications_history),
                    actionLabel = if (notificationHistory.isNotEmpty()) stringResource(R.string.action_clear) else null,
                    actionIcon = if (notificationHistory.isNotEmpty()) Icons.Default.DeleteOutline else null,
                    onActionClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        toolsManager.clearNotificationHistory()
                    }
                )
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SettingsCardItem(
                        position = if (filterConfig.historyEnabled) GroupPosition.TOP else GroupPosition.SINGLE,
                        isActive = filterConfig.historyEnabled
                    ) {
                        NoSubtitleToggleRow(
                            title = stringResource(R.string.notifications_record_history),
                            icon = Icons.Default.History,
                            checked = filterConfig.historyEnabled,
                            onCheckedChange = { enabled ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                toolsManager.updateNotificationFilterConfig { it.copy(historyEnabled = enabled) }
                            }
                        )
                    }

                    if (filterConfig.historyEnabled) {
                        val previewItems = notificationHistory.take(5)
                        if (previewItems.isEmpty()) {
                            SettingsCardItem(position = GroupPosition.BOTTOM) {
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    headlineContent = {
                                        Text(
                                            text = stringResource(R.string.notifications_no_history),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 13.5.sp
                                        )
                                    }
                                )
                            }
                        } else {
                            previewItems.forEachIndexed { idx, entry ->
                                val pos = if (idx == previewItems.lastIndex && notificationHistory.size <= 5) {
                                    GroupPosition.BOTTOM
                                } else {
                                    GroupPosition.MIDDLE
                                }
                                SettingsCardItem(position = pos) {
                                    NotificationHistoryRow(entry = entry)
                                }
                            }

                            SettingsCardItem(position = GroupPosition.BOTTOM) {
                                ListItem(
                                    modifier = Modifier.clickable { showFullHistorySheet = true },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    headlineContent = {
                                        Text(
                                            text = stringResource(R.string.notifications_search_view_all, notificationHistory.size),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    leadingContent = {
                                        CookieIconBox(
                                            icon = Icons.Default.Search,
                                            isChecked = true
                                        )
                                    },
                                    trailingContent = {
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showFullHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val filteredHistory = remember(notificationHistory, historySearchQuery) {
            val q = historySearchQuery.trim().lowercase()
            if (q.isEmpty()) notificationHistory
            else notificationHistory.filter {
                it.appName.lowercase().contains(q) ||
                    it.title.lowercase().contains(q) ||
                    it.text.lowercase().contains(q)
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showFullHistorySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.notifications_history),
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                    if (notificationHistory.isNotEmpty()) {
                        TextButton(onClick = { toolsManager.clearNotificationHistory() }) {
                            Text(stringResource(R.string.action_clear_all))
                        }
                    }
                }

                OutlinedTextField(
                    value = historySearchQuery,
                    onValueChange = { historySearchQuery = it },
                    placeholder = { Text(stringResource(R.string.notifications_search_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filteredHistory.size) { idx ->
                        val entry = filteredHistory[idx]
                        val pos = when {
                            filteredHistory.size == 1 -> GroupPosition.SINGLE
                            idx == 0 -> GroupPosition.TOP
                            idx == filteredHistory.lastIndex -> GroupPosition.BOTTOM
                            else -> GroupPosition.MIDDLE
                        }
                        SettingsCardItem(position = pos) {
                            NotificationHistoryRow(
                                entry = entry,
                                onDelete = { toolsManager.deleteNotificationHistoryItem(entry.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddAppPicker) {
        AppPickerDialog(
            onDismiss = { showAddAppPicker = false },
            onSelectApp = { barApp ->
                allAppsMap[barApp.packageName] = barApp
                showAddAppPicker = false
                val existing = lightingConfig.perAppConfigs.firstOrNull { it.packageName == barApp.packageName }
                editingAppRule = existing ?: PerAppLightingConfig(
                    packageName = barApp.packageName,
                    appLabel = barApp.label,
                    enabled = true,
                    colorArgb = lightingConfig.customColorArgb,
                    style = null
                )
            }
        )
    }

    if (editingAppRule != null) {
        val rule = editingAppRule!!
        var selectedColor by remember(rule) { mutableLongStateOf(rule.colorArgb) }
        var selectedStyle by remember(rule) { mutableStateOf(rule.style) }
        var selectedDuration by remember(rule) { mutableStateOf(rule.durationSeconds) }
        var selectedSpeed by remember(rule) { mutableStateOf(rule.animationSpeed) }
        var selectedVibration by remember(rule) { mutableStateOf(rule.vibration) }
        var styleMenuExpanded by remember(rule) { mutableStateOf(false) }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingAppRule = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = rule.appLabel,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )

                Text(
                    text = stringResource(R.string.notifications_app_color),
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LIGHTING_PRESET_COLORS.forEach { colorLong ->
                        val isChosen = selectedColor == colorLong
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(colorLong.toInt()))
                                .border(
                                    width = if (isChosen) 3.dp else 1.dp,
                                    color = if (isChosen) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.3f),
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = colorLong },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isChosen) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.notifications_app_style),
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { styleMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedStyle?.let { stringResource(it.displayNameRes) }
                            ?: stringResource(R.string.notifications_use_default_style))
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = styleMenuExpanded,
                        onDismissRequest = { styleMenuExpanded = false },
                        modifier = Modifier.heightIn(max = 300.dp)
                    ) {
                        (listOf(null) + NotificationLightingStyle.entries).forEach { styleOption ->
                            DropdownMenuItem(
                                text = {
                                    Text(styleOption?.let { stringResource(it.displayNameRes) }
                                        ?: stringResource(R.string.notifications_use_default_style))
                                },
                                onClick = {
                                    selectedStyle = styleOption
                                    styleMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Text(stringResource(R.string.notifications_duration), fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (listOf(null) + listOf(2, 4, 6, 8, 10, 12)).forEach { seconds ->
                        FilterChip(
                            selected = selectedDuration == seconds,
                            onClick = { selectedDuration = seconds },
                            label = { Text(seconds?.let { stringResource(R.string.notifications_profile_seconds, it) }
                                ?: stringResource(R.string.notifications_inherit_global)) }
                        )
                    }
                }
                Text(stringResource(R.string.notifications_profile_duration_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.anim_speed), fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (listOf(null) + listOf(0.5f, 1f, 1.5f, 2f)).forEach { speed ->
                        FilterChip(
                            selected = selectedSpeed == speed,
                            onClick = { selectedSpeed = speed },
                            label = { Text(speed?.let { "${it}×" }
                                ?: stringResource(R.string.notifications_inherit_global)) }
                        )
                    }
                }
                Text(stringResource(R.string.notifications_profile_vibration), fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LightingVibration.entries.forEach { vibration ->
                        FilterChip(
                            selected = selectedVibration == vibration,
                            onClick = { selectedVibration = vibration },
                            label = { Text(stringResource(vibration.displayNameRes)) }
                        )
                    }
                }
                Text(
                    stringResource(R.string.notifications_profile_vibration_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier.fillMaxWidth().height(100.dp)
                        .clip(RoundedCornerShape(18.dp)).background(Color(0xFF090A0F)),
                    contentAlignment = Alignment.Center
                ) {
                    NotificationLightingEffectCanvas(
                        style = selectedStyle ?: lightingConfig.style,
                        colorArgb = selectedColor,
                        isRainbow = false,
                        cornerRadiusDp = lightingConfig.cornerRadiusDp,
                        thicknessDp = lightingConfig.thicknessDp,
                        animationSpeed = selectedSpeed ?: lightingConfig.animationSpeed,
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(stringResource(R.string.notifications_profile_preview), color = Color.White,
                        style = MaterialTheme.typography.labelLarge)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { editingAppRule = null },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            toolsManager.addOrUpdatePerAppLighting(
                                rule.copy(
                                    colorArgb = selectedColor,
                                    style = selectedStyle,
                                    durationSeconds = selectedDuration,
                                    animationSpeed = selectedSpeed,
                                    vibration = selectedVibration,
                                    enabled = true
                                )
                            )
                            editingAppRule = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun getStyleIcon(style: NotificationLightingStyle): ImageVector {
    return when (style) {
        NotificationLightingStyle.SIMPLE_EDGE_GLOW -> Icons.Default.BlurOn
        NotificationLightingStyle.OUTLINE -> Icons.Default.CropFree
        NotificationLightingStyle.TOP_FULL_PULSE -> Icons.Default.VerticalAlignBottom
        NotificationLightingStyle.DROPLET -> Icons.Default.WaterDrop
        NotificationLightingStyle.CORNER_BEAMS -> Icons.Default.FilterCenterFocus
        NotificationLightingStyle.NEON_CHASE -> Icons.Default.AllInclusive
        NotificationLightingStyle.DUAL_SIDE_WAVE -> Icons.Default.Waves
        NotificationLightingStyle.STARBURST_PARTICLES -> Icons.Default.AutoAwesome
        NotificationLightingStyle.HORIZON_RIPPLE -> Icons.Default.SurroundSound
        NotificationLightingStyle.LASER_SCAN -> Icons.Default.DocumentScanner
    }
}

@Composable
private fun NotificationHistoryRow(
    entry: NotificationHistoryEntry,
    onDelete: (() -> Unit)? = null
) {
    val timeText = remember(entry.timestampMs) {
        android.text.format.DateFormat.format("HH:mm", entry.timestampMs).toString()
    }
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = entry.title.ifBlank { entry.appName },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (entry.autoDismissed) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_filtered),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        },
        supportingContent = {
            val body = entry.text.ifBlank { entry.appName }
            Text(
                text = "${entry.appName} • $body",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = timeText,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onDelete != null) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.cd_delete_entry),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    )
}
