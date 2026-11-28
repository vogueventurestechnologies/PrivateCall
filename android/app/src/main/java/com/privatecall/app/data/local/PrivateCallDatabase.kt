package com.privatecall.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.privatecall.app.data.local.dao.CallScreeningLogDao
import com.privatecall.app.data.local.dao.RecordingDao
import com.privatecall.app.data.local.entity.CallScreeningLogEntity
import com.privatecall.app.data.local.entity.RecordingEntity

@Database(
    entities = [RecordingEntity::class, CallScreeningLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PrivateCallDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun callScreeningLogDao(): CallScreeningLogDao

    companion object {
        @Volatile
        private var INSTANCE: PrivateCallDatabase? = null

        fun getInstance(context: Context): PrivateCallDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    PrivateCallDatabase::class.java,
                    "privatecall_local.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
