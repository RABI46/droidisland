package com.droidisland.app.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.model.CutoutMode
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.ui.components.SliderSettingItem
import com.droidisland.app.ui.components.getHorizontalSegmentShape
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DimensionsPage(
    settings: IslandSettings,
    onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    SettingsListScaffold(
        titleRes = R.string.island_dimensions,
        onBack = onBack,
        modifier = modifier,
    ) {
        item {
            CameraAlignment(settings) { placement ->
                onUpdateSettings {
                    it.copy(
                        cutoutMode = placement.mode,
                        horizontalOffsetDp = placement.offsetX,
                        topOffsetDp = placement.top,
                    )
                }
            }
        }
        item {
            CutoutPositionSelectorCard(
                selectedMode = settings.cutoutMode,
                onSelectMode = { mode ->
                    onUpdateSettings { it.copy(cutoutMode = mode) }
                },
            )
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP) {
                    Column {
                        SliderSettingItem(
                            label = stringResource(R.string.dim_width),
                            value = settings.widthDp.toFloat(),
                            unit = "dp",
                            valueRange = 50f..260f,
                            onValueChange = { onUpdateSettings { s -> s.copy(widthDp = it.roundToInt()) } },
                        )
                        if (settings.showDualActivityInCompact) {
                            Text(
                                stringResource(R.string.multi_activity_width_hint),
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    SliderSettingItem(
                        label = stringResource(R.string.dim_height),
                        value = settings.heightDp.toFloat(),
                        unit = "dp",
                        valueRange = 12f..56f,
                        onValueChange = { onUpdateSettings { s -> s.copy(heightDp = it.roundToInt()) } },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    SliderSettingItem(
                        label = stringResource(R.string.dim_corner_radius),
                        value = settings.cornerRadiusDp.toFloat(),
                        unit = "dp",
                        valueRange = 10f..28f,
                        onValueChange = { onUpdateSettings { s -> s.copy(cornerRadiusDp = it.roundToInt()) } },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    SliderSettingItem(
                        label = stringResource(R.string.dim_top_offset),
                        value = settings.topOffsetDp.toFloat(),
                        unit = "dp",
                        valueRange = 0f..60f,
                        onValueChange = { onUpdateSettings { s -> s.copy(topOffsetDp = it.roundToInt()) } },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    SliderSettingItem(
                        label = stringResource(R.string.dim_horizontal_offset),
                        value = settings.horizontalOffsetDp.toFloat(),
                        unit = "dp",
                        valueRange = -50f..50f,
                        onValueChange = { onUpdateSettings { s -> s.copy(horizontalOffsetDp = it.roundToInt()) } },
                    )
                }

                SettingsCardItem(position = GroupPosition.BOTTOM) {
                    SliderSettingItem(
                        label = stringResource(R.string.dim_expanded_scale),
                        value = settings.expandedScale,
                        unit = "x",
                        valueRange = 0.8f..1.3f,
                        steps = 5,
                        onValueChange = { onUpdateSettings { s -> s.copy(expandedScale = (it * 10).roundToInt() / 10f) } },
                    )
                }
            }
        }
    }
}

@Composable
fun CutoutPositionSelectorCard(
    selectedMode: CutoutMode,
    onSelectMode: (CutoutMode) -> Unit,
) {
    SettingsCardItem(position = GroupPosition.SINGLE) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.cutout_position),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val modes =
                    listOf(
                        CutoutMode.CENTER to stringResource(R.string.option_center),
                        CutoutMode.LEFT to stringResource(R.string.option_left),
                        CutoutMode.RIGHT to stringResource(R.string.option_right),
                        CutoutMode.TEARDROP to stringResource(R.string.cutout_teardrop),
                    )
                modes.forEachIndexed { index, (mode, label) ->
                    val isSelected = selectedMode == mode
                    CutoutPositionOptionButton(
                        label = label,
                        mode = mode,
                        isSelected = isSelected,
                        shape = getHorizontalSegmentShape(index, modes.size, isSelected),
                        onClick = { onSelectMode(mode) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CutoutPositionOptionButton(
    label: String,
    mode: CutoutMode,
    isSelected: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue =
            if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            },
        label = "cutoutBtnBg",
    )
    val contentColor by animateColorAsState(
        targetValue =
            if (isSelected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        label = "cutoutBtnContent",
    )
    val bezelStrokeColor =
        if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        }
    val cutoutDotColor =
        if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
        }

    Surface(
        onClick = onClick,
        modifier =
            modifier
                .height(92.dp)
                .clip(shape),
        shape = shape,
        color = containerColor,
        border = null,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = 12.dp, bottom = 10.dp, start = 6.dp, end = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Minimalist top phone bezel glyph with cutout position
            androidx.compose.foundation.Canvas(
                modifier =
                    Modifier
                        .width(64.dp)
                        .height(40.dp),
            ) {
                val strokePx = 1.7.dp.toPx()
                val cornerPx = 11.dp.toPx()
                val padX = 4.dp.toPx()
                val topY = 4.dp.toPx()
                val bottomY = size.height
                val leftX = padX
                val rightX = size.width - padX

                val bezelOutlinePath =
                    androidx.compose.ui.graphics.Path().apply {
                        moveTo(leftX, bottomY)
                        lineTo(leftX, topY + cornerPx)
                        quadraticTo(leftX, topY, leftX + cornerPx, topY)
                        lineTo(rightX - cornerPx, topY)
                        quadraticTo(rightX, topY, rightX, topY + cornerPx)
                        lineTo(rightX, bottomY)
                    }
                drawPath(
                    path = bezelOutlinePath,
                    color = bezelStrokeColor,
                    style =
                        androidx.compose.ui.graphics.drawscope.Stroke(
                            width = strokePx,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round,
                        ),
                )

                val centerX = size.width / 2f
                val holeY = topY + 10.dp.toPx()
                val holeRadius = 3.5.dp.toPx()
                when (mode) {
                    CutoutMode.CENTER -> {
                        drawCircle(
                            color = cutoutDotColor,
                            radius = holeRadius,
                            center =
                                androidx.compose.ui.geometry
                                    .Offset(centerX, holeY),
                        )
                    }

                    CutoutMode.LEFT -> {
                        drawCircle(
                            color = cutoutDotColor,
                            radius = holeRadius,
                            center =
                                androidx.compose.ui.geometry
                                    .Offset(leftX + 12.dp.toPx(), holeY),
                        )
                    }

                    CutoutMode.RIGHT -> {
                        drawCircle(
                            color = cutoutDotColor,
                            radius = holeRadius,
                            center =
                                androidx.compose.ui.geometry
                                    .Offset(rightX - 12.dp.toPx(), holeY),
                        )
                    }

                    CutoutMode.TEARDROP -> {
                        val dropR = 6.dp.toPx()
                        val earR = 4.dp.toPx()
                        val dropBottomY = topY + dropR * 1.45f
                        val teardropPath =
                            androidx.compose.ui.graphics.Path().apply {
                                moveTo(centerX - dropR - earR, topY)
                                quadraticTo(
                                    centerX - dropR,
                                    topY,
                                    centerX - dropR * 0.88f,
                                    topY + dropR * 0.55f,
                                )
                                cubicTo(
                                    centerX - dropR * 0.65f,
                                    dropBottomY,
                                    centerX + dropR * 0.65f,
                                    dropBottomY,
                                    centerX + dropR * 0.88f,
                                    topY + dropR * 0.55f,
                                )
                                quadraticTo(
                                    centerX + dropR,
                                    topY,
                                    centerX + dropR + earR,
                                    topY,
                                )
                                close()
                            }
                        drawPath(path = teardropPath, color = cutoutDotColor)
                    }
                }
            }

            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
