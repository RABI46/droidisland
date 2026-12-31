package com.droidisland.app.updates

import org.junit.Assert.assertEquals
import org.junit.Test

/** Fixture-only Atom parsing: never opens a network connection. */
class GithubReleaseAtomTest {
    @Test
    fun parsesEntryOrderAndDecodedContent() {
        val xml = """
            <?xml version="1.0"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>New &amp; improved</title>
                <link rel="alternate" href="https://github.com/x/y/releases/tag/v2.0"/>
                <content type="html">&lt;p&gt;Fix &amp;amp; verify&lt;/p&gt;&lt;li&gt;Second&lt;/li&gt;</content>
              </entry>
              <entry>
                <title>Older</title>
                <link rel="alternate" href="https://github.com/x/y/releases/tag/v1.0"/>
              </entry>
            </feed>
        """.trimIndent()
        val entries = parseGithubAtomEntries(xml).toList()
        assertEquals(listOf("New & improved", "Older"), entries.map { it.title })
        assertEquals("https://github.com/x/y/releases/tag/v2.0", entries.first().links.single())
        assertEquals("Fix & verify\n• Second", multilineReleaseNotes(entries.first().content))
        assertEquals("Fix & verify Second", singleLineReleaseNotes(entries.first().content))
    }
}
