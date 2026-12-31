package com.droidisland.app.util

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/** Android exposes mobile-data settings, not a public toggle for ordinary apps. */
internal fun mobileDataSettingsActions(sdkVersion: Int): List<String> =
    buildList {
        if (sdkVersion >= Build.VERSION_CODES.Q) add(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        add(Settings.ACTION_DATA_ROAMING_SETTINGS)
        add(Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
    }

internal fun trySettingsActions(
    actions: List<String>,
    launch: (String) -> Unit,
): Boolean = actions.any { action -> runCatching { launch(action) }.isSuccess }

internal fun openMobileDataPanel(context: Context): Boolean =
    trySettingsActions(mobileDataSettingsActions(Build.VERSION.SDK_INT)) { action ->
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

/** Ordinary apps use a Wi-Fi Settings handoff on all supported Android versions. */
internal fun wifiSettingsActions(): List<String> = listOf(Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS)

internal fun openWifiPanel(context: Context): Boolean =
    trySettingsActions(wifiSettingsActions()) { action ->
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
