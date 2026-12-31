package com.droidisland.app.model

enum class DesignLanguage(
    val id: String,
    val displayName: String,
) {
    DROIDBUBBLE("DROIDBUBBLE", "Droidisland"),
    GLASS("GLASS", "Droidisland glass"),
    MATERIAL3("MATERIAL3", "Material 3"),
}

enum class CutoutMode {
    CENTER,
    LEFT,
    RIGHT,
    TEARDROP;

    companion object {
        // Legacy local preferences may conflict: preserve the position selector's precedence.
        fun fromLegacyFlags(isLeft: Boolean, isRight: Boolean, isTeardrop: Boolean): CutoutMode =
            when {
                isTeardrop -> TEARDROP
                isLeft -> LEFT
                isRight -> RIGHT
                else -> CENTER
            }
    }
}

data class IslandSettings(
    val isEnabled: Boolean = true,
    val widthDp: Int = 180,
    val heightDp: Int = 36,
    val cornerRadiusDp: Int = 22,
    val topOffsetDp: Int = 12,
    val horizontalOffsetDp: Int = 0,
    val cutoutMode: CutoutMode = CutoutMode.CENTER,
    val showOutline: Boolean = true,
    val outlineThicknessDp: Float = 1.5f,
    val expandedScale: Float = 1.1f,
    val hapticsEnabled: Boolean = true,
    val showCalls: Boolean = true,
    val showMedia: Boolean = true,
    val showNotifications: Boolean = false,
    val showLiveProgress: Boolean = true,
    val showScreenRecording: Boolean = true,
    val showFlashlight: Boolean = true,
    val showBluetooth: Boolean = true,
    val showCharging: Boolean = true,
    val showRingerMode: Boolean = true,
    val showAirplaneMode: Boolean = true,
    val showClipboard: Boolean = true,
    val showInLandscape: Boolean = false,
    val animationSpeed: Float = 0.7f,
    val blockedPackages: Set<String> = emptySet(),
    val restartOnBoot: Boolean = true,
    val bubbleEffectEnabled: Boolean = true,
    val liquidTouchEffect: Boolean = false,
    val dismissMediaOnPause: Boolean = false,
    val alwaysShowPill: Boolean = false,
    val showDualActivityInCompact: Boolean = true,
    val showFps: Boolean = false,
    val showRam: Boolean = false,
    val showWeather: Boolean = false,
    val showNetworkSpeed: Boolean = false,
    val showAlarm: Boolean = true,
    val alarmCompactCountdown: Boolean = false,
    val showTimer: Boolean = true,
    val lastIslandTimerMinutes: Int = 0,
    val autoDismissNotifications: Boolean = false,
    val notificationAutoDismissSeconds: Int = 3,
    val persistentCharging: Boolean = false,
    val notificationMaxLines: Int = 2,
    val weatherCity: String = "",
    val fontKey: String = "DEFAULT",
    val swapActivitiesOnSwipe: Boolean = true,
    val blurredAlbumArtBackground: Boolean = false,
    val fullCoverAlbumArtBackground: Boolean = false,
    val mediaBlurEqualizer: Boolean = false,
    val designLanguage: DesignLanguage = DesignLanguage.MATERIAL3,
    val glassOpacity: Int = 25,
    val mediaWaveAnimation: Boolean = true,
    val spinningAlbumArt: Boolean = false,
    val wavyProgressBar: Boolean = true,
    val showMediaLyrics: Boolean = false,
    val expandDamping: Float = 0.74f,
    val expandStiffness: Float = 380f,
    val appearDamping: Float = 0.6f,
    val appearStiffness: Float = 280f,
    val splitDamping: Float = 0.63f,
    val splitStiffness: Float = 320f,
    val featurePriorities: List<IslandFeature> = DEFAULT_FEATURE_PRIORITIES,
    val mediaControlAlignment: MediaControlAlignment = MediaControlAlignment.CENTER,
    val mediaLayersOrder: List<MediaLayer> = DEFAULT_MEDIA_LAYERS,
    val mediaControlsScale: Float = 1.0f,
    val mediaLyricsScale: Float = 1.0f,
    val droidbarEnabled: Boolean = false,
    val droidbarShowFlashlight: Boolean = true,
    val droidbarShowRingMode: Boolean = true,
    val droidbarShowScreenshot: Boolean = true,
    val droidbarShowWifi: Boolean = true,
    val droidbarShowMobileData: Boolean = true,
    val droidbarShowAssistant: Boolean = true,
    val droidbarUseMostUsedApps: Boolean = true,
    val droidbarCustomApps: List<String> = emptyList(),
    val droidbarShortcutIds: List<String> = emptyList(),
    val droidbarBackgroundOpacity: Float = 1.0f,
    val droidbarCornerRadiusDp: Int = 26,
    val droidbarMaxHeightDp: Int = 600,
    val droidbarYOffsetDp: Int = 0,
    val droidbarHapticsEnabled: Boolean = true,
    val droidbarElementShape: DroidbarElementShape = DroidbarElementShape.COOKIE,
    val droidbarShowMediaControls: Boolean = false,
    val droidbarShowScreenLock: Boolean = false,
    val droidbarShowPowerMenu: Boolean = false,
    val droidbarShowAutoRotate: Boolean = false,
    val droidbarShowDnd: Boolean = false,
    val droidbarShowAirplaneMode: Boolean = false,
    val droidbarShowBluetooth: Boolean = false,
    val droidbarEdgeSide: DroidbarEdgeSide = DroidbarEdgeSide.RIGHT,
    val droidbarLayoutMode: DroidbarLayoutMode = DroidbarLayoutMode.LIST,
    val droidbarThreeColumnGridEnabled: Boolean = false,
    val activeScene: IslandScene? = null,
) {
    val isLeftCutout: Boolean get() = cutoutMode == CutoutMode.LEFT
    val isRightCutout: Boolean get() = cutoutMode == CutoutMode.RIGHT
    val isTeardropCutout: Boolean get() = cutoutMode == CutoutMode.TEARDROP
    val isGlass: Boolean get() = designLanguage == DesignLanguage.GLASS
    val isMaterial3: Boolean get() = designLanguage == DesignLanguage.MATERIAL3
}
