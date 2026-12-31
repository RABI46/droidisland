package com.droidisland.app.island

import com.droidisland.app.model.NotificationInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationProgressPolicyTest {
    private val base = NotificationInfo("id", "app", "App", "Title", "Body")

    @Test fun positiveMaximumIsProgressEvenWhenCurrentValueIsUnknown() {
        assertTrue(base.copy(progress = -1, maxProgress = 100).hasProgress)
        assertTrue(base.copy(progress = 0, maxProgress = 100).hasProgress)
        assertTrue(base.copy(isIndeterminate = true).hasProgress)
        assertFalse(base.copy(progress = 5, maxProgress = 0).hasProgress)
    }
}
