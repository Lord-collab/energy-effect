package com.energyeffect.shared.dto

import kotlinx.serialization.Serializable

/** Правильные варианты не отдаются — проверка на сервере. */
@Serializable
data class SearchResultDto(
    val questionId: Int,
    val questionType: String,
    val text: String,
    val explanation: String? = null,
    val categoryId: Int,
    val categoryTitle: String,
    val topicId: Int,
    val topicTitle: String,
    val difficultyId: Int,
    val difficultyLevel: Int,
    val difficultyTitle: String? = null,
    val basePoints: Int,
    val timeLimitSec: Int,
    val tagCodes: String? = null,
    val relevance: Double = 0.0,
)

@Serializable
data class SearchFiltersDto(
    val query: String? = null,
    val topicId: Int? = null,
    val categoryId: Int? = null,
    val questionType: String? = null,
    val difficultyId: Int? = null,
    val applianceId: Int? = null,
    val savingActionId: Int? = null,
    val tagCode: String? = null,
)

@Serializable
data class SearchResponseDto(
    val total: Int,
    val items: List<SearchResultDto> = emptyList(),
    val filters: SearchFiltersDto = SearchFiltersDto(),
)

@Serializable
data class DifficultyRefDto(
    val id: Int,
    val levelNo: Int,
    val title: String,
    val basePoints: Int,
)

@Serializable
data class ApplianceRefDto(
    val id: Int,
    val code: String,
    val title: String,
    val categoryTitle: String? = null,
)

@Serializable
data class SavingActionRefDto(
    val id: Int,
    val code: String,
    val title: String,
    val actionKind: String,
)

@Serializable
data class TagRefDto(
    val id: Int,
    val code: String,
    val title: String,
)

@Serializable
data class SearchFacetsDto(
    val categories: List<TopicCategoryDto> = emptyList(),
    val topics: List<TopicDto> = emptyList(),
    val questionTypes: List<String> = emptyList(),
    val difficulties: List<DifficultyRefDto> = emptyList(),
    val appliances: List<ApplianceRefDto> = emptyList(),
    val actions: List<SavingActionRefDto> = emptyList(),
    val tags: List<TagRefDto> = emptyList(),
)
