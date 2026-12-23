package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.MyMoneyDatabase
import com.example.data.entity.CategoryEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.WalletEntity
import com.example.data.entity.WalletTransferEntity
import com.example.data.repository.BackupRepository
import com.example.data.repository.MoneyRepository
import com.example.domain.model.BackupPayload
import com.example.domain.model.BackupTransferDto
import com.example.domain.model.CurrencyCode
import com.example.domain.model.RestoreConflictMode
import com.example.domain.model.TransactionType
import com.example.viewmodel.WalletsViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WalletsAndMigrationRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: MyMoneyDatabase
    private lateinit var moneyRepo: MoneyRepository
    private lateinit var backupRepo: BackupRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        moneyRepo = MoneyRepository(context, db)
        backupRepo = BackupRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `migration 4 to 5 seeds starter wallets and links existing transactions to default Cash wallets`() {
        val dbFile = context.getDatabasePath("migration_4_5_test.db")
        dbFile.delete()
        try {
            val openHelper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbFile.absolutePath)
                    .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE `transactions` (
                                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                    `title` TEXT NOT NULL,
                                    `amountMinor` INTEGER NOT NULL,
                                    `currencyCode` TEXT NOT NULL,
                                    `type` TEXT NOT NULL,
                                    `categoryId` INTEGER NOT NULL,
                                    `timestampMillis` INTEGER NOT NULL,
                                    `note` TEXT NOT NULL,
                                    `recurringRuleId` INTEGER,
                                    `recurringExecutionKey` TEXT
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                INSERT INTO transactions (title, amountMinor, currencyCode, type, categoryId, timestampMillis, note)
                                VALUES ('Coffee', 350, 'USD', 'EXPENSE', 1, 1700000000000, ''),
                                       ('Noodles', 12000, 'KHR', 'EXPENSE', 1, 1700000001000, '')
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqliteDb = openHelper.writableDatabase
            MyMoneyDatabase.MIGRATION_4_5.migrate(sqliteDb)

            val wallets = mutableMapOf<String, Long>()
            sqliteDb.query("SELECT id, localizationKey FROM wallets ORDER BY sortOrder ASC").use { c ->
                while (c.moveToNext()) {
                    wallets[c.getString(1)] = c.getLong(0)
                }
            }
            assertEquals(4, wallets.size)
            assertNotNull(wallets["wallet_cash_usd"])
            assertNotNull(wallets["wallet_cash_khr"])
            assertNotNull(wallets["wallet_bank"])
            assertNotNull(wallets["wallet_mobile"])

            val txWalletMap = mutableMapOf<String, Long>()
            sqliteDb.query("SELECT title, walletId FROM transactions").use { c ->
                while (c.moveToNext()) {
                    txWalletMap[c.getString(0)] = c.getLong(1)
                }
            }
            assertEquals(wallets["wallet_cash_usd"], txWalletMap["Coffee"])
            assertEquals(wallets["wallet_cash_khr"], txWalletMap["Noodles"])
            openHelper.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `wallet CRUD safe deletion reassignment and last wallet guard work correctly`() = runBlocking {
        moneyRepo.ensureDefaultCategoriesSeeded()
        moneyRepo.ensureDefaultWalletsSeeded()
        val catId = db.categoryDao().getAll().first().id
        val cashUsd = db.walletDao().getByLocalizationKey("wallet_cash_usd")!!
        val bank = db.walletDao().getByLocalizationKey("wallet_bank")!!
        val mobile = db.walletDao().getByLocalizationKey("wallet_mobile")!!

        val customId = moneyRepo.saveWallet(
            WalletEntity(
                name = "Savings Card",
                type = "CARD",
                currencyCode = CurrencyCode.USD.name,
                initialBalanceMinor = 10_000L
            )
        )
        val customWallet = moneyRepo.getWalletById(customId)!!

        val txId = moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Bonus",
                amountMinor = 5_000L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.INCOME.name,
                categoryId = catId,
                timestampMillis = 1700000000000L,
                walletId = customId
            )
        )

        val transferId = moneyRepo.createWalletTransfer(
            fromWalletId = customId,
            toWalletId = bank.id,
            sourceAmountMinor = 2_000L,
            targetAmountMinor = 2_000L
        )
        assertNotNull(transferId)

        // Same-wallet transfer must be rejected
        assertNull(
            moneyRepo.createWalletTransfer(
                fromWalletId = bank.id,
                toWalletId = bank.id,
                sourceAmountMinor = 1_000L,
                targetAmountMinor = 1_000L
            )
        )

        // Delete custom wallet -> records reassigned to Cash USD
        assertTrue(moneyRepo.deleteWalletSafely(customWallet))
        assertNull(moneyRepo.getWalletById(customId))
        assertEquals(cashUsd.id, db.transactionDao().getById(txId)?.walletId)
        assertEquals(cashUsd.id, db.walletTransferDao().getById(transferId!!)?.fromWalletId)

        // Delete down to 1 wallet, then last wallet must be blocked
        assertTrue(moneyRepo.deleteWalletSafely(bank))
        assertTrue(moneyRepo.deleteWalletSafely(mobile))
        val cashKhr = db.walletDao().getByLocalizationKey("wallet_cash_khr")!!
        assertTrue(moneyRepo.deleteWalletSafely(cashKhr))
        assertFalse(moneyRepo.deleteWalletSafely(cashUsd))
        assertEquals(1, db.walletDao().count())
    }

    @Test
    fun `computeWalletSummaries calculates balances across transactions legacy nulls and cross-currency transfers`() {
        val cashUsd = WalletEntity(id = 1L, name = "Cash USD", localizationKey = "wallet_cash_usd", currencyCode = "USD", initialBalanceMinor = 10_000L, isDefault = true)
        val cashKhr = WalletEntity(id = 2L, name = "Cash KHR", localizationKey = "wallet_cash_khr", currencyCode = "KHR", initialBalanceMinor = 50_000L, isDefault = true)
        val txs = listOf(
            // Linked USD expense (-$15.00)
            TransactionEntity(id = 1L, title = "Lunch", amountMinor = 1_500L, currencyCode = "USD", type = "EXPENSE", categoryId = 1L, timestampMillis = 1L, walletId = 1L),
            // Legacy null walletId KHR income (+20,000 KHR -> Cash KHR)
            TransactionEntity(id = 2L, title = "Sale", amountMinor = 20_000L, currencyCode = "KHR", type = "INCOME", categoryId = 1L, timestampMillis = 2L, walletId = null)
        )
        val transfers = listOf(
            // Manual override cross-currency transfer: $20.00 -> 81,000 KHR
            WalletTransferEntity(
                id = 1L,
                fromWalletId = 1L,
                toWalletId = 2L,
                sourceAmountMinor = 2_000L,
                sourceCurrencyCode = "USD",
                targetAmountMinor = 81_000L,
                targetCurrencyCode = "KHR",
                exchangeRateUsed = 4050.0,
                timestampMillis = 3L
            )
        )

        val summaries = WalletsViewModel.computeWalletSummaries(
            context = context,
            wallets = listOf(cashUsd, cashKhr),
            transactions = txs,
            transfers = transfers,
            khrPerUsdRate = 4100.0
        )
        val usdSummary = summaries.first { it.entity.id == 1L }
        val khrSummary = summaries.first { it.entity.id == 2L }

        // $100 - $15 - $20 = $65.00
        assertEquals(6_500L, usdSummary.balanceMinor)
        assertEquals(1, usdSummary.transactionCount)
        assertEquals(1, usdSummary.transferCount)

        // 50,000 + 20,000 + 81,000 = 151,000 KHR
        assertEquals(151_000L, khrSummary.balanceMinor)
        assertEquals(1, khrSummary.transactionCount)
        assertEquals(1, khrSummary.transferCount)
    }

    @Test
    fun `backup v3 round-trips wallets transaction wallet links and transfers`() = runBlocking {
        moneyRepo.ensureDefaultCategoriesSeeded()
        moneyRepo.ensureDefaultWalletsSeeded()
        val catId = db.categoryDao().getAll().first().id
        val bank = db.walletDao().getByLocalizationKey("wallet_bank")!!
        val mobile = db.walletDao().getByLocalizationKey("wallet_mobile")!!

        moneyRepo.saveTransaction(
            TransactionEntity(
                title = "Salary",
                amountMinor = 100_000L,
                currencyCode = CurrencyCode.USD.name,
                type = TransactionType.INCOME.name,
                categoryId = catId,
                timestampMillis = 1700000000000L,
                walletId = bank.id
            )
        )
        moneyRepo.createWalletTransfer(
            fromWalletId = bank.id,
            toWalletId = mobile.id,
            sourceAmountMinor = 1_000L,
            targetAmountMinor = 41_000L,
            exchangeRateUsed = 4100.0,
            note = "Top up",
            timestampMillis = 1700000005000L
        )

        val jsonStr = backupRepo.exportJsonBackupToString()
        val preview = backupRepo.parseBackupJson(jsonStr).getOrThrow()
        assertEquals(3, preview.payload.formatVersion)
        assertEquals(4, preview.walletCount)
        assertEquals(1, preview.transferCount)

        val summary = backupRepo.restoreBackup(preview.payload, RestoreConflictMode.REPLACE_ALL).getOrThrow()
        assertEquals(4, summary.walletsRestored)
        assertEquals(1, summary.transactionsRestored)
        assertEquals(1, summary.transfersRestored)

        val restoredBank = db.walletDao().getByLocalizationKey("wallet_bank")!!
        val restoredMobile = db.walletDao().getByLocalizationKey("wallet_mobile")!!
        val restoredTx = db.transactionDao().getAll().first()
        val restoredTransfer = db.walletTransferDao().getAll().first()
        assertEquals(restoredBank.id, restoredTx.walletId)
        assertEquals(restoredBank.id, restoredTransfer.fromWalletId)
        assertEquals(restoredMobile.id, restoredTransfer.toWalletId)
        assertEquals(41_000L, restoredTransfer.targetAmountMinor)

        // Ensure invalid self-transfer is ignored safely on restore
        val badPayload = BackupPayload(
            exportedAtMillis = 1000L,
            walletTransfers = listOf(
                BackupTransferDto(
                    id = 99L,
                    fromWalletId = restoredBank.id,
                    toWalletId = restoredBank.id,
                    sourceAmountMinor = 500L,
                    sourceCurrencyCode = "USD",
                    targetAmountMinor = 500L,
                    targetCurrencyCode = "USD",
                    timestampMillis = 2000L
                )
            )
        )
        val badSummary = backupRepo.restoreBackup(badPayload, RestoreConflictMode.MERGE_SKIP_DUPLICATES).getOrThrow()
        assertEquals(0, badSummary.transfersRestored)
    }
}
