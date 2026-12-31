package com.droidisland.app.tools

import org.junit.Assert.assertEquals
import org.junit.Test

class PerAppVolumeOwnershipTest {
    private class FakeMedia(var current: Int) {
        val writes = mutableListOf<Int>()
        var confirms = true
        fun write(target: Int): Boolean {
            writes.add(target)
            if (confirms) current = target
            return confirms
        }
    }

    @Test
    fun disablingOrLeavingRuleRestoresOriginalSharedVolumeOnce() {
        val owner = PerAppVolumeOwnership()
        val media = FakeMedia(7)
        owner.reconcile(2, media.current, media::write)
        owner.reconcile(4, media.current, media::write)
        owner.reconcile(null, media.current, media::write)
        owner.reconcile(null, media.current, media::write)
        assertEquals(listOf(2, 4, 7), media.writes)
    }

    @Test
    fun externalVolumeChangeIsNeverOverwrittenByAnotherRuleOrRelease() {
        val owner = PerAppVolumeOwnership()
        val media = FakeMedia(7)
        owner.reconcile(2, media.current, media::write)
        media.current = 6
        owner.reconcile(2, media.current, media::write)
        owner.reconcile(4, media.current, media::write)
        owner.reconcile(null, media.current, media::write)
        assertEquals(6, media.current)
        assertEquals(listOf(2), media.writes)
        // New demand after release gets a fresh baseline.
        owner.reconcile(3, media.current, media::write)
        owner.reconcile(null, media.current, media::write)
        assertEquals(listOf(2, 3, 6), media.writes)
    }

    @Test
    fun failedInitialWriteDoesNotAuthorizeRestorationOverUserChange() {
        val owner = PerAppVolumeOwnership()
        val media = FakeMedia(7)
        media.confirms = false
        owner.reconcile(2, media.current, media::write)
        media.current = 5
        media.confirms = true
        owner.reconcile(null, media.current, media::write)
        assertEquals(5, media.current)
        assertEquals(listOf(2), media.writes)
    }

    @Test
    fun unreadableVolumeCannotAuthorizeWriteAndConfirmedReleaseMayRetry() {
        val owner = PerAppVolumeOwnership()
        val media = FakeMedia(7)
        owner.reconcile(2, null, media::write)
        owner.reconcile(2, media.current, media::write)
        owner.reconcile(null, null, media::write)
        media.confirms = false
        owner.reconcile(null, media.current, media::write)
        media.confirms = true
        owner.reconcile(null, media.current, media::write)
        assertEquals(listOf(2, 7, 7), media.writes)
        assertEquals(7, media.current)
    }

    @Test
    fun failedReleaseThenManualChangeDoesNotRetryOverManualVolume() {
        val owner = PerAppVolumeOwnership()
        val media = FakeMedia(7)
        owner.reconcile(2, media.current, media::write)
        media.confirms = false
        owner.reconcile(null, media.current, media::write)
        media.current = 4
        media.confirms = true
        owner.reconcile(null, media.current, media::write)
        assertEquals(4, media.current)
        assertEquals(listOf(2, 7), media.writes)
    }

    @Test
    fun explicitSameValueOverrideCannotRestoreEarlierBaseline() {
        val owner = PerAppVolumeOwnership()
        val media = FakeMedia(7)
        owner.reconcile(2, media.current, media::write)
        owner.yieldToManual(demandActive = true)
        owner.reconcile(4, media.current, media::write)
        owner.reconcile(null, media.current, media::write)
        assertEquals(2, media.current)
        assertEquals(listOf(2), media.writes)
        owner.reconcile(5, media.current, media::write)
        owner.reconcile(null, media.current, media::write)
        assertEquals(listOf(2, 5, 2), media.writes)
    }

    @Test
    fun directOverrideDuringUnconfirmedReleaseDiscardsOldBaseline() {
        val owner = PerAppVolumeOwnership()
        val media = FakeMedia(7)
        owner.reconcile(2, media.current, media::write)
        media.confirms = false
        owner.reconcile(null, media.current, media::write)
        owner.yieldToManual(demandActive = false)
        media.confirms = true
        media.write(4)
        owner.reconcile(null, media.current, media::write)
        assertEquals(4, media.current)
        assertEquals(listOf(2, 7, 4), media.writes)
    }

    @Test
    fun pendingAppMutationRequiresEnabledUnchangedMasterAndMatchingRule() {
        assertEquals(true, perAppVolumeMutationIsCurrent(true, 4, 4, true))
        assertEquals(false, perAppVolumeMutationIsCurrent(false, 4, 4, true))
        assertEquals(false, perAppVolumeMutationIsCurrent(true, 4, 6, true))
        assertEquals(false, perAppVolumeMutationIsCurrent(true, 4, 4, false))
    }
}
