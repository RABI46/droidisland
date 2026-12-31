package com.droidisland.app.island.quicktools

import java.io.FileNotFoundException

/** Missing is a successful null; all other errors leave the record unavailable for editing. */
internal fun <T> readQuickRecord(
    read: () -> ByteArray,
    definitelyMissing: () -> Boolean,
    decode: (ByteArray) -> T,
): Result<T?> =
    runCatching {
        val bytes = try {
            read()
        } catch (failure: FileNotFoundException) {
            if (definitelyMissing()) return@runCatching null
            throw failure
        }
        decode(bytes)
    }

internal fun <T> sameReadableRecord(expected: Result<T?>, observed: Result<T?>): Boolean =
    expected.isSuccess && observed.isSuccess && expected.getOrNull() == observed.getOrNull()

internal fun readCountdownDeadline(contains: () -> Boolean, read: () -> Long): Result<Long?> =
    runCatching { if (contains()) read().also { require(it > 0) } else null }

/** Never release an existing grant, or a new grant that an uncertain write might now reference. */
internal fun shouldReleaseNewTicketGrant(
    alreadyHeld: Boolean,
    previousUri: String?,
    selectedUri: String,
    afterFailure: Result<String?>,
): Boolean =
    !alreadyHeld && previousUri != selectedUri &&
        sameReadableRecord(Result.success(previousUri), afterFailure)
