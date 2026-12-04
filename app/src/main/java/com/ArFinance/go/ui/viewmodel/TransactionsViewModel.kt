package com.ArFinance.go.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.database.entity.TransactionEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.data.repository.ArFinanceRepository
import com.ArFinance.go.models.TransactionDisplayItem
import com.ArFinance.go.models.TransactionSortOption
import com.ArFinance.go.models.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionFilterQuery(
    val searchQuery: String = "",
    val typeFilter: TransactionType? = null,
    val categoryIdFilter: Long? = null,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    val sortOption: TransactionSortOption = TransactionSortOption.DATE_DESC
)

data class TransactionsUiState(
    val items: List<TransactionDisplayItem> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val wallets: List<WalletEntity> = emptyList(),
    val filter: TransactionFilterQuery = TransactionFilterQuery()
)

class TransactionsViewModel(private val repository: ArFinanceRepository) : ViewModel() {

    private val filterQuery = MutableStateFlow(TransactionFilterQuery())

    val uiState: StateFlow<TransactionsUiState> = combine(
        repository.displayTransactionsFlow,
        repository.categoriesFlow,
        repository.walletsFlow,
        filterQuery
    ) { allItems, categories, wallets, query ->
        val filtered = allItems.filter { item ->
            val matchesSearch = query.searchQuery.isBlank() ||
                item.note.contains(query.searchQuery, ignoreCase = true) ||
                item.categoryName.contains(query.searchQuery, ignoreCase = true) ||
                item.walletName.contains(query.searchQuery, ignoreCase = true)

            val matchesType = query.typeFilter == null || item.type == query.typeFilter
            val matchesCat = query.categoryIdFilter == null || item.categoryId == query.categoryIdFilter
            val matchesStart = query.startDateMillis == null || item.dateMillis >= query.startDateMillis
            val matchesEnd = query.endDateMillis == null || item.dateMillis <= query.endDateMillis

            matchesSearch && matchesType && matchesCat && matchesStart && matchesEnd
        }.let { list ->
            when (query.sortOption) {
                TransactionSortOption.DATE_DESC -> list.sortedWith(compareByDescending<TransactionDisplayItem> { it.dateMillis }.thenByDescending { it.createdAt })
                TransactionSortOption.DATE_ASC -> list.sortedWith(compareBy<TransactionDisplayItem> { it.dateMillis }.thenBy { it.createdAt })
                TransactionSortOption.AMOUNT_DESC -> list.sortedByDescending { it.amount }
                TransactionSortOption.AMOUNT_ASC -> list.sortedBy { it.amount }
            }
        }

        TransactionsUiState(
            items = filtered,
            categories = categories,
            wallets = wallets,
            filter = query
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransactionsUiState())

    fun setSearch(query: String) {
        filterQuery.value = filterQuery.value.copy(searchQuery = query)
    }

    fun setTypeFilter(type: TransactionType?) {
        filterQuery.value = filterQuery.value.copy(typeFilter = type)
    }

    fun setCategoryFilter(categoryId: Long?) {
        filterQuery.value = filterQuery.value.copy(categoryIdFilter = categoryId)
    }

    fun setDateRange(startMillis: Long?, endMillis: Long?) {
        filterQuery.value = filterQuery.value.copy(startDateMillis = startMillis, endDateMillis = endMillis)
    }

    fun setSortOption(option: TransactionSortOption) {
        filterQuery.value = filterQuery.value.copy(sortOption = option)
    }

    fun clearFilters() {
        filterQuery.value = TransactionFilterQuery()
    }

    fun saveTransaction(tx: TransactionEntity, isEdit: Boolean, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                if (isEdit) {
                    repository.updateTransaction(tx)
                } else {
                    repository.insertTransaction(tx)
                }
                Unit
            }
            onResult(result)
        }
    }

    fun deleteTransaction(id: Long, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = runCatching {
                repository.deleteTransaction(id)
            }
            onResult(result)
        }
    }
}
