package com.ArFinance.go.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ArFinance.go.data.database.entity.AppSettingsEntity
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.data.repository.ArFinanceRepository
import com.ArFinance.go.domain.BackupRestoreManager
import com.ArFinance.go.domain.CsvHelper
import com.ArFinance.go.models.CategoryType
import com.ArFinance.go.models.CsvImportSummary
import com.ArFinance.go.models.CsvTransactionRow
import com.ArFinance.go.models.ThemeMode
import com.ArFinance.go.models.WalletType
import com.ArFinance.go.utils.ThemeManager
import com.ArFinance.go.workers.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val categories: List<CategoryEntity> = emptyList(),
    val wallets: List<WalletEntity> = emptyList()
)

class SettingsViewModel(private val repository: ArFinanceRepository) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.settingsFlow,
        repository.categoriesFlow,
        repository.walletsFlow
    ) { settings, categories, wallets ->
        SettingsUiState(
            settings = settings ?: AppSettingsEntity(),
            categories = categories,
            wallets = wallets
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setMorningReminder(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            val current = repository.getOrCreateSettings()
            val updated = current.copy(morningReminderEnabled = enabled)
            repository.updateSettings(updated)
            ReminderScheduler.syncReminders(context, updated.morningReminderEnabled, updated.eveningReminderEnabled)
        }
    }

    fun setEveningReminder(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            val current = repository.getOrCreateSettings()
            val updated = current.copy(eveningReminderEnabled = enabled)
            repository.updateSettings(updated)
            ReminderScheduler.syncReminders(context, updated.morningReminderEnabled, updated.eveningReminderEnabled)
        }
    }

    fun setAppLock(enabled: Boolean) {
        viewModelScope.launch {
            val current = repository.getOrCreateSettings()
            repository.updateSettings(current.copy(appLockEnabled = enabled))
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            val current = repository.getOrCreateSettings()
            repository.updateSettings(current.copy(themeMode = mode))
            ThemeManager.applyThemeOnMain(mode)
        }
    }

    fun saveCategory(name: String, type: CategoryType, colorHex: String, editCategory: CategoryEntity?, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                if (editCategory != null) {
                    repository.updateCategory(editCategory.copy(name = name.trim(), colorHex = colorHex))
                } else {
                    repository.insertCategory(name, type, "category", colorHex)
                }
                Unit
            }
            onDone(res)
        }
    }

    fun checkCategoryUsage(categoryId: Long, onResult: (Int) -> Unit) {
        viewModelScope.launch {
            onResult(repository.getCategoryUsageCount(categoryId))
        }
    }

    fun deleteCategory(category: CategoryEntity, reassignToId: Long?, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                repository.deleteCategorySafe(category, reassignToId)
            }
            onDone(res)
        }
    }

    fun saveWallet(name: String, type: WalletType, balance: Long, colorHex: String, editWallet: WalletEntity?, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                if (editWallet != null) {
                    repository.updateWallet(editWallet.copy(name = name.trim(), type = type, colorHex = colorHex))
                } else {
                    repository.insertWallet(name, type, balance, colorHex)
                }
                Unit
            }
            onDone(res)
        }
    }

    fun deleteWallet(wallet: WalletEntity, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            onDone(repository.deleteWallet(wallet))
        }
    }

    fun exportTransactionsCsv(context: Context, uri: Uri, onDone: (Result<Int>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                val txs = repository.getAllDisplayTransactions()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        CsvHelper.exportTransactionsCsv(out, txs)
                    } ?: throw IllegalStateException("Tidak dapat menulis file CSV")
                }
                txs.size
            }
            onDone(res)
        }
    }

    fun exportCategoriesCsv(context: Context, uri: Uri, onDone: (Result<Int>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                val cats = repository.getAllCategories()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        CsvHelper.exportCategoriesCsv(out, cats)
                    } ?: throw IllegalStateException("Tidak dapat menulis file CSV")
                }
                cats.size
            }
            onDone(res)
        }
    }

    fun exportSavingsCsv(context: Context, uri: Uri, onDone: (Result<Int>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                val goals = repository.getAllSavingsGoals()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        CsvHelper.exportSavingsCsv(out, goals)
                    } ?: throw IllegalStateException("Tidak dapat menulis file CSV")
                }
                goals.size
            }
            onDone(res)
        }
    }

    fun previewImportCsv(context: Context, uri: Uri, onDone: (Pair<List<CsvTransactionRow>, String?>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val existingUuids = repository.getAllExistingTransactionUuids()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    CsvHelper.parseAndValidateTransactionsCsv(input, existingUuids)
                } ?: Pair(emptyList(), "Tidak dapat membuka file CSV")
            }
            onDone(result)
        }
    }

    fun confirmImportCsv(rows: List<CsvTransactionRow>, onDone: (CsvImportSummary) -> Unit) {
        viewModelScope.launch {
            val summary = repository.importValidatedCsvRows(rows)
            onDone(summary)
        }
    }

    fun backupDatabase(context: Context, uri: Uri, onDone: (BackupRestoreManager.BackupResult) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                BackupRestoreManager.exportDatabaseToUri(context, uri)
            }
            if (res is BackupRestoreManager.BackupResult.Success) {
                val cur = repository.getOrCreateSettings()
                repository.updateSettings(cur.copy(lastBackupTimestamp = System.currentTimeMillis()))
            }
            onDone(res)
        }
    }

    fun validateBackup(context: Context, uri: Uri, onDone: (Pair<Boolean, String>) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                BackupRestoreManager.validateBackupUri(context, uri)
            }
            onDone(res)
        }
    }

    fun restoreDatabase(context: Context, uri: Uri, onDone: (BackupRestoreManager.BackupResult) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                BackupRestoreManager.restoreDatabaseFromUri(context, uri)
            }
            onDone(res)
        }
    }
}
