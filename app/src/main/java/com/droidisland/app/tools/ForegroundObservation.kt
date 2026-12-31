package com.droidisland.app.tools

internal fun isTransientForeground(packageName: String, ownPackageName: String): Boolean =
    packageName == "com.android.systemui" || packageName == ownPackageName

/** A transient window retains the last app; an explicit absence releases every app-scoped owner. */
internal fun retainForegroundObservation(previous: String?, observation: String?, ownPackageName: String): String? =
    when {
        observation.isNullOrBlank() -> null
        isTransientForeground(observation, ownPackageName) -> previous
        else -> observation
    }
