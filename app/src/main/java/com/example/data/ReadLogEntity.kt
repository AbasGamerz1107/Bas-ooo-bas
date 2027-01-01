package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "read_logs")
data class ReadLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val modelName: String,
    val modelCode: String,
    val fileName: String,
    val smartKeyId: String,
    val hexBytes: String,
    val offsetHex: String,
    val conversionMode: String,
    val notes: String = "",
    val isSample: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)
