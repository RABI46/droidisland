package com.droidisland.app.island.quicktools

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.tools.BrightnessRequestOutcome
import com.droidisland.app.tools.DirectBrightnessRequest
import com.droidisland.app.tools.MediaVolumeRequestOutcome
import com.droidisland.app.tools.SystemToolsManager
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay

private data class DeviceSlidersSnapshot(
    val volume: DeviceLevel?,
    val brightness: DeviceLevel?,
    val canWriteBrightness: Boolean,
    val automaticBrightness: Boolean?,
)

private fun Context.audioSnapshot(): DeviceLevel? =
    runCatching {
        val audio = getSystemService(AudioManager::class.java) ?: return@runCatching null
        if (audio.isVolumeFixed) return@runCatching null
        DeviceLevel.from(
            audio.getStreamVolume(AudioManager.STREAM_MUSIC),
            audio.getStreamMinVolume(AudioManager.STREAM_MUSIC),
            audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
        )
    }.getOrNull()

private fun readDeviceSliders(context: Context): DeviceSlidersSnapshot {
    val resolver = context.contentResolver
    val brightness =
        runCatching {
            DeviceLevel.from(Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS), 0, 255)
        }.getOrNull()
    val automatic =
        runCatching {
            Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE) ==
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }.getOrNull()
    return DeviceSlidersSnapshot(
        context.audioSnapshot(),
        brightness,
        runCatching { Settings.System.canWrite(context) }.getOrDefault(false),
        automatic,
    )
}

/** A write is successful only when the system's read-back matches the requested step. */
private fun setMediaVolume(context: Context, requested: Int): Boolean =
    runCatching {
        SystemToolsManager.getInstance(context).requestMediaVolumeStep(requested) == MediaVolumeRequestOutcome.CONFIRMED
    }.getOrDefault(false)

@Composable
internal fun QuickDeviceSlidersCard() {
    val context = LocalContext.current
    var snapshot by remember(context) { mutableStateOf(readDeviceSliders(context)) }
    var volumeFailed by remember { mutableStateOf(false) }
    var brightnessFailed by remember { mutableStateOf(false) }
    var brightnessUnverified by remember { mutableStateOf(false) }
    val brightnessRequests = remember(context) { Channel<Int>(Channel.CONFLATED) }
    LaunchedEffect(context, brightnessRequests) {
        for (requested in brightnessRequests) {
            val result = SystemToolsManager.getInstance(context).requestDirectBrightness(DirectBrightnessRequest.QuickSliderRaw(requested))
            brightnessFailed = result == BrightnessRequestOutcome.REJECTED
            brightnessUnverified = result == BrightnessRequestOutcome.UNVERIFIED
            snapshot = readDeviceSliders(context)
        }
    }
    val volumeLabel = stringResource(R.string.quick_sliders_media_volume)
    val brightnessLabel = stringResource(R.string.quick_sliders_brightness)

    // Observe real values only while this quick-tool card is present. The OS may
    // change them from keys, another settings panel, or adaptive brightness.
    LaunchedEffect(context) {
        while (true) {
            snapshot = readDeviceSliders(context)
            delay(750L)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.quick_sliders_help))
        val volume = snapshot.volume
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(volumeLabel, style = MaterialTheme.typography.titleMedium)
            Text(
                volume?.let { stringResource(R.string.quick_sliders_percent, it.percentage) }
                    ?: stringResource(R.string.quick_sliders_unavailable),
            )
        }
        if (volume != null) {
            Slider(
                value = volume.fraction,
                onValueChange = { fraction ->
                    volumeFailed = !setMediaVolume(context, volume.valueAt(fraction))
                    snapshot = readDeviceSliders(context)
                },
                steps = (volume.max - volume.min - 1).coerceIn(0, 100),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = volumeLabel },
            )
        }
        if (volumeFailed) Text(stringResource(R.string.quick_sliders_system_limit), color = MaterialTheme.colorScheme.error)
        val brightness = snapshot.brightness
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(brightnessLabel, style = MaterialTheme.typography.titleMedium)
            Text(
                brightness?.let { stringResource(R.string.quick_sliders_percent, it.percentage) }
                    ?: stringResource(R.string.quick_sliders_unavailable),
            )
        }
        if (brightness != null) {
            Slider(
                value = brightness.fraction,
                onValueChange = { fraction ->
                    // Coalesce drag updates while the previous verified write is in flight.
                    brightnessRequests.trySend(brightness.valueAt(fraction))
                },
                enabled = snapshot.canWriteBrightness && snapshot.automaticBrightness == false,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = brightnessLabel },
            )
        }
        if (snapshot.automaticBrightness == true) {
            Text(stringResource(R.string.quick_sliders_auto_brightness))
            OutlinedButton(onClick = {
                brightnessFailed = !runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }.isSuccess
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.quick_sliders_display_settings))
            }
        } else if (snapshot.automaticBrightness == null) {
            Text(stringResource(R.string.quick_sliders_unavailable_brightness_mode))
        }
        if (!snapshot.canWriteBrightness) {
            Text(stringResource(R.string.quick_sliders_permission_help))
            OutlinedButton(onClick = {
                brightnessFailed =
                    !runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    }.isSuccess
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.quick_sliders_permission))
            }
        }
        if (brightnessFailed) Text(stringResource(R.string.quick_sliders_system_limit), color = MaterialTheme.colorScheme.error)
        if (brightnessUnverified) Text(stringResource(R.string.task_control_requested, brightnessLabel), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
