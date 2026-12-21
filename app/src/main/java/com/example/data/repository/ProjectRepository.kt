package com.example.data.repository

import com.example.core.model.AspectRatio
import com.example.core.model.AudioClip
import com.example.core.model.ColorGrading
import com.example.core.model.FilterType
import com.example.core.model.Project
import com.example.core.model.TextAnimType
import com.example.core.model.TextLayer
import com.example.core.model.TransitionType
import com.example.core.model.VideoClip
import com.example.core.model.VideoEffectItem
import com.example.core.model.VideoEffectType
import com.example.data.database.ProjectDao
import com.example.data.database.ProjectEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProjectRepository(private val projectDao: ProjectDao) {

  val allProjects: Flow<List<Project>> = projectDao.getAllProjects().map { list ->
    list.map { it.toDomain() }
  }

  suspend fun getProjectById(id: Long): Project? {
    return projectDao.getProjectById(id)?.toDomain()
  }

  suspend fun getProjectCount(): Int {
    return projectDao.getProjectCount()
  }

  suspend fun saveProject(project: Project): Long {
    val entity = ProjectEntity.fromDomain(
      project.copy(lastModifiedAt = System.currentTimeMillis())
    )
    return projectDao.insertProject(entity)
  }

  suspend fun deleteProject(id: Long) {
    projectDao.deleteProjectById(id)
  }

  suspend fun renameProject(id: Long, newName: String) {
    projectDao.renameProject(id, newName)
  }

  suspend fun setFavorite(id: Long, isFavorite: Boolean) {
    projectDao.setFavorite(id, isFavorite)
  }

  suspend fun duplicateProject(project: Project): Long {
    val duplicated = project.copy(
      id = 0L,
      name = "${project.name} (Copy)",
      createdAt = System.currentTimeMillis(),
      lastModifiedAt = System.currentTimeMillis()
    )
    return saveProject(duplicated)
  }

  suspend fun seedInitialProjectsIfEmpty() {
    if (projectDao.getProjectCount() > 0) return

    val sample1 = Project(
      name = "Neon Tokyo Drift",
      aspectRatio = AspectRatio.RATIO_9_16,
      resolutionWidth = 1080,
      resolutionHeight = 1920,
      targetFps = 60,
      isFavorite = true,
      videoClips = listOf(
        VideoClip(
          id = "clip_cyber_1",
          uri = "sample://video_neon_city",
          title = "Shibuya Rain Reflections",
          sourceDurationMs = 7000L,
          trimStartMs = 0L,
          trimEndMs = 5500L,
          speed = 1.0f,
          filterType = FilterType.CYBERPUNK,
          contrast = 1.2f,
          saturation = 1.3f,
          colorGrading = ColorGrading(contrast = 1.2f, saturation = 1.3f, vibrance = 0.25f, vignette = 0.3f),
          effects = listOf(VideoEffectItem(type = VideoEffectType.CINEMATIC_HALO, intensity = 0.45f)),
          transitionType = TransitionType.CROSSFADE,
          transitionDurationMs = 350L
        ),
        VideoClip(
          id = "clip_cyber_2",
          uri = "sample://video_speed_racer",
          title = "Expressway Night Blur",
          sourceDurationMs = 8000L,
          trimStartMs = 1000L,
          trimEndMs = 6000L,
          speed = 1.5f,
          filterType = FilterType.CINEMATIC_TEAL,
          temperature = -0.2f,
          vignette = 0.4f,
          colorGrading = ColorGrading(temperature = -0.2f, vignette = 0.4f, highlights = 0.15f),
          transitionType = TransitionType.ZOOM_IN,
          transitionDurationMs = 400L
        )
      ),
      audioClips = listOf(
        AudioClip(
          id = "audio_cyber_beat",
          uri = "stock://music_cyber_drift",
          title = "Midnight Pulse (Master)",
          sourceDurationMs = 24000L,
          trimStartMs = 0L,
          trimEndMs = 9500L,
          timelineStartMs = 0L,
          volume = 0.85f,
          fadeInMs = 400L,
          fadeOutMs = 800L
        )
      ),
      textLayers = listOf(
        TextLayer(
          id = "text_cyber_title",
          text = "TOKYO MIDNIGHT",
          timelineStartMs = 250L,
          durationMs = 3200L,
          fontFamilyKey = "bebas_neue",
          textColorHex = "#22D3EE",
          fontSizeSp = 30,
          isBold = true,
          letterSpacingSp = 2.4f,
          hasShadow = true,
          shadowColorHex = "#99000000",
          positionX = 0.5f,
          positionY = 0.24f,
          animationType = TextAnimType.POP_IN
        )
      )
    )

    val sample2 = Project(
      name = "Alpine Film Reel",
      aspectRatio = AspectRatio.RATIO_16_9,
      resolutionWidth = 1920,
      resolutionHeight = 1080,
      targetFps = 24,
      videoClips = listOf(
        VideoClip(
          id = "clip_travel_1",
          uri = "sample://video_mountain_mist",
          title = "Dolomites First Light",
          sourceDurationMs = 9000L,
          trimStartMs = 500L,
          trimEndMs = 7000L,
          speed = 0.8f,
          filterType = FilterType.KODAK_PORTRA,
          brightness = 0.05f,
          contrast = 1.12f,
          colorGrading = ColorGrading(brightness = 0.05f, contrast = 1.12f, temperature = warmthSafe(), shadows = 0.1f),
          effects = listOf(VideoEffectItem(type = VideoEffectType.ANAMORPHIC_BARS, intensity = 0.8f)),
          transitionType = TransitionType.DISSOLVE,
          transitionDurationMs = 600L
        ),
        VideoClip(
          id = "clip_travel_2",
          uri = "sample://video_forest_waterfall",
          title = "Emerald Gorge Cascade",
          sourceDurationMs = 8500L,
          trimStartMs = 0L,
          trimEndMs = 6500L,
          speed = 1.0f,
          filterType = FilterType.EMERALD,
          saturation = 1.2f,
          vignette = 0.25f,
          colorGrading = ColorGrading(saturation = 1.2f, vignette = 0.25f)
        )
      ),
      audioClips = listOf(
        AudioClip(
          id = "audio_travel_acoustic",
          uri = "stock://music_cinematic_pulse",
          title = "Horizon Orchestra",
          sourceDurationMs = 30000L,
          trimStartMs = 0L,
          trimEndMs = 14000L,
          timelineStartMs = 0L,
          volume = 0.9f,
          fadeInMs = 600L,
          fadeOutMs = 1200L
        )
      ),
      textLayers = listOf(
        TextLayer(
          id = "text_travel_intro",
          text = "THE HIGHLAND CHRONICLE",
          timelineStartMs = 500L,
          durationMs = 4200L,
          fontFamilyKey = "playfair",
          textColorHex = "#F8FAFC",
          fontSizeSp = 24,
          isBold = true,
          letterSpacingSp = 1.5f,
          hasShadow = true,
          shadowColorHex = "#99000000",
          positionX = 0.5f,
          positionY = 0.78f,
          animationType = TextAnimType.FADE
        )
      )
    )

    saveProject(sample1)
    saveProject(sample2)
  }

  private fun warmthSafe(): Float = 0.15f
}
