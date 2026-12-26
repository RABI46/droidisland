package com.droidisland.app.island

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class MultiCompactOverflowContractTest {
    @Test fun overflowIsAccessibleWithoutDrawingOverActivityContent() {
        val path = "src/main/java/com/droidisland/app/island/MultiActivityPanel.kt"
        val source = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
        assertFalse("No +N label may obscure a battery or timer", source.contains("Text(\"+" + '$' + "hidden"))
        assertTrue(source.contains("multi_activity_accessibility"))
        assertTrue(source.contains("leftEntries.asReversed().forEach { Cell(it) }"))
        assertTrue(source.contains("rightEntries.forEach { Cell(it) }"))
    }
}
