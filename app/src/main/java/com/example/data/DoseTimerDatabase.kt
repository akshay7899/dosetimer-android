package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class DoseStatusConverters {
  @TypeConverter
  fun fromDoseStatus(value: DoseStatus): String = value.name

  @TypeConverter
  fun toDoseStatus(value: String): DoseStatus =
    runCatching { DoseStatus.valueOf(value) }.getOrDefault(DoseStatus.GIVEN)
}

@Database(
  entities = [Medicine::class, DoseRecord::class, PendingAlarmState::class],
  version = 1,
  exportSchema = false
)
@TypeConverters(DoseStatusConverters::class)
abstract class DoseTimerDatabase : RoomDatabase() {
  abstract fun doseTimerDao(): DoseTimerDao

  companion object {
    @Volatile
    private var INSTANCE: DoseTimerDatabase? = null

    fun getInstance(context: Context): DoseTimerDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          DoseTimerDatabase::class.java,
          "dosetimer.db"
        )
          .fallbackToDestructiveMigration(dropAllTables = false)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
