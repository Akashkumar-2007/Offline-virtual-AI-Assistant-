package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val emotionName: String,
    val intent: String,
    val latencyMicros: Long,
    val precisionName: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val userName: String = "",
    val favoriteSongId: String = "starlight_bounce",
    val totalInteractions: Int = 0,
    val affectionPoints: Int = 10
)
