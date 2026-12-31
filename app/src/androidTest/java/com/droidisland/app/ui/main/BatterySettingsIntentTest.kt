package com.droidisland.app.ui.main

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.droidisland.app.permissions.PermissionHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BatterySettingsIntentTest {
    @Test
    fun opensAndroidSettingsForThisAppWithoutRequestingAnExemption() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = PermissionHelper.appBatterySettingsIntent(context)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package", intent.data?.scheme)
        assertEquals(context.packageName, intent.data?.schemeSpecificPart)
    }
}
