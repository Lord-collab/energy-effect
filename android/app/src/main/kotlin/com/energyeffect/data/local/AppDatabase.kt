package com.energyeffect.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/** Локальный кэш; при изменении схемы пересоздаётся (fallbackToDestructiveMigration). */
@Database(
    entities = [
        CategoryEntity::class,
        TopicEntity::class,
        QuestionEntity::class,
        ApplianceEntity::class,
        EnergyClassEntity::class,
        SavingActionEntity::class,
        RoomEntity::class,
        NotificationEntity::class,
        PendingAnswerEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun catalogDao(): CatalogDao

    abstract fun quizDao(): QuizDao

    abstract fun notificationDao(): NotificationDao
}
