package com.ArFinance.go.data.database

import androidx.room.TypeConverter
import com.ArFinance.go.models.CategoryType
import com.ArFinance.go.models.DebtStatus
import com.ArFinance.go.models.DebtType
import com.ArFinance.go.models.SavingsHistoryType
import com.ArFinance.go.models.ThemeMode
import com.ArFinance.go.models.TransactionType
import com.ArFinance.go.models.WalletType

class ArFinanceConverters {
    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        runCatching { TransactionType.valueOf(value) }.getOrDefault(TransactionType.EXPENSE)

    @TypeConverter
    fun fromCategoryType(value: CategoryType): String = value.name

    @TypeConverter
    fun toCategoryType(value: String): CategoryType =
        runCatching { CategoryType.valueOf(value) }.getOrDefault(CategoryType.EXPENSE)

    @TypeConverter
    fun fromWalletType(value: WalletType): String = value.name

    @TypeConverter
    fun toWalletType(value: String): WalletType =
        runCatching { WalletType.valueOf(value) }.getOrDefault(WalletType.CASH)

    @TypeConverter
    fun fromSavingsHistoryType(value: SavingsHistoryType): String = value.name

    @TypeConverter
    fun toSavingsHistoryType(value: String): SavingsHistoryType =
        runCatching { SavingsHistoryType.valueOf(value) }.getOrDefault(SavingsHistoryType.DEPOSIT)

    @TypeConverter
    fun fromDebtType(value: DebtType): String = value.name

    @TypeConverter
    fun toDebtType(value: String): DebtType =
        runCatching { DebtType.valueOf(value) }.getOrDefault(DebtType.DEBT)

    @TypeConverter
    fun fromDebtStatus(value: DebtStatus): String = value.name

    @TypeConverter
    fun toDebtStatus(value: String): DebtStatus =
        runCatching { DebtStatus.valueOf(value) }.getOrDefault(DebtStatus.UNPAID)

    @TypeConverter
    fun fromThemeMode(value: ThemeMode): String = value.name

    @TypeConverter
    fun toThemeMode(value: String): ThemeMode =
        runCatching { ThemeMode.valueOf(value) }.getOrDefault(ThemeMode.DARK)
}
