package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.model.AspectRatio
import com.example.core.model.AudioClip
import com.example.core.model.OverlayItem
import com.example.core.model.Project
import com.example.core.model.TextLayer
import com.example.core.model.TrackMeta
import com.example.core.model.VideoClip

@Entity(tableName = "projects")
data class ProjectEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0L,
  val name: String,
  val createdAt: Long = System.currentTimeMillis(),
  val lastModifiedAt: Long = System.currentTimeMillis(),
  val aspectRatio: AspectRatio = AspectRatio.RATIO_9_16,
  val resolutionWidth: Int = 1080,
  val resolutionHeight: Int = 1920,
  val customAspectLabel: String? = null,
  val targetFps: Int = 30,
  val isFavorite: Boolean = false,
  val videoClips: List<VideoClip> = emptyList(),
  val audioClips: List<AudioClip> = emptyList(),
  val textLayers: List<TextLayer> = emptyList(),
  val overlays: List<OverlayItem> = emptyList(),
  val tracks: List<TrackMeta> = Project.defaultTracks(),
  val thumbnailUri: String? = null
) {
  fun toDomain(): Project = Project(
    id = id,
    name = name,
    createdAt = createdAt,
    lastModifiedAt = lastModifiedAt,
    aspectRatio = aspectRatio,
    resolutionWidth = resolutionWidth,
    resolutionHeight = resolutionHeight,
    customAspectLabel = customAspectLabel,
    targetFps = targetFps,
    isFavorite = isFavorite,
    videoClips = videoClips,
    audioClips = audioClips,
    textLayers = textLayers,
    overlays = overlays,
    tracks = tracks.ifEmpty { Project.defaultTracks() },
    thumbnailUri = thumbnailUri
  )

  companion object {
    fun fromDomain(project: Project): ProjectEntity = ProjectEntity(
      id = project.id,
      name = project.name,
      createdAt = project.createdAt,
      lastModifiedAt = project.lastModifiedAt,
      aspectRatio = project.aspectRatio,
      resolutionWidth = project.resolutionWidth,
      resolutionHeight = project.resolutionHeight,
      customAspectLabel = project.customAspectLabel,
      targetFps = project.targetFps,
      isFavorite = project.isFavorite,
      videoClips = project.videoClips,
      audioClips = project.audioClips,
      textLayers = project.textLayers,
      overlays = project.overlays,
      tracks = project.tracks,
      thumbnailUri = project.thumbnailUri
    )
  }
}
