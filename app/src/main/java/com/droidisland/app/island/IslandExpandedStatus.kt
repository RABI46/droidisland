package com.droidisland.app.island

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.FpsInfo
import com.droidisland.app.model.NetworkSpeedInfo
import com.droidisland.app.model.RamInfo
import com.droidisland.app.model.WeatherInfo
import java.util.Locale

@Composable
fun CellularSignalBars(
    level: Int,
    modifier: Modifier = Modifier,
) {
    val activeLevel = level.coerceIn(0, 4)
    Row(
        modifier = modifier.height(11.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
    ) {
        val barHeights = listOf(3.5.dp, 6.dp, 8.5.dp, 11.dp)
        for (i in 0 until 4) {
            val isLit = activeLevel > i || (activeLevel == 0 && i == 0)
            Box(
                modifier =
                    Modifier
                        .width(2.5.dp)
                        .height(barHeights[i])
                        .clip(RoundedCornerShape(0.8.dp))
                        .background(if (isLit) Color.White else Color.White.copy(alpha = 0.25f)),
            )
        }
    }
}

@Composable
fun ExpandedRamView(
    ramInfo: RamInfo,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val accentColor = Color(0xFFBF5AF2)
    val iconSize = (32.dp * scale).coerceIn(26.dp, 38.dp)
    val iconGap = (12.dp * scale).coerceIn(8.dp, 16.dp)
    val numberSize = (24f * scale).coerceIn(20f, 28f).sp
    val subtitleSize = (13f * scale).coerceIn(11.5f, 15f).sp

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        val ramIconTint = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.primary else accentColor
        val ramTextColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else accentColor
        val ramSubColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFA1A1AA)
        Icon(
            imageVector = Icons.Default.Memory,
            contentDescription = stringResource(R.string.cd_ram),
            tint = ramIconTint,
            modifier = Modifier.size(iconSize),
        )

        Spacer(modifier = Modifier.width(iconGap))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "${ramInfo.usedPercent}%",
                color = ramTextColor,
                fontSize = numberSize,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
            )

            Text(
                text = String.format(Locale.US, "%.1f / %.1f GB RAM", ramInfo.usedGb, ramInfo.totalGb),
                color = ramSubColor,
                fontSize = subtitleSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ExpandedFpsView(
    fpsInfo: FpsInfo,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = LocalContext.current
    val isSmooth = fpsInfo.isSmooth
    val statusColor = if (isSmooth) Color(0xFF30D158) else Color(0xFFFFD60A)

    val iconSize = (32.dp * scale).coerceIn(26.dp, 38.dp)
    val iconGap = (12.dp * scale).coerceIn(8.dp, 16.dp)
    val numberSize = (24f * scale).coerceIn(20f, 28f).sp
    val subtitleSize = (13f * scale).coerceIn(11.5f, 15f).sp
    val circleButtonSize = (46.dp * scale).coerceIn(38.dp, 54.dp)
    val actionIconSize = (22.dp * scale).coerceIn(18.dp, 26.dp)

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val fpsIconTint = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.primary else statusColor
            val fpsTextColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else statusColor
            val fpsSubColor =
                if (designLanguage ==
                    DesignLanguage.MATERIAL3
                ) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    Color(0xFFA1A1AA)
                }
            Icon(
                imageVector = Icons.Default.Speed,
                contentDescription = stringResource(R.string.cd_fps),
                tint = fpsIconTint,
                modifier = Modifier.size(iconSize),
            )

            Spacer(modifier = Modifier.width(iconGap))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "${fpsInfo.fps}",
                    color = fpsTextColor,
                    fontSize = numberSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )

                Text(
                    text = stringResource(R.string.cd_fps),
                    color = fpsSubColor,
                    fontSize = subtitleSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }

        BouncyFilledTonalButton(
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        },
                    )
                }
                onCollapse()
            },
            modifier = Modifier.size(circleButtonSize),
            shape = if (designLanguage == DesignLanguage.MATERIAL3) M3CookieShape else CircleShape,
            contentPadding = PaddingValues(0.dp),
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor =
                        if (designLanguage ==
                            DesignLanguage.MATERIAL3
                        ) {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        } else {
                            Color(0xFFE5E5EA)
                        },
                    contentColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.Black,
                ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = stringResource(R.string.page_display_settings),
                tint = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.Black,
                modifier = Modifier.size(actionIconSize),
            )
        }
    }
}

