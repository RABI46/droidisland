package com.droidisland.app.tools

import android.app.ActivityManager
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.droidisland.app.R
import com.droidisland.app.apps.InstalledAppCatalog
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.MultiAppPickerSheet
import com.droidisland.app.ui.components.ProgressiveTopBlurBox
import com.droidisland.app.ui.components.SectionHeader
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.ui.components.SliderSettingItem
import com.droidisland.app.ui.components.getHorizontalSegmentShape
import com.droidisland.app.ui.main.SettingsListScaffold
import com.droidisland.app.util.SecureSettingsGrantAction
import com.droidisland.app.util.SecureSettingsGrantState
import com.droidisland.app.util.ShizukuHelper
import java.util.Locale
import kotlin.math.roundToInt

private fun formatTime24(
    hour: Int,
    minute: Int,
): String = String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

@Composable
private fun WriteSettingsPermissionBanner(
    canWriteSettings: Boolean,
    grantState: SecureSettingsGrantState,
    requireShizukuBanner: Boolean = false,
    onRefresh: () -> Unit,
) {
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!canWriteSettings && !requireShizukuBanner) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = {
                        Text(
                            stringResource(R.string.permission_modify_settings),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    },
                    leadingContent = {
                        CookieIconBox(icon = Icons.Default.Tune)
                    },
                    trailingContent = {
                        Button(
                            onClick = {
                                runCatching {
                                    val intent =
                                        Intent(
                                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                            Uri.parse("package:${context.packageName}"),
                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                    context.startActivity(intent)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(stringResource(R.string.action_grant), fontWeight = FontWeight.SemiBold)
                        }
                    },
                )
            }
        }

        if (grantState.showAuthorizationBanner) {
            val action = grantState.explicitAction()
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = {
                        Text(
                            stringResource(
                                when (action) {
                                    SecureSettingsGrantAction.GRANT_DIRECT -> R.string.shizuku_grant_secure_settings
                                    SecureSettingsGrantAction.REQUEST_SHIZUKU -> R.string.shizuku_authorize
                                    else -> R.string.shizuku_recommended
                                },
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    leadingContent = {
                        CookieIconBox(icon = Icons.Default.Security)
                    },
                    trailingContent = {
                        FilledTonalButton(
                            onClick = {
                                // Re-read authority at the tap, rather than trusting a stale UI snapshot.
                                when (ShizukuHelper.readSecureSettingsGrantState(context).actionAtTap(action)) {
                                    SecureSettingsGrantAction.NONE -> onRefresh()
                                    SecureSettingsGrantAction.OPEN_SHIZUKU -> ShizukuHelper.openShizukuOrStore(context)
                                    SecureSettingsGrantAction.REQUEST_SHIZUKU -> {
                                        ShizukuHelper.requestShizukuPermission()
                                        onRefresh()
                                    }

                                    SecureSettingsGrantAction.GRANT_DIRECT -> {
                                        ShizukuHelper.grantOwnWriteSecureSettingsFromUserAction(context) { ok ->
                                            onRefresh()
                                            Toast
                                                .makeText(
                                                    context,
                                                    localizedResources.getString(
                                                        if (ok) R.string.shizuku_granted else R.string.system_setting_not_confirmed,
                                                    ),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                stringResource(
                                    when (action) {
                                        SecureSettingsGrantAction.GRANT_DIRECT -> R.string.action_grant
                                        SecureSettingsGrantAction.REQUEST_SHIZUKU -> R.string.action_connect
                                        else -> R.string.shizuku_name
                                    },
                                ),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                )
            }
        }
    }
}

// =============================================================================
// 1. DISPLAY SETTINGS PAGE
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplaySettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val manager = remember { SystemToolsManager.getInstance(context) }

    val routineSnapshot by manager.brightnessRoutines.collectAsState()
    val routines = routineSnapshot.orEmpty()
    val nightLightConfig by manager.nightLightConfig.collectAsState()
    val duoStatusEnabled by manager.duoStatusEnabled.collectAsState()
    val duoStatusConfig by manager.duoStatusConfig.collectAsState()
    val screenTintConfig by manager.screenTintConfig.collectAsState()

    var canWriteSettings by remember { mutableStateOf(manager.canWriteSystemSettings()) }
    var grantState by remember { mutableStateOf(ShizukuHelper.readSecureSettingsGrantState(context)) }

    var brightnessPercent by remember { mutableStateOf(manager.getCurrentBrightnessPercent()?.toFloat()) }
    var aodEnabled by remember { mutableStateOf(manager.isAlwaysOnDisplayEnabled()) }
    val statusBarHidden by manager.statusBarHidden.collectAsState()
    var statusBarWritePending by remember { mutableStateOf(false) }
    var timeoutMs by remember { mutableStateOf(manager.getCurrentScreenTimeoutMs()) }
    val animationScales = remember(manager) {
        mutableStateMapOf<AnimationScaleSetting, Float?>().apply {
            AnimationScaleSetting.entries.forEach { setting -> put(setting, manager.readAnimationScale(setting)) }
        }
    }

    var showRoutineDialog by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<BrightnessThemeRoutine?>(null) }
    var showNightLightAppsSheet by remember { mutableStateOf(false) }

    var lastSettingFailureAt by remember { mutableLongStateOf(0L) }

    fun showSettingFailure() {
        val now = SystemClock.elapsedRealtime()
        if (lastSettingFailureAt == 0L || now - lastSettingFailureAt >= 2_000L) {
            lastSettingFailureAt = now
            Toast.makeText(context, localizedResources.getString(R.string.system_setting_not_confirmed), Toast.LENGTH_SHORT).show()
        }
    }

    fun requestAnimationScale(setting: AnimationScaleSetting, requested: Float) {
        manager.setAnimationScale(setting, requested) { confirmed ->
            if (confirmed == null) showSettingFailure() else animationScales[setting] = confirmed
        }
    }

    fun refreshSystemValues() {
        canWriteSettings = manager.canWriteSystemSettings()
        grantState = ShizukuHelper.readSecureSettingsGrantState(context)
        brightnessPercent = manager.getCurrentBrightnessPercent()?.toFloat()
        aodEnabled = manager.isAlwaysOnDisplayEnabled()
        manager.refreshStatusBarHidden()
        manager.refreshNightLightObservation()
        timeoutMs = manager.getCurrentScreenTimeoutMs()
        AnimationScaleSetting.entries.forEach { setting ->
            animationScales[setting] = manager.readAnimationScale(setting)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    refreshSystemValues()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SettingsListScaffold(
        titleRes = R.string.page_display_settings,
        onBack = onBack,
        modifier = modifier,
        bottomPadding = 36.dp,
    ) {
        if (!canWriteSettings || grantState.showAuthorizationBanner) {
            item {
                WriteSettingsPermissionBanner(
                    canWriteSettings = canWriteSettings,
                    grantState = grantState,
                    requireShizukuBanner = false,
                    onRefresh = { refreshSystemValues() },
                )
            }
        }

        // SECTION 0: STATUS BAR
        item {
            SectionHeader(title = stringResource(R.string.section_status_bar))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(
                    position = if (statusBarHidden == true) GroupPosition.TOP else GroupPosition.SINGLE,
                    isActive = statusBarHidden == true,
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.display_hide_status_bar),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        supportingContent = if (statusBarHidden == null) {
                            { Text(stringResource(R.string.system_setting_unknown)) }
                        } else null,
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.VisibilityOff,
                                isChecked = statusBarHidden == true,
                            )
                        },
                        trailingContent = {
                            val observed = statusBarHidden
                            val onSet: (Boolean) -> Unit = { hidden ->
                                statusBarWritePending = true
                                manager.setStatusBarHidden(hidden) { confirmed ->
                                    statusBarWritePending = false
                                    if (!confirmed) showSettingFailure()
                                }
                            }
                            if (observed != null) {
                                CleanSwitch(checked = observed, enabled = !statusBarWritePending, onCheckedChange = onSet)
                            } else {
                                Column {
                                    TextButton(enabled = !statusBarWritePending, onClick = { onSet(true) }) {
                                        Text(stringResource(R.string.system_setting_enable))
                                    }
                                    TextButton(enabled = !statusBarWritePending, onClick = { onSet(false) }) {
                                        Text(stringResource(R.string.system_setting_disable))
                                    }
                                }
                            }
                        },
                    )
                }

                if (statusBarHidden == true) {
                    SettingsCardItem(
                        position = if (duoStatusEnabled) GroupPosition.MIDDLE else GroupPosition.BOTTOM,
                        isActive = duoStatusEnabled,
                    ) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(stringResource(R.string.display_duo_status), fontWeight = FontWeight.SemiBold)
                                    Box(
                                        modifier =
                                            Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.tertiaryContainer)
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.badge_beta),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                    }
                                }
                            },
                            supportingContent = {
                                Text(
                                    text = stringResource(R.string.display_duo_status_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            leadingContent = {
                                CookieIconBox(
                                    icon = Icons.Default.DataUsage,
                                    isChecked = duoStatusEnabled,
                                )
                            },
                            trailingContent = {
                                CleanSwitch(
                                    checked = duoStatusEnabled,
                                    enabled = !statusBarWritePending,
                                    onCheckedChange = { enabled ->
                                        statusBarWritePending = true
                                        manager.setDuoStatusEnabled(enabled) { confirmed ->
                                            statusBarWritePending = false
                                            if (!confirmed) showSettingFailure()
                                        }
                                    },
                                )
                            },
                        )
                    }

                    if (duoStatusEnabled) {
                        SettingsCardItem(position = GroupPosition.MIDDLE, isActive = duoStatusConfig.showBatteryNumber) {
                            ListItem(
                                modifier =
                                    Modifier.clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        manager.updateDuoStatusConfig(
                                            duoStatusConfig.copy(showBatteryNumber = !duoStatusConfig.showBatteryNumber),
                                        )
                                    },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.display_battery_number),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                trailingContent = {
                                    CleanSwitch(
                                        checked = duoStatusConfig.showBatteryNumber,
                                        onCheckedChange = { checked ->
                                            manager.updateDuoStatusConfig(duoStatusConfig.copy(showBatteryNumber = checked))
                                        },
                                    )
                                },
                            )
                        }

                        SettingsCardItem(position = GroupPosition.MIDDLE, isActive = duoStatusConfig.showNetworkIcon) {
                            ListItem(
                                modifier =
                                    Modifier.clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        manager.updateDuoStatusConfig(
                                            duoStatusConfig.copy(showNetworkIcon = !duoStatusConfig.showNetworkIcon),
                                        )
                                    },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.display_wifi_icon),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                trailingContent = {
                                    CleanSwitch(
                                        checked = duoStatusConfig.showNetworkIcon,
                                        onCheckedChange = { checked ->
                                            manager.updateDuoStatusConfig(duoStatusConfig.copy(showNetworkIcon = checked))
                                        },
                                    )
                                },
                            )
                        }

                        SettingsCardItem(position = GroupPosition.MIDDLE, isActive = duoStatusConfig.showSignalDots) {
                            ListItem(
                                modifier =
                                    Modifier.clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        manager.updateDuoStatusConfig(
                                            duoStatusConfig.copy(showSignalDots = !duoStatusConfig.showSignalDots),
                                        )
                                    },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.display_signal_dots),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                trailingContent = {
                                    CleanSwitch(
                                        checked = duoStatusConfig.showSignalDots,
                                        onCheckedChange = { checked ->
                                            manager.updateDuoStatusConfig(duoStatusConfig.copy(showSignalDots = checked))
                                        },
                                    )
                                },
                            )
                        }

                        SettingsCardItem(position = GroupPosition.MIDDLE) {
                            SliderSettingItem(
                                label = stringResource(R.string.display_duo_size),
                                value = duoStatusConfig.sizeDp.toFloat(),
                                unit = "dp",
                                valueRange = 22f..56f,
                                onValueChange = { sz ->
                                    manager.updateDuoStatusConfig(duoStatusConfig.copy(sizeDp = sz.roundToInt()))
                                },
                            )
                        }

                        SettingsCardItem(position = GroupPosition.MIDDLE) {
                            SliderSettingItem(
                                label = stringResource(R.string.display_duo_x),
                                value = duoStatusConfig.xOffsetDp.toFloat(),
                                unit = "dp",
                                valueRange = 0f..64f,
                                onValueChange = { x ->
                                    manager.updateDuoStatusConfig(duoStatusConfig.copy(xOffsetDp = x.roundToInt()))
                                },
                            )
                        }

                        SettingsCardItem(position = GroupPosition.BOTTOM) {
                            SliderSettingItem(
                                label = stringResource(R.string.display_duo_y),
                                value = duoStatusConfig.yOffsetDp.toFloat(),
                                unit = "dp",
                                valueRange = 0f..48f,
                                onValueChange = { y ->
                                    manager.updateDuoStatusConfig(duoStatusConfig.copy(yOffsetDp = y.roundToInt()))
                                },
                            )
                        }
                    }
                }
            }
        }

        // SECTION 0B: SCREEN TINT / READING MODE
        item {
            SectionHeader(title = stringResource(R.string.section_screen_tint))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(
                    position = if (screenTintConfig.enabled) GroupPosition.TOP else GroupPosition.SINGLE,
                    isActive = screenTintConfig.enabled,
                ) {
                    ListItem(
                        modifier =
                            Modifier.clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                val next = !screenTintConfig.enabled
                                if (next &&
                                    !com.droidisland.app.permissions.PermissionHelper
                                        .isOverlayGranted(context)
                                ) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                Uri.parse("package:${context.packageName}"),
                                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
                                        )
                                    }
                                } else {
                                    manager.updateScreenTintConfig { it.copy(enabled = next) }
                                    if (next) {
                                        com.droidisland.app.service.IslandOverlayService
                                            .start(context)
                                    }
                                }
                            },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.display_screen_tint), fontWeight = FontWeight.SemiBold) },
                        supportingContent = {
                            Text(
                                text = stringResource(R.string.display_screen_tint_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.Palette,
                                isChecked = screenTintConfig.enabled,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = screenTintConfig.enabled,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    if (enabled &&
                                        !com.droidisland.app.permissions.PermissionHelper
                                            .isOverlayGranted(context)
                                    ) {
                                        runCatching {
                                            context.startActivity(
                                                Intent(
                                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                    Uri.parse("package:${context.packageName}"),
                                                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
                                            )
                                        }
                                    } else {
                                        manager.updateScreenTintConfig { it.copy(enabled = enabled) }
                                        if (enabled) {
                                            com.droidisland.app.service.IslandOverlayService
                                                .start(context)
                                        }
                                    }
                                },
                            )
                        },
                    )
                }

                if (screenTintConfig.enabled) {
                    SettingsCardItem(position = GroupPosition.MIDDLE) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.display_tint_preset),
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            val presets = ScreenTintPreset.entries
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                presets.forEachIndexed { idx, preset ->
                                    val isSelected = screenTintConfig.preset == preset
                                    val segShape = getHorizontalSegmentShape(idx, presets.size, isSelected)
                                    Surface(
                                        shape = segShape,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier =
                                            Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .clip(segShape)
                                                .clickable {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    manager.updateScreenTintConfig { it.copy(preset = preset) }
                                                },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = stringResource(preset.displayNameRes),
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsCardItem(position = GroupPosition.BOTTOM) {
                        SliderSettingItem(
                            label = stringResource(R.string.display_tint_intensity),
                            value = screenTintConfig.intensityPercent.toFloat(),
                            unit = "%",
                            valueRange = 5f..75f,
                            onValueChange = { v ->
                                manager.updateScreenTintConfig {
                                    it.copy(intensityPercent = v.roundToInt().coerceIn(5, 75))
                                }
                            },
                        )
                    }
                }
            }
        }

        // SECTION 1: BRIGHTNESS
        item {
            SectionHeader(title = stringResource(R.string.brightness))
        }

        item {
            SettingsCardItem(position = GroupPosition.SINGLE) {
                ObservedNativeSlider(
                    label = stringResource(R.string.brightness),
                    value = brightnessPercent,
                    unit = "%",
                    valueRange = 0f..100f,
                    onValueChange = { newPct ->
                        manager.setSystemBrightnessPercent(newPct.roundToInt()) { confirmed ->
                            if (confirmed) brightnessPercent = newPct.roundToInt().toFloat() else showSettingFailure()
                        }
                    },
                )
            }
        }

        // SECTION 2: BRIGHTNESS ROUTINES
        item {
            SectionHeader(
                title = stringResource(R.string.display_brightness_routines),
                actionLabel = stringResource(R.string.action_add_routine).takeIf { routineSnapshot != null },
                actionIcon = Icons.Default.Add,
                onActionClick = {
                    if (routineSnapshot != null) {
                        editingRoutine = null
                        showRoutineDialog = true
                    }
                },
            )
        }

        item {
            if (routineSnapshot == null) {
                UnavailableAutomationRules { manager.retryBrightnessRoutinesRead() }
            } else if (routines.isEmpty()) {
                SettingsCardItem(position = GroupPosition.SINGLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.display_no_routines), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(icon = Icons.Default.Schedule)
                        },
                        trailingContent = {
                            FilledTonalButton(
                                onClick = {
                                    editingRoutine = null
                                    showRoutineDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.action_create))
                            }
                        },
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    routines.forEachIndexed { idx, routine ->
                        val pos =
                            when {
                                routines.size == 1 -> GroupPosition.SINGLE
                                idx == 0 -> GroupPosition.TOP
                                idx == routines.size - 1 -> GroupPosition.BOTTOM
                                else -> GroupPosition.MIDDLE
                            }
                        SettingsCardItem(position = pos, isActive = routine.enabled) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier =
                                    Modifier.clickable {
                                        editingRoutine = routine
                                        showRoutineDialog = true
                                    },
                                headlineContent = {
                                    Text(routine.name, fontWeight = FontWeight.SemiBold)
                                },
                                leadingContent = {
                                    CookieIconBox(
                                        icon = Icons.Default.Schedule,
                                        isChecked = routine.enabled,
                                    )
                                },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                manager.runBrightnessRoutineNow(routine) { confirmed ->
                                                    if (confirmed) {
                                                        brightnessPercent = routine.brightnessPercent.toFloat()
                                                        Toast
                                                            .makeText(
                                                                context,
                                                                localizedResources.getString(
                                                                    R.string.toast_routine_applied,
                                                                    routine.name,
                                                                ),
                                                                Toast.LENGTH_SHORT,
                                                            ).show()
                                                    } else {
                                                        showSettingFailure()
                                                    }
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = stringResource(R.string.cd_apply_now),
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        CleanSwitch(
                                            checked = routine.enabled,
                                            onCheckedChange = { en ->
                                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                if (!manager.saveBrightnessRoutine(routine.copy(enabled = en))) showSettingFailure()
                                            },
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // SECTION 3: NIGHT LIGHT (SCHEDULE + APP TRIGGER)
        item {
            SectionHeader(title = stringResource(R.string.display_night_light))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP, isActive = nightLightConfig.isCurrentlyOn == true) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.display_night_light), fontWeight = FontWeight.SemiBold) },
                        supportingContent = if (nightLightConfig.isCurrentlyOn == null) {
                            { Text(stringResource(R.string.system_setting_unknown)) }
                        } else null,
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.NightlightRound,
                                isChecked = nightLightConfig.isCurrentlyOn == true,
                            )
                        },
                        trailingContent = {
                            val observed = nightLightConfig.isCurrentlyOn
                            val onSet: (Boolean) -> Unit = { on ->
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                manager.setNightLightActivated(on) { confirmed -> if (!confirmed) showSettingFailure() }
                            }
                            if (observed != null) {
                                CleanSwitch(checked = observed, onCheckedChange = onSet)
                            } else {
                                Column {
                                    TextButton(onClick = { onSet(true) }) { Text(stringResource(R.string.system_setting_enable)) }
                                    TextButton(onClick = { onSet(false) }) { Text(stringResource(R.string.system_setting_disable)) }
                                }
                            }
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    SliderSettingItem(
                        label = stringResource(R.string.display_night_light_warmth),
                        value = nightLightConfig.intensityPercent.toFloat(),
                        unit = "%",
                        valueRange = 0f..100f,
                        onValueChange = { pct ->
                            manager.setNightLightIntensity(pct.roundToInt()) { confirmed -> if (!confirmed) showSettingFailure() }
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE, isActive = nightLightConfig.scheduleEnabled) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Text(
                                    stringResource(R.string.display_custom_routine),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            leadingContent = {
                                CookieIconBox(
                                    icon = Icons.Default.Alarm,
                                    isChecked = nightLightConfig.scheduleEnabled,
                                )
                            },
                            trailingContent = {
                                CleanSwitch(
                                    checked = nightLightConfig.scheduleEnabled,
                                    onCheckedChange = { sched ->
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        manager.updateNightLightConfig { it.copy(scheduleEnabled = sched) }
                                    },
                                )
                            },
                        )

                        if (nightLightConfig.scheduleEnabled) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        TimePickerDialog(
                                            context,
                                            { _, h, m ->
                                                manager.updateNightLightConfig { it.copy(startHour = h, startMinute = m) }
                                            },
                                            nightLightConfig.startHour,
                                            nightLightConfig.startMinute,
                                            true,
                                        ).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(
                                        stringResource(
                                            R.string.display_start_time,
                                            formatTime24(nightLightConfig.startHour, nightLightConfig.startMinute),
                                        ),
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        TimePickerDialog(
                                            context,
                                            { _, h, m ->
                                                manager.updateNightLightConfig { it.copy(endHour = h, endMinute = m) }
                                            },
                                            nightLightConfig.endHour,
                                            nightLightConfig.endMinute,
                                            true,
                                        ).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(
                                        stringResource(
                                            R.string.display_end_time,
                                            formatTime24(nightLightConfig.endHour, nightLightConfig.endMinute),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                val appsTriggerOn = nightLightConfig.turnOnForAppsEnabled
                SettingsCardItem(
                    position = if (appsTriggerOn) GroupPosition.MIDDLE else GroupPosition.BOTTOM,
                    isActive = appsTriggerOn,
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.display_turn_on_apps), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.Apps,
                                isChecked = nightLightConfig.turnOnForAppsEnabled,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = nightLightConfig.turnOnForAppsEnabled,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    manager.updateNightLightConfig { it.copy(turnOnForAppsEnabled = enabled) }
                                },
                            )
                        },
                    )
                }

                if (appsTriggerOn) {
                    SettingsCardItem(position = GroupPosition.BOTTOM) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { showNightLightAppsSheet = true },
                            headlineContent = {
                                Text(
                                    stringResource(R.string.display_select_trigger_apps),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            leadingContent = {
                                CookieIconBox(icon = Icons.Default.Tune)
                            },
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                    contentDescription = stringResource(R.string.cd_select_apps),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                )
                            },
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(title = stringResource(R.string.section_screen_lock_display))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP, isActive = aodEnabled == true) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.display_aod), fontWeight = FontWeight.SemiBold) },
                        supportingContent = {
                            Text(
                                text = if (aodEnabled == null) stringResource(R.string.system_setting_unknown) else stringResource(R.string.display_aod_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.Smartphone,
                                isChecked = aodEnabled == true,
                            )
                        },
                        trailingContent = {
                            val observed = aodEnabled
                            val onSet: (Boolean) -> Unit = { enabled ->
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                manager.setAlwaysOnDisplay(enabled) { confirmed ->
                                    aodEnabled = manager.isAlwaysOnDisplayEnabled()
                                    if (!confirmed) showSettingFailure()
                                }
                            }
                            if (observed != null) {
                                CleanSwitch(checked = observed, onCheckedChange = onSet)
                            } else {
                                Column {
                                    TextButton(onClick = { onSet(true) }) { Text(stringResource(R.string.system_setting_enable)) }
                                    TextButton(onClick = { onSet(false) }) { Text(stringResource(R.string.system_setting_disable)) }
                                }
                            }
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.BOTTOM) {
                    ObservedNativeSlider(
                        label = stringResource(R.string.display_screen_timeout),
                        value = closestTimeoutIndex(manager.timeoutStepsMs, timeoutMs)?.toFloat(),
                        unit = "",
                        valueRange = 0f..manager.timeoutStepsMs.lastIndex.toFloat(),
                        steps = manager.timeoutStepsMs.size - 2,
                        observedLabel = timeoutMs?.let(manager::formatTimeoutStep),
                        format = { index -> manager.formatTimeoutStep(manager.timeoutStepsMs[index.roundToInt()]) },
                        onValueChange = { index ->
                            val newIdx = index.roundToInt()
                            val requested = timeoutValueAtIndex(manager.timeoutStepsMs, newIdx)
                            if (requested != null && requested != timeoutMs) {
                                manager.setScreenTimeoutByIndex(newIdx) { confirmed ->
                                    if (confirmed) timeoutMs = requested else showSettingFailure()
                                }
                            }
                        },
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = stringResource(R.string.display_animation_scales),
                actionLabel = stringResource(R.string.action_reset_1x),
                actionIcon = Icons.Default.Refresh,
                onActionClick = { AnimationScaleSetting.entries.forEach { requestAnimationScale(it, 1.0f) } },
            )
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AnimationScaleSetting.entries.forEachIndexed { index, setting ->
                    val position = when (index) {
                        0 -> GroupPosition.TOP
                        AnimationScaleSetting.entries.lastIndex -> GroupPosition.BOTTOM
                        else -> GroupPosition.MIDDLE
                    }
                    SettingsCardItem(position = position) {
                        ObservedNativeSlider(
                            label = stringResource(setting.label),
                            value = animationScales[setting],
                            unit = "x",
                            valueRange = 0f..2.0f,
                            steps = 19,
                            onValueChange = { requestAnimationScale(setting, it) },
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(routineSnapshot == null) {
        if (routineSnapshot == null) {
            showRoutineDialog = false
            editingRoutine = null
        }
    }
    if (showRoutineDialog && routineSnapshot != null) {
        BrightnessRoutineEditorDialog(
            initialRoutine = editingRoutine,
            onDismiss = {
                showRoutineDialog = false
                editingRoutine = null
            },
            onSave = { saved ->
                if (manager.saveBrightnessRoutine(saved)) {
                    showRoutineDialog = false
                    editingRoutine = null
                } else showSettingFailure()
            },
            onDelete =
                if (editingRoutine != null) {
                    {
                        if (manager.deleteBrightnessRoutine(editingRoutine!!.id)) {
                            showRoutineDialog = false
                            editingRoutine = null
                        } else showSettingFailure()
                    }
                } else {
                    null
                },
        )
    }

    if (showNightLightAppsSheet) {
        MultiAppPickerSheet(
            title = stringResource(R.string.display_night_light_trigger_apps),
            selectedPackages = nightLightConfig.triggerApps,
            onToggleApp = { app ->
                val current = nightLightConfig.triggerApps.toMutableSet()
                if (current.contains(app.packageName)) current.remove(app.packageName) else current.add(app.packageName)
                manager.updateNightLightConfig { it.copy(triggerApps = current) }
            },
            onDismiss = { showNightLightAppsSheet = false },
        )
    }
}

/** Unknown observations never acquire a fabricated slider thumb. Manual edits remain explicit. */
@Composable
internal fun ObservedNativeSlider(
    label: String,
    value: Float?,
    unit: String,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    observedLabel: String? = null,
    format: (Float) -> String = { number ->
        if (unit == "x") String.format(Locale.US, "%.1f", number).removeSuffix(".0") + " x"
        else "${number.toInt()} $unit"
    },
    onValueChange: (Float) -> Unit,
) {
    var choosing by remember { mutableStateOf(false) }
    var draft by remember { mutableFloatStateOf(valueRange.start) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Box(
                modifier = Modifier.clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    if (value == null) stringResource(R.string.system_setting_unknown) else observedLabel ?: format(value),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (value != null) {
            Spacer(Modifier.height(8.dp))
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                modifier = Modifier.height(24.dp),
            )
        } else {
            TextButton(onClick = {
                // Initial draft is a proposed value, never an observed one.
                draft = (valueRange.start + valueRange.endInclusive) / 2f
                if (steps > 0) {
                    val increment = (valueRange.endInclusive - valueRange.start) / (steps + 1)
                    draft = valueRange.start + ((draft - valueRange.start) / increment).roundToInt() * increment
                }
                choosing = true
            }) {
                Text(stringResource(R.string.system_setting_set_value))
            }
        }
    }
    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.system_setting_new_value, format(draft)))
                    Slider(value = draft, onValueChange = { draft = it }, valueRange = valueRange, steps = steps)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    choosing = false
                    onValueChange(draft)
                }) { Text(stringResource(R.string.cd_apply_now)) }
            },
            dismissButton = {
                TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrightnessRoutineEditorDialog(
    initialRoutine: BrightnessThemeRoutine?,
    onDismiss: () -> Unit,
    onSave: (BrightnessThemeRoutine) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    var name by remember { mutableStateOf(initialRoutine?.name ?: localizedResources.getString(R.string.display_night_routine_default)) }
    var startHour by remember { mutableIntStateOf(initialRoutine?.startHour ?: 22) }
    var startMinute by remember { mutableIntStateOf(initialRoutine?.startMinute ?: 0) }
    var endHour by remember { mutableIntStateOf(initialRoutine?.endHour ?: 7) }
    var endMinute by remember { mutableIntStateOf(initialRoutine?.endMinute ?: 0) }
    var brightnessPct by remember { mutableFloatStateOf((initialRoutine?.brightnessPercent ?: 20).toFloat()) }
    var restoreBrightnessPct by remember { mutableFloatStateOf((initialRoutine?.restoreBrightnessPercent ?: 65).toFloat()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                if (initialRoutine == null) stringResource(R.string.display_new_routine) else stringResource(R.string.display_edit_routine),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.display_routine_name)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        TimePickerDialog(context, { _, h, m ->
                            startHour = h
                            startMinute = m
                        }, startHour, startMinute, true).show()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.display_start_time, formatTime24(startHour, startMinute)))
                }
                OutlinedButton(
                    onClick = {
                        TimePickerDialog(context, { _, h, m ->
                            endHour = h
                            endMinute = m
                        }, endHour, endMinute, true).show()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.display_end_time, formatTime24(endHour, endMinute)))
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            stringResource(R.string.display_routine_brightness),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text("${brightnessPct.roundToInt()}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = brightnessPct,
                        onValueChange = { brightnessPct = it },
                        valueRange = 0f..100f,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            stringResource(R.string.display_restore_brightness),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "${restoreBrightnessPct.roundToInt()}%",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Slider(
                        value = restoreBrightnessPct,
                        onValueChange = { restoreBrightnessPct = it },
                        valueRange = 0f..100f,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.action_delete), fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.action_cancel), fontWeight = FontWeight.SemiBold)
                    }
                }
                Button(
                    onClick = {
                        onSave(
                            BrightnessThemeRoutine(
                                id =
                                    initialRoutine?.id ?: java.util.UUID
                                        .randomUUID()
                                        .toString(),
                                name = name.ifBlank { localizedResources.getString(R.string.display_routine_default) },
                                enabled = initialRoutine?.enabled ?: true,
                                startHour = startHour,
                                startMinute = startMinute,
                                endHour = endHour,
                                endMinute = endMinute,
                                brightnessPercent = brightnessPct.roundToInt(),
                                themeAction = RoutineThemeAction.NO_CHANGE,
                                restoreBrightnessPercent = restoreBrightnessPct.roundToInt(),
                                restoreThemeAction = RoutineThemeAction.NO_CHANGE,
                            ),
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// =============================================================================
// 2. SOUND AND VIBRATIONS PAGE
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundAndVibrationsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val manager = remember { SystemToolsManager.getInstance(context) }

    val soundConfig by manager.soundConfig.collectAsState()
    val volumeRuleSnapshot by manager.perAppVolumeRules.collectAsState()
    val perAppRules = volumeRuleSnapshot.orEmpty()

    var grantState by remember { mutableStateOf(ShizukuHelper.readSecureSettingsGrantState(context)) }
    var showAddAppPicker by remember { mutableStateOf(false) }

    fun refreshState() {
        grantState = ShizukuHelper.readSecureSettingsGrantState(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    refreshState()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SettingsListScaffold(
        titleRes = R.string.page_sound_vibrations,
        onBack = onBack,
        modifier = modifier,
        bottomPadding = 36.dp,
    ) {
        if (grantState.showAuthorizationBanner) {
            item {
                WriteSettingsPermissionBanner(
                    canWriteSettings = true,
                    grantState = grantState,
                    requireShizukuBanner = true,
                    onRefresh = { refreshState() },
                )
            }
        }

        // SECTION 1: VOLUME ENHANCEMENTS
        item {
            SectionHeader(title = stringResource(R.string.section_volume_controls))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val fasterActive = soundConfig.fasterVolumeSwitching
                SettingsCardItem(
                    position = GroupPosition.TOP,
                    isActive = fasterActive,
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.sound_faster_volume), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.Speed,
                                isChecked = soundConfig.fasterVolumeSwitching,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = soundConfig.fasterVolumeSwitching,
                                onCheckedChange = { enabled ->
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    manager.updateSoundConfig { it.copy(fasterVolumeSwitching = enabled) }
                                },
                            )
                        },
                    )
                }

                if (fasterActive) {
                    SettingsCardItem(position = GroupPosition.MIDDLE) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                stringResource(R.string.sound_step_multiplier),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val steps =
                                    listOf(
                                        2 to stringResource(R.string.sound_step_2x),
                                        3 to stringResource(R.string.sound_step_3x),
                                    )
                                steps.forEachIndexed { idx, (mult, label) ->
                                    val isSelected = soundConfig.fasterVolumeStepSize == mult
                                    val shape = getHorizontalSegmentShape(idx, steps.size, isSelected)
                                    val bg by animateColorAsState(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        },
                                        label = "step_bg",
                                    )
                                    val fg by animateColorAsState(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        label = "step_fg",
                                    )
                                    Surface(
                                        modifier =
                                            Modifier
                                                .weight(1f)
                                                .clip(shape)
                                                .clickable {
                                                    manager.updateSoundConfig { it.copy(fasterVolumeStepSize = mult) }
                                                },
                                        shape = shape,
                                        color = bg,
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = fg,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsCardItem(
                    position = GroupPosition.BOTTOM,
                    isActive = soundConfig.disableSafeVolumeWarning,
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.sound_disable_safe_volume),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.AutoMirrored.Filled.VolumeUp,
                                isChecked = soundConfig.disableSafeVolumeWarning,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = soundConfig.disableSafeVolumeWarning,
                                onCheckedChange = { disable ->
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    manager.updateSoundConfig { it.copy(disableSafeVolumeWarning = disable) }
                                },
                            )
                        },
                    )
                }
            }
        }

        // SECTION 2: PER-APP VOLUME USING SHIZUKU
        item {
            SectionHeader(
                title = stringResource(R.string.sound_per_app_volume),
                actionLabel = stringResource(R.string.action_add_apps).takeIf { volumeRuleSnapshot != null },
                actionIcon = Icons.Default.Add,
                onActionClick = { if (volumeRuleSnapshot != null) showAddAppPicker = true },
            )
        }

        item {
            SettingsCardItem(position = GroupPosition.SINGLE, isActive = soundConfig.perAppVolumeEnabled) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(R.string.sound_enable_per_app), fontWeight = FontWeight.SemiBold) },
                    leadingContent = {
                        CookieIconBox(
                            icon = Icons.Default.Tune,
                            isChecked = soundConfig.perAppVolumeEnabled,
                        )
                    },
                    trailingContent = {
                        CleanSwitch(
                            checked = soundConfig.perAppVolumeEnabled,
                            onCheckedChange = { enabled ->
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                manager.updateSoundConfig { it.copy(perAppVolumeEnabled = enabled) }
                            },
                        )
                    },
                )
            }
        }

        item {
            if (volumeRuleSnapshot == null) {
                UnavailableAutomationRules { manager.retryPerAppVolumeRulesRead() }
            } else if (perAppRules.isEmpty()) {
                SettingsCardItem(position = GroupPosition.SINGLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.sound_no_per_app_rules),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            CookieIconBox(icon = Icons.Default.Apps)
                        },
                        trailingContent = {
                            FilledTonalButton(
                                onClick = { showAddAppPicker = true },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.action_add_apps))
                            }
                        },
                    )
                }
            } else {
                val pm = context.packageManager
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    perAppRules.forEachIndexed { idx, rule ->
                        val pos =
                            when {
                                perAppRules.size == 1 -> GroupPosition.SINGLE
                                idx == 0 -> GroupPosition.TOP
                                idx == perAppRules.size - 1 -> GroupPosition.BOTTOM
                                else -> GroupPosition.MIDDLE
                            }
                        val appIcon =
                            remember(rule.packageName) {
                                runCatching {
                                    InstalledAppCatalog.drawableToBitmap(pm.getApplicationIcon(rule.packageName))
                                }.getOrNull()
                            }

                        SettingsCardItem(position = pos, isActive = rule.enabled) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (appIcon != null) {
                                        Image(
                                            bitmap = appIcon.asImageBitmap(),
                                            contentDescription = rule.appLabel,
                                            modifier = Modifier.size(36.dp),
                                        )
                                    } else {
                                        CookieIconBox(icon = Icons.Default.Apps)
                                    }

                                    Text(
                                        text = rule.appLabel,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )

                                    Box(
                                        modifier =
                                            Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text =
                                                if (rule.volumePercent ==
                                                    0
                                                ) {
                                                    stringResource(R.string.sound_muted)
                                                } else {
                                                    "${rule.volumePercent}%"
                                                },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val newPct = if (rule.volumePercent == 0) 70 else 0
                                            manager.savePerAppVolumeRule(rule.copy(volumePercent = newPct))
                                        },
                                    ) {
                                        Icon(
                                            imageVector =
                                                if (rule.volumePercent ==
                                                    0
                                                ) {
                                                    Icons.AutoMirrored.Filled.VolumeOff
                                                } else {
                                                    Icons.AutoMirrored.Filled.VolumeUp
                                                },
                                            contentDescription = stringResource(R.string.cd_toggle_mute),
                                            tint =
                                                if (rule.volumePercent ==
                                                    0
                                                ) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                },
                                        )
                                    }

                                    IconButton(
                                        onClick = { manager.deletePerAppVolumeRule(rule.packageName) },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.cd_delete_rule),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                Slider(
                                    value = rule.volumePercent.toFloat(),
                                    onValueChange = { newVal ->
                                        manager.savePerAppVolumeRule(rule.copy(volumePercent = newVal.roundToInt()))
                                    },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(28.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(volumeRuleSnapshot == null) {
        if (volumeRuleSnapshot == null) showAddAppPicker = false
    }
    if (showAddAppPicker && volumeRuleSnapshot != null) {
        val selectedPkgs =
            remember(perAppRules) {
                perAppRules.map { it.packageName }.toSet()
            }
        MultiAppPickerSheet(
            title = stringResource(R.string.sound_select_apps_title),
            selectedPackages = selectedPkgs,
            onToggleApp = { app ->
                if (selectedPkgs.contains(app.packageName)) {
                    manager.deletePerAppVolumeRule(app.packageName)
                } else {
                    val accepted = manager.savePerAppVolumeRule(
                        PerAppVolumeRule(
                            packageName = app.packageName,
                            appLabel = app.label,
                            volumePercent = 75,
                            enabled = true,
                        ),
                    )
                    if (accepted && !soundConfig.perAppVolumeEnabled) {
                        manager.updateSoundConfig { it.copy(perAppVolumeEnabled = true) }
                    }
                }
            },
            onDismiss = { showAddAppPicker = false },
        )
    }
}


@Composable
internal fun UnavailableAutomationRules(onRetry: () -> Unit) {
    SettingsCardItem(position = GroupPosition.SINGLE) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text(stringResource(R.string.automation_rules_unavailable)) },
            trailingContent = {
                TextButton(onClick = onRetry) { Text(stringResource(R.string.automation_rules_retry)) }
            },
        )
    }
}

