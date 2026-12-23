package com.example

import com.example.data.entity.TransactionEntity
import com.example.domain.model.CurrencyCode
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.TransactionType
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.utils.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class ExampleUnitTest {

    @Test
    fun `parseAmountToMinor handles USD cents and KHR integer riels safely`() {
        assertEquals(1250L, CurrencyUtils.parseAmountToMinor("12.50", CurrencyCode.USD))
        assertEquals(1000L, CurrencyUtils.parseAmountToMinor("10", CurrencyCode.USD))
        assertEquals(15000L, CurrencyUtils.parseAmountToMinor("15,000", CurrencyCode.KHR))
        assertNull(CurrencyUtils.parseAmountToMinor("0", CurrencyCode.USD))
        assertNull(CurrencyUtils.parseAmountToMinor("-5.00", CurrencyCode.USD))
        assertNull(CurrencyUtils.parseAmountToMinor("12.50", CurrencyCode.KHR))
    }

    @Test
    fun `computeTotals keeps USD and KHR strictly separate unless conversion is enabled`() {
        val txs = listOf(
            TransactionEntity(
                id = 1,
                title = "Salary",
                amountMinor = 1000_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.INCOME.name,
                categoryId = 10,
                timestampMillis = 1000L
            ),
            TransactionEntity(
                id = 2,
                title = "Lunch",
                amountMinor = 20000L,
                currencyCode = CurrencyCode.KHR.name,
                type = TransactionType.EXPENSE.name,
                categoryId = 1,
                timestampMillis = 2000L
            )
        )

        val separate = CurrencyUtils.computeTotals(
            transactions = txs,
            preferredCurrency = CurrencyCode.USD,
            khrPerUsdRate = 4000.0,
            combineWithRate = false
        )
        assertEquals(1000_00L, separate.usdIncomeMinor)
        assertEquals(0L, separate.usdExpenseMinor)
        assertEquals(0L, separate.khrIncomeMinor)
        assertEquals(20000L, separate.khrExpenseMinor)
        assertNull(separate.combinedBalanceMinor)

        val combined = CurrencyUtils.computeTotals(
            transactions = txs,
            preferredCurrency = CurrencyCode.USD,
            khrPerUsdRate = 4000.0,
            combineWithRate = true
        )
        assertEquals(1000_00L, combined.combinedIncomeMinor)
        assertEquals(5_00L, combined.combinedExpenseMinor)
        assertEquals(995_00L, combined.combinedBalanceMinor)
    }

    @Test
    fun `computeNextDueDate advances daily weekly monthly and custom schedules accurately`() {
        val baseCal = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.JANUARY, 15, 9, 0, 0)
        }
        val baseMillis = baseCal.timeInMillis

        val nextDay = DateUtils.computeNextDueDate(baseMillis, RecurringFrequency.DAILY, 1)
        val nextWeek = DateUtils.computeNextDueDate(baseMillis, RecurringFrequency.WEEKLY, 1)
        val nextMonth = DateUtils.computeNextDueDate(baseMillis, RecurringFrequency.MONTHLY, 1)
        val nextCustom = DateUtils.computeNextDueDate(baseMillis, RecurringFrequency.CUSTOM_DAYS, 10)

        assertTrue(nextDay > baseMillis)
        assertTrue(nextWeek > nextDay)
        assertTrue(nextMonth > nextWeek)
        assertEquals(10L * 24L * 60L * 60L * 1000L, nextCustom - baseMillis)
    }

    @Test
    fun `monthly recurrence preserves dayOfMonth anchor across short months`() {
        val jan31 = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.JANUARY, 31, 9, 0, 0)
        }.timeInMillis

        val patternInfo = DateUtils.buildRecurrencePattern(RecurringFrequency.MONTHLY, 1, jan31)
        assertEquals("MONTHLY:DOM_31", patternInfo.pattern)
        assertEquals(31, patternInfo.dayOfMonth)

        val febDue = DateUtils.computeNextDueDate(
            currentDueMillis = jan31,
            frequency = RecurringFrequency.MONTHLY,
            intervalDays = 1,
            dayOfMonth = patternInfo.dayOfMonth
        )
        val marDue = DateUtils.computeNextDueDate(
            currentDueMillis = febDue,
            frequency = RecurringFrequency.MONTHLY,
            intervalDays = 1,
            dayOfMonth = patternInfo.dayOfMonth
        )

        val febCal = Calendar.getInstance().apply { timeInMillis = febDue }
        val marCal = Calendar.getInstance().apply { timeInMillis = marDue }
        assertEquals(Calendar.FEBRUARY, febCal.get(Calendar.MONTH))
        assertEquals(28, febCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.MARCH, marCal.get(Calendar.MONTH))
        assertEquals(31, marCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `sanitizeAmountInput convertInputOnCurrencySwitch and sanitizeDecimalInput enforce valid numeric inputs`() {
        assertEquals("12.34", CurrencyUtils.sanitizeAmountInput("12.3.49a", CurrencyCode.USD))
        assertEquals("0.5", CurrencyUtils.sanitizeAmountInput(".5", CurrencyCode.USD))
        assertEquals("15000", CurrencyUtils.sanitizeAmountInput("15,000.99", CurrencyCode.KHR))

        assertEquals("100", CurrencyUtils.convertInputOnCurrencySwitch("100.50", CurrencyCode.KHR))
        assertEquals("4500", CurrencyUtils.convertInputOnCurrencySwitch("4500", CurrencyCode.USD))
        assertEquals("", CurrencyUtils.convertInputOnCurrencySwitch("   ", CurrencyCode.KHR))

        assertEquals("4050.75", CurrencyUtils.sanitizeDecimalInput("4050.7.5abc"))
        assertEquals("0.5", CurrencyUtils.sanitizeDecimalInput(".5"))
    }

    @Test
    fun `computeNextDueDate WEEKLY advances exactly 7 days regardless of locale firstDayOfWeek`() {
        val originalLocale = Locale.getDefault()
        try {
            listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("km")).forEach { locale ->
                Locale.setDefault(locale)
                // Sunday in 2026 (Nov 15, 2026 is a Sunday)
                val sundayMillis = Calendar.getInstance().apply {
                    clear()
                    set(2026, Calendar.NOVEMBER, 15, 9, 0, 0)
                }.timeInMillis

                val nextWeekMillis = DateUtils.computeNextDueDate(
                    currentDueMillis = sundayMillis,
                    frequency = RecurringFrequency.WEEKLY,
                    intervalDays = 1,
                    dayOfWeek = Calendar.SUNDAY
                )
                val nextCal = Calendar.getInstance().apply { timeInMillis = nextWeekMillis }
                assertEquals(7L * 24L * 60L * 60L * 1000L, nextWeekMillis - sundayMillis)
                assertEquals(Calendar.SUNDAY, nextCal.get(Calendar.DAY_OF_WEEK))
                assertEquals(22, nextCal.get(Calendar.DAY_OF_MONTH))
            }
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun `adaptiveColor darkens pale palette swatches in light mode while preserving dark mode`() {
        val brightChalkDark = CategoryIconMapper.adaptiveColor(0xFFE5E5E5, isDark = true)
        assertTrue(brightChalkDark.red > 0.85f)

        val brightChalkLight = CategoryIconMapper.adaptiveColor(0xFFE5E5E5, isDark = false)
        val slateGrayLight = CategoryIconMapper.adaptiveColor(0xFF858585, isDark = false)
        assertTrue(brightChalkLight.red < 0.55f)
        assertTrue(slateGrayLight.red < 0.55f)
        assertNotEquals(brightChalkLight, slateGrayLight)
    }

    @Test
    fun `parseAmountToMinor and ReceiptParser prevent Long overflow and computeTotals saturates safely`() {
        assertNull(CurrencyUtils.parseAmountToMinor("999999999999999999.99", CurrencyCode.USD))
        val nearMax = (Long.MAX_VALUE / 100L) - 1L
        assertEquals(nearMax * 100L, CurrencyUtils.parseAmountToMinor(nearMax.toString(), CurrencyCode.USD))

        val hugeTxs = listOf(
            TransactionEntity(
                id = 1,
                title = "Huge 1",
                amountMinor = Long.MAX_VALUE - 100L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.INCOME.name,
                categoryId = 10,
                timestampMillis = 1000L
            ),
            TransactionEntity(
                id = 2,
                title = "Huge 2",
                amountMinor = 5000L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.INCOME.name,
                categoryId = 10,
                timestampMillis = 2000L
            )
        )
        val totals = CurrencyUtils.computeTotals(hugeTxs, CurrencyCode.USD, 4100.0, false)
        assertEquals(Long.MAX_VALUE, totals.usdIncomeMinor)

        val receipt = com.example.utils.ReceiptParser.parse(
            "TOTAL $999999999999999999.99\nACTUAL TOTAL $14.25",
            CurrencyCode.USD
        )
        assertEquals(1425L, receipt.amountMinor)
    }
}
