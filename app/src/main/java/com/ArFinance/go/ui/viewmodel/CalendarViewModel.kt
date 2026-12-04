package com.ArFinance.go.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ArFinance.go.data.repository.ArFinanceRepository
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.models.TransactionDisplayItem
import com.ArFinance.go.models.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class CalendarDayCell(
    val date: LocalDate?,
    val dayNumber: Int?,
    val incomeTotal: Long = 0L,
    val expenseTotal: Long = 0L,
    val hasTransaction: Boolean = false,
    val isSelected: Boolean = false,
    val isToday: Boolean = false
)

data class CalendarUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val monthTitle: String = DateRangeHelper.formatMonthTitle(YearMonth.now()),
    val selectedDate: LocalDate = LocalDate.now(),
    val typeFilter: TransactionType? = null,
    val dayCells: List<CalendarDayCell> = emptyList(),
    val selectedDayIncome: Long = 0L,
    val selectedDayExpense: Long = 0L,
    val selectedDayTransactions: List<TransactionDisplayItem> = emptyList()
)

class CalendarViewModel(repository: ArFinanceRepository) : ViewModel() {

    private val currentMonth = MutableStateFlow(YearMonth.now())
    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val typeFilter = MutableStateFlow<TransactionType?>(null)

    val uiState: StateFlow<CalendarUiState> = combine(
        repository.displayTransactionsFlow,
        currentMonth,
        selectedDate,
        typeFilter
    ) { allTxs, ym, selDate, filter ->
        val filtered = if (filter == null) allTxs else allTxs.filter { it.type == filter }
        val byDate = filtered.groupBy { DateRangeHelper.toLocalDate(it.dateMillis) }

        val firstDayOfMonth = ym.atDay(1)
        // Monday = 1 .. Sunday = 7 -> leading empty cells = dayOfWeek.value - 1
        val leadingEmpty = firstDayOfMonth.dayOfWeek.value - 1
        val daysInMonth = ym.lengthOfMonth()
        val today = LocalDate.now()

        val cells = mutableListOf<CalendarDayCell>()
        repeat(leadingEmpty) {
            cells.add(CalendarDayCell(date = null, dayNumber = null))
        }
        for (day in 1..daysInMonth) {
            val d = ym.atDay(day)
            val txs = byDate[d].orEmpty()
            val inc = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val exp = txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            cells.add(
                CalendarDayCell(
                    date = d,
                    dayNumber = day,
                    incomeTotal = inc,
                    expenseTotal = exp,
                    hasTransaction = txs.isNotEmpty(),
                    isSelected = d == selDate,
                    isToday = d == today
                )
            )
        }

        val selectedList = byDate[selDate].orEmpty()
        val selIncome = selectedList.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val selExpense = selectedList.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }

        CalendarUiState(
            currentMonth = ym,
            monthTitle = DateRangeHelper.formatMonthTitle(ym),
            selectedDate = selDate,
            typeFilter = filter,
            dayCells = cells,
            selectedDayIncome = selIncome,
            selectedDayExpense = selExpense,
            selectedDayTransactions = selectedList
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CalendarUiState())

    fun previousMonth() {
        val next = currentMonth.value.minusMonths(1)
        currentMonth.value = next
        selectedDate.value = next.atDay(1)
    }

    fun nextMonth() {
        val next = currentMonth.value.plusMonths(1)
        currentMonth.value = next
        selectedDate.value = next.atDay(1)
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun setTypeFilter(type: TransactionType?) {
        typeFilter.value = type
    }
}
