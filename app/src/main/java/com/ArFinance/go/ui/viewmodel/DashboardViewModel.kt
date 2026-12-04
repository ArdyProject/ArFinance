package com.ArFinance.go.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ArFinance.go.data.repository.ArFinanceRepository
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.domain.FinanceCalculator
import com.ArFinance.go.models.DashboardSummary
import com.ArFinance.go.models.DateFilterPreset
import com.ArFinance.go.models.DateRange
import com.ArFinance.go.models.PeriodChartPoint
import com.ArFinance.go.models.TransactionDisplayItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DashboardUiState(
    val preset: DateFilterPreset = DateFilterPreset.THIS_MONTH,
    val dateRange: DateRange = DateRangeHelper.getRangeForPreset(DateFilterPreset.THIS_MONTH),
    val summary: DashboardSummary = DashboardSummary(0, 0, 0, 0, 0, 0, 0, 0, 0),
    val chartPoints: List<PeriodChartPoint> = emptyList(),
    val recentTransactions: List<TransactionDisplayItem> = emptyList()
)

class DashboardViewModel(private val repository: ArFinanceRepository) : ViewModel() {

    private val filterState = MutableStateFlow(
        Triple<DateFilterPreset, Long?, Long?>(DateFilterPreset.THIS_MONTH, null, null)
    )

    private val currentMonthYear = DateRangeHelper.currentMonthYear()

    val uiState: StateFlow<DashboardUiState> = combine(
        filterState,
        repository.walletsFlow,
        repository.savingsGoalsFlow,
        repository.transactionsFlow,
        repository.displayTransactionsFlow,
        repository.observeBudgetsForMonth(currentMonthYear),
        repository.debtsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val filter = values[0] as Triple<DateFilterPreset, Long?, Long?>
        @Suppress("UNCHECKED_CAST")
        val wallets = values[1] as List<com.ArFinance.go.data.database.entity.WalletEntity>
        @Suppress("UNCHECKED_CAST")
        val savings = values[2] as List<com.ArFinance.go.data.database.entity.SavingsGoalEntity>
        @Suppress("UNCHECKED_CAST")
        val allTxs = values[3] as List<com.ArFinance.go.data.database.entity.TransactionEntity>
        @Suppress("UNCHECKED_CAST")
        val displayTxs = values[4] as List<TransactionDisplayItem>
        @Suppress("UNCHECKED_CAST")
        val budgets = values[5] as List<com.ArFinance.go.data.database.entity.BudgetEntity>
        @Suppress("UNCHECKED_CAST")
        val debts = values[6] as List<com.ArFinance.go.data.database.entity.DebtEntity>

        val range = DateRangeHelper.getRangeForPreset(filter.first, filter.second, filter.third)
        val periodTxs = allTxs.filter { it.dateMillis in range.startMillis..range.endMillis }
        val monthRange = DateRangeHelper.getRangeForPreset(DateFilterPreset.THIS_MONTH)
        val monthTxs = allTxs.filter { it.dateMillis in monthRange.startMillis..monthRange.endMillis }

        val summary = FinanceCalculator.calculateDashboardSummary(
            wallets = wallets,
            savingsGoals = savings,
            periodTransactions = periodTxs,
            budgets = budgets,
            monthTransactions = monthTxs,
            debts = debts
        )

        val initialBalance = wallets.sumOf { it.initialBalance }
        val chartPoints = FinanceCalculator.calculatePeriodChartPoints(
            transactions = periodTxs,
            startMillis = range.startMillis,
            endMillis = range.endMillis,
            initialWalletBalance = initialBalance
        )

        val recent = displayTxs
            .filter { it.dateMillis in range.startMillis..range.endMillis }
            .take(8)

        DashboardUiState(
            preset = filter.first,
            dateRange = range,
            summary = summary,
            chartPoints = chartPoints,
            recentTransactions = recent
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun setPreset(preset: DateFilterPreset) {
        filterState.value = Triple(preset, null, null)
    }

    fun setCustomRange(startMillis: Long, endMillis: Long) {
        filterState.value = Triple(DateFilterPreset.CUSTOM, startMillis, endMillis)
    }
}
