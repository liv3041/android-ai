package io.example.androidai

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "roasts")
data class SavedRoast(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val roast: String,
    val fix: String,
    val score: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface RoastDao {
    @Insert
    suspend fun insert(roast: SavedRoast)

    @Query("SELECT * FROM roasts ORDER BY id DESC LIMIT :count")
    suspend fun latest(count: Int): List<SavedRoast>

    @Query("SELECT * FROM roasts ORDER BY id DESC LIMIT :count")
    fun observeLatest(count: Int): Flow<List<SavedRoast>>

    /** Average over every saved roast, or null when there are none. */
    @Query("SELECT AVG(score) FROM roasts")
    fun observeAverageScore(): Flow<Double?>
}

@Database(entities = [SavedRoast::class], version = 1, exportSchema = false)
abstract class RoastDatabase : RoomDatabase() {
    abstract fun roastDao(): RoastDao
}
