package com.ArFinance.go.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ArFinance.go.data.database.entity.BudgetEntity
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.repository.ArFinanceRepository
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.domain.FinanceCalculator
import com.ArFinance.go.models.BudgetProgressItem
import com.ArFinance.go.models.CategoryType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class BudgetsUiState(
    val monthYear: String = DateRangeHelper.currentMonthYear(),
    val monthTitle: String = DateRangeHelper.formatMonthTitle(YearMonth.now()),
    val items: List<BudgetProgressItem> = emptyList(),
    val expenseCategories: List<CategoryEntity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetsViewModel(private val repository: ArFinanceRepository) : ViewModel() {

    private val currentYm = MutableStateFlow(YearMonth.now())
    private val ymFormatter = DateTimeFormatter.ofPattern("yyyy-MM", Locale.US)

    val uiState: StateFlow<BudgetsUiState> = currentYm.flatMapLatest { ym ->
        val monthStr = ym.format(ymFormatter)
        combine(
            repository.observeBudgetsForMonth(monthStr),
            repository.categoriesFlow,
            repository.transactionsFlow
        ) { budgets, categories, txs ->
            val catMap = categories.associateBy { it.id }
            val progress = FinanceCalculator.calculateBudgetProgress(
                budgets = budgets,
                categories = catMap,
                transactions = txs,
                monthYear = monthStr
            )
            BudgetsUiState(
                monthYear = monthStr,
                monthTitle = DateRangeHelper.formatMonthTitle(ym),
                items = progress,
                expenseCategories = categories.filter { it.type == CategoryType.EXPENSE }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BudgetsUiState())

    fun previousMonth() {
        currentYm.value = currentYm.value.minusMonths(1)
    }

    fun nextMonth() {
        currentYm.value = currentYm.value.plusMonths(1)
    }

    fun saveBudget(categoryId: Long, limitAmount: Long, onResult: (Result<Unit>) -> Unit) {
        val monthStr = currentYm.value.format(ymFormatter)
        viewModelScope.launch {
            val res = runCatching {
                repository.saveBudget(categoryId, monthStr, limitAmount)
                Unit
            }
            onResult(res)
        }
    }

    fun deleteBudget(budgetId: Long, categoryId: Long, limitAmount: Long) {
        val monthStr = currentYm.value.format(ymFormatter)
        viewModelScope.launch {
            repository.deleteBudget(
                BudgetEntity(id = budgetId, categoryId = categoryId, monthYear = monthStr, limitAmount = limitAmount)
            )
        }
    }
}
