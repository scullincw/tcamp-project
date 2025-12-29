package com.scullincw.tcalendar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        EventEntity::class,
        ReminderEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun eventDao(): EventDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN sourceType INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE events ADD COLUMN icsUid TEXT")
                db.execSQL("ALTER TABLE events ADD COLUMN subscriptionId INTEGER")
                db.execSQL("ALTER TABLE events ADD COLUMN icsEtag TEXT")
                db.execSQL("ALTER TABLE events ADD COLUMN icsLastModified TEXT")

                db.execSQL("CREATE INDEX IF NOT EXISTS index_events_icsUid ON events(icsUid)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_events_subscriptionId ON events(subscriptionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_events_subscriptionId_icsUid ON events(subscriptionId, icsUid)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tcalendar.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }

        fun create(context: Context): AppDatabase = getInstance(context)
    }
}


