package com.example.ui.editor.components

import android.net.Uri
import android.view.LayoutInflater
import com.example.R
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.core.effects.EffectCatalog
import com.example.core.model.AspectRatio
import com.example.core.model.AudioClip
import com.example.core.model.FilterType
import com.example.core.model.MaskType
import com.example.core.model.Project
import com.example.core.model.OverlayKind
import com.example.core.model.TextAlignMode
import com.example.core.model.TextAnimType
import com.example.core.model.TransitionType
import com.example.core.model.TrackKind
import com.example.core.model.VideoEffectItem
import com.example.engine.EffectCanvasRenderer
import com.example.engine.EffectCanvasRenderer.drawAuraEffects
import com.example.engine.EffectEngine
import com.example.engine.FilterEngine
import com.example.engine.VideoEngine
import com.example.ui.components.TimecodeBadge
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioFontCatalog
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.sin

@OptIn(UnstableApi::class)
@Composable
fun VideoPreviewPlayer(
  project: Project,
  playheadMs: Long,
  isPlaying: Boolean,
  beforeAfterCompare: Boolean,
  compareSplitFraction: Float,
  isFullscreen: Boolean,
  previewQuality: String,
  onToggleCompare: () -> Unit,
  onToggleFullscreen: () -> Unit,
  onCycleQuality: () -> Unit,
  onChangeAspectRatio: (AspectRatio) -> Unit,
  modifier: Modifier = Modifier,
  previewEffect: VideoEffectItem? = null,
  hardwareAcceleration: Boolean = true,
  isPlaybackActive: Boolean = true,
  usePlayerClock: Boolean = true,
  onPlaybackPositionChanged: (Long) -> Unit = {}
) {
  val context = LocalContext.current
  val activeState = remember(project.videoClips, playheadMs) {
    VideoEngine.resolveActiveClip(project.videoClips, playheadMs)
  }
  val activeClip = activeState?.clip
  val clipStartTimelineMs = activeState?.clipStartTimelineMs ?: 0L
  val transitionProgress = activeState?.transitionProgress ?: 0f
  val nextTransitionClip = activeState?.nextClip?.takeIf { next ->
    (activeClip?.transitionType == TransitionType.CROSSFADE ||
      activeClip?.transitionType == TransitionType.DISSOLVE) &&
      !next.uri.startsWith("sample://") && !next.isReversed && !next.isFreezeFrame
  }
  val playbackPositionCallback = rememberUpdatedState(onPlaybackPositionChanged)
  val latestPlayheadMs = rememberUpdatedState(playheadMs)
  val latestIsPlaying = rememberUpdatedState(isPlaying)
  val latestPlaybackActive = rememberUpdatedState(isPlaybackActive)
  val aspectFloat = project.effectiveAspectRatioFloat.coerceIn(0.35f, 2.6f)
  val qualityFactor = remember(previewQuality) {
    EffectCanvasRenderer.particleFactorForQuality(previewQuality)
  }

  val isRealDeviceMedia = activeClip != null && !activeClip.uri.startsWith("sample://")

  // Real ExoPlayer instance for imported device video clips
  val exoPlayer = remember(context) {
    ExoPlayer.Builder(context).build().apply {
      repeatMode = Player.REPEAT_MODE_OFF
      volume = 1f
    }
  }
  DisposableEffect(exoPlayer) {
    onDispose { exoPlayer.release() }
  }

  val transitionPlayer = remember(context) {
    ExoPlayer.Builder(context).build().apply {
      repeatMode = Player.REPEAT_MODE_OFF
      volume = 0f
    }
  }
  DisposableEffect(transitionPlayer) {
    onDispose { transitionPlayer.release() }
  }
  var transitionPlayerClipId by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(nextTransitionClip?.id, nextTransitionClip?.uri, nextTransitionClip?.trimStartMs,
    transitionProgress, activeClip?.transitionDurationMs, isPlaying, isPlaybackActive) {
    val incoming = nextTransitionClip
    if (incoming == null) {
      transitionPlayer.pause()
      transitionPlayerClipId = null
    } else {
      if (transitionPlayerClipId != incoming.id) {
        transitionPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(incoming.uri)))
        transitionPlayer.prepare()
        transitionPlayerClipId = incoming.id
      }
      val incomingOffsetMs = (transitionProgress * (activeClip?.transitionDurationMs ?: 0L) *
        incoming.speed.coerceIn(0.2f, 5f)).toLong()
      val targetMs = (incoming.trimStartMs + incomingOffsetMs)
        .coerceIn(incoming.trimStartMs, incoming.trimEndMs.coerceAtLeast(incoming.trimStartMs))
      if (kotlin.math.abs(transitionPlayer.currentPosition - targetMs) > 80L) transitionPlayer.seekTo(targetMs)
      transitionPlayer.setPlaybackSpeed(incoming.speed.coerceIn(0.2f, 5f))
      if (isPlaying && isPlaybackActive && transitionProgress > 0f) transitionPlayer.play()
      else transitionPlayer.pause()
    }
  }

  // Independent audio-track players are required for multi-track timeline preview.
  // The main video player alone cannot play separately imported music/voiceover tracks.
  val audioPlayerKey = remember(project.audioClips) {
    project.audioClips.map { "${it.id}|${it.uri}|${it.trimStartMs}|${it.trimEndMs}" }
  }
  val audioPlayers = remember(context, audioPlayerKey) {
    project.audioClips
      .filter { !it.uri.startsWith("stock://") && !it.uri.startsWith("sample://") }
      .associate { audioClip ->
        val player = ExoPlayer.Builder(context).build()
        val item = MediaItem.Builder()
          .setUri(Uri.parse(audioClip.uri))
          .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
              .setStartPositionMs(audioClip.trimStartMs)
              .setEndPositionMs(audioClip.trimEndMs)
              .build()
          )
          .build()
        player.setMediaItem(item)
        player.prepare()
        audioClip.id to player
      }
  }
  DisposableEffect(audioPlayers) {
    onDispose { audioPlayers.values.forEach { it.release() } }
  }

  // Keep the audio sync loop alive instead of cancelling/restarting it on
  // every playhead frame. Recreating ExoPlayer work at 30-60 fps caused avoidable
  // scheduling pressure and could make long multi-track timelines stutter.
  LaunchedEffect(project.audioClips, project.tracks, audioPlayers) {
    while (true) {
      val timelinePositionMs = latestPlayheadMs.value
      val shouldPlay = latestIsPlaying.value && latestPlaybackActive.value
      project.audioClips.forEach { audioClip ->
        val player = audioPlayers[audioClip.id] ?: return@forEach
        val startMs = audioClip.timelineStartMs
        val endMs = startMs + audioClip.effectiveDurationMs
        val isInsideClip = timelinePositionMs >= startMs && timelinePositionMs < endMs
        val localTimelineMs = (timelinePositionMs - startMs).coerceIn(0L, audioClip.effectiveDurationMs)
        val fadeIn = if (audioClip.fadeInMs > 0L) {
          (localTimelineMs.toFloat() / audioClip.fadeInMs).coerceIn(0f, 1f)
        } else 1f
        val remainingMs = (audioClip.effectiveDurationMs - localTimelineMs).coerceAtLeast(0L)
        val fadeOut = if (audioClip.fadeOutMs > 0L) {
          (remainingMs.toFloat() / audioClip.fadeOutMs).coerceIn(0f, 1f)
        } else 1f
        val audioTrack = project.tracks.firstOrNull {
          it.kind == TrackKind.AUDIO && it.trackIndex == audioClip.trackIndex
        }
        val trackGain = if (audioTrack?.isMuted == true) 0f
          else (audioTrack?.volume ?: 1f).coerceIn(0f, 1f)
        player.volume = audioClip.volume.coerceIn(0f, 1f) * trackGain * minOf(fadeIn, fadeOut)

        if (!isInsideClip || !shouldPlay) {
          if (player.isPlaying) {
            player.pause()
            if (!isInsideClip) player.seekTo(0L)
          }
        } else {
          if (kotlin.math.abs(player.currentPosition - localTimelineMs) > 180L) {
            player.seekTo(localTimelineMs)
          }
          if (!player.isPlaying) player.play()
        }
      }
      kotlinx.coroutines.delay(if (shouldPlay) 80L else 160L)
    }
  }

  val grading = activeClip?.resolvedColorGrading()

  LaunchedEffect(
    activeClip?.id,
    activeClip?.uri,
    activeClip?.trimStartMs,
    activeClip?.trimEndMs,
    activeClip?.isFreezeFrame,
    activeClip?.freezeFrameAtMs,
    activeClip?.effects,
    activeClip?.filterType,
    grading,
    previewEffect,
    beforeAfterCompare,
    hardwareAcceleration
  ) {
    if (isRealDeviceMedia && activeClip != null) {
      val media3Effects = if (!beforeAfterCompare && hardwareAcceleration) {
        EffectEngine.buildMedia3EffectsForClip(activeClip, previewEffect)
      } else {
        emptyList()
      }
      val mediaItem = MediaItem.fromUri(Uri.parse(activeClip.uri))
      // Follow Media3's recommended setup order: source, effects, then prepare.
      exoPlayer.setMediaItem(mediaItem, activeState?.localTimeMs ?: activeClip.trimStartMs)
      try {
        exoPlayer.setVideoEffects(media3Effects)
      } catch (error: Exception) {
        Log.e("AuraPreview", "Unable to apply video effects; preview is running without GPU effects.", error)
      }
      exoPlayer.prepare()
      if (isPlaying && isPlaybackActive && !activeClip.isReversed && !activeClip.isFreezeFrame) exoPlayer.play() else exoPlayer.pause()
    } else {
      try {
        exoPlayer.setVideoEffects(emptyList())
      } catch (error: Exception) {
        Log.w("AuraPreview", "Unable to clear video effects.", error)
      }
      exoPlayer.stop()
    }
  }

  LaunchedEffect(activeClip?.volume, activeClip?.trackIndex, project.tracks, isRealDeviceMedia, isPlaybackActive) {
    val videoTrack = project.tracks.firstOrNull {
      it.kind == TrackKind.VIDEO && it.trackIndex == (activeClip?.trackIndex ?: 0)
    }
    val trackGain = if (videoTrack?.isMuted == true) 0f
      else (videoTrack?.volume ?: 1f).coerceIn(0f, 1f)
    exoPlayer.volume = if (isRealDeviceMedia && isPlaybackActive &&
      activeClip?.isReversed != true && activeClip?.isFreezeFrame != true) {
      (activeClip?.volume ?: 0f).coerceIn(0f, 1f) * trackGain
    } else {
      0f
    }
  }

  LaunchedEffect(
    playheadMs,
    isPlaying,
    isRealDeviceMedia,
    activeClip?.id,
    activeClip?.speed,
    activeClip?.speedCurve,
    activeClip?.isFreezeFrame,
    isPlaybackActive
  ) {
    if (isRealDeviceMedia && activeClip != null && isPlaybackActive) {
      val timelineOffsetMs = (playheadMs - clipStartTimelineMs)
        .coerceIn(0L, activeClip.effectiveDurationMs)
      val targetSpeed = VideoEngine.playbackSpeedAtTimelinePosition(activeClip, timelineOffsetMs)
      if (!activeClip.isReversed && !activeClip.isFreezeFrame &&
        abs(exoPlayer.playbackParameters.speed - targetSpeed) > 0.02f) {
        exoPlayer.setPlaybackSpeed(targetSpeed)
      }
      // ExoPlayer has no reverse playback mode. Reverse clips are driven by
      // timestamped seeks in the player-clock loop below; freeze frames stay paused.
      if (isPlaying && !activeClip.isFreezeFrame && !activeClip.isReversed) exoPlayer.play()
      else exoPlayer.pause()
    } else {
      exoPlayer.pause()
    }
  }

  LaunchedEffect(playheadMs, activeState?.localTimeMs, isPlaying, isRealDeviceMedia) {
    if (isRealDeviceMedia && activeState != null) {
      val target = activeState.localTimeMs
      // A large discrepancy means the user scrubbed the timeline. Small
      // differences are normal decoder latency and must not cause seek loops.
      if (kotlin.math.abs(exoPlayer.currentPosition - target) > 250L) {
        exoPlayer.seekTo(target)
      }
    }
  }

  // For imported media, the decoded player's clock drives the timeline.
  // This prevents the playhead from advancing while the video is buffering or stalled.
  LaunchedEffect(
    isPlaying,
    isPlaybackActive,
    usePlayerClock,
    isRealDeviceMedia,
    activeClip?.id,
    activeClip?.trimStartMs,
    activeClip?.trimEndMs,
    activeClip?.speed,
    activeClip?.isReversed,
    activeClip?.isFreezeFrame,
    clipStartTimelineMs
  ) {
    if (isPlaying && isPlaybackActive && usePlayerClock && isRealDeviceMedia && activeClip != null) {
      if (activeClip.isReversed) {
        // Media3 has no negative playback speed. Seek through source timestamps
        // while advancing the timeline from a monotonic clock; never play audio
        // from a clip whose picture is moving backwards.
        var timelinePositionMs = latestPlayheadMs.value.coerceIn(
          clipStartTimelineMs,
          clipStartTimelineMs + activeClip.effectiveDurationMs
        )
        var lastTickMs = SystemClock.elapsedRealtime()
        var lastSeekMs = 0L
        while (timelinePositionMs < clipStartTimelineMs + activeClip.effectiveDurationMs) {
          val nowMs = SystemClock.elapsedRealtime()
          val externallyRequestedPosition = latestPlayheadMs.value
          if (kotlin.math.abs(externallyRequestedPosition - timelinePositionMs) > 250L) {
            timelinePositionMs = externallyRequestedPosition.coerceIn(
              clipStartTimelineMs,
              clipStartTimelineMs + activeClip.effectiveDurationMs
            )
            lastTickMs = nowMs
          }
          val elapsedMs = (nowMs - lastTickMs).coerceAtLeast(1L)
          lastTickMs = nowMs
          timelinePositionMs = (timelinePositionMs + elapsedMs)
            .coerceAtMost(clipStartTimelineMs + activeClip.effectiveDurationMs)
          val targetSourceMs = VideoEngine.resolveActiveClip(project.videoClips, timelinePositionMs)
            ?.takeIf { it.clip.id == activeClip.id }?.localTimeMs ?: activeClip.trimStartMs
          if (nowMs - lastSeekMs >= 80L && exoPlayer.playbackState == Player.STATE_READY) {
            if (kotlin.math.abs(exoPlayer.currentPosition - targetSourceMs) > 35L) {
              exoPlayer.seekTo(targetSourceMs)
            }
            lastSeekMs = nowMs
          }
          playbackPositionCallback.value(timelinePositionMs)
          kotlinx.coroutines.delay(33L)
        }
        exoPlayer.pause()
        playbackPositionCallback.value(clipStartTimelineMs + activeClip.effectiveDurationMs)
      } else {
        while (true) {
          if (exoPlayer.playbackState == Player.STATE_ENDED) {
            playbackPositionCallback.value(clipStartTimelineMs + activeClip.effectiveDurationMs)
            break
          }
          if (exoPlayer.isPlaying) {
            val sourcePositionMs = exoPlayer.currentPosition
            if (sourcePositionMs >= activeClip.trimEndMs) {
              exoPlayer.pause()
              playbackPositionCallback.value(clipStartTimelineMs + activeClip.effectiveDurationMs)
              break
            }
            val sourceOffsetMs = (sourcePositionMs - activeClip.trimStartMs)
              .coerceIn(0L, (activeClip.trimEndMs - activeClip.trimStartMs).coerceAtLeast(0L))
            val timelineOffsetMs = (sourceOffsetMs / activeClip.speed.coerceIn(0.2f, 5f)).toLong()
            playbackPositionCallback.value(clipStartTimelineMs + timelineOffsetMs)
          }
          kotlinx.coroutines.delay(33L)
        }
      }
    }
  }

  val localTimeMs = activeState?.localTimeMs ?: 0L
  val activeColorMatrix = remember(activeClip, localTimeMs, previewEffect, beforeAfterCompare) {
    if (activeClip != null && !beforeAfterCompare) {
      EffectEngine.aggregateColorMatrix(activeClip, localTimeMs, previewEffect)
    } else {
      FilterEngine.calculateColorMatrix(FilterType.ORIGINAL, 0f, 1f, 1f, 0f)
    }
  }
  val cameraMotion = remember(activeClip, localTimeMs, previewEffect, beforeAfterCompare) {
    if (activeClip != null && !beforeAfterCompare) {
      EffectEngine.computeCameraMotion(activeClip.effects, localTimeMs, activeClip.effectiveDurationMs, previewEffect)
    } else {
      com.example.engine.CameraMotionState()
    }
  }

  val activeTextLayers = remember(project.textLayers, playheadMs) {
    project.textLayers.filter { layer ->
      playheadMs >= layer.timelineStartMs && playheadMs <= (layer.timelineStartMs + layer.durationMs)
    }
  }

  val activeOverlays = remember(project.overlays, playheadMs) {
    project.overlays.filter { ov ->
      playheadMs >= ov.timelineStartMs && playheadMs < (ov.timelineStartMs + ov.durationMs)
    }
  }
  val activeSecondaryVideoClips = remember(project.videoClips, playheadMs) {
    project.videoClips.filter { clip ->
      clip.trackIndex > 0 && !clip.uri.startsWith("sample://") &&
        playheadMs >= clip.timelineStartMs &&
        playheadMs < clip.timelineStartMs + clip.effectiveDurationMs
    }.sortedBy { it.trackIndex }
  }

  var aspectMenuExpanded by remember { mutableStateOf(false) }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .background(Color(0xFF040508))
      .testTag("video_preview_container"),
    contentAlignment = Alignment.Center
  ) {
    // Aspect Ratio Canvas Container
    Box(
      modifier = Modifier
        .padding(vertical = 8.dp, horizontal = 12.dp)
        .aspectRatio(aspectFloat)
        .clip(RoundedCornerShape(10.dp))
        .background(Color(0xFF0B0E17))
        .border(1.dp, StudioCardBorder, RoundedCornerShape(10.dp)),
      contentAlignment = Alignment.Center
    ) {
      if (nextTransitionClip != null && transitionProgress > 0f) {
        AndroidView(
          factory = { ctx ->
            PlayerView(ctx).apply {
              useController = false
              player = transitionPlayer
            }
          },
          modifier = Modifier.fillMaxSize()
        )
      }

      if (activeClip != null) {
        val transitionProgress = activeState.transitionProgress
        val transitionType = activeClip.transitionType

        // Masking shape
        val maskShape = when (activeClip.maskType) {
          MaskType.CIRCLE -> CircleShape
          MaskType.RECTANGLE -> RoundedCornerShape(24.dp)
          MaskType.LINEAR_TOP -> GenericShape { size, _ ->
            moveTo(0f, size.height * 0.15f)
            lineTo(size.width, size.height * 0.15f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
          }
          MaskType.SPLIT_VERTICAL -> GenericShape { size, _ ->
            moveTo(0f, 0f)
            lineTo(size.width * 0.5f, 0f)
            lineTo(size.width * 0.5f, size.height)
            lineTo(0f, size.height)
            close()
          }
          MaskType.NONE -> RectangleShape
        }
        val transitionShape = if (transitionType == TransitionType.WIPE_RIGHT && transitionProgress > 0f) {
          GenericShape { size, _ ->
            val visibleWidth = size.width * (1f - transitionProgress.coerceIn(0f, 1f))
            moveTo(0f, 0f)
            lineTo(visibleWidth, 0f)
            lineTo(visibleWidth, size.height)
            lineTo(0f, size.height)
            close()
          }
        } else RectangleShape

        val cropScaleX = 1f / (activeClip.cropRight - activeClip.cropLeft).coerceIn(0.2f, 1f)
        val cropScaleY = 1f / (activeClip.cropBottom - activeClip.cropTop).coerceIn(0.2f, 1f)
        val useCanvasMotion = !isRealDeviceMedia || !hardwareAcceleration
        val transZoom = if (transitionType == TransitionType.ZOOM_IN && transitionProgress > 0f) (1f + transitionProgress * 0.35f) else 1f
        val motionScaleX = activeState.interpolatedScale * maxOf(cropScaleX, cropScaleY) *
          (if (useCanvasMotion) cameraMotion.scaleX else 1f) * transZoom
        val motionScaleY = activeState.interpolatedScale * maxOf(cropScaleX, cropScaleY) *
          (if (useCanvasMotion) cameraMotion.scaleY else 1f) * transZoom

        val totalBlurDp = remember(activeClip.effects, previewEffect, localTimeMs, beforeAfterCompare) {
          if (beforeAfterCompare) 0f
          else buildList {
            addAll(activeClip.effects)
            if (previewEffect != null) add(previewEffect)
          }.maxOfOrNull { item ->
            val r = EffectEngine.resolveEffectAtTime(item, localTimeMs)
            if (!r.isActiveAtTime) 0f else r.blurAmount * r.intensity * r.opacity
          } ?: 0f
        }

        Box(
          modifier = Modifier
            .fillMaxSize()
            .clip(if (isRealDeviceMedia) RectangleShape else maskShape)
            .clip(transitionShape)
            .graphicsLayer {
              val transitionOffsetX = when (transitionType) {
                TransitionType.SLIDE_LEFT -> -size.width * transitionProgress
                TransitionType.GLITCH_CUT -> kotlin.math.sin(transitionProgress * 95f) * size.width * 0.012f
                else -> 0f
              }
              val transitionAlpha = when (transitionType) {
                TransitionType.CROSSFADE, TransitionType.DISSOLVE -> 1f - transitionProgress
                else -> 1f
              }
              scaleX = motionScaleX
              scaleY = motionScaleY
              rotationZ = activeState.interpolatedRotation + (if (useCanvasMotion) cameraMotion.rotationDeg else 0f)
              translationX = (activeState.interpolatedOffsetX + (if (useCanvasMotion) cameraMotion.offsetXNorm else 0f)) * size.width + transitionOffsetX
              translationY = (activeState.interpolatedOffsetY + (if (useCanvasMotion) cameraMotion.offsetYNorm else 0f)) * size.height
              alpha = activeState.interpolatedOpacity.coerceIn(0f, 1f) * transitionAlpha
            }
            .then(
              if (totalBlurDp > 0.4f && useCanvasMotion) {
                Modifier.blur(totalBlurDp.coerceAtMost(24f).dp)
              } else Modifier
            )
        ) {
          if (isRealDeviceMedia) {
            AndroidView(
              factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null, false) as PlayerView).apply {
                  player = exoPlayer
                }
              },
              modifier = Modifier.fillMaxSize()
            )
          } else {
            // Procedural Frame Renderer reacting to FilterType + ColorGrading + Aggregated Effect ColorMatrix
            val (c1, c2) = when (activeClip.filterType) {
              FilterType.CYBERPUNK -> Color(0xFF0E7490) to Color(0xFF38BDF8)
              FilterType.CINEMATIC_TEAL -> Color(0xFF0F766E) to Color(0xFFC2410C)
              FilterType.NOIR -> Color(0xFF3F3F46) to Color(0xFF18181B)
              FilterType.WARM_SUNSET -> Color(0xFFD97706) to Color(0xFF991B1B)
              FilterType.EMERALD -> Color(0xFF059669) to Color(0xFF0F172A)
              FilterType.COOL_ICE -> Color(0xFF0284C7) to Color(0xFF1E293B)
              FilterType.VINTAGE_VHS -> Color(0xFF92400E) to Color(0xFF3F6212)
              FilterType.KODAK_PORTRA -> Color(0xFFB45309) to Color(0xFF1F2937)
              FilterType.BLEACH_BYPASS -> Color(0xFF475569) to Color(0xFF0F172A)
              FilterType.ORIGINAL -> Color(0xFF1D4ED8) to Color(0xFF0F172A)
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
              val t = (playheadMs % 4000L) / 4000f
              val shiftX = sin(t * Math.PI * 2).toFloat() * size.width * 0.15f
              val mv = activeColorMatrix.values
              val tintBoost = transformColorByMatrix(c1, mv).copy(alpha = 0.92f)
              val adjustedSecondary = transformColorByMatrix(c2, mv).copy(alpha = 0.95f)
              val bgShadow = transformColorByMatrix(Color(0xFF05070D), mv).copy(alpha = 1f)

              drawRect(
                brush = Brush.radialGradient(
                  colors = listOf(tintBoost, adjustedSecondary, bgShadow),
                  center = Offset(size.width * 0.5f + shiftX, size.height * 0.42f),
                  radius = size.maxDimension * 0.85f
                )
              )
            }

            Column(
              modifier = Modifier
                .align(Alignment.Center)
                .padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Text(
                text = activeClip.title.uppercase(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.36f),
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center
              )
              if (activeClip.isFreezeFrame) {
                Text(
                  text = "FREEZE FRAME",
                  style = MaterialTheme.typography.labelSmall,
                  color = AccentAmber,
                  modifier = Modifier.padding(top = 4.dp)
                )
              }
            }
          }

          // Active Effects + Live Preview Visual Compositing (260 Effects Engine)
          if (!beforeAfterCompare) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              drawAuraEffects(
                effects = activeClip.effects,
                localTimeMs = localTimeMs,
                extraPreviewEffect = previewEffect,
                qualityFactor = qualityFactor,
                drawColorWashForSample = !isRealDeviceMedia || !hardwareAcceleration
              )
            }

            // Vignette Overlay
            val vig = (grading?.vignette ?: activeClip.vignette).coerceIn(0f, 0.95f)
            if (vig > 0f) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(
                    Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = vig)))
                  )
              )
            }
          }

          // Flash transition visual
          if (transitionType == TransitionType.FLASH_WHITE && transitionProgress > 0f) {
            Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = transitionProgress * 0.7f)))
          }
        }

        if (previewEffect != null) {
          val previewDef = remember(previewEffect) { EffectCatalog.resolveForItem(previewEffect) }
          Surface(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .padding(8.dp),
            shape = RoundedCornerShape(6.dp),
            color = Color(0xDD06070B),
            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.7f))
          ) {
            Text(
              text = "LIVE PREVIEW: ${previewDef.name}",
              style = MaterialTheme.typography.labelSmall,
              color = AccentCyan,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
        }

        // Before / After Comparison Split Line
        if (beforeAfterCompare) {
          Box(
            modifier = Modifier
              .fillMaxHeight()
              .fillMaxWidth(compareSplitFraction)
              .align(Alignment.CenterStart)
              .background(Color.Black.copy(alpha = 0.18f))
          ) {
            Text(
              text = "BEFORE (RAW)",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .background(Color(0xAA06070B), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
            )
          }
          Box(
            modifier = Modifier
              .align(Alignment.Center)
              .width(2.dp)
              .fillMaxHeight()
              .background(AccentCyan)
          )
        }

        // Secondary video tracks are shown as synchronized PIP layers.
        activeSecondaryVideoClips.forEachIndexed { index, clip ->
          val layerState = VideoEngine.resolveActiveClip(
            listOf(clip),
            (playheadMs - clip.timelineStartMs).coerceAtLeast(0L)
          )
          if (layerState != null) {
            PipVideoOverlay(
              uri = clip.uri,
              localTimeMs = layerState.localTimeMs,
              isPlaying = isPlaying,
              scale = clip.scale,
              rotation = clip.rotationDegrees.toFloat(),
              opacity = clip.opacity,
              stackIndex = index,
              positionX = (0.72f + clip.offsetX * 0.35f).coerceIn(0f, 1f),
              positionY = (0.78f + clip.offsetY * 0.35f).coerceIn(0f, 1f),
              isReversed = clip.isReversed,
              isFreezeFrame = clip.isFreezeFrame
            )
          }
        }

        // Active overlays are composited as actual media when their source is a URI.
        // PIP videos use an independent player so the main preview clock remains stable.
        activeOverlays.forEach { ov ->
          val sourceUri = Uri.parse(ov.symbolOrUri)
          val hasMediaUri = sourceUri.scheme in setOf("content", "file", "http", "https")
          when {
            ov.kind == OverlayKind.PIP_VIDEO && hasMediaUri -> {
              PipVideoOverlay(
                uri = ov.symbolOrUri,
                localTimeMs = (playheadMs - ov.timelineStartMs).coerceAtLeast(0L),
                isPlaying = isPlaying,
                scale = ov.scale,
                rotation = ov.rotation,
                opacity = ov.opacity,
                stackIndex = 0,
                positionX = ov.positionX,
                positionY = ov.positionY,
                isReversed = false,
                isFreezeFrame = false
              )
            }
            ov.kind == OverlayKind.STICKER && hasMediaUri -> {
              BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val stickerSize = maxWidth * 0.22f * ov.scale.coerceIn(0.25f, 3f)
                AsyncImage(
                  model = sourceUri,
                  contentDescription = ov.label,
                  modifier = Modifier
                    .offset(
                      x = maxWidth * ov.positionX.coerceIn(0f, 1f) - stickerSize / 2,
                      y = maxHeight * ov.positionY.coerceIn(0f, 1f) - stickerSize / 2
                    )
                    .size(stickerSize)
                    .graphicsLayer {
                      alpha = ov.opacity.coerceIn(0f, 1f)
                      rotationZ = ov.rotation
                    }
                )
              }
            }
            else -> {
              Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.TopEnd) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = Color(0x9906070B),
                  border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.6f))
                ) {
                  Text(
                    text = "${ov.symbolOrUri} ${ov.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentAmber,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                  )
                }
              }
            }
          }
        }

        // Active Text Layers with Bundled Fonts & Animations
        for (layer in activeTextLayers) {
          val progress = ((playheadMs - layer.timelineStartMs).toFloat() / layer.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
          val animAlpha = when (layer.animationType) {
            TextAnimType.FADE -> if (progress < 0.2f) progress / 0.2f else if (progress > 0.8f) (1f - progress) / 0.2f else 1f
            TextAnimType.POP_IN -> if (progress < 0.15f) progress / 0.15f else 1f
            else -> 1f
          }
          val animScale = when (layer.animationType) {
            TextAnimType.BOUNCE -> if (progress < 0.2f) 0.8f + ((progress / 0.2f) * 0.25f) else 1f
            TextAnimType.POP_IN -> if (progress < 0.15f) 0.7f + ((progress / 0.15f) * 0.3f) else 1f
            else -> 1f
          }
          val animOffsetY = if (layer.animationType == TextAnimType.SLIDE_UP && progress < 0.25f) {
            (1f - progress / 0.25f) * 48f
          } else 0f
          val glowRadius = if (layer.animationType == TextAnimType.GLOW_PULSE) {
            6f + abs(sin(progress * 6f)) * 12f
          } else layer.shadowBlur

          val textColor = runCatching { Color(android.graphics.Color.parseColor(layer.textColorHex)) }.getOrDefault(Color.White)
          val shadowColor = runCatching { Color(android.graphics.Color.parseColor(layer.shadowColorHex)) }.getOrDefault(Color.Black)
          val bgColor = layer.backgroundHex?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() }
          val fontFamily = StudioFontCatalog.resolve(layer.fontFamilyKey)

          val visibleText = if (layer.animationType == TextAnimType.TYPEWRITER) {
            val count = (layer.text.length * (progress / 0.7f).coerceIn(0f, 1f)).toInt().coerceAtLeast(1)
            layer.text.take(count)
          } else layer.text

          Box(
            modifier = Modifier
              .fillMaxSize()
              .alpha(animAlpha.coerceIn(0f, 1f))
              .graphicsLayer {
                scaleX = animScale * layer.scale
                scaleY = animScale * layer.scale
                rotationZ = layer.rotation
                translationY = animOffsetY
              },
            contentAlignment = when {
              layer.positionY < 0.35f && layer.positionX < 0.35f -> Alignment.TopStart
              layer.positionY < 0.35f && layer.positionX > 0.65f -> Alignment.TopEnd
              layer.positionY < 0.35f -> Alignment.TopCenter
              layer.positionY > 0.65f && layer.positionX < 0.35f -> Alignment.BottomStart
              layer.positionY > 0.65f && layer.positionX > 0.65f -> Alignment.BottomEnd
              layer.positionY > 0.65f -> Alignment.BottomCenter
              layer.positionX < 0.35f -> Alignment.CenterStart
              layer.positionX > 0.65f -> Alignment.CenterEnd
              else -> Alignment.Center
            }
          ) {
            val align = when (layer.alignment) {
              TextAlignMode.LEFT -> TextAlign.Start
              TextAlignMode.RIGHT -> TextAlign.End
              TextAlignMode.CENTER -> TextAlign.Center
            }
            Box(
              modifier = Modifier
                .padding(16.dp)
                .then(
                  if (bgColor != null) {
                    Modifier
                      .clip(RoundedCornerShape(layer.backgroundRadiusDp.dp))
                      .background(bgColor)
                      .padding(horizontal = 12.dp, vertical = 6.dp)
                  } else Modifier
                )
            ) {
              Text(
                text = visibleText,
                color = textColor,
                style = TextStyle(
                  fontFamily = fontFamily,
                  fontWeight = if (layer.isBold) FontWeight.Bold else FontWeight.Normal,
                  fontSize = layer.fontSizeSp.sp,
                  letterSpacing = layer.letterSpacingSp.sp,
                  shadow = if (layer.hasShadow || layer.animationType == TextAnimType.GLOW_PULSE) {
                    Shadow(
                      color = if (layer.animationType == TextAnimType.GLOW_PULSE) textColor else shadowColor,
                      offset = if (layer.animationType == TextAnimType.GLOW_PULSE) Offset.Zero else Offset(3f, 3f),
                      blurRadius = glowRadius
                    )
                  } else null,
                  textAlign = align
                )
              )
            }
          }
        }
      } else {
        Text(
          text = "No clips on timeline\nTap Media to import",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
          textAlign = TextAlign.Center
        )
      }

      // Top-Left Timecode
      TimecodeBadge(
        currentTimecode = VideoEngine.formatTimecode(playheadMs, project.targetFps),
        totalTimecode = VideoEngine.formatTimecode(project.totalDurationMs, project.targetFps),
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(8.dp)
      )

      // Top-Right Quick Controls: Compare, Quality, Aspect, Fullscreen
      Row(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onToggleCompare)
            .testTag("preview_compare_btn"),
          shape = RoundedCornerShape(6.dp),
          color = if (beforeAfterCompare) AccentCyan else Color(0xBB06070B),
          border = BorderStroke(1.dp, StudioCardBorder)
        ) {
          Icon(
            Icons.Default.Compare,
            contentDescription = "Before/After Compare",
            tint = if (beforeAfterCompare) Color.Black else TextPrimary,
            modifier = Modifier.padding(5.dp).size(14.dp)
          )
        }

        Box {
          Surface(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .clickable { aspectMenuExpanded = true }
              .testTag("preview_aspect_btn"),
            shape = RoundedCornerShape(6.dp),
            color = Color(0xBB06070B),
            border = BorderStroke(1.dp, StudioCardBorder)
          ) {
            Text(
              text = "${project.effectiveAspectLabel} • ${previewQuality.substringBefore(" ")}",
              style = MaterialTheme.typography.labelSmall,
              color = AccentCyan,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
            )
          }
          DropdownMenu(
            expanded = aspectMenuExpanded,
            onDismissRequest = { aspectMenuExpanded = false },
            modifier = Modifier.background(StudioSurfaceElevated)
          ) {
            AspectRatio.entries.filter { it != AspectRatio.CUSTOM }.forEach { ratio ->
              DropdownMenuItem(
                text = { Text("${ratio.label} (${ratio.platformTag})", color = TextPrimary) },
                onClick = { aspectMenuExpanded = false; onChangeAspectRatio(ratio) }
              )
            }
            DropdownMenuItem(
              text = { Text("Quality: $previewQuality (Tap to switch)", color = AccentCyan) },
              onClick = { aspectMenuExpanded = false; onCycleQuality() }
            )
          }
        }

        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onToggleFullscreen)
            .testTag("preview_fullscreen_btn"),
          shape = RoundedCornerShape(6.dp),
          color = Color(0xBB06070B),
          border = BorderStroke(1.dp, StudioCardBorder)
        ) {
          Icon(
            imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
            contentDescription = "Fullscreen Preview",
            tint = TextPrimary,
            modifier = Modifier.padding(5.dp).size(14.dp)
          )
        }
      }
    }
  }
}


