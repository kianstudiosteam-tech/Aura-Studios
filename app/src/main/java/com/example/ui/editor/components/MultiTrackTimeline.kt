package com.example.ui.editor.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.Project
import com.example.core.model.TrackKind
import com.example.core.model.TrackMeta
import com.example.core.model.TransitionType
import com.example.engine.AudioEngine
import com.example.engine.VideoEngine
import com.example.ui.editor.TrackType
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentIceBlue
import com.example.ui.theme.AccentMagenta
import com.example.ui.theme.AccentMint
import com.example.ui.theme.PlayheadColor
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTimelineBg
import com.example.ui.theme.StudioTimelineRuler
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TimecodeStyle
import com.example.ui.theme.TrackAudioBorder
import com.example.ui.theme.TrackAudioSurface
import com.example.ui.theme.TrackOverlayBorder
import com.example.ui.theme.TrackOverlaySurface
import com.example.ui.theme.TrackTextBorder
import com.example.ui.theme.TrackTextSurface
import com.example.ui.theme.TrackVideoBorder
import com.example.ui.theme.TrackVideoSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MultiTrackTimeline(
  project: Project,
  playheadMs: Long,
  zoom: Float,
  isSnapEnabled: Boolean,
  selectedClipId: String?,
  selectedTrackType: TrackType,
  onSeek: (Long) -> Unit,
  onSelectClip: (String, TrackType) -> Unit,
  onAddMedia: () -> Unit,
  onAddText: () -> Unit,
  onAddTrack: (TrackKind) -> Unit,
  onToggleTrackVisibility: (String) -> Unit,
  onToggleTrackMute: (String) -> Unit,
  onToggleTrackLock: (String) -> Unit,
  onToggleSnap: () -> Unit,
  onShiftItemOffset: (String, TrackType, Long) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val densityScale = LocalDensity.current.density
  val msToDp = (80f * zoom) / 1000f
  val totalTimelineWidthDp = (project.totalDurationMs * msToDp).coerceAtLeast(350f).dp
  val hScrollState = rememberScrollState()
  fun timelinePositionToMs(positionXPx: Float): Long =
    (((positionXPx + hScrollState.value) / densityScale) / msToDp)
      .toLong()
      .coerceIn(0L, project.totalDurationMs)
  val vScrollState = rememberScrollState()
  var addTrackMenuExpanded by remember { mutableStateOf(false) }

  // Dynamic tracks list; fallback to default if empty
  val tracks = project.tracks.ifEmpty { Project.defaultTracks() }

  // Filmstrip thumbnails cache for real video URIs
  var filmstrips by remember(project.id) { mutableStateOf<Map<String, List<Bitmap>>>(emptyMap()) }
  LaunchedEffect(project.videoClips.map { it.uri }) {
    val updated = filmstrips.toMutableMap()
    withContext(Dispatchers.IO) {
      project.videoClips.forEach { clip ->
        if (!clip.uri.startsWith("sample://") && !updated.containsKey(clip.uri)) {
          val frames = VideoEngine.extractThumbnailsForClip(context, clip.uri, count = 4)
          if (frames.isNotEmpty()) updated[clip.uri] = frames
        }
      }
    }
    filmstrips = updated
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .background(StudioTimelineBg)
      .testTag("multi_track_timeline")
  ) {
    // Left Track Header Column (Visibility, Mute, Lock, Add Track, Snap)
    Column(
      modifier = Modifier
        .width(84.dp)
        .fillMaxHeight()
        .background(Color(0xFF080A0F))
        .border(1.dp, StudioCardBorder)
        .verticalScroll(vScrollState)
    ) {
      // Ruler Header: Snap + Add Track
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(28.dp)
          .border(1.dp, StudioTimelineRuler)
          .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (isSnapEnabled) AccentCyan.copy(alpha = 0.2f) else Color.Transparent)
            .clickable(onClick = onToggleSnap)
            .testTag("timeline_snap_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            Icons.Default.GridOn,
            contentDescription = "Snap Toggle",
            tint = if (isSnapEnabled) AccentCyan else TextSecondary,
            modifier = Modifier.size(13.dp)
          )
        }

        Box {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(StudioSurfaceElevated)
              .clickable { addTrackMenuExpanded = true }
              .padding(horizontal = 5.dp, vertical = 2.dp)
              .testTag("timeline_add_track_btn"),
            contentAlignment = Alignment.Center
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Add, contentDescription = "Add Track", tint = AccentCyan, modifier = Modifier.size(12.dp))
              Text("TRK", style = MaterialTheme.typography.labelSmall, color = AccentCyan, fontSize = 8.sp)
            }
          }
          DropdownMenu(
            expanded = addTrackMenuExpanded,
            onDismissRequest = { addTrackMenuExpanded = false },
            modifier = Modifier.background(StudioSurfaceElevated)
          ) {
            DropdownMenuItem(
              text = { Text("+ Video Track", color = TextPrimary) },
              onClick = { addTrackMenuExpanded = false; onAddTrack(TrackKind.VIDEO) }
            )
            DropdownMenuItem(
              text = { Text("+ Audio Track", color = TextPrimary) },
              onClick = { addTrackMenuExpanded = false; onAddTrack(TrackKind.AUDIO) }
            )
            DropdownMenuItem(
              text = { Text("+ Text Track", color = TextPrimary) },
              onClick = { addTrackMenuExpanded = false; onAddTrack(TrackKind.TEXT) }
            )
            DropdownMenuItem(
              text = { Text("+ Overlay / FX Track", color = TextPrimary) },
              onClick = { addTrackMenuExpanded = false; onAddTrack(TrackKind.OVERLAY) }
            )
          }
        }
      }

      // Per-Track Controls
      tracks.forEach { track ->
        val rowHeight = when (track.kind) {
          TrackKind.VIDEO -> 56.dp
          TrackKind.AUDIO -> 44.dp
          TrackKind.TEXT -> 38.dp
          TrackKind.OVERLAY -> 38.dp
        }
        val trackColor = when (track.kind) {
          TrackKind.VIDEO -> AccentCyan
          TrackKind.AUDIO -> AccentMint
          TrackKind.TEXT -> AccentIceBlue
          TrackKind.OVERLAY -> AccentAmber
        }
        val trackIcon = when (track.kind) {
          TrackKind.VIDEO -> Icons.Default.Videocam
          TrackKind.AUDIO -> Icons.Default.MusicNote
          TrackKind.TEXT -> Icons.Default.TextFields
          TrackKind.OVERLAY -> Icons.Default.AutoFixHigh
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .border(1.dp, StudioTimelineRuler)
            .padding(horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(
            modifier = Modifier
              .clickable {
                when (track.kind) {
                  TrackKind.VIDEO, TrackKind.AUDIO -> onAddMedia()
                  TrackKind.TEXT -> onAddText()
                  TrackKind.OVERLAY -> {}
                }
              },
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Icon(trackIcon, contentDescription = track.label, tint = trackColor, modifier = Modifier.size(13.dp))
            Text(track.label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontSize = 9.sp)
          }

          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(
              imageVector = if (track.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
              contentDescription = "Visibility",
              tint = if (track.isVisible) TextSecondary else Color(0xFF475569),
              modifier = Modifier
                .size(14.dp)
                .clickable { onToggleTrackVisibility(track.id) }
            )
            if (track.kind == TrackKind.VIDEO || track.kind == TrackKind.AUDIO) {
              Icon(
                imageVector = if (track.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                contentDescription = "Mute",
                tint = if (track.isMuted) AccentMagenta else TextSecondary,
                modifier = Modifier
                  .size(14.dp)
                  .clickable { onToggleTrackMute(track.id) }
              )
            }
            Icon(
              imageVector = if (track.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
              contentDescription = "Lock",
              tint = if (track.isLocked) AccentAmber else TextSecondary,
              modifier = Modifier
                .size(14.dp)
                .clickable { onToggleTrackLock(track.id) }
            )
          }
        }
      }
    }

    // Right Scrollable Tracks + Scrubber Area
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
        .horizontalScroll(hScrollState)
        .verticalScroll(vScrollState)
        .pointerInput(project.totalDurationMs, msToDp) {
          detectTapGestures { offset ->
            onSeek(timelinePositionToMs(offset.x))
          }
        }

    ) {
      Box(
        modifier = Modifier
          .width(totalTimelineWidthDp + 220.dp)
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          // 1. Time Ruler
          TimelineRulerRow(
            totalDurationMs = project.totalDurationMs,
            msToDp = msToDp,
            modifier = Modifier
              .fillMaxWidth()
              .height(28.dp)
              .background(Color(0xFF0D1018))
              .border(1.dp, StudioTimelineRuler)
          )

          // 2. Dynamic Track Rows
          tracks.forEach { track ->
            val trackAlpha = if (track.isVisible) 1f else 0.35f
            when (track.kind) {
              TrackKind.VIDEO -> {
                val trackClips = project.videoClips.filter { it.trackIndex == track.trackIndex }
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .alpha(trackAlpha)
                    .padding(vertical = 3.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  trackClips.forEachIndexed { index, clip ->
                    val clipWidthDp = (clip.effectiveDurationMs * msToDp).coerceAtLeast(44f).dp
                    val isSelected = clip.id == selectedClipId && selectedTrackType == TrackType.VIDEO
                    val frames = filmstrips[clip.uri].orEmpty()

                    Surface(
                      modifier = Modifier
                        .width(clipWidthDp)
                        .height(50.dp)
                        .padding(end = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectClip(clip.id, TrackType.VIDEO) }
                        .testTag("timeline_clip_${clip.id}"),
                      shape = RoundedCornerShape(8.dp),
                      color = TrackVideoSurface,
                      border = BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) AccentCyan else TrackVideoBorder.copy(alpha = 0.6f)
                      )
                    ) {
                      Box(modifier = Modifier.fillMaxSize()) {
                        // Real filmstrip frames if device URI
                        if (frames.isNotEmpty()) {
                          Row(modifier = Modifier.fillMaxSize().alpha(0.45f)) {
                            frames.forEach { bmp ->
                              Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                              )
                            }
                          }
                        }

                        Row(
                          modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                          Column(modifier = Modifier.weight(1f)) {
                            Text(
                              text = "${index + 1}. ${clip.title}",
                              style = MaterialTheme.typography.labelSmall,
                              color = Color.White,
                              fontWeight = FontWeight.Bold,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                              Text(
                                text = "${VideoEngine.formatDurationFriendly(clip.effectiveDurationMs)} • ${clip.speed}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 9.sp
                              )
                              if (clip.keyframes.isNotEmpty()) {
                                Icon(Icons.Default.Diamond, contentDescription = "Keyframes", tint = AccentAmber, modifier = Modifier.size(10.dp))
                              }
                            }
                          }

                          if (clip.transitionType != TransitionType.NONE) {
                            Box(
                              modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(AccentMagenta)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                              Text(
                                text = clip.transitionType.displayName.take(3).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                              )
                            }
                          }
                        }
                      }
                    }
                  }
                }
              }

              TrackKind.AUDIO -> {
                val trackAudios = project.audioClips.filter { it.trackIndex == track.trackIndex }
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .alpha(trackAlpha)
                    .padding(vertical = 3.dp)
                ) {
                  trackAudios.forEach { audio ->
                    val audioWidthDp = (audio.effectiveDurationMs * msToDp).coerceAtLeast(42f).dp
                    val audioOffsetDp = (audio.timelineStartMs * msToDp).dp
                    val isSelected = audio.id == selectedClipId && selectedTrackType == TrackType.AUDIO
                    var dragAccum by remember { mutableFloatStateOf(0f) }

                    Surface(
                      modifier = Modifier
                        .offset { IntOffset(audioOffsetDp.toPx().toInt(), 0) }
                        .width(audioWidthDp)
                        .height(38.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSelectClip(audio.id, TrackType.AUDIO) }
                        .pointerInput(audio.id, track.isLocked, msToDp) {
                          if (!track.isLocked) {
                            detectHorizontalDragGestures(
                              onDragEnd = { dragAccum = 0f }
                            ) { change, dragAmount ->
                              change.consume()
                              dragAccum += dragAmount
                              val deltaMs = (dragAccum / (msToDp * density)).toLong()
                              if (kotlin.math.abs(deltaMs) >= 120L) {
                                onShiftItemOffset(audio.id, TrackType.AUDIO, deltaMs)
                                dragAccum = 0f
                              }
                            }
                          }
                        }
                        .testTag("timeline_audio_${audio.id}"),
                      shape = RoundedCornerShape(6.dp),
                      color = TrackAudioSurface,
                      border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) AccentCyan else TrackAudioBorder)
                    ) {
                      Row(
                        modifier = Modifier
                          .fillMaxSize()
                          .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        val waveform = remember(audio.id) { AudioEngine.generateWaveformBars(audio.id, 20) }
                        Row(
                          modifier = Modifier.weight(1f).height(20.dp),
                          horizontalArrangement = Arrangement.spacedBy(2.dp),
                          verticalAlignment = Alignment.CenterVertically
                        ) {
                          waveform.forEach { ratio ->
                            Box(
                              modifier = Modifier
                                .width(2.dp)
                                .height((18 * ratio).dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(TrackAudioBorder.copy(alpha = 0.85f))
                            )
                          }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                          text = audio.title,
                          style = MaterialTheme.typography.labelSmall,
                          color = Color.White,
                          fontSize = 9.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }
                  }
                }
              }

              TrackKind.TEXT -> {
                val trackTexts = project.textLayers.filter { it.trackIndex == track.trackIndex }
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .alpha(trackAlpha)
                    .padding(vertical = 2.dp)
                ) {
                  trackTexts.forEach { textLayer ->
                    val textWidthDp = (textLayer.durationMs * msToDp).coerceAtLeast(42f).dp
                    val textOffsetDp = (textLayer.timelineStartMs * msToDp).dp
                    val isSelected = textLayer.id == selectedClipId && selectedTrackType == TrackType.TEXT
                    var dragAccum by remember { mutableFloatStateOf(0f) }

                    Surface(
                      modifier = Modifier
                        .offset { IntOffset(textOffsetDp.toPx().toInt(), 0) }
                        .width(textWidthDp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSelectClip(textLayer.id, TrackType.TEXT) }
                        .pointerInput(textLayer.id, track.isLocked, msToDp) {
                          if (!track.isLocked) {
                            detectHorizontalDragGestures(onDragEnd = { dragAccum = 0f }) { change, dragAmount ->
                              change.consume()
                              dragAccum += dragAmount
                              val deltaMs = (dragAccum / (msToDp * density)).toLong()
                              if (kotlin.math.abs(deltaMs) >= 120L) {
                                onShiftItemOffset(textLayer.id, TrackType.TEXT, deltaMs)
                                dragAccum = 0f
                              }
                            }
                          }
                        }
                        .testTag("timeline_text_${textLayer.id}"),
                      shape = RoundedCornerShape(6.dp),
                      color = TrackTextSurface,
                      border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) AccentCyan else TrackTextBorder)
                    ) {
                      Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Text(
                          text = "T: ${textLayer.text}",
                          style = MaterialTheme.typography.labelSmall,
                          color = Color.White,
                          fontSize = 10.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }
                  }
                }
              }

              TrackKind.OVERLAY -> {
                val trackOverlays = project.overlays.filter { it.trackIndex == track.trackIndex }
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .alpha(trackAlpha)
                    .padding(vertical = 2.dp)
                ) {
                  trackOverlays.forEach { ov ->
                    val ovWidthDp = (ov.durationMs * msToDp).coerceAtLeast(42f).dp
                    val ovOffsetDp = (ov.timelineStartMs * msToDp).dp
                    val isSelected = ov.id == selectedClipId && selectedTrackType == TrackType.OVERLAY

                    Surface(
                      modifier = Modifier
                        .offset { IntOffset(ovOffsetDp.toPx().toInt(), 0) }
                        .width(ovWidthDp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSelectClip(ov.id, TrackType.OVERLAY) }
                        .testTag("timeline_overlay_${ov.id}"),
                      shape = RoundedCornerShape(6.dp),
                      color = TrackOverlaySurface,
                      border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) AccentCyan else TrackOverlayBorder)
                    ) {
                      Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Text(
                          text = "${ov.symbolOrUri} ${ov.label}",
                          style = MaterialTheme.typography.labelSmall,
                          color = AccentAmber,
                          fontSize = 10.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }

        // Interactive Playhead Line
        val playheadOffsetDp = (playheadMs * msToDp).dp
        Box(
          modifier = Modifier
            .offset { IntOffset(playheadOffsetDp.toPx().toInt(), 0) }
            .width(2.dp)
            .fillMaxHeight()
            .background(PlayheadColor)
            .pointerInput(playheadMs, msToDp, densityScale) {
              detectHorizontalDragGestures { change, dragAmount ->
                change.consume()
                val deltaMs = (dragAmount / (densityScale * msToDp)).toLong()
                onSeek((playheadMs + deltaMs).coerceIn(0L, project.totalDurationMs))
              }
            }
        ) {
          Box(
            modifier = Modifier
              .size(14.dp)
              .offset(x = (-6).dp, y = 0.dp)
              .clip(CircleShape)
              .background(PlayheadColor)
              .border(1.dp, Color.White, CircleShape)
          )
        }
      }
    }
  }
}

@Composable
fun TimelineRulerRow(
  totalDurationMs: Long,
  msToDp: Float,
  modifier: Modifier = Modifier
) {
  val secondsCount = (totalDurationMs / 1000L).toInt() + 2
  Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
    for (sec in 0..secondsCount) {
      Box(
        modifier = Modifier.width((1000L * msToDp).dp).fillMaxHeight(),
        contentAlignment = Alignment.CenterStart
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(modifier = Modifier.width(1.dp).height(12.dp).background(TextSecondary.copy(alpha = 0.5f)))
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = String.format("%02d:%02d", sec / 60, sec % 60),
            style = TimecodeStyle,
            color = TextSecondary,
            fontSize = 9.sp
          )
        }
      }
    }
  }
}
