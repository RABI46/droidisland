package com.droidisland.app.island.quicktools

import java.io.FileNotFoundException
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class QuickRecordRecoveryTest {
    @Test
    fun onlyProvenMissingRecordIsWritableAsEmpty() {
        val missing = readQuickRecord({ throw FileNotFoundException() }, { true }) { it.decodeToString() }
        val uncertain = readQuickRecord({ throw FileNotFoundException() }, { false }) { it.decodeToString() }
        val unread = readQuickRecord({ throw IOException() }, { true }) { it.decodeToString() }
        assertTrue(missing.isSuccess)
        assertNull(missing.getOrNull())
        assertTrue(uncertain.isFailure)
        assertTrue(unread.isFailure)
        assertFalse(sameReadableRecord(missing, uncertain))
        assertFalse(sameReadableRecord(unread, missing))
    }

    @Test
    fun corruptRecordStaysUnavailableUntilSuccessfulRetry() {
        var input = "not-a-number"
        val load = { readQuickRecord({ input.encodeToByteArray() }, { false }) { it.decodeToString().toLong() } }
        val corrupt = load()
        assertTrue(corrupt.isFailure)
        assertEquals("not-a-number", input)
        input = "123"
        val recovered = load()
        assertEquals(123L, recovered.getOrNull())
        assertFalse(sameReadableRecord(corrupt, recovered))
        assertTrue(sameReadableRecord(recovered, load()))
        input = "456"
        assertFalse(sameReadableRecord(recovered, load()))
    }

    @Test
    fun countdownSeparatesAbsentInvalidAndReadFailure() {
        assertTrue(readCountdownDeadline({ false }, { error("must not read") }).isSuccess)
        assertTrue(readCountdownDeadline({ true }, { 0L }).isFailure)
        assertTrue(readCountdownDeadline({ true }, { -1L }).isFailure)
        assertTrue(readCountdownDeadline({ true }, { throw ClassCastException() }).isFailure)
        assertTrue(readCountdownDeadline({ throw SecurityException() }, { 123L }).isFailure)
        assertEquals(123L, readCountdownDeadline({ true }, { 123L }).getOrNull())
    }

    @Test
    fun ticketReleaseRequiresConfirmedUnchangedRecordAndNewlyObtainedGrant() {
        val before = "content://old"
        val selected = "content://new"
        assertTrue(shouldReleaseNewTicketGrant(false, before, selected, Result.success(before)))
        assertTrue(shouldReleaseNewTicketGrant(false, null, selected, Result.success(null)))
        assertFalse(shouldReleaseNewTicketGrant(true, before, selected, Result.success(before)))
        assertFalse(shouldReleaseNewTicketGrant(false, selected, selected, Result.success(selected)))
        assertFalse(shouldReleaseNewTicketGrant(false, before, selected, Result.success(selected)))
        assertFalse(shouldReleaseNewTicketGrant(false, before, selected, Result.failure(IOException())))
    }
}
