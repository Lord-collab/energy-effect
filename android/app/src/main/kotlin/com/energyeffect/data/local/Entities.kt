package com.energyeffect.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Локальный кэш для offline-first; ответы без сети копятся в `pending_answer`. */

@Entity(tableName = "cached_category")
data class CategoryEntity(
    @PrimaryKey val id: Int,
    val code: String,
    val title: String,
    val icon: String?,
    val questionCount: Int,
)

@Entity(tableName = "cached_topic")
data class TopicEntity(
    @PrimaryKey val id: Int,
    val categoryId: Int,
    val code: String,
    val title: String,
)

/** Правильный вариант в кэш не попадает: сервер его не отдаёт. */
@Entity(tableName = "cached_question")
data class QuestionEntity(
    @PrimaryKey val id: Int,
    val questionType: String,
    val text: String,
    val explanation: String?,
    val categoryTitle: String,
    val topicTitle: String,
    val difficultyLevel: Int,
    val basePoints: Int,
    val timeLimitSec: Int,
    val optionsJson: String,
    val cachedAt: Long,
)

@Entity(tableName = "cached_appliance")
data class ApplianceEntity(
    @PrimaryKey val id: Int,
    val code: String,
    val title: String,
    val categoryTitle: String,
    val energyClassCode: String?,
    val powerWatts: Double,
    val dailyHours: Double,
    val standbyWatts: Double,
    val priceRub: Double?,
    val kwhPerYear: Double,
)

@Entity(tableName = "cached_energy_class")
data class EnergyClassEntity(
    @PrimaryKey val id: Int,
    val code: String,
    val ordinal: Int,
    val title: String,
    val description: String?,
    val colorHex: String?,
    val refRatio: Double,
    val applianceCount: Int,
)

@Entity(tableName = "cached_saving_action")
data class SavingActionEntity(
    @PrimaryKey val id: Int,
    val code: String,
    val actionKind: String,
    val title: String,
    val description: String?,
    val comfortCost: Int,
    val costRub: Double,
    val paybackNote: String?,
    val applianceCount: Int,
)

@Entity(tableName = "cached_room")
data class RoomEntity(
    @PrimaryKey val id: Int,
    val code: String,
    val title: String,
    val description: String?,
    val levelNo: Int,
    val roomTypeTitle: String,
    val budgetRub: Double,
    val targetSavingPct: Double,
    val applianceCount: Int,
)

@Entity(
    tableName = "cached_notification",
    indices = [Index(value = ["playerId"])]
)
data class NotificationEntity(
    @PrimaryKey val id: Long,
    val playerId: Long,
    val kind: String,
    val title: String,
    val body: String?,
    val relatedId: Long?,
    val isRead: Boolean,
    val createdAt: String?,
    val ageDays: Int,
)

@Entity(tableName = "pending_answer")
data class PendingAnswerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val questionId: Int,
    val selectedOptionIds: String,
    val numericGiven: Double?,
    val responseMs: Int,
    val jokerUsed: String,
    val createdAt: Long,
)
