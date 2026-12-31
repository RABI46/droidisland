package com.droidisland.app.ui.components

import com.droidisland.app.apps.InstalledAppInfo

/** Selection owns the row interaction; the caller owns closing the sheet. */
internal sealed interface AppPickerSelection {
    fun choose(app: InstalledAppInfo)

    data class Single(
        val onSelect: (InstalledAppInfo) -> Unit,
    ) : AppPickerSelection {
        override fun choose(app: InstalledAppInfo) = onSelect(app)
    }

    data class Multiple(
        val title: String,
        val selectedPackages: Set<String>,
        val onToggle: (InstalledAppInfo) -> Unit,
    ) : AppPickerSelection {
        fun isSelected(app: InstalledAppInfo): Boolean = app.packageName in selectedPackages

        override fun choose(app: InstalledAppInfo) = onToggle(app)
    }
}

internal fun filterInstalledApps(
    allApps: List<InstalledAppInfo>,
    query: String,
): List<InstalledAppInfo> =
    if (query.isBlank()) {
        allApps
    } else {
        allApps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }
