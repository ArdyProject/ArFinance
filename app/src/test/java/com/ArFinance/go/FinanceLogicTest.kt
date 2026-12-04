package com.ArFinance.go

import com.ArFinance.go.data.database.entity.BudgetEntity
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.database.entity.DebtEntity
import com.ArFinance.go.data.database.entity.SavingsGoalEntity
import com.ArFinance.go.data.database.entity.TransactionEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.domain.FinanceCalculator
import com.ArFinance.go.models.CategoryType
import com.ArFinance.go.models.DebtStatus
import com.ArFinance.go.models.DebtType
import com.ArFinance.go.models.TransactionType
import com.ArFinance.go.models.WalletType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FinanceLogicTest {

    private val zone = ZoneId.of("Asia/Jakarta")

    @Test
    fun `transfers savings deposits and debt payments do not distort income or consumptive expense`() {
        val todayMillis = DateRangeHelper.startOfDayMillis(LocalDate.of(2026, 12, 4), zone)
        val wallets = listOf(
            WalletEntity(id = 1L, name = "Tunai", type = WalletType.CASH, initialBalance = 0L, currentBalance = 2_000_000L, colorHex = "#0D9488")
        )
        val savings = listOf(
            SavingsGoalEntity(id = 1L, name = "Darurat", targetAmount = 10_000_000L, currentAmount = 500_000L, startDateMillis = todayMillis, targetDateMillis = todayMillis)
        )
        val txs = listOf(
            TransactionEntity(id = 1L, amount = 5_000_000L, type = TransactionType.INCOME, categoryId = 9L, walletId = 1L, dateMillis = todayMillis, timeString = "09:00"),
            TransactionEntity(id = 2L, amount = 300_000L, type = TransactionType.EXPENSE, categoryId = 1L, walletId = 1L, dateMillis = todayMillis, timeString = "12:00"),
            TransactionEntity(id = 3L, amount = 1_000_000L, type = TransactionType.TRANSFER, walletId = 1L, targetWalletId = 2L, dateMillis = todayMillis, timeString = "13:00"),
            TransactionEntity(id = 4L, amount = 500_000L, type = TransactionType.SAVINGS_DEPOSIT, walletId = 1L, savingsGoalId = 1L, dateMillis = todayMillis, timeString = "14:00"),
            TransactionEntity(id = 5L, amount = 400_000L, type = TransactionType.DEBT_PAYMENT, walletId = 1L, debtId = 1L, dateMillis = todayMillis, timeString = "15:00")
        )
        val debts = listOf(
            DebtEntity(id = 1L, type = DebtType.DEBT, partyName = "Budi", totalAmount = 1_000_000L, paidAmount = 400_000L, transactionDateMillis = todayMillis, dueDateMillis = todayMillis, status = DebtStatus.PARTIAL)
        )

        val summary = FinanceCalculator.calculateDashboardSummary(
            wallets = wallets,
            savingsGoals = savings,
            periodTransactions = txs,
            budgets = emptyList(),
            monthTransactions = txs,
            debts = debts
        )

        assertEquals(5_000_000L, summary.periodIncome)
        assertEquals(300_000L, summary.periodExpense)
        assertEquals(4_700_000L, summary.netCashflow)
        assertEquals(500_000L, summary.totalSavingsBalance)
        assertEquals(600_000L, summary.activeDebtRemaining)
    }

    @Test
    fun `budget progress flags warning at 80 percent and exceeded above 100 percent`() {
        val dateMillis = DateRangeHelper.startOfDayMillis(LocalDate.of(2026, 12, 4), zone)
        val cats = mapOf(
            1L to CategoryEntity(id = 1L, name = "Makanan", type = CategoryType.EXPENSE, iconName = "restaurant", colorHex = "#EF4444"),
            2L to CategoryEntity(id = 2L, name = "Transportasi", type = CategoryType.EXPENSE, iconName = "car", colorHex = "#F59E0B")
        )
        val budgets = listOf(
            BudgetEntity(id = 1L, categoryId = 1L, monthYear = "2026-12", limitAmount = 1_000_000L),
            BudgetEntity(id = 2L, categoryId = 2L, monthYear = "2026-12", limitAmount = 500_000L)
        )
        val txs = listOf(
            TransactionEntity(id = 1L, amount = 850_000L, type = TransactionType.EXPENSE, categoryId = 1L, walletId = 1L, dateMillis = dateMillis, timeString = "10:00"),
            TransactionEntity(id = 2L, amount = 600_000L, type = TransactionType.EXPENSE, categoryId = 2L, walletId = 1L, dateMillis = dateMillis, timeString = "11:00")
        )

        val progress = FinanceCalculator.calculateBudgetProgress(budgets, cats, txs, "2026-12", zone)
        val food = progress.first { it.categoryId == 1L }
        val transport = progress.first { it.categoryId == 2L }

        assertEquals(85, food.percentage)
        assertTrue(food.isWarning)
        assertFalse(food.isExceeded)

        assertEquals(120, transport.percentage)
        assertTrue(transport.isExceeded)
        assertEquals(-100_000L, transport.remainingAmount)
    }
}
