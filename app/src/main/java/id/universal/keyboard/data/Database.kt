package id.universal.keyboard.data

import android.content.Context
import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import id.universal.keyboard.core.TextIntegrity
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "clipboard", indices = [Index(value = ["sha256"], unique = true), Index(value = ["createdAt"])])
data class ClipboardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val sha256: String,
    val byteSize: Int,
    val charCount: Int,
    val wordCount: Int,
    val category: String = "Umum",
    val pinned: Boolean = false,
    val favorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        fun fromText(text: String, title: String? = null, category: String = "Umum"): ClipboardEntity =
            ClipboardEntity(
                title = title?.takeIf { it.isNotBlank() }
                    ?: text.lineSequence().firstOrNull { it.isNotBlank() }?.take(60)
                    ?: "Tanpa judul",
                body = text,
                sha256 = TextIntegrity.sha256(text),
                byteSize = TextIntegrity.byteSize(text),
                charCount = TextIntegrity.charCount(text),
                wordCount = TextIntegrity.wordCount(text),
                category = category,
            )
    }
}

@Entity(tableName = "macros")
data class MacroEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val body: String,
    val category: String = "Umum",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "shortcuts")
data class ShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trigger: String,
    val expansion: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface ClipboardDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: ClipboardEntity): Long

    @Update
    suspend fun update(item: ClipboardEntity)

    @Query("SELECT * FROM clipboard WHERE sha256 = :sha LIMIT 1")
    suspend fun byHash(sha: String): ClipboardEntity?

    @Query("SELECT * FROM clipboard WHERE id = :id")
    suspend fun byId(id: Long): ClipboardEntity?

    @Query(
        """SELECT * FROM clipboard
           WHERE (:query = '' OR title LIKE '%' || :query || '%' OR body LIKE '%' || :query || '%')
             AND (:category = '' OR category = :category)
           ORDER BY pinned DESC, favorite DESC, updatedAt DESC"""
    )
    fun paging(query: String, category: String): PagingSource<Int, ClipboardEntity>

    @Query("SELECT * FROM clipboard ORDER BY pinned DESC, updatedAt DESC LIMIT :limit")
    fun recent(limit: Int = 50): Flow<List<ClipboardEntity>>

    @Query("SELECT DISTINCT category FROM clipboard ORDER BY category")
    fun categories(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM clipboard")
    fun count(): Flow<Int>

    @Query("SELECT COALESCE(SUM(byteSize),0) FROM clipboard")
    fun totalBytes(): Flow<Long>

    @Query("DELETE FROM clipboard WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM clipboard WHERE pinned = 0")
    suspend fun clearUnpinned()

    @Query("SELECT * FROM clipboard ORDER BY updatedAt DESC")
    suspend fun allForExport(): List<ClipboardEntity>
}

@Dao
interface MacroDao {
    @Insert suspend fun insert(item: MacroEntity): Long
    @Update suspend fun update(item: MacroEntity)
    @Query("DELETE FROM macros WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM macros ORDER BY name") fun all(): Flow<List<MacroEntity>>
    @Query("SELECT * FROM macros ORDER BY name") suspend fun allForExport(): List<MacroEntity>
}

@Dao
interface ShortcutDao {
    @Insert suspend fun insert(item: ShortcutEntity): Long
    @Update suspend fun update(item: ShortcutEntity)
    @Query("DELETE FROM shortcuts WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM shortcuts ORDER BY trigger") fun all(): Flow<List<ShortcutEntity>>
}

@Database(
    entities = [ClipboardEntity::class, MacroEntity::class, ShortcutEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun clipboard(): ClipboardDao
    abstract fun macros(): MacroDao
    abstract fun shortcuts(): ShortcutDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, "universal-keyboard.db",
            ).build().also { instance = it }
        }
    }
}
