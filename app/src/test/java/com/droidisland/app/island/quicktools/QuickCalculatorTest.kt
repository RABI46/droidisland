package com.droidisland.app.island.quicktools

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickCalculatorTest {
    @Test fun discountAcceptsFrenchDecimalNotationAndReturnsPriceAndSavings() {
        val result = discountResult(" 59,99 ", "15,5")!!
        assertEquals(BigDecimal("50.69"), result.total)
        assertEquals(BigDecimal("9.30"), result.savings)
    }

    @Test fun discountHandlesZeroAndFullDiscountAndRejectsInvalidPercentage() {
        assertEquals(BigDecimal("49.99"), discountResult("49.99", "0")?.total)
        assertEquals(BigDecimal("0.00"), discountResult("49.99", "100")?.total)
        assertNull(discountResult("49.99", "101"))
        assertNull(discountResult("49.99", "-1"))
    }

    @Test fun splitExposesRealCentDistributionInsteadOfLosingRemainder() {
        val result = splitResult("10,00", "3")!!
        assertEquals(BigDecimal("3.34"), result.higherShare)
        assertEquals(1, result.higherCount)
        assertEquals(BigDecimal("3.33"), result.lowerShare)
        assertEquals(2, result.lowerCount)
        val equal = splitResult("12.00", "4")!!
        assertEquals(BigDecimal("3.00"), equal.lowerShare)
        assertEquals(0, equal.higherCount)
        assertEquals(4, equal.lowerCount)
    }

    @Test fun splitRejectsZeroFractionalNegativeOrOutOfRangeValues() {
        for (invalid in listOf("0", "1.5", "-2", "1001", "abc", "")) {
            assertNull(splitResult("20", invalid))
        }
        for (invalid in listOf("-1", "1e2", "2,3.4", "1.001", "1000000000", "")) {
            assertNull(splitResult(invalid, "2"))
        }
        assertEquals(BigDecimal("1234.56"), splitResult("1\u202f234,56", "1")?.lowerShare)
    }
}
