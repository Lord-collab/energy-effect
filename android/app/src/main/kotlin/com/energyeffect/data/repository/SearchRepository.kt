package com.energyeffect.data.repository

import com.energyeffect.data.remote.EnergyApi
import com.energyeffect.shared.dto.SearchFacetsDto
import com.energyeffect.shared.dto.SearchResponseDto
import javax.inject.Inject
import javax.inject.Singleton

/** Поиск выполняется на сервере по индексу `question.search_vector`. */
@Singleton
class SearchRepository @Inject constructor(
    private val api: EnergyApi,
) {

    suspend fun search(
        query: String?,
        topicId: Int? = null,
        categoryId: Int? = null,
        questionType: String? = null,
        difficultyId: Int? = null,
        applianceId: Int? = null,
        savingActionId: Int? = null,
        tagCode: String? = null,
        limit: Int = 50,
        offset: Int = 0,
    ): SearchResponseDto = api.search(
        query = query,
        topicId = topicId,
        categoryId = categoryId,
        questionType = questionType,
        difficultyId = difficultyId,
        applianceId = applianceId,
        savingActionId = savingActionId,
        tagCode = tagCode,
        limit = limit,
        offset = offset,
    )

    suspend fun facets(): SearchFacetsDto = api.searchFacets()
}
