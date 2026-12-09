package com.energyeffect.data.repository

import com.energyeffect.data.local.ApplianceEntity
import com.energyeffect.data.local.CatalogDao
import com.energyeffect.data.local.CategoryEntity
import com.energyeffect.data.local.EnergyClassEntity
import com.energyeffect.data.local.RoomEntity
import com.energyeffect.data.local.SavingActionEntity
import com.energyeffect.data.local.TopicEntity
import com.energyeffect.data.remote.EnergyApi
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/** Справочники: сначала кэш из Room, затем обновление с сервера. */
@Singleton
class CatalogRepository @Inject constructor(
    private val api: EnergyApi,
    private val dao: CatalogDao,
) {

    val categories: Flow<List<CategoryEntity>> = dao.observeCategories()

    val appliances: Flow<List<ApplianceEntity>> = dao.observeAppliances()

    val energyClasses: Flow<List<EnergyClassEntity>> = dao.observeEnergyClasses()

    val savingActions: Flow<List<SavingActionEntity>> = dao.observeSavingActions()

    val rooms: Flow<List<RoomEntity>> = dao.observeRooms()

    fun topics(categoryId: Int): Flow<List<TopicEntity>> = dao.observeTopics(categoryId)

    suspend fun refresh() {
        val categories = api.categories().map {
            CategoryEntity(it.id, it.code, it.title, it.icon, it.questionCount)
        }
        val topics = categories.flatMap { category ->
            api.topics(category.id).map {
                TopicEntity(it.id, it.categoryId, it.code, it.title)
            }
        }
        val appliances = api.appliances().map {
            ApplianceEntity(
                id = it.id,
                code = it.code,
                title = it.title,
                categoryTitle = it.categoryTitle,
                energyClassCode = it.energyClassCode,
                powerWatts = it.powerWatts,
                dailyHours = it.dailyHours,
                standbyWatts = it.standbyWatts,
                priceRub = it.priceRub,
                kwhPerYear = it.kwhPerYear,
            )
        }
        val energyClasses = api.energyClasses().map {
            EnergyClassEntity(
                id = it.id,
                code = it.code,
                ordinal = it.ordinal,
                title = it.title,
                description = it.description,
                colorHex = it.colorHex,
                refRatio = it.refRatio,
                applianceCount = it.applianceCount,
            )
        }
        val actions = api.savingActions().map {
            SavingActionEntity(
                id = it.id,
                code = it.code,
                actionKind = it.actionKind,
                title = it.title,
                description = it.description,
                comfortCost = it.comfortCost,
                costRub = it.costRub,
                paybackNote = it.paybackNote,
                applianceCount = it.applianceCount,
            )
        }
        val rooms = api.rooms().map {
            RoomEntity(
                id = it.id,
                code = it.code,
                title = it.title,
                description = it.description,
                levelNo = it.levelNo,
                roomTypeTitle = it.roomTypeTitle,
                budgetRub = it.budgetRub,
                targetSavingPct = it.targetSavingPct,
                applianceCount = it.applianceCount,
            )
        }

        dao.replaceCatalog(categories, topics, appliances, energyClasses, actions, rooms)
    }
}
