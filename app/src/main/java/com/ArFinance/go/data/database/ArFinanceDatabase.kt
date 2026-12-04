package com.ArFinance.go.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ArFinance.go.data.database.dao.AppSettingsDao
import com.ArFinance.go.data.database.dao.BudgetDao
import com.ArFinance.go.data.database.dao.CategoryDao
import com.ArFinance.go.data.database.dao.DebtDao
import com.ArFinance.go.data.database.dao.NotificationHistoryDao
import com.ArFinance.go.data.database.dao.SavingsDao
import com.ArFinance.go.data.database.dao.TransactionDao
import com.ArFinance.go.data.database.dao.WalletDao
import com.ArFinance.go.data.database.entity.AppSettingsEntity
import com.ArFinance.go.data.database.entity.BudgetEntity
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.database.entity.DebtEntity
import com.ArFinance.go.data.database.entity.DebtPaymentEntity
import com.ArFinance.go.data.database.entity.NotificationHistoryEntity
import com.ArFinance.go.data.database.entity.SavingsGoalEntity
import com.ArFinance.go.data.database.entity.SavingsHistoryEntity
import com.ArFinance.go.data.database.entity.TransactionEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.models.CategoryType
import com.ArFinance.go.models.ThemeMode
import com.ArFinance.go.models.WalletType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        WalletEntity::class,
        SavingsGoalEntity::class,
        SavingsHistoryEntity::class,
        BudgetEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        NotificationHistoryEntity::class,
        AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(ArFinanceConverters::class)
abstract class ArFinanceDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun walletDao(): WalletDao
    abstract fun savingsDao(): SavingsDao
    abstract fun budgetDao(): BudgetDao
    abstract fun debtDao(): DebtDao
    abstract fun notificationHistoryDao(): NotificationHistoryDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        const val DATABASE_NAME = "arfinance_v1.db"

        @Volatile
        private var INSTANCE: ArFinanceDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Reserved safe non-destructive schema migration hook
            }
        }

        fun getInstance(context: Context): ArFinanceDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ArFinanceDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(SeedDatabaseCallback(context.applicationContext))
                    .build()
                INSTANCE = instance
                instance
            }
        }

        fun closeAndClearInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity(name = "Makanan", type = CategoryType.EXPENSE, iconName = "restaurant", colorHex = "#EF4444", isDefault = true),
            CategoryEntity(name = "Transportasi", type = CategoryType.EXPENSE, iconName = "directions_car", colorHex = "#F59E0B", isDefault = true),
            CategoryEntity(name = "Belanja", type = CategoryType.EXPENSE, iconName = "shopping_bag", colorHex = "#3B82F6", isDefault = true),
            CategoryEntity(name = "Kesehatan", type = CategoryType.EXPENSE, iconName = "medical_services", colorHex = "#10B981", isDefault = true),
            CategoryEntity(name = "Pendidikan", type = CategoryType.EXPENSE, iconName = "school", colorHex = "#6366F1", isDefault = true),
            CategoryEntity(name = "Hiburan", type = CategoryType.EXPENSE, iconName = "movie", colorHex = "#8B5CF6", isDefault = true),
            CategoryEntity(name = "Tagihan", type = CategoryType.EXPENSE, iconName = "receipt_long", colorHex = "#EC4899", isDefault = true),
            CategoryEntity(name = "Lainnya", type = CategoryType.EXPENSE, iconName = "category", colorHex = "#64748B", isDefault = true),
            CategoryEntity(name = "Gaji", type = CategoryType.INCOME, iconName = "payments", colorHex = "#0D9488", isDefault = true),
            CategoryEntity(name = "Bisnis", type = CategoryType.INCOME, iconName = "storefront", colorHex = "#10B981", isDefault = true),
            CategoryEntity(name = "Hadiah", type = CategoryType.INCOME, iconName = "card_giftcard", colorHex = "#14B8A6", isDefault = true),
            CategoryEntity(name = "Lainnya", type = CategoryType.INCOME, iconName = "category", colorHex = "#64748B", isDefault = true)
        )

        private class SeedDatabaseCallback(private val context: Context) : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                CoroutineScope(Dispatchers.IO).launch {
                    val database = getInstance(context)
                    seedInitialData(database)
                }
            }
        }

        suspend fun seedInitialData(database: ArFinanceDatabase) {
            if (database.categoryDao().getAll().isEmpty()) {
                database.categoryDao().insertAll(defaultCategories())
            }
            if (database.walletDao().getAll().isEmpty()) {
                database.walletDao().insert(
                    WalletEntity(
                        name = "Dompet Tunai",
                        type = WalletType.CASH,
                        initialBalance = 0L,
                        currentBalance = 0L,
                        colorHex = "#0D9488",
                        isDefault = true
                    )
                )
                database.walletDao().insert(
                    WalletEntity(
                        name = "Rekening Bank",
                        type = WalletType.BANK,
                        initialBalance = 0L,
                        currentBalance = 0L,
                        colorHex = "#3B82F6",
                        isDefault = false
                    )
                )
            }
            if (database.appSettingsDao().getSettings() == null) {
                database.appSettingsDao().upsert(
                    AppSettingsEntity(
                        id = 1,
                        morningReminderEnabled = true,
                        eveningReminderEnabled = true,
                        appLockEnabled = false,
                        themeMode = ThemeMode.DARK,
                        allowedNotificationPackages = ""
                    )
                )
            }
        }
    }
}
