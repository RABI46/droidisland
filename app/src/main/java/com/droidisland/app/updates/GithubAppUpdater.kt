package com.droidisland.app.updates

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.droidisland.app.R
import com.droidisland.app.apps.InstalledAppCatalog
import com.droidisland.app.apps.InstalledAppInfo
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.ui.components.AppPickerSheet
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.ProgressiveTopBlurBox
import com.droidisland.app.ui.components.SectionHeader
import com.droidisland.app.ui.components.SettingsCardItem
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal fun showInstallOutcome(
    context: Context,
    outcome: InstallRequestResult,
) {
    val message =
        when (outcome) {
            InstallRequestResult.InstallerLaunched -> context.getString(R.string.update_install_installer_opened)
            InstallRequestResult.PermissionRequired -> context.getString(R.string.update_install_permission_pending)
            is InstallRequestResult.Failed -> outcome.message?.takeIf { it.isNotBlank() } ?: context.getString(R.string.update_install_failed)
        }
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GithubUpdatesTabContent(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
) {
    val context = LocalContext.current
    val localizedResources = LocalResources.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val repo = remember { GithubAppsRepository.getInstance(context) }
    val storageState by repo.storageState.collectAsState()
    val storageAvailable = storageState is TrackedAppsStorageState.Ready
    val apps = (storageState as? TrackedAppsStorageState.Ready)?.apps.orEmpty()

    var showAddSheet by remember { mutableStateOf(false) }
    var selectedAppForDetails by remember { mutableStateOf<TrackedGithubApp?>(null) }
    var appToLinkPackage by remember { mutableStateOf<TrackedGithubApp?>(null) }
    var isRefreshingAll by remember { mutableStateOf(false) }
    val downloadingProgressMap = remember { mutableStateMapOf<String, Float>() }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var packageSyncRequest by remember { mutableIntStateOf(0) }

    LaunchedEffect(storageAvailable) {
        if (!storageAvailable) {
            showAddSheet = false
            selectedAppForDetails = null
            appToLinkPackage = null
        }
    }

    fun openTrackedRelease(app: TrackedGithubApp) {
        if (!repo.openReleasePage(app)) {
            Toast.makeText(context, localizedResources.getString(R.string.github_open_releases_failed), Toast.LENGTH_SHORT).show()
        }
    }

    fun showTrackingMutationFailure() {
        Toast.makeText(context, localizedResources.getString(R.string.github_tracking_change_failed), Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(repo, packageSyncRequest) {
        when (repo.syncDetectedPackageNames()) {
            is PackageSyncResult.Completed -> refreshTrigger++
            PackageSyncResult.StorageUnavailable, PackageSyncResult.SaveFailed, PackageSyncResult.ObservationFailed ->
                showTrackingMutationFailure()
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    packageSyncRequest++
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)

        val pkgReceiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    ctx: Context?,
                    intent: Intent?,
                ) {
                    packageSyncRequest++
                }
            }
        val pkgFilter =
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addDataScheme("package")
            }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(pkgReceiver, pkgFilter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(pkgReceiver, pkgFilter)
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { context.unregisterReceiver(pkgReceiver) }
        }
    }

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 6
        }
    }

    ProgressiveTopBlurBox(
        isScrolled = isScrolled,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 18.dp, bottom = 6.dp, start = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.github_app_updates),
                            fontSize = 34.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalIconButton(
                            onClick = {
                                if (!isRefreshingAll && apps.isNotEmpty()) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    isRefreshingAll = true
                                    coroutineScope.launch {
                                        try {
                                            val result = repo.checkAllTrackedAppsForUpdates(sendNotifications = true)
                                            refreshTrigger++
                                            val message = when (result.status) {
                                                TrackedRefreshStatus.STORAGE_UNAVAILABLE ->
                                                    localizedResources.getString(R.string.github_refresh_storage_unavailable, result.checked)
                                                TrackedRefreshStatus.PARTIAL, TrackedRefreshStatus.FAILED ->
                                                    localizedResources.getString(R.string.github_refresh_partial, result.checked, result.failed, result.skipped)
                                                TrackedRefreshStatus.NOTHING_TO_CHECK -> localizedResources.getString(R.string.github_refresh_none)
                                                TrackedRefreshStatus.COMPLETE -> localizedResources.getString(R.string.github_refresh_complete, result.checked)
                                            }
                                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                        } finally {
                                            isRefreshingAll = false
                                        }
                                    }
                                }
                            },
                            enabled = !isRefreshingAll && apps.isNotEmpty(),
                        ) {
                            if (isRefreshingAll) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.github_refresh_releases))
                            }
                        }

                        Button(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                showAddSheet = true
                            },
                            enabled = storageAvailable,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.github_add_app), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (!storageAvailable) {
                item {
                    SettingsCardItem(position = GroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val reason = (storageState as TrackedAppsStorageState.Unavailable).reason
                            Text(
                                when (reason) {
                                    TrackedAppsStorageFailure.READ -> stringResource(R.string.github_storage_read_failed)
                                    TrackedAppsStorageFailure.MALFORMED -> stringResource(R.string.github_storage_malformed)
                                    TrackedAppsStorageFailure.WRITE -> stringResource(R.string.github_storage_write_failed)
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (reason == TrackedAppsStorageFailure.WRITE) {
                                Text(stringResource(R.string.github_storage_retry_save_explanation))
                                FilledTonalButton(onClick = {
                                    coroutineScope.launch {
                                        if (!repo.retryStorageWrite()) showTrackingMutationFailure()
                                    }
                                }) { Text(stringResource(R.string.github_storage_retry_save)) }
                            } else {
                                Text(stringResource(R.string.github_storage_retry_read_explanation))
                                FilledTonalButton(onClick = { coroutineScope.launch { repo.retryStorageRead() } }) { Text(stringResource(R.string.github_storage_retry_read)) }
                            }
                        }
                    }
                }
            } else if (apps.isEmpty()) {
                item {
                    SettingsCardItem(position = GroupPosition.SINGLE) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CookieIconBox(icon = Icons.Default.CloudDownload)
                            Text(
                                text = stringResource(R.string.github_no_tracked_apps),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.github_empty_tracking_help),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            FilledTonalButton(
                                onClick = { showAddSheet = true },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.github_add_github_app), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                item {
                    SectionHeader(title = stringResource(R.string.github_tracked_repositories, apps.size))
                }

                item {
                    val pm = context.packageManager
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        apps.forEachIndexed { index, app ->
                            val pos =
                                when {
                                    apps.size == 1 -> GroupPosition.SINGLE
                                    index == 0 -> GroupPosition.TOP
                                    index == apps.lastIndex -> GroupPosition.BOTTOM
                                    else -> GroupPosition.MIDDLE
                                }

                            val detectedPair =
                                remember(app, refreshTrigger) {
                                    repo.detectInstalledPackage(app)
                                }
                            val isInstalled = detectedPair != null
                            val installedVersion = detectedPair?.second ?: ""
                            val hasUpdate =
                                remember(isInstalled, installedVersion, app.latestVersion) {
                                    isInstalled && repo.isUpdateAvailable(installedVersion, app.latestVersion)
                                }
                            val installedAppIcon: Bitmap? =
                                remember(detectedPair?.first, refreshTrigger) {
                                    val pkg = detectedPair?.first
                                    if (!pkg.isNullOrBlank()) {
                                        runCatching {
                                            InstalledAppCatalog.drawableToBitmap(pm.getApplicationIcon(pkg))
                                        }.getOrNull()
                                    } else {
                                        null
                                    }
                                }
                            val downloadProgress = downloadingProgressMap[app.id]

                            SettingsCardItem(
                                position = pos,
                                isActive = hasUpdate,
                            ) {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedAppForDetails = app },
                                ) {
                                    ListItem(
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        leadingContent = {
                                            if (installedAppIcon != null) {
                                                Image(
                                                    bitmap = installedAppIcon.asImageBitmap(),
                                                    contentDescription = app.displayName,
                                                    modifier =
                                                        Modifier
                                                            .size(40.dp)
                                                            .clip(RoundedCornerShape(12.dp)),
                                                )
                                            } else {
                                                CookieIconBox(
                                                    icon = Icons.Default.Android,
                                                    isChecked = isInstalled,
                                                )
                                            }
                                        },
                                        headlineContent = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = app.displayName,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (app.notifyNewReleases) {
                                                    Icon(
                                                        imageVector = Icons.Default.NotificationsActive,
                                                        contentDescription = stringResource(R.string.github_notifications_enabled),
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                            }
                                        },
                                        supportingContent = {
                                            val statusText =
                                                when {
                                                    !isInstalled -> stringResource(R.string.github_status_not_installed, app.owner, app.repo, app.latestTag.ifBlank { "v${app.latestVersion}" })

                                                    hasUpdate -> stringResource(R.string.github_status_update_available, installedVersion, app.latestTag.ifBlank { "v${app.latestVersion}" })

                                                    else -> stringResource(R.string.github_status_up_to_date, installedVersion.ifBlank { app.latestVersion })
                                                }
                                            Text(
                                                text = statusText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (hasUpdate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        trailingContent = {
                                            if (downloadProgress != null) {
                                                Box(
                                                    modifier = Modifier.size(40.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    CircularProgressIndicator(
                                                        progress = { downloadProgress },
                                                        modifier = Modifier.size(28.dp),
                                                        strokeWidth = 3.dp,
                                                    )
                                                }
                                            } else if (!isInstalled) {
                                                FilledTonalIconButton(onClick = { openTrackedRelease(app) }) {
                                                    Icon(
                                                        imageVector = Icons.Default.OpenInNew,
                                                        contentDescription = stringResource(R.string.github_first_install),
                                                        tint = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            } else if (hasUpdate) {
                                                FilledTonalButton(
                                                    onClick = {
                                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                        downloadingProgressMap[app.id] = 0.01f
                                                        coroutineScope.launch {
                                                            val outcome =
                                                                repo.downloadAndInstallApk(app) { p ->
                                                                    downloadingProgressMap[app.id] = p
                                                                }
                                                            downloadingProgressMap.remove(app.id)
                                                            showInstallOutcome(context, outcome)
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                ) {
                                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(stringResource(R.string.github_update_action), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = stringResource(R.string.github_installed),
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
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

    // Add GitHub App Bottom Sheet
    if (showAddSheet && storageAvailable) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var githubInput by remember { mutableStateOf("") }
        var notifyReleases by remember { mutableStateOf(true) }
        var isVerifying by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        ModalBottomSheet(
            onDismissRequest = { if (!isVerifying) showAddSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.github_add_github_app),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.github_add_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = githubInput,
                    onValueChange = {
                        githubInput = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.github_repository_link)) },
                    placeholder = { Text("https://github.com/owner/repo") },
                    leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    isError = errorMessage != null,
                )

                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(stringResource(R.string.github_notify_new_releases), fontWeight = FontWeight.SemiBold)
                        },
                        supportingContent = {
                            Text(
                                stringResource(R.string.github_notify_new_releases_help),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.NotificationsActive,
                                isChecked = notifyReleases,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = notifyReleases,
                                onCheckedChange = { notifyReleases = it },
                            )
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { showAddSheet = false },
                        enabled = !isVerifying,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }

                    Button(
                        onClick = {
                            val parsed = repo.parseGithubUrl(githubInput)
                            if (parsed == null) {
                                errorMessage = localizedResources.getString(R.string.github_invalid_repository)
                                return@Button
                            }
                            isVerifying = true
                            errorMessage = null
                            coroutineScope.launch {
                                val (owner, repoName) = parsed
                                val result = repo.fetchLatestAndroidRelease(owner, repoName)
                                isVerifying = false
                                if (result is GithubReleaseFetchResult.Rejected) {
                                    errorMessage = result.reason
                                } else if (result is GithubReleaseFetchResult.Error) {
                                    errorMessage = result.reason
                                } else if (result is GithubReleaseFetchResult.Found) {
                                    val tempApp =
                                        TrackedGithubApp(
                                            id = "${owner.lowercase()}_${repoName.lowercase()}",
                                            owner = owner,
                                            repo = repoName,
                                            displayName = repoName,
                                            notifyNewReleases = notifyReleases,
                                            latestTag = result.tagName,
                                            latestVersion = result.version,
                                            latestReleaseName = result.releaseName,
                                            latestChangelog = result.changelog,
                                            apkDownloadUrl = result.apkDownloadUrl,
                                            apkFileName = result.apkFileName,
                                            apkSizeBytes = result.apkSizeBytes,
                                            lastNotifiedTag = result.tagName,
                                            lastCheckedTimeMs = System.currentTimeMillis(),
                                        )
                                    val detected = repo.detectInstalledPackage(tempApp)
                                    val detectedPkg = detected?.first ?: ""
                                    val resolvedName =
                                        if (detectedPkg.isNotBlank()) {
                                            runCatching {
                                                val pm = context.packageManager
                                                val ai =
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        pm.getApplicationInfo(detectedPkg, PackageManager.ApplicationInfoFlags.of(0))
                                                    } else {
                                                        @Suppress("DEPRECATION")
                                                        pm.getApplicationInfo(detectedPkg, 0)
                                                    }
                                                pm.getApplicationLabel(ai).toString().takeIf { it.isNotBlank() }
                                            }.getOrNull() ?: repoName
                                        } else {
                                            repoName
                                        }
                                    if (repo.addOrUpdateApp(
                                            tempApp.copy(detectedPackageName = detectedPkg, displayName = resolvedName),
                                        )
                                    ) {
                                        refreshTrigger++
                                        showAddSheet = false
                                        Toast.makeText(context, localizedResources.getString(R.string.github_added, owner, repoName), Toast.LENGTH_SHORT).show()
                                    } else {
                                        errorMessage = localizedResources.getString(R.string.github_tracking_save_failed)
                                    }
                                }
                            }
                        },
                        enabled = !isVerifying && githubInput.isNotBlank(),
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (isVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.github_verifying_apk))
                        } else {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.github_add_app), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Details / Manage App Bottom Sheet
    val currentApp = apps.firstOrNull { it.id == selectedAppForDetails?.id }
    if (currentApp != null && storageAvailable) {
        val detectedPair = remember(currentApp, refreshTrigger) { repo.detectInstalledPackage(currentApp) }
        val isInstalled = detectedPair != null
        val installedVersion = detectedPair?.second ?: ""
        val hasUpdate = isInstalled && repo.isUpdateAvailable(installedVersion, currentApp.latestVersion)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val downloadProgress = downloadingProgressMap[currentApp.id]

        ModalBottomSheet(
            onDismissRequest = { selectedAppForDetails = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentApp.displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.github_repo_latest, currentApp.owner, currentApp.repo, currentApp.latestTag),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                if (repo.removeApp(currentApp.id)) {
                                    if (selectedAppForDetails?.id == currentApp.id) selectedAppForDetails = null
                                } else {
                                    showTrackingMutationFailure()
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.github_remove_app),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                // Notification Toggle & Installed Package Link
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SettingsCardItem(position = GroupPosition.TOP, isActive = currentApp.notifyNewReleases) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text(stringResource(R.string.github_release_notifications), fontWeight = FontWeight.SemiBold) },
                            supportingContent = {
                                Text(
                                    stringResource(R.string.github_release_notifications_help),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            leadingContent = {
                                CookieIconBox(
                                    icon = Icons.Default.NotificationsActive,
                                    isChecked = currentApp.notifyNewReleases,
                                )
                            },
                            trailingContent = {
                                CleanSwitch(
                                    checked = currentApp.notifyNewReleases,
                                    onCheckedChange = { enabled ->
                                        coroutineScope.launch {
                                            val updated = repo.setReleaseNotificationsEnabled(currentApp.id, enabled)
                                            if (updated != null) {
                                                if (selectedAppForDetails?.id == currentApp.id) selectedAppForDetails = updated
                                            } else {
                                                showTrackingMutationFailure()
                                            }
                                        }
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
                                    appToLinkPackage = currentApp
                                },
                            headlineContent = {
                                Text(
                                    text = if (isInstalled) stringResource(R.string.github_detected, detectedPair?.first.orEmpty()) else stringResource(R.string.github_not_detected),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = if (isInstalled) stringResource(R.string.github_linked_app_help, installedVersion) else stringResource(R.string.github_link_app_help),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            leadingContent = {
                                CookieIconBox(
                                    icon = if (isInstalled) Icons.Default.CheckCircle else Icons.Default.Link,
                                    isChecked = isInstalled,
                                )
                            },
                        )
                    }
                }

                if (currentApp.latestChangelog.isNotBlank()) {
                    Surface(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.github_release_notes, currentApp.latestTag),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = currentApp.latestChangelog,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                if (downloadProgress != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stringResource(R.string.github_downloading_file, currentApp.apkFileName), fontSize = 12.sp)
                            Text(stringResource(R.string.github_download_percent, (downloadProgress * 100).roundToInt()), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { downloadProgress },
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
                        onClick = { openTrackedRelease(currentApp) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GitHub")
                    }

                    Button(
                        onClick = action@{
                            if (!isInstalled) {
                                openTrackedRelease(currentApp)
                                return@action
                            }
                            downloadingProgressMap[currentApp.id] = 0.01f
                            coroutineScope.launch {
                                val outcome =
                                    repo.downloadAndInstallApk(currentApp) { p ->
                                        downloadingProgressMap[currentApp.id] = p
                                    }
                                downloadingProgressMap.remove(currentApp.id)
                                showInstallOutcome(context, outcome)
                            }
                        },
                        enabled = downloadProgress == null && (!isInstalled || (hasUpdate && currentApp.apkDownloadUrl.isNotBlank())),
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            when {
                                !isInstalled -> stringResource(R.string.github_open)
                                hasUpdate -> stringResource(R.string.action_install_update)
                                else -> stringResource(R.string.update_up_to_date)
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    val targetApp = apps.firstOrNull { it.id == appToLinkPackage?.id }
    if (targetApp != null && storageAvailable) {
        AppPickerSheet(
            onDismiss = { appToLinkPackage = null },
            onSelectApp = { selectedBarApp: InstalledAppInfo ->
                coroutineScope.launch {
                    if (repo.linkInstalledPackage(targetApp.id, selectedBarApp.packageName, selectedBarApp.label)) {
                        refreshTrigger++
                        if (appToLinkPackage?.id == targetApp.id) appToLinkPackage = null
                    } else {
                        showTrackingMutationFailure()
                    }
                }
            },
        )
    }
}
