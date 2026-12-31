package com.droidisland.app.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.island.IslandAnimationPreset
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SectionHeader
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.ui.components.SliderSettingItem
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneralPage(
    settings: IslandSettings,
    onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var showWeatherDialog by remember { mutableStateOf(false) }
    var weatherCityInput by remember(settings.weatherCity) { mutableStateOf(settings.weatherCity) }

    if (showWeatherDialog) {
        val weatherSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showWeatherDialog = false },
            sheetState = weatherSheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.weather_location),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.weather_location_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = weatherCityInput,
                    onValueChange = { weatherCityInput = it },
                    label = { Text(stringResource(R.string.weather_city_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { showWeatherDialog = false },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            onUpdateSettings { it.copy(weatherCity = weatherCityInput.trim()) }
                            showWeatherDialog = false
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    SettingsListScaffold(
        titleRes = R.string.page_behaviour,
        onBack = onBack,
        modifier = modifier,
    ) {
        // SECTION: DISPLAY & BEHAVIOR
        item {
            SectionHeader(title = stringResource(R.string.section_display_behaviour))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.privacy_overlays_hidden_locked)) },
                        leadingContent = { Icon(Icons.Default.Lock, contentDescription = null) },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE, isActive = settings.showInLandscape) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.behaviour_show_landscape),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Default.ScreenRotation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.showInLandscape,
                                onCheckedChange = { inLandscape ->
                                    onUpdateSettings { it.copy(showInLandscape = inLandscape) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.BOTTOM, isActive = settings.swapActivitiesOnSwipe) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.behaviour_swipe_swap), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Icon(
                                Icons.Default.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.swapActivitiesOnSwipe,
                                onCheckedChange = { swapEnabled ->
                                    onUpdateSettings { it.copy(swapActivitiesOnSwipe = swapEnabled) }
                                },
                            )
                        },
                    )
                }
            }
        }

        // SECTION: INTERACTION & FEEDBACK
        item {
            SectionHeader(title = stringResource(R.string.section_interaction_feedback))
        }

        item {
            SettingsCardItem(position = GroupPosition.SINGLE, isActive = settings.hapticsEnabled) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(R.string.behaviour_haptic), fontWeight = FontWeight.SemiBold) },
                    leadingContent = {
                        Icon(Icons.Default.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    trailingContent = {
                        CleanSwitch(
                            checked = settings.hapticsEnabled,
                            onCheckedChange = { haptics ->
                                onUpdateSettings { it.copy(hapticsEnabled = haptics) }
                            },
                        )
                    },
                )
            }
        }

        // SECTION: NOTIFICATIONS
        item {
            SectionHeader(title = stringResource(R.string.nav_notifications))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP, isActive = settings.autoDismissNotifications) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.behaviour_auto_dismiss),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.autoDismissNotifications,
                                onCheckedChange = { autoDismiss ->
                                    onUpdateSettings { it.copy(autoDismissNotifications = autoDismiss) }
                                },
                            )
                        },
                    )
                }

                if (settings.autoDismissNotifications) {
                    SettingsCardItem(position = GroupPosition.MIDDLE) {
                        SliderSettingItem(
                            label = stringResource(R.string.behaviour_auto_dismiss_duration),
                            value = settings.notificationAutoDismissSeconds.toFloat(),
                            unit = "s",
                            valueRange = 1f..10f,
                            steps = 8,
                            onValueChange = { seconds ->
                                onUpdateSettings { it.copy(notificationAutoDismissSeconds = seconds.roundToInt().coerceIn(1, 10)) }
                            },
                        )
                    }
                }

                SettingsCardItem(position = GroupPosition.BOTTOM) {
                    SliderSettingItem(
                        label = stringResource(R.string.behaviour_max_lines),
                        value = settings.notificationMaxLines.toFloat(),
                        unit = "lines",
                        valueRange = 1f..6f,
                        steps = 4,
                        onValueChange = { lines ->
                            onUpdateSettings { it.copy(notificationMaxLines = lines.roundToInt().coerceIn(1, 6)) }
                        },
                    )
                }
            }
        }

        // SECTION: SERVICES & FEATURES
        item {
            SectionHeader(title = stringResource(R.string.section_services_features))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP, isActive = settings.dismissMediaOnPause) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.behaviour_dismiss_media),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.dismissMediaOnPause,
                                onCheckedChange = { dismiss ->
                                    onUpdateSettings { it.copy(dismissMediaOnPause = dismiss) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.BOTTOM) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier =
                            Modifier.clickable {
                                weatherCityInput = settings.weatherCity
                                showWeatherDialog = true
                            },
                        headlineContent = {
                            Text(
                                if (settings.weatherCity.isBlank()) {
                                    stringResource(
                                        R.string.weather_location,
                                    )
                                } else {
                                    stringResource(R.string.weather_location_with_city, settings.weatherCity)
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            CookieIconBox(icon = Icons.Default.WbSunny)
                        },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = stringResource(R.string.cd_set_location),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(10.dp))
            SupportSection()
        }
    }
}

