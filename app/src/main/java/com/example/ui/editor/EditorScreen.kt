package com.example.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.VideoEngine
import com.example.ui.components.StudioIconButton
import com.example.ui.editor.components.EditorToolbar
import com.example.ui.editor.components.MultiTrackTimeline
import com.example.ui.editor.components.VideoPreviewPlayer
import com.example.ui.editor.panels.AiStudioPanel
import com.example.ui.editor.panels.AudioStudioPanel
import com.example.ui.editor.panels.ColorStudioPanel
import com.example.ui.editor.panels.EffectsStudioPanel
import com.example.ui.editor.panels.ExportBottomSheet
import com.example.ui.editor.panels.SpeedPanel
import com.example.ui.editor.panels.TextStudioPanel
import com.example.ui.editor.panels.TransformKeyframePanel
import com.example.ui.editor.panels.TransitionsPanel
import com.example.ui.editor.panels.TrimSplitPanel
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentMagenta
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioHairline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun EditorScreen(
  projectId: Long,
  initialPanelKey: String = "NONE",
  viewModel: EditorViewModel,
  onNavigateBack: () -> Unit,
  onNavigateToMediaPicker: (Long) -> Unit,
  onNavigateToMarketplace: (Long) -> Unit
) {
  LaunchedEffect(projectId, initialPanelKey) {
    viewModel.loadProject(projectId, initialPanelKey)
  }

  val project by viewModel.project.collectAsStateWithLifecycle()
  val playheadMs by viewModel.currentPlayheadMs.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val selectedClipId by viewModel.selectedClipId.collectAsStateWithLifecycle()
  val selectedTrackType by viewModel.selectedTrackType.collectAsStateWithLifecycle()
  val activePanel by viewModel.activePanel.collectAsStateWithLifecycle()
  val timelineZoom by viewModel.timelineZoom.collectAsStateWithLifecycle()
  val isSnapEnabled by viewModel.isSnapEnabled.collectAsStateWithLifecycle()
  val beforeAfterCompare by viewModel.beforeAfterCompare.collectAsStateWithLifecycle()
  val compareSplitFraction by viewModel.compareSplitFraction.collectAsStateWithLifecycle()
  val isFullscreenPreview by viewModel.isFullscreenPreview.collectAsStateWithLifecycle()
  val previewQuality by viewModel.previewQuality.collectAsStateWithLifecycle()
  val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
  val aiState by viewModel.aiState.collectAsStateWithLifecycle()
  val customColorPresets by viewModel.customColorPresets.collectAsStateWithLifecycle()
  val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
  val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
  val showExportSheet by viewModel.showExportSheet.collectAsStateWithLifecycle()
  val exportState by viewModel.exportState.collectAsStateWithLifecycle()
  val favoriteEffectIds by viewModel.favoriteEffectIds.collectAsStateWithLifecycle()
  val recentEffectIds by viewModel.recentEffectIds.collectAsStateWithLifecycle()
  val savedCustomEffects by viewModel.savedCustomEffects.collectAsStateWithLifecycle()
  val selectedEffectItemId by viewModel.selectedEffectItemId.collectAsStateWithLifecycle()
  val previewingEffectItem by viewModel.previewingEffectItem.collectAsStateWithLifecycle()
  val studioSettings by viewModel.studioSettings.collectAsStateWithLifecycle()

  BackHandler {
    when {
      isFullscreenPreview -> viewModel.toggleFullscreenPreview()
      activePanel != EditorToolPanel.NONE -> viewModel.closeToolPanel()
      else -> onNavigateBack()
    }
  }

  val selectedVideoIndex = remember(project, selectedClipId) {
    project?.videoClips?.indexOfFirst { it.id == selectedClipId } ?: -1
  }
  val selectedVideoClip = remember(project, selectedClipId) {
    project?.videoClips?.find { it.id == selectedClipId }
  }
  val selectedAudioClip = remember(project, selectedClipId) {
    project?.audioClips?.find { it.id == selectedClipId }
  }
  val selectedTextLayer = remember(project, selectedClipId) {
    project?.textLayers?.find { it.id == selectedClipId }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(StudioBackground)
      .statusBarsPadding()
      .navigationBarsPadding()
  ) {
    if (project == null) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AccentCyan)
      }
    } else {
      val proj = project!!
      val mainClips = proj.videoClips.filter { it.trackIndex == 0 }
      val usePlayerClock = mainClips.isNotEmpty() && mainClips.all {
        !it.uri.startsWith("sample://") && !it.isFreezeFrame &&
          (it.isReversed || it.speedCurve == com.example.core.model.SpeedCurveType.UNIFORM)
      }

      Column(modifier = Modifier.fillMaxSize()) {
        // 1. Studio Top Bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(StudioSurface)
            .padding(horizontal = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            StudioIconButton(
              icon = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              onClick = onNavigateBack,
              testTag = "editor_back_btn"
            )
            Spacer(modifier = Modifier.width(4.dp))
            Column {
              Text(
                text = proj.name,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "${proj.effectiveAspectLabel} • ${proj.resolutionWidth}×${proj.resolutionHeight} • ${proj.targetFps}fps",
                style = MaterialTheme.typography.labelSmall,
                color = AccentCyan,
                fontSize = 10.sp
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            StudioIconButton(
              icon = Icons.Default.DashboardCustomize,
              contentDescription = "Marketplace Assets",
              onClick = { onNavigateToMarketplace(proj.id) },
              tint = TextSecondary,
              testTag = "editor_marketplace_btn"
            )
            StudioIconButton(
              icon = Icons.AutoMirrored.Filled.Undo,
              contentDescription = "Undo",
              onClick = { viewModel.undo() },
              isActive = canUndo,
              tint = if (canUndo) AccentCyan else Color(0xFF475569),
              testTag = "editor_undo_btn"
            )
            StudioIconButton(
              icon = Icons.AutoMirrored.Filled.Redo,
              contentDescription = "Redo",
              onClick = { viewModel.redo() },
              isActive = canRedo,
              tint = if (canRedo) AccentCyan else Color(0xFF475569),
              testTag = "editor_redo_btn"
            )
            Spacer(modifier = Modifier.width(4.dp))
            Surface(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable { viewModel.openExportSheet() }
                .testTag("editor_export_btn"),
              shape = RoundedCornerShape(12.dp),
              color = AccentCyan
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.IosShare, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Export", color = Color.Black, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
              }
            }
          }
        }

        // Status Feedback Strip
        if (statusBanner != null) {
          Surface(
            color = StudioSurfaceElevated,
            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.4f)),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { viewModel.clearStatusBanner() }
          ) {
            Text(
              text = "${statusBanner!!} (Tap to dismiss)",
              style = MaterialTheme.typography.labelSmall,
              color = AccentCyan,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
          }
        }

        // 2. Video Preview Canvas
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentAlignment = Alignment.Center
        ) {
          VideoPreviewPlayer(
            project = proj,
            playheadMs = playheadMs,
            isPlaying = isPlaying,
            beforeAfterCompare = beforeAfterCompare,
            compareSplitFraction = compareSplitFraction,
            isFullscreen = false,
            previewQuality = previewQuality,
            onToggleCompare = { viewModel.toggleBeforeAfterCompare() },
            onToggleFullscreen = { viewModel.toggleFullscreenPreview() },
            onCycleQuality = { viewModel.cyclePreviewQuality() },
            onChangeAspectRatio = { viewModel.updateProjectAspectRatio(it) },
            previewEffect = previewingEffectItem,
            hardwareAcceleration = studioSettings.hardwareAcceleration,
            usePlayerClock = usePlayerClock,
            onPlaybackPositionChanged = { viewModel.updatePlaybackPositionFromPlayer(it) },
            isPlaybackActive = !isFullscreenPreview,
            modifier = Modifier.fillMaxSize()
          )
        }

        // 3. Transport & Frame-Step Controls
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A0C12))
            .padding(horizontal = 10.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            StudioIconButton(
              icon = Icons.Default.FastRewind,
              contentDescription = "Step Back 1s",
              onClick = { viewModel.stepBackward() },
              testTag = "playback_rewind_btn"
            )
            StudioIconButton(
              icon = Icons.Default.ChevronLeft,
              contentDescription = "Previous Frame",
              onClick = { viewModel.stepFrames(-1) },
              testTag = "playback_prev_frame_btn"
            )
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(AccentCyan)
                .clickable {
                  viewModel.togglePlayPause(useExternalClock = usePlayerClock)
                }
                .testTag("playback_play_pause_btn"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.Black,
                modifier = Modifier.size(24.dp)
              )
            }
            StudioIconButton(
              icon = Icons.Default.ChevronRight,
              contentDescription = "Next Frame",
              onClick = { viewModel.stepFrames(1) },
              testTag = "playback_next_frame_btn"
            )
            StudioIconButton(
              icon = Icons.Default.FastForward,
              contentDescription = "Step Forward 1s",
              onClick = { viewModel.stepForward() },
              testTag = "playback_forward_btn"
            )
            StudioIconButton(
              icon = Icons.Default.ContentCut,
              contentDescription = "Split At Playhead",
              onClick = { viewModel.splitActiveClip() },
              tint = AccentMagenta,
              testTag = "quick_split_btn"
            )
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ZoomOut, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
            Slider(
              value = timelineZoom,
              onValueChange = { viewModel.setZoom(it) },
              valueRange = 0.5f..3.0f,
              modifier = Modifier.width(74.dp),
              colors = SliderDefaults.colors(thumbColor = AccentCyan, activeTrackColor = AccentCyan)
            )
            Icon(Icons.Default.ZoomIn, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
          }
        }

        // 4. Multi-Track Timeline
        MultiTrackTimeline(
          project = proj,
          playheadMs = playheadMs,
          zoom = timelineZoom,
          isSnapEnabled = isSnapEnabled,
          selectedClipId = selectedClipId,
          selectedTrackType = selectedTrackType,
          onSeek = { viewModel.seekTo(it) },
          onSelectClip = { id, type -> viewModel.selectClip(id, type) },
          onAddMedia = { onNavigateToMediaPicker(proj.id) },
          onAddText = { viewModel.addTextLayer() },
          onAddTrack = { viewModel.addTrack(it) },
          onToggleTrackVisibility = { viewModel.toggleTrackVisibility(it) },
          onToggleTrackMute = { viewModel.toggleTrackMute(it) },
          onToggleTrackLock = { viewModel.toggleTrackLock(it) },
          onToggleSnap = { viewModel.toggleSnapping() },
          onShiftItemOffset = { id, type, delta -> viewModel.shiftItemTimelineOffset(id, type, delta) },
          modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
        )

        // 5. Active Tool Studio Drawer
        AnimatedVisibility(
          visible = activePanel != EditorToolPanel.NONE,
          enter = expandVertically(),
          exit = shrinkVertically()
        ) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            color = StudioCard,
            border = BorderStroke(1.dp, StudioHairline)
          ) {
            when (activePanel) {
              EditorToolPanel.TRIM_SPLIT -> TrimSplitPanel(
                selectedClip = selectedVideoClip,
                selectedIndex = selectedVideoIndex,
                totalClips = proj.videoClips.size,
                playheadMs = playheadMs,
                onSplit = { viewModel.splitActiveClip() },
                onMergeNext = { viewModel.mergeSelectedWithNext() },
                onFreezeFrame = { viewModel.createFreezeFrameAtPlayhead() },
                onToggleReverse = { viewModel.toggleClipReverse() },
                onMoveClip = { from, to -> viewModel.moveVideoClip(from, to) },
                onTrimStart = { viewModel.trimSelectedClip(trimStart = it, trimEnd = null) },
                onTrimEnd = { viewModel.trimSelectedClip(trimStart = null, trimEnd = it) }
              )
              EditorToolPanel.TRANSFORM -> TransformKeyframePanel(
                selectedClip = selectedVideoClip,
                onRotate90 = { viewModel.rotateClip90() },
                onTransformChanged = { s, x, y, o -> viewModel.setClipTransform(s, x, y, o) },
                onCropChanged = { l, t, r, b -> viewModel.setClipCrop(l, t, r, b) },
                onAddKeyframe = { viewModel.addKeyframeAtPlayhead() },
                onClearKeyframes = { viewModel.clearClipKeyframes() }
              )
              EditorToolPanel.SPEED -> SpeedPanel(
                currentSpeed = selectedVideoClip?.speed ?: 1.0f,
                currentCurve = selectedVideoClip?.speedCurve ?: com.example.core.model.SpeedCurveType.UNIFORM,
                onSpeedSelected = { viewModel.setClipSpeed(it) },
                onCurveSelected = { viewModel.setClipSpeedCurve(it) }
              )
              EditorToolPanel.COLOR -> ColorStudioPanel(
                selectedClip = selectedVideoClip,
                customPresets = customColorPresets,
                beforeAfterActive = beforeAfterCompare,
                onFilterSelected = { viewModel.setClipFilter(it) },
                onGradingChanged = { viewModel.updateFullColorGrading(it) },
                onResetGrading = { viewModel.resetColorGrading() },
                onToggleCompare = { viewModel.toggleBeforeAfterCompare() },
                onSavePreset = { viewModel.saveCurrentColorPreset(it) }
              )
              EditorToolPanel.EFFECTS -> {
                val playheadLocalMs = remember(proj.videoClips, playheadMs) {
                  VideoEngine.resolveActiveClip(proj.videoClips, playheadMs)?.localTimeMs ?: playheadMs
                }
                EffectsStudioPanel(
                  selectedClip = selectedVideoClip,
                  playheadLocalMs = playheadLocalMs,
                  selectedEffectItemId = selectedEffectItemId,
                  previewingEffect = previewingEffectItem,
                  favoriteEffectIds = favoriteEffectIds,
                  recentEffectIds = recentEffectIds,
                  savedCustomEffects = savedCustomEffects,
                  onPreviewEffect = { viewModel.previewEffect(it) },
                  onUpdatePreviewIntensity = { viewModel.updatePreviewIntensity(it) },
                  onClearPreview = { viewModel.clearPreviewEffect() },
                  onCommitPreview = { viewModel.commitPreviewEffect() },
                  onAddEffect = { viewModel.addEffectToStack(it) },
                  onSelectEffectInStack = { viewModel.selectEffectInStack(it) },
                  onUpdateEffectInStack = { id, mut -> viewModel.updateEffectItemInStack(id, mut) },
                  onReorderEffect = { from, to -> viewModel.reorderEffectInStack(from, to) },
                  onToggleEffectEnabled = { viewModel.toggleEffectEnabled(it) },
                  onDuplicateEffect = { viewModel.duplicateEffectInStack(it) },
                  onRemoveEffectFromStack = { viewModel.removeEffectFromStack(it) },
                  onAddEffectKeyframe = { viewModel.addOrUpdateEffectKeyframeAtPlayhead(it) },
                  onClearEffectKeyframes = { viewModel.clearEffectKeyframes(it) },
                  onToggleFavoriteEffect = { viewModel.toggleFavoriteEffect(it) },
                  onSaveStackAsCustom = { viewModel.saveStackAsCustomEffect(it) },
                  onApplyCustomCombo = { combo, replace -> viewModel.applyCustomEffectCombo(combo, replace) },
                  onRenameCustomCombo = { id, name -> viewModel.renameCustomEffect(id, name) },
                  onDuplicateCustomCombo = { viewModel.duplicateCustomEffect(it) },
                  onDeleteCustomCombo = { viewModel.deleteCustomEffect(it) },
                  onSetMask = { mask, feather -> viewModel.setClipMask(mask, feather) },
                  onSetChromaKey = { viewModel.setChromaKey(it) },
                  onAddOverlay = { viewModel.addOverlayItem(it) }
                )
              }
              EditorToolPanel.AUDIO -> AudioStudioPanel(
                selectedAudioClip = selectedAudioClip,
                onUpdateAudio = { id, mut -> viewModel.updateAudioClip(id, mut) },
                onAddAudioClip = { viewModel.addAudioClip(it) },
                onExtractFromVideo = { viewModel.extractAudioFromSelectedVideo() },
                onAddMusicClick = { onNavigateToMediaPicker(proj.id) },
                onAnalyzeAudio = { viewModel.analyzeAudioForSilenceAndBeats() }
              )
              EditorToolPanel.TEXT -> TextStudioPanel(
                selectedTextLayer = selectedTextLayer,
                onUpdateLayer = { viewModel.updateFullTextLayer(it) },
                onAddTextLayer = { viewModel.addTextLayer(it) }
              )
              EditorToolPanel.AI_STUDIO -> AiStudioPanel(
                aiState = aiState,
                onGenerateSubtitles = { script, style -> viewModel.generateAiAutoSubtitles(script, style) },
                onAnalyzeScenes = { viewModel.runAiSceneAnalysis() },
                onSmartCrop = { viewModel.runAiSmartCrop() },
                onAskDirector = { viewModel.askAiDirector(it) },
                onAnalyzeAudioStream = { viewModel.analyzeAudioForSilenceAndBeats() },
                onApplySilenceTrim = { viewModel.applyDetectedSilenceTrim() },
                onSeekTo = { viewModel.seekTo(it) },
                onApplyRecommendedFilter = { viewModel.setClipFilter(it) }
              )
              EditorToolPanel.TRANSITIONS -> TransitionsPanel(
                selectedClip = selectedVideoClip,
                onTransitionSelected = { viewModel.setTransition(it) }
              )
              EditorToolPanel.NONE -> {}
            }
          }
        }

        // 6. Primary Bottom Toolbar
        EditorToolbar(
          activePanel = activePanel,
          onToolSelected = { viewModel.openToolPanel(it) },
          onAddMedia = { onNavigateToMediaPicker(proj.id) },
          onDuplicate = { viewModel.duplicateSelectedClip() },
          onDelete = { viewModel.deleteSelectedClip() }
        )
      }

      // Fullscreen Preview Modal
      if (isFullscreenPreview) {
        Dialog(
          onDismissRequest = { viewModel.toggleFullscreenPreview() },
          properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
          Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            VideoPreviewPlayer(
              project = proj,
              playheadMs = playheadMs,
              isPlaying = isPlaying,
              beforeAfterCompare = beforeAfterCompare,
              compareSplitFraction = compareSplitFraction,
              isFullscreen = true,
              previewQuality = previewQuality,
              onToggleCompare = { viewModel.toggleBeforeAfterCompare() },
              onToggleFullscreen = { viewModel.toggleFullscreenPreview() },
              onCycleQuality = { viewModel.cyclePreviewQuality() },
              onChangeAspectRatio = { viewModel.updateProjectAspectRatio(it) },
              previewEffect = previewingEffectItem,
              hardwareAcceleration = studioSettings.hardwareAcceleration,
              usePlayerClock = usePlayerClock,
              onPlaybackPositionChanged = { viewModel.updatePlaybackPositionFromPlayer(it) },
              isPlaybackActive = true,
              modifier = Modifier.fillMaxSize()
            )
          }
        }
      }

      if (showExportSheet) {
        ExportBottomSheet(
          project = proj,
          exportState = exportState,
          onDismiss = { viewModel.closeExportSheet() },
          onStartExport = { settings -> viewModel.startExport(settings) },
          onCancelExport = { viewModel.cancelExport() }
        )
      }
    }
  }
}
