package com.droidisland.app.island.clock

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** NumberFlow-inspired native digit motion. Separators stay still; Compose honors Android's duration scale. */
@Composable
internal fun ClockDigitFlow(
    value: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
) {
    val digitsStyle = style.copy(fontFamily = FontFamily.Monospace)
    val motion = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
    Row(
        modifier.clipToBounds().clearAndSetSemantics { contentDescription = value },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        value.forEach { ch ->
            if (ch in '0'..'9') {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val direction = if (targetState >= initialState) 1 else -1
                        (
                            slideInVertically(tween(140, easing = motion)) { direction * it / 2 } +
                                fadeIn(tween(110))
                        ) togetherWith
                            (
                                slideOutVertically(tween(140, easing = motion)) { -direction * it / 2 } +
                                    fadeOut(tween(100))
                            ) using SizeTransform(clip = true)
                    },
                    label = "clockDigit",
                ) { digit ->
                    Text(
                        digit.toString(),
                        style = digitsStyle,
                        color = color,
                        fontWeight = fontWeight,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            } else {
                Text(
                    ch.toString(),
                    style = digitsStyle,
                    color = color,
                    fontWeight = fontWeight,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
