package com.ArFinance.go.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ArFinance.go.data.database.entity.SavingsGoalEntity
import com.ArFinance.go.data.database.entity.SavingsHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingsDao {
    @Query("SELECT * FROM savings_goals ORDER BY createdAt DESC")
    fun observeAllGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY createdAt DESC")
    suspend fun getAllGoals(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id LIMIT 1")
    suspend fun getGoalById(id: Long): SavingsGoalEntity?

    @Query("SELECT COALESCE(SUM(currentAmount), 0) FROM savings_goals")
    fun observeTotalSavings(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGoal(goal: SavingsGoalEntity): Long

    @Update
    suspend fun updateGoal(goal: SavingsGoalEntity)

    @Query("UPDATE savings_goals SET currentAmount = currentAmount + :delta WHERE id = :goalId")
    suspend fun adjustGoalAmount(goalId: Long, delta: Long)

    @Delete
    suspend fun deleteGoal(goal: SavingsGoalEntity)

    @Query("SELECT * FROM savings_history WHERE goalId = :goalId ORDER BY timestamp DESC")
    fun observeHistoryForGoal(goalId: Long): Flow<List<SavingsHistoryEntity>>

    @Query("SELECT * FROM savings_history ORDER BY timestamp DESC")
    fun observeAllHistory(): Flow<List<SavingsHistoryEntity>>

    @Query("SELECT * FROM savings_history ORDER BY timestamp DESC")
    suspend fun getAllHistory(): List<SavingsHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertHistory(history: SavingsHistoryEntity): Long

    @Query("DELETE FROM savings_history WHERE transactionId = :transactionId")
    suspend fun deleteHistoryByTransactionId(transactionId: Long)
}
