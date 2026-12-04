package com.ArFinance.go.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ArFinance.go.data.database.entity.DebtEntity
import com.ArFinance.go.data.database.entity.DebtPaymentEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.data.repository.ArFinanceRepository
import com.ArFinance.go.models.DebtStatus
import com.ArFinance.go.models.DebtType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DebtsUiState(
    val selectedType: DebtType = DebtType.DEBT,
    val debts: List<DebtEntity> = emptyList(),
    val wallets: List<WalletEntity> = emptyList(),
    val totalActiveDebt: Long = 0L,
    val totalActiveReceivable: Long = 0L
)

class DebtsViewModel(private val repository: ArFinanceRepository) : ViewModel() {

    private val selectedType = MutableStateFlow(DebtType.DEBT)

    val uiState: StateFlow<DebtsUiState> = combine(
        repository.debtsFlow,
        repository.walletsFlow,
        selectedType
    ) { allDebts, wallets, type ->
        val filtered = allDebts.filter { it.type == type }
        val activeDebt = allDebts
            .filter { it.type == DebtType.DEBT && it.status != DebtStatus.PAID }
            .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0L) }
        val activeRec = allDebts
            .filter { it.type == DebtType.RECEIVABLE && it.status != DebtStatus.PAID }
            .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0L) }

        DebtsUiState(
            selectedType = type,
            debts = filtered,
            wallets = wallets,
            totalActiveDebt = activeDebt,
            totalActiveReceivable = activeRec
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DebtsUiState())

    fun selectType(type: DebtType) {
        selectedType.value = type
    }

    fun observePayments(debtId: Long): Flow<List<DebtPaymentEntity>> =
        repository.observeDebtPayments(debtId)

    fun saveDebt(debt: DebtEntity, isEdit: Boolean, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                if (isEdit) repository.updateDebt(debt) else repository.insertDebt(debt)
                Unit
            }
            onResult(res)
        }
    }

    fun deleteDebt(debt: DebtEntity) {
        viewModelScope.launch {
            repository.deleteDebt(debt)
        }
    }

    fun recordPayment(debtId: Long, walletId: Long, amount: Long, note: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                repository.recordDebtPayment(debtId, walletId, amount, note)
                Unit
            }
            onResult(res)
        }
    }
}
