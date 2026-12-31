package com.droidisland.app.island.charging

import com.droidisland.app.island.clock.interactiveElapsed
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R

private val ChargeMint = Color(0xFF7CE8A0)
private val ChargeMuted = Color(0xFFB4B8BA)

/** Uses only the Android measurements received during this plug-in session. */
@Composable
internal fun AdvancedChargeCard(
    onOpenBattery: () -> Unit,
    scale: Float = 1f,
) {
    val telemetry by IslandChargeTelemetry.state.collectAsState()
    val now = interactiveElapsed(telemetry != null, intervalMs = CHARGE_MINUTE_MS)
    val session = telemetry
    val current = session?.percent
    val stateLabel =
        when {
            current == 100 -> stringResource(R.string.charge_advanced_full)
            session?.charging == true -> stringResource(R.string.charge_advanced_charging)
            session != null -> stringResource(R.string.charge_advanced_paused)
            else -> stringResource(R.string.charge_advanced_waiting)
        }
    val temperature =
        session?.temperatureC?.let { stringResource(R.string.charge_advanced_temperature, it) }
            ?: stringResource(R.string.charge_advanced_temp_unknown)
    val power = session?.watts?.let { stringResource(R.string.charge_advanced_power, it) }
    val estimate = session?.let { it.estimateAt(maxOf(now, it.sampledAtMs)) }
    val estimateText =
        when (estimate?.source) {
            ChargeEstimateSource.SYSTEM -> {
                stringResource(R.string.charge_advanced_eta_system, estimate.minutes)
            }

            ChargeEstimateSource.OBSERVED -> {
                stringResource(R.string.charge_advanced_eta_observed, estimate.minutes)
            }

            null -> {
                if (current == 100) {
                    stringResource(R.string.charge_advanced_full)
                } else {
                    stringResource(R.string.charge_advanced_eta_unknown)
                }
            }
        }
    val points = session?.points.orEmpty()
    val duration = session?.let { ((now - it.observedSinceMs).coerceAtLeast(0) / CHARGE_MINUTE_MS).toInt() }
    val historyLabel =
        when {
            points.size >= 2 && duration != null -> {
                stringResource(R.string.charge_advanced_history_summary, points.first().percent, points.last().percent, duration)
            }

            duration != null -> {
                stringResource(R.string.charge_advanced_history_wait, duration)
            }

            else -> {
                stringResource(R.string.charge_advanced_history_empty)
            }
        }
    val captionSize = (12f * scale).coerceIn(11f, 14f).sp

    Column(
        modifier =
            Modifier.fillMaxSize().clickable(
                onClickLabel = stringResource(R.string.cd_open_battery),
                onClick = onOpenBattery,
            ),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    current?.let { "$it%" } ?: "—",
                    color = ChargeMint,
                    fontWeight = FontWeight.Bold,
                    fontSize = (24f * scale).coerceIn(20f, 28f).sp,
                )
                Text(
                    stateLabel,
                    color = ChargeMuted,
                    fontSize = captionSize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    temperature,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (14f * scale).coerceIn(12f, 16f).sp,
                    maxLines = 1,
                )
                if (power != null) Text(power, color = ChargeMuted, fontSize = captionSize, maxLines = 1)
            }
        }
        Text(
            estimateText,
            color = Color.White,
            fontSize = captionSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        ChargeHistoryCurve(points)
        Text(
            historyLabel,
            color = ChargeMuted,
            fontSize = captionSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ChargeHistoryCurve(points: List<ChargePoint>) {
    Canvas(Modifier.fillMaxWidth().height(24.dp).padding(horizontal = 1.dp)) {
        val low = (points.minOfOrNull { it.percent } ?: 0).coerceAtMost(95)
        val high = (points.maxOfOrNull { it.percent } ?: 5).coerceAtLeast(low + 5)
        val span = (high - low).coerceAtLeast(5)
        val inset = 2.dp.toPx()
        val h = (size.height - inset * 2f).coerceAtLeast(1f)
        if (points.size < 2) {
            // Empty baseline only; never draw a synthetic trend.
            drawLine(
                ChargeMuted.copy(alpha = 0.28f),
                Offset(0f, size.height - inset),
                Offset(size.width, size.height - inset),
                1.dp.toPx(),
            )
            return@Canvas
        }
        val begin = points.first().elapsedMs
        val timeSpan = (points.last().elapsedMs - begin).coerceAtLeast(1L)
        val w = (size.width - 2f * inset).coerceAtLeast(1f)
        val path = Path()
        points.forEachIndexed { index, point ->
            val x = inset + ((point.elapsedMs - begin).toDouble() / timeSpan * w).toFloat()
            val y = inset + h * (1f - (point.percent - low).toFloat() / span)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            if (index == points.lastIndex) drawCircle(ChargeMint, 2.dp.toPx(), Offset(x, y))
        }
        drawPath(path, ChargeMint, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
    }
}
