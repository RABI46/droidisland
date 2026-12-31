package com.droidisland.app.ui.components

import com.droidisland.app.apps.InstalledAppInfo
import org.junit.Assert.*
import org.junit.Test

class AppPickerSelectionTest {
    private val first = InstalledAppInfo("com.example.reader", "Reader", null)
    private val second = InstalledAppInfo("com.example.music", "Notes", null)
    private val third = InstalledAppInfo("com.other.reader", "Audio Reader", null)
    private val apps = listOf(first, second, third)

    @Test
    fun blankFilterKeepsCatalogOrderAndIdentity() {
        assertSame(apps, filterInstalledApps(apps, ""))
        assertSame(apps, filterInstalledApps(apps, "  "))
    }

    @Test
    fun searchMatchesLabelOrPackageWithoutCaseSensitivity() {
        assertEquals(listOf(first, third), filterInstalledApps(apps, "rEaDer"))
        assertEquals(listOf(second), filterInstalledApps(apps, "MUSIC"))
        assertEquals(listOf(first, second), filterInstalledApps(apps, "com.example"))
        assertTrue(filterInstalledApps(apps, "no match").isEmpty())
    }

    @Test
    fun singleSelectionInvokesCallerWithoutImplicitDismissOrToggle() {
        val selected = mutableListOf<InstalledAppInfo>()
        val mode = AppPickerSelection.Single { selected += it }
        mode.choose(second)
        assertEquals(listOf(second), selected)
    }

    @Test
    fun multipleSelectionUsesPackageMembershipAndLeavesStateWithCaller() {
        val toggled = mutableListOf<InstalledAppInfo>()
        val mode = AppPickerSelection.Multiple("Select apps", setOf(first.packageName)) { toggled += it }
        assertTrue(mode.isSelected(first))
        assertFalse(mode.isSelected(second))
        mode.choose(first)
        mode.choose(second)
        assertEquals(listOf(first, second), toggled)
        assertTrue(mode.isSelected(first))
        assertFalse(mode.isSelected(second))
        val next = mode.copy(selectedPackages = setOf(second.packageName))
        assertFalse(next.isSelected(first))
        assertTrue(next.isSelected(second))
    }
}
