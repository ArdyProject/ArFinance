package com.ArFinance.go.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ArFinance.go.data.database.entity.DebtEntity
import com.ArFinance.go.data.database.entity.DebtPaymentEntity
import com.ArFinance.go.models.DebtType
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY dueDateMillis ASC, createdAt DESC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE type = :type ORDER BY dueDateMillis ASC, createdAt DESC")
    fun observeByType(type: DebtType): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts ORDER BY dueDateMillis ASC")
    suspend fun getAll(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DebtEntity?

    @Query("SELECT * FROM debts WHERE status != 'PAID' AND reminderEnabled = 1 AND dueDateMillis <= :thresholdMillis")
    suspend fun getActiveDueDebts(thresholdMillis: Long): List<DebtEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(debt: DebtEntity): Long

    @Update
    suspend fun update(debt: DebtEntity)

    @Delete
    suspend fun delete(debt: DebtEntity)

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY paymentDateMillis DESC, createdAt DESC")
    fun observePaymentsForDebt(debtId: Long): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments ORDER BY paymentDateMillis DESC")
    suspend fun getAllPayments(): List<DebtPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: DebtPaymentEntity): Long

    @Query("DELETE FROM debt_payments WHERE transactionId = :transactionId")
    suspend fun deletePaymentByTransactionId(transactionId: Long)
}
