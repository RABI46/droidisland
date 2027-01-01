package com.droidisland.app.ui.main

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SectionHeader
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.util.AppLinks
import com.droidisland.app.updates.UpdateManager

/**
 * About block: repository, installed version and a donation entry point.
 * Shares the grouped-card geometry of the settings pages so it reads as one system.
 */
@Composable
fun SupportSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val version = remember { UpdateManager.getCurrentVersion(context) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var showDonationOptions by rememberSaveable { mutableStateOf(false) }
    if (showDonationOptions) DonationOptionsDialog(onDismiss = { showDonationOptions = false })

    SectionHeader(title = stringResource(R.string.about_section_title))

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsCardItem(position = GroupPosition.TOP) {
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier =
                    Modifier.clickableRow {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppLinks.REPOSITORY)))
                        }
                    },
                leadingContent = {
                    Icon(Icons.Outlined.Code, contentDescription = null, tint = muted)
                },
                headlineContent = {
                    Text(stringResource(R.string.about_source_title), fontWeight = FontWeight.SemiBold)
                },
                supportingContent = {
                    Text(
                        text = "github.com/RABI46/droidisland",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingContent = {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForwardIos,
                        contentDescription = stringResource(R.string.about_open_repository),
                        tint = muted.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }

        SettingsCardItem(position = GroupPosition.MIDDLE) {
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = muted)
                },
                headlineContent = {
                    Text(stringResource(R.string.about_version_title), fontWeight = FontWeight.SemiBold)
                },
                supportingContent = {
                    Text(stringResource(R.string.about_version_subtitle, version ?: "—"))
                },
            )
        }

        SettingsCardItem(position = GroupPosition.BOTTOM) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = muted)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.about_support_title),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            stringResource(R.string.about_support_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                DonateButton(
                    onClick = { showDonationOptions = true },
                )
            }
        }
    }
}

@Composable
private fun DonateButton(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        label = "donatePressScale",
    )

    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .scale(scale),
    ) {
        Icon(
            Icons.Outlined.FavoriteBorder,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.about_support_button), fontWeight = FontWeight.SemiBold)
    }
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier =
    this.then(
        Modifier.clickable(
            role = Role.Button,
            onClick = onClick,
        ),
    )
