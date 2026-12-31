package com.droidisland.app.tools

import org.junit.Assert.*
import org.junit.Test

class BatterySettingPolicyTest {
    private class FakeCheckpoint(var raw: String? = "v1:empty") {
        var fail = false
        fun open(mayBeOwned: Boolean = false) =
            BatterySettingLease(
                load = { raw },
                save = { checkpoint ->
                    if (fail) false else {
                        raw = checkpoint
                        true
                    }
                },
                valid = { it >= 0 },
                missingMayBeOwned = mayBeOwned,
            )
    }

    private fun BatterySettingLease.confirm(write: BatterySettingLease.Write) {
        assertTrue(begin(write))
        assertTrue(complete(write, true, write.target))
    }

    @Test
    fun shortTimeoutNeverIncreasesAlreadyShortNativeValue() {
        val lease = FakeCheckpoint().open()
        assertNull(lease.plan(10_000, true, ::shortTimeoutTarget))
        assertNull(lease.plan(10_000, false, ::shortTimeoutTarget))
        assertNull(lease.plan(15_000, true, ::shortTimeoutTarget))
        assertNull(lease.plan(null, true, ::shortTimeoutTarget))
    }

    @Test
    fun failedAcquireCannotClaimBaseline() {
        val checkpoint = FakeCheckpoint()
        val lease = checkpoint.open()
        val attempt = requireNotNull(lease.plan(60_000, true, ::shortTimeoutTarget))
        assertEquals(15_000, attempt.target)
        assertTrue(lease.begin(attempt))
        assertEquals("v1:pending", checkpoint.raw)
        assertFalse(lease.complete(attempt, false, 60_000))
        assertEquals("v1:empty", checkpoint.raw)
        assertNull(lease.plan(60_000, false, ::shortTimeoutTarget))
        assertEquals(attempt, lease.plan(60_000, true, ::shortTimeoutTarget))
    }

    @Test
    fun failedRestoreRetainsConfirmedBaselineUntilRetrySucceeds() {
        val checkpoint = FakeCheckpoint()
        val lease = checkpoint.open()
        lease.confirm(requireNotNull(lease.plan(60_000, true, ::shortTimeoutTarget)))
        val restore = requireNotNull(lease.plan(15_000, false, ::shortTimeoutTarget))
        assertEquals(60_000, restore.target)
        assertTrue(lease.begin(restore))
        assertFalse(lease.complete(restore, false, 15_000))
        val retry = checkpoint.open()
        assertEquals(restore, retry.plan(15_000, false, ::shortTimeoutTarget))
        retry.confirm(restore)
        assertNull(retry.plan(60_000, false, ::shortTimeoutTarget))
    }

    @Test
    fun externalChangeMustNotBeOverwrittenOrReacquiredInSameDemand() {
        val checkpoint = FakeCheckpoint()
        val lease = checkpoint.open()
        lease.confirm(requireNotNull(lease.plan(60_000, true, ::shortTimeoutTarget)))
        assertNull(lease.plan(30_000, true, ::shortTimeoutTarget))
        assertEquals("v1:yield", checkpoint.raw)
        val recreated = checkpoint.open()
        assertFalse(recreated.canApply)
        assertNull(recreated.plan(30_000, true, ::shortTimeoutTarget))
        assertNull(recreated.plan(30_000, false, ::shortTimeoutTarget))
        assertTrue(recreated.canApply)
        assertNull(recreated.plan(15_000, false, ::shortTimeoutTarget))
    }

    @Test
    fun changedReductionTargetKeepsOriginalBaselineAcrossRecreation() {
        val checkpoint = FakeCheckpoint()
        val lease = checkpoint.open()
        lease.confirm(requireNotNull(lease.plan(200, true) { it / 2 }))
        val recreated = checkpoint.open()
        assertNull(recreated.plan(100, true) { it / 2 })
        val second = requireNotNull(recreated.plan(100, true) { it / 4 })
        assertEquals(50, second.target)
        recreated.confirm(second)
        assertEquals(200, checkpoint.open().plan(50, false) { it }?.target)
    }

    @Test
    fun interruptedOrCorruptCheckpointNeverAuthorizesAWrite() {
        for (raw in listOf("v1:pending", "garbage", "v1:-1:20", null)) {
            val checkpoint = FakeCheckpoint(raw)
            val lease = checkpoint.open(mayBeOwned = true)
            assertFalse(lease.canApply)
            assertNull(lease.plan(100, true) { it / 2 })
            assertNull(lease.plan(100, false) { it })
            assertEquals(raw, checkpoint.raw)
        }
    }

    @Test
    fun failedCheckpointPreventsPlatformWriteAndFailedReadbackDoesNotSaveBaseline() {
        val checkpoint = FakeCheckpoint()
        val lease = checkpoint.open()
        val write = requireNotNull(lease.plan(100, true) { it / 2 })
        checkpoint.fail = true
        assertFalse(lease.begin(write))
        assertFalse(lease.canApply)
        checkpoint.fail = false
        val second = checkpoint.open()
        assertTrue(second.begin(write))
        assertFalse(second.complete(write, false, null))
        assertEquals("v1:pending", checkpoint.raw)
        assertFalse(checkpoint.open().canApply)
    }

    @Test
    fun brightnessModeIsIncludedInConfirmedBaseline() {
        val original = requireNotNull(brightnessSetting(200, 1))
        val reduced = reducedBrightnessSetting(original, 25)
        assertEquals(150, brightnessRaw(reduced))
        assertEquals(0, brightnessMode(reduced))
        val checkpoint = FakeCheckpoint()
        val lease = checkpoint.open()
        lease.confirm(requireNotNull(lease.plan(original, true) { reducedBrightnessSetting(it, 25) }))
        val recreated = checkpoint.open()
        assertNull(recreated.plan(reduced, true) { reducedBrightnessSetting(it, 25) })
        assertEquals(original, recreated.plan(reduced, false) { it }?.target)
        assertNull(recreated.plan(requireNotNull(brightnessSetting(150, 1)), false) { it })
    }
}
