package com.droidisland.app.tools

import android.content.Context
import android.provider.Settings
import com.droidisland.app.util.LiteralShellCommand
import com.droidisland.app.util.ShizukuHelper
import kotlin.math.roundToInt

internal fun manualBrightnessSetting(percent: Int): Int =
    checkNotNull(brightnessSetting((percent.coerceIn(0, 100) / 100f * 255f).roundToInt(), 0))

/** Shared authorized native writer. Automated callers must provide the observation their plan used. */
internal class BrightnessPlatform(
    private val context: Context,
    private val canWriteSystemSettings: () -> Boolean,
) {
    fun read(): Int? =
        runCatching {
            val resolver = context.contentResolver
            brightnessSetting(
                Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS),
                Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE),
            )
        }.getOrNull()

    /** Same serialized executor, no Shizuku fallback, and explicit acceptance vs readback. */
    fun writeDirect(
        plan: DirectBrightnessPlan,
        stillRequested: () -> Boolean,
        onResult: (BrightnessRequestOutcome) -> Unit,
    ) {
        val raw = brightnessRaw(plan.target)
        val resolver = context.contentResolver
        var accepted = false
        ShizukuHelper.executeVerifiedSettingWrite(
            directWrite = {
                if (!canWriteSystemSettings() || !stillRequested()) {
                    false
                } else {
                    val modeWritten =
                        if (plan.preserveManualMode) {
                            read() == plan.expected
                        } else {
                            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                        }
                    accepted = modeWritten && (
                        (plan.preserveManualMode && plan.expected == plan.target) ||
                            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, raw)
                    )
                    accepted
                }
            },
            fallbackCommand = null,
            readBackMatches = { read() == plan.target },
            beforeWrite = { stillRequested() && (plan.expected == null || read() == plan.expected) },
        ) { verified -> onResult(brightnessRequestOutcome(accepted, verified)) }
    }

    fun write(target: Int, expected: Int?, onResult: (Boolean) -> Unit) {
        val raw = brightnessRaw(target)
        val mode = brightnessMode(target)
        val resolver = context.contentResolver
        ShizukuHelper.executeVerifiedSettingWrite(
            directWrite = {
                canWriteSystemSettings() &&
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, raw) &&
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, mode)
            },
            fallbackCommand = LiteralShellCommand.of("settings", "put", "system", "screen_brightness", raw.toString())
                .andThen(LiteralShellCommand.of("settings", "put", "system", "screen_brightness_mode", mode.toString())),
            readBackMatches = { read() == target },
            beforeWrite = { expected == null || read() == expected },
            onResult = onResult,
        )
    }
}
