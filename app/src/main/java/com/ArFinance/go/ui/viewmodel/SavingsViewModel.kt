package com.ArFinance.go.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ArFinance.go.data.database.entity.SavingsGoalEntity
import com.ArFinance.go.data.database.entity.SavingsHistoryEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.data.repository.ArFinanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SavingsUiState(
    val goals: List<SavingsGoalEntity> = emptyList(),
    val wallets: List<WalletEntity> = emptyList(),
    val totalSavings: Long = 0L
)

class SavingsViewModel(private val repository: ArFinanceRepository) : ViewModel() {

    val uiState: StateFlow<SavingsUiState> = combine(
        repository.savingsGoalsFlow,
        repository.walletsFlow,
        repository.totalSavingsFlow
    ) { goals, wallets, total ->
        SavingsUiState(goals = goals, wallets = wallets, totalSavings = total)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SavingsUiState())

    fun observeHistory(goalId: Long): Flow<List<SavingsHistoryEntity>> =
        repository.observeSavingsHistory(goalId)

    fun saveGoal(goal: SavingsGoalEntity, isEdit: Boolean, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                if (isEdit) repository.updateSavingsGoal(goal) else repository.insertSavingsGoal(goal)
                Unit
            }
            onResult(res)
        }
    }

    fun deleteGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(goal)
        }
    }

    fun deposit(goalId: Long, walletId: Long, amount: Long, note: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                repository.depositToSavings(goalId, walletId, amount, note)
                Unit
            }
            onResult(res)
        }
    }

    fun withdraw(goalId: Long, walletId: Long, amount: Long, note: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                repository.withdrawFromSavings(goalId, walletId, amount, note)
                Unit
            }
            onResult(res)
        }
    }
}
