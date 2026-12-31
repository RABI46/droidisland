package com.droidisland.app.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val AppShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DroidislandTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Stable app-specific colours, independent of the wallpaper by default.
    dynamicColor: Boolean = false,
    fontFamily: androidx.compose.ui.text.font.FontFamily = GoogleSansFlex,
    content: @Composable () -> Unit,
) {
    val appearance = rememberAppAppearance()
    val palette = AppAppearancePolicy.resolve(appearance.mode, appearance.accent, darkTheme)
    val useDark = AppAppearancePolicy.isDark(palette)
    val colorScheme =
        if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            appearance.mode == AppAppearancePolicy.Mode.SYSTEM
        ) {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            appearanceColorScheme(palette)
        }
    // Edge-to-edge's default follows Android's theme, not a local theme override.
    // Keep status/navigation glyph contrast correct as the user changes appearance.
    val view = LocalView.current
    val activity =
        remember(view) {
            generateSequence<Context>(view.context) { current ->
                (current as? ContextWrapper)?.baseContext?.takeIf { it !== current }
            }.filterIsInstance<Activity>().firstOrNull()
        }
    SideEffect {
        activity?.let {
            WindowCompat.getInsetsController(it.window, view).apply {
                isAppearanceLightStatusBars = !useDark
                isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        typography = createTypography(fontFamily),
        shapes = AppShapes,
        // Standard motion for the high-frequency settings surface: expressive springs on
        // every toggle made routine interactions feel heavy.
        motionScheme = MotionScheme.standard(),
        content = content,
    )
}

@Composable
fun CleanSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val trackColor by animateColorAsState(
        targetValue =
            when {
                !enabled && checked -> MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
                checked -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surfaceContainerHighest
            },
        label = "cleanSwitchTrack",
    )
    val thumbColor by animateColorAsState(
        targetValue =
            when {
                !enabled && checked -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                checked -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        label = "cleanSwitchThumb",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 13.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "cleanSwitchOffset",
    )

    val toggleModifier =
        if (onCheckedChange != null) {
            Modifier.toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onCheckedChange(it)
                },
            )
        } else {
            Modifier
        }

    Box(
        modifier =
            modifier
                // Visual size stays 38×28 dp; the touch target is expanded to the 48 dp minimum.
                .minimumInteractiveComponentSize()
                .width(38.dp)
                .height(28.dp)
                .clip(CircleShape)
                .background(trackColor)
                .then(toggleModifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier =
                Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(thumbColor),
        )
    }
}
