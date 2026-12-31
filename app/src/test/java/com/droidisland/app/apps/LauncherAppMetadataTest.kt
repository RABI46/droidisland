package com.droidisland.app.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherAppMetadataTest {
    @Test
    fun keepsFirstLauncherEntryPerPackageAndExcludesOwnPackage() {
        val entries = listOf(
            LauncherAppMetadata("own", "DroidIsland"),
            LauncherAppMetadata("beta", "Beta"),
            LauncherAppMetadata("alpha", "alpha"),
            LauncherAppMetadata("beta", "Another Activity"),
        )
        val selected = uniqueLauncherEntries(entries, "own") { it.packageName }
        assertEquals(entries.subList(1, 3), selected)
        assertEquals(listOf("alpha", "beta"), selected.sortedBy { it.label.lowercase() }.map { it.packageName })
    }

    @Test
    fun omitsEntriesWithoutAPackage() {
        assertEquals(listOf("launchable"), uniqueLauncherEntries(listOf(null, "own", "launchable", null), "own") { it })
    }
}
