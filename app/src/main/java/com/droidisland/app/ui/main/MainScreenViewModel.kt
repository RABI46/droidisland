package com.droidisland.app.ui.main

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.droidisland.app.apps.InstalledAppCatalog
import com.droidisland.app.data.SettingsRepository
import com.droidisland.app.data.attemptSettingsWrite
import com.droidisland.app.data.safeSettingsOnReadFailure
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.permissions.PermissionHelper
import com.droidisland.app.permissions.PermissionItem
import com.droidisland.app.service.IslandOverlayService
import com.droidisland.app.updates.ApkDownloadResult
import com.droidisland.app.updates.InstallRequestResult
import com.droidisland.app.updates.InstallerOwner
import com.droidisland.app.updates.InstallerRequest
import com.droidisland.app.updates.pendingInstallerOwnership
import com.droidisland.app.updates.showInstallOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppItem(
    val packageName: String,
    val appName: String,
    val icon: Bitmap? = null,
    val isBlocked: Boolean = false,
)

class MainScreenViewModel(
    private val repository: SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<IslandSettings> =
        repository.observedSettingsFlow
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = safeSettingsOnReadFailure(),
            )

    private val _pendingPermissions = MutableStateFlow<List<PermissionItem>>(emptyList())
    val pendingPermissions: StateFlow<List<PermissionItem>> = _pendingPermissions.asStateFlow()

    private val _installedApps = MutableStateFlow<List<AppItem>>(emptyList())
    val installedApps: StateFlow<List<AppItem>> =
        combine(_installedApps, settings) { apps, currentSettings ->
            apps.map { it.copy(isBlocked = it.packageName in currentSettings.blockedPackages) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    sealed interface UpdateState {
        data object Idle : UpdateState

        data object Checking : UpdateState

        data object UpToDate : UpdateState

        data class Available(
            val release: com.droidisland.app.updates.AppReleaseInfo,
            val installMessage: String? = null,
        ) : UpdateState

        data class Downloading(
            val release: com.droidisland.app.updates.AppReleaseInfo,
            val progress: Float,
        ) : UpdateState

        data class Error(
            val message: String,
        ) : UpdateState
    }

    private var selfInstallRequest: InstallerRequest? = null
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _showUpdateSheet = MutableStateFlow(false)
    val showUpdateSheet: StateFlow<Boolean> = _showUpdateSheet.asStateFlow()

    fun dismissUpdateSheet() {
        _showUpdateSheet.value = false
    }

    fun openUpdateSheet() {
        if (_updateState.value is UpdateState.Available || _updateState.value is UpdateState.Downloading) {
            _showUpdateSheet.value = true
        }
    }

    fun checkForUpdates(context: Context) {
        viewModelScope.launch {
            com.droidisland.app.updates.UpdateManager
                .cancelPendingSelfUpdate()
            selfInstallRequest = null
            _updateState.value = UpdateState.Checking
            when (
                val result =
                    com.droidisland.app.updates.UpdateManager
                        .checkGithubUpdates(context, force = true)
            ) {
                is com.droidisland.app.updates.UpdateCheckResult.UpdateAvailable -> {
                    _updateState.value = UpdateState.Available(result.release)
                    _showUpdateSheet.value = true
                }

                is com.droidisland.app.updates.UpdateCheckResult.UpToDate -> {
                    _updateState.value = UpdateState.UpToDate
                }

                is com.droidisland.app.updates.UpdateCheckResult.Error -> {
                    _updateState.value = UpdateState.Error(result.message)
                }
            }
        }
    }

    fun downloadAndInstallUpdate(
        context: Context,
        release: com.droidisland.app.updates.AppReleaseInfo,
    ) {
        viewModelScope.launch {
            val installer = com.droidisland.app.updates.UpdateManager
            val request = installer.beginSelfInstall(release)
            selfInstallRequest = request
            var retained = false
            try {
                _updateState.value = UpdateState.Downloading(release, 0.01f)
                val download = installer.downloadApk(context, release) { progress ->
                    if (selfInstallRequest === request) {
                        _updateState.value = UpdateState.Downloading(release, progress)
                    }
                }
                val outcome = when (download) {
                    is ApkDownloadResult.Verified -> installer.installApk(context, download.file, release, request)
                    is ApkDownloadResult.Failed -> InstallRequestResult.Failed(download.reason)
                }
                retained = outcome == InstallRequestResult.PermissionRequired
                if (selfInstallRequest === request) presentInstallOutcome(context, release, outcome)
            } finally {
                if (!retained) {
                    pendingInstallerOwnership.cancel(request)
                    if (selfInstallRequest === request) selfInstallRequest = null
                }
            }
        }
    }

    private fun presentInstallOutcome(
        context: Context,
        release: com.droidisland.app.updates.AppReleaseInfo,
        outcome: InstallRequestResult,
    ) {
        val message =
            when (outcome) {
                InstallRequestResult.InstallerLaunched -> {
                    Toast.makeText(
                        context,
                        com.droidisland.app.R.string.update_install_installer_opened,
                        Toast.LENGTH_LONG,
                    ).show()
                    null
                }
                InstallRequestResult.PermissionRequired -> context.getString(com.droidisland.app.R.string.update_install_permission_pending)
                is InstallRequestResult.Failed -> outcome.message ?: context.getString(com.droidisland.app.R.string.update_install_failed)
            }
        _updateState.value = UpdateState.Available(release, message)
        _showUpdateSheet.value = outcome != InstallRequestResult.InstallerLaunched
    }

    fun refreshUpdateStateOnResume(context: Context) {
        val installer = com.droidisland.app.updates.UpdateManager
        // A single host resume handles whichever explicit request owns the permission handoff.
        pendingInstallerOwnership.resume { context.packageManager.canRequestPackageInstalls() }?.let { resumed ->
            when (val owner = resumed.owner) {
                is InstallerOwner.Self -> {
                    if (resumed.outcome != InstallRequestResult.PermissionRequired) selfInstallRequest = null
                    val state = _updateState.value
                    if (state is UpdateState.Available && state.release == owner.release) {
                        presentInstallOutcome(context, owner.release, resumed.outcome)
                    } else {
                        showInstallOutcome(context, resumed.outcome)
                    }
                }
                is InstallerOwner.Tracked -> showInstallOutcome(context, resumed.outcome)
            }
        }
        val current = installer.getCurrentVersion(context)
        val state = _updateState.value
        if (state is UpdateState.Available &&
            com.droidisland.app.updates.compareSelfRelease(current, state.release) == com.droidisland.app.updates.UpdateCheckResult.UpToDate
        ) {
            _updateState.value = UpdateState.UpToDate
            _showUpdateSheet.value = false
        }
    }

    fun checkPermissions(context: Context) {
        _pendingPermissions.value = PermissionHelper.getPendingPermissions(context)
    }

    val settingsReadFailed = repository.readFailed
    private val _settingsWriteFailures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val settingsWriteFailures = _settingsWriteFailures.asSharedFlow()

    private suspend fun writeSettings(update: (IslandSettings) -> IslandSettings): Boolean {
        val saved = attemptSettingsWrite { repository.updateSettings(update) }
        if (!saved) _settingsWriteFailures.emit(Unit)
        return saved
    }

    fun updateSettings(update: (IslandSettings) -> IslandSettings) {
        viewModelScope.launch {
            writeSettings(update)
        }
    }

    fun toggleEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        viewModelScope.launch {
            if (!writeSettings { it.copy(isEnabled = enabled) }) return@launch
            if (enabled && PermissionHelper.isOverlayGranted(context)) {
                com.droidisland.app.util.StartupGuard
                    .reset(context)
                IslandOverlayService.start(context)
            } else {
                IslandOverlayService.stop(context)
            }
        }
    }

    fun loadInstalledApps(context: Context) {
        if (_installedApps.value.isNotEmpty() || _isLoadingApps.value) return
        viewModelScope.launch {
            _isLoadingApps.value = true
            try {
                _installedApps.value =
                    withContext(Dispatchers.IO) {
                        InstalledAppCatalog.getLauncherApps(context).map { app ->
                            AppItem(
                                packageName = app.packageName,
                                appName = app.label,
                                icon = app.iconBitmap,
                            )
                        }
                    }
            } finally {
                _isLoadingApps.value = false
            }
        }
    }

    fun toggleAppBlocked(packageName: String) {
        viewModelScope.launch {
            writeSettings { current ->
                val blocked = current.blockedPackages.toMutableSet()
                if (!blocked.add(packageName)) blocked.remove(packageName)
                current.copy(blockedPackages = blocked)
            }
        }
    }
}
