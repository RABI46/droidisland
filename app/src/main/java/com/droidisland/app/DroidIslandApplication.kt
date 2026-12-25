package com.droidisland.app

import android.app.Application
import com.droidisland.app.island.IslandClockTools
import com.droidisland.app.island.quicktools.PomodoroTool

class DroidIslandApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Restore before the foreground overlay service and activity observe their flows.
        IslandClockTools.initialize(this)
        PomodoroTool.initialize(this)
    }
}
