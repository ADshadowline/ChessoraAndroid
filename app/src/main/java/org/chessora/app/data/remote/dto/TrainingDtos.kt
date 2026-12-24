package org.chessora.app.data.remote.dto

import kotlinx.serialization.Serializable

/** Specchio di Chessora.Contracts.Training (api/training/...): sincronizzazione
 * dell'allenamento e analisi condivise delle partite online - vedi training/TrainingSync.kt. */
@Serializable
data class TrainingItemDto(val key: String, val data: String, val updatedAt: String? = null)

@Serializable
data class TrainingSyncDto(
    val games: List<TrainingItemDto> = emptyList(),
    val exercises: List<TrainingItemDto> = emptyList(),
    val serverTime: String,
)

@Serializable
data class TrainingUploadItem(val key: String, val data: String)

@Serializable
data class TrainingUploadRequest(val idPlayer: Int, val games: List<TrainingUploadItem>, val exercises: List<TrainingUploadItem>)

@Serializable
data class SharedAnalysisDto(val key: String, val depth: Int, val data: String)

@Serializable
data class SharedLookupRequest(val idPlayer: Int, val keys: List<String>, val minDepth: Int)

@Serializable
data class SharedUploadRequest(val idPlayer: Int, val items: List<SharedAnalysisDto>)
