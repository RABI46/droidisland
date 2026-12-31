package com.droidisland.app.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.island.islandSurface
import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.theme.ISLAND_FONTS
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.ui.components.SliderSettingItem
import com.droidisland.app.ui.components.getHorizontalSegmentShape
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearancePage(
    settings: IslandSettings,
    onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
    onNavigateToMediaPlayer: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var showFontDialog by remember { mutableStateOf(false) }

    if (showFontDialog) {
        val fontSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFontDialog = false },
            sheetState = fontSheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.select_font),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                ISLAND_FONTS.forEach { fontOption ->
                    val isSelected = (settings.fontKey == fontOption.key) || (settings.fontKey.isBlank() && fontOption.key == "DEFAULT")
                    Surface(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onUpdateSettings { it.copy(fontKey = fontOption.key) }
                                    showFontDialog = false
                                },
                        shape = RoundedCornerShape(16.dp),
                        color =
                            if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(
                                    alpha = 0.45f,
                                )
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = fontOption.name,
                                fontFamily = fontOption.family,
                                fontSize = 16.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    onUpdateSettings { it.copy(fontKey = fontOption.key) }
                                    showFontDialog = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    SettingsListScaffold(
        titleRes = R.string.island_visuals,
        onBack = onBack,
        modifier = modifier,
    ) {
        item {
            com.droidisland.app.theme
                .ThemeAppearanceCard()
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val isGlass = settings.designLanguage == DesignLanguage.GLASS
                SettingsCardItem(
                    position = if (isGlass) GroupPosition.TOP else GroupPosition.SINGLE,
                    isActive = false,
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                    ) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(stringResource(R.string.design_language), fontWeight = FontWeight.SemiBold)
                                    if (settings.designLanguage == DesignLanguage.GLASS) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                            contentColor = MaterialTheme.colorScheme.primary,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.badge_experimental),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Default.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        )

                        // 3-way Segmented Control (3 separate buttons with list-item style rounding)
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            val languages =
                                listOf(
                                    DesignLanguage.MATERIAL3,
                                    DesignLanguage.DROIDBUBBLE,
                                    DesignLanguage.GLASS,
                                )
                            languages.forEachIndexed { index, lang ->
                                val isSelected = settings.designLanguage == lang
                                val shape = getHorizontalSegmentShape(index, languages.size, isSelected)
                                val backgroundColor by animateColorAsState(
                                    targetValue =
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        },
                                    label = "lang_bg",
                                )
                                val contentColor by animateColorAsState(
                                    targetValue =
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    label = "lang_text",
                                )

                                Surface(
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .clip(shape)
                                            .clickable {
                                                onUpdateSettings {
                                                    it.copy(
                                                        designLanguage = lang,
                                                        showOutline =
                                                            if (lang ==
                                                                DesignLanguage.MATERIAL3
                                                            ) {
                                                                false
                                                            } else {
                                                                it.showOutline
                                                            },
                                                    )
                                                }
                                            },
                                    shape = shape,
                                    color = backgroundColor,
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text =
                                                when (lang) {
                                                    DesignLanguage.DROIDBUBBLE -> stringResource(R.string.app_name)
                                                    DesignLanguage.GLASS -> stringResource(R.string.design_language_glass)
                                                    DesignLanguage.MATERIAL3 -> stringResource(R.string.design_language_material3)
                                                },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = contentColor,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            stringResource(R.string.section_preview),
                            modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(70.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.horizontalGradient(listOf(Color(0xFF43505A), Color(0xFF90999F)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            val previewHeight = settings.heightDp.dp.coerceIn(24.dp, 56.dp)
                            val previewShape = RoundedCornerShape(settings.cornerRadiusDp.dp.coerceAtMost(previewHeight / 2))
                            Box(
                                modifier =
                                    Modifier
                                        .width(settings.widthDp.dp.coerceIn(50.dp, 260.dp))
                                        .height(previewHeight)
                                        .clip(previewShape)
                                        .islandSurface(settings, previewShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("02:45", color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                }

                if (isGlass) {
                    SettingsCardItem(position = GroupPosition.BOTTOM, isActive = false) {
                        SliderSettingItem(
                            label = stringResource(R.string.opacity),
                            value = settings.glassOpacity.toFloat(),
                            unit = "%",
                            valueRange = 0f..100f,
                            onValueChange = { onUpdateSettings { s -> s.copy(glassOpacity = it.roundToInt()) } },
                        )
                    }
                }
            }
        }

        // Font Picker moved directly below Design Language
        item {
            SettingsCardItem(position = GroupPosition.SINGLE) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { showFontDialog = true },
                    headlineContent = { Text(stringResource(R.string.change_font), fontWeight = FontWeight.SemiBold) },
                    supportingContent = {
                        val systemDefaultFont = stringResource(R.string.font_system_default)
                        val currentFontName =
                            remember(settings.fontKey, systemDefaultFont) {
                                ISLAND_FONTS.firstOrNull { it.key == settings.fontKey }?.name ?: systemDefaultFont
                            }
                        Text(
                            currentFontName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    leadingContent = {
                        CookieIconBox(icon = Icons.Default.FontDownload)
                    },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = stringResource(R.string.change_font),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }

        if (settings.designLanguage != DesignLanguage.MATERIAL3) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val outlineActive = settings.showOutline
                    SettingsCardItem(
                        position = if (outlineActive) GroupPosition.TOP else GroupPosition.SINGLE,
                        isActive = outlineActive,
                    ) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Text(
                                    stringResource(R.string.island_outline),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Default.CropSquare,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingContent = {
                                CleanSwitch(
                                    checked = settings.showOutline,
                                    onCheckedChange = { show ->
                                        onUpdateSettings { it.copy(showOutline = show) }
                                    },
                                )
                            },
                        )
                    }

                    if (outlineActive) {
                        SettingsCardItem(position = GroupPosition.BOTTOM) {
                            SliderSettingItem(
                                label = stringResource(R.string.outline_thickness),
                                value = settings.outlineThicknessDp,
                                unit = "dp",
                                valueRange = 0.5f..4.0f,
                                onValueChange = {
                                    onUpdateSettings { s ->
                                        s.copy(outlineThicknessDp = (it * 10).roundToInt() / 10f)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP, isActive = settings.bubbleEffectEnabled) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.bubble_effect), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Icon(
                                Icons.Default.RoundedCorner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.bubbleEffectEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(bubbleEffectEnabled = enabled) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE, isActive = settings.liquidTouchEffect) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.liquid_touch_effect), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Icon(
                                Icons.Default.RoundedCorner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.liquidTouchEffect,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(liquidTouchEffect = enabled) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE, isActive = settings.showDualActivityInCompact) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.dual_activity), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Icon(
                                Icons.Default.Widgets,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.showDualActivityInCompact,
                                onCheckedChange = { showDual ->
                                    onUpdateSettings { it.copy(showDualActivityInCompact = showDual) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.BOTTOM, isActive = settings.alwaysShowPill) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.always_show_pill), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Icon(
                                Icons.Default.FitScreen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.alwaysShowPill,
                                onCheckedChange = { alwaysShow ->
                                    onUpdateSettings { it.copy(alwaysShowPill = alwaysShow) }
                                },
                            )
                        },
                    )
                }
            }
        }

        item {
            SettingsCardItem(position = GroupPosition.SINGLE) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { onNavigateToMediaPlayer() },
                    headlineContent = {
                        Text(
                            stringResource(R.string.media_player_customisation),
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    supportingContent = {
                        Text(
                            stringResource(R.string.media_customisation_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    leadingContent = {
                        CookieIconBox(icon = Icons.Default.MusicNote)
                    },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = stringResource(R.string.cd_open_media_customisation),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }

        item {
            AnimationCurveEditor(settings = settings, onUpdateSettings = onUpdateSettings)
        }
    }
}