@Composable
private fun PipVideoOverlay(
  uri: String,
  localTimeMs: Long,
  isPlaying: Boolean,
  scale: Float,
  rotation: Float,
  opacity: Float,
  stackIndex: Int,
  positionX: Float,
  positionY: Float,
  isReversed: Boolean,
  isFreezeFrame: Boolean
) {
  val context = LocalContext.current
  val pipPlayer = remember(context, uri) {
    ExoPlayer.Builder(context).build().apply {
      repeatMode = Player.REPEAT_MODE_OFF
      volume = 0f
    }
  }
  DisposableEffect(pipPlayer) {
    onDispose { pipPlayer.release() }
  }
  LaunchedEffect(pipPlayer, uri) {
    // Start at the current timeline source timestamp, including when the user
    // opens a PIP clip while the editor is paused after scrubbing.
    pipPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(uri)), localTimeMs)
    pipPlayer.prepare()
  }
  val latestLocalTimeMs = androidx.compose.runtime.rememberUpdatedState(localTimeMs)
  LaunchedEffect(pipPlayer, isPlaying, isReversed, isFreezeFrame) {
    if (isPlaying && isReversed) {
      // Reverse PIP uses sparse seeks; do not run the decoder forward.
      pipPlayer.pause()
      while (true) {
        val targetMs = latestLocalTimeMs.value
        if (kotlin.math.abs(pipPlayer.currentPosition - targetMs) > 45L) {
          pipPlayer.seekTo(targetMs)
        }
        kotlinx.coroutines.delay(80L)
      }
    } else if (isPlaying && !isFreezeFrame) {
      pipPlayer.play()
      while (true) {
        val targetMs = latestLocalTimeMs.value
        if (kotlin.math.abs(pipPlayer.currentPosition - targetMs) > 180L) {
          pipPlayer.seekTo(targetMs)
        }
        if (!pipPlayer.isPlaying) pipPlayer.play()
        kotlinx.coroutines.delay(100L)
      }
    } else {
      pipPlayer.pause()
      androidx.compose.runtime.snapshotFlow { latestLocalTimeMs.value }.collect { targetMs ->
        val thresholdMs = if (isFreezeFrame || isReversed) 45L else 180L
        if (kotlin.math.abs(pipPlayer.currentPosition - targetMs) > thresholdMs) {
          pipPlayer.seekTo(targetMs)
        }
      }
    }
  }
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val targetX = positionX.coerceIn(0f, 1f)
    val targetY = (positionY + stackIndex * 0.10f).coerceIn(0f, 1f)
    AndroidView(
      factory = { ctx ->
        PlayerView(ctx).apply {
          useController = false
          player = pipPlayer
        }
      },
      modifier = Modifier
        .offset(
          x = maxWidth * targetX - 66.dp,
          y = maxHeight * targetY - 37.dp
        )
        .width(132.dp)
        .aspectRatio(16f / 9f)
        .clip(RoundedCornerShape(10.dp))
        .graphicsLayer {
          scaleX = scale.coerceIn(0.25f, 3f)
          scaleY = scale.coerceIn(0.25f, 3f)
          rotationZ = rotation
          alpha = opacity.coerceIn(0f, 1f)
        }
    )
  }
}

private fun transformColorByMatrix(color: Color, m: FloatArray): Color {
  if (m.size < 20) return color
  val r = color.red * 255f
  val g = color.green * 255f
  val b = color.blue * 255f
  val nr = ((m[0] * r + m[1] * g + m[2] * b + m[4]) / 255f).coerceIn(0f, 1f)
  val ng = ((m[5] * r + m[6] * g + m[7] * b + m[9]) / 255f).coerceIn(0f, 1f)
  val nb = ((m[10] * r + m[11] * g + m[12] * b + m[14]) / 255f).coerceIn(0f, 1f)
  return Color(red = nr, green = ng, blue = nb, alpha = color.alpha)
}

