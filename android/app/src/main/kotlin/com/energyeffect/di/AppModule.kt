package com.energyeffect.di

import android.content.Context
import androidx.room.Room
import com.energyeffect.BuildConfig
import com.energyeffect.data.local.AppDatabase
import com.energyeffect.data.local.CatalogDao
import com.energyeffect.data.local.NotificationDao
import com.energyeffect.data.local.QuizDao
import com.energyeffect.data.prefs.SessionStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideHttpClient(session: SessionStore): HttpClient = buildApiHttpClient(
        engine = OkHttp.create(),
        baseUrl = BuildConfig.API_BASE_URL,
        tokenProvider = { session.token() },
        installLogging = BuildConfig.DEBUG,
    )

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "energy_effect.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideCatalogDao(database: AppDatabase): CatalogDao = database.catalogDao()

    @Provides
    fun provideQuizDao(database: AppDatabase): QuizDao = database.quizDao()

    @Provides
    fun provideNotificationDao(database: AppDatabase): NotificationDao = database.notificationDao()
}
