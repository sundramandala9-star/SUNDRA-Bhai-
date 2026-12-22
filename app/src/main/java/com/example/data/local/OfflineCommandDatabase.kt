package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "offline_command_logs")
data class OfflineCommandLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val commandText: String,
    val actionTaken: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface OfflineCommandDao {
    @Query("SELECT * FROM offline_command_logs ORDER BY timestamp DESC LIMIT 40")
    fun observeRecentLogs(): Flow<List<OfflineCommandLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: OfflineCommandLog)

    @Query("DELETE FROM offline_command_logs")
    suspend fun clearAll()
}

@Database(entities = [OfflineCommandLog::class], version = 1, exportSchema = false)
abstract class OfflineCommandDatabase : RoomDatabase() {
    abstract fun commandDao(): OfflineCommandDao

    companion object {
        @Volatile
        private var INSTANCE: OfflineCommandDatabase? = null

        fun getInstance(context: Context): OfflineCommandDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OfflineCommandDatabase::class.java,
                    "itachi_offline_commands.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class OfflineCommandRepository(private val dao: OfflineCommandDao) {
    val recentLogs: Flow<List<OfflineCommandLog>> = dao.observeRecentLogs()

    suspend fun record(commandText: String, actionTaken: String) {
        dao.insertLog(OfflineCommandLog(commandText = commandText, actionTaken = actionTaken))
    }

    suspend fun clear() {
        dao.clearAll()
    }
}
