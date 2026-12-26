package com.droidisland.app.ui.main

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSupportContractTest {
    @Test
    fun supportAndStoreAreReachableBeforeHomeUtilityCards() {
        val path = "src/main/java/com/droidisland/app/ui/main/MainScreen.kt"
        val source = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
        val support = source.indexOf("HomeSupportActions(")
        val utilities = source.indexOf("HomeUtilityCards(")
        assertTrue("The labelled support controls must be above the home utility cards", support in 0 until utilities)
        assertTrue("The store must open an explicitly preview-only screen", source.contains("PlusPreviewDialog("))
    }
}
