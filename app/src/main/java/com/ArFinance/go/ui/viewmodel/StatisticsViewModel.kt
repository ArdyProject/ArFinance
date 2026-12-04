package com.ArFinance.go.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ArFinance.go.data.database.entity.BudgetEntity
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.database.entity.SavingsGoalEntity
import com.ArFinance.go.data.database.entity.TransactionEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.data.repository.ArFinanceRepository
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.domain.FinanceCalculator
import com.ArFinance.go.models.BudgetProgressItem
import com.ArFinance.go.models.CategorySpendingPoint
import com.ArFinance.go.models.DateFilterPreset
import com.ArFinance.go.models.DateRange
import com.ArFinance.go.models.PeriodChartPoint
import com.ArFinance.go.models.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class StatisticsUiState(
    val preset: DateFilterPreset = DateFilterPreset.THIS_MONTH,
    val dateRange: DateRange = DateRangeHelper.getRangeForPreset(DateFilterPreset.THIS_MONTH),
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val periodChartPoints: List<PeriodChartPoint> = emptyList(),
    val categoryBreakdown: List<CategorySpendingPoint> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val budgetUsage: List<BudgetProgressItem> = emptyList()
)

class StatisticsViewModel(repository: ArFinanceRepository) : ViewModel() {

    private val filterState = MutableStateFlow(
        Triple<DateFilterPreset, Long?, Long?>(DateFilterPreset.THIS_MONTH, null, null)
    )
    private val currentMonthYear = DateRangeHelper.currentMonthYear()

    val uiState: StateFlow<StatisticsUiState> = combine(
        filterState,
        repository.transactionsFlow,
        repository.categoriesFlow,
        repository.walletsFlow,
        repository.savingsGoalsFlow,
        repository.observeBudgetsForMonth(currentMonthYear)
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val filter = values[0] as Triple<DateFilterPreset, Long?, Long?>
        @Suppress("UNCHECKED_CAST")
        val allTxs = values[1] as List<TransactionEntity>
        @Suppress("UNCHECKED_CAST")
        val categories = values[2] as List<CategoryEntity>
        @Suppress("UNCHECKED_CAST")
        val wallets = values[3] as List<WalletEntity>
        @Suppress("UNCHECKED_CAST")
        val savings = values[4] as List<SavingsGoalEntity>
        @Suppress("UNCHECKED_CAST")
        val budgets = values[5] as List<BudgetEntity>

        val range = DateRangeHelper.getRangeForPreset(filter.first, filter.second, filter.third)
        val periodTxs = allTxs.filter { it.dateMillis in range.startMillis..range.endMillis }
        val catMap = categories.associateBy { it.id }

        val income = periodTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val expense = periodTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val chartPoints = FinanceCalculator.calculatePeriodChartPoints(
            transactions = periodTxs,
            startMillis = range.startMillis,
            endMillis = range.endMillis,
            initialWalletBalance = wallets.sumOf { it.initialBalance }
        )
        val catBreakdown = FinanceCalculator.calculateCategorySpending(periodTxs, catMap)
        val budgetProgress = FinanceCalculator.calculateBudgetProgress(
            budgets = budgets,
            categories = catMap,
            transactions = allTxs,
            monthYear = currentMonthYear
        )

        StatisticsUiState(
            preset = filter.first,
            dateRange = range,
            totalIncome = income,
            totalExpense = expense,
            periodChartPoints = chartPoints,
            categoryBreakdown = catBreakdown,
            savingsGoals = savings,
            budgetUsage = budgetProgress
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatisticsUiState())

    fun setPreset(preset: DateFilterPreset) {
        filterState.value = Triple(preset, null, null)
    }

    fun setCustomRange(startMillis: Long, endMillis: Long) {
        filterState.value = Triple(DateFilterPreset.CUSTOM, startMillis, endMillis)
    }
}
