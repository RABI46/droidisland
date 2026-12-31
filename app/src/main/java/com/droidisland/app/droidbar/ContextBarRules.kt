package com.droidisland.app.droidbar

internal enum class BarTool {
    TORCH,
    TIMER,
    CALCULATOR,
    BRIGHTNESS,
    VOLUME,
    PLAY_PAUSE,
    NEXT_TRACK,
    SCREENSHOT,
    DOWNLOADS,
    NOTE,
    FAVORITE_ROUTE,
}

internal enum class BarGroup(
    val defaults: List<BarTool>,
) {
    MAPS(listOf(BarTool.FAVORITE_ROUTE, BarTool.BRIGHTNESS, BarTool.VOLUME, BarTool.TIMER, BarTool.CALCULATOR)),
    AUDIO(listOf(BarTool.PLAY_PAUSE, BarTool.NEXT_TRACK, BarTool.VOLUME, BarTool.TIMER)),
    HANDS_ON(listOf(BarTool.TIMER, BarTool.TORCH, BarTool.CALCULATOR, BarTool.NOTE)),
    DOCUMENTS(listOf(BarTool.SCREENSHOT, BarTool.DOWNLOADS, BarTool.NOTE)),
    CUSTOM(listOf(BarTool.TIMER, BarTool.CALCULATOR, BarTool.DOWNLOADS)),
    HIDDEN(emptyList()),
    ;

    companion object {
        private val suggestions =
            mapOf(
                "com.google.android.apps.maps" to MAPS,
                "com.waze" to MAPS,
                "com.spotify.music" to AUDIO,
                "com.google.android.youtube" to AUDIO,
                "com.google.android.apps.youtube.music" to AUDIO,
                "deezer.android.app" to AUDIO,
                "com.android.chrome" to DOCUMENTS,
                "org.mozilla.firefox" to DOCUMENTS,
                "com.android.documentsui" to DOCUMENTS,
                "com.google.android.documentsui" to DOCUMENTS,
                "com.marmiton" to HANDS_ON,
            )

        fun suggestedFor(packageName: String): BarGroup? = suggestions[packageName]
    }
}

internal data class ContextBarRules(
    val enabled: Boolean = false,
    val useSuggestions: Boolean = true,
    val favorites: List<BarTool> = listOf(BarTool.TORCH, BarTool.VOLUME),
    val groupTools: Map<BarGroup, List<BarTool>> = emptyMap(),
    // A null override explicitly selects the normal bar, even for a suggested app.
    val overrides: Map<String, BarGroup?> = emptyMap(),
    val favoriteAddress: String = "",
) {
    fun groupFor(packageName: String?): BarGroup? =
        when {
            !enabled || packageName == null -> null
            overrides.containsKey(packageName) -> overrides[packageName]
            useSuggestions -> BarGroup.suggestedFor(packageName)
            else -> null
        }

    private fun available(tool: BarTool): Boolean = tool != BarTool.FAVORITE_ROUTE || favoriteAddress.isNotBlank()

    fun toolsFor(group: BarGroup): List<BarTool> =
        (groupTools[group] ?: group.defaults)
            .distinct()
            .filter { available(it) && it !in favorites.take(2) }
            .take(3)

    fun tilesFor(group: BarGroup): List<BarTool> = favorites.distinct().take(2).filter(::available) + toolsFor(group)
}

internal sealed interface ContextBarPreviewState {
    data object Normal : ContextBarPreviewState

    data object Hidden : ContextBarPreviewState

    data class Tools(
        val group: BarGroup,
        val tiles: List<BarTool>,
    ) : ContextBarPreviewState
}

internal fun ContextBarRules.previewFor(packageName: String): ContextBarPreviewState =
    when (val group = groupFor(packageName)) {
        null -> ContextBarPreviewState.Normal
        BarGroup.HIDDEN -> ContextBarPreviewState.Hidden
        else -> ContextBarPreviewState.Tools(group, tilesFor(group))
    }
