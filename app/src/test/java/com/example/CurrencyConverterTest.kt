package com.example

import com.example.domain.model.CurrencyCode
import com.example.domain.model.CurrencyFormatOptions
import com.example.domain.model.CurrencySymbolStyle
import com.example.domain.model.KhrRoundingRule
import com.example.domain.model.SymbolPosition
import com.example.utils.CurrencyConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CurrencyConverterTest {

    @Test
    fun `converts USD to KHR and KHR to USD with BigDecimal precision`() {
        val usdToKhr = CurrencyConverter.convert(
            amount = BigDecimal("12.50"),
            from = CurrencyCode.USD,
            to = CurrencyCode.KHR,
            khrPerUsdRate = 4080.0
        )
        assertEquals(0, usdToKhr.roundedTargetAmount.compareTo(BigDecimal("51000")))
        assertEquals("$12.50", usdToKhr.formattedSource)
        assertEquals("51,000 ៛", usdToKhr.formattedTarget)

        val khrToUsd = CurrencyConverter.convert(
            amount = BigDecimal("41000"),
            from = CurrencyCode.KHR,
            to = CurrencyCode.USD,
            khrPerUsdRate = 4100.0
        )
        assertEquals(0, khrToUsd.roundedTargetAmount.compareTo(BigDecimal("10.00")))
        assertEquals("41,000 ៛", khrToUsd.formattedSource)
        assertEquals("$10.00", khrToUsd.formattedTarget)
    }

    @Test
    fun `applies Cambodian KHR cash rounding rules accurately`() {
        val value = BigDecimal("12340")
        assertEquals(BigDecimal("12340"), CurrencyConverter.applyKhrRounding(value, KhrRoundingRule.EXACT))
        assertEquals(BigDecimal("12300"), CurrencyConverter.applyKhrRounding(value, KhrRoundingRule.NEAREST_100))
        assertEquals(BigDecimal("12500"), CurrencyConverter.applyKhrRounding(value, KhrRoundingRule.NEAREST_500))
        assertEquals(BigDecimal("12000"), CurrencyConverter.applyKhrRounding(value, KhrRoundingRule.NEAREST_1000))
        assertEquals(BigDecimal("12500"), CurrencyConverter.applyKhrRounding(BigDecimal("12600"), KhrRoundingRule.NEAREST_500))
    }

    @Test
    fun `supports custom symbol styles positions grouping separators plus sign and Khmer digits`() {
        val isoOptions = CurrencyFormatOptions(
            symbolStyle = CurrencySymbolStyle.ISO_CODE,
            usdSymbolPosition = SymbolPosition.TRAILING,
            khrSymbolPosition = SymbolPosition.LEADING,
            usdDecimalPlaces = 3,
            showPlusSign = true,
            thousandsSeparator = ' ',
            decimalSeparator = ','
        )
        assertEquals(
            "+1 234,500 USD",
            CurrencyConverter.format(BigDecimal("1234.5"), CurrencyCode.USD, isoOptions)
        )
        assertEquals(
            "+KHR 41 000",
            CurrencyConverter.format(BigDecimal("41000"), CurrencyCode.KHR, isoOptions)
        )

        val khmerOptions = CurrencyFormatOptions(
            symbolStyle = CurrencySymbolStyle.KHMER_LABEL,
            khrSymbolPosition = SymbolPosition.TRAILING,
            useKhmerDigits = true,
            groupingEnabled = true
        )
        assertEquals(
            "៤១,០០០ រៀល",
            CurrencyConverter.format(BigDecimal("41000"), CurrencyCode.KHR, khmerOptions)
        )
        assertEquals(
            "ដុល្លារ ១០.៥០",
            CurrencyConverter.format(BigDecimal("10.50"), CurrencyCode.USD, khmerOptions)
        )

        val noSymbolOptions = CurrencyFormatOptions(
            symbolStyle = CurrencySymbolStyle.NONE,
            groupingEnabled = false
        )
        assertEquals(
            "50000",
            CurrencyConverter.format(BigDecimal("50000"), CurrencyCode.KHR, noSymbolOptions)
        )
    }

    @Test
    fun `parses and sanitizes Khmer and ASCII numeral inputs cleanly`() {
        assertEquals("12.50", CurrencyConverter.sanitizeInput("១២.៥០៩", CurrencyCode.USD, maxUsdDecimals = 2))
        assertEquals("12500", CurrencyConverter.sanitizeInput("១២,៥០០.៩៩", CurrencyCode.KHR))
        val parsedKhmer = CurrencyConverter.parseInput("១២,៥០០", CurrencyCode.KHR)
        assertNotNull(parsedKhmer)
        assertEquals(0, parsedKhmer!!.compareTo(BigDecimal("12500")))

        assertNull(CurrencyConverter.parseInput("-5", CurrencyCode.USD))
        assertNull(CurrencyConverter.parseInput("abc", CurrencyCode.USD))
    }

    @Test
    fun `validates exchange rates and prevents minor unit overflow`() {
        assertTrue(CurrencyConverter.isValidRate(4085.5))
        assertFalse(CurrencyConverter.isValidRate(0.0))
        assertFalse(CurrencyConverter.isValidRate(-4100.0))
        assertFalse(CurrencyConverter.isValidRate(Double.NaN))
        assertFalse(CurrencyConverter.isValidRate(Double.POSITIVE_INFINITY))
        assertFalse(CurrencyConverter.isValidRate(5_000_000.0))

        assertEquals(4100.0, CurrencyConverter.normalizeRate(-10.0), 0.0)
        assertEquals(
            Long.MAX_VALUE,
            CurrencyConverter.convertMinorUnits(Long.MAX_VALUE, CurrencyCode.USD, CurrencyCode.KHR, 4100.0)
        )
        assertEquals(
            41_000L,
            CurrencyConverter.convertMinorUnits(1000L, CurrencyCode.USD, CurrencyCode.KHR, 4100.0)
        )
        assertEquals(
            40_000L,
            CurrencyConverter.convertMinorUnits(1000L, CurrencyCode.USD, CurrencyCode.KHR, 4040.0, KhrRoundingRule.NEAREST_1000)
        )
    }

    @Test
    fun `generates quick reference table matching active currency and options`() {
        val rows = CurrencyConverter.quickReferenceTable(
            fromCurrency = CurrencyCode.USD,
            khrPerUsdRate = 4000.0,
            options = CurrencyFormatOptions(khrRoundingRule = KhrRoundingRule.NEAREST_1000)
        )
        assertEquals(6, rows.size)
        assertEquals("$1.00", rows.first().sourceFormatted)
        assertEquals("4,000 ៛", rows.first().targetFormatted)
        assertEquals("100", rows.last().rawSourceAmount)
        assertEquals("400,000 ៛", rows.last().targetFormatted)
    }
}
