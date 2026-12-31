package com.droidisland.app.island

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.model.NotificationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InstallationPreviewStateTest {
    private val sample = NotificationInfo(INSTALLATION_PREVIEW_KEY, "", "DroidIsland", "Test", "Sample")
    private val real = NotificationInfo("real", "example.real", "Example", "Real alert", "Real message")

    @Test
    fun sampleDoesNotBecomeARealNotificationOrConversation() =
        onMain {
            try {
                IslandStateManager.showInstallationPreview(sample)
                assertEquals(sample, IslandStateManager.installationPreview.value)
                assertTrue(IslandStateManager.isExpanded.value)
                assertNull(IslandStateManager.activeNotification.value)
                assertTrue(IslandStateManager.conversations.value.isEmpty())

                IslandStateManager.removeNotification(sample.key)
                assertNull(IslandStateManager.installationPreview.value)
                assertFalse(IslandStateManager.isExpanded.value)
            } finally {
                IslandStateManager.clearInstallationPreview()
            }
        }

    @Test
    fun realNotificationReplacesSampleWithoutLeakingSampleIntoConversation() =
        onMain {
            try {
                IslandStateManager.showInstallationPreview(sample)
                IslandStateManager.updateNotification(real)
                assertNull(IslandStateManager.installationPreview.value)
                assertEquals(real, IslandStateManager.activeNotification.value)
                assertTrue(IslandStateManager.conversations.value.none { it.key == sample.key })
            } finally {
                IslandStateManager.clearInstallationPreview()
                IslandStateManager.updateNotification(null)
            }
        }

    private fun onMain(block: () -> Unit) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync { block() }
    }
}
