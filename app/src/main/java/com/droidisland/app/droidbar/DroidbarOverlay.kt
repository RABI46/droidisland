package com.droidisland.app.droidbar

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.droidisland.app.util.openWifiPanel
import com.droidisland.app.R
import com.droidisland.app.apps.AppSelectionResult
import com.droidisland.app.apps.AppSelectionSource
import com.droidisland.app.apps.InstalledAppCatalog
import com.droidisland.app.apps.InstalledAppInfo
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.island.launchAppOrIntent
import com.droidisland.app.island.M3CloverShape
import com.droidisland.app.island.M3Cookie6Shape
import com.droidisland.app.island.M3CookieShape
import com.droidisland.app.island.M3FlowerShape
import com.droidisland.app.island.M3SquircleShape
import com.droidisland.app.model.DroidbarEdgeSide
import com.droidisland.app.model.DroidbarElementShape
import com.droidisland.app.model.DroidbarLayoutMode
import com.droidisland.app.model.IslandScene
import com.droidisland.app.service.AccessibilityCommand
import com.droidisland.app.service.AccessibilityDispatchResult
import com.droidisland.app.service.accessibilityActions
import com.droidisland.app.service.IslandAccessibilityService
import com.droidisland.app.service.MediaCommand
import com.droidisland.app.service.MediaDispatchResult
import com.droidisland.app.service.MediaTransportGateway
import com.droidisland.app.tasks.TaskExecutor
import com.droidisland.app.tasks.TaskIcons
import com.droidisland.app.tasks.TaskShortcut
import com.droidisland.app.tasks.TasksRepository
import com.droidisland.app.util.openMobileDataPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val DROIDBAR_PROGRESSIVE_BLUR_AGSL = """
    uniform shader content;
    uniform float uTopEndY;
    uniform float uTopMaxRadius;
    uniform float uBottomStartY;
    uniform float uHeight;
    uniform float uBottomMaxRadius;

    half4 main(float2 coord) {
        float radius = 0.0;
        if (uTopMaxRadius > 0.5 && coord.y < uTopEndY) {
            float t = clamp((uTopEndY - coord.y) / max(1.0, uTopEndY), 0.0, 1.0);
            radius = t * t * uTopMaxRadius;
        } else if (uBottomMaxRadius > 0.5 && coord.y > uBottomStartY) {
            float t = clamp((coord.y - uBottomStartY) / max(1.0, uHeight - uBottomStartY), 0.0, 1.0);
            radius = t * t * uBottomMaxRadius;
        }
        if (radius < 0.5) {
            return content.eval(coord);
        }
        half4 sum = content.eval(coord) * 0.20;
        float r1 = radius * 0.45;
        float r2 = radius;
        sum += content.eval(coord + float2(r1, 0.0)) * 0.12;
        sum += content.eval(coord + float2(-r1, 0.0)) * 0.12;
        sum += content.eval(coord + float2(0.0, r1)) * 0.12;
        sum += content.eval(coord + float2(0.0, -r1)) * 0.12;
        sum += content.eval(coord + float2(r2 * 0.707, r2 * 0.707)) * 0.08;
        sum += content.eval(coord + float2(-r2 * 0.707, r2 * 0.707)) * 0.08;
        sum += content.eval(coord + float2(r2 * 0.707, -r2 * 0.707)) * 0.08;
        sum += content.eval(coord + float2(-r2 * 0.707, -r2 * 0.707)) * 0.08;
        return sum;
    }
"""

