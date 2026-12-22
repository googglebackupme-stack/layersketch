package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DraftDao {
  @Query("SELECT * FROM drawing_drafts ORDER BY updatedAtMs DESC")
  fun observeAllDrafts(): Flow<List<DraftEntity>>

  @Query("SELECT * FROM drawing_drafts WHERE id = :id LIMIT 1")
  suspend fun getDraftById(id: String): DraftEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDraft(draft: DraftEntity)

  @Query("DELETE FROM drawing_drafts WHERE id = :id")
  suspend fun deleteDraftById(id: String)
}
