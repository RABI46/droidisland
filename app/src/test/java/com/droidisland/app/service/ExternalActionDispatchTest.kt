package com.droidisland.app.service

import com.droidisland.app.island.OwnedActionSlot
import com.droidisland.app.island.TimerActionCallbacks
import com.droidisland.app.island.completeAcceptedAction
import org.junit.Assert.*
import org.junit.Test

class ExternalActionDispatchTest {
    @Test fun refusedOrMissingTimerDispatchNeverCollapsesTheCard() {
        var collapsed = 0
        var sent = 0
        var failures = 0
        assertFalse(completeAcceptedAction({ dispatchExternalAction(false, { sent++ }) }) { collapsed++ })
        assertFalse(completeAcceptedAction({ dispatchExternalAction(true, null) }) { collapsed++ })
        assertFalse(completeAcceptedAction({ dispatchExternalAction(true, { throw SecurityException() }) { failures++ } }) { collapsed++ })
        assertEquals(0, collapsed)
        assertEquals(0, sent)
        assertEquals(1, failures)
        assertTrue(completeAcceptedAction({ dispatchExternalAction(true, { sent++ }) }) { collapsed++ })
        assertEquals(1, sent)
        assertEquals(1, collapsed)
    }

    @Test fun timerTickerRestartsOnlyWhenSourceReportsARunningCountdown() {
        var observedPaused = true
        var observedFinished = false
        var dispatches = 0
        fun ticking() = shouldTickExternalTimer(true, observedPaused, observedFinished, 10_000L)
        assertFalse(ticking())
        assertFalse(dispatchExternalAction(true, { throw SecurityException() }))
        assertFalse(ticking())
        assertTrue(dispatchExternalAction(true, { dispatches++ }))
        assertFalse("Dispatch alone is not source evidence", ticking())
        observedPaused = false
        assertTrue(ticking())
        observedFinished = true
        assertFalse(ticking())
        assertEquals(1, dispatches)
        assertFalse(shouldTickExternalTimer(false, false, false, 10_000L))
        assertFalse(shouldTickExternalTimer(true, false, false, 0L))
    }

    @Test fun replacedTimerOwnerCannotDispatchOrReleaseNewActions() {
        val slot = OwnedActionSlot<TimerActionCallbacks>()
        val old = Any()
        val current = Any()
        var sent = 0
        val oldCallbacks = TimerActionCallbacks(
            { dispatchExternalAction(slot.isOwner(old), { sent++ }) },
            { dispatchExternalAction(slot.isOwner(old), { sent++ }) },
        )
        slot.bind(old, oldCallbacks)
        slot.bind(current, TimerActionCallbacks({ true }, { true }))
        assertFalse(oldCallbacks.togglePause())
        assertFalse(oldCallbacks.end())
        assertFalse(slot.release(old))
        assertTrue(slot.actions?.end?.invoke() == true)
        assertTrue(slot.release(current))
        assertNull(slot.actions)
        assertEquals(0, sent)
    }
}