@Composable
fun ExpandedWeatherView(
    weatherInfo: WeatherInfo,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = LocalContext.current
    val openWeatherLabel = stringResource(R.string.cd_weather)
    val weatherIcon =
        when {
            weatherInfo.condition.contains(
                "Sun",
                ignoreCase = true,
            ) || weatherInfo.condition.contains("Clear", ignoreCase = true) -> Icons.Default.WbSunny

            weatherInfo.condition.contains("Rain", ignoreCase = true) || weatherInfo.condition.contains("Drizzle", ignoreCase = true) ||
                weatherInfo.condition.contains("Shower", ignoreCase = true) -> Icons.Default.WaterDrop

            weatherInfo.condition.contains("Snow", ignoreCase = true) -> Icons.Default.AcUnit

            weatherInfo.condition.contains("Thunder", ignoreCase = true) -> Icons.Default.Bolt

            else -> Icons.Default.Cloud
        }
    val iconTint = if (weatherIcon == Icons.Default.WbSunny) Color(0xFFFFD60A) else Color(0xFF64D2FF)

    val iconSize = (32.dp * scale).coerceIn(26.dp, 38.dp)
    val iconGap = (12.dp * scale).coerceIn(8.dp, 16.dp)
    val tempSize = (24f * scale).coerceIn(20f, 28f).sp
    val subtitleSize = (13f * scale).coerceIn(11.5f, 15f).sp
    val circleButtonSize = (46.dp * scale).coerceIn(38.dp, 54.dp)
    val actionIconSize = (22.dp * scale).coerceIn(18.dp, 26.dp)

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .clickable(onClickLabel = openWeatherLabel) {
                        openWidgetShortcut(context, onCollapse) { openIslandWeather(context) }
                    }.padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val weatherIconColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.primary else iconTint
            val weatherTextColor =
                if (designLanguage ==
                    DesignLanguage.MATERIAL3
                ) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    Color(0xFFFF9F0A)
                }
            val weatherSubColor =
                if (designLanguage ==
                    DesignLanguage.MATERIAL3
                ) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    Color(0xFFA1A1AA)
                }
            Icon(
                imageVector = weatherIcon,
                contentDescription = stringResource(R.string.cd_weather),
                tint = weatherIconColor,
                modifier = Modifier.size(iconSize),
            )

            Spacer(modifier = Modifier.width(iconGap))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = weatherInfo.temperatureC?.let { "$it°C" } ?: "—",
                    color = weatherTextColor,
                    fontSize = tempSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )

                Text(
                    text =
                        if (weatherInfo.temperatureC == null) {
                            stringResource(R.string.weather_unavailable)
                        } else {
                            val time =
                                java.text.DateFormat
                                    .getDateTimeInstance(
                                        java.text.DateFormat.SHORT,
                                        java.text.DateFormat.SHORT,
                                    ).format(java.util.Date(weatherInfo.observedAtMillis))
                            val place =
                                listOf(weatherInfo.cityName, weatherInfo.condition)
                                    .filter(String::isNotBlank)
                                    .joinToString(" · ")
                            stringResource(
                                if (weatherInfo.cached) R.string.weather_last_known else R.string.weather_observed,
                                place,
                                time,
                            )
                        },
                    color = weatherSubColor,
                    fontSize = subtitleSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                )
            }
        }

        BouncyFilledTonalButton(
            onClick = {
                IslandStateManager.onRefreshWeather?.invoke()
            },
            modifier = Modifier.size(circleButtonSize),
            shape = if (designLanguage == DesignLanguage.MATERIAL3) M3CookieShape else CircleShape,
            contentPadding = PaddingValues(0.dp),
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor =
                        if (designLanguage ==
                            DesignLanguage.MATERIAL3
                        ) {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        } else {
                            Color(0xFF2C2C2E)
                        },
                    contentColor =
                        if (designLanguage == DesignLanguage.MATERIAL3) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            Color(
                                0xFFF4F4F5,
                            )
                        },
                ),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.cd_refresh_weather),
                modifier = Modifier.size(actionIconSize),
            )
        }
    }
}

@Composable
fun ExpandedNetworkSpeedView(
    networkSpeedInfo: NetworkSpeedInfo,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = LocalContext.current
    val iconSize = (32.dp * scale).coerceIn(26.dp, 38.dp)
    val iconGap = (12.dp * scale).coerceIn(8.dp, 16.dp)
    val speedSize = (22f * scale).coerceIn(18.5f, 26f).sp
    val subtitleSize = (13f * scale).coerceIn(11.5f, 15f).sp
    val circleButtonSize = (46.dp * scale).coerceIn(38.dp, 54.dp)
    val actionIconSize = (22.dp * scale).coerceIn(18.dp, 26.dp)
    val cyanAccent = Color(0xFF64D2FF)

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val netIconColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.primary else cyanAccent
            val netSpeedColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else cyanAccent
            val netSubColor =
                if (designLanguage ==
                    DesignLanguage.MATERIAL3
                ) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    Color(0xFFA1A1AA)
                }
            Icon(
                imageVector = if (networkSpeedInfo.isWifi) Icons.Default.Wifi else Icons.Default.SignalCellularAlt,
                contentDescription = stringResource(R.string.cd_network),
                tint = netIconColor,
                modifier = Modifier.size(iconSize),
            )

            Spacer(modifier = Modifier.width(iconGap))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "↓ ${networkSpeedInfo.downloadSpeedFormatted}",
                    color = netSpeedColor,
                    fontSize = speedSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )

                val network = networkSpeedInfo.networkLabel.ifBlank { stringResource(R.string.network_generic) }
                Text(
                    text = "↑ ${networkSpeedInfo.uploadSpeedFormatted} • $network",
                    color = netSubColor,
                    fontSize = subtitleSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        BouncyFilledTonalButton(
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_WIFI_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        },
                    )
                }
                onCollapse()
            },
            modifier = Modifier.size(circleButtonSize),
            shape = if (designLanguage == DesignLanguage.MATERIAL3) M3CookieShape else CircleShape,
            contentPadding = PaddingValues(0.dp),
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor =
                        if (designLanguage ==
                            DesignLanguage.MATERIAL3
                        ) {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        } else {
                            Color(0xFFE5E5EA)
                        },
                    contentColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.Black,
                ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = stringResource(R.string.cd_wifi_settings),
                tint = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.Black,
                modifier = Modifier.size(actionIconSize),
            )
        }
    }
}
