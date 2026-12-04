package com.ArFinance.go.data.repository

import androidx.room.withTransaction
import com.ArFinance.go.data.database.ArFinanceDatabase
import com.ArFinance.go.data.database.entity.AppSettingsEntity
import com.ArFinance.go.data.database.entity.BudgetEntity
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.database.entity.DebtEntity
import com.ArFinance.go.data.database.entity.DebtPaymentEntity
import com.ArFinance.go.data.database.entity.NotificationHistoryEntity
import com.ArFinance.go.data.database.entity.SavingsGoalEntity
import com.ArFinance.go.data.database.entity.SavingsHistoryEntity
import com.ArFinance.go.data.database.entity.TransactionEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.models.CategoryType
import com.ArFinance.go.models.CsvImportSummary
import com.ArFinance.go.models.CsvTransactionRow
import com.ArFinance.go.models.DebtStatus
import com.ArFinance.go.models.DebtType
import com.ArFinance.go.models.SavingsHistoryType
import com.ArFinance.go.models.TransactionDisplayItem
import com.ArFinance.go.models.TransactionType
import com.ArFinance.go.models.WalletType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class ArFinanceRepository(private val db: ArFinanceDatabase) {

    private val transactionDao = db.transactionDao()
    private val categoryDao = db.categoryDao()
    private val walletDao = db.walletDao()
    private val savingsDao = db.savingsDao()
    private val budgetDao = db.budgetDao()
    private val debtDao = db.debtDao()
    private val notificationDao = db.notificationHistoryDao()
    private val settingsDao = db.appSettingsDao()

    // --- Observe Flows ---
    val walletsFlow: Flow<List<WalletEntity>> = walletDao.observeAll()
    val totalWalletBalanceFlow: Flow<Long> = walletDao.observeTotalBalance()
    val categoriesFlow: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val transactionsFlow: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val savingsGoalsFlow: Flow<List<SavingsGoalEntity>> = savingsDao.observeAllGoals()
    val totalSavingsFlow: Flow<Long> = savingsDao.observeTotalSavings()
    val allSavingsHistoryFlow: Flow<List<SavingsHistoryEntity>> = savingsDao.observeAllHistory()
    val debtsFlow: Flow<List<DebtEntity>> = debtDao.observeAll()
    val notificationsFlow: Flow<List<NotificationHistoryEntity>> = notificationDao.observeAll()
    val settingsFlow: Flow<AppSettingsEntity?> = settingsDao.observeSettings()

    fun observeBudgetsForMonth(monthYear: String): Flow<List<BudgetEntity>> =
        budgetDao.observeByMonth(monthYear)

    fun observeSavingsHistory(goalId: Long): Flow<List<SavingsHistoryEntity>> =
        savingsDao.observeHistoryForGoal(goalId)

    fun observeDebtPayments(debtId: Long): Flow<List<DebtPaymentEntity>> =
        debtDao.observePaymentsForDebt(debtId)

    fun searchNotifications(query: String): Flow<List<NotificationHistoryEntity>> =
        if (query.isBlank()) notificationDao.observeAll() else notificationDao.search(query.trim())

    val displayTransactionsFlow: Flow<List<TransactionDisplayItem>> = combine(
        transactionDao.observeAll(),
        categoryDao.observeAll(),
        walletDao.observeAll()
    ) { transactions, categories, wallets ->
        val catMap = categories.associateBy { it.id }
        val walletMap = wallets.associateBy { it.id }
        transactions.map { tx ->
            mapToDisplayItem(tx, catMap, walletMap)
        }
    }

    fun mapToDisplayItem(
        tx: TransactionEntity,
        catMap: Map<Long, CategoryEntity>,
        walletMap: Map<Long, WalletEntity>
    ): TransactionDisplayItem {
        val cat = tx.categoryId?.let { catMap[it] }
        val defaultCategoryLabel = when (tx.type) {
            TransactionType.TRANSFER -> "Transfer Internal"
            TransactionType.SAVINGS_DEPOSIT -> "Setoran Tabungan"
            TransactionType.SAVINGS_WITHDRAWAL -> "Penarikan Tabungan"
            TransactionType.DEBT_PAYMENT -> "Cicilan Hutang"
            TransactionType.RECEIVABLE_COLLECTION -> "Penerimaan Piutang"
            else -> "Lainnya"
        }
        val defaultColor = when (tx.type) {
            TransactionType.TRANSFER -> "#3B82F6"
            TransactionType.SAVINGS_DEPOSIT, TransactionType.SAVINGS_WITHDRAWAL -> "#0D9488"
            TransactionType.DEBT_PAYMENT -> "#F59E0B"
            TransactionType.RECEIVABLE_COLLECTION -> "#10B981"
            else -> "#64748B"
        }
        return TransactionDisplayItem(
            id = tx.id,
            uuid = tx.uuid,
            amount = tx.amount,
            type = tx.type,
            categoryId = tx.categoryId,
            categoryName = cat?.name ?: defaultCategoryLabel,
            categoryColorHex = cat?.colorHex ?: defaultColor,
            categoryIconName = cat?.iconName ?: "category",
            walletId = tx.walletId,
            walletName = walletMap[tx.walletId]?.name ?: "Dompet",
            targetWalletId = tx.targetWalletId,
            targetWalletName = tx.targetWalletId?.let { walletMap[it]?.name },
            savingsGoalId = tx.savingsGoalId,
            debtId = tx.debtId,
            dateMillis = tx.dateMillis,
            timeString = tx.timeString,
            note = tx.note,
            createdAt = tx.createdAt
        )
    }

    // --- Transactions CRUD (Atomic) ---
    suspend fun insertTransaction(tx: TransactionEntity): Long = withContext(Dispatchers.IO) {
        require(tx.amount > 0L) { "Nominal transaksi harus lebih besar dari 0" }
        if (tx.type == TransactionType.TRANSFER) {
            require(tx.targetWalletId != null && tx.targetWalletId != tx.walletId) {
                "Dompet tujuan harus berbeda dari dompet asal"
            }
        }
        db.withTransaction {
            val id = transactionDao.insert(tx)
            val saved = tx.copy(id = id)
            applyFinancialEffects(saved)
            id
        }
    }

    suspend fun updateTransaction(updated: TransactionEntity) = withContext(Dispatchers.IO) {
        require(updated.amount > 0L) { "Nominal transaksi harus lebih besar dari 0" }
        if (updated.type == TransactionType.TRANSFER) {
            require(updated.targetWalletId != null && updated.targetWalletId != updated.walletId) {
                "Dompet tujuan harus berbeda dari dompet asal"
            }
        }
        db.withTransaction {
            val existing = transactionDao.getById(updated.id)
                ?: throw IllegalStateException("Transaksi tidak ditemukan")
            reverseFinancialEffects(existing)
            savingsDao.deleteHistoryByTransactionId(existing.id)
            debtDao.deletePaymentByTransactionId(existing.id)

            transactionDao.update(updated)
            applyFinancialEffects(updated)
        }
    }

    suspend fun deleteTransaction(transactionId: Long) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val existing = transactionDao.getById(transactionId) ?: return@withTransaction
            reverseFinancialEffects(existing)
            savingsDao.deleteHistoryByTransactionId(existing.id)
            debtDao.deletePaymentByTransactionId(existing.id)
            transactionDao.deleteById(existing.id)
        }
    }

    private suspend fun applyFinancialEffects(tx: TransactionEntity) {
        when (tx.type) {
            TransactionType.INCOME -> {
                walletDao.adjustBalance(tx.walletId, tx.amount)
            }
            TransactionType.EXPENSE -> {
                walletDao.adjustBalance(tx.walletId, -tx.amount)
            }
            TransactionType.TRANSFER -> {
                val targetId = tx.targetWalletId
                    ?: throw IllegalStateException("Dompet tujuan wajib diisi")
                walletDao.adjustBalance(tx.walletId, -tx.amount)
                walletDao.adjustBalance(targetId, tx.amount)
            }
            TransactionType.SAVINGS_DEPOSIT -> {
                walletDao.adjustBalance(tx.walletId, -tx.amount)
                tx.savingsGoalId?.let { goalId ->
                    savingsDao.adjustGoalAmount(goalId, tx.amount)
                    savingsDao.insertHistory(
                        SavingsHistoryEntity(
                            goalId = goalId,
                            walletId = tx.walletId,
                            transactionId = tx.id,
                            type = SavingsHistoryType.DEPOSIT,
                            amount = tx.amount,
                            note = tx.note,
                            timestamp = tx.createdAt
                        )
                    )
                }
            }
            TransactionType.SAVINGS_WITHDRAWAL -> {
                walletDao.adjustBalance(tx.walletId, tx.amount)
                tx.savingsGoalId?.let { goalId ->
                    savingsDao.adjustGoalAmount(goalId, -tx.amount)
                    savingsDao.insertHistory(
                        SavingsHistoryEntity(
                            goalId = goalId,
                            walletId = tx.walletId,
                            transactionId = tx.id,
                            type = SavingsHistoryType.WITHDRAWAL,
                            amount = tx.amount,
                            note = tx.note,
                            timestamp = tx.createdAt
                        )
                    )
                }
            }
            TransactionType.DEBT_PAYMENT -> {
                walletDao.adjustBalance(tx.walletId, -tx.amount)
                tx.debtId?.let { debtId ->
                    applyDebtDelta(debtId, tx.amount, tx.walletId, tx.id, tx.dateMillis, tx.note)
                }
            }
            TransactionType.RECEIVABLE_COLLECTION -> {
                walletDao.adjustBalance(tx.walletId, tx.amount)
                tx.debtId?.let { debtId ->
                    applyDebtDelta(debtId, tx.amount, tx.walletId, tx.id, tx.dateMillis, tx.note)
                }
            }
        }
    }

    private suspend fun reverseFinancialEffects(tx: TransactionEntity) {
        when (tx.type) {
            TransactionType.INCOME -> walletDao.adjustBalance(tx.walletId, -tx.amount)
            TransactionType.EXPENSE -> walletDao.adjustBalance(tx.walletId, tx.amount)
            TransactionType.TRANSFER -> {
                tx.targetWalletId?.let { targetId ->
                    walletDao.adjustBalance(targetId, -tx.amount)
                }
                walletDao.adjustBalance(tx.walletId, tx.amount)
            }
            TransactionType.SAVINGS_DEPOSIT -> {
                walletDao.adjustBalance(tx.walletId, tx.amount)
                tx.savingsGoalId?.let { savingsDao.adjustGoalAmount(it, -tx.amount) }
            }
            TransactionType.SAVINGS_WITHDRAWAL -> {
                walletDao.adjustBalance(tx.walletId, -tx.amount)
                tx.savingsGoalId?.let { savingsDao.adjustGoalAmount(it, tx.amount) }
            }
            TransactionType.DEBT_PAYMENT -> {
                walletDao.adjustBalance(tx.walletId, tx.amount)
                tx.debtId?.let { reverseDebtDelta(it, tx.amount) }
            }
            TransactionType.RECEIVABLE_COLLECTION -> {
                walletDao.adjustBalance(tx.walletId, -tx.amount)
                tx.debtId?.let { reverseDebtDelta(it, tx.amount) }
            }
        }
    }

    private suspend fun applyDebtDelta(
        debtId: Long,
        amount: Long,
        walletId: Long,
        txId: Long,
        dateMillis: Long,
        note: String
    ) {
        val debt = debtDao.getById(debtId) ?: return
        val newPaid = (debt.paidAmount + amount).coerceAtMost(debt.totalAmount)
        val newStatus = when {
            newPaid >= debt.totalAmount -> DebtStatus.PAID
            newPaid > 0L -> DebtStatus.PARTIAL
            else -> DebtStatus.UNPAID
        }
        debtDao.update(debt.copy(paidAmount = newPaid, status = newStatus))
        debtDao.insertPayment(
            DebtPaymentEntity(
                debtId = debtId,
                walletId = walletId,
                transactionId = txId,
                amount = amount,
                paymentDateMillis = dateMillis,
                note = note
            )
        )
    }

    private suspend fun reverseDebtDelta(debtId: Long, amount: Long) {
        val debt = debtDao.getById(debtId) ?: return
        val newPaid = (debt.paidAmount - amount).coerceAtLeast(0L)
        val newStatus = when {
            newPaid >= debt.totalAmount -> DebtStatus.PAID
            newPaid > 0L -> DebtStatus.PARTIAL
            else -> DebtStatus.UNPAID
        }
        debtDao.update(debt.copy(paidAmount = newPaid, status = newStatus))
    }

    // --- Wallets ---
    suspend fun getAllWallets(): List<WalletEntity> = withContext(Dispatchers.IO) {
        walletDao.getAll()
    }

    suspend fun insertWallet(name: String, type: WalletType, initialBalance: Long, colorHex: String): Long =
        withContext(Dispatchers.IO) {
            walletDao.insert(
                WalletEntity(
                    name = name.trim(),
                    type = type,
                    initialBalance = initialBalance,
                    currentBalance = initialBalance,
                    colorHex = colorHex,
                    isDefault = false
                )
            )
        }

    suspend fun updateWallet(wallet: WalletEntity) = withContext(Dispatchers.IO) {
        walletDao.update(wallet)
    }

    suspend fun deleteWallet(wallet: WalletEntity): Boolean = withContext(Dispatchers.IO) {
        val usedCount = transactionDao.countByWallet(wallet.id)
        if (usedCount > 0 || wallet.isDefault) {
            return@withContext false
        }
        walletDao.delete(wallet)
        true
    }

    // --- Categories ---
    suspend fun getAllCategories(): List<CategoryEntity> = withContext(Dispatchers.IO) {
        categoryDao.getAll()
    }

    suspend fun insertCategory(name: String, type: CategoryType, iconName: String, colorHex: String): Long =
        withContext(Dispatchers.IO) {
            categoryDao.insert(
                CategoryEntity(
                    name = name.trim(),
                    type = type,
                    iconName = iconName,
                    colorHex = colorHex,
                    isDefault = false
                )
            )
        }

    suspend fun updateCategory(category: CategoryEntity) = withContext(Dispatchers.IO) {
        categoryDao.update(category)
    }

    suspend fun getCategoryUsageCount(categoryId: Long): Int = withContext(Dispatchers.IO) {
        categoryDao.countTransactionsUsingCategory(categoryId)
    }

    suspend fun deleteCategorySafe(category: CategoryEntity, reassignToCategoryId: Long?) =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                val txCount = categoryDao.countTransactionsUsingCategory(category.id)
                if (txCount > 0) {
                    val targetId = reassignToCategoryId
                        ?: throw IllegalStateException("Kategori masih dipakai oleh $txCount transaksi. Pilih kategori pengganti.")
                    require(targetId != category.id) { "Kategori pengganti harus berbeda." }
                    transactionDao.reassignCategory(category.id, targetId)
                }
                categoryDao.delete(category)
            }
        }

    // --- Savings ---
    suspend fun insertSavingsGoal(goal: SavingsGoalEntity): Long = withContext(Dispatchers.IO) {
        savingsDao.insertGoal(goal)
    }

    suspend fun updateSavingsGoal(goal: SavingsGoalEntity) = withContext(Dispatchers.IO) {
        savingsDao.updateGoal(goal)
    }

    suspend fun deleteSavingsGoal(goal: SavingsGoalEntity) = withContext(Dispatchers.IO) {
        savingsDao.deleteGoal(goal)
    }

    suspend fun depositToSavings(goalId: Long, walletId: Long, amount: Long, note: String) =
        withContext(Dispatchers.IO) {
            require(amount > 0L) { "Nominal setoran harus lebih dari 0" }
            val goal = savingsDao.getGoalById(goalId)
                ?: throw IllegalStateException("Target tabungan tidak ditemukan")
            val tx = TransactionEntity(
                amount = amount,
                type = TransactionType.SAVINGS_DEPOSIT,
                walletId = walletId,
                savingsGoalId = goalId,
                dateMillis = DateRangeHelper.startOfDayMillis(java.time.LocalDate.now()),
                timeString = DateRangeHelper.currentTimeString(),
                note = note.ifBlank { "Setoran ke ${goal.name}" }
            )
            insertTransaction(tx)
        }

    suspend fun withdrawFromSavings(goalId: Long, walletId: Long, amount: Long, note: String) =
        withContext(Dispatchers.IO) {
            require(amount > 0L) { "Nominal penarikan harus lebih dari 0" }
            val goal = savingsDao.getGoalById(goalId)
                ?: throw IllegalStateException("Target tabungan tidak ditemukan")
            require(goal.currentAmount >= amount) {
                "Saldo tabungan tidak mencukupi untuk penarikan ini"
            }
            val tx = TransactionEntity(
                amount = amount,
                type = TransactionType.SAVINGS_WITHDRAWAL,
                walletId = walletId,
                savingsGoalId = goalId,
                dateMillis = DateRangeHelper.startOfDayMillis(java.time.LocalDate.now()),
                timeString = DateRangeHelper.currentTimeString(),
                note = note.ifBlank { "Penarikan dari ${goal.name}" }
            )
            insertTransaction(tx)
        }

    // --- Budgets ---
    suspend fun saveBudget(categoryId: Long, monthYear: String, limitAmount: Long) =
        withContext(Dispatchers.IO) {
            require(limitAmount > 0L) { "Batas anggaran harus lebih dari 0" }
            val existing = budgetDao.getByCategoryAndMonth(categoryId, monthYear)
            if (existing != null) {
                budgetDao.update(existing.copy(limitAmount = limitAmount))
            } else {
                budgetDao.insert(
                    BudgetEntity(
                        categoryId = categoryId,
                        monthYear = monthYear,
                        limitAmount = limitAmount
                    )
                )
            }
        }

    suspend fun deleteBudget(budget: BudgetEntity) = withContext(Dispatchers.IO) {
        budgetDao.delete(budget)
    }

    // --- Debts & Receivables ---
    suspend fun insertDebt(debt: DebtEntity): Long = withContext(Dispatchers.IO) {
        debtDao.insert(debt)
    }

    suspend fun updateDebt(debt: DebtEntity) = withContext(Dispatchers.IO) {
        val status = when {
            debt.paidAmount >= debt.totalAmount -> DebtStatus.PAID
            debt.paidAmount > 0L -> DebtStatus.PARTIAL
            else -> DebtStatus.UNPAID
        }
        debtDao.update(debt.copy(status = status))
    }

    suspend fun deleteDebt(debt: DebtEntity) = withContext(Dispatchers.IO) {
        debtDao.delete(debt)
    }

    suspend fun recordDebtPayment(
        debtId: Long,
        walletId: Long,
        amount: Long,
        note: String
    ) = withContext(Dispatchers.IO) {
        require(amount > 0L) { "Nominal pembayaran harus lebih dari 0" }
        val debt = debtDao.getById(debtId)
            ?: throw IllegalStateException("Data hutang/piutang tidak ditemukan")
        val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
        require(remaining > 0L) { "Hutang/piutang sudah lunas" }
        val effectiveAmount = amount.coerceAtMost(remaining)
        val txType = if (debt.type == DebtType.DEBT) {
            TransactionType.DEBT_PAYMENT
        } else {
            TransactionType.RECEIVABLE_COLLECTION
        }
        val tx = TransactionEntity(
            amount = effectiveAmount,
            type = txType,
            walletId = walletId,
            debtId = debtId,
            dateMillis = DateRangeHelper.startOfDayMillis(java.time.LocalDate.now()),
            timeString = DateRangeHelper.currentTimeString(),
            note = note.ifBlank {
                if (debt.type == DebtType.DEBT) "Cicilan hutang ke ${debt.partyName}"
                else "Penerimaan piutang dari ${debt.partyName}"
            }
        )
        insertTransaction(tx)
    }

    // --- Notifications ---
    suspend fun insertNotificationHistory(entity: NotificationHistoryEntity) =
        withContext(Dispatchers.IO) {
            notificationDao.insert(entity)
        }

    suspend fun markNotificationRecorded(id: Long) = withContext(Dispatchers.IO) {
        notificationDao.markRecorded(id)
    }

    suspend fun deleteNotificationById(id: Long) = withContext(Dispatchers.IO) {
        notificationDao.deleteById(id)
    }

    suspend fun clearAllNotifications() = withContext(Dispatchers.IO) {
        notificationDao.deleteAll()
    }

    // --- Settings ---
    suspend fun getOrCreateSettings(): AppSettingsEntity = withContext(Dispatchers.IO) {
        settingsDao.getSettings() ?: AppSettingsEntity().also { settingsDao.upsert(it) }
    }

    suspend fun updateSettings(settings: AppSettingsEntity) = withContext(Dispatchers.IO) {
        settingsDao.upsert(settings.copy(updatedAt = System.currentTimeMillis()))
    }

    // --- CSV Import & Export Helpers ---
    suspend fun getAllDisplayTransactions(): List<TransactionDisplayItem> =
        withContext(Dispatchers.IO) {
            val txs = transactionDao.getAll()
            val catMap = categoryDao.getAll().associateBy { it.id }
            val walletMap = walletDao.getAll().associateBy { it.id }
            txs.map { mapToDisplayItem(it, catMap, walletMap) }
        }

    suspend fun getAllExistingTransactionUuids(): Set<String> = withContext(Dispatchers.IO) {
        transactionDao.getAllUuids().toSet()
    }

    suspend fun getAllSavingsGoals(): List<SavingsGoalEntity> = withContext(Dispatchers.IO) {
        savingsDao.getAllGoals()
    }

    suspend fun importValidatedCsvRows(rows: List<CsvTransactionRow>): CsvImportSummary =
        withContext(Dispatchers.IO) {
            var imported = 0
            var duplicates = 0
            var failed = 0
            val errors = mutableListOf<String>()

            db.withTransaction {
                val wallets = walletDao.getAll().associateBy { it.name.lowercase() }.toMutableMap()
                val categories = categoryDao.getAll().toMutableList()

                for (row in rows) {
                    if (row.isDuplicate) {
                        duplicates++
                        continue
                    }
                    if (!row.isValid || row.type == null || row.amount == null) {
                        failed++
                        errors.add("Baris ${row.rowNumber}: ${row.errorMessage ?: "Data tidak valid"}")
                        continue
                    }
                    val dateMillis = DateRangeHelper.parseCsvDateMillis(row.dateString)
                    if (dateMillis == null) {
                        failed++
                        errors.add("Baris ${row.rowNumber}: Tanggal tidak valid")
                        continue
                    }
                    if (transactionDao.getByUuid(row.uuid) != null) {
                        duplicates++
                        continue
                    }

                    // Ensure wallet exists
                    val wallet = wallets[row.walletName.lowercase()] ?: run {
                        val newId = walletDao.insert(
                            WalletEntity(
                                name = row.walletName,
                                type = WalletType.CASH,
                                initialBalance = 0L,
                                currentBalance = 0L,
                                colorHex = "#0D9488",
                                isDefault = false
                            )
                        )
                        WalletEntity(
                            id = newId,
                            name = row.walletName,
                            type = WalletType.CASH,
                            initialBalance = 0L,
                            currentBalance = 0L,
                            colorHex = "#0D9488"
                        ).also { wallets[row.walletName.lowercase()] = it }
                    }

                    // Ensure target wallet if TRANSFER
                    var targetWalletId: Long? = null
                    if (row.type == TransactionType.TRANSFER) {
                        val target = wallets[row.targetWalletName.lowercase()] ?: run {
                            val newId = walletDao.insert(
                                WalletEntity(
                                    name = row.targetWalletName,
                                    type = WalletType.BANK,
                                    initialBalance = 0L,
                                    currentBalance = 0L,
                                    colorHex = "#3B82F6",
                                    isDefault = false
                                )
                            )
                            WalletEntity(
                                id = newId,
                                name = row.targetWalletName,
                                type = WalletType.BANK,
                                initialBalance = 0L,
                                currentBalance = 0L,
                                colorHex = "#3B82F6"
                            ).also { wallets[row.targetWalletName.lowercase()] = it }
                        }
                        targetWalletId = target.id
                    }

                    // Resolve category for INCOME / EXPENSE
                    var categoryId: Long? = null
                    if (row.type == TransactionType.INCOME || row.type == TransactionType.EXPENSE) {
                        val catType = if (row.type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                        val catName = row.categoryName.ifBlank { "Lainnya" }
                        val existingCat = categories.firstOrNull {
                            it.name.equals(catName, ignoreCase = true) && it.type == catType
                        }
                        categoryId = existingCat?.id ?: run {
                            val newCatId = categoryDao.insert(
                                CategoryEntity(
                                    name = catName,
                                    type = catType,
                                    iconName = "category",
                                    colorHex = "#0D9488",
                                    isDefault = false
                                )
                            )
                            categories.add(
                                CategoryEntity(
                                    id = newCatId,
                                    name = catName,
                                    type = catType,
                                    iconName = "category",
                                    colorHex = "#0D9488"
                                )
                            )
                            newCatId
                        }
                    }

                    val entity = TransactionEntity(
                        uuid = row.uuid,
                        amount = row.amount,
                        type = row.type,
                        categoryId = categoryId,
                        walletId = wallet.id,
                        targetWalletId = targetWalletId,
                        dateMillis = dateMillis,
                        timeString = row.timeString,
                        note = row.note
                    )
                    val txId = transactionDao.insert(entity)
                    applyFinancialEffects(entity.copy(id = txId))
                    imported++
                }
            }

            CsvImportSummary(
                totalRows = rows.size,
                importedCount = imported,
                duplicateCount = duplicates,
                failedCount = failed,
                errors = errors
            )
        }
}
