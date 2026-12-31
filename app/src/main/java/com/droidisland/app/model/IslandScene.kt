package com.droidisland.app.model

import com.droidisland.app.R

enum class IslandScene(
    val label: Int,
    val description: Int,
) {
    TRIP(R.string.scene_trip, R.string.scene_trip_description),
    WORK(R.string.scene_work, R.string.scene_work_description),
    NIGHT(R.string.scene_night, R.string.scene_night_description),
    ;

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name }
    }
}

/** Runtime overrides only. User preferences remain independently editable during a scene. */
fun IslandSettings.forActiveScene(): IslandSettings =
    when (activeScene) {
        IslandScene.TRIP -> {
            copy(showLiveProgress = true, showInLandscape = true)
        }

        IslandScene.WORK -> {
            copy(showNotifications = false, mediaWaveAnimation = false)
        }

        IslandScene.NIGHT -> {
            copy(
                hapticsEnabled = false,
                droidbarHapticsEnabled = false,
                showNotifications = false,
                mediaWaveAnimation = false,
                spinningAlbumArt = false,
            )
        }

        null -> {
            this
        }
    }
