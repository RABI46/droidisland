package com.droidisland.app.island

/** An immutable group of action callbacks with an identity-bound lifetime. */
internal class OwnedActionSlot<T : Any> {
    private data class Binding<T>(val owner: Any, val actions: T)

    @Volatile
    private var binding: Binding<T>? = null

    val actions: T? get() = binding?.actions

    @Synchronized
    fun bind(owner: Any, actions: T) {
        binding = Binding(owner, actions)
    }

    fun isOwner(owner: Any): Boolean = binding?.owner === owner

    @Synchronized
    fun release(owner: Any): Boolean {
        if (binding?.owner !== owner) return false
        binding = null
        return true
    }
}

internal data class MediaActionCallbacks(
    val pause: () -> Boolean,
    val playPause: () -> Boolean,
    val skipNext: () -> Boolean,
    val skipPrevious: () -> Boolean,
    val toggleLike: () -> Unit,
    val seekTo: (Long) -> Unit,
)

internal data class RecordingActionCallbacks(
    val stop: () -> Boolean,
    val togglePause: () -> Boolean,
)

internal data class TimerActionCallbacks(
    val togglePause: () -> Boolean,
    val end: () -> Boolean,
)