@Composable
internal fun DroidbarOverlay(
    context: Context,
    config: DroidbarRenderConfig,
    activeScene: IslandScene?,
    onToggleScene: suspend () -> Boolean,
    onExpandChanged: (Boolean) -> Unit,
) {
    val view = LocalView.current

    fun performTapHaptic() {
        if (config.appearance.hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }
    val configuration = LocalConfiguration.current
    val coroutineScope = rememberCoroutineScope()
    val animProgress = remember { Animatable(0f) }
    var isExpanded by remember { mutableStateOf(false) }
    var isWindowExpanded by remember { mutableStateOf(false) }
    var appSelection by remember { mutableStateOf(AppSelectionResult(emptyList(), AppSelectionSource.LAUNCHER_FALLBACK)) }
    var usageAllowed by remember(context) { mutableStateOf(InstalledAppCatalog.hasUsageStatsPermission(context)) }
    var usageAccessRevision by remember { mutableIntStateOf(0) }
    val apps = if (appSelection.source == AppSelectionSource.USAGE_RANKED && !usageAllowed) emptyList() else appSelection.apps
    val foregroundApp by IslandAccessibilityService.foregroundPackage.collectAsState()
    val contextRules by remember(context) { ContextBarStore.get(context) }.rules.collectAsState()
    val contextGroup = contextRules.groupFor(foregroundApp)?.takeUnless { it == BarGroup.HIDDEN }
    var preferNormalBar by remember(foregroundApp) { mutableStateOf(false) }
    val sceneTools =
        when (activeScene) {
            IslandScene.TRIP -> {
                listOfNotNull(
                    BarTool.FAVORITE_ROUTE.takeIf { contextRules.favoriteAddress.isNotBlank() },
                    BarTool.PLAY_PAUSE,
                    BarTool.NEXT_TRACK,
                    BarTool.VOLUME,
                )
            }

            IslandScene.WORK -> {
                listOf(BarTool.TIMER, BarTool.NOTE, BarTool.CALCULATOR)
            }

            IslandScene.NIGHT -> {
                listOf(BarTool.BRIGHTNESS, BarTool.TIMER, BarTool.VOLUME)
            }

            null -> {
                null
            }
        }
    val contextTools = sceneTools ?: contextGroup?.takeUnless { preferNormalBar }?.let(contextRules::tilesFor)
    val showContextSwitch = contextGroup != null && sceneTools == null

    val tasksRepo = remember { TasksRepository.getInstance(context) }
    val allShortcuts by tasksRepo.shortcuts.collectAsState()
    val droidbarShortcuts =
        remember(allShortcuts, config.shortcutIds) {
            config.visibleShortcuts(allShortcuts)
        }

    // Flashlight state from IslandStateManager
    val isFlashlightOn by IslandStateManager.isFlashlightOn.collectAsState()
    val activeMedia by IslandStateManager.activeMedia.collectAsState()
    val isMediaPlaying = activeMedia?.isPlaying == true

    // Auto-rotate, DND, Bluetooth states
    var isAutoRotateOn by remember {
        mutableStateOf(
            runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
            }.getOrDefault(false),
        )
    }
    var isDndOn by remember {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        mutableStateOf(
            nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL,
        )
    }
    var isBluetoothOn by remember {
        @Suppress("DEPRECATION")
        val bt = BluetoothAdapter.getDefaultAdapter()
        mutableStateOf(bt?.isEnabled == true)
    }

    // Ringer mode state
    var currentRingerMode by remember {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        mutableIntStateOf(am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL)
    }

    // Wi-Fi state
    var isWifiEnabled by remember {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        mutableStateOf(wm?.isWifiEnabled == true)
    }

    // Mobile data connectivity state
    var isMobileDataActive by remember {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        mutableStateOf(caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true)
    }

    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    c: Context?,
                    intent: Intent?,
                ) {
                    when (intent?.action) {
                        AudioManager.RINGER_MODE_CHANGED_ACTION,
                        "android.media.INTERNAL_RINGER_MODE_CHANGED_ACTION",
                        -> {
                            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                            currentRingerMode = am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
                        }

                        WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                            val state = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)
                            isWifiEnabled = (state == WifiManager.WIFI_STATE_ENABLED)
                        }

                        ConnectivityManager.CONNECTIVITY_ACTION -> {
                            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                            isMobileDataActive = (caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true)
                        }
                    }
                }
            }
        val filter =
            IntentFilter().apply {
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                addAction("android.media.INTERNAL_RINGER_MODE_CHANGED_ACTION")
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                @Suppress("DEPRECATION")
                addAction(ConnectivityManager.CONNECTIVITY_ACTION)
            }
        context.registerReceiver(receiver, filter)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun applyUsagePermission(allowed: Boolean, modeChanged: Boolean = false) {
        if ((!allowed || modeChanged) && appSelection.source == AppSelectionSource.USAGE_RANKED) {
            appSelection = AppSelectionResult(emptyList(), AppSelectionSource.LAUNCHER_FALLBACK)
        }
        usageAllowed = allowed
        if (modeChanged) usageAccessRevision++
    }

    DisposableEffect(context) {
        val stopWatching = InstalledAppCatalog.watchUsageStatsPermission(context) { allowed ->
            coroutineScope.launch { applyUsagePermission(allowed, modeChanged = true) }
        }
        onDispose { stopWatching() }
    }

    // Recheck on opening and while visible, including devices where AppOps callbacks are unavailable.
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            while (true) {
                applyUsagePermission(InstalledAppCatalog.hasUsageStatsPermission(context))
                delay(1_000L)
            }
        }
    }

    LaunchedEffect(config.apps, contextTools == null, usageAllowed, usageAccessRevision, isExpanded) {
        if (contextTools != null) return@LaunchedEffect
        val refreshed = withContext(Dispatchers.IO) {
            when (val selection = config.apps) {
                DroidbarAppSelection.MostUsed -> InstalledAppCatalog.getSuggestedApps(context, limit = 6)
                is DroidbarAppSelection.Custom -> {
                    val custom = InstalledAppCatalog.getAppsByPackages(context, selection.packages)
                    if (custom.isNotEmpty()) AppSelectionResult(custom, AppSelectionSource.USER_SELECTED)
                    else InstalledAppCatalog.getSuggestedApps(context, limit = 6)
                }
            }
        }
        if (refreshed.source == AppSelectionSource.USAGE_RANKED && !InstalledAppCatalog.hasUsageStatsPermission(context)) {
            applyUsagePermission(false)
        } else {
            // Replace even a now-empty result; never retain an older ranking as a fallback.
            appSelection = refreshed
        }
    }

    // Animate expand and collapse smoothly with single Animatable
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            isWindowExpanded = true
            onExpandChanged(true)
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec =
                    spring(
                        dampingRatio = 0.72f,
                        stiffness = 460f,
                    ),
            )
        } else {
            animProgress.animateTo(
                targetValue = 0f,
                animationSpec =
                    tween(
                        durationMillis = 240,
                        easing = FastOutSlowInEasing,
                    ),
            )
            isWindowExpanded = false
            onExpandChanged(false)
        }
    }

    val isLeftEdge = config.layout.edgeSide == DroidbarEdgeSide.LEFT
    val resolvedLayoutMode = config.layout.mode

    val controlCount = config.controlCount(contextTools?.size, showContextSwitch)
    val hasControls = controlCount > 0
    val shortcutCount = if (contextTools == null) droidbarShortcuts.size else 0
    val hasShortcuts = shortcutCount > 0
    val appCount = if (contextTools == null) apps.size else 0
    val hasApps = appCount > 0
    val dividerCount =
        (if (hasControls && (hasShortcuts || hasApps)) 1 else 0) +
            (if (hasShortcuts && hasApps) 1 else 0)

    val maxAvailableHeight = (configuration.screenHeightDp - 64).dp.coerceAtLeast(180.dp)
    val maxAvailableWidth = (configuration.screenWidthDp - 32).dp.coerceAtLeast(180.dp)
    val configuredMaxHeight = config.layout.maxHeightDp.dp

    val targetExpandedWidth =
        when (resolvedLayoutMode) {
            DroidbarLayoutMode.GRID_2 -> {
                122.dp
            }

            DroidbarLayoutMode.GRID_3 -> {
                174.dp
            }

            DroidbarLayoutMode.HORIZONTAL -> {
                val total = (controlCount + shortcutCount + appCount).coerceAtLeast(1)
                ((total * 50) + (dividerCount * 10) + 24).dp.coerceIn(80.dp, maxAvailableWidth)
            }

            else -> {
                68.dp
            }
        }

    val targetExpandedHeight =
        when (resolvedLayoutMode) {
            DroidbarLayoutMode.GRID_2, DroidbarLayoutMode.GRID_3 -> {
                val cols = if (resolvedLayoutMode == DroidbarLayoutMode.GRID_3) 3 else 2
                val cRows = if (controlCount > 0) (controlCount + cols - 1) / cols else 0
                val sRows = if (shortcutCount > 0) (shortcutCount + cols - 1) / cols else 0
                val aRows = if (appCount > 0) (appCount + cols - 1) / cols else 0
                val totalRows = (cRows + sRows + aRows).coerceAtLeast(1)
                ((totalRows * 50) + (dividerCount * 14) + 24).dp.coerceAtLeast(80.dp)
            }

            DroidbarLayoutMode.HORIZONTAL -> {
                68.dp
            }

            else -> {
                val total = controlCount + shortcutCount + appCount
                ((total * 48) + (dividerCount * 14) + 24).dp.coerceAtLeast(80.dp)
            }
        }
    val finalExpandedHeight = targetExpandedHeight.coerceAtMost(configuredMaxHeight).coerceAtMost(maxAvailableHeight)

    val progress = animProgress.value.coerceIn(0f, 1.25f)

    val barWidth = (5.dp + (targetExpandedWidth - 5.dp) * progress).coerceAtLeast(5.dp)
    val barHeight = (44.dp + (finalExpandedHeight - 44.dp) * progress).coerceAtLeast(44.dp)
    val endMargin = (8.dp * progress).coerceAtLeast(0.dp)

    // Smooth corner radius interpolation to eliminate corners sharpening before collapse
    val targetCornerRadius = config.appearance.cornerRadiusDp.dp
    val startRadius = (3.dp + (targetCornerRadius - 3.dp) * progress).coerceAtLeast(0.dp)
    val endRadius = (targetCornerRadius * progress).coerceAtLeast(0.dp)

    // Quick content fade during collapse to avoid layout hitching
    val contentAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = if (isExpanded) tween(200, delayMillis = 60) else tween(90),
        label = "contentAlpha",
    )

    // Backdrop dim fade
    val backdropAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 0.30f else 0f,
        animationSpec = tween(durationMillis = if (isExpanded) 220 else 180),
        label = "backdropAlpha",
    )

    // Bounce scales for controls
    val (flashlightBounceScale, triggerFlashlightBounce) = rememberBounceScale()
    val (ringerBounceScale, triggerRingerBounce) = rememberBounceScale()
    val (screenshotBounceScale, triggerScreenshotBounce) = rememberBounceScale()
    val (wifiBounceScale, triggerWifiBounce) = rememberBounceScale()
    val (mobileDataBounceScale, triggerMobileDataBounce) = rememberBounceScale()
    val (assistantBounceScale, triggerAssistantBounce) = rememberBounceScale()

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .then(
                    if (isWindowExpanded && backdropAlpha > 0.01f) {
                        Modifier
                            .background(Color.Black.copy(alpha = backdropAlpha))
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                            ) {
                                performTapHaptic()
                                isExpanded = false
                            }
                    } else {
                        Modifier
                    },
                ),
        contentAlignment = if (isLeftEdge) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        val currentShape =
            RoundedCornerShape(
                topStart = if (isLeftEdge) endRadius else startRadius,
                bottomStart = if (isLeftEdge) endRadius else startRadius,
                topEnd = if (isLeftEdge) startRadius else endRadius,
                bottomEnd = if (isLeftEdge) startRadius else endRadius,
            )

        val yOffsetDp = if (isWindowExpanded) config.layout.yOffsetDp.dp else 0.dp

        // The Droidbar surface: customizable opacity, NO outline, smooth collapse and bounce expand
        Box(
            modifier =
                Modifier
                    .offset(y = yOffsetDp)
                    .padding(
                        start = if (isLeftEdge) endMargin else 0.dp,
                        end = if (isLeftEdge) 0.dp else endMargin,
                    ).width(barWidth)
                    .height(barHeight)
                    .graphicsLayer {
                        shape = currentShape
                        clip = true
                        shadowElevation = (if (isExpanded) 12.dp else 4.dp).toPx()
                    }.background(Color.Black.copy(alpha = config.appearance.backgroundOpacity))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                    ) {
                        if (!isExpanded) {
                            performTapHaptic()
                            isExpanded = true
                        }
                    },
            contentAlignment = Alignment.Center,
        ) {
            if (!isExpanded && contentAlpha < 0.05f) {
                // Subtle white edge indicator stripe inside the black edge bar for visibility
                Box(
                    modifier =
                        Modifier
                            .width(2.5.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(Color.White.copy(alpha = 0.70f)),
                )
            } else if (isExpanded || contentAlpha > 0.02f) {
                val scrollState = rememberScrollState()
                val canScrollUp by remember {
                    derivedStateOf { scrollState.maxValue > 0 && scrollState.value > 2 }
                }
                val canScrollDown by remember {
                    derivedStateOf { scrollState.maxValue > 0 && scrollState.value < scrollState.maxValue - 2 }
                }
                val topBlurAlpha by animateFloatAsState(
                    targetValue = if (canScrollUp) 1f else 0f,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "droidbarTopBlurAlpha",
                )
                val bottomBlurAlpha by animateFloatAsState(
                    targetValue = if (canScrollDown) 1f else 0f,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "droidbarBottomBlurAlpha",
                )
                val density = LocalDensity.current
                var contentHeightPx by remember { mutableFloatStateOf(0f) }
                val blurRegionPx = with(density) { 32.dp.toPx() }
                val maxSigmaPx = with(density) { 10.dp.toPx() }
                val barBgAlpha = config.appearance.backgroundOpacity

                val edgeBlurModifier =
                    if (
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        contentHeightPx > 0f &&
                        (topBlurAlpha > 0.02f || bottomBlurAlpha > 0.02f)
                    ) {
                        val topSigma = maxSigmaPx * topBlurAlpha
                        val bottomSigma = maxSigmaPx * bottomBlurAlpha
                        val topEndY = blurRegionPx.coerceAtMost(contentHeightPx * 0.45f)
                        val bottomStartY = (contentHeightPx - blurRegionPx).coerceAtLeast(contentHeightPx * 0.55f)
                        Modifier.graphicsLayer {
                            clip = true
                            val shader =
                                android.graphics.RuntimeShader(DROIDBAR_PROGRESSIVE_BLUR_AGSL).apply {
                                    setFloatUniform("uTopEndY", topEndY)
                                    setFloatUniform("uTopMaxRadius", topSigma)
                                    setFloatUniform("uBottomStartY", bottomStartY)
                                    setFloatUniform("uHeight", contentHeightPx)
                                    setFloatUniform("uBottomMaxRadius", bottomSigma)
                                }
                            renderEffect =
                                android.graphics.RenderEffect
                                    .createRuntimeShaderEffect(shader, "content")
                                    .asComposeRenderEffect()
                        }
                    } else {
                        Modifier
                    }

                // Fixed container width avoids child reflow and constraint hitching during size animation
                Box(
                    modifier =
                        Modifier
                            .width(targetExpandedWidth)
                            .height(barHeight)
                            .graphicsLayer {
                                alpha = contentAlpha
                                scaleX = 0.88f + (0.12f * contentAlpha)
                                scaleY = 0.88f + (0.12f * contentAlpha)
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    val elementShape: Shape =
                        when (config.appearance.elementShape) {
                            DroidbarElementShape.CIRCLE -> CircleShape
                            DroidbarElementShape.SQUIRCLE -> M3SquircleShape
                            DroidbarElementShape.CLOVER -> M3CloverShape
                            DroidbarElementShape.COOKIE6 -> M3Cookie6Shape
                            DroidbarElementShape.FLOWER -> M3FlowerShape
                            else -> M3CookieShape
                        }

                    val controlTiles = mutableListOf<@Composable () -> Unit>()
                    for (control in config.controls) {
                        when (control) {
                            DroidbarControl.FLASHLIGHT -> {
                                controlTiles.add {
                                    DroidbarControlTile(
                                        icon = if (isFlashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                                        contentDescription = stringResource(R.string.control_flashlight),
                                        isActive = isFlashlightOn,
                                        shape = elementShape,
                                        bounceScale = flashlightBounceScale,
                                        onClick = {
                                            triggerFlashlightBounce()
                                            performTapHaptic()
                                            toggleFlashlight(context)
                                        },
                                    )
                                }
                            }

                            DroidbarControl.RING_MODE -> {
                                val isVibrate = currentRingerMode == AudioManager.RINGER_MODE_VIBRATE
                                controlTiles.add {
                                    DroidbarControlTile(
                                        icon = if (isVibrate) Icons.Default.Vibration else Icons.Default.NotificationsActive,
                                        contentDescription =
                                            if (isVibrate) {
                                                stringResource(
                                                    R.string.action_vibrate,
                                                )
                                            } else {
                                                stringResource(R.string.droidbar_ringer_ring)
                                            },
                                        isActive = isVibrate,
                                        shape = elementShape,
                                        bounceScale = ringerBounceScale,
                                        onClick = {
                                            triggerRingerBounce()
                                            performTapHaptic()
                                            toggleRingVibrateMode(context) { newMode -> currentRingerMode = newMode }
                                        },
                                    )
                                }
                            }

                            DroidbarControl.SCREENSHOT -> {
                                controlTiles.add {
                                    DroidbarControlTile(
                                        icon = Icons.Default.Screenshot,
                                        contentDescription = stringResource(R.string.control_screenshot),
                                        isActive = false,
                                        shape = elementShape,
                                        bounceScale = screenshotBounceScale,
                                        onClick = {
                                            triggerScreenshotBounce()
                                            performTapHaptic()
                                            val request = accessibilityActions.prepare(AccessibilityCommand.SCREENSHOT)
                                            isExpanded = false
                                            coroutineScope.launch {
                                                delay(180L)
                                                if (accessibilityActions.dispatch(request) != AccessibilityDispatchResult.REQUESTED) {
                                                    android.widget.Toast.makeText(context, R.string.contextbar_tool_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                    )
                                }
                            }

                            DroidbarControl.WIFI -> {
                                controlTiles.add {
                                    DroidbarControlTile(
                                        icon = Icons.Default.Wifi,
                                        contentDescription = stringResource(R.string.control_wifi),
                                        isActive = isWifiEnabled,
                                        shape = elementShape,
                                        bounceScale = wifiBounceScale,
                                        onClick = {
                                            triggerWifiBounce()
                                            performTapHaptic()
                                            isExpanded = false
                                            openWifiPanel(context)
                                        },
                                    )
                                }
                            }

                            DroidbarControl.MOBILE_DATA -> {
                                controlTiles.add {
                                    DroidbarControlTile(
                                        icon = Icons.Default.SignalCellularAlt,
                                        contentDescription = stringResource(R.string.control_mobile_data),
                                        isActive = isMobileDataActive,
                                        shape = elementShape,
                                        bounceScale = mobileDataBounceScale,
                                        onClick = {
                                            triggerMobileDataBounce()
                                            performTapHaptic()
                                            isExpanded = false
                                            openMobileDataPanel(context)
                                        },
                                    )
                                }
                            }

                            DroidbarControl.ASSISTANT -> {
                                controlTiles.add {
                                    val (bScale, triggerB) = rememberBounceScale()
                                    Surface(
                                        modifier =
                                            Modifier
                                                .size(44.dp)
                                                .graphicsLayer {
                                                    scaleX = bScale
                                                    scaleY = bScale
                                                },
                                        shape = elementShape,
                                        color = Color(0xFF262628),
                                        contentColor = Color.White,
                                        onClick = {
                                            triggerB()
                                            performTapHaptic()
                                            isExpanded = false
                                            launchDefaultAssistant(context)
                                        },
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_assistant_mic),
                                                contentDescription = stringResource(R.string.control_assistant),
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            DroidbarControl.PLAY_PAUSE -> {
                                controlTiles.add {
                                    val (bScale, triggerB) = rememberBounceScale()
                                    DroidbarControlTile(
                                        icon = if (isMediaPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_play_pause),
                                        isActive = isMediaPlaying,
                                        shape = elementShape,
                                        bounceScale = bScale,
                                        onClick = {
                                            triggerB()
                                            performTapHaptic()
                                            if (MediaTransportGateway.request(context, MediaCommand.PLAY_PAUSE) != MediaDispatchResult.REQUESTED) {
                                                android.widget.Toast.makeText(context, R.string.contextbar_tool_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    )
                                }
                            }

                            DroidbarControl.NEXT_TRACK -> {
                                controlTiles.add {
                                    val (bScale, triggerB) = rememberBounceScale()
                                    DroidbarControlTile(
                                        icon = Icons.Default.SkipNext,
                                        contentDescription = stringResource(R.string.cd_next_track),
                                        isActive = false,
                                        shape = elementShape,
                                        bounceScale = bScale,
                                        onClick = {
                                            triggerB()
                                            performTapHaptic()
                                            if (MediaTransportGateway.request(context, MediaCommand.NEXT) != MediaDispatchResult.REQUESTED) {
                                                android.widget.Toast.makeText(context, R.string.contextbar_tool_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    )
                                }
                            }

                            DroidbarControl.SCREEN_LOCK -> {
                                controlTiles.add {
                                    val (bScale, triggerB) = rememberBounceScale()
                                    DroidbarControlTile(
                                        icon = Icons.Default.Lock,
                                        contentDescription = stringResource(R.string.control_screen_lock),
                                        isActive = false,
                                        shape = elementShape,
                                        bounceScale = bScale,
                                        onClick = {
                                            triggerB()
                                            performTapHaptic()
                                            val request = accessibilityActions.prepare(AccessibilityCommand.LOCK_SCREEN)
                                            isExpanded = false
                                            coroutineScope.launch {
                                                delay(140L)
                                                if (accessibilityActions.dispatch(request) != AccessibilityDispatchResult.REQUESTED) {
                                                    android.widget.Toast.makeText(context, R.string.contextbar_tool_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                    )
                                }
                            }

                            DroidbarControl.POWER_MENU -> {
                                controlTiles.add {
                                    val (bScale, triggerB) = rememberBounceScale()
                                    DroidbarControlTile(
                                        icon = Icons.Default.PowerSettingsNew,
                                        contentDescription = stringResource(R.string.control_power_menu),
                                        isActive = false,
                                        shape = elementShape,
                                        bounceScale = bScale,
                                        onClick = {
                                            triggerB()
                                            performTapHaptic()
                                            val request = accessibilityActions.prepare(AccessibilityCommand.POWER_DIALOG)
                                            isExpanded = false
                                            coroutineScope.launch {
                                                delay(140L)
                                                if (accessibilityActions.dispatch(request) != AccessibilityDispatchResult.REQUESTED) {
                                                    android.widget.Toast.makeText(context, R.string.contextbar_tool_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                    )
                                }
                            }

                            DroidbarControl.AUTO_ROTATE -> {
                                controlTiles.add {
                                    val (bScale, triggerB) = rememberBounceScale()
                                    DroidbarControlTile(
                                        icon = Icons.Default.ScreenRotation,
                                        contentDescription = stringResource(R.string.control_auto_rotate),
                                        isActive = isAutoRotateOn,
                                        shape = elementShape,
                                        bounceScale = bScale,
                                        onClick = {
                                            triggerB()
                                            performTapHaptic()
                                            if (Settings.System.canWrite(context)) {
                                                val next = !isAutoRotateOn
                                                runCatching {
                                                    Settings.System.putInt(
                                                        context.contentResolver,
                                                        Settings.System.ACCELEROMETER_ROTATION,
                                                        if (next) 1 else 0,
                                                    )
                                                    isAutoRotateOn = next
                                                }
                                            } else {
                                                isExpanded = false
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                                            data = Uri.parse("package:${context.packageName}")
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        },
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                            }

                            DroidbarControl.DND -> {
                                controlTiles.add {
                                    val (bScale, triggerB) = rememberBounceScale()
                                    DroidbarControlTile(
                                        icon = Icons.Default.DoNotDisturbOn,
                                        contentDescription = stringResource(R.string.control_dnd),
                                        isActive = isDndOn,
                                        shape = elementShape,
                                        bounceScale = bScale,
                                        onClick = {
                                            triggerB()
                                            performTapHaptic()
                                            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                                            if (nm != null && nm.isNotificationPolicyAccessGranted) {
                                                val next = !isDndOn
                                                runCatching {
                                                    nm.setInterruptionFilter(
                                                        if (next) {
                                                            NotificationManager.INTERRUPTION_FILTER_PRIORITY
                                                        } else {
                                                            NotificationManager.INTERRUPTION_FILTER_ALL
                                                        },
                                                    )
                                                    isDndOn = next
                                                }
                                            } else {
                                                isExpanded = false
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        },
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                            }

                            DroidbarControl.AIRPLANE_MODE -> {
                                controlTiles.add {
                                    val (bScale, triggerB) = rememberBounceScale()
                                    DroidbarControlTile(
                                        icon = Icons.Default.AirplanemodeActive,
                                        contentDescription = stringResource(R.string.control_aeroplane),
                                        isActive = false,
                                        shape = elementShape,
                                        bounceScale = bScale,
                                        onClick = {
                                            triggerB()
                                            performTapHaptic()
                                            isExpanded = false
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    },
                                                )
                                            }
                                        },
                                    )
                                }
                            }

                            DroidbarControl.BLUETOOTH -> {
                                controlTiles.add {
                                    val (bScale, triggerB) = rememberBounceScale()
                                    DroidbarControlTile(
                                        icon = Icons.Default.Bluetooth,
                                        contentDescription = stringResource(R.string.control_bluetooth),
                                        isActive = isBluetoothOn,
                                        shape = elementShape,
                                        bounceScale = bScale,
                                        onClick = {
                                            triggerB()
                                            performTapHaptic()
                                            val desired =
                                                com.droidisland.app.util.BluetoothControl
                                                    .trySet(context, null)
                                            if (desired != null) {
                                                isBluetoothOn = desired
                                            } else {
                                                isExpanded = false
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        },
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (contextTools != null) {
                        controlTiles.clear()
                        contextTools.forEach { tool ->
                            controlTiles.add {
                                val (bounce, press) = rememberBounceScale()
                                DroidbarControlTile(
                                    icon = if (tool == BarTool.PLAY_PAUSE && isMediaPlaying) Icons.Default.Pause else tool.icon,
                                    contentDescription = stringResource(tool.label),
                                    isActive =
                                        (tool == BarTool.TORCH && isFlashlightOn) ||
                                            (tool == BarTool.PLAY_PAUSE && isMediaPlaying),
                                    shape = elementShape,
                                    bounceScale = bounce,
                                    onClick = {
                                        press()
                                        performTapHaptic()
                                        when (tool) {
                                            BarTool.TORCH, BarTool.PLAY_PAUSE, BarTool.NEXT_TRACK, BarTool.VOLUME -> {
                                                runContextBarTool(context, tool)
                                            }

                                            else -> {
                                                isExpanded = false
                                                coroutineScope.launch {
                                                    delay(280L)
                                                    runContextBarTool(context, tool)
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                    controlTiles.add(0) {
                        val (bounce, press) = rememberBounceScale()
                        DroidbarControlTile(
                            icon = if (activeScene == null) Icons.Default.DirectionsCar else Icons.Default.Undo,
                            contentDescription =
                                stringResource(
                                    if (activeScene ==
                                        null
                                    ) {
                                        R.string.scene_start_trip
                                    } else {
                                        R.string.scene_end
                                    },
                                ),
                            isActive = activeScene != null,
                            shape = elementShape,
                            bounceScale = bounce,
                            onClick = {
                                press()
                                performTapHaptic()
                                coroutineScope.launch {
                                    val saved = onToggleScene()
                                    if (!saved) {
                                        android.widget.Toast
                                            .makeText(
                                                context,
                                                R.string.settings_storage_write_failed,
                                                android.widget.Toast.LENGTH_SHORT,
                                            ).show()
                                    }
                                }
                            },
                        )
                    }
                    if (showContextSwitch) {
                        controlTiles.add {
                            val (bounce, press) = rememberBounceScale()
                            DroidbarControlTile(
                                icon = Icons.Default.Apps,
                                contentDescription =
                                    stringResource(
                                        if (preferNormalBar) R.string.contextbar_return else R.string.contextbar_normal,
                                    ),
                                isActive = false,
                                shape = elementShape,
                                bounceScale = bounce,
                                onClick = {
                                    press()
                                    performTapHaptic()
                                    preferNormalBar = !preferNormalBar
                                },
                            )
                        }
                    }

                    val shortcutTiles: List<@Composable () -> Unit> =
                        (
                            if (contextTools ==
                                null
                            ) {
                                droidbarShortcuts
                            } else {
                                emptyList()
                            }
                        ).map { shortcut ->
                            {
                                DroidbarShortcutItem(
                                    shortcut = shortcut,
                                    shape = elementShape,
                                    hapticsEnabled = config.appearance.hapticsEnabled,
                                    onTap = {
                                        isExpanded = false
                                        runCatching { TaskExecutor.execute(context, shortcut) }
                                    },
                                )
                            }
                        }

                    val appTiles: List<@Composable () -> Unit> =
                        (if (contextTools == null) apps else emptyList()).map { app ->
                            {
                                DroidbarAppItem(
                                    app = app,
                                    shape = elementShape,
                                    hapticsEnabled = config.appearance.hapticsEnabled,
                                    onTap = {
                                        if (launchAppOrIntent(context, app.packageName)) {
                                            isExpanded = false
                                        }
                                    },
                                )
                            }
                        }

                    if (resolvedLayoutMode == DroidbarLayoutMode.HORIZONTAL) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            controlTiles.forEach { it() }
                            if (controlTiles.isNotEmpty() && (shortcutTiles.isNotEmpty() || appTiles.isNotEmpty())) {
                                Box(
                                    modifier =
                                        Modifier
                                            .width(1.dp)
                                            .height(32.dp)
                                            .background(Color(0xFF38383A)),
                                )
                            }
                            shortcutTiles.forEach { it() }
                            if (shortcutTiles.isNotEmpty() && appTiles.isNotEmpty()) {
                                Box(
                                    modifier =
                                        Modifier
                                            .width(1.dp)
                                            .height(32.dp)
                                            .background(Color(0xFF38383A)),
                                )
                            }
                            appTiles.forEach { it() }
                        }
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .onGloballyPositioned { coords ->
                                        contentHeightPx = coords.size.height.toFloat()
                                    }.then(edgeBlurModifier),
                        ) {
                            val cols =
                                when (resolvedLayoutMode) {
                                    DroidbarLayoutMode.GRID_3 -> 3
                                    DroidbarLayoutMode.GRID_2 -> 2
                                    else -> 1
                                }
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .verticalScroll(scrollState)
                                        .padding(vertical = 12.dp, horizontal = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (cols == 1) {
                                    controlTiles.forEach { it() }
                                } else {
                                    controlTiles.chunked(cols).forEach { rowItems ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            rowItems.forEach { it() }
                                        }
                                    }
                                }
                                if (controlTiles.isNotEmpty() && (shortcutTiles.isNotEmpty() || appTiles.isNotEmpty())) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .width(if (cols > 1) 64.dp else 32.dp)
                                                .height(1.dp)
                                                .background(Color(0xFF38383A)),
                                    )
                                }
                                if (cols == 1) {
                                    shortcutTiles.forEach { it() }
                                } else {
                                    shortcutTiles.chunked(cols).forEach { rowItems ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            rowItems.forEach { it() }
                                        }
                                    }
                                }
                                if (shortcutTiles.isNotEmpty() && appTiles.isNotEmpty()) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .width(if (cols > 1) 64.dp else 32.dp)
                                                .height(1.dp)
                                                .background(Color(0xFF38383A)),
                                    )
                                }
                                if (cols == 1) {
                                    appTiles.forEach { it() }
                                } else {
                                    appTiles.chunked(cols).forEach { rowItems ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            rowItems.forEach { it() }
                                        }
                                    }
                                }
                            }
                        }
                        if (topBlurAlpha > 0.01f) {
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth()
                                        .height(28.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                colors =
                                                    listOf(
                                                        Color.Black.copy(alpha = 0.78f * barBgAlpha * topBlurAlpha),
                                                        Color.Black.copy(alpha = 0.32f * barBgAlpha * topBlurAlpha),
                                                        Color.Transparent,
                                                    ),
                                            ),
                                        ),
                            )
                        }
                        if (bottomBlurAlpha > 0.01f) {
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(28.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                colors =
                                                    listOf(
                                                        Color.Transparent,
                                                        Color.Black.copy(alpha = 0.32f * barBgAlpha * bottomBlurAlpha),
                                                        Color.Black.copy(alpha = 0.78f * barBgAlpha * bottomBlurAlpha),
                                                    ),
                                            ),
                                        ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DroidbarControlTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    isActive: Boolean,
    shape: Shape,
    bounceScale: Float,
    onClick: () -> Unit,
) {
    Surface(
        modifier =
            Modifier
                .size(44.dp)
                .graphicsLayer {
                    scaleX = bounceScale
                    scaleY = bounceScale
                },
        shape = shape,
        color = if (isActive) MaterialTheme.colorScheme.primaryContainer else Color(0xFF262628),
        contentColor = if (isActive) MaterialTheme.colorScheme.primary else Color.White,
        onClick = onClick,
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun DroidbarShortcutItem(
    shortcut: TaskShortcut,
    shape: Shape,
    hapticsEnabled: Boolean,
    onTap: () -> Unit,
) {
    val (bounceScale, triggerBounce) = rememberBounceScale()
    val view = LocalView.current

    Surface(
        modifier =
            Modifier
                .size(44.dp)
                .graphicsLayer {
                    scaleX = bounceScale
                    scaleY = bounceScale
                },
        shape = shape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.primary,
        onClick = {
            triggerBounce()
            if (hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            onTap()
        },
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = TaskIcons.getIcon(shortcut.iconName),
                contentDescription = shortcut.name,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun DroidbarAppItem(
    app: InstalledAppInfo,
    shape: Shape,
    hapticsEnabled: Boolean,
    onTap: () -> Unit,
) {
    val (bounceScale, triggerBounce) = rememberBounceScale()
    val view = LocalView.current

    Surface(
        modifier =
            Modifier
                .size(44.dp)
                .graphicsLayer {
                    scaleX = bounceScale
                    scaleY = bounceScale
                },
        shape = shape,
        color = Color(0xFF262628),
        contentColor = Color.White,
        onClick = {
            triggerBounce()
            if (hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            onTap()
        },
    ) {
        val iconImage = remember(app.iconBitmap) { app.iconBitmap?.asImageBitmap() }
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (iconImage != null) {
                Image(
                    bitmap = iconImage,
                    contentDescription = app.label,
                    modifier = Modifier.size(32.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = app.label,
                    modifier = Modifier.size(24.dp),
                    tint = Color.White.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
fun rememberBounceScale(): Pair<Float, () -> Unit> {
    val scale = remember { Animatable(1f) }
    val coroutineScope = rememberCoroutineScope()
    val trigger: () -> Unit = {
        coroutineScope.launch {
            scale.animateTo(0.85f, tween(70))
            scale.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 500f))
        }
    }
    return Pair(scale.value, trigger)
}

internal fun toggleFlashlight(context: Context) {
    val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
    try {
        val id =
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
        val currentOn = IslandStateManager.isFlashlightOn.value
        cm.setTorchMode(id, !currentOn)
    } catch (_: Exception) {
    }
}

/**
 * Toggles ONLY between Normal (Ring) and Vibrate modes. Never enters Silent mode.
 */
private fun toggleRingVibrateMode(
    context: Context,
    onModeChanged: (Int) -> Unit,
) {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val current = am.ringerMode
    val next =
        if (current == AudioManager.RINGER_MODE_VIBRATE) {
            AudioManager.RINGER_MODE_NORMAL
        } else {
            AudioManager.RINGER_MODE_VIBRATE
        }
    runCatching {
        am.ringerMode = next
    }
    onModeChanged(am.ringerMode)
}

/**
 * Launches the phone's default digital assistant.
 */
private fun launchDefaultAssistant(context: Context) {
    val assistIntent =
        Intent(Intent.ACTION_ASSIST).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    runCatching {
        context.startActivity(assistIntent)
    }.onFailure {
        runCatching {
            val voiceIntent =
                Intent(Intent.ACTION_VOICE_COMMAND).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            context.startActivity(voiceIntent)
        }
    }
}
