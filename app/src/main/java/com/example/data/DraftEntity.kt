package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Lightweight Room metadata row for a locally auto-saved drawing draft.
 * Heavy stroke/layer JSON payloads and PNG thumbnails live under context.filesDir/drafts/
 * to avoid SQLite CursorWindow limits on large multi-layer artworks.
 */
@Entity(tableName = "drawing_drafts")
data class DraftEntity(
  @PrimaryKey val id: String,
  val title: String,
  val canvasName: String,
  val canvasWidth: Float,
  val canvasHeight: Float,
  val layerCount: Int,
  val strokeCount: Int,
  val thumbnailPath: String?,
  val payloadPath: String,
  val updatedAtMs: Long
)
