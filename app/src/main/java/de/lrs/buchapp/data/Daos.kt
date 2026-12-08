package de.lrs.buchapp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY COALESCE(lastReadAt, addedAt) DESC")
    fun observeAll(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun get(id: Long): Book?

    @Insert
    suspend fun insert(book: Book): Long

    @Query("UPDATE books SET position = :position, lastReadAt = :now WHERE id = :id")
    suspend fun updatePosition(id: Long, position: Int, now: Long)

    @Query("UPDATE books SET finishedAt = :now WHERE id = :id AND finishedAt IS NULL")
    suspend fun markFinished(id: Long, now: Long)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM books WHERE finishedAt IS NOT NULL")
    fun observeFinishedCount(): Flow<Int>
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY startedAt ASC")
    fun observeAll(): Flow<List<ReadingSession>>

    @Insert
    suspend fun insert(session: ReadingSession): Long
}
