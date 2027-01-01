package com.kshitiz.samachar24.di

import android.content.Context
import androidx.room.Room
import com.kshitiz.samachar24.data.local.NewsDb
import com.kshitiz.samachar24.util.SharedPrefManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
class DatabaseModule {

    @Singleton
    @Provides
    fun provideDatabase(@ApplicationContext appContext: Context) = Room.databaseBuilder(
        appContext,
        NewsDb::class.java,
        "news_db"
    )
        .addMigrations(NewsDb.MIGRATION_3_4)
        // Only pre-release schemas may be dropped; later versions need a real migration.
        .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1, 2)
        .build()

    @Singleton
    @Provides
    fun provideDao(db: NewsDb) = db.newsDao()

    @Singleton
    @Provides
    fun provideSharedPrefManager(@ApplicationContext appContext: Context) =
        SharedPrefManager(appContext)

    @Provides
    fun provideApplicationContext(@ApplicationContext appContext: Context) = appContext
}


