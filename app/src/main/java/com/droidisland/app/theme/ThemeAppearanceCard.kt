package com.droidisland.app.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.theme.AppAppearancePolicy.Accent
import com.droidisland.app.theme.AppAppearancePolicy.Mode

/** This picker controls the application chrome, not the floating island's style. */
@Composable
fun ThemeAppearanceCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val current = rememberAppAppearance()
    val systemDark = isSystemInDarkTheme()
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.appearance_app_theme_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.appearance_app_theme_help),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.selectableGroup()) {
                Mode.values().forEach { mode ->
                    val preview = appearanceColorScheme(AppAppearancePolicy.resolve(mode, current.accent, systemDark))
                    val title =
                        when (mode) {
                            Mode.SYSTEM -> R.string.appearance_app_theme_system
                            Mode.LIGHT -> R.string.appearance_app_theme_light
                            Mode.AMOLED -> R.string.appearance_app_theme_amoled
                            Mode.PORCELAIN -> R.string.appearance_app_theme_classic
                            Mode.HARMONY -> R.string.harmony_theme
                        }
                    ChoiceRow(
                        selected = current.mode == mode,
                        title = stringResource(title),
                        onSelect = { AppAppearanceStore.setMode(context, mode) },
                        preview = { PalettePreview(preview) },
                    )
                }
            }
            if (current.mode != Mode.PORCELAIN && current.mode != Mode.HARMONY) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    stringResource(R.string.appearance_app_theme_accent),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(Modifier.selectableGroup()) {
                    Accent.values().forEach { accent ->
                        val preview = appearanceColorScheme(AppAppearancePolicy.resolve(current.mode, accent, systemDark))
                        ChoiceRow(
                            selected = current.accent == accent,
                            title =
                                stringResource(
                                    if (accent ==
                                        Accent.LAGOON
                                    ) {
                                        R.string.appearance_app_theme_lagoon
                                    } else {
                                        R.string.appearance_app_theme_blue
                                    },
                                ),
                            onSelect = { AppAppearanceStore.setAccent(context, accent) },
                            preview = {
                                Box(Modifier.size(28.dp).background(preview.primary, CircleShape))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    selected: Boolean,
    title: String,
    onSelect: () -> Unit,
    preview: @Composable () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                .heightIn(min = 52.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        preview()
        Text(
            title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
        RadioButton(selected = selected, onClick = null)
    }
}

/** Small, self-contained sample of background, card, text and accent roles. */
@Composable
private fun PalettePreview(scheme: ColorScheme) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .size(width = 42.dp, height = 30.dp)
            .clip(shape)
            .background(scheme.background)
            .border(1.dp, scheme.outline, shape)
            .padding(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(scheme.surfaceContainerHigh, RoundedCornerShape(4.dp)).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(Modifier.size(7.dp).background(scheme.primary, CircleShape))
            Box(Modifier.weight(1f).size(height = 3.dp, width = 8.dp).background(scheme.onSurface, CircleShape))
        }
    }
}
