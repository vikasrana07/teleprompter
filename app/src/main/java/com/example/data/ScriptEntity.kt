package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scripts")
data class Script(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val content: String,
    val speed: Float = 25f,      // Scroll line speed modifier
    val fontSize: Float = 24f,   // Dynamic font size
    val isMirrored: Boolean = false, // True to reverse text horizontal mirroring
    val fontColor: String = "#FFFFFF", // Custom display text color
    val lastUpdated: Long = System.currentTimeMillis()
)
