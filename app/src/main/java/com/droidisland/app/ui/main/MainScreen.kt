package com.droidisland.app.ui.main

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.droidisland.app.R
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.theme.AppAppearancePolicy
import com.droidisland.app.theme.rememberAppAppearance
import com.droidisland.app.island.quicktools.QuickTool
import com.droidisland.app.island.quicktools.QuickToolsActivity
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.ProgressiveTopBlurBox
import com.droidisland.app.ui.components.SectionHeader
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.ui.components.getHorizontalSegmentShape
import com.droidisland.app.util.AppLinks
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateCardItem(
    updateState: MainScreenViewModel.UpdateState,
    onCheck: () -> Unit,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDownloading = updateState is MainScreenViewModel.UpdateState.Downloading
    val isChecking = updateState is MainScreenViewModel.UpdateState.Checking
    val isAvailable = updateState is MainScreenViewModel.UpdateState.Available

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .clickable(enabled = !isDownloading && !isChecking) {
                    if (isAvailable) {
                        onOpenSheet()
                    } else {
                        onCheck()
                    }
                },
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 2.dp,
    ) {
        ListItem(
            colors =
                ListItemDefaults.colors(
                    containerColor = Color.Transparent,
                    headlineColor = MaterialTheme.colorScheme.onPrimary,
                    leadingIconColor = MaterialTheme.colorScheme.onPrimary,
                    trailingIconColor = MaterialTheme.colorScheme.onPrimary,
                ),
            headlineContent = {
                Text(
                    text =
                        when (updateState) {
                            is MainScreenViewModel.UpdateState.Checking -> {
                                stringResource(R.string.update_checking)
                            }

                            is MainScreenViewModel.UpdateState.UpToDate -> {
                                stringResource(R.string.update_up_to_date)
                            }

                            is MainScreenViewModel.UpdateState.Available -> {
                                val rel = updateState.release
                                stringResource(R.string.update_available_version, rel.version)
                            }

                            is MainScreenViewModel.UpdateState.Downloading -> {
                                val p = (updateState.progress * 100).roundToInt()
                                stringResource(R.string.update_downloading_percent, p)
                            }

                            is MainScreenViewModel.UpdateState.Error -> {
                                stringResource(R.string.update_check)
                            }

                            else -> {
                                stringResource(R.string.update_check)
                            }
                        },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            },
            leadingContent = {
                when (updateState) {
                    is MainScreenViewModel.UpdateState.Checking -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp,
                        )
                    }

                    is MainScreenViewModel.UpdateState.UpToDate -> {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = stringResource(R.string.update_up_to_date),
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    is MainScreenViewModel.UpdateState.Available -> {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = stringResource(R.string.update_available),
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    else -> {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.update_check),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            },
            trailingContent = {
                if (updateState is MainScreenViewModel.UpdateState.Available) {
                    val rel = updateState.release
                    if (rel.isBeta) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = stringResource(R.string.badge_beta),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen(
    viewModel: MainScreenViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsState()
    val settingsReadFailed by viewModel.settingsReadFailed.collectAsState()
    LaunchedEffect(settingsReadFailed) {
        if (settingsReadFailed) Toast.makeText(context, R.string.settings_storage_read_failed, Toast.LENGTH_LONG).show()
    }
    LaunchedEffect(viewModel) {
        viewModel.settingsWriteFailures.collect {
            Toast.makeText(context, R.string.settings_storage_write_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val pendingPermissions by viewModel.pendingPermissions.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val isLoadingApps by viewModel.isLoadingApps.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val showUpdateSheet by viewModel.showUpdateSheet.collectAsState()

    var showAppFilterSheet by remember { mutableStateOf(false) }
    var appFilterQuery by remember { mutableStateOf("") }

    var navigation by rememberSaveable { mutableStateOf(initialMainNavigation()) }
    var showSettingsBackup by rememberSaveable { mutableStateOf(false) }

    fun openPage(
        from: MainScreenPage,
        page: MainScreenPage,
    ) {
        navigation = navigation.pushPage(from, page)
    }

    fun closePage(expected: MainScreenPage) {
        navigation = navigation.popPage(expected)
    }
    var selectedRootTab by rememberSaveable { mutableIntStateOf(0) }
    val harmony = rememberAppAppearance().mode == AppAppearancePolicy.Mode.HARMONY
    var showHarmonyClocks by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(harmony) {
        if (!harmony && selectedRootTab == 3) selectedRootTab = 0
    }
    fun openHarmonyTool(tool: QuickTool? = null) {
        if (!QuickToolsActivity.open(context, tool)) {
            Toast.makeText(context, R.string.harmony_tools_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
    if (showHarmonyClocks) {
        ModalBottomSheet(onDismissRequest = { showHarmonyClocks = false }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.harmony_clock_controls), style = MaterialTheme.typography.titleLarge)
                com.droidisland.app.island.clock.IslandClockMenu(settings, viewModel::updateSettings)
            }
        }
    }
    var showFeedbackSheet by remember { mutableStateOf(false) }
    var showPlusPreview by rememberSaveable { mutableStateOf(false) }
    var feedbackType by remember { mutableStateOf(FeedbackType.BUG) }
    var feedbackTitle by remember { mutableStateOf("") }
    var feedbackDescription by remember { mutableStateOf("") }
    // MainActivity refreshes permissions and starts the overlay once on resume.
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshUpdateStateOnResume(context)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AnimatedContent(
        targetState = navigation,
        transitionSpec = {
            val isNavigatingForward = targetState.size > initialState.size
            if (isNavigatingForward) {
                (
                    slideInHorizontally(
                        initialOffsetX = { fullWidth -> fullWidth },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                    ) + fadeIn(animationSpec = tween(220))
                ).togetherWith(
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> -fullWidth / 3 },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                    ) + fadeOut(animationSpec = tween(180)),
                )
            } else {
                (
                    slideInHorizontally(
                        initialOffsetX = { fullWidth -> -fullWidth / 3 },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                    ) + fadeIn(animationSpec = tween(220))
                ).togetherWith(
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> fullWidth },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                    ) + fadeOut(animationSpec = tween(180)),
                )
            }
        },
        label = "subPageTransition",
    ) { stack ->
        when (stack.last()) {
            MainScreenPage.DIMENSIONS -> {
                DimensionsPage(
                    settings = settings,
                    onUpdateSettings = { viewModel.updateSettings(it) },
                    onBack = { closePage(MainScreenPage.DIMENSIONS) },
                    modifier = modifier,
                )
            }

            MainScreenPage.APPEARANCE -> {
                AppearancePage(
                    settings = settings,
                    onUpdateSettings = { viewModel.updateSettings(it) },
                    onNavigateToMediaPlayer = { openPage(MainScreenPage.APPEARANCE, MainScreenPage.MEDIA_PLAYER) },
                    onBack = { closePage(MainScreenPage.APPEARANCE) },
                    modifier = modifier,
                )
            }

            MainScreenPage.MEDIA_PLAYER -> {
                MediaPlayerCustomizationPage(
                    settings = settings,
                    onUpdateSettings = { viewModel.updateSettings(it) },
                    onBack = { closePage(MainScreenPage.MEDIA_PLAYER) },
                    modifier = modifier,
                )
            }

            MainScreenPage.DROIDBAR -> {
                DroidbarPage(
                    settings = settings,
                    onUpdateSettings = { viewModel.updateSettings(it) },
                    onOpenAppsConfig = { openPage(MainScreenPage.DROIDBAR, MainScreenPage.DROIDBAR_APPS) },
                    onBack = { closePage(MainScreenPage.DROIDBAR) },
                    modifier = modifier,
                )
            }

            MainScreenPage.DROIDBAR_APPS -> {
                DroidbarAppsConfigPage(
                    settings = settings,
                    onUpdateSettings = { viewModel.updateSettings(it) },
                    onBack = { closePage(MainScreenPage.DROIDBAR_APPS) },
                    modifier = modifier,
                )
            }

            MainScreenPage.TASKS -> {
                com.droidisland.app.tasks.TasksPage(
                    onBack = { closePage(MainScreenPage.TASKS) },
                    modifier = modifier,
                )
            }

            MainScreenPage.DISPLAY_SETTINGS -> {
                com.droidisland.app.tools.DisplaySettingsPage(
                    onBack = { closePage(MainScreenPage.DISPLAY_SETTINGS) },
                    modifier = modifier,
                )
            }

            MainScreenPage.SOUND_AND_VIBRATIONS -> {
                com.droidisland.app.tools.SoundAndVibrationsPage(
                    onBack = { closePage(MainScreenPage.SOUND_AND_VIBRATIONS) },
                    modifier = modifier,
                )
            }

            MainScreenPage.BATTERY_AND_POWER_SAVING -> {
                com.droidisland.app.tools.BatteryAndPowerSavingPage(
                    onBack = { closePage(MainScreenPage.BATTERY_AND_POWER_SAVING) },
                    modifier = modifier,
                )
            }

            MainScreenPage.NOTIFICATIONS -> {
                com.droidisland.app.tools.NotificationsSettingsPage(
                    onBack = { closePage(MainScreenPage.NOTIFICATIONS) },
                    onOpenAppFilter = {
                        appFilterQuery = ""
                        viewModel.loadInstalledApps(context)
                        showAppFilterSheet = true
                    },
                    modifier = modifier,
                )
            }

            MainScreenPage.FOCUS_PRIVACY_GESTURES -> {
                com.droidisland.app.tools.FocusPrivacyGesturesPage(
                    onBack = { closePage(MainScreenPage.FOCUS_PRIVACY_GESTURES) },
                    modifier = modifier,
                )
            }

            MainScreenPage.GENERAL -> {
                GeneralPage(
                    settings = settings,
                    onUpdateSettings = { viewModel.updateSettings(it) },
                    onBack = { closePage(MainScreenPage.GENERAL) },
                    modifier = modifier,
                )
            }

            MainScreenPage.TOOLS_ROOT -> {
                BackHandler(enabled = selectedRootTab != 0) {
                    selectedRootTab = 0
                }
                val harmonyHomeState = rememberLazyListState()
                val toolsListState = rememberLazyListState()
                val deviceInfoListState = rememberLazyListState()
                val githubUpdatesListState = rememberLazyListState()
                val activeListState =
                    when (selectedRootTab) {
                        0 -> if (harmony) harmonyHomeState else toolsListState
                        1 -> deviceInfoListState
                        2 -> githubUpdatesListState
                        else -> toolsListState
                    }
                var overscrollOffset by remember { mutableFloatStateOf(0f) }
                var lastHapticStep by remember { mutableIntStateOf(0) }

                LaunchedEffect(selectedRootTab) {
                    if (selectedRootTab != 0) {
                        overscrollOffset = 0f
                        lastHapticStep = 0
                    }
                }

                val animatedOverscroll by animateFloatAsState(
                    targetValue = if (selectedRootTab == 0) overscrollOffset else 0f,
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 280f),
                    label = "overscrollOffset",
                )

                val nestedScrollConnection =
                    remember(activeListState, selectedRootTab) {
                        object : NestedScrollConnection {
                            override fun onPreScroll(
                                available: Offset,
                                source: NestedScrollSource,
                            ): Offset {
                                if (selectedRootTab != 0) return Offset.Zero
                                if (available.y < 0 && overscrollOffset > 0f) {
                                    val consumed = available.y.coerceAtLeast(-overscrollOffset)
                                    overscrollOffset += consumed
                                    val step = (overscrollOffset / 24f).toInt()
                                    if (step < lastHapticStep) {
                                        lastHapticStep = step
                                    }
                                    return Offset(0f, consumed)
                                }
                                return Offset.Zero
                            }

                            override fun onPostScroll(
                                consumed: Offset,
                                available: Offset,
                                source: NestedScrollSource,
                            ): Offset {
                                if (selectedRootTab != 0) return Offset.Zero
                                if (available.y > 0 && activeListState.firstVisibleItemIndex == 0 &&
                                    activeListState.firstVisibleItemScrollOffset == 0
                                ) {
                                    val delta = available.y * 0.45f
                                    val nextOffset = (overscrollOffset + delta).coerceAtMost(160f)
                                    val nextStep = (nextOffset / 24f).toInt()
                                    if (nextStep > lastHapticStep && nextStep <= 3) {
                                        lastHapticStep = nextStep
                                        view.performHapticFeedback(
                                            if (nextStep == 3) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK,
                                        )
                                    }
                                    overscrollOffset = nextOffset
                                    return Offset(0f, available.y)
                                }
                                return Offset.Zero
                            }

                            override suspend fun onPreFling(available: Velocity): Velocity {
                                overscrollOffset = 0f
                                lastHapticStep = 0
                                return Velocity.Zero
                            }

                            override suspend fun onPostFling(
                                consumed: Velocity,
                                available: Velocity,
                            ): Velocity {
                                overscrollOffset = 0f
                                lastHapticStep = 0
                                return Velocity.Zero
                            }
                        }
                    }

                val expandProgress = (animatedOverscroll / 70f).coerceIn(0f, 1f)
                val smoothProgress = CubicBezierEasing(0.22f, 1f, 0.36f, 1f).transform(expandProgress)
                val appVersion =
                    remember {
                        com.droidisland.app.updates.UpdateManager
                            .getCurrentVersion(context)
                    }
                val titleSize = (20f + (smoothProgress * 8f)).sp
                val headerContentHeight = (56.dp + (smoothProgress * 58f).dp)
                val density = LocalDensity.current

                Scaffold(
                    modifier = if (harmony) modifier else modifier.nestedScroll(nestedScrollConnection),
                    topBar = {
                        if (harmony && selectedRootTab == 0) {
                            HarmonyHeader()
                        } else if (selectedRootTab == 0 || selectedRootTab == 3) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.background)
                                        .statusBarsPadding()
                                        .height(headerContentHeight)
                                        .padding(horizontal = 20.dp, vertical = 8.dp),
                                contentAlignment =
                                    BiasAlignment(
                                        horizontalBias = -1f + smoothProgress,
                                        verticalBias = 0f,
                                    ),
                            ) {
                                val appLogo =
                                    remember(context) {
                                        runCatching {
                                            context.packageManager
                                                .getApplicationIcon(context.packageName)
                                                .toBitmap()
                                                .asImageBitmap()
                                        }.getOrNull()
                                    }
                                Column(
                                    horizontalAlignment = BiasAlignment.Horizontal(-1f + smoothProgress),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (appLogo != null && smoothProgress > 0.01f) {
                                            Image(
                                                bitmap = appLogo,
                                                contentDescription = stringResource(R.string.cd_app_logo),
                                                modifier =
                                                    Modifier
                                                        .size((smoothProgress * 32f).dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .graphicsLayer {
                                                            alpha = smoothProgress
                                                            scaleX = 0.7f + 0.3f * smoothProgress
                                                            scaleY = 0.7f + 0.3f * smoothProgress
                                                        },
                                            )
                                            Spacer(modifier = Modifier.width((smoothProgress * 10f).dp))
                                        }
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = titleSize,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            letterSpacing = if (smoothProgress > 0.05f) (0.5.sp * smoothProgress) else 0.sp,
                                        )
                                    }
                                    if (smoothProgress > 0.1f) {
                                        Spacer(
                                            modifier =
                                                Modifier
                                                    .padding(top = 5.dp)
                                                    .size(width = 34.dp, height = 3.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(MaterialTheme.colorScheme.tertiary)
                                                    .alpha(smoothProgress),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height((smoothProgress * 4f).dp))
                                    Column(
                                        modifier =
                                            Modifier
                                                .height((smoothProgress * 36f).dp)
                                                .graphicsLayer {
                                                    alpha = smoothProgress
                                                    val s = 0.90f + 0.10f * smoothProgress
                                                    scaleX = s
                                                    scaleY = s
                                                    translationY = (1f - smoothProgress) * -4.dp.toPx()
                                                },
                                        horizontalAlignment = BiasAlignment.Horizontal(-1f + smoothProgress),
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.app_tagline),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        )
                                        Text(
                                            text = appVersion?.let { stringResource(R.string.app_version_short, it) } ?: "—",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.background)
                                        .statusBarsPadding(),
                            )
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                    ) {
                        var contentHeightPx by remember { mutableFloatStateOf(0f) }
                        val blurRegionPx = with(density) { 125.dp.toPx() }
                        val maxSigmaPx = with(density) { 16.dp.toPx() }

                        val progressiveBlurModifier =
                            if (!harmony && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && contentHeightPx > 0f) {
                                val startY = (contentHeightPx - blurRegionPx).coerceAtLeast(0f)
                                val endY = contentHeightPx
                                Modifier.graphicsLayer {
                                    clip = true
                                    val shader =
                                        android.graphics.RuntimeShader(PROGRESSIVE_BOTTOM_BLUR_AGSL).apply {
                                            setFloatUniform("uStartY", startY)
                                            setFloatUniform("uEndY", endY)
                                            setFloatUniform("uMaxRadius", maxSigmaPx)
                                        }
                                    renderEffect =
                                        android.graphics.RenderEffect
                                            .createRuntimeShaderEffect(shader, "content")
                                            .asComposeRenderEffect()
                                }
                            } else {
                                Modifier
                            }

                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .onGloballyPositioned { coords ->
                                        contentHeightPx = coords.size.height.toFloat()
                                    }.then(progressiveBlurModifier),
                        ) {
                            AnimatedContent(
                                targetState = selectedRootTab,
                                transitionSpec = {
                                    if (targetState > initialState) {
                                        (
                                            slideInHorizontally(
                                                initialOffsetX = { fullWidth -> fullWidth / 3 },
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                                            ) + fadeIn(animationSpec = tween(200))
                                        ).togetherWith(
                                            slideOutHorizontally(
                                                targetOffsetX = { fullWidth -> -fullWidth / 3 },
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                                            ) + fadeOut(animationSpec = tween(160)),
                                        )
                                    } else {
                                        (
                                            slideInHorizontally(
                                                initialOffsetX = { fullWidth -> -fullWidth / 3 },
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                                            ) + fadeIn(animationSpec = tween(200))
                                        ).togetherWith(
                                            slideOutHorizontally(
                                                targetOffsetX = { fullWidth -> fullWidth / 3 },
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                                            ) + fadeOut(animationSpec = tween(160)),
                                        )
                                    }
                                },
                                label = "rootBottomNavContent",
                            ) { tabIndex ->
                                if (harmony && tabIndex == 0) {
                                    HarmonyHome(
                                        settings = settings,
                                        permissionsPending = pendingPermissions.isNotEmpty(),
                                        listState = harmonyHomeState,
                                        onToggle = { viewModel.toggleEnabled(context, it) },
                                        onIsland = { openPage(MainScreenPage.TOOLS_ROOT, MainScreenPage.DROIDBUBBLE) },
                                        onClocks = { showHarmonyClocks = true },
                                        onPomodoro = { openHarmonyTool(QuickTool.POMODORO) },
                                        onBattery = { openPage(MainScreenPage.TOOLS_ROOT, MainScreenPage.BATTERY_AND_POWER_SAVING) },
                                        onTools = { openHarmonyTool() },
                                        onAppearance = {
                                            navigation = navigation
                                                .pushPage(MainScreenPage.TOOLS_ROOT, MainScreenPage.DROIDBUBBLE)
                                                .pushPage(MainScreenPage.DROIDBUBBLE, MainScreenPage.APPEARANCE)
                                        },
                                    )
                                } else if (tabIndex == 0 || tabIndex == 3) {
                                    val toolsIsScrolled by remember {
                                        derivedStateOf {
                                            toolsListState.firstVisibleItemIndex > 0 || toolsListState.firstVisibleItemScrollOffset > 6
                                        }
                                    }
                                    ProgressiveTopBlurBox(
                                        isScrolled = toolsIsScrolled,
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        LazyColumn(
                                            state = toolsListState,
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            item {
                                                HomeSupportActions(
                                                    onDonate = {
                                                        try {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppLinks.DONATE)))
                                                        } catch (_: android.content.ActivityNotFoundException) {
                                                            Toast
                                                                .makeText(
                                                                    context,
                                                                    R.string.home_donate_unavailable,
                                                                    Toast.LENGTH_SHORT,
                                                                ).show()
                                                        }
                                                    },
                                                    onOpenPlus = { showPlusPreview = true },
                                                )
                                            }

                                            item {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    UpdateCardItem(
                                                        updateState = updateState,
                                                        onCheck = { viewModel.checkForUpdates(context) },
                                                        onOpenSheet = { viewModel.openUpdateSheet() },
                                                        modifier = Modifier.weight(1f),
                                                    )

                                                    Surface(
                                                        modifier =
                                                            Modifier
                                                                .size(56.dp)
                                                                .clip(CircleShape)
                                                                .clickable { showFeedbackSheet = true },
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        contentColor = MaterialTheme.colorScheme.primary,
                                                        shadowElevation = 2.dp,
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.fillMaxSize(),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Feedback,
                                                                contentDescription = stringResource(R.string.feedback_title),
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(22.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            if (harmony) {
                                                item {
                                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedButton(onClick = { selectedRootTab = 1 }, modifier = Modifier.weight(1f)) {
                                                            Text(stringResource(R.string.nav_device_info))
                                                        }
                                                        OutlinedButton(onClick = { selectedRootTab = 2 }, modifier = Modifier.weight(1f)) {
                                                            Text(stringResource(R.string.nav_updates))
                                                        }
                                                    }
                                                }
                                            }
                                            item { SettingsBackupEntry { showSettingsBackup = true } }

                                            item {
                                                SectionHeader(
                                                    title = stringResource(R.string.home_tools_title),
                                                )
                                            }

                                            item {
                                                HomeUtilityCards(
                                                    onDroidIsland = { openPage(MainScreenPage.TOOLS_ROOT, MainScreenPage.DROIDBUBBLE) },
                                                    onDroidbar = { openPage(MainScreenPage.TOOLS_ROOT, MainScreenPage.DROIDBAR) },
                                                    onTasks = { openPage(MainScreenPage.TOOLS_ROOT, MainScreenPage.TASKS) },
                                                )
                                            }

                                            item {
                                                SceneSelector(
                                                    settings.activeScene,
                                                ) { scene -> viewModel.updateSettings { it.copy(activeScene = scene) } }
                                            }
                                            item { InstallationCheckCard(settings) }

                                            item {
                                                SectionHeader(
                                                    title = stringResource(R.string.nav_system),
                                                    icon = Icons.Default.Settings,
                                                )
                                            }

                                            item {
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    SettingsCardItem(position = GroupPosition.TOP) {
                                                        ListItem(
                                                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                                            headlineContent = {
                                                                Text(
                                                                    stringResource(R.string.nav_display_settings),
                                                                    fontWeight = FontWeight.SemiBold,
                                                                )
                                                            },
                                                            leadingContent = {
                                                                CookieIconBox(icon = Icons.Default.WbSunny)
                                                            },
                                                            trailingContent = {
                                                                Icon(
                                                                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                                                    contentDescription = stringResource(R.string.cd_open_display),
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            },
                                                            modifier =
                                                                Modifier.clickable {
                                                                    openPage(
                                                                        MainScreenPage.TOOLS_ROOT,
                                                                        MainScreenPage.DISPLAY_SETTINGS,
                                                                    )
                                                                },
                                                        )
                                                    }

                                                    SettingsCardItem(position = GroupPosition.MIDDLE) {
                                                        ListItem(
                                                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                                            headlineContent = {
                                                                Text(
                                                                    stringResource(R.string.nav_sound_vibrations),
                                                                    fontWeight = FontWeight.SemiBold,
                                                                )
                                                            },
                                                            leadingContent = {
                                                                CookieIconBox(icon = Icons.Default.VolumeUp)
                                                            },
                                                            trailingContent = {
                                                                Icon(
                                                                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                                                    contentDescription = stringResource(R.string.cd_open_sound),
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            },
                                                            modifier =
                                                                Modifier.clickable {
                                                                    openPage(
                                                                        MainScreenPage.TOOLS_ROOT,
                                                                        MainScreenPage.SOUND_AND_VIBRATIONS,
                                                                    )
                                                                },
                                                        )
                                                    }

                                                    SettingsCardItem(position = GroupPosition.MIDDLE) {
                                                        ListItem(
                                                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                                            headlineContent = {
                                                                Text(
                                                                    stringResource(R.string.nav_battery_power),
                                                                    fontWeight = FontWeight.SemiBold,
                                                                )
                                                            },
                                                            leadingContent = {
                                                                CookieIconBox(icon = Icons.Default.BatteryChargingFull)
                                                            },
                                                            trailingContent = {
                                                                Icon(
                                                                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                                                    contentDescription = stringResource(R.string.cd_open_battery),
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            },
                                                            modifier =
                                                                Modifier.clickable {
                                                                    openPage(
                                                                        MainScreenPage.TOOLS_ROOT,
                                                                        MainScreenPage.BATTERY_AND_POWER_SAVING,
                                                                    )
                                                                },
                                                        )
                                                    }

                                                    SettingsCardItem(position = GroupPosition.MIDDLE) {
                                                        ListItem(
                                                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                                            headlineContent = {
                                                                Text(
                                                                    stringResource(R.string.nav_notifications),
                                                                    fontWeight = FontWeight.SemiBold,
                                                                )
                                                            },
                                                            leadingContent = {
                                                                CookieIconBox(icon = Icons.Default.Notifications)
                                                            },
                                                            trailingContent = {
                                                                Icon(
                                                                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                                                    contentDescription = stringResource(R.string.cd_open_notifications),
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            },
                                                            modifier =
                                                                Modifier.clickable {
                                                                    openPage(
                                                                        MainScreenPage.TOOLS_ROOT,
                                                                        MainScreenPage.NOTIFICATIONS,
                                                                    )
                                                                },
                                                        )
                                                    }

                                                    SettingsCardItem(position = GroupPosition.BOTTOM) {
                                                        ListItem(
                                                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                                            headlineContent = {
                                                                Text(
                                                                    stringResource(R.string.nav_gestures),
                                                                    fontWeight = FontWeight.SemiBold,
                                                                )
                                                            },
                                                            leadingContent = {
                                                                CookieIconBox(icon = Icons.Default.TouchApp)
                                                            },
                                                            trailingContent = {
                                                                Icon(
                                                                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                                                    contentDescription = stringResource(R.string.cd_open_gestures),
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            },
                                                            modifier =
                                                                Modifier.clickable {
                                                                    openPage(
                                                                        MainScreenPage.TOOLS_ROOT,
                                                                        MainScreenPage.FOCUS_PRIVACY_GESTURES,
                                                                    )
                                                                },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else if (tabIndex == 1) {
                                    com.droidisland.app.tools.DeviceInfoTabContent(
                                        listState = deviceInfoListState,
                                    )
                                } else {
                                    com.droidisland.app.updates.GithubUpdatesTabContent(
                                        listState = githubUpdatesListState,
                                    )
                                }
                            }
                        }

                        // Progressive bottom gradient scrim below the 2-tab bar
                        val bgColor = MaterialTheme.colorScheme.background
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(115.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            colors =
                                                listOf(
                                                    Color.Transparent,
                                                    bgColor.copy(alpha = 0.35f),
                                                    bgColor.copy(alpha = 0.78f),
                                                    bgColor.copy(alpha = 0.96f),
                                                ),
                                        ),
                                    ),
                        )

                        if (harmony) {
                            HarmonyBottomNav(
                                onHome = { selectedRootTab = 0 },
                                onIsland = { openPage(MainScreenPage.TOOLS_ROOT, MainScreenPage.DROIDBUBBLE) },
                                onTools = { openHarmonyTool() },
                                onSettings = { selectedRootTab = 3 },
                                homeSelected = selectedRootTab == 0,
                                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
                            )
                        } else ShortFloatingBottomNav(
                            selectedTab = selectedRootTab,
                            onSelectTab = { newTab ->
                                if (selectedRootTab != newTab) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    selectedRootTab = newTab
                                }
                            },
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 16.dp),
                        )
                    }
                }
            }

            MainScreenPage.DROIDBUBBLE -> {
                DroidIslandSettingsPage(
                    settings = settings,
                    pendingPermissions = pendingPermissions,
                    onToggleEnabled = { enabled -> viewModel.toggleEnabled(context, enabled) },
                    onUpdateSettings = viewModel::updateSettings,
                    onNavigateTo = { page -> openPage(MainScreenPage.DROIDBUBBLE, page) },
                    onBack = { closePage(MainScreenPage.DROIDBUBBLE) },
                    onFeedback = { showFeedbackSheet = true },
                    modifier = modifier,
                )
            }
        }
    }

    // App Filter Modal Bottom Sheet
    if (showAppFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAppFilterSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.notifications_filter_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = appFilterQuery,
                    onValueChange = { appFilterQuery = it },
                    placeholder = { Text(stringResource(R.string.search_installed_apps)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                )

                Spacer(modifier = Modifier.height(12.dp))

                val filteredApps =
                    remember(installedApps, appFilterQuery) {
                        if (appFilterQuery.isBlank()) {
                            installedApps
                        } else {
                            installedApps.filter {
                                it.appName.contains(appFilterQuery, ignoreCase = true) ||
                                    it.packageName.contains(appFilterQuery, ignoreCase = true)
                            }
                        }
                    }

                if (isLoadingApps) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(400.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        ListItem(
                            headlineContent = { Text(app.appName, fontWeight = FontWeight.Medium) },
                            leadingContent = {
                                val bitmap = app.icon
                                if (bitmap != null && !bitmap.isRecycled) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)),
                                    )
                                } else {
                                    Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(36.dp))
                                }
                            },
                            trailingContent = {
                                CleanSwitch(
                                    checked = !app.isBlocked,
                                    onCheckedChange = {
                                        viewModel.toggleAppBlocked(app.packageName)
                                    },
                                )
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Update Available Pop-up Shelf / Dialog
    if (showUpdateSheet) {
        val currentUpdate =
            (updateState as? MainScreenViewModel.UpdateState.Available)?.release
                ?: (updateState as? MainScreenViewModel.UpdateState.Downloading)?.release
        val downloadingProgress = (updateState as? MainScreenViewModel.UpdateState.Downloading)?.progress

        if (currentUpdate != null) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.dismissUpdateSheet() },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.update_version_label, currentUpdate.version),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (currentUpdate.isBeta) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.badge_beta),
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text =
                                    currentUpdate.name.takeIf { it != currentUpdate.version && it != currentUpdate.tagName }
                                        ?: stringResource(R.string.update_new_release),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (currentUpdate.changelog.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.update_whats_new),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = currentUpdate.changelog,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    (updateState as? MainScreenViewModel.UpdateState.Available)?.installMessage?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (downloadingProgress != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    stringResource(R.string.update_downloading_apk),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text("${(downloadingProgress * 100).roundToInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            LinearProgressIndicator(
                                progress = { downloadingProgress },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.dismissUpdateSheet() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(stringResource(R.string.action_later))
                        }

                        Button(
                            onClick = {
                                viewModel.downloadAndInstallUpdate(context, currentUpdate)
                            },
                            enabled = downloadingProgress == null,
                            modifier = Modifier.weight(1.5f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            if (downloadingProgress != null) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.update_downloading))
                            } else {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_install_update))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettingsBackup) SettingsBackupDialog(onDismiss = { showSettingsBackup = false })
    if (showPlusPreview) PlusPreviewDialog(onDismiss = { showPlusPreview = false })

    // Feedback Bottom Sheet Dialog
    if (showFeedbackSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFeedbackSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.feedback_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.feedback_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Category Selection: M3 2-way Segmented Control
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val feedbackOptions =
                        listOf(
                            FeedbackType.BUG to stringResource(R.string.feedback_type_bug),
                            FeedbackType.FEATURE to stringResource(R.string.feedback_type_feature),
                        )
                    feedbackOptions.forEachIndexed { index, (type, label) ->
                        val isSelected = feedbackType == type
                        val segShape = getHorizontalSegmentShape(index, feedbackOptions.size, isSelected)
                        val bgColor by animateColorAsState(
                            targetValue =
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                        .copy(
                                            alpha = 0.5f,
                                        )
                                },
                            label = "feedback_type_bg",
                        )
                        val fgColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "feedback_type_fg",
                        )
                        Surface(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(segShape)
                                    .clickable { feedbackType = type },
                            shape = segShape,
                            color = bgColor,
                        ) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (type == FeedbackType.BUG) Icons.Default.BugReport else Icons.Default.Lightbulb,
                                    contentDescription = null,
                                    tint = fgColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = fgColor,
                                )
                            }
                        }
                    }
                }

                val feedbackFieldColors =
                    OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    )

                // Subject / Title input
                OutlinedTextField(
                    value = feedbackTitle,
                    onValueChange = { feedbackTitle = it },
                    label = { Text(stringResource(R.string.feedback_subject)) },
                    placeholder = {
                        Text(
                            if (feedbackType == FeedbackType.BUG) {
                                stringResource(R.string.feedback_hint_bug_subject)
                            } else {
                                stringResource(R.string.feedback_hint_feature_subject)
                            },
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = feedbackFieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Detailed Description input
                OutlinedTextField(
                    value = feedbackDescription,
                    onValueChange = { feedbackDescription = it },
                    label = { Text(stringResource(R.string.feedback_description)) },
                    placeholder = {
                        Text(
                            if (feedbackType == FeedbackType.BUG) {
                                stringResource(R.string.feedback_hint_bug_body)
                            } else {
                                stringResource(R.string.feedback_hint_feature_body)
                            },
                        )
                    },
                    minLines = 4,
                    maxLines = 7,
                    shape = RoundedCornerShape(16.dp),
                    colors = feedbackFieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.feedback_add_attachment),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Buttons: Cancel & Send
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FilledTonalButton(
                        onClick = { showFeedbackSheet = false },
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }

                    Button(
                        onClick = {
                            val subject = "[Droidisland ${if (feedbackType == FeedbackType.BUG) "Bug" else "Feature"}] ${feedbackTitle.ifBlank {
                                if (feedbackType == FeedbackType.BUG) "Bug Report" else "Feature Suggestion"
                            }}"
                            val body =
                                buildString {
                                    appendLine("Type: ${if (feedbackType == FeedbackType.BUG) "Bug Report" else "Feature Suggestion"}")
                                    if (feedbackTitle.isNotBlank()) {
                                        appendLine("Subject: $feedbackTitle")
                                    }
                                    appendLine()
                                    appendLine("Description:")
                                    appendLine(feedbackDescription.trim())
                                    appendLine()
                                    appendLine("----------------------------------------")
                                    appendLine("Device & App Info:")
                                    appendLine(
                                        "Droidisland Version: ${com.droidisland.app.updates.UpdateManager.getCurrentVersion(
                                            context,
                                        ) ?: "unknown"} (${context.packageName})",
                                    )
                                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
                                    appendLine("Android Version: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                                    appendLine("Island Enabled: ${settings.isEnabled}")
                                    appendLine("----------------------------------------")
                                }

                            // Keep the draft local; GitHub opens an empty issue composer.
                            // The user pastes the text, reviews it and attaches any files manually.
                            val opened =
                                runCatching {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("DroidIsland feedback", "$subject\n\n$body"))
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppLinks.ISSUES)))
                                }.isSuccess
                            if (!opened) return@Button

                            feedbackTitle = ""
                            feedbackDescription = ""
                            showFeedbackSheet = false
                        },
                        enabled = feedbackDescription.isNotBlank(),
                        modifier =
                            Modifier
                                .weight(1.5f)
                                .height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.feedback_send_action))
                    }
                }
            }
        }
    }
}

