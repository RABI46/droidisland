package com.droidisland.app.theme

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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(primary = Purple80, secondary = PurpleGrey80, tertiary = Pink80)

private val LightColorScheme =
  lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40,
  )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DroidislandTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Dynamic color is available on Android 12+
  dynamicColor: Boolean = true,
  fontFamily: androidx.compose.ui.text.font.FontFamily = GoogleSansFlex,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialExpressiveTheme(
    colorScheme = colorScheme,
    typography = createTypography(fontFamily),
    motionScheme = MotionScheme.expressive(),
    content = content
  )
}

@Composable
fun CleanSwitch(
  checked: Boolean,
  onCheckedChange: ((Boolean) -> Unit)?,
  modifier: Modifier = Modifier,
  enabled: Boolean = true
) {
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val trackColor by animateColorAsState(
    targetValue = when {
      !enabled && checked -> MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
      !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
      checked -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.surfaceContainerHighest
    },
    label = "cleanSwitchTrack"
  )
  val thumbColor by animateColorAsState(
    targetValue = when {
      !enabled && checked -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
      !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
      checked -> MaterialTheme.colorScheme.onPrimary
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    },
    label = "cleanSwitchThumb"
  )
  val thumbOffset by animateDpAsState(
    targetValue = if (checked) 13.dp else 3.dp,
    animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
    label = "cleanSwitchOffset"
  )

  val toggleModifier = if (onCheckedChange != null) {
    Modifier.toggleable(
      value = checked,
      interactionSource = interactionSource,
      indication = null,
      enabled = enabled,
      role = Role.Switch,
      onValueChange = {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        onCheckedChange(it)
      }
    )
  } else {
    Modifier
  }

  Box(
    modifier = modifier
      .width(38.dp)
      .height(28.dp)
      .clip(CircleShape)
      .background(trackColor)
      .then(toggleModifier),
    contentAlignment = Alignment.CenterStart
  ) {
    Box(
      modifier = Modifier
        .offset(x = thumbOffset)
        .size(22.dp)
        .clip(CircleShape)
        .background(thumbColor)
    )
  }
}
