package com.energyeffect.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class AssistantRequest(
    val question: String,
)

@Serializable
data class AssistantSourceDto(
    val questionId: Int,
    val text: String,
    val topicTitle: String? = null,
    val explanation: String? = null,
)

/** `answer` = null, если модель недоступна — тогда показываются только источники. */
@Serializable
data class AssistantResponse(
    val answer: String? = null,
    val action: String? = null,
    val sources: List<AssistantSourceDto> = emptyList(),
)
