package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.MyMoneyDatabase
import com.example.data.entity.BudgetEntity
import com.example.data.entity.RecurringTransactionEntity
import com.example.data.entity.TransactionEntity
import com.example.data.repository.BackupRepository
import com.example.data.repository.MoneyRepository
import com.example.domain.model.BackupPayload
import com.example.domain.model.BackupTransactionDto
import com.example.domain.model.BudgetAlertLevel
import com.example.domain.model.CurrencyCode
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RestoreConflictMode
import com.example.domain.model.TransactionType
import com.example.domain.model.UserPreferences
import com.example.utils.DateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: MyMoneyDatabase
    private lateinit var moneyRepo: MoneyRepository
    private lateinit var backupRepo: BackupRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        moneyRepo = MoneyRepository(context, database)
        backupRepo = BackupRepository(context, database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name and default categories seed correctly`() = runTest {
        assertEquals("MY MONEY", context.getString(R.string.app_name))
        moneyRepo.ensureDefaultCategoriesSeeded()
        val categories = database.categoryDao().getAll()
        assertEquals(15, categories.size)
        assertEquals(9, categories.count { it.type == TransactionType.EXPENSE.name })
        assertEquals(6, categories.count { it.type == TransactionType.INCOME.name })
    }

    @Test
    fun `localeHelper switches strings dynamically between English and Khmer`() {
        val enContext = com.example.utils.LocaleHelper.createLocalizedContext(
            context,
            com.example.domain.model.AppLanguage.EN
        )
        val kmContext = com.example.utils.LocaleHelper.createLocalizedContext(
            context,
            com.example.domain.model.AppLanguage.KM
        )

        assertEquals("Home", enContext.getString(R.string.nav_home))
        assertEquals("ទំព័រដើម", kmContext.getString(R.string.nav_home))
        assertEquals("Food", enContext.getString(R.string.cat_food))
        assertEquals("អាហារ", kmContext.getString(R.string.cat_food))
    }

    @Test
    fun `recurring transactions generate idempotently without duplicates`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val today = DateUtils.startOfDayMillis(System.currentTimeMillis())

        moneyRepo.saveRecurringRule(
            RecurringTransactionEntity(
                title = "Daily Coffee",
                amountMinor = 350L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                frequency = RecurringFrequency.DAILY.name,
                intervalDays = 1,
                nextDueDateMillis = today
            )
        )

        val firstRun = moneyRepo.processDueRecurringTransactions(today)
        val secondRun = moneyRepo.processDueRecurringTransactions(today)

        assertEquals(1, firstRun)
        assertEquals(0, secondRun)
        assertEquals(1, database.transactionDao().getAll().size)
    }

    @Test
    fun `budget alerts trigger approaching and exceeded levels accurately`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val now = System.currentTimeMillis()
        val monthKey = DateUtils.currentMonthKey(now)

        moneyRepo.saveBudget(
            BudgetEntity(
                categoryId = foodCat.id,
                limitMinor = 100_00L,
                currencyCode = CurrencyCode.USD.name,
                monthKey = monthKey,
                alertThresholdPercent = 80
            )
        )

        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Groceries",
                amountMinor = 85_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                timestampMillis = now
            )
        )
        val approaching = moneyRepo.evaluateBudgetAlerts(monthKey)
        assertEquals(1, approaching.size)
        assertEquals(BudgetAlertLevel.APPROACHING, approaching.first().level)

        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Dinner",
                amountMinor = 25_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                timestampMillis = now
            )
        )
        val exceeded = moneyRepo.evaluateBudgetAlerts(monthKey)
        assertEquals(1, exceeded.size)
        assertEquals(BudgetAlertLevel.EXCEEDED, exceeded.first().level)
    }

    @Test
    fun `backup restore merge skips duplicates safely`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val now = 1_700_000_000_000L

        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Noodles",
                amountMinor = 12000L,
                currencyCode = CurrencyCode.KHR.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                timestampMillis = now
            )
        )

        val payload = BackupPayload(
            exportedAtMillis = now,
            categories = emptyList(),
            transactions = listOf(
                BackupTransactionDto(
                    id = 99,
                    title = "Noodles",
                    amountMinor = 12000L,
                    currencyCode = CurrencyCode.KHR.name,
                    type = TransactionType.EXPENSE.name,
                    categoryId = foodCat.id,
                    timestampMillis = now
                ),
                BackupTransactionDto(
                    id = 100,
                    title = "Tea",
                    amountMinor = 5000L,
                    currencyCode = CurrencyCode.KHR.name,
                    type = TransactionType.EXPENSE.name,
                    categoryId = foodCat.id,
                    timestampMillis = now + 1000L
                )
            ),
            budgets = emptyList(),
            recurringRules = emptyList()
        )

        val result = backupRepo.restoreBackup(payload, RestoreConflictMode.MERGE_SKIP_DUPLICATES)
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrThrow().transactionsRestored)
        assertEquals(2, database.transactionDao().getAll().size)
    }

    @Test
    fun `json export and import preserves transactions and recurrence patterns`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val salaryCat = database.categoryDao().getByLocalizationKey("cat_salary")!!
        val startDay = DateUtils.startOfDayMillis(1_700_000_000_000L)
        val patternInfo = DateUtils.buildRecurrencePattern(RecurringFrequency.WEEKLY, 1, startDay)

        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Freelance Bonus",
                amountMinor = 250_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.INCOME.name,
                categoryId = salaryCat.id,
                timestampMillis = startDay,
                note = "Client payout"
            )
        )
        moneyRepo.saveRecurringRule(
            RecurringTransactionEntity(
                title = "Weekly Stipend",
                amountMinor = 100_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.INCOME.name,
                categoryId = salaryCat.id,
                frequency = RecurringFrequency.WEEKLY.name,
                intervalDays = 1,
                nextDueDateMillis = startDay,
                recurrencePattern = patternInfo.pattern,
                dayOfWeek = patternInfo.dayOfWeek,
                endDateMillis = startDay + 7L * 24L * 60L * 60L * 1000L
            )
        )

        val exportedJson = backupRepo.exportJsonBackupToString()
        val preview = backupRepo.parseBackupJson(exportedJson).getOrThrow()
        assertEquals(1, preview.transactionCount)
        assertEquals(1, preview.recurringCount)
        assertEquals(patternInfo.pattern, preview.payload.recurringRules.first().recurrencePattern)

        val replaceResult = backupRepo.restoreBackup(preview.payload, RestoreConflictMode.REPLACE_ALL).getOrThrow()
        assertEquals(1, replaceResult.transactionsRestored)
        assertEquals(1, replaceResult.recurringRestored)
        assertEquals(patternInfo.pattern, database.recurringTransactionDao().getAll().first().recurrencePattern)

        val standaloneArrayJson = """
            [
              {
                "id": 500,
                "title": "Imported Coffee",
                "amountMinor": 450,
                "currencyCode": "USD",
                "type": "EXPENSE",
                "categoryId": ${salaryCat.id},
                "timestampMillis": ${startDay + 5000L},
                "note": "Array JSON"
              }
            ]
        """.trimIndent()
        val arrayPreview = backupRepo.parseBackupJson(standaloneArrayJson).getOrThrow()
        val mergeResult = backupRepo.restoreBackup(arrayPreview.payload, RestoreConflictMode.MERGE_SKIP_DUPLICATES).getOrThrow()
        assertEquals(1, mergeResult.transactionsRestored)
        assertEquals(2, database.transactionDao().getAll().size)
    }

    @Test
    fun `recurring rule stops and pauses after endDateMillis while tracking lastGeneratedAtMillis`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val day1 = DateUtils.startOfDayMillis(1_700_000_000_000L)
        val day2 = day1 + 24L * 60L * 60L * 1000L
        val day5 = day1 + 4L * 24L * 60L * 60L * 1000L

        val ruleId = moneyRepo.saveRecurringRule(
            RecurringTransactionEntity(
                title = "Short Meal Plan",
                amountMinor = 10_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                frequency = RecurringFrequency.DAILY.name,
                intervalDays = 1,
                nextDueDateMillis = day1,
                recurrencePattern = "DAILY",
                endDateMillis = day2
            )
        )

        val generated = moneyRepo.processDueRecurringTransactions(day5)
        assertEquals(2, generated)
        val updatedRule = database.recurringTransactionDao().getAll().first { it.id == ruleId }
        assertTrue(updatedRule.isPaused)
        assertEquals(day5, updatedRule.lastGeneratedAtMillis)
    }

    @Test
    fun `transaction search filters by note or category name`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val travelCat = database.categoryDao().getByLocalizationKey("cat_travel")!!
        val now = System.currentTimeMillis()

        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Morning Bite",
                amountMinor = 6_50L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                timestampMillis = now,
                note = "Bakery receipt #42"
            )
        )
        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "TukTuk",
                amountMinor = 3_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = travelCat.id,
                timestampMillis = now + 1000L,
                note = "Airport dropoff"
            )
        )

        val app = context.applicationContext as android.app.Application
        val allTx = database.transactionDao().getAll()
        val allCats = database.categoryDao().getAll()

        // Filter by note substring
        val noteMatches = com.example.viewmodel.TransactionViewModel.filterHistoryItems(
            application = app,
            transactions = allTx,
            categories = allCats,
            filter = com.example.viewmodel.HistoryFilterState(searchQuery = "bakery"),
            nowMillis = now
        )
        assertEquals(1, noteMatches.size)
        assertEquals("Morning Bite", noteMatches.first().entity.title)

        // Filter by category name
        val categoryMatches = com.example.viewmodel.TransactionViewModel.filterHistoryItems(
            application = app,
            transactions = allTx,
            categories = allCats,
            filter = com.example.viewmodel.HistoryFilterState(searchQuery = "Travel"),
            nowMillis = now
        )
        assertEquals(1, categoryMatches.size)
        assertEquals("TukTuk", categoryMatches.first().entity.title)
    }

    @Test
    fun `local notifications trigger at 80 percent and 100 percent of category monthly budget`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)
        notificationManager.cancelAll()

        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val travelCat = database.categoryDao().getByLocalizationKey("cat_travel")!!
        val now = System.currentTimeMillis()
        val monthKey = DateUtils.currentMonthKey(now)
        val prefs = UserPreferences(
            language = com.example.domain.model.AppLanguage.EN,
            budgetNotificationsEnabled = true
        )

        moneyRepo.saveBudget(
            BudgetEntity(
                categoryId = foodCat.id,
                limitMinor = 100_00L,
                currencyCode = CurrencyCode.USD.name,
                monthKey = monthKey,
                alertThresholdPercent = 80
            )
        )

        // Spending in another category should not trigger Food budget notification
        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Flight",
                amountMinor = 95_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = travelCat.id,
                timestampMillis = now
            )
        )
        moneyRepo.evaluateAndNotifyBudgetAlerts(listOf(monthKey), prefs)
        assertEquals(0, shadowNotificationManager.allNotifications.size)

        // Reach 80% ($80 of $100) -> triggers approaching local notification
        val mealId = moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Grocery Run",
                amountMinor = 80_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                timestampMillis = now
            )
        )
        moneyRepo.evaluateAndNotifyBudgetAlerts(listOf(monthKey), prefs)
        assertEquals(1, shadowNotificationManager.allNotifications.size)
        val alert80Title = shadowNotificationManager.allNotifications.first().extras
            .getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()
        assertEquals("Approaching Food Budget", alert80Title)

        // Spending $85 does not duplicate 80% notification
        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Coffee",
                amountMinor = 5_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                timestampMillis = now
            )
        )
        moneyRepo.evaluateAndNotifyBudgetAlerts(listOf(monthKey), prefs)
        assertEquals(1, shadowNotificationManager.allNotifications.size)

        // Reach 100% ($100 of $100) -> triggers second distinct local notification
        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Dinner",
                amountMinor = 15_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                timestampMillis = now
            )
        )
        moneyRepo.evaluateAndNotifyBudgetAlerts(listOf(monthKey), prefs)
        assertEquals(2, shadowNotificationManager.allNotifications.size)
        val titles = shadowNotificationManager.allNotifications.mapNotNull {
            it.extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()
        }
        assertTrue(titles.contains("100% of Food Budget Reached"))

        // Deleting the $80 expense drops spending back to 20% and resets threshold cleanly without firing alert
        notificationManager.cancelAll()
        moneyRepo.deleteTransaction(mealId)
        val downgradeAlerts = moneyRepo.evaluateAndNotifyBudgetAlerts(listOf(monthKey), prefs)
        assertTrue(downgradeAlerts.isEmpty())
        assertEquals(0, shadowNotificationManager.allNotifications.size)
        val resetBudget = database.budgetDao().getByMonth(monthKey).first()
        assertEquals(BudgetAlertLevel.NONE.name, resetBudget.lastAlertLevelSent)
    }

    @Test
    fun `receiptParser extracts USD total, date, and merchant accurately while ignoring subtotal and years`() {
        val sampleReceipt = """
            TAX INVOICE
            Brown Coffee & Bakery
            Tel: 012 345 678
            Receipt #: 20260412
            Date: 2026-11-16 09:42
            Iced Latte           $4.50
            Croissant            $3.75
            Subtotal             $8.25
            VAT (10%)            $0.83
            GRAND TOTAL          $9.08
            Thank you
        """.trimIndent()

        val parsed = com.example.utils.ReceiptParser.parse(sampleReceipt, CurrencyCode.USD)

        assertEquals(908L, parsed.amountMinor)
        assertEquals(CurrencyCode.USD, parsed.currency)
        assertEquals("Brown Coffee & Bakery", parsed.merchantTitle)
        assertEquals("20261116", DateUtils.formatExecutionDayKey(parsed.dateMillis!!))
    }

    @Test
    fun `receiptParser extracts KHR total and alternative date formats`() {
        val khrReceipt = """
            Kampuchea Mart
            16/11/2026
            Items x3
            Subtotal 40,000 KHR
            សរុប 45,000 KHR
        """.trimIndent()

        val khrParsed = com.example.utils.ReceiptParser.parse(khrReceipt, CurrencyCode.USD)
        assertEquals(45000L, khrParsed.amountMinor)
        assertEquals(CurrencyCode.KHR, khrParsed.currency)
        assertEquals("Kampuchea Mart", khrParsed.merchantTitle)
        assertEquals("20261116", DateUtils.formatExecutionDayKey(khrParsed.dateMillis!!))

        val namedDateReceipt = """
            City Bookshop
            Nov 16, 2026
            Total Due USD 18.50
        """.trimIndent()
        val namedParsed = com.example.utils.ReceiptParser.parse(namedDateReceipt, CurrencyCode.KHR)
        assertEquals(1850L, namedParsed.amountMinor)
        assertEquals(CurrencyCode.USD, namedParsed.currency)
        assertEquals("20261116", DateUtils.formatExecutionDayKey(namedParsed.dateMillis!!))
    }

    @Test
    fun `biometric lock preference persists and MainViewModel locks on background when enabled`() = kotlinx.coroutines.runBlocking {
        val prefsStore = com.example.data.local.PreferencesDataStore(context)
        prefsStore.setBiometricLockEnabled(true)

        val vm = com.example.viewmodel.MainViewModel(prefsStore, moneyRepo)
        val collectJob = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            vm.preferences.collect {}
        }
        try {
            val deadline = System.currentTimeMillis() + 5000L
            while ((!vm.initialPrefsLoaded.value || !vm.preferences.value.biometricLockEnabled) &&
                System.currentTimeMillis() < deadline
            ) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                kotlinx.coroutines.delay(20)
            }
            assertEquals(true, vm.initialPrefsLoaded.value)
            // Fresh launch with biometric lock enabled starts locked until authenticated
            assertEquals(false, vm.isBiometricUnlocked.value)
            assertEquals(true, vm.preferences.value.biometricLockEnabled)

            vm.markBiometricUnlocked()
            assertEquals(true, vm.isBiometricUnlocked.value)

            vm.lockIfBiometricEnabled()
            assertEquals(false, vm.isBiometricUnlocked.value)

            vm.setBiometricLockEnabled(false)
            val disableDeadline = System.currentTimeMillis() + 5000L
            while (vm.preferences.value.biometricLockEnabled &&
                System.currentTimeMillis() < disableDeadline
            ) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                kotlinx.coroutines.delay(20)
            }
            assertEquals(false, vm.preferences.value.biometricLockEnabled)
            vm.lockIfBiometricEnabled()
            assertEquals(true, vm.isBiometricUnlocked.value)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun `csv export outputs spreadsheet-ready UTF-8 BOM rows with ISO dates and quote escaping`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val salaryCat = database.categoryDao().getByLocalizationKey("cat_salary")!!
        val cal = java.util.Calendar.getInstance().apply {
            clear()
            set(2026, java.util.Calendar.NOVEMBER, 16, 12, 0, 0)
        }

        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Coffee \"Special\"",
                amountMinor = 450L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                timestampMillis = cal.timeInMillis,
                note = "With comma, and \"quotes\""
            )
        )
        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "ប្រាក់ខែ",
                amountMinor = 2_000_000L,
                currencyCode = CurrencyCode.KHR.name,
                type = TransactionType.INCOME.name,
                categoryId = salaryCat.id,
                timestampMillis = cal.timeInMillis,
                note = "Monthly salary"
            )
        )

        val csv = backupRepo.exportCsvReportToString()
        assertTrue(csv.startsWith("\uFEFFDate,Type,Title,Category,Amount,Currency,Formatted,Note"))
        assertTrue(csv.contains("\"2026-11-16\",\"EXPENSE\",\"Coffee \"\"Special\"\"\",\"Food\",\"4.50\",\"USD\",\"$4.50\",\"With comma, and \"\"quotes\"\"\""))
        assertTrue(csv.contains("\"2026-11-16\",\"INCOME\",\"ប្រាក់ខែ\",\"Salary\",\"2000000\",\"KHR\",\"2,000,000 ៛\",\"Monthly salary\""))
    }

    @Test
    fun `editing and deleting future recurring rules updates schedule while preserving past history`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val billsCat = database.categoryDao().getByLocalizationKey("cat_bills")!!
        val day1 = DateUtils.startOfDayMillis(1_700_000_000_000L)
        val futureDue = day1 + 30L * 24L * 60L * 60L * 1000L

        val ruleId = moneyRepo.saveRecurringRule(
            RecurringTransactionEntity(
                title = "Internet Plan",
                amountMinor = 25_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.EXPENSE.name,
                categoryId = billsCat.id,
                frequency = RecurringFrequency.MONTHLY.name,
                intervalDays = 1,
                nextDueDateMillis = day1,
                note = "Fiber 50Mbps",
                recurrencePattern = "MONTHLY:DOM_14"
            )
        )

        // Generate the first occurrence
        assertEquals(1, moneyRepo.processDueRecurringTransactions(day1))
        assertEquals(1, database.transactionDao().getAll().size)

        // Edit the future recurrence rule (update title, amount, category, frequency, and next due date)
        val existing = moneyRepo.getRecurringRuleById(ruleId)!!
        val newPattern = DateUtils.buildRecurrencePattern(RecurringFrequency.WEEKLY, 1, futureDue)
        moneyRepo.saveRecurringRule(
            existing.copy(
                title = "Updated Internet & TV",
                amountMinor = 32_00L,
                categoryId = foodCat.id,
                frequency = RecurringFrequency.WEEKLY.name,
                nextDueDateMillis = futureDue,
                note = "Bundle upgrade",
                recurrencePattern = newPattern.pattern,
                dayOfWeek = newPattern.dayOfWeek,
                dayOfMonth = newPattern.dayOfMonth
            )
        )

        val edited = moneyRepo.getRecurringRuleById(ruleId)!!
        assertEquals("Updated Internet & TV", edited.title)
        assertEquals(32_00L, edited.amountMinor)
        assertEquals(RecurringFrequency.WEEKLY.name, edited.frequency)
        assertEquals("Bundle upgrade", edited.note)
        assertEquals(futureDue, edited.nextDueDateMillis)

        // Deleting the future recurrence rule removes it from scheduled rules without deleting past history
        moneyRepo.deleteRecurringRule(ruleId)
        assertEquals(null, moneyRepo.getRecurringRuleById(ruleId))
        assertEquals(1, database.transactionDao().getAll().size)
    }

    @Test
    fun `savings goals persist, compute progress fraction accurately, and clamp withdrawals at zero`() = runTest {
        val goalId = moneyRepo.saveSavingsGoal(
            com.example.data.entity.SavingsGoalEntity(
                name = "Laptop Upgrade",
                targetAmountMinor = 1000_00L,
                currentAmountMinor = 250_00L,
                currencyCode = CurrencyCode.USD.name,
                iconKey = "freelance",
                note = "Work machine"
            )
        )

        val initialUi = com.example.viewmodel.SavingsGoalItemUi.fromEntity(
            moneyRepo.getSavingsGoalById(goalId)!!
        )
        assertEquals(0.25f, initialUi.progressFraction, 0.001f)
        assertEquals(25, initialUi.percentage)
        assertEquals(750_00L, initialUi.remainingMinor)
        assertEquals(false, initialUi.isCompleted)

        // Contribute another $800 -> reaches $1,050 (capped progressFraction at 1.0f, marked completed)
        val afterAdd = moneyRepo.contributeToSavingsGoal(goalId, 800_00L)!!
        val completedUi = com.example.viewmodel.SavingsGoalItemUi.fromEntity(afterAdd)
        assertEquals(1050_00L, afterAdd.currentAmountMinor)
        assertEquals(1.0f, completedUi.progressFraction, 0.001f)
        assertEquals(105, completedUi.percentage)
        assertEquals(0L, completedUi.remainingMinor)
        assertEquals(true, completedUi.isCompleted)

        // Withdraw beyond saved amount -> clamped safely to 0L
        val afterWithdraw = moneyRepo.contributeToSavingsGoal(goalId, -2000_00L)!!
        assertEquals(0L, afterWithdraw.currentAmountMinor)

        moneyRepo.deleteSavingsGoal(goalId)
        assertEquals(null, moneyRepo.getSavingsGoalById(goalId))
    }

    @Test
    fun `json backup and restore preserves savings goals across replace and merge modes`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        moneyRepo.saveSavingsGoal(
            com.example.data.entity.SavingsGoalEntity(
                name = "Khmer New Year Trip",
                targetAmountMinor = 2_000_000L,
                currentAmountMinor = 500_000L,
                currencyCode = CurrencyCode.KHR.name,
                iconKey = "travel",
                note = "Siem Reap"
            )
        )

        val exportedJson = backupRepo.exportJsonBackupToString()
        val preview = backupRepo.parseBackupJson(exportedJson).getOrThrow()
        assertEquals(1, preview.savingsGoalCount)

        // Clear and restore via REPLACE_ALL
        database.savingsGoalDao().deleteAll()
        assertEquals(0, database.savingsGoalDao().getAll().size)

        val summary = backupRepo.restoreBackup(preview.payload, RestoreConflictMode.REPLACE_ALL).getOrThrow()
        assertEquals(1, summary.savingsGoalsRestored)
        val restored = database.savingsGoalDao().getAll()
        assertEquals(1, restored.size)
        assertEquals("Khmer New Year Trip", restored.first().name)
        assertEquals(500_000L, restored.first().currentAmountMinor)
        assertEquals(CurrencyCode.KHR.name, restored.first().currencyCode)
    }

    @Test
    fun `migration 3 to 4 creates savings_goals table cleanly`() {
        val dbFile = context.getDatabasePath("migration_3_4_test.db")
        dbFile.delete()
        try {
            val openHelper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbFile.absolutePath)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(3) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, localizationKey TEXT, type TEXT NOT NULL, iconKey TEXT NOT NULL, colorHex INTEGER NOT NULL, isDefault INTEGER NOT NULL, sortOrder INTEGER NOT NULL)"
                            )
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqliteDb = openHelper.writableDatabase
            MyMoneyDatabase.MIGRATION_3_4.migrate(sqliteDb)

            sqliteDb.execSQL(
                "INSERT INTO savings_goals (name, targetAmountMinor, currentAmountMinor, currencyCode, targetDateMillis, iconKey, colorHex, note, createdAtMillis) VALUES ('Emergency Fund', 50000, 10000, 'USD', NULL, 'savings', 15066597, '', 1700000000000)"
            )
            sqliteDb.query("SELECT name, targetAmountMinor, currentAmountMinor FROM savings_goals").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Emergency Fund", cursor.getString(0))
                assertEquals(50000L, cursor.getLong(1))
                assertEquals(10000L, cursor.getLong(2))
            }
            openHelper.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `budgetViewModel saveBudget deduplicates matching scope and preserves lastAlertLevelSent`() = kotlinx.coroutines.runBlocking {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val prefsStore = com.example.data.local.PreferencesDataStore(context)
        val app = context.applicationContext as Application
        val budgetVm = com.example.viewmodel.BudgetViewModel(app, moneyRepo, prefsStore)

        val monthKey = DateUtils.currentMonthKey()
        moneyRepo.saveBudget(
            BudgetEntity(
                categoryId = foodCat.id,
                limitMinor = 100_00L,
                currencyCode = CurrencyCode.USD.name,
                monthKey = monthKey,
                alertThresholdPercent = 80,
                lastAlertLevelSent = BudgetAlertLevel.APPROACHING.name
            )
        )

        // Saving again with id = 0 for the exact same (monthKey, categoryId, currency) should update in-place
        budgetVm.saveBudget(
            id = 0L,
            categoryId = foodCat.id,
            limitMinor = 150_00L,
            currency = CurrencyCode.USD,
            thresholdPercent = 85
        )

        val deadline = System.currentTimeMillis() + 5000L
        while (database.budgetDao().getByMonth(monthKey).firstOrNull()?.limitMinor != 150_00L &&
            System.currentTimeMillis() < deadline
        ) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(20)
        }

        val allBudgets = database.budgetDao().getByMonth(monthKey)
        assertEquals(1, allBudgets.size)
        assertEquals(150_00L, allBudgets.first().limitMinor)
        assertEquals(85, allBudgets.first().alertThresholdPercent)
        assertEquals(BudgetAlertLevel.APPROACHING.name, allBudgets.first().lastAlertLevelSent)
    }

    @Test
    fun `restoreBackup keeps category budget non-null when payload categories list is empty and skips invalid limits`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val payload = BackupPayload(
            exportedAtMillis = 1_700_000_000_000L,
            categories = emptyList(),
            transactions = emptyList(),
            budgets = listOf(
                com.example.domain.model.BackupBudgetDto(
                    id = 10L,
                    categoryId = 9999L,
                    limitMinor = 75_00L,
                    currencyCode = CurrencyCode.USD.name,
                    monthKey = "2026-11"
                ),
                com.example.domain.model.BackupBudgetDto(
                    id = 11L,
                    categoryId = null,
                    limitMinor = 0L,
                    currencyCode = CurrencyCode.USD.name,
                    monthKey = "2026-11"
                )
            ),
            recurringRules = emptyList()
        )

        val summary = backupRepo.restoreBackup(payload, RestoreConflictMode.MERGE_SKIP_DUPLICATES).getOrThrow()
        assertEquals(1, summary.budgetsRestored)
        val restoredBudget = database.budgetDao().getAll().single()
        assertTrue(restoredBudget.categoryId != null && restoredBudget.categoryId!! > 0L)
        assertEquals(75_00L, restoredBudget.limitMinor)
    }

    @Test
    fun `exportCsvReportToString uses localized Khmer category names when AppLanguage KM is specified`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val salaryCat = database.categoryDao().getByLocalizationKey("cat_salary")!!
        val now = 1_700_000_000_000L

        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "កាហ្វេ",
                amountMinor = 6000L,
                currencyCode = CurrencyCode.KHR.name,
                type = TransactionType.EXPENSE.name,
                categoryId = foodCat.id,
                timestampMillis = now
            )
        )
        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Salary",
                amountMinor = 500_00L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.INCOME.name,
                categoryId = salaryCat.id,
                timestampMillis = now
            )
        )

        val kmCsv = backupRepo.exportCsvReportToString(com.example.domain.model.AppLanguage.KM)
        assertTrue(kmCsv.contains("\"អាហារ\""))
        assertTrue(kmCsv.contains("\"ប្រាក់ខែ\""))
    }

    @Test
    fun `formatted string resources work without format errors in both English and Khmer`() {
        val enCtx = com.example.utils.LocaleHelper.createLocalizedContext(
            context,
            com.example.domain.model.AppLanguage.EN
        )
        val kmCtx = com.example.utils.LocaleHelper.createLocalizedContext(
            context,
            com.example.domain.model.AppLanguage.KM
        )

        listOf(enCtx, kmCtx).forEach { ctx ->
            assertTrue(ctx.getString(R.string.budgets_notif_approaching_title, "Food").isNotBlank())
            assertTrue(ctx.getString(R.string.budgets_notif_reached_100_title, "Food").isNotBlank())
            assertTrue(ctx.getString(R.string.budgets_notif_exceeded_title, "Food").isNotBlank())
            assertTrue(ctx.getString(R.string.budgets_notif_body, "$80", "$100", 80).isNotBlank())
            assertTrue(ctx.getString(R.string.budgets_spent_of, "$80", "$100").isNotBlank())
            assertTrue(ctx.getString(R.string.recurring_summary_scheduled, 4, 3, 1).isNotBlank())
            assertTrue(ctx.getString(R.string.savings_goals_summary_counts, 2, 1).isNotBlank())
            assertTrue(ctx.getString(R.string.restore_conflict_summary, 10, 5, 2, 1).isNotBlank())
            assertTrue(ctx.getString(R.string.restore_success_msg, 10, 5, 2, 1).isNotBlank())
            assertTrue(ctx.getString(R.string.savings_goals_progress_of, "$10", "$50").isNotBlank())
            assertTrue(ctx.getString(R.string.recurring_error_missing_title).isNotBlank())
            assertTrue(ctx.getString(R.string.tx_not_found_error).isNotBlank())
        }
    }

    @Test
    fun `exportCsvReportToString neutralizes spreadsheet formula injection characters`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()
        val foodCat = database.categoryDao().getByLocalizationKey("cat_food")!!
        val now = 1_700_000_000_000L

        listOf("=CMD|'/C calc'!A0", "+SUM(1,2)", "-10+20", "@HYPERLINK(\"http://x\")", " =1+1").forEachIndexed { idx, payload ->
            moneyRepo.saveTransaction(
                TransactionEntity(
                    title = payload,
                    amountMinor = 450L,
                    currencyCode = CurrencyCode.USD.name,
                    type = TransactionType.EXPENSE.name,
                    categoryId = foodCat.id,
                    timestampMillis = now + idx,
                    note = "\t=2+2"
                )
            )
        }

        val csv = backupRepo.exportCsvReportToString(com.example.domain.model.AppLanguage.EN)
        assertTrue(csv.contains("\"'=CMD|'/C calc'!A0\""))
        assertTrue(csv.contains("\"'+SUM(1,2)\""))
        assertTrue(csv.contains("\"'-10+20\""))
        assertTrue(csv.contains("\"'@HYPERLINK(\"\"http://x\"\")\""))
        assertTrue(csv.contains("\"' =1+1\""))
        assertTrue(csv.contains("\"'\t=2+2\""))
        // Legitimate formatted amounts remain untouched
        assertTrue(csv.contains("\"$4.50\""))
    }

    @Test
    fun `parseBackupJson and restoreBackup validate headers size and untrusted records`() = runTest {
        moneyRepo.ensureDefaultCategoriesSeeded()

        val badHeaderJson = """{"appName":"WRONG_APP","formatVersion":1,"exportedAtMillis":1000}"""
        assertTrue(backupRepo.parseBackupJson(badHeaderJson).isFailure)

        val oversizedPayload = "x".repeat((BackupRepository.MAX_BACKUP_BYTES + 10L).toInt())
        assertTrue(backupRepo.parseBackupJson(oversizedPayload).isFailure)

        val untrustedPayload = BackupPayload(
            exportedAtMillis = 1_700_000_000_000L,
            categories = listOf(
                com.example.domain.model.BackupCategoryDto(
                    id = 1L,
                    name = "   ",
                    type = "INVALID_TYPE",
                    iconKey = "other",
                    colorHex = 0xFFE5E5E5,
                    isDefault = false,
                    sortOrder = 0
                )
            ),
            transactions = listOf(
                BackupTransactionDto(
                    id = 1L,
                    title = "Bad Negative",
                    amountMinor = -500L,
                    currencyCode = CurrencyCode.USD.name,
                    type = TransactionType.EXPENSE.name,
                    categoryId = 1L,
                    timestampMillis = 1000L
                ),
                BackupTransactionDto(
                    id = 2L,
                    title = "Valid Tx",
                    amountMinor = 1200L,
                    currencyCode = CurrencyCode.USD.name,
                    type = TransactionType.EXPENSE.name,
                    categoryId = 1L,
                    timestampMillis = 2000L
                )
            ),
            budgets = listOf(
                com.example.domain.model.BackupBudgetDto(
                    id = 1L,
                    categoryId = null,
                    limitMinor = 5000L,
                    currencyCode = CurrencyCode.USD.name,
                    monthKey = "bad-month",
                    alertThresholdPercent = 999
                ),
                com.example.domain.model.BackupBudgetDto(
                    id = 2L,
                    categoryId = null,
                    limitMinor = 5000L,
                    currencyCode = CurrencyCode.USD.name,
                    monthKey = "2026-11",
                    alertThresholdPercent = 10,
                    lastAlertLevelSent = "BAD_LEVEL"
                )
            ),
            recurringRules = listOf(
                com.example.domain.model.BackupRecurringDto(
                    id = 1L,
                    title = "Valid Rule",
                    amountMinor = 1000L,
                    currencyCode = CurrencyCode.USD.name,
                    type = TransactionType.EXPENSE.name,
                    categoryId = 1L,
                    frequency = RecurringFrequency.CUSTOM_DAYS.name,
                    intervalDays = 0,
                    nextDueDateMillis = 3000L,
                    createdAtMillis = 1000L
                )
            )
        )

        val summary = backupRepo.restoreBackup(untrustedPayload, RestoreConflictMode.MERGE_SKIP_DUPLICATES).getOrThrow()
        assertEquals(0, summary.categoriesRestored)
        assertEquals(1, summary.transactionsRestored)
        assertEquals(1, summary.budgetsRestored)
        assertEquals(1, summary.recurringRestored)

        val restoredBudget = database.budgetDao().getAll().single()
        assertEquals(50, restoredBudget.alertThresholdPercent)
        assertEquals(BudgetAlertLevel.NONE.name, restoredBudget.lastAlertLevelSent)
        val restoredRule = database.recurringTransactionDao().getAll().single()
        assertEquals(1, restoredRule.intervalDays)
    }

    @Test
    fun `concurrent category seeding is idempotent and savings contribution saturates safely`() = runTest {
        val jobs = (1..4).map {
            launch { moneyRepo.ensureDefaultCategoriesSeeded() }
        }
        jobs.forEach { it.join() }
        assertEquals(15, database.categoryDao().count())

        val goalId = moneyRepo.saveSavingsGoal(
            com.example.data.entity.SavingsGoalEntity(
                name = "House",
                targetAmountMinor = Long.MAX_VALUE,
                currentAmountMinor = Long.MAX_VALUE - 50L,
                currencyCode = CurrencyCode.USD.name,
                iconKey = "savings",
                colorHex = 0xFFE5E5E5
            )
        )
        val updated = moneyRepo.contributeToSavingsGoal(goalId, 500L)!!
        assertEquals(Long.MAX_VALUE, updated.currentAmountMinor)
    }
}
