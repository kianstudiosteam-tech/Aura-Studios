package com.example.ui.editor

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.effects.EffectCatalog
import com.example.core.effects.EffectKeyframe
import com.example.core.effects.SavedCustomEffect
import com.example.core.model.AspectRatio
import com.example.core.model.AudioClip
import com.example.core.model.ChromaKeyConfig
import com.example.core.model.ColorGrading
import com.example.core.model.FilterType
import com.example.core.model.Keyframe
import com.example.core.model.MaskType
import com.example.core.model.OverlayItem
import com.example.core.model.Project
import com.example.core.model.SpeedCurveType
import com.example.core.model.TextAnimType
import com.example.core.model.TextLayer
import com.example.core.model.TrackKind
import com.example.core.model.TrackMeta
import com.example.core.model.TransitionType
import com.example.core.model.VideoClip
import com.example.core.model.VideoEffectItem
import com.example.core.model.VideoEffectType
import com.example.data.database.AuraDatabase
import com.example.data.repository.ProjectRepository
import com.example.data.repository.SavedColorPreset
import com.example.data.repository.StudioPreferencesRepository
import com.example.data.repository.StudioSettings
import com.example.engine.AiSceneHighlightResult
import com.example.engine.AiSmartCropResult
import com.example.engine.AiStudioEngine
import com.example.engine.AudioAnalysisResult
import com.example.engine.AudioEngine
import com.example.engine.ExportEngine
import com.example.engine.ExportSettings
import com.example.engine.ExportState
import com.example.engine.VideoEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Stack
import java.util.UUID

enum class EditorToolPanel {
  NONE,
  TRIM_SPLIT,
  TRANSFORM,
  SPEED,
  COLOR,
  EFFECTS,
  AUDIO,
  TEXT,
  AI_STUDIO,
  TRANSITIONS
}

enum class TrackType {
  VIDEO,
  AUDIO,
  TEXT,
  OVERLAY
}

data class AiStudioUiState(
  val isLoadingCaptions: Boolean = false,
  val captionStatus: String? = null,
  val captionError: String? = null,
  val isAnalyzingScenes: Boolean = false,
  val sceneResult: AiSceneHighlightResult? = null,
  val sceneError: String? = null,
  val isSmartCropping: Boolean = false,
  val smartCropResult: AiSmartCropResult? = null,
  val smartCropError: String? = null,
  val isStreamingDirector: Boolean = false,
  val directorAdvice: String = "",
  val directorError: String? = null,
  val isAnalyzingAudio: Boolean = false,
  val audioAnalysis: AudioAnalysisResult? = null
)

class EditorViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = ProjectRepository(AuraDatabase.getDatabase(application).projectDao())
  private val prefsRepo = StudioPreferencesRepository(application)

  val customColorPresets: StateFlow<List<SavedColorPreset>> = prefsRepo.customColorPresets
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val favoriteEffectIds: StateFlow<Set<String>> = prefsRepo.favoriteEffectIds
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

  val recentEffectIds: StateFlow<List<String>> = prefsRepo.recentEffectIds
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val savedCustomEffects: StateFlow<List<SavedCustomEffect>> = prefsRepo.savedCustomEffects
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val studioSettings: StateFlow<StudioSettings> = prefsRepo.studioSettings
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings())

  private val _project = MutableStateFlow<Project?>(null)
  val project: StateFlow<Project?> = _project.asStateFlow()

  private val _currentPlayheadMs = MutableStateFlow(0L)
  val currentPlayheadMs: StateFlow<Long> = _currentPlayheadMs.asStateFlow()

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _selectedClipId = MutableStateFlow<String?>(null)
  val selectedClipId: StateFlow<String?> = _selectedClipId.asStateFlow()

  private val _selectedTrackType = MutableStateFlow(TrackType.VIDEO)
  val selectedTrackType: StateFlow<TrackType> = _selectedTrackType.asStateFlow()

  private val _selectedEffectItemId = MutableStateFlow<String?>(null)
  val selectedEffectItemId: StateFlow<String?> = _selectedEffectItemId.asStateFlow()

  private val _previewingEffectItem = MutableStateFlow<VideoEffectItem?>(null)
  val previewingEffectItem: StateFlow<VideoEffectItem?> = _previewingEffectItem.asStateFlow()

  private val _activePanel = MutableStateFlow(EditorToolPanel.NONE)
  val activePanel: StateFlow<EditorToolPanel> = _activePanel.asStateFlow()

  private val _timelineZoom = MutableStateFlow(1.0f)
  val timelineZoom: StateFlow<Float> = _timelineZoom.asStateFlow()

  private val _isSnapEnabled = MutableStateFlow(true)
  val isSnapEnabled: StateFlow<Boolean> = _isSnapEnabled.asStateFlow()

  private val _beforeAfterCompare = MutableStateFlow(false)
  val beforeAfterCompare: StateFlow<Boolean> = _beforeAfterCompare.asStateFlow()

  private val _compareSplitFraction = MutableStateFlow(0.5f)
  val compareSplitFraction: StateFlow<Float> = _compareSplitFraction.asStateFlow()

  private val _isFullscreenPreview = MutableStateFlow(false)
  val isFullscreenPreview: StateFlow<Boolean> = _isFullscreenPreview.asStateFlow()

  private val _previewQuality = MutableStateFlow("Master 1080p")
  val previewQuality: StateFlow<String> = _previewQuality.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _aiState = MutableStateFlow(AiStudioUiState())
  val aiState: StateFlow<AiStudioUiState> = _aiState.asStateFlow()

  private val _showExportSheet = MutableStateFlow(false)
  val showExportSheet: StateFlow<Boolean> = _showExportSheet.asStateFlow()

  private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
  val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

  private val undoStack = Stack<Project>()
  private val redoStack = Stack<Project>()

  private val _canUndo = MutableStateFlow(false)
  val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

  private val _canRedo = MutableStateFlow(false)
  val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

  private var playbackJob: Job? = null
  private var exportJob: Job? = null
  private var directorJob: Job? = null

  fun loadProject(id: Long, initialPanelKey: String = "NONE") {
    viewModelScope.launch {
      val s = studioSettings.value
      _previewQuality.value = s.previewQuality
      _isSnapEnabled.value = s.snapToGridDefault
      val loaded = repository.getProjectById(id)
      if (loaded != null) {
        _project.value = loaded
        if (_selectedClipId.value == null) {
          _selectedClipId.value = loaded.videoClips.firstOrNull()?.id
            ?: loaded.audioClips.firstOrNull()?.id
            ?: loaded.textLayers.firstOrNull()?.id
        }
        runCatching { EditorToolPanel.valueOf(initialPanelKey) }.getOrNull()?.let { p ->
          if (p != EditorToolPanel.NONE) _activePanel.value = p
        }
      }
    }
  }

  private fun updateProjectState(pushUndo: Boolean = true, transform: (Project) -> Project) {
    val current = _project.value ?: return
    if (pushUndo) {
      undoStack.push(current)
      redoStack.clear()
      _canUndo.value = undoStack.isNotEmpty()
      _canRedo.value = false
    }
    val updated = transform(current)
    _project.value = updated
    viewModelScope.launch { repository.saveProject(updated) }
  }

  fun undo() {
    if (undoStack.isNotEmpty()) {
      _project.value?.let { current ->
        redoStack.push(current)
        val previous = undoStack.pop()
        _project.value = previous
        viewModelScope.launch { repository.saveProject(previous) }
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
      }
    }
  }

  fun redo() {
    if (redoStack.isNotEmpty()) {
      _project.value?.let { current ->
        undoStack.push(current)
        val next = redoStack.pop()
        _project.value = next
        viewModelScope.launch { repository.saveProject(next) }
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
      }
    }
  }

  fun clearStatusBanner() {
    _statusBanner.value = null
  }

  // Playback Controls
  fun togglePlayPause(useExternalClock: Boolean = false) {
    if (_isPlaying.value) pause() else play(useExternalClock)
  }

  fun play(useExternalClock: Boolean = false) {
    val total = _project.value?.totalDurationMs ?: return
    if (_currentPlayheadMs.value >= total) _currentPlayheadMs.value = 0L
    _isPlaying.value = true
    playbackJob?.cancel()
    playbackJob = null
    if (useExternalClock) return
    playbackJob = viewModelScope.launch {
      val fps = (_project.value?.targetFps ?: 30).coerceIn(24, 60)
      val frameInterval = (1000L / fps).coerceAtLeast(16L)
      var lastTickMs = SystemClock.elapsedRealtime()
      while (isActive && _isPlaying.value) {
        delay(frameInterval)
        val nowMs = SystemClock.elapsedRealtime()
        val elapsedMs = (nowMs - lastTickMs).coerceAtLeast(1L)
        lastTickMs = nowMs
        val totalDurationMs = _project.value?.totalDurationMs ?: 0L
        val next = _currentPlayheadMs.value + elapsedMs
        if (next >= totalDurationMs) {
          _currentPlayheadMs.value = totalDurationMs
          _isPlaying.value = false
          break
        } else {
          _currentPlayheadMs.value = next
        }
      }
    }
  }

  fun pause() {
    _isPlaying.value = false
    playbackJob?.cancel()
  }

  fun seekTo(ms: Long) {
    val total = _project.value?.totalDurationMs ?: 1000L
    _currentPlayheadMs.value = ms.coerceIn(0L, total)
  }

  /** The real media player is the clock for imported videos; don't advance a second timer. */
  fun updatePlaybackPositionFromPlayer(ms: Long) {
    val total = _project.value?.totalDurationMs ?: return
    val bounded = ms.coerceIn(0L, total)
    _currentPlayheadMs.value = bounded
    if (bounded >= total && _isPlaying.value) {
      _isPlaying.value = false
      playbackJob?.cancel()
      playbackJob = null
    }
  }

  fun stepFrames(deltaFrames: Int) {
    pause()
    val fps = (_project.value?.targetFps ?: 30).coerceIn(24, 60)
    val frameMs = (1000L / fps).coerceAtLeast(16L)
    seekTo(_currentPlayheadMs.value + deltaFrames * frameMs)
  }

  fun stepForward(ms: Long = 1000L) {
    pause()
    seekTo(_currentPlayheadMs.value + ms)
  }

  fun stepBackward(ms: Long = 1000L) {
    pause()
    seekTo(_currentPlayheadMs.value - ms)
  }

  fun setZoom(zoom: Float) {
    _timelineZoom.value = zoom.coerceIn(0.5f, 3.0f)
  }

  fun toggleSnapping() {
    _isSnapEnabled.value = !_isSnapEnabled.value
  }

  fun toggleBeforeAfterCompare() {
    _beforeAfterCompare.value = !_beforeAfterCompare.value
  }

  fun setCompareSplitFraction(fraction: Float) {
    _compareSplitFraction.value = fraction.coerceIn(0.1f, 0.9f)
  }

  fun toggleFullscreenPreview() {
    _isFullscreenPreview.value = !_isFullscreenPreview.value
  }

  fun cyclePreviewQuality() {
    _previewQuality.value = when (_previewQuality.value) {
      "Proxy 480p" -> "Studio 720p"
      "Studio 720p" -> "Master 1080p"
      else -> "Proxy 480p"
    }
  }

  fun updateProjectAspectRatio(ratio: AspectRatio) {
    val (w, h) = when (ratio) {
      AspectRatio.RATIO_9_16 -> 1080 to 1920
      AspectRatio.RATIO_16_9 -> 1920 to 1080
      AspectRatio.RATIO_1_1 -> 1080 to 1080
      AspectRatio.RATIO_4_5 -> 1080 to 1350
      AspectRatio.RATIO_3_4 -> 1080 to 1440
      AspectRatio.RATIO_4_3 -> 1440 to 1080
      AspectRatio.RATIO_21_9 -> 2520 to 1080
      AspectRatio.RATIO_2_3 -> 1080 to 1620
      AspectRatio.RATIO_3_2 -> 1620 to 1080
      AspectRatio.CUSTOM -> (_project.value?.resolutionWidth ?: 1080) to (_project.value?.resolutionHeight ?: 1920)
    }
    updateProjectState { it.copy(aspectRatio = ratio, resolutionWidth = w, resolutionHeight = h, customAspectLabel = null) }
  }

  fun selectClip(id: String, trackType: TrackType) {
    _selectedClipId.value = id
    _selectedTrackType.value = trackType
  }

  fun openToolPanel(panel: EditorToolPanel) {
    _activePanel.value = if (_activePanel.value == panel) EditorToolPanel.NONE else panel
  }

  fun closeToolPanel() {
    _activePanel.value = EditorToolPanel.NONE
  }

  // Track Management (Dynamic Unlimited Tracks)
  fun addTrack(kind: TrackKind) {
    updateProjectState { proj ->
      val sameKindCount = proj.tracks.count { it.kind == kind }
      val prefix = when (kind) {
        TrackKind.VIDEO -> "V"
        TrackKind.AUDIO -> "A"
        TrackKind.TEXT -> "T"
        TrackKind.OVERLAY -> "FX"
      }
      val newTrack = TrackMeta(
        id = "${prefix.lowercase()}_${UUID.randomUUID().toString().take(6)}",
        kind = kind,
        trackIndex = sameKindCount,
        label = "$prefix${sameKindCount + 1}"
      )
      proj.copy(tracks = proj.tracks + newTrack)
    }
  }

  fun toggleTrackVisibility(trackId: String) {
    updateProjectState(pushUndo = false) { proj ->
      proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(isVisible = !it.isVisible) else it })
    }
  }

  fun toggleTrackMute(trackId: String) {
    updateProjectState(pushUndo = false) { proj ->
      proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(isMuted = !it.isMuted) else it })
    }
  }

  fun toggleTrackLock(trackId: String) {
    updateProjectState(pushUndo = false) { proj ->
      proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(isLocked = !it.isLocked) else it })
    }
  }

  private fun isTrackLocked(kind: TrackKind, trackIndex: Int): Boolean {
    return _project.value?.tracks?.firstOrNull { it.kind == kind && it.trackIndex == trackIndex }?.isLocked == true
  }

  // Video Clip Operations
  fun splitActiveClip() {
    val proj = _project.value ?: return
    val active = VideoEngine.resolveActiveClip(proj.videoClips, _currentPlayheadMs.value) ?: return
    if (isTrackLocked(TrackKind.VIDEO, active.clip.trackIndex)) {
      _statusBanner.value = "Video track is locked. Unlock to edit."
      return
    }
    updateProjectState { p ->
      p.copy(videoClips = VideoEngine.splitClipAtPlayhead(p.videoClips, _currentPlayheadMs.value))
    }
  }

  fun mergeSelectedWithNext() {
    val clipId = _selectedClipId.value ?: return
    val clip = _project.value?.videoClips?.find { it.id == clipId } ?: return
    if (isTrackLocked(TrackKind.VIDEO, clip.trackIndex)) {
      _statusBanner.value = "Video track is locked."
      return
    }
    val beforeCount = _project.value?.videoClips?.size ?: 0
    updateProjectState { p ->
      val merged = VideoEngine.mergeWithNextClip(p.videoClips, clipId)
      if (merged.size == beforeCount) {
        _statusBanner.value = "Adjacent clips must share the same media source to merge."
      }
      p.copy(videoClips = merged)
    }
  }

  fun createFreezeFrameAtPlayhead() {
    updateProjectState { p ->
      p.copy(videoClips = VideoEngine.createFreezeFrame(p.videoClips, _currentPlayheadMs.value))
    }
  }

  fun trimSelectedClip(trimStart: Long?, trimEnd: Long?) {
    val clipId = _selectedClipId.value ?: return
    updateProjectState { p ->
      p.copy(videoClips = VideoEngine.trimClip(p.videoClips, clipId, trimStart, trimEnd))
    }
  }

  fun moveVideoClip(fromIndex: Int, toIndex: Int) {
    updateProjectState { p ->
      p.copy(videoClips = VideoEngine.moveClip(p.videoClips, fromIndex, toIndex))
    }
  }

  fun updateSelectedVideoClip(pushUndo: Boolean = true, mutator: (VideoClip) -> VideoClip) {
    val clipId = _selectedClipId.value ?: return
    val clip = _project.value?.videoClips?.find { it.id == clipId } ?: return
    if (isTrackLocked(TrackKind.VIDEO, clip.trackIndex)) {
      _statusBanner.value = "Track is locked. Unlock it to modify clips."
      return
    }
    updateProjectState(pushUndo = pushUndo) { p ->
      p.copy(videoClips = p.videoClips.map { if (it.id == clipId) mutator(it) else it })
    }
  }

  fun setClipSpeed(speed: Float) = updateSelectedVideoClip { it.copy(speed = speed) }
  fun setClipSpeedCurve(curve: SpeedCurveType) = updateSelectedVideoClip { it.copy(speedCurve = curve) }
  fun toggleClipReverse() = updateSelectedVideoClip { it.copy(isReversed = !it.isReversed) }
  fun rotateClip90() = updateSelectedVideoClip { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) }
  fun setClipTransform(scale: Float, offsetX: Float, offsetY: Float, opacity: Float) =
    updateSelectedVideoClip { it.copy(scale = scale, offsetX = offsetX, offsetY = offsetY, opacity = opacity) }

  fun setClipCrop(left: Float, top: Float, right: Float, bottom: Float) =
    updateSelectedVideoClip {
      it.copy(
        cropLeft = left.coerceIn(0f, 0.45f),
        cropTop = top.coerceIn(0f, 0.45f),
        cropRight = right.coerceIn(0.55f, 1f),
        cropBottom = bottom.coerceIn(0.55f, 1f)
      )
    }

  fun addKeyframeAtPlayhead() {
    val proj = _project.value ?: return
    val active = VideoEngine.resolveActiveClip(proj.videoClips, _currentPlayheadMs.value) ?: return
    val localOffset = (_currentPlayheadMs.value - active.clipStartTimelineMs).coerceAtLeast(0L)
    updateSelectedVideoClip { clip ->
      val newKf = Keyframe(
        localTimeMs = localOffset,
        scale = clip.scale,
        offsetX = clip.offsetX,
        offsetY = clip.offsetY,
        rotation = clip.rotationDegrees.toFloat(),
        opacity = clip.opacity
      )
      val filtered = clip.keyframes.filterNot { kotlin.math.abs(it.localTimeMs - localOffset) < 80L }
      clip.copy(keyframes = (filtered + newKf).sortedBy { it.localTimeMs })
    }
  }

  fun clearClipKeyframes() = updateSelectedVideoClip { it.copy(keyframes = emptyList()) }

  // Color Studio
  fun setClipFilter(filterType: FilterType) = updateSelectedVideoClip { it.copy(filterType = filterType) }

  fun updateFullColorGrading(grading: ColorGrading) {
    updateSelectedVideoClip {
      it.copy(
        colorGrading = grading,
        brightness = grading.brightness,
        contrast = grading.contrast,
        saturation = grading.saturation,
        temperature = grading.temperature,
        vignette = grading.vignette
      )
    }
  }

  fun resetColorGrading() = updateFullColorGrading(ColorGrading())

  fun saveCurrentColorPreset(name: String) {
    val clipId = _selectedClipId.value ?: return
    val clip = _project.value?.videoClips?.find { it.id == clipId } ?: return
    viewModelScope.launch {
      prefsRepo.saveColorPreset(
        SavedColorPreset(
          id = UUID.randomUUID().toString(),
          name = name.ifBlank { "Studio Look" },
          grading = clip.resolvedColorGrading()
        )
      )
      _statusBanner.value = "Saved color preset '$name'"
    }
  }

  // Effects Studio 3.0 (260 Effects, Preview, Stacking, Contextual Controls, Keyframes & My Effects)
  fun previewEffect(effectId: String) {
    val def = EffectCatalog.findById(effectId) ?: return
    _previewingEffectItem.value = EffectCatalog.createItem(def)
  }

  fun updatePreviewIntensity(intensity: Float) {
    val current = _previewingEffectItem.value ?: return
    _previewingEffectItem.value = current.copy(intensity = intensity.coerceIn(0.05f, 1.5f))
  }

  fun clearPreviewEffect() {
    _previewingEffectItem.value = null
  }

  fun commitPreviewEffect() {
    val item = _previewingEffectItem.value ?: return
    val created = item.copy(id = UUID.randomUUID().toString())
    updateSelectedVideoClip { clip ->
      clip.copy(effects = clip.effects + created)
    }
    _selectedEffectItemId.value = created.id
    _previewingEffectItem.value = null
    viewModelScope.launch { prefsRepo.recordRecentEffect(created.resolvedEffectId) }
  }

  fun addEffectToStack(effectId: String) {
    val def = EffectCatalog.findById(effectId) ?: return
    val newItem = EffectCatalog.createItem(def)
    updateSelectedVideoClip { clip ->
      clip.copy(effects = clip.effects + newItem)
    }
    _selectedEffectItemId.value = newItem.id
    _previewingEffectItem.value = null
    viewModelScope.launch { prefsRepo.recordRecentEffect(def.id) }
  }

  fun selectEffectInStack(itemId: String?) {
    _selectedEffectItemId.value = itemId
  }

  fun updateEffectItemInStack(itemId: String, mutator: (VideoEffectItem) -> VideoEffectItem) {
    updateSelectedVideoClip(pushUndo = false) { clip ->
      clip.copy(effects = clip.effects.map { if (it.id == itemId) mutator(it) else it })
    }
  }

  fun reorderEffectInStack(fromIndex: Int, toIndex: Int) {
    updateSelectedVideoClip { clip ->
      val mutable = clip.effects.toMutableList()
      if (fromIndex in mutable.indices && toIndex in mutable.indices && fromIndex != toIndex) {
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
      }
      clip.copy(effects = mutable)
    }
  }

  fun toggleEffectEnabled(itemId: String) {
    updateSelectedVideoClip { clip ->
      clip.copy(effects = clip.effects.map { if (it.id == itemId) it.copy(enabled = !it.enabled) else it })
    }
  }

  fun duplicateEffectInStack(itemId: String) {
    val clipId = _selectedClipId.value ?: return
    val src = _project.value?.videoClips?.find { it.id == clipId }?.effects?.find { it.id == itemId } ?: return
    val copy = src.copy(id = UUID.randomUUID().toString())
    updateSelectedVideoClip { clip ->
      clip.copy(effects = clip.effects + copy)
    }
    _selectedEffectItemId.value = copy.id
  }

  fun removeEffectFromStack(itemId: String) {
    updateSelectedVideoClip { clip ->
      val remaining = clip.effects.filterNot { it.id == itemId }
      if (_selectedEffectItemId.value == itemId) {
        _selectedEffectItemId.value = remaining.lastOrNull()?.id
      }
      clip.copy(effects = remaining)
    }
  }

  fun addOrUpdateEffectKeyframeAtPlayhead(itemId: String) {
    val proj = _project.value ?: return
    val active = VideoEngine.resolveActiveClip(proj.videoClips, _currentPlayheadMs.value)
    val localOffset = if (active != null) {
      (_currentPlayheadMs.value - active.clipStartTimelineMs).coerceAtLeast(0L)
    } else {
      _currentPlayheadMs.value.coerceAtLeast(0L)
    }
    updateSelectedVideoClip { clip ->
      clip.copy(
        effects = clip.effects.map { fx ->
          if (fx.id != itemId) fx
          else {
            val newKf = EffectKeyframe(
              localTimeMs = localOffset,
              intensity = fx.intensity,
              opacity = fx.opacity,
              speed = fx.speed,
              scale = fx.scale,
              rotation = fx.rotation,
              posX = fx.posX,
              posY = fx.posY
            )
            val filtered = fx.keyframes.filterNot { kotlin.math.abs(it.localTimeMs - localOffset) < 80L }
            fx.copy(keyframes = (filtered + newKf).sortedBy { it.localTimeMs })
          }
        }
      )
    }
    _statusBanner.value = "Added FX keyframe at ${VideoEngine.formatTimecode(localOffset)}"
  }

  fun clearEffectKeyframes(itemId: String) {
    updateSelectedVideoClip { clip ->
      clip.copy(effects = clip.effects.map { if (it.id == itemId) it.copy(keyframes = emptyList()) else it })
    }
  }

  fun toggleFavoriteEffect(effectId: String) {
    viewModelScope.launch { prefsRepo.toggleFavoriteEffect(effectId) }
  }

  fun saveStackAsCustomEffect(name: String) {
    val clipId = _selectedClipId.value ?: return
    val fxList = _project.value?.videoClips?.find { it.id == clipId }?.effects.orEmpty()
    if (fxList.isEmpty()) {
      _statusBanner.value = "Add at least one effect to save a custom combo."
      return
    }
    val finalName = name.trim().ifBlank { "My FX Combo" }
    viewModelScope.launch {
      prefsRepo.saveCustomEffect(
        SavedCustomEffect(
          id = UUID.randomUUID().toString(),
          name = finalName,
          items = fxList.map { it.copy(id = UUID.randomUUID().toString()) }
        )
      )
      _statusBanner.value = "Saved '$finalName' to My Effects"
    }
  }

  fun applyCustomEffectCombo(combo: SavedCustomEffect, replaceStack: Boolean = false) {
    val cloned = combo.items.map { it.copy(id = UUID.randomUUID().toString()) }
    updateSelectedVideoClip { clip ->
      clip.copy(effects = if (replaceStack) cloned else clip.effects + cloned)
    }
    _selectedEffectItemId.value = cloned.lastOrNull()?.id
    _statusBanner.value = "Applied '${combo.name}' (${cloned.size} FX)"
  }

  fun renameCustomEffect(id: String, newName: String) {
    viewModelScope.launch { prefsRepo.renameCustomEffect(id, newName) }
  }

  fun duplicateCustomEffect(id: String) {
    viewModelScope.launch { prefsRepo.duplicateCustomEffect(id) }
  }

  fun deleteCustomEffect(id: String) {
    viewModelScope.launch { prefsRepo.deleteCustomEffect(id) }
  }

  fun toggleOrSetEffect(type: VideoEffectType, intensity: Float = 0.65f) {
    val mapped = EffectCatalog.findByLegacyType(type)
    updateSelectedVideoClip { clip ->
      val exists = clip.effects.any { it.type == type || (mapped != null && it.resolvedEffectId == mapped.id) }
      val next = if (exists) {
        clip.effects.map {
          if (it.type == type || (mapped != null && it.resolvedEffectId == mapped.id)) it.copy(intensity = intensity) else it
        }
      } else {
        val created = mapped?.let { EffectCatalog.createItem(it, intensity) }
          ?: VideoEffectItem(type = type, intensity = intensity)
        clip.effects + created
      }
      clip.copy(effects = next)
    }
  }

  fun removeEffect(type: VideoEffectType) {
    val mapped = EffectCatalog.findByLegacyType(type)
    updateSelectedVideoClip { clip ->
      clip.copy(effects = clip.effects.filterNot { it.type == type || (mapped != null && it.resolvedEffectId == mapped.id) })
    }
  }

  fun setClipMask(maskType: MaskType, feather: Float) {
    updateSelectedVideoClip { it.copy(maskType = maskType, maskFeather = feather) }
  }

  fun setChromaKey(config: ChromaKeyConfig) {
    updateSelectedVideoClip { it.copy(chromaKey = config) }
  }

  fun addOverlayItem(item: OverlayItem) {
    updateProjectState { p ->
      p.copy(overlays = p.overlays + item.copy(timelineStartMs = _currentPlayheadMs.value))
    }
    _selectedClipId.value = item.id
    _selectedTrackType.value = TrackType.OVERLAY
  }

  fun removeOverlayItem(id: String) {
    updateProjectState { p -> p.copy(overlays = p.overlays.filterNot { it.id == id }) }
  }

  fun setTransition(transitionType: TransitionType, durationMs: Long = 450L) {
    updateSelectedVideoClip { it.copy(transitionType = transitionType, transitionDurationMs = durationMs) }
  }

  fun duplicateSelectedClip() {
    val clipId = _selectedClipId.value ?: return
    when (_selectedTrackType.value) {
      TrackType.VIDEO -> updateProjectState { p -> p.copy(videoClips = VideoEngine.duplicateClip(p.videoClips, clipId)) }
      TrackType.AUDIO -> {
        val src = _project.value?.audioClips?.find { it.id == clipId } ?: return
        updateProjectState { p -> p.copy(audioClips = p.audioClips + src.copy(id = UUID.randomUUID().toString(), title = "${src.title} (Copy)")) }
      }
      TrackType.TEXT -> {
        val src = _project.value?.textLayers?.find { it.id == clipId } ?: return
        updateProjectState { p -> p.copy(textLayers = p.textLayers + src.copy(id = UUID.randomUUID().toString(), timelineStartMs = src.timelineStartMs + 500L)) }
      }
      TrackType.OVERLAY -> {
        val src = _project.value?.overlays?.find { it.id == clipId } ?: return
        updateProjectState { p -> p.copy(overlays = p.overlays + src.copy(id = UUID.randomUUID().toString(), timelineStartMs = src.timelineStartMs + 500L)) }
      }
    }
  }

  fun deleteSelectedClip() {
    val clipId = _selectedClipId.value ?: return
    when (_selectedTrackType.value) {
      TrackType.VIDEO -> {
        updateProjectState { p ->
          val updated = VideoEngine.deleteClip(p.videoClips, clipId)
          _selectedClipId.value = updated.firstOrNull()?.id
          p.copy(videoClips = updated)
        }
      }
      TrackType.AUDIO -> {
        updateProjectState { p -> p.copy(audioClips = p.audioClips.filterNot { it.id == clipId }) }
        _selectedClipId.value = _project.value?.videoClips?.firstOrNull()?.id
        _selectedTrackType.value = TrackType.VIDEO
      }
      TrackType.TEXT -> {
        updateProjectState { p -> p.copy(textLayers = p.textLayers.filterNot { it.id == clipId }) }
        _selectedClipId.value = _project.value?.videoClips?.firstOrNull()?.id
        _selectedTrackType.value = TrackType.VIDEO
      }
      TrackType.OVERLAY -> {
        updateProjectState { p -> p.copy(overlays = p.overlays.filterNot { it.id == clipId }) }
        _selectedClipId.value = _project.value?.videoClips?.firstOrNull()?.id
        _selectedTrackType.value = TrackType.VIDEO
      }
    }
  }

  // Audio Studio Operations
  fun updateAudioClip(audioId: String, mutator: (AudioClip) -> AudioClip) {
    updateProjectState { p ->
      p.copy(audioClips = p.audioClips.map { if (it.id == audioId) mutator(it) else it })
    }
  }

  fun shiftItemTimelineOffset(id: String, trackType: TrackType, deltaMs: Long) {
    val snapStep = if (_isSnapEnabled.value) 250L else 10L
    when (trackType) {
      TrackType.AUDIO -> updateProjectState(pushUndo = false) { p ->
        p.copy(audioClips = p.audioClips.map {
          if (it.id == id) {
            val raw = (it.timelineStartMs + deltaMs).coerceAtLeast(0L)
            val snapped = if (_isSnapEnabled.value) ((raw + snapStep / 2) / snapStep) * snapStep else raw
            it.copy(timelineStartMs = snapped)
          } else it
        })
      }
      TrackType.TEXT -> updateProjectState(pushUndo = false) { p ->
        p.copy(textLayers = p.textLayers.map {
          if (it.id == id) {
            val raw = (it.timelineStartMs + deltaMs).coerceAtLeast(0L)
            val snapped = if (_isSnapEnabled.value) ((raw + snapStep / 2) / snapStep) * snapStep else raw
            it.copy(timelineStartMs = snapped)
          } else it
        })
      }
      TrackType.OVERLAY -> updateProjectState(pushUndo = false) { p ->
        p.copy(overlays = p.overlays.map {
          if (it.id == id) {
            val raw = (it.timelineStartMs + deltaMs).coerceAtLeast(0L)
            val snapped = if (_isSnapEnabled.value) ((raw + snapStep / 2) / snapStep) * snapStep else raw
            it.copy(timelineStartMs = snapped)
          } else it
        })
      }
      TrackType.VIDEO -> {}
    }
  }

  fun addAudioClip(track: AudioClip) {
    updateProjectState { p -> p.copy(audioClips = p.audioClips + track.copy(timelineStartMs = _currentPlayheadMs.value)) }
    _selectedClipId.value = track.id
    _selectedTrackType.value = TrackType.AUDIO
  }

  fun extractAudioFromSelectedVideo() {
    val proj = _project.value ?: return
    val clip = proj.videoClips.find { it.id == _selectedClipId.value } ?: proj.videoClips.firstOrNull() ?: return
    viewModelScope.launch {
      val result = AudioEngine.extractAudioFromVideo(getApplication(), clip.uri, clip.title)
      result.onSuccess { extracted ->
        addAudioClip(extracted)
        _statusBanner.value = "Extracted audio track from '${clip.title}'"
      }.onFailure { err ->
        _statusBanner.value = err.localizedMessage ?: "Audio extraction failed"
      }
    }
  }

  fun analyzeAudioForSilenceAndBeats() {
    val proj = _project.value ?: return
    val targetUri = proj.audioClips.find { it.id == _selectedClipId.value }?.uri
      ?: proj.audioClips.firstOrNull { !it.uri.startsWith("stock://") }?.uri
      ?: proj.videoClips.firstOrNull { !it.uri.startsWith("sample://") }?.uri
      ?: proj.audioClips.firstOrNull()?.uri
      ?: proj.videoClips.firstOrNull()?.uri
      ?: return

    viewModelScope.launch {
      _aiState.value = _aiState.value.copy(isAnalyzingAudio = true)
      val result = AudioEngine.analyzeRealAudioStream(getApplication(), targetUri)
      _aiState.value = _aiState.value.copy(isAnalyzingAudio = false, audioAnalysis = result)
      if (result.analyzedRealStream && result.beatsMs.isNotEmpty()) {
        val targetAudioId = proj.audioClips.find { it.uri == targetUri }?.id
        if (targetAudioId != null) {
          updateAudioClip(targetAudioId) { it.copy(beatMarkersMs = result.beatsMs) }
        }
      }
    }
  }

  // Text Studio Operations
  fun addTextLayer(text: String = "NEW TITLE") {
    val newLayer = TextLayer(
      id = UUID.randomUUID().toString(),
      text = text,
      timelineStartMs = _currentPlayheadMs.value,
      durationMs = 3000L,
      textColorHex = "#22D3EE",
      animationType = TextAnimType.POP_IN
    )
    updateProjectState { p -> p.copy(textLayers = p.textLayers + newLayer) }
    _selectedClipId.value = newLayer.id
    _selectedTrackType.value = TrackType.TEXT
  }

  fun updateFullTextLayer(updatedLayer: TextLayer) {
    updateProjectState { p ->
      p.copy(textLayers = p.textLayers.map { if (it.id == updatedLayer.id) updatedLayer else it })
    }
  }

  // Real Firebase AI Logic (Gemini 3.8 Flash) Operations
  fun generateAiAutoSubtitles(scriptOrTopic: String, captionStyle: String) {
    val proj = _project.value ?: return
    viewModelScope.launch {
      _aiState.value = _aiState.value.copy(isLoadingCaptions = true, captionError = null, captionStatus = null)
      val res = AiStudioEngine.generateCaptionsFromScriptOrFrames(
        context = getApplication(),
        project = proj,
        spokenScriptOrTopic = scriptOrTopic,
        captionStyle = captionStyle
      )
      res.onSuccess { layers ->
        updateProjectState { p -> p.copy(textLayers = p.textLayers + layers) }
        _aiState.value = _aiState.value.copy(
          isLoadingCaptions = false,
          captionStatus = "Added ${layers.size} timed caption layer(s) from Gemini 3.8 Flash."
        )
      }.onFailure { err ->
        _aiState.value = _aiState.value.copy(
          isLoadingCaptions = false,
          captionError = err.localizedMessage ?: "Failed to generate subtitles."
        )
      }
    }
  }

  fun runAiSceneAnalysis() {
    val proj = _project.value ?: return
    viewModelScope.launch {
      _aiState.value = _aiState.value.copy(isAnalyzingScenes = true, sceneError = null)
      val res = AiStudioEngine.analyzeProjectScenesAndHighlights(getApplication(), proj)
      res.onSuccess { analysis ->
        _aiState.value = _aiState.value.copy(isAnalyzingScenes = false, sceneResult = analysis)
      }.onFailure { err ->
        _aiState.value = _aiState.value.copy(
          isAnalyzingScenes = false,
          sceneError = err.localizedMessage ?: "Scene analysis failed."
        )
      }
    }
  }

  fun runAiSmartCrop() {
    val proj = _project.value ?: return
    val clip = proj.videoClips.find { it.id == _selectedClipId.value } ?: proj.videoClips.firstOrNull() ?: return
    viewModelScope.launch {
      _aiState.value = _aiState.value.copy(isSmartCropping = true, smartCropError = null)
      val res = AiStudioEngine.computeSmartCrop(getApplication(), clip, proj.resolutionWidth, proj.resolutionHeight)
      res.onSuccess { crop ->
        _aiState.value = _aiState.value.copy(isSmartCropping = false, smartCropResult = crop)
        setClipTransform(crop.scale, crop.offsetX, crop.offsetY, clip.opacity)
      }.onFailure { err ->
        _aiState.value = _aiState.value.copy(
          isSmartCropping = false,
          smartCropError = err.localizedMessage ?: "Smart crop failed."
        )
      }
    }
  }

  fun askAiDirector(question: String) {
    val proj = _project.value ?: return
    directorJob?.cancel()
    directorJob = viewModelScope.launch {
      _aiState.value = _aiState.value.copy(isStreamingDirector = true, directorAdvice = "", directorError = null)
      try {
        AiStudioEngine.streamDirectorAdvice(proj, question).collect { partial ->
          _aiState.value = _aiState.value.copy(directorAdvice = partial)
        }
        _aiState.value = _aiState.value.copy(isStreamingDirector = false)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _aiState.value = _aiState.value.copy(
          isStreamingDirector = false,
          directorError = e.localizedMessage ?: "Director request failed."
        )
      }
    }
  }

  fun applyDetectedSilenceTrim() {
    val silences = _aiState.value.audioAnalysis?.silences.orEmpty()
    val lead = silences.firstOrNull() ?: return
    val proj = _project.value ?: return
    if (proj.videoClips.isNotEmpty() && lead.startMs <= 200L) {
      val first = proj.videoClips.first()
      val newStart = (first.trimStartMs + lead.durationMs).coerceAtMost(first.trimEndMs - 400L)
      updateProjectState { p ->
        p.copy(videoClips = listOf(first.copy(trimStartMs = newStart)) + p.videoClips.drop(1))
      }
      _statusBanner.value = "Trimmed ${lead.durationMs}ms leading silence."
    }
  }

  // Export
  fun openExportSheet() {
    _showExportSheet.value = true
  }

  fun closeExportSheet() {
    _showExportSheet.value = false
    _exportState.value = ExportState.Idle
    exportJob?.cancel()
  }

  fun startExport(settings: ExportSettings) {
    val proj = _project.value ?: return
    exportJob?.cancel()
    exportJob = viewModelScope.launch {
      ExportEngine.executeExport(getApplication(), proj, settings).collect { state ->
        _exportState.value = state
      }
    }
  }

  fun cancelExport() {
    exportJob?.cancel()
    _exportState.value = ExportState.Idle
  }
}
