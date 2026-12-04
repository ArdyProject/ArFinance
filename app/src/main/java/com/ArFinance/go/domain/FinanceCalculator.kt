package com.ArFinance.go.domain

import com.ArFinance.go.data.database.entity.BudgetEntity
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.database.entity.DebtEntity
import com.ArFinance.go.data.database.entity.SavingsGoalEntity
import com.ArFinance.go.data.database.entity.TransactionEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.models.BudgetProgressItem
import com.ArFinance.go.models.CategorySpendingPoint
import com.ArFinance.go.models.DashboardSummary
import com.ArFinance.go.models.DebtStatus
import com.ArFinance.go.models.DebtType
import com.ArFinance.go.models.PeriodChartPoint
import com.ArFinance.go.models.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object FinanceCalculator {

    fun calculateDashboardSummary(
        wallets: List<WalletEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        periodTransactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        monthTransactions: List<TransactionEntity>,
        debts: List<DebtEntity>
    ): DashboardSummary {
        val totalWalletBalance = wallets.sumOf { it.currentBalance }
        val totalSavingsBalance = savingsGoals.sumOf { it.currentAmount }

        // Only INCOME and EXPENSE count towards cashflow income/expense.
        // TRANSFER, SAVINGS_DEPOSIT, SAVINGS_WITHDRAWAL, DEBT_PAYMENT, RECEIVABLE_COLLECTION
        // do NOT distort consumptive income/expense statistics.
        val periodIncome = periodTransactions
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amount }

        val periodExpense = periodTransactions
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amount }

        val activeDebtRemaining = debts
            .filter { it.type == DebtType.DEBT && it.status != DebtStatus.PAID }
            .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0L) }

        val activeReceivableRemaining = debts
            .filter { it.type == DebtType.RECEIVABLE && it.status != DebtStatus.PAID }
            .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0L) }

        val budgetTotalLimit = budgets.sumOf { it.limitAmount }
        val budgetedCategoryIds = budgets.map { it.categoryId }.toSet()
        val budgetTotalSpent = monthTransactions
            .filter { it.type == TransactionType.EXPENSE && it.categoryId != null && it.categoryId in budgetedCategoryIds }
            .sumOf { it.amount }

        return DashboardSummary(
            totalWalletBalance = totalWalletBalance,
            totalSavingsBalance = totalSavingsBalance,
            periodIncome = periodIncome,
            periodExpense = periodExpense,
            netCashflow = periodIncome - periodExpense,
            activeDebtRemaining = activeDebtRemaining,
            activeReceivableRemaining = activeReceivableRemaining,
            budgetTotalLimit = budgetTotalLimit,
            budgetTotalSpent = budgetTotalSpent
        )
    }

    fun calculateBudgetProgress(
        budgets: List<BudgetEntity>,
        categories: Map<Long, CategoryEntity>,
        transactions: List<TransactionEntity>,
        monthYear: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<BudgetProgressItem> {
        val monthExpenses = transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE &&
                tx.categoryId != null &&
                DateRangeHelper.monthYearFromMillis(tx.dateMillis, zoneId) == monthYear
        }
        val spentByCategory = monthExpenses.groupBy { it.categoryId!! }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        return budgets.map { budget ->
            val category = categories[budget.categoryId]
            BudgetProgressItem(
                budgetId = budget.id,
                categoryId = budget.categoryId,
                categoryName = category?.name ?: "Kategori",
                categoryColorHex = category?.colorHex ?: "#64748B",
                monthYear = budget.monthYear,
                limitAmount = budget.limitAmount,
                spentAmount = spentByCategory[budget.categoryId] ?: 0L
            )
        }.sortedByDescending { it.percentage }
    }

    fun calculateCategorySpending(
        transactions: List<TransactionEntity>,
        categories: Map<Long, CategoryEntity>
    ): List<CategorySpendingPoint> {
        val expenses = transactions.filter { it.type == TransactionType.EXPENSE }
        val totalExpense = expenses.sumOf { it.amount }
        if (totalExpense <= 0L) return emptyList()

        return expenses.groupBy { it.categoryId ?: -1L }
            .map { (catId, list) ->
                val sum = list.sumOf { it.amount }
                val cat = categories[catId]
                CategorySpendingPoint(
                    categoryId = catId,
                    categoryName = cat?.name ?: "Lainnya",
                    colorHex = cat?.colorHex ?: "#64748B",
                    totalAmount = sum,
                    percentage = (sum.toFloat() / totalExpense.toFloat()) * 100f
                )
            }
            .sortedByDescending { it.totalAmount }
    }

    fun calculatePeriodChartPoints(
        transactions: List<TransactionEntity>,
        startMillis: Long,
        endMillis: Long,
        initialWalletBalance: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<PeriodChartPoint> {
        val startDate = Instant.ofEpochMilli(startMillis).atZone(zoneId).toLocalDate()
        val endDate = Instant.ofEpochMilli(endMillis).atZone(zoneId).toLocalDate()
        val totalDays = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1

        val indo = Locale("id", "ID")
        return if (totalDays > 60) {
            // Group by Month
            val startYm = YearMonth.from(startDate)
            val endYm = YearMonth.from(endDate)
            val months = mutableListOf<YearMonth>()
            var cur = startYm
            while (!cur.isAfter(endYm)) {
                months.add(cur)
                cur = cur.plusMonths(1)
            }
            val fmt = DateTimeFormatter.ofPattern("MMM yy", indo)
            var runningNet = 0L
            months.map { ym ->
                val inMonth = transactions.filter {
                    YearMonth.from(DateRangeHelper.toLocalDate(it.dateMillis, zoneId)) == ym
                }
                val income = inMonth.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
                val expense = inMonth.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
                runningNet += (income - expense)
                PeriodChartPoint(
                    label = ym.format(fmt),
                    income = income,
                    expense = expense,
                    netBalance = initialWalletBalance + runningNet
                )
            }
        } else {
            // Group by Day (max 31 or bucketed into <= 12 points if > 14 days)
            val fmt = DateTimeFormatter.ofPattern("dd/MM", indo)
            val groupedByDate = transactions.groupBy { DateRangeHelper.toLocalDate(it.dateMillis, zoneId) }
            val step = when {
                totalDays <= 10 -> 1
                totalDays <= 21 -> 2
                else -> 3
            }
            val points = mutableListOf<PeriodChartPoint>()
            var runningNet = 0L
            var d = startDate
            while (!d.isAfter(endDate)) {
                val bucketEnd = minOfDate(d.plusDays((step - 1).toLong()), endDate)
                var inc = 0L
                var exp = 0L
                var iter = d
                while (!iter.isAfter(bucketEnd)) {
                    val dayTxs = groupedByDate[iter].orEmpty()
                    inc += dayTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
                    exp += dayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
                    iter = iter.plusDays(1)
                }
                runningNet += (inc - exp)
                points.add(
                    PeriodChartPoint(
                        label = d.format(fmt),
                        income = inc,
                        expense = exp,
                        netBalance = initialWalletBalance + runningNet
                    )
                )
                d = d.plusDays(step.toLong())
            }
            points
        }
    }

    private fun minOfDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isBefore(b)) a else b
}
