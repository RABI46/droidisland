package com.droidisland.app.island

import com.droidisland.app.model.ActiveCallState
import org.junit.Assert.*
import org.junit.Test

class OwnedCallActivityTest {
    private fun call(name: String) = ActiveCallState(isActive = true, callerName = name)

    @Test
    fun oldListenerCannotTickClearOrDispatchReplacementCall() {
        val activity = OwnedCallActivity()
        val previous = Any()
        val replacement = Any()
        var newEnds = 0
        activity.publish(previous, call("old"), CallActionCallbacks({ error("old end") }, { error("old audio") }))
        val stale = activity.state.value
        activity.publish(replacement, call("new"), CallActionCallbacks({ newEnds++; true }, { true }))
        assertFalse(activity.tick(previous, 99))
        assertFalse(activity.release(previous))
        assertFalse(activity.end(stale))
        assertFalse(activity.toggleAudio(stale))
        assertFalse(activity.isCurrent(stale))
        assertEquals("new", activity.state.value.callerName)
        assertTrue(activity.tick(replacement, 12))
        assertEquals(12L, activity.state.value.durationSeconds)
        assertTrue(activity.end(activity.state.value))
        assertEquals(1, newEnds)
    }

    @Test
    fun refreshKeepsCurrentCallIdentityAndUsesLatestControls() {
        val activity = OwnedCallActivity()
        val owner = Any()
        activity.publish(owner, call("first"), CallActionCallbacks({ error("obsolete") }, { false }))
        val selected = activity.state.value
        var latest = 0
        activity.publish(owner, call("updated"), CallActionCallbacks({ latest++; true }, { false }))
        assertTrue(activity.end(selected))
        assertEquals(1, latest)
        assertFalse(activity.toggleAudio(selected))
        assertTrue(activity.release(owner))
        assertFalse(activity.state.value.isActive)
        assertFalse(activity.tick(owner, 5))
        assertFalse(activity.end(selected))
    }

    @Test
    fun controlsHonorCurrentAuthorizationAndDispatchOutcome() {
        val activity = OwnedCallActivity()
        var allowed = false
        var sent = 0
        val owner = Any()
        activity.publish(owner, call("authorized when selected"), CallActionCallbacks(
            end = { if (allowed) { sent++; true } else false },
            toggleAudio = { false },
        ))
        val selected = activity.state.value
        assertFalse(activity.end(selected))
        assertEquals(0, sent)
        allowed = true
        assertTrue(activity.end(selected))
        assertEquals(1, sent)
        assertFalse(activity.toggleAudio(selected))
    }
}
