package com.droidisland.app.island

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A displayed activity and its callbacks share one publication; ticks retain it, replacements do not. */
internal class OwnedRenderedActivity<S : Any, A : Any>(
    private val empty: S,
    private val publicationOf: (S) -> Any?,
    private val withPublication: (S, Any) -> S,
) {
    private data class Binding<A>(val owner: Any, val publication: Any, val actions: A)
    private var binding: Binding<A>? = null
    private val mutableState = MutableStateFlow(empty)
    val state = mutableState.asStateFlow()

    @Synchronized
    fun publish(owner: Any, value: S, actions: A) {
        val token = Any()
        binding = Binding(owner, token, actions)
        mutableState.value = withPublication(value, token)
    }

    @Synchronized
    fun owns(owner: Any): Boolean = binding?.owner === owner

    @Synchronized
    fun update(owner: Any, value: S): Boolean {
        val current = binding?.takeIf { it.owner === owner } ?: return false
        mutableState.value = withPublication(value, current.publication)
        return true
    }

    @Synchronized
    fun release(owner: Any): Boolean {
        if (binding?.owner !== owner) return false
        binding = null
        mutableState.value = empty
        return true
    }

    /** Serialize the current-publication check with dispatch, not just callback lookup. */
    @Synchronized
    fun dispatch(rendered: S, matches: (S) -> Boolean = { true }, action: (A) -> Boolean): Boolean {
        val current = binding ?: return false
        if (publicationOf(rendered) !== current.publication || !matches(mutableState.value)) return false
        return action(current.actions)
    }
}
