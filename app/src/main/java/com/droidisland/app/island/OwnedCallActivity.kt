package com.droidisland.app.island

import com.droidisland.app.model.ActiveCallState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class CallActionCallbacks(
    val end: () -> Boolean,
    val toggleAudio: () -> Boolean,
)

/** Call payload, clock and controls belong to the same listener call lifetime. */
internal class OwnedCallActivity {
    private val callbacks = OwnedActionSlot<CallActionCallbacks>()
    private val mutableState = MutableStateFlow(ActiveCallState())
    val state = mutableState.asStateFlow()

    @Synchronized
    fun publish(owner: Any, state: ActiveCallState, actions: CallActionCallbacks) {
        callbacks.bind(owner, actions)
        mutableState.value = state.copy(listenerActionToken = owner)
    }

    fun owns(owner: Any): Boolean = callbacks.isOwner(owner)

    @Synchronized
    fun tick(owner: Any, durationSeconds: Long): Boolean {
        if (!owns(owner)) return false
        mutableState.value = mutableState.value.copy(durationSeconds = durationSeconds)
        return true
    }

    @Synchronized
    fun release(owner: Any): Boolean {
        if (!callbacks.release(owner)) return false
        mutableState.value = ActiveCallState()
        return true
    }

    fun isCurrent(call: ActiveCallState): Boolean =
        call.listenerActionToken?.let(::owns) == true

    private fun actionsFor(call: ActiveCallState): CallActionCallbacks? =
        synchronized(this) {
            if (isCurrent(call)) callbacks.actions else null
        }

    fun end(call: ActiveCallState): Boolean = actionsFor(call)?.end?.invoke() == true

    fun toggleAudio(call: ActiveCallState): Boolean = actionsFor(call)?.toggleAudio?.invoke() == true
}
