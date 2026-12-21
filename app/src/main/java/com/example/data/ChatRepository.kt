package com.example.data

import kotlinx.coroutines.flow.Flow

class ChatRepository(private val dao: ChatDao) {
    val messages: Flow<List<ChatEntity>> = dao.observeMessages()
    val profile: Flow<UserProfileEntity?> = dao.observeProfile()

    suspend fun addMessage(
        isUser: Boolean,
        text: String,
        emotion: Emotion,
        intent: String = "",
        latencyMicros: Long = 0L,
        precision: QuantPrecision = QuantPrecision.INT8
    ) {
        dao.insertMessage(
            ChatEntity(
                isUser = isUser,
                text = text,
                emotionName = emotion.name,
                intent = intent,
                latencyMicros = latencyMicros,
                precisionName = precision.shortName
            )
        )
        dao.pruneOldMessages()
    }

    suspend fun clearAll() {
        dao.clearMessages()
    }

    suspend fun getProfile(): UserProfileEntity {
        return dao.getProfileOnce() ?: UserProfileEntity().also { dao.upsertProfile(it) }
    }

    suspend fun recordInteraction(userNameUpdate: String? = null, affectionDelta: Int = 1) {
        val current = getProfile()
        val updated = current.copy(
            userName = if (!userNameUpdate.isNullOrBlank()) userNameUpdate else current.userName,
            totalInteractions = current.totalInteractions + 1,
            affectionPoints = (current.affectionPoints + affectionDelta).coerceAtMost(9999)
        )
        dao.upsertProfile(updated)
    }

    suspend fun saveFavoriteSong(songId: String) {
        val current = getProfile()
        dao.upsertProfile(current.copy(favoriteSongId = songId))
    }
}
