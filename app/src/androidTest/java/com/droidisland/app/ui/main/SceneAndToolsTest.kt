package com.droidisland.app.ui.main

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.R
import com.droidisland.app.island.ConversationPicker
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.model.*
import com.droidisland.app.tasks.DeviceEventType
import com.droidisland.app.tasks.SimulationDialog
import com.droidisland.app.tasks.TaskAction
import com.droidisland.app.tasks.TaskTrigger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SceneAndToolsTest {
    @get:Rule val ui = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun startTripThenEndSceneRestoresUserPreferences() {
        val original = IslandSettings(showInLandscape = false, showLiveProgress = false)
        val current = mutableStateOf(original)
        ui.setContent {
            MaterialTheme {
                SceneSelector(current.value.activeScene) { current.value = current.value.copy(activeScene = it) }
            }
        }
        ui.onNodeWithText(context.getString(R.string.scene_trip)).performClick()
        ui.runOnIdle {
            assertTrue(current.value.forActiveScene().showInLandscape)
            assertTrue(current.value.forActiveScene().showLiveProgress)
        }
        ui.onNodeWithText(context.getString(R.string.scene_end)).performClick()
        ui.runOnIdle { assertEquals(original, current.value.forActiveScene()) }
    }

    @Test fun cancellingCameraPreviewDoesNotOverwriteManualOffsets() {
        var applied: CameraPlacement? = null
        ui.setContent {
            MaterialTheme {
                CameraAlignment(IslandSettings(topOffsetDp = 15, horizontalOffsetDp = 8)) { applied = it }
            }
        }
        ui.onNodeWithText(context.getString(R.string.camera_align)).performClick()
        ui.onNodeWithText(context.getString(android.R.string.cancel)).performClick()
        ui.runOnIdle { assertNull(applied) }
        ui.onNodeWithText(context.getString(R.string.camera_align)).performClick()
        ui.onNodeWithText(context.getString(R.string.camera_apply)).performClick()
        ui.runOnIdle { assertNotNull(applied) }
    }

    @Test fun choosingAnOlderConversationRepliesToItsOwnNotification() {
        val pending = android.app.PendingIntent.getBroadcast(
            context, 9301,
            android.content.Intent("com.droidisland.app.TEST_REPLY").setPackage(context.packageName),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_CANCEL_CURRENT,
        )
        val reply = NotificationAction("Send answer", pending, remoteInputKey = "input", remoteInputChoices = listOf("Agreed"))
        val actions = listOf(NotificationAction("Read", null), NotificationAction("Later", null), reply)

        fun message(id: String) = NotificationInfo(id, "chat", "Chat", id, "Example", actions = actions, conversationId = id, listenerActionToken = Any())
        val state = IslandStateManager
        val owner = Any()
        var sent: Pair<String, String>? = null
        try {
            ui.runOnIdle {
                state.updateNotification(message("A"))
                state.updateNotification(message("B"))
                state.bindNotificationCardActions(owner, button = { request ->
                    val card = state.currentNotificationButton(request)
                    val text = request.replyText
                    if (card == null || text == null) {
                        false
                    } else {
                        sent = request.key to text
                        state.removeNotification(request.key)
                        true
                    }
                }, content = { false })
            }
            ui.setContent {
                MaterialTheme {
                    val notification = state.activeNotification.collectAsState()
                    ConversationPicker(notification.value, {}, 1f, 2, DesignLanguage.MATERIAL3)
                }
            }
            ui.onNodeWithText(context.getString(R.string.conversation_count, 2)).assertExists()
            ui.onNodeWithText("A · Chat").performClick()
            ui.onNodeWithText("Send answer").performClick()
            ui.onNodeWithText("Agreed").performClick()
            ui.runOnIdle {
                assertEquals("A" to "Agreed", sent)
                assertEquals("B", state.activeNotification.value?.key)
            }
        } finally {
            ui.runOnIdle {
                state.releaseNotificationCardActions(owner)
                pending.cancel()
                state.updateNotification(null)
                state.setKeyboardFocused(false)
            }
        }
    }

    @Test fun batterySimulationShowsActionsAndChecksPermissionsWithoutWriting() {
        val below = TaskTrigger.DeviceEvent(eventType = DeviceEventType.BATTERY_BELOW_LEVEL, batteryThreshold = 20)
        val brightness = TaskAction.SetBrightness(30)
        val label = "1. ${brightness.getDisplayName(context)}"
        val expected = context.getString(R.string.simulate_after, 19)
        ui.setContent {
            MaterialTheme { SimulationDialog(listOf(brightness), listOf(below)) {} }
        }
        ui.onNodeWithText(expected).assertExists()
        ui.waitUntil(5000L) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        if (!android.provider.Settings.System
                .canWrite(context)
        ) {
            ui.onNodeWithText(context.getString(R.string.simulate_write_settings)).assertExists()
        }
        ui
            .onAllNodes(
                hasProgressBarRangeInfo(
                    androidx.compose.ui.semantics
                        .ProgressBarRangeInfo(19f, 0f..100f),
                ),
            )[0]
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(25f) }
        ui.onNodeWithText(context.getString(R.string.simulate_no_match)).assertExists()
        ui.onNodeWithText(label).assertDoesNotExist()
    }
}
