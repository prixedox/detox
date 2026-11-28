package com.martin.detox

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: Kind,
    val name: String,
    /** When the user first quit; relapses after this start new attempts. */
    val startedAt: Long,
    /** How much was used per day before quitting, in [unit]s. */
    val perDay: Double,
    val unit: String,
    val costPerDay: Double,
    val reason: String,
)

@Entity(foreignKeys = [ForeignKey(Habit::class, ["id"], ["habitId"], onDelete = ForeignKey.CASCADE)], indices = [Index("habitId")])
data class Relapse(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val at: Long,
    val note: String,
)

@Entity(foreignKeys = [ForeignKey(Habit::class, ["id"], ["habitId"], onDelete = ForeignKey.CASCADE)], indices = [Index("habitId")])
data class Craving(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val at: Long,
    /** 1 (mild) to 5 (overwhelming). */
    val intensity: Int,
    val trigger: String?,
    val resisted: Boolean,
)

class Converters {
    @TypeConverter fun kindToString(k: Kind) = k.name
    @TypeConverter fun stringToKind(s: String) = Kind.valueOf(s)
}

@Dao
interface DetoxDao {
    @Query("SELECT * FROM Habit ORDER BY startedAt") fun habits(): Flow<List<Habit>>
    @Query("SELECT * FROM Habit WHERE id = :id") fun habit(id: Long): Flow<Habit?>
    @Query("SELECT * FROM Relapse ORDER BY at") fun allRelapses(): Flow<List<Relapse>>
    @Query("SELECT * FROM Relapse WHERE habitId = :id ORDER BY at") fun relapses(id: Long): Flow<List<Relapse>>
    @Query("SELECT * FROM Craving ORDER BY at") fun allCravings(): Flow<List<Craving>>
    @Query("SELECT * FROM Craving WHERE habitId = :id ORDER BY at") fun cravings(id: Long): Flow<List<Craving>>
    @Upsert suspend fun upsertHabit(h: Habit): Long
    @Delete suspend fun deleteHabit(h: Habit)
    @Insert suspend fun insertRelapse(r: Relapse)
    @Delete suspend fun deleteRelapse(r: Relapse)
    @Insert suspend fun insertCraving(c: Craving)
    @Delete suspend fun deleteCraving(c: Craving)
}

@Database(entities = [Habit::class, Relapse::class, Craving::class], version = 1)
@TypeConverters(Converters::class)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): DetoxDao

    companion object {
        @Volatile private var instance: AppDb? = null
        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "detox.db").build().also { instance = it }
        }
    }
}
