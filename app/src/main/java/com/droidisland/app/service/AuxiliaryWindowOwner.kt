package com.droidisland.app.service

/**
 * One main-thread-confined window slot. A successful add is the ownership boundary:
 * attachment callbacks can arrive later, so isAttachedToWindow is not that boundary.
 */
internal class AuxiliaryWindowOwner<W : Any, V : Any, P : Any>(
    private val add: (W, V, P) -> Unit,
    private val remove: (W, V) -> Unit,
    private val update: (W, V, P) -> Unit,
    private val onAttachFailure: (V) -> Unit = {},
    private val onError: (String, Exception) -> Unit = { _, _ -> },
) {
    enum class AttachResult { ATTACHED, ALREADY_OWNED, ATTACH_FAILED, CLEANUP_PENDING }
    enum class RemoveResult { REMOVED, ALREADY_EMPTY, CLEANUP_PENDING }

    private data class Owned<W, V, P>(val window: W, val view: V, var params: P)
    private var owned: Owned<W, V, P>? = null
    private var cleanupPending = false

    val view: V? get() = owned?.view?.takeUnless { cleanupPending }
    val params: P? get() = owned?.params?.takeUnless { cleanupPending }

    fun attach(window: W, candidate: V, params: P): AttachResult {
        if (owned != null) {
            if (!cleanupPending) return AttachResult.ALREADY_OWNED
            if (remove() == RemoveResult.CLEANUP_PENDING) return AttachResult.CLEANUP_PENDING
        }
        try {
            add(window, candidate, params)
        } catch (e: Exception) {
            onError("attach", e)
            // Failed add does not grant ownership. Never remove this candidate.
            try {
                onAttachFailure(candidate)
            } catch (cleanupError: Exception) {
                onError("dispose failed attach", cleanupError)
            }
            return AttachResult.ATTACH_FAILED
        }
        owned = Owned(window, candidate, params)
        return AttachResult.ATTACHED
    }

    fun update(params: P): Boolean {
        val current = owned?.takeUnless { cleanupPending } ?: return false
        return try {
            update(current.window, current.view, params)
            current.params = params
            true
        } catch (e: Exception) {
            onError("update", e)
            false
        }
    }

    fun remove(): RemoveResult {
        val current = owned ?: return RemoveResult.ALREADY_EMPTY
        cleanupPending = true
        return try {
            remove(current.window, current.view)
            owned = null
            cleanupPending = false
            RemoveResult.REMOVED
        } catch (e: Exception) {
            // Keep the exact successful add's manager/view for a retry; do not
            // expose a potentially still-registered window to normal updates.
            onError("remove", e)
            RemoveResult.CLEANUP_PENDING
        }
    }
}
