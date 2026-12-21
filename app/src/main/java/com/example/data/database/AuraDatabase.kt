package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [ProjectEntity::class], version = 2, exportSchema = false)
@TypeConverters(ProjectTypeConverters::class)
abstract class AuraDatabase : RoomDatabase() {
  abstract fun projectDao(): ProjectDao

  companion object {
    @Volatile
    private var INSTANCE: AuraDatabase? = null

    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE projects ADD COLUMN customAspectLabel TEXT")
        db.execSQL("ALTER TABLE projects ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE projects ADD COLUMN overlays TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE projects ADD COLUMN tracks TEXT NOT NULL DEFAULT '[]'")
      }
    }

    fun getDatabase(context: Context): AuraDatabase {
      return INSTANCE ?: synchronized(this) {
        val instance = Room.databaseBuilder(
          context.applicationContext,
          AuraDatabase::class.java,
          "aura_studio.db"
        )
          .addMigrations(MIGRATION_1_2)
          .build()
        INSTANCE = instance
        instance
      }
    }
  }
}
