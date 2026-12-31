package com.droidisland.app.ui.main

import android.app.NotificationManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.droidisland.app.R
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.permissions.PermissionHelper
import com.droidisland.app.service.IslandOverlayService
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SettingsCardItem

private data class Checks(
    val overlay: Boolean,
    val accessibility: Boolean,
    val listener: Boolean,
    val postingGranted: Boolean,
    val appNotificationsEnabled: Boolean,
) {
    val canPost: Boolean get() = postingGranted && appNotificationsEnabled
}

private fun readChecks(context: Context): Checks {
    val manager = context.getSystemService(NotificationManager::class.java)
    return Checks(
        overlay = PermissionHelper.isOverlayGranted(context),
        accessibility = PermissionHelper.isAccessibilityGranted(context),
        listener = PermissionHelper.isNotificationListenerGranted(context),
        postingGranted = PermissionHelper.isNotificationPostingGranted(context),
        appNotificationsEnabled = manager?.areNotificationsEnabled() == true,
    )
}

@Composable
internal fun InstallationCheckCard(settings: IslandSettings) {
    var open by rememberSaveable { mutableStateOf(false) }
    SettingsCardItem(position = GroupPosition.SINGLE) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(role = Role.Button) { open = true },
            leadingContent = { CookieIconBox(icon = Icons.Default.Notifications) },
            headlineContent = {
                Text(stringResource(R.string.installation_check_title), fontWeight = FontWeight.SemiBold)
            },
            supportingContent = { Text(stringResource(R.string.installation_check_summary)) },
        )
    }

    if (open) InstallationCheckDialog(settings, onClose = { open = false })
}

@Composable
private fun InstallationCheckDialog(
    settings: IslandSettings,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var checks by remember(context) { mutableStateOf(readChecks(context)) }
    var statusRes by remember { mutableStateOf<Int?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        checks = readChecks(context)
    }

    fun openPermission(id: String) {
        val missing = PermissionHelper.getPendingPermissions(context).firstOrNull { it.id == id }
        if (missing == null) {
            checks = readChecks(context)
        } else {
            runCatching { context.startActivity(missing.createIntent(context)) }
                .onFailure { statusRes = R.string.installation_check_settings_failed }
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.installation_check_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CheckLine(R.string.permission_overlay_title, checks.overlay) { openPermission("overlay") }
                CheckLine(R.string.permission_accessibility_title, checks.accessibility) { openPermission("accessibility") }
                CheckLine(R.string.permission_media_title, checks.listener) { openPermission("notification_listener") }
                CheckLine(R.string.permission_post_title, checks.canPost)
                CheckLine(R.string.installation_check_bubble_enabled, settings.isEnabled)
                CheckLine(R.string.nav_droidbar, settings.droidbarEnabled)
                CheckLine(R.string.installation_check_bubble_alerts, settings.showNotifications)
                Text(stringResource(R.string.privacy_overlays_hidden_locked))

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        statusRes = IslandOverlayService.showInstallationPreview()
                        if (statusRes == null) onClose()
                        checks = readChecks(context)
                    },
                ) {
                    Text(stringResource(R.string.installation_check_preview))
                }
                Text(stringResource(R.string.installation_check_preview_note))

                statusRes?.let {
                    Text(
                        stringResource(it),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) } },
    )
}

@Composable
private fun CheckLine(
    labelRes: Int,
    enabled: Boolean,
    onMissingClick: (() -> Unit)? = null,
) {
    val label = stringResource(labelRes)
    val state =
        stringResource(
            R.string.installation_check_state,
            label,
            stringResource(if (enabled) R.string.installation_check_on else R.string.installation_check_off),
        )
    if (!enabled && onMissingClick != null) {
        ListItem(
            modifier = Modifier.clickable(role = Role.Button, onClick = onMissingClick),
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text(state, style = MaterialTheme.typography.bodyMedium) },
            supportingContent = { Text(stringResource(R.string.installation_check_open_permission)) },
        )
    } else {
        Text(state, style = MaterialTheme.typography.bodyMedium)
    }
}
