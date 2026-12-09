package com.energyeffect.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {

    @Query("SELECT * FROM cached_category ORDER BY id")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM cached_topic WHERE categoryId = :categoryId ORDER BY title")
    fun observeTopics(categoryId: Int): Flow<List<TopicEntity>>

    @Query("SELECT * FROM cached_appliance ORDER BY categoryTitle, title")
    fun observeAppliances(): Flow<List<ApplianceEntity>>

    @Query("SELECT * FROM cached_energy_class ORDER BY ordinal")
    fun observeEnergyClasses(): Flow<List<EnergyClassEntity>>

    @Query("SELECT * FROM cached_saving_action ORDER BY title")
    fun observeSavingActions(): Flow<List<SavingActionEntity>>

    @Query("SELECT * FROM cached_room ORDER BY levelNo")
    fun observeRooms(): Flow<List<RoomEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopics(items: List<TopicEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppliances(items: List<ApplianceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEnergyClasses(items: List<EnergyClassEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingActions(items: List<SavingActionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRooms(items: List<RoomEntity>)

    @Query("DELETE FROM cached_topic")
    suspend fun clearTopics()

    @Query("DELETE FROM cached_room")
    suspend fun clearRooms()

    /** Полная замена справочников одной транзакцией, чтобы не было «дыр». */
    @Transaction
    suspend fun replaceCatalog(
        categories: List<CategoryEntity>,
        topics: List<TopicEntity>,
        appliances: List<ApplianceEntity>,
        energyClasses: List<EnergyClassEntity>,
        savingActions: List<SavingActionEntity>,
        rooms: List<RoomEntity>,
    ) {
        insertCategories(categories)
        clearTopics()
        insertTopics(topics)
        insertAppliances(appliances)
        insertEnergyClasses(energyClasses)
        insertSavingActions(savingActions)
        clearRooms()
        insertRooms(rooms)
    }
}

@Dao
interface QuizDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestions(items: List<QuestionEntity>)

    @Query("SELECT * FROM cached_question WHERE id IN (:ids)")
    suspend fun questionsByIds(ids: List<Int>): List<QuestionEntity>

    @Query("SELECT * FROM cached_question WHERE id = :id")
    suspend fun question(id: Int): QuestionEntity?

    @Query("DELETE FROM cached_question WHERE id NOT IN (:keepIds)")
    suspend fun deleteQuestionsExcept(keepIds: List<Int>)

    // --- Очередь ответов, отправленных без сети ---

    @Insert
    suspend fun enqueueAnswer(answer: PendingAnswerEntity)

    @Query("SELECT * FROM pending_answer ORDER BY id")
    suspend fun pendingAnswers(): List<PendingAnswerEntity>

    @Query("SELECT COUNT(*) FROM pending_answer")
    fun observePendingCount(): Flow<Int>

    @Query("DELETE FROM pending_answer WHERE id IN (:ids)")
    suspend fun removePending(ids: List<Long>)

    @Query("DELETE FROM pending_answer")
    suspend fun clearPending()
}

@Dao
interface NotificationDao {

    @Query("SELECT * FROM cached_notification WHERE playerId = :playerId ORDER BY isRead, createdAt DESC, id DESC")
    fun observeNotifications(playerId: Long): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM cached_notification WHERE playerId = :playerId AND isRead = 0")
    fun observeUnreadCount(playerId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(items: List<NotificationEntity>)

    @Query("UPDATE cached_notification SET isRead = 1 WHERE id = :id AND playerId = :playerId")
    suspend fun markRead(id: Long, playerId: Long)

    @Query("UPDATE cached_notification SET isRead = 1 WHERE playerId = :playerId")
    suspend fun markAllRead(playerId: Long)

    @Query("DELETE FROM cached_notification WHERE playerId = :playerId")
    suspend fun clear(playerId: Long)

    @Query("DELETE FROM cached_notification")
    suspend fun clearAll()
}
