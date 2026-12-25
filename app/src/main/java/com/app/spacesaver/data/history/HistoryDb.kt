package com.app.spacesaver.data.history

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * One finished cleanup. Only what was confirmed removed is recorded (see `reconcile`), so a failed or
 * cancelled attempt never appears here. File names are not stored, only counts and sizes.
 */
@Entity(tableName = "cleanup_history")
data class CleanupRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    /** Name of the `CleanupSource` the files came from. */
    val source: String,
    val fileCount: Int,
    val bytes: Long,
    /** True when the files went to the system Trash, false when deleted for good. */
    val usedTrash: Boolean,
)

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(record: CleanupRecord)

    @Query("SELECT * FROM cleanup_history ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<CleanupRecord>>

    @Query("DELETE FROM cleanup_history")
    suspend fun clear()
}

@Database(entities = [CleanupRecord::class], version = 1, exportSchema = false)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun dao(): HistoryDao

    companion object {
        @Volatile private var instance: HistoryDatabase? = null

        fun get(context: Context): HistoryDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                HistoryDatabase::class.java,
                "history.db",
            ).build().also { instance = it }
        }
    }
}

class HistoryRepository(context: Context) {
    private val dao = HistoryDatabase.get(context).dao()

    val records: Flow<List<CleanupRecord>> = dao.observeAll()

    suspend fun add(source: String, fileCount: Int, bytes: Long, usedTrash: Boolean) {
        if (fileCount <= 0) return
        dao.insert(CleanupRecord(0, System.currentTimeMillis(), source, fileCount, bytes, usedTrash))
    }

    suspend fun clear() = dao.clear()
}
