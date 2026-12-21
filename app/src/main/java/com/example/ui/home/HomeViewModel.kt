package com.example.ui.home

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.AspectRatio
import com.example.core.model.Project
import com.example.core.model.VideoClip
import com.example.data.database.AuraDatabase
import com.example.data.repository.PresetMediaRepository
import com.example.data.repository.ProjectRepository
import com.example.engine.VideoEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class ProjectSortMode(val label: String) {
  LAST_EDITED("Recent"),
  NAME("Name"),
  DURATION("Duration"),
  FAVORITES("Favorites")
}

data class StudioNotification(
  val id: String,
  val title: String,
  val detail: String,
  val tag: String
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

  private val repository: ProjectRepository = ProjectRepository(
    AuraDatabase.getDatabase(application).projectDao()
  )

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _sortMode = MutableStateFlow(ProjectSortMode.LAST_EDITED)
  val sortMode: StateFlow<ProjectSortMode> = _sortMode.asStateFlow()

  private val _favoritesOnly = MutableStateFlow(false)
  val favoritesOnly: StateFlow<Boolean> = _favoritesOnly.asStateFlow()

  private val _recentlyDeletedProject = MutableStateFlow<Project?>(null)
  val recentlyDeletedProject: StateFlow<Project?> = _recentlyDeletedProject.asStateFlow()

  private val _notifications = MutableStateFlow(
    listOf(
      StudioNotification(
        id = "notif_ai",
        title = "Firebase AI Logic Connected",
        detail = "Gemini 3.8 Flash studio tools (Auto-Captions, Scene Analysis, Smart Crop, Director) are active.",
        tag = "AI STUDIO"
      ),
      StudioNotification(
        id = "notif_fx_3",
        title = "Aura Studio 3.0 — 260 FX Engine",
        detail = "Explore 260 GPU/Canvas effects across 10 categories with keyframe animation, stacking, and custom combo saving.",
        tag = "FX 3.0"
      ),
      StudioNotification(
        id = "notif_engine",
        title = "Media3 Hardware Pipeline Ready",
        detail = "1080p/4K H.264 & H.265 hardware encoding with OpenGL ES shader effects and ColorMatrix grading.",
        tag = "ENGINE"
      ),
      StudioNotification(
        id = "notif_storage",
        title = "Auto-Save Recovery Active",
        detail = "All timeline edits persist automatically to local Room storage (v2 schema).",
        tag = "STORAGE"
      )
    )
  )
  val notifications: StateFlow<List<StudioNotification>> = _notifications.asStateFlow()

  val allProjects: StateFlow<List<Project>> = repository.allProjects.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList()
  )

  val projects: StateFlow<List<Project>> = combine(
    allProjects,
    _searchQuery,
    _sortMode,
    _favoritesOnly
  ) { list, query, sort, favOnly ->
    val q = query.trim().lowercase()
    val filtered = list.filter { p ->
      val matchesQuery = q.isEmpty() || p.name.lowercase().contains(q) ||
        p.effectiveAspectLabel.lowercase().contains(q)
      val matchesFav = !favOnly || p.isFavorite
      matchesQuery && matchesFav
    }
    when (sort) {
      ProjectSortMode.LAST_EDITED -> filtered.sortedByDescending { it.lastModifiedAt }
      ProjectSortMode.NAME -> filtered.sortedBy { it.name.lowercase() }
      ProjectSortMode.DURATION -> filtered.sortedByDescending { it.totalDurationMs }
      ProjectSortMode.FAVORITES -> filtered.sortedWith(
        compareByDescending<Project> { it.isFavorite }.thenByDescending { it.lastModifiedAt }
      )
    }
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList()
  )

  init {
    viewModelScope.launch {
      if (repository.getProjectCount() == 0) {
        repository.seedInitialProjectsIfEmpty()
      }
    }
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun setSortMode(mode: ProjectSortMode) {
    _sortMode.value = mode
  }

  fun toggleFavoritesOnly() {
    _favoritesOnly.value = !_favoritesOnly.value
  }

  fun toggleFavorite(project: Project) {
    viewModelScope.launch {
      repository.setFavorite(project.id, !project.isFavorite)
    }
  }

  fun createQuickProject(aspectRatio: AspectRatio, onCreated: (Long) -> Unit) {
    viewModelScope.launch {
      val asset = PresetMediaRepository.PRESET_VIDEO_CLIPS.firstOrNull { it.aspectRatio == aspectRatio }
        ?: PresetMediaRepository.PRESET_VIDEO_CLIPS.first()
      val clip = PresetMediaRepository.createVideoClipFromAsset(asset)
      val (w, h) = defaultDimensionsFor(aspectRatio)

      val project = Project(
        name = "Studio ${aspectRatio.label}",
        aspectRatio = aspectRatio,
        resolutionWidth = w,
        resolutionHeight = h,
        targetFps = 30,
        videoClips = listOf(clip)
      )
      val newId = repository.saveProject(project)
      onCreated(newId)
    }
  }

  fun importMediaAsNewProject(uris: List<Uri>, onCreated: (Long) -> Unit) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      val ctx = getApplication<Application>()
      val probedClips = withContext(Dispatchers.IO) {
        uris.mapIndexed { idx, uri ->
          val meta = VideoEngine.probeMediaMetadata(ctx, uri.toString())
          VideoClip(
            id = UUID.randomUUID().toString(),
            uri = uri.toString(),
            title = "Imported Clip ${idx + 1}",
            sourceDurationMs = meta.durationMs,
            trimStartMs = 0L,
            trimEndMs = meta.durationMs
          ) to meta
        }
      }
      val firstMeta = probedClips.first().second
      val ratio = if (firstMeta.width > firstMeta.height) AspectRatio.RATIO_16_9
      else if (firstMeta.width == firstMeta.height) AspectRatio.RATIO_1_1
      else AspectRatio.RATIO_9_16

      val (w, h) = if (firstMeta.width > 0 && firstMeta.height > 0) {
        firstMeta.width to firstMeta.height
      } else {
        defaultDimensionsFor(ratio)
      }

      val project = Project(
        name = "Imported Edit ${System.currentTimeMillis() % 1000}",
        aspectRatio = ratio,
        resolutionWidth = w,
        resolutionHeight = h,
        targetFps = 30,
        videoClips = probedClips.map { it.first }
      )
      val newId = repository.saveProject(project)
      addNotification(
        title = "Media Imported",
        detail = "Created '${project.name}' with ${probedClips.size} clip(s).",
        tag = "IMPORT"
      )
      onCreated(newId)
    }
  }

  fun openStudioShortcut(panelKey: String, onOpen: (Long, String) -> Unit) {
    viewModelScope.launch {
      val existing = allProjects.value.firstOrNull()
      if (existing != null) {
        onOpen(existing.id, panelKey)
      } else {
        createQuickProject(AspectRatio.RATIO_9_16) { newId ->
          onOpen(newId, panelKey)
        }
      }
    }
  }

  fun deleteProject(project: Project) {
    viewModelScope.launch {
      _recentlyDeletedProject.value = project
      repository.deleteProject(project.id)
    }
  }

  fun recoverDeletedProject() {
    val deleted = _recentlyDeletedProject.value ?: return
    viewModelScope.launch {
      val restored = deleted.copy(id = 0L, lastModifiedAt = System.currentTimeMillis())
      repository.saveProject(restored)
      _recentlyDeletedProject.value = null
      addNotification(
        title = "Project Recovered",
        detail = "'${deleted.name}' was restored to your workspace.",
        tag = "RECOVERY"
      )
    }
  }

  fun clearDeletedProject() {
    _recentlyDeletedProject.value = null
  }

  fun renameProject(id: Long, newName: String) {
    viewModelScope.launch {
      if (newName.isNotBlank()) {
        repository.renameProject(id, newName.trim())
      }
    }
  }

  fun duplicateProject(project: Project) {
    viewModelScope.launch {
      repository.duplicateProject(project)
    }
  }

  private fun addNotification(title: String, detail: String, tag: String) {
    val entry = StudioNotification(
      id = UUID.randomUUID().toString(),
      title = title,
      detail = detail,
      tag = tag
    )
    _notifications.value = (listOf(entry) + _notifications.value).take(8)
  }

  private fun defaultDimensionsFor(ratio: AspectRatio): Pair<Int, Int> = when (ratio) {
    AspectRatio.RATIO_9_16 -> 1080 to 1920
    AspectRatio.RATIO_16_9 -> 1920 to 1080
    AspectRatio.RATIO_1_1 -> 1080 to 1080
    AspectRatio.RATIO_4_5 -> 1080 to 1350
    AspectRatio.RATIO_3_4 -> 1080 to 1440
    AspectRatio.RATIO_4_3 -> 1440 to 1080
    AspectRatio.RATIO_21_9 -> 2520 to 1080
    AspectRatio.RATIO_2_3 -> 1080 to 1620
    AspectRatio.RATIO_3_2 -> 1620 to 1080
    AspectRatio.CUSTOM -> 1080 to 1920
  }
}
