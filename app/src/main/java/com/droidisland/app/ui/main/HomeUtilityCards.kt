package com.droidisland.app.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidisland.app.R

@Composable
internal fun HomeUtilityCards(
    onDroidIsland: () -> Unit,
    onDroidbar: () -> Unit,
    onTasks: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeUtilityCard(
            title = stringResource(R.string.home_island_title),
            subtitle = stringResource(R.string.home_island_description),
            icon = Icons.Default.Widgets,
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            iconBackground = colors.primary,
            iconColor = colors.onPrimary,
            outline = Color.Transparent,
            featured = true,
            onClick = onDroidIsland,
        )
        HomeUtilityCard(
            title = stringResource(R.string.nav_droidbar),
            subtitle = stringResource(R.string.home_droidbar_description),
            icon = Icons.Default.VerticalSplit,
            containerColor = colors.surfaceContainerLowest,
            contentColor = colors.onSurface,
            iconBackground = colors.secondaryContainer,
            iconColor = colors.onSecondaryContainer,
            outline = colors.outlineVariant,
            onClick = onDroidbar,
        )
        HomeUtilityCard(
            title = stringResource(R.string.nav_tasks),
            subtitle = stringResource(R.string.home_tasks_description),
            icon = Icons.Default.Bolt,
            containerColor = colors.surfaceContainerLowest,
            contentColor = colors.onSurface,
            iconBackground = colors.tertiaryContainer,
            iconColor = colors.onTertiaryContainer,
            outline = colors.outlineVariant,
            onClick = onTasks,
        )
    }
}

@Composable
private fun HomeUtilityCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    iconBackground: Color,
    iconColor: Color,
    outline: Color,
    featured: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (featured) 20.dp else 16.dp),
        color = containerColor,
        contentColor = contentColor,
        border = if (featured) null else BorderStroke(1.dp, outline),
    ) {
        Row(
            modifier = Modifier.heightIn(min = if (featured) 92.dp else 72.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(if (featured) 48.dp else 42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(iconBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = iconColor)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    title,
                    style = if (featured) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = contentColor,
            )
        }
    }
}
