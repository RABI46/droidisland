package com.droidisland.app.apps

data class LauncherAppMetadata(
    val packageName: String,
    val label: String,
)

internal fun <T> uniqueLauncherEntries(
    entries: List<T>,
    ownPackage: String,
    packageOf: (T) -> String?,
): List<T> {
    val seen = HashSet<String>()
    return entries.filter { entry ->
        val pkg = packageOf(entry)
        pkg != null && pkg != ownPackage && seen.add(pkg)
    }
}
