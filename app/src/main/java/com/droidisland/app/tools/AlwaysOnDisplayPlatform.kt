package com.droidisland.app.tools

import android.content.Context
import android.provider.Settings
import com.droidisland.app.util.LiteralShellCommand
import com.droidisland.app.util.ShizukuHelper

/** Both battery and display controls use one read/write authority, without creating unsupported keys. */
internal class AlwaysOnDisplayPlatform(
    private val context: Context,
    private val canWriteSystemSettings: () -> Boolean,
) {
    private fun observation(): AodObservation? = runCatching {
        val resolver = context.contentResolver
        observeAod(Settings.Secure.getString(resolver, AodAuthority.SECURE.key)) {
            Settings.System.getString(resolver, AodAuthority.OEM.key)
        }
    }.getOrNull()

    fun read(): Boolean? = observation()?.enabled

    fun write(enabled: Boolean, onResult: (Boolean) -> Unit) {
        val authority = observation()?.authority
        if (authority == null) {
            onResult(false)
            return
        }
        val value = if (enabled) 1 else 0
        val resolver = context.contentResolver
        ShizukuHelper.executeVerifiedSettingWrite(
            directWrite = {
                when (authority) {
                    AodAuthority.SECURE ->
                        ShizukuHelper.hasWriteSecureSettings(context) && Settings.Secure.putInt(resolver, authority.key, value)
                    AodAuthority.OEM ->
                        canWriteSystemSettings() && Settings.System.putInt(resolver, authority.key, value)
                }
            },
            fallbackCommand = LiteralShellCommand.of("settings", "put", authority.namespace, authority.key, value.toString()),
            beforeWrite = { observation()?.authority == authority },
            readBackMatches = { confirmsAodWrite(authority, enabled, observation()) },
            onResult = onResult,
        )
    }
}
