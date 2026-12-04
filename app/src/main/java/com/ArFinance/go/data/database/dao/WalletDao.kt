package com.ArFinance.go.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ArFinance.go.data.database.entity.WalletEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY isDefault DESC, id ASC")
    fun observeAll(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY isDefault DESC, id ASC")
    suspend fun getAll(): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WalletEntity?

    @Query("SELECT * FROM wallets WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): WalletEntity?

    @Query("SELECT COALESCE(SUM(currentBalance), 0) FROM wallets")
    fun observeTotalBalance(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(wallet: WalletEntity): Long

    @Update
    suspend fun update(wallet: WalletEntity)

    @Query("UPDATE wallets SET currentBalance = currentBalance + :delta WHERE id = :walletId")
    suspend fun adjustBalance(walletId: Long, delta: Long)

    @Delete
    suspend fun delete(wallet: WalletEntity)
}
