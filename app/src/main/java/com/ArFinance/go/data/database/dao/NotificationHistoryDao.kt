package com.ArFinance.go.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ArFinance.go.data.database.entity.NotificationHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationHistoryDao {
    @Query("SELECT * FROM notification_history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<NotificationHistoryEntity>>

    @Query(
        "SELECT * FROM notification_history WHERE " +
            "appName LIKE '%' || :query || '%' OR " +
            "title LIKE '%' || :query || '%' OR " +
            "content LIKE '%' || :query || '%' " +
            "ORDER BY timestamp DESC"
    )
    fun search(query: String): Flow<List<NotificationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: NotificationHistoryEntity): Long

    @Query("UPDATE notification_history SET isRecorded = 1 WHERE id = :id")
    suspend fun markRecorded(id: Long)

    @Query("DELETE FROM notification_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notification_history")
    suspend fun deleteAll()
}
