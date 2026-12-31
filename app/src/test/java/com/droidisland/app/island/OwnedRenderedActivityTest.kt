package com.droidisland.app.island

import org.junit.Assert.*
import org.junit.Test

class OwnedRenderedActivityTest {
    private data class Rendered(val elapsed: Int = 0, val paused: Boolean = false, val publication: Any? = null)

    @Test fun replacementCannotBeControlledByOldCardAndOldOwnerCannotClearIt() {
        val activity = OwnedRenderedActivity<Rendered, () -> Boolean>(Rendered(), { it.publication }, { s, token -> s.copy(publication = token) })
        val a = Any()
        val b = Any()
        val sent = mutableListOf<String>()
        activity.publish(a, Rendered()) { sent += "a"; true }
        val oldCard = activity.state.value
        activity.publish(b, Rendered()) { sent += "b"; true }
        assertFalse(activity.dispatch(oldCard) { it() })
        assertFalse(activity.release(a))
        assertFalse(activity.update(a, Rendered(9)))
        assertTrue(activity.dispatch(activity.state.value) { it() })
        assertEquals(listOf("b"), sent)
    }

    @Test fun newPublicationSameOwnerRejectsOldCardButTicksRetainCurrentIdentity() {
        val activity = OwnedRenderedActivity<Rendered, () -> Boolean>(Rendered(), { it.publication }, { s, token -> s.copy(publication = token) })
        val owner = Any()
        activity.publish(owner, Rendered()) { true }
        val initial = activity.state.value
        assertTrue(activity.update(owner, Rendered(1)))
        assertSame(initial.publication, activity.state.value.publication)
        assertTrue(activity.dispatch(initial) { it() })
        activity.publish(owner, Rendered(2, paused = true)) { true }
        assertFalse(activity.dispatch(initial) { it() })
        val paused = activity.state.value
        assertTrue(activity.update(owner, Rendered(2, paused = false)))
        assertFalse(activity.dispatch(paused, { it.paused == paused.paused }) { it() })
        assertTrue(activity.release(owner))
        assertNull(activity.state.value.publication)
    }
}
