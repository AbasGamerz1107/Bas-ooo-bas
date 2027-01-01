package com.example.data

import kotlinx.coroutines.flow.Flow

class ReadLogRepository(private val readLogDao: ReadLogDao) {
    val allLogs: Flow<List<ReadLogEntity>> = readLogDao.getAllLogs()

    suspend fun saveLog(log: ReadLogEntity) = readLogDao.insertLog(log)

    suspend fun deleteById(id: Int) = readLogDao.deleteLogById(id)

    suspend fun clearAll() = readLogDao.clearAllLogs()
}