private fun springStep(
    damping: Float,
    stiffness: Float,
    t: Float,
): Float {
    val w = Math.sqrt(stiffness.toDouble())
    val z = damping.toDouble()
    return if (z < 1.0) {
        val wd = w * Math.sqrt(1.0 - z * z)
        (1.0 - Math.exp(-z * w * t) * (Math.cos(wd * t) + (z * w / wd) * Math.sin(wd * t))).toFloat()
    } else {
        (1.0 - Math.exp(-w * t) * (1.0 + w * t)).toFloat()
    }
}

@Composable
fun AnimationCurveEditor(
    settings: IslandSettings,
    onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
) {
    val targets =
        listOf(
            stringResource(R.string.anim_target_expand),
            stringResource(R.string.anim_target_appear),
            stringResource(R.string.anim_target_split),
        )
    var selected by remember { mutableStateOf(0) }
    val defaults = listOf(0.74f to 380f, 0.60f to 280f, 0.63f to 320f)
    val damping =
        when (selected) {
            0 -> settings.expandDamping
            1 -> settings.appearDamping
            else -> settings.splitDamping
        }
    val stiffness =
        when (selected) {
            0 -> settings.expandStiffness
            1 -> settings.appearStiffness
            else -> settings.splitStiffness
        }
    val isDefault = damping == defaults[selected].first && stiffness == defaults[selected].second

    fun setCurve(
        d: Float,
        k: Float,
    ) {
        onUpdateSettings {
            when (selected) {
                0 -> it.copy(expandDamping = d, expandStiffness = k)
                1 -> it.copy(appearDamping = d, appearStiffness = k)
                else -> it.copy(splitDamping = d, splitStiffness = k)
            }
        }
    }

    SettingsCardItem(position = GroupPosition.SINGLE) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Animation, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
                Text(stringResource(R.string.animation_curves), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { setCurve(defaults[selected].first, defaults[selected].second) }, enabled = !isDefault) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_reset))
                }
            }
            Spacer(Modifier.height(10.dp))

            Text(
                stringResource(R.string.anim_preset_title),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            val currentPreset = IslandAnimationPreset.selectedFor(settings)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IslandAnimationPreset.entries.forEach { preset ->
                    val name =
                        when (preset) {
                            IslandAnimationPreset.SMOOTH -> R.string.anim_preset_smooth
                            IslandAnimationPreset.SNAPPY -> R.string.anim_preset_snappy
                            IslandAnimationPreset.BOUNCY -> R.string.anim_preset_bouncy
                        }
                    FilterChip(
                        selected = currentPreset == preset,
                        onClick = { onUpdateSettings(preset::applyTo) },
                        label = { Text(stringResource(name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Text(
                stringResource(if (currentPreset == null) R.string.anim_preset_custom else R.string.anim_preset_speed_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(10.dp))

            // Expand / Appear / Split segmented buttons matching screen record & live progress cards
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                targets.forEachIndexed { i, label ->
                    val isSelected = selected == i
                    val shape =
                        when (i) {
                            0 -> {
                                RoundedCornerShape(
                                    topStart = 14.dp,
                                    bottomStart = 14.dp,
                                    topEnd = 4.dp,
                                    bottomEnd = 4.dp,
                                )
                            }

                            targets.size - 1 -> {
                                RoundedCornerShape(
                                    topStart = 4.dp,
                                    bottomStart = 4.dp,
                                    topEnd = 14.dp,
                                    bottomEnd = 14.dp,
                                )
                            }

                            else -> {
                                RoundedCornerShape(4.dp)
                            }
                        }

                    FilledTonalButton(
                        onClick = { selected = i },
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(38.dp),
                        shape = shape,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor =
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                            .copy(
                                                alpha = 0.6f,
                                            )
                                    },
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            val lineColor = MaterialTheme.colorScheme.primary
            val guideColor = MaterialTheme.colorScheme.outlineVariant
            Box(
                modifier =
                    Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)),
            ) {
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    val padX = 14.dp.toPx()
                    val padY = 22.dp.toPx()
                    val w = size.width - padX * 2
                    val h = size.height - padY * 2
                    val maxV = 1.5f
                    val dash =
                        androidx.compose.ui.graphics.PathEffect
                            .dashPathEffect(floatArrayOf(10f, 10f))
                    val targetY = padY + h * (1f - 1f / maxV)
                    drawLine(
                        guideColor,
                        androidx.compose.ui.geometry
                            .Offset(padX, targetY),
                        androidx.compose.ui.geometry
                            .Offset(padX + w, targetY),
                        strokeWidth = 1.5f,
                        pathEffect = dash,
                    )
                    val baseY = padY + h
                    drawLine(
                        guideColor,
                        androidx.compose.ui.geometry
                            .Offset(padX, baseY),
                        androidx.compose.ui.geometry
                            .Offset(padX + w, baseY),
                        strokeWidth = 1.5f,
                    )
                    val path =
                        androidx.compose.ui.graphics
                            .Path()
                    val n = 80
                    for (i in 0..n) {
                        val tt = i / n.toFloat()
                        val v = springStep(damping, stiffness, tt * 1.0f).coerceIn(0f, maxV)
                        val x = padX + w * tt
                        val y = padY + h * (1f - v / maxV)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path,
                        lineColor,
                        style =
                            androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 3.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                join = androidx.compose.ui.graphics.StrokeJoin.Round,
                            ),
                    )
                }
            }

            val bounce = ((1f - damping) / 0.7f).coerceIn(0f, 1f)
            SliderSettingItemPct(
                label = stringResource(R.string.anim_bounce),
                valueText = "${(bounce * 100).toInt()}%",
                value = bounce,
                valueRange = 0f..1f,
                onValueChange = { b -> setCurve((1f - 0.7f * b), stiffness) },
            )
            SliderSettingItemPct(
                label = stringResource(R.string.anim_snap),
                valueText = "${stiffness.toInt()}",
                value = stiffness,
                valueRange = 150f..700f,
                onValueChange = { k -> setCurve(damping, k.roundToInt().toFloat()) },
            )
            SliderSettingItemPct(
                label = stringResource(R.string.anim_speed),
                valueText = "${((settings.animationSpeed * 10).roundToInt() / 10f)}x",
                value = settings.animationSpeed,
                valueRange = 0.5f..2.0f,
                onValueChange = { onUpdateSettings { s -> s.copy(animationSpeed = (it * 10).roundToInt() / 10f) } },
            )
        }
    }
}

@Composable
private fun SliderSettingItemPct(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    valueText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange, modifier = Modifier.height(28.dp))
    }
}
