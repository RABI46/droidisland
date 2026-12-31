package com.droidisland.app.data

import com.droidisland.app.model.IslandSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class SettingsStoragePolicyTest {
    @Test
    fun recoverableReadFailureUsesDisabledDefaultsAndRetries() =
        runTest {
            var attempts = 0
            val failures = mutableListOf<Boolean>()
            val restored = IslandSettings(isEnabled = true, widthDp = 201, droidbarEnabled = true)
            val states =
                observeSettingsSafely(
                    flow {
                        if (attempts++ == 0) throw IOException("temporary")
                        emit(restored)
                    },
                    { failures.add(it) },
                    {},
                ).take(2).toList()
            assertFalse(states.first().isEnabled)
            assertFalse(states.first().droidbarEnabled)
            assertEquals(restored, states.last())
            assertEquals(listOf(true, false), failures)
        }

    @Test
    fun writeReportsIoFailureButPropagatesCancellation() =
        runTest {
            assertTrue(attemptSettingsWrite {})
            assertFalse(attemptSettingsWrite { throw IOException("failed") })
            try {
                attemptSettingsWrite { throw CancellationException("cancelled") }
                fail("Cancellation must propagate")
            } catch (_: CancellationException) {
                // Expected.
            }
        }
}
