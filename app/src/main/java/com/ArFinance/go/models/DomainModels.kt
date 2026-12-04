package com.ArFinance.go.models

enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER,
    SAVINGS_DEPOSIT,
    SAVINGS_WITHDRAWAL,
    DEBT_PAYMENT,
    RECEIVABLE_COLLECTION
}

enum class CategoryType {
    INCOME,
    EXPENSE
}

enum class WalletType {
    CASH,
    BANK,
    EWALLET
}

enum class SavingsHistoryType {
    DEPOSIT,
    WITHDRAWAL
}

enum class DebtType {
    DEBT,
    RECEIVABLE
}

enum class DebtStatus {
    UNPAID,
    PARTIAL,
    PAID
}

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

enum class DateFilterPreset {
    TODAY,
    THIS_WEEK,
    THIS_MONTH,
    THIS_YEAR,
    CUSTOM
}

enum class TransactionSortOption {
    DATE_DESC,
    DATE_ASC,
    AMOUNT_DESC,
    AMOUNT_ASC
}

data class DateRange(
    val startMillis: Long,
    val endMillis: Long,
    val label: String
)

data class TransactionDisplayItem(
    val id: Long,
    val uuid: String,
    val amount: Long,
    val type: TransactionType,
    val categoryId: Long?,
    val categoryName: String,
    val categoryColorHex: String,
    val categoryIconName: String,
    val walletId: Long,
    val walletName: String,
    val targetWalletId: Long?,
    val targetWalletName: String?,
    val savingsGoalId: Long?,
    val debtId: Long?,
    val dateMillis: Long,
    val timeString: String,
    val note: String,
    val createdAt: Long
)

data class BudgetProgressItem(
    val budgetId: Long,
    val categoryId: Long,
    val categoryName: String,
    val categoryColorHex: String,
    val monthYear: String,
    val limitAmount: Long,
    val spentAmount: Long
) {
    val remainingAmount: Long get() = limitAmount - spentAmount
    val percentage: Int
        get() = if (limitAmount <= 0L) 0 else ((spentAmount * 100.0) / limitAmount).toInt()
    val isWarning: Boolean get() = percentage in 80..99
    val isExceeded: Boolean get() = spentAmount > limitAmount
}

data class CategorySpendingPoint(
    val categoryId: Long,
    val categoryName: String,
    val colorHex: String,
    val totalAmount: Long,
    val percentage: Float
)

data class PeriodChartPoint(
    val label: String,
    val income: Long,
    val expense: Long,
    val netBalance: Long
)

data class DashboardSummary(
    val totalWalletBalance: Long,
    val totalSavingsBalance: Long,
    val periodIncome: Long,
    val periodExpense: Long,
    val netCashflow: Long,
    val activeDebtRemaining: Long,
    val activeReceivableRemaining: Long,
    val budgetTotalLimit: Long,
    val budgetTotalSpent: Long
)

data class CsvTransactionRow(
    val rowNumber: Int,
    val dateString: String,
    val timeString: String,
    val type: TransactionType?,
    val categoryName: String,
    val walletName: String,
    val targetWalletName: String,
    val amount: Long?,
    val note: String,
    val uuid: String,
    val isValid: Boolean,
    val isDuplicate: Boolean,
    val errorMessage: String?
)

data class CsvImportSummary(
    val totalRows: Int,
    val importedCount: Int,
    val duplicateCount: Int,
    val failedCount: Int,
    val errors: List<String>
)
