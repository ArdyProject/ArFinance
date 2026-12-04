package com.ArFinance.go.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ArFinance.go.data.database.entity.NotificationHistoryEntity
import com.ArFinance.go.data.repository.ArFinanceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val items: List<NotificationHistoryEntity> = emptyList(),
    val allowedPackages: Set<String> = emptySet(),
    val searchQuery: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModel(private val repository: ArFinanceRepository) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<NotificationsUiState> = combine(
        searchQuery.flatMapLatest { repository.searchNotifications(it) },
        repository.settingsFlow,
        searchQuery
    ) { items, settings, query ->
        val allowed = settings?.allowedNotificationPackages
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        NotificationsUiState(
            items = items,
            allowedPackages = allowed,
            searchQuery = query
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotificationsUiState())

    fun setSearch(query: String) {
        searchQuery.value = query
    }

    fun updateAllowedPackages(packages: Set<String>) {
        viewModelScope.launch {
            val current = repository.getOrCreateSettings()
            repository.updateSettings(
                current.copy(allowedNotificationPackages = packages.sorted().joinToString(","))
            )
        }
    }

    fun markAsRecorded(id: Long) {
        viewModelScope.launch {
            repository.markNotificationRecorded(id)
        }
    }

    fun deleteNotification(id: Long) {
        viewModelScope.launch {
            repository.deleteNotificationById(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            repository.clearAllNotifications()
        }
    }
}