// =============================================================================
// 3. DEVICE INFO TAB CONTENT
// =============================================================================

private fun formatBytesToGb(bytes: Long): String {
    val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f GB", gb)
}

private fun formatUptime(ms: Long): String {
    val totalMinutes = ms / 60_000
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes % (24 * 60)) / 60
    val minutes = totalMinutes % 60
    return buildString {
        if (days > 0) append("${days}d ")
        if (hours > 0 || days > 0) append("${hours}h ")
        append("${minutes}m")
    }
}

@Composable
fun DeviceInfoTabContent(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
) {
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val view = LocalView.current

    val manufacturer =
        remember {
            Build.MANUFACTURER.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
    val brand =
        remember {
            Build.BRAND.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
    val model = remember { Build.MODEL }
    val deviceName =
        remember {
            val globalName =
                runCatching {
                    Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
                }.getOrNull()
            val secureBtName =
                runCatching {
                    Settings.Secure.getString(context.contentResolver, "bluetooth_name")
                }.getOrNull()
            val raw =
                when {
                    !globalName.isNullOrBlank() -> globalName
                    !secureBtName.isNullOrBlank() -> secureBtName
                    model.startsWith(manufacturer, ignoreCase = true) -> model
                    else -> "$manufacturer $model"
                }
            raw.trim()
        }
    val deviceCodename = remember { Build.DEVICE }
    val product = remember { Build.PRODUCT }
    val hardware =
        remember {
            val soc =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.SOC_MODEL != Build.UNKNOWN) {
                    Build.SOC_MODEL
                } else {
                    null
                }
            listOfNotNull(soc, Build.HARDWARE, Build.BOARD).distinct().joinToString(" • ")
        }
    val androidVersion = remember { "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" }
    val securityPatch =
        remember {
            Build.VERSION.SECURITY_PATCH.ifBlank { "Unknown" }
        }
    val buildDisplay = remember { Build.DISPLAY }
    val abiList = remember { Build.SUPPORTED_ABIS.joinToString(", ") }
    val kernelVersion = remember { System.getProperty("os.version") ?: "Unknown" }

    // Memory (RAM)
    val memInfo =
        remember {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val info = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(info)
            info
        }
    val totalRam = memInfo.totalMem.coerceAtLeast(1L)
    val availRam = memInfo.availMem.coerceAtLeast(0L)
    val usedRam = (totalRam - availRam).coerceAtLeast(0L)
    val ramFraction = (usedRam.toFloat() / totalRam.toFloat()).coerceIn(0f, 1f)

    // Internal Storage
    val storageStats =
        remember {
            runCatching {
                val stat = StatFs(Environment.getDataDirectory().path)
                val total = stat.totalBytes.coerceAtLeast(1L)
                val free = stat.availableBytes.coerceAtLeast(0L)
                val used = (total - free).coerceAtLeast(0L)
                Triple(used, total, free)
            }.getOrElse { Triple(0L, 1L, 0L) }
        }
    val usedStorage = storageStats.first
    val totalStorage = storageStats.second
    val freeStorage = storageStats.third
    val storageFraction = (usedStorage.toFloat() / totalStorage.toFloat()).coerceIn(0f, 1f)

    // Display Info
    val displaySummary =
        remember {
            val dm = context.resources.displayMetrics
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

            @Suppress("DEPRECATION")
            val refreshRate = wm?.defaultDisplay?.refreshRate?.roundToInt() ?: 60
            "${dm.widthPixels} × ${dm.heightPixels} px • ${dm.densityDpi} dpi • $refreshRate Hz"
        }

    // Battery Info
    val batterySummary =
        remember {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
            val tempC = tempTenths / 10f
            val stateLabel = if (isCharging) "Charging" else "Discharging"
            "$pct% ($stateLabel) • ${String.format(Locale.US, "%.1f°C", tempC)}"
        }

    val uptimeText = remember { formatUptime(SystemClock.elapsedRealtime()) }

    fun copyInfo(
        label: String,
        value: String,
    ) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        runCatching {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cb?.setPrimaryClip(ClipData.newPlainText(label, value))
            Toast.makeText(context, localizedResources.getString(R.string.toast_copied, label), Toast.LENGTH_SHORT).show()
        }
    }

    val deviceInfoScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 6
        }
    }

    ProgressiveTopBlurBox(
        isScrolled = deviceInfoScrolled,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // BIG SCROLLING DEVICE NAME HEADER AT TOP
            item {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 18.dp, bottom = 6.dp, start = 4.dp, end = 4.dp),
                ) {
                    Text(
                        text = deviceName,
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .basicMarquee(iterations = Int.MAX_VALUE),
                    )
                }
            }

            // SECTION 1: STORAGE & MEMORY
            item {
                SectionHeader(title = stringResource(R.string.section_storage_memory))
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SettingsCardItem(position = GroupPosition.TOP) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        copyInfo(
                                            localizedResources.getString(R.string.info_memory),
                                            "${formatBytesToGb(usedRam)} / ${formatBytesToGb(totalRam)}",
                                        )
                                    }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CookieIconBox(icon = Icons.Default.Memory)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.info_memory), fontWeight = FontWeight.SemiBold)
                                    Text(
                                        stringResource(
                                            R.string.info_ram_usage,
                                            formatBytesToGb(usedRam),
                                            formatBytesToGb(totalRam),
                                            formatBytesToGb(availRam),
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Box(
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "${(ramFraction * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { ramFraction },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }

                    SettingsCardItem(position = GroupPosition.BOTTOM) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        copyInfo(
                                            localizedResources.getString(R.string.info_internal_storage),
                                            "${formatBytesToGb(usedStorage)} / ${formatBytesToGb(totalStorage)}",
                                        )
                                    }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CookieIconBox(icon = Icons.Default.Storage)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.info_internal_storage), fontWeight = FontWeight.SemiBold)
                                    Text(
                                        stringResource(
                                            R.string.info_storage_usage,
                                            formatBytesToGb(usedStorage),
                                            formatBytesToGb(totalStorage),
                                            formatBytesToGb(freeStorage),
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Box(
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "${(storageFraction * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { storageFraction },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }
                }
            }

            // SECTION 2: DEVICE IDENTITY
            item {
                SectionHeader(title = stringResource(R.string.section_device))
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    DeviceInfoRowCard(
                        position = GroupPosition.TOP,
                        icon = Icons.Default.Business,
                        label = stringResource(R.string.info_manufacturer),
                        value = "$manufacturer ($brand)",
                        onClick = { copyInfo(localizedResources.getString(R.string.info_manufacturer), "$manufacturer ($brand)") },
                    )
                    DeviceInfoRowCard(
                        position = GroupPosition.MIDDLE,
                        icon = Icons.Default.Smartphone,
                        label = stringResource(R.string.info_model),
                        value = "$model ($deviceCodename / $product)",
                        onClick = { copyInfo(localizedResources.getString(R.string.info_model), "$model ($deviceCodename)") },
                    )
                    DeviceInfoRowCard(
                        position = GroupPosition.MIDDLE,
                        icon = Icons.Default.DeveloperBoard,
                        label = stringResource(R.string.info_hardware),
                        value = hardware,
                        onClick = { copyInfo(localizedResources.getString(R.string.info_hardware), hardware) },
                    )
                    DeviceInfoRowCard(
                        position = GroupPosition.MIDDLE,
                        icon = Icons.Default.FitScreen,
                        label = stringResource(R.string.info_display),
                        value = displaySummary,
                        onClick = { copyInfo(localizedResources.getString(R.string.info_display), displaySummary) },
                    )
                    DeviceInfoRowCard(
                        position = GroupPosition.BOTTOM,
                        icon = Icons.Default.BatteryStd,
                        label = stringResource(R.string.info_battery),
                        value = batterySummary,
                        onClick = { copyInfo(localizedResources.getString(R.string.info_battery), batterySummary) },
                    )
                }
            }

            // SECTION 3: ANDROID & SYSTEM
            item {
                SectionHeader(title = stringResource(R.string.section_android_system))
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    DeviceInfoRowCard(
                        position = GroupPosition.TOP,
                        icon = Icons.Default.Android,
                        label = stringResource(R.string.info_android_version),
                        value = androidVersion,
                        onClick = { copyInfo(localizedResources.getString(R.string.info_android_version), androidVersion) },
                    )
                    DeviceInfoRowCard(
                        position = GroupPosition.MIDDLE,
                        icon = Icons.Default.Security,
                        label = stringResource(R.string.info_security_patch),
                        value = securityPatch,
                        onClick = { copyInfo(localizedResources.getString(R.string.info_security_patch), securityPatch) },
                    )
                    DeviceInfoRowCard(
                        position = GroupPosition.MIDDLE,
                        icon = Icons.Default.Build,
                        label = stringResource(R.string.info_build_number),
                        value = buildDisplay,
                        onClick = { copyInfo(localizedResources.getString(R.string.info_build_number), buildDisplay) },
                    )
                    DeviceInfoRowCard(
                        position = GroupPosition.MIDDLE,
                        icon = Icons.Default.Code,
                        label = stringResource(R.string.info_cpu_kernel),
                        value = "$abiList • Linux $kernelVersion",
                        onClick = { copyInfo(localizedResources.getString(R.string.info_arch_kernel), "$abiList • Linux $kernelVersion") },
                    )
                    DeviceInfoRowCard(
                        position = GroupPosition.BOTTOM,
                        icon = Icons.Default.Schedule,
                        label = stringResource(R.string.info_uptime),
                        value = uptimeText,
                        onClick = { copyInfo(localizedResources.getString(R.string.info_uptime), uptimeText) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceInfoRowCard(
    position: GroupPosition,
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    SettingsCardItem(position = position) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(onClick = onClick),
            headlineContent = {
                Text(label, fontWeight = FontWeight.SemiBold)
            },
            supportingContent = {
                Text(
                    value,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            leadingContent = {
                CookieIconBox(icon = icon)
            },
        )
    }
}
