package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.BudgetDao
import com.example.data.dao.CategoryDao
import com.example.data.dao.RecurringTransactionDao
import com.example.data.dao.SavingsGoalDao
import com.example.data.dao.TransactionDao
import com.example.data.dao.WalletDao
import com.example.data.dao.WalletTransferDao
import com.example.data.entity.BudgetEntity
import com.example.data.entity.CategoryEntity
import com.example.data.entity.RecurringTransactionEntity
import com.example.data.entity.SavingsGoalEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.WalletEntity
import com.example.data.entity.WalletTransferEntity
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType

@Database(
    entities = [
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        RecurringTransactionEntity::class,
        SavingsGoalEntity::class,
        WalletEntity::class,
        WalletTransferEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class MyMoneyDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun walletDao(): WalletDao
    abstract fun walletTransferDao(): WalletTransferDao

    companion object {
        const val DATABASE_NAME = "my_money.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE budgets ADD COLUMN alertThresholdPercent INTEGER NOT NULL DEFAULT 80"
                )
                db.execSQL(
                    "ALTER TABLE budgets ADD COLUMN lastAlertLevelSent TEXT NOT NULL DEFAULT 'NONE'"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_transactions_recurringExecutionKey ON transactions(recurringExecutionKey)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE recurring_transactions ADD COLUMN recurrencePattern TEXT NOT NULL DEFAULT 'MONTHLY'"
                )
                db.execSQL(
                    "ALTER TABLE recurring_transactions ADD COLUMN dayOfWeek INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE recurring_transactions ADD COLUMN dayOfMonth INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE recurring_transactions ADD COLUMN endDateMillis INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE recurring_transactions ADD COLUMN lastGeneratedAtMillis INTEGER"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `savings_goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `targetAmountMinor` INTEGER NOT NULL,
                        `currentAmountMinor` INTEGER NOT NULL,
                        `currencyCode` TEXT NOT NULL,
                        `targetDateMillis` INTEGER,
                        `iconKey` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wallets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `localizationKey` TEXT,
                        `type` TEXT NOT NULL,
                        `currencyCode` TEXT NOT NULL,
                        `initialBalanceMinor` INTEGER NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wallet_transfers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `fromWalletId` INTEGER NOT NULL,
                        `toWalletId` INTEGER NOT NULL,
                        `sourceAmountMinor` INTEGER NOT NULL,
                        `sourceCurrencyCode` TEXT NOT NULL,
                        `targetAmountMinor` INTEGER NOT NULL,
                        `targetCurrencyCode` TEXT NOT NULL,
                        `exchangeRateUsed` REAL,
                        `note` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        FOREIGN KEY(`fromWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`toWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wallet_transfers_fromWalletId` ON `wallet_transfers` (`fromWalletId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wallet_transfers_toWalletId` ON `wallet_transfers` (`toWalletId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wallet_transfers_timestampMillis` ON `wallet_transfers` (`timestampMillis`)")

                db.execSQL("ALTER TABLE transactions ADD COLUMN walletId INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_walletId` ON `transactions` (`walletId`)")

                val now = System.currentTimeMillis()
                defaultWallets(now).forEach { w ->
                    db.execSQL(
                        """
                        INSERT INTO wallets (name, localizationKey, type, currencyCode, initialBalanceMinor, iconKey, colorHex, isDefault, sortOrder, createdAtMillis)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                        arrayOf<Any?>(
                            w.name,
                            w.localizationKey,
                            w.type,
                            w.currencyCode,
                            w.initialBalanceMinor,
                            w.iconKey,
                            w.colorHex,
                            if (w.isDefault) 1 else 0,
                            w.sortOrder,
                            w.createdAtMillis
                        )
                    )
                }

                db.execSQL(
                    """
                    UPDATE transactions
                    SET walletId = (SELECT id FROM wallets WHERE localizationKey = 'wallet_cash_usd' LIMIT 1)
                    WHERE walletId IS NULL AND currencyCode = 'USD'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE transactions
                    SET walletId = (SELECT id FROM wallets WHERE localizationKey = 'wallet_cash_khr' LIMIT 1)
                    WHERE walletId IS NULL AND currencyCode = 'KHR'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE transactions
                    SET walletId = (SELECT id FROM wallets ORDER BY sortOrder ASC LIMIT 1)
                    WHERE walletId IS NULL
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: MyMoneyDatabase? = null

        fun getInstance(context: Context): MyMoneyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): MyMoneyDatabase {
            return Room.databaseBuilder(
                context,
                MyMoneyDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        defaultCategories().forEach { cat ->
                            db.execSQL(
                                """
                                INSERT INTO categories (name, localizationKey, type, iconKey, colorHex, isDefault, sortOrder)
                                VALUES (?, ?, ?, ?, ?, ?, ?)
                                """.trimIndent(),
                                arrayOf<Any?>(
                                    cat.name,
                                    cat.localizationKey,
                                    cat.type,
                                    cat.iconKey,
                                    cat.colorHex,
                                    if (cat.isDefault) 1 else 0,
                                    cat.sortOrder
                                )
                            )
                        }
                        defaultWallets().forEach { w ->
                            db.execSQL(
                                """
                                INSERT INTO wallets (name, localizationKey, type, currencyCode, initialBalanceMinor, iconKey, colorHex, isDefault, sortOrder, createdAtMillis)
                                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                                """.trimIndent(),
                                arrayOf<Any?>(
                                    w.name,
                                    w.localizationKey,
                                    w.type,
                                    w.currencyCode,
                                    w.initialBalanceMinor,
                                    w.iconKey,
                                    w.colorHex,
                                    if (w.isDefault) 1 else 0,
                                    w.sortOrder,
                                    w.createdAtMillis
                                )
                            )
                        }
                    }
                })
                .build()
        }

        fun defaultWallets(nowMillis: Long = System.currentTimeMillis()): List<WalletEntity> = listOf(
            WalletEntity(
                name = "Cash USD",
                localizationKey = "wallet_cash_usd",
                type = "CASH",
                currencyCode = CurrencyCode.USD.name,
                initialBalanceMinor = 0L,
                iconKey = "cash",
                colorHex = 0xFFE5E5E5,
                isDefault = true,
                sortOrder = 1,
                createdAtMillis = nowMillis
            ),
            WalletEntity(
                name = "Cash KHR",
                localizationKey = "wallet_cash_khr",
                type = "CASH",
                currencyCode = CurrencyCode.KHR.name,
                initialBalanceMinor = 0L,
                iconKey = "cash",
                colorHex = 0xFFC4C4C4,
                isDefault = true,
                sortOrder = 2,
                createdAtMillis = nowMillis
            ),
            WalletEntity(
                name = "Bank",
                localizationKey = "wallet_bank",
                type = "BANK",
                currencyCode = CurrencyCode.USD.name,
                initialBalanceMinor = 0L,
                iconKey = "bank",
                colorHex = 0xFFA3A3A3,
                isDefault = false,
                sortOrder = 3,
                createdAtMillis = nowMillis
            ),
            WalletEntity(
                name = "Mobile Wallet",
                localizationKey = "wallet_mobile",
                type = "MOBILE",
                currencyCode = CurrencyCode.KHR.name,
                initialBalanceMinor = 0L,
                iconKey = "mobile",
                colorHex = 0xFF858585,
                isDefault = false,
                sortOrder = 4,
                createdAtMillis = nowMillis
            )
        )

        fun defaultCategories(): List<CategoryEntity> = listOf(
            // Expense defaults (9)
            CategoryEntity(name = "Food", localizationKey = "cat_food", type = TransactionType.EXPENSE.name, iconKey = "food", colorHex = 0xFFE5E5E5, isDefault = true, sortOrder = 1),
            CategoryEntity(name = "Shopping", localizationKey = "cat_shopping", type = TransactionType.EXPENSE.name, iconKey = "shopping", colorHex = 0xFFC4C4C4, isDefault = true, sortOrder = 2),
            CategoryEntity(name = "Transportation", localizationKey = "cat_transportation", type = TransactionType.EXPENSE.name, iconKey = "transport", colorHex = 0xFFA3A3A3, isDefault = true, sortOrder = 3),
            CategoryEntity(name = "Entertainment", localizationKey = "cat_entertainment", type = TransactionType.EXPENSE.name, iconKey = "entertainment", colorHex = 0xFF858585, isDefault = true, sortOrder = 4),
            CategoryEntity(name = "Education", localizationKey = "cat_education", type = TransactionType.EXPENSE.name, iconKey = "education", colorHex = 0xFF696969, isDefault = true, sortOrder = 5),
            CategoryEntity(name = "Bills", localizationKey = "cat_bills", type = TransactionType.EXPENSE.name, iconKey = "bills", colorHex = 0xFFD6D6D6, isDefault = true, sortOrder = 6),
            CategoryEntity(name = "Health", localizationKey = "cat_health", type = TransactionType.EXPENSE.name, iconKey = "health", colorHex = 0xFFB0B0B0, isDefault = true, sortOrder = 7),
            CategoryEntity(name = "Travel", localizationKey = "cat_travel", type = TransactionType.EXPENSE.name, iconKey = "travel", colorHex = 0xFF787878, isDefault = true, sortOrder = 8),
            CategoryEntity(name = "Other", localizationKey = "cat_other_expense", type = TransactionType.EXPENSE.name, iconKey = "other", colorHex = 0xFF575757, isDefault = true, sortOrder = 9),
            // Income defaults (6)
            CategoryEntity(name = "Salary", localizationKey = "cat_salary", type = TransactionType.INCOME.name, iconKey = "salary", colorHex = 0xFFE5E5E5, isDefault = true, sortOrder = 10),
            CategoryEntity(name = "Business", localizationKey = "cat_business", type = TransactionType.INCOME.name, iconKey = "business", colorHex = 0xFFC4C4C4, isDefault = true, sortOrder = 11),
            CategoryEntity(name = "Freelance", localizationKey = "cat_freelance", type = TransactionType.INCOME.name, iconKey = "freelance", colorHex = 0xFFA3A3A3, isDefault = true, sortOrder = 12),
            CategoryEntity(name = "Allowance", localizationKey = "cat_allowance", type = TransactionType.INCOME.name, iconKey = "allowance", colorHex = 0xFF858585, isDefault = true, sortOrder = 13),
            CategoryEntity(name = "Gift", localizationKey = "cat_gift", type = TransactionType.INCOME.name, iconKey = "gift", colorHex = 0xFFD6D6D6, isDefault = true, sortOrder = 14),
            CategoryEntity(name = "Other", localizationKey = "cat_other_income", type = TransactionType.INCOME.name, iconKey = "other", colorHex = 0xFF787878, isDefault = true, sortOrder = 15)
        )
    }
}
