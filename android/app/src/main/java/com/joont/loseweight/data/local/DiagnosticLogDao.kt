package com.joont.loseweight.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface DiagnosticLogDao {
    @Insert
    suspend fun insert(entity: DiagnosticLogEntity): Long

    @Query("SELECT COUNT(*) FROM diagnostic_log")
    suspend fun count(): Int

    @Query(
        """
        SELECT * FROM diagnostic_log
        WHERE created_at_millis >= :cutoffMillis
        ORDER BY created_at_millis ASC, id ASC
        """,
    )
    suspend fun listSince(cutoffMillis: Long): List<DiagnosticLogEntity>

    @Query("DELETE FROM diagnostic_log WHERE created_at_millis < :cutoffMillis")
    suspend fun pruneBefore(cutoffMillis: Long): Int

    @Query(
        """
        DELETE FROM diagnostic_log
        WHERE id NOT IN (
            SELECT id FROM diagnostic_log
            ORDER BY created_at_millis DESC, id DESC
            LIMIT :maxRows
        )
        """,
    )
    suspend fun trimToNewest(maxRows: Int): Int

    @Query("DELETE FROM diagnostic_log")
    suspend fun clearAll()
}
