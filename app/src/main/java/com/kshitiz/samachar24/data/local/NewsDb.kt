package com.kshitiz.samachar24.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kshitiz.samachar24.data.local.dao.NewsDao
import com.kshitiz.samachar24.data.local.entity.Bookmark
import com.kshitiz.samachar24.data.local.entity.NewsItem

@Database(entities = [NewsItem::class, Bookmark::class], version = 4, exportSchema = true)
abstract class NewsDb : RoomDatabase() {
    abstract fun newsDao(): NewsDao

    companion object {
        /** Adds the bookmarks table. Bookmark IDs are imported from preferences by NewsRepository. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmarks` " +
                        "(`articleId` TEXT NOT NULL, `savedAt` INTEGER NOT NULL, PRIMARY KEY(`articleId`))"
                )
            }
        }
    }
}
