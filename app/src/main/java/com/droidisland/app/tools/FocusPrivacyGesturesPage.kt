package com.droidisland.app.tools

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.service.IslandOverlayService
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.ProgressiveTopBlurBox
import com.droidisland.app.ui.components.SectionHeader
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.ui.components.SliderSettingItem
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusPrivacyGesturesPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val toolsManager = remember { SystemToolsManager.getInstance(context) }

    val shakeConfig by toolsManager.shakeFlashlightConfig.collectAsState()

    BackHandler { onBack() }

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
                        text = stringResource(R.string.nav_gestures),
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        ProgressiveTopBlurBox(
            isScrolled = isScrolled,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    SectionHeader(stringResource(R.string.nav_gestures))
                }

                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        SettingsCardItem(
                            position = if (shakeConfig.enabled) GroupPosition.TOP else GroupPosition.SINGLE,
                            isActive = shakeConfig.enabled,
                        ) {
                            ListItem(
                                modifier =
                                    Modifier.clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        val next = !shakeConfig.enabled
                                        toolsManager.updateShakeFlashlightConfig { it.copy(enabled = next) }
                                        if (next) IslandOverlayService.start(context)
                                    },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.gestures_shake_flashlight),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = stringResource(R.string.gestures_shake_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                leadingContent = {
                                    CookieIconBox(
                                        icon = Icons.Default.FlashlightOn,
                                        isChecked = shakeConfig.enabled,
                                    )
                                },
                                trailingContent = {
                                    CleanSwitch(
                                        checked = shakeConfig.enabled,
                                        onCheckedChange = { enabled ->
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            toolsManager.updateShakeFlashlightConfig { it.copy(enabled = enabled) }
                                            if (enabled) IslandOverlayService.start(context)
                                        },
                                    )
                                },
                            )
                        }

                        if (shakeConfig.enabled) {
                            SettingsCardItem(position = GroupPosition.MIDDLE) {
                                SliderSettingItem(
                                    label = stringResource(R.string.gestures_shake_sensitivity),
                                    value = shakeConfig.sensitivity.toFloat(),
                                    unit = "%",
                                    valueRange = 10f..100f,
                                    onValueChange = { v ->
                                        toolsManager.updateShakeFlashlightConfig {
                                            it.copy(sensitivity = v.roundToInt().coerceIn(10, 100))
                                        }
                                    },
                                )
                            }

                            SettingsCardItem(
                                position = GroupPosition.BOTTOM,
                                isActive = shakeConfig.onlyWhenScreenOn,
                            ) {
                                ListItem(
                                    modifier =
                                        Modifier.clickable {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            toolsManager.updateShakeFlashlightConfig {
                                                it.copy(onlyWhenScreenOn = !it.onlyWhenScreenOn)
                                            }
                                        },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    headlineContent = {
                                        Text(
                                            stringResource(R.string.gestures_only_screen_on),
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    },
                                    leadingContent = {
                                        CookieIconBox(
                                            icon = Icons.Default.PhoneAndroid,
                                            isChecked = shakeConfig.onlyWhenScreenOn,
                                        )
                                    },
                                    trailingContent = {
                                        CleanSwitch(
                                            checked = shakeConfig.onlyWhenScreenOn,
                                            onCheckedChange = { checked ->
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                toolsManager.updateShakeFlashlightConfig {
                                                    it.copy(onlyWhenScreenOn = checked)
                                                }
                                            },
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
