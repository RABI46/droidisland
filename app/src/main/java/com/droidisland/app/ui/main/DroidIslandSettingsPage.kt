package com.droidisland.app.ui.main

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.permissions.PermissionHelper
import com.droidisland.app.permissions.PermissionItem
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.ProgressiveTopBlurBox
import com.droidisland.app.ui.components.SectionHeader
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.ui.components.getGroupedShape

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DroidIslandSettingsPage(
    settings: IslandSettings,
    pendingPermissions: List<PermissionItem>,
    onToggleEnabled: (Boolean) -> Unit,
    onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
    onNavigateTo: (MainScreenPage) -> Unit,
    onBack: () -> Unit,
    onFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)
    var isDraggingIslandActivity by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_home),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onFeedback) {
                        Icon(
                            imageVector = Icons.Default.Feedback,
                            contentDescription = stringResource(R.string.feedback_title),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
            )
        },
    ) { innerPadding ->
        val droidbubbleListState = rememberLazyListState()
        val droidbubbleIsScrolled by remember {
            derivedStateOf {
                droidbubbleListState.firstVisibleItemIndex > 0 || droidbubbleListState.firstVisibleItemScrollOffset > 6
            }
        }
        ProgressiveTopBlurBox(
            isScrolled = droidbubbleIsScrolled,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            LazyColumn(
                state = droidbubbleListState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !isDraggingIslandActivity,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // SECTION 1: PERMISSIONS (Hides individual item once granted, hides whole section when all granted!)
                if (pendingPermissions.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.setup_title),
                            icon = Icons.Default.Security,
                            badge =
                                pluralStringResource(
                                    R.plurals.setup_pending_count,
                                    pendingPermissions.size,
                                    pendingPermissions.size,
                                ),
                            badgeColor = MaterialTheme.colorScheme.error,
                        )
                    }

                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            pendingPermissions.forEachIndexed { index, perm ->
                                val position =
                                    when {
                                        pendingPermissions.size == 1 -> GroupPosition.SINGLE
                                        index == 0 -> GroupPosition.TOP
                                        index == pendingPermissions.size - 1 -> GroupPosition.BOTTOM
                                        else -> GroupPosition.MIDDLE
                                    }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = getGroupedShape(position),
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                                ) {
                                    ListItem(
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        headlineContent = {
                                            Text(
                                                perm.title,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        },
                                        leadingContent = {
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.errorContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Warning,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        },
                                        supportingContent =
                                            if (perm.id == PermissionHelper.BATTERY_OPTIMIZATION_ID) {
                                                { Text(perm.description) }
                                            } else {
                                                null
                                            },
                                        trailingContent = {
                                            Button(
                                                onClick = {
                                                    runCatching { context.startActivity(perm.createIntent(context)) }
                                                        .onFailure {
                                                            Toast
                                                                .makeText(
                                                                    context,
                                                                    R.string.installation_check_settings_failed,
                                                                    Toast.LENGTH_SHORT,
                                                                ).show()
                                                        }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                val action =
                                                    if (perm.id == PermissionHelper.BATTERY_OPTIMIZATION_ID) {
                                                        R.string.action_open
                                                    } else {
                                                        R.string.action_grant
                                                    }
                                                Text(stringResource(action), fontWeight = FontWeight.SemiBold)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // SECTION 2: MASTER ENABLE SWITCH
                item {
                    SettingsCardItem(position = GroupPosition.SINGLE, isActive = settings.isEnabled) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Text(
                                    stringResource(R.string.island_enable),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Default.PowerSettingsNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            trailingContent = {
                                CleanSwitch(
                                    checked = settings.isEnabled,
                                    onCheckedChange = { enabled ->
                                        onToggleEnabled(enabled)
                                    },
                                )
                            },
                        )
                    }
                }

                // TABS: ISLAND DIMENSIONS & APPEARANCE
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        SettingsCardItem(position = GroupPosition.TOP) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier =
                                    Modifier.clickable {
                                        onNavigateTo(MainScreenPage.DIMENSIONS)
                                    },
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.island_dimensions),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                leadingContent = {
                                    CookieIconBox(icon = Icons.Default.Straighten)
                                },
                                trailingContent = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForwardIos,
                                        contentDescription = stringResource(R.string.cd_open_dimensions),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }

                        SettingsCardItem(position = GroupPosition.MIDDLE) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier =
                                    Modifier.clickable {
                                        onNavigateTo(MainScreenPage.APPEARANCE)
                                    },
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.island_visuals),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                leadingContent = {
                                    CookieIconBox(icon = Icons.Default.Palette)
                                },
                                trailingContent = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForwardIos,
                                        contentDescription = stringResource(R.string.cd_open_visuals),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }

                        SettingsCardItem(position = GroupPosition.MIDDLE) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier =
                                    Modifier.clickable {
                                        onNavigateTo(MainScreenPage.MEDIA_PLAYER)
                                    },
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.media_player_customisation),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                leadingContent = {
                                    CookieIconBox(icon = Icons.Default.MusicNote)
                                },
                                trailingContent = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForwardIos,
                                        contentDescription = stringResource(R.string.cd_open_media_customisation),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }

                        SettingsCardItem(position = GroupPosition.BOTTOM) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable { onNavigateTo(MainScreenPage.GENERAL) },
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.page_behaviour),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                leadingContent = {
                                    CookieIconBox(icon = Icons.Default.Tune)
                                },
                                trailingContent = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForwardIos,
                                        contentDescription = stringResource(R.string.cd_open_behaviour),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    }
                }

                // SECTION 5A: ISLAND ACTIVITIES (DRAG TO REORDER PRIORITY)
                item {
                    SectionHeader(
                        title = stringResource(R.string.island_activities),
                        icon = Icons.Default.Apps,
                    )
                }

                item {
                    IslandActivityPriorityEditor(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings,
                        onDraggingChanged = { isDraggingIslandActivity = it },
                    )
                }

                item {
                    com.droidisland.app.island.clock
                        .IslandClockMenu(settings, onUpdateSettings)
                }

                item {
                    com.droidisland.app.island.quicktools
                        .QuickToolActivityPanel()
                }

                // SECTION 5B: SYSTEM ALERTS & INDICATORS (ALWAYS TOP PRIORITY)
                item {
                    SectionHeader(
                        title = stringResource(R.string.island_system_alerts),
                        icon = Icons.Default.NotificationsActive,
                    )
                }

                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        SettingsCardItem(position = GroupPosition.TOP, isActive = settings.showCharging) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.alert_charging),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                leadingContent = {
                                    Icon(
                                        Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                trailingContent = {
                                    CleanSwitch(
                                        checked = settings.showCharging,
                                        onCheckedChange = { show ->
                                            onUpdateSettings { it.copy(showCharging = show) }
                                        },
                                    )
                                },
                            )
                        }

                        SettingsCardItem(position = GroupPosition.BOTTOM, isActive = settings.showClipboard) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.alert_clipboard),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                leadingContent = {
                                    Icon(
                                        Icons.Default.ContentPaste,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                trailingContent = {
                                    CleanSwitch(
                                        checked = settings.showClipboard,
                                        onCheckedChange = { show ->
                                            onUpdateSettings { it.copy(showClipboard = show) }
                                        },
                                    )
                                },
                            )
                        }
                    }
                }

                item {
                    com.droidisland.app.island.alerts
                        .SystemAlertsSettingsCard(settings, onUpdateSettings)
                }

                item {
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}
