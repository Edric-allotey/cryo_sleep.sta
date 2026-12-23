package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ModProfileDao {
    @Query("SELECT * FROM mod_profiles ORDER BY id ASC")
    fun observeAll(): Flow<List<ModProfileEntity>>

    @Query("SELECT COUNT(*) FROM mod_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ModProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ModProfileEntity>)

    @Update
    suspend fun update(entity: ModProfileEntity)

    @Query("DELETE FROM mod_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DocReviewDao {
    @Query("SELECT * FROM doc_reviews")
    fun observeAll(): Flow<List<DocReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DocReviewEntity)
}

@Dao
interface ReportDao {
    @Query("SELECT * FROM diagnostic_reports ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DiagnosticReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DiagnosticReportEntity): Long

    @Query("DELETE FROM diagnostic_reports WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(
    entities = [ModProfileEntity::class, DocReviewEntity::class, DiagnosticReportEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ModProfileDao
    abstract fun docReviewDao(): DocReviewDao
    abstract fun reportDao(): ReportDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cryobag_windhawk.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