private const val PROGRESSIVE_BOTTOM_BLUR_AGSL = """
    uniform shader content;
    uniform float uStartY;
    uniform float uEndY;
    uniform float uMaxRadius;

    half4 main(float2 coord) {
        if (coord.y <= uStartY) {
            return content.eval(coord);
        }
        float t = clamp((coord.y - uStartY) / max(1.0, uEndY - uStartY), 0.0, 1.0);
        float radius = t * t * uMaxRadius;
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
fun ShortFloatingBottomNav(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val barBackground = colors.surfaceContainerHigh
    val barBorder = colors.outlineVariant
    val selectedBackground = colors.primary
    val selectedForeground = colors.onPrimary
    val unselectedForeground = colors.onSurfaceVariant

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = barBackground,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, barBorder),
    ) {
        Row(
            modifier =
                Modifier
                    .selectableGroup()
                    .padding(horizontal = 7.dp, vertical = 6.dp)
                    .animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tabs =
                listOf(
                    Triple(0, Icons.Default.Settings, stringResource(R.string.app_name)),
                    Triple(1, Icons.Default.Smartphone, stringResource(R.string.nav_device_info)),
                    Triple(2, Icons.Default.CloudDownload, stringResource(R.string.nav_updates)),
                )
            tabs.forEach { (idx, icon, label) ->
                val isSelected = selectedTab == idx
                val itemBg by animateColorAsState(
                    targetValue = if (isSelected) selectedBackground else Color.Transparent,
                    label = "floatingNavBg",
                )
                val itemFg by animateColorAsState(
                    targetValue = if (isSelected) selectedForeground else unselectedForeground,
                    label = "floatingNavFg",
                )
                val hPad by animateDpAsState(
                    targetValue = if (isSelected) 16.dp else 12.dp,
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f),
                    label = "navPad",
                )
                Surface(
                    modifier =
                        Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .selectable(selected = isSelected, role = androidx.compose.ui.semantics.Role.Tab) {
                                onSelectTab(idx)
                            },
                    shape = RoundedCornerShape(16.dp),
                    color = itemBg,
                    contentColor = itemFg,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .height(48.dp)
                                .padding(horizontal = hPad),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = itemFg,
                            modifier = Modifier.size(22.dp),
                        )
                        AnimatedVisibility(
                            visible = isSelected,
                            enter =
                                expandHorizontally(
                                    animationSpec = spring(dampingRatio = 0.74f, stiffness = 460f),
                                    expandFrom = Alignment.Start,
                                    clip = false,
                                ) + fadeIn(animationSpec = tween(170)),
                            exit =
                                shrinkHorizontally(
                                    animationSpec = tween(170, easing = FastOutSlowInEasing),
                                    shrinkTowards = Alignment.Start,
                                    clip = true,
                                ) + fadeOut(animationSpec = tween(110)),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = label,
                                    color = itemFg,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

enum class FeedbackType {
    BUG,
    FEATURE,
}
