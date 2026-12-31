package com.droidisland.app

import android.app.Application
import com.droidisland.app.island.clock.IslandClockTools
import com.droidisland.app.island.quicktools.IslandToolModes
import com.droidisland.app.island.quicktools.time.PomodoroTool

class DroidIslandApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Restore before the foreground overlay service and activity observe their flows.
        IslandToolModes.initialize(this)
        IslandClockTools.initialize(this)
        PomodoroTool.initialize(this)
    }
}
