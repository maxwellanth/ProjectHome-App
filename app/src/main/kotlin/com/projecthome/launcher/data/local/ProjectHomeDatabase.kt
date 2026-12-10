package com.projecthome.launcher.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    ProjectEntity::class,
    PhaseEntity::class,
    WorkItemEntity::class,
    RoadblockEntity::class,
    CustomWidgetEntity::class,
    AgentMessageEntity::class,
    PinnedAppEntity::class,
    FrictionAppEntity::class
  ],
  version = 1,
  exportSchema = false
)
abstract class ProjectHomeDatabase : RoomDatabase() {
  abstract fun projectDao(): ProjectDao

  companion object {
    @Volatile
    private var INSTANCE: ProjectHomeDatabase? = null

    fun getInstance(context: Context): ProjectHomeDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          ProjectHomeDatabase::class.java,
          "projecthome.db"
        )
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
