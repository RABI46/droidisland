package com.droidisland.app.util

/** Direct Android permission is distinct from permission to call the Shizuku binder. */
internal data class SecureSettingsGrantState(
    val directGranted: Boolean,
    val shizukuAvailable: Boolean,
    val shizukuGranted: Boolean,
) {
    val showAuthorizationBanner: Boolean
        get() = !directGranted

    fun explicitAction(): SecureSettingsGrantAction =
        when {
            directGranted -> SecureSettingsGrantAction.NONE
            !shizukuAvailable -> SecureSettingsGrantAction.OPEN_SHIZUKU
            !shizukuGranted -> SecureSettingsGrantAction.REQUEST_SHIZUKU
            else -> SecureSettingsGrantAction.GRANT_DIRECT
        }

    /** A stale button may refresh itself, but may not turn a connect tap into a direct grant. */
    fun actionAtTap(displayedAction: SecureSettingsGrantAction): SecureSettingsGrantAction =
        explicitAction().takeIf { it == displayedAction } ?: SecureSettingsGrantAction.NONE
}

internal enum class SecureSettingsGrantAction {
    NONE,
    OPEN_SHIZUKU,
    REQUEST_SHIZUKU,
    GRANT_DIRECT,
}

/** Only an explicit user request may invoke this operation; refreshes just read state. */
internal fun confirmUserRequestedSecureSettingsGrant(
    readState: () -> SecureSettingsGrantState,
    grant: () -> Boolean,
): Boolean =
    runCatching {
        when (readState().explicitAction()) {
            SecureSettingsGrantAction.NONE -> true
            SecureSettingsGrantAction.GRANT_DIRECT -> grant() && readState().directGranted
            SecureSettingsGrantAction.OPEN_SHIZUKU,
            SecureSettingsGrantAction.REQUEST_SHIZUKU,
            -> false
        }
    }.getOrDefault(false)
