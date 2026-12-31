package com.droidisland.app.util

/** All data enters the existing sh -c transport as literal POSIX shell words. */
internal class LiteralShellCommand private constructor(
    internal val script: String,
) {
    // These are the only operators needed by the existing callers.
    fun then(next: LiteralShellCommand): LiteralShellCommand = LiteralShellCommand("$script ; ${next.script}")

    fun andThen(next: LiteralShellCommand): LiteralShellCommand = LiteralShellCommand("$script && ${next.script}")

    override fun toString(): String = "LiteralShellCommand"

    companion object {
        fun of(vararg words: String): LiteralShellCommand {
            require(words.isNotEmpty())
            require(words.none { '\u0000' in it }) { "Invalid shell argument" }
            return LiteralShellCommand(words.joinToString(" ") { word ->
                "'" + word.replace("'", "'\\''") + "'"
            })
        }
    }
}

internal fun isShellPackageName(value: String): Boolean =
    Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*").matches(value)
