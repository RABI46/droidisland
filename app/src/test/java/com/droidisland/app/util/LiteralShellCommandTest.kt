package com.droidisland.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LiteralShellCommandTest {
    @Test
    fun quotesShellMetacharactersAsData() {
        val value = "a' b; \$HOME \\x `whoami` \$(echo bad)\n*"
        val command = LiteralShellCommand.of("settings", "put", "secure", "icon_blacklist", value)
        assertEquals(
            "'settings' 'put' 'secure' 'icon_blacklist' 'a'\\'' b; \$HOME \\x `whoami` \$(echo bad)\n*'",
            command.script,
        )
        assertEquals("LiteralShellCommand", command.toString())
    }

    @Test
    fun quotesEmptyAndRestoredValuesWithoutAddingOperators() {
        assertEquals("'settings' 'put' 'global' 'policy_control' ''", LiteralShellCommand.of("settings", "put", "global", "policy_control", "").script)
        val command = LiteralShellCommand.of("settings", "put", "system", "status_bar_show_battery_percent", "1 ; echo extra")
        assertEquals("'settings' 'put' 'system' 'status_bar_show_battery_percent' '1 ; echo extra'", command.script)
    }

    @Test
    fun preservesOnlyExplicitSequenceOperators() {
        val first = LiteralShellCommand.of("first", "a&&b")
        val second = LiteralShellCommand.of("second", ";")
        assertEquals("'first' 'a&&b' ; 'second' ';'", first.then(second).script)
        assertEquals("'first' 'a&&b' && 'second' ';'", first.andThen(second).script)
    }

    @Test
    fun rejectsUnrepresentableArgumentsAndMalformedPackageSelectors() {
        assertThrows(IllegalArgumentException::class.java) { LiteralShellCommand.of("settings", "x\u0000y") }
        listOf("", "--user", "com.foo;echo", "com.foo \$(id)", "1000", "com..foo", "com.foo\nbar").forEach {
            assertFalse(isShellPackageName(it))
        }
        listOf("android", "com.android.systemui", "com.example_app.test2").forEach {
            assertTrue(isShellPackageName(it))
        }
    }
}
