package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadLogDao {
    @Query("SELECT * FROM read_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<ReadLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ReadLogEntity)

    @Query("DELETE FROM read_logs WHERE id = :id")
    suspend fun deleteLogById(id: Int)

    @Query("DELETE FROM read_logs")
    suspend fun clearAllLogs()
}
