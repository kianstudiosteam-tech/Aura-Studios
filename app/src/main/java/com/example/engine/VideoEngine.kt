package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.core.model.Keyframe
import com.example.core.model.SpeedCurveType
import com.example.core.model.VideoClip
import java.util.UUID
import kotlin.math.sin

data class ActiveClipState(
  val clip: VideoClip,
  val clipIndex: Int,
  val clipStartTimelineMs: Long,
  val localTimeMs: Long,
  val nextClip: VideoClip? = null,
  val transitionProgress: Float = 0f,
  val interpolatedScale: Float = clip.scale,
  val interpolatedOffsetX: Float = clip.offsetX,
  val interpolatedOffsetY: Float = clip.offsetY,
  val interpolatedRotation: Float = clip.rotationDegrees.toFloat(),
  val interpolatedOpacity: Float = clip.opacity
)

data class ProbedMediaMetadata(
  val durationMs: Long,
  val width: Int,
  val height: Int,
  val thumbnail: Bitmap?
)

object VideoEngine {

  fun resolveActiveClip(
    clips: List<VideoClip>,
    playheadMs: Long
  ): ActiveClipState? {
    val mainClips = clips.filter { it.trackIndex == 0 }.ifEmpty { clips }
    if (mainClips.isEmpty()) return null

    var accumulatedMs = 0L
    for (i in mainClips.indices) {
      val clip = mainClips[i]
      val duration = clip.effectiveDurationMs
      if (i > 0) {
        val previous = mainClips[i - 1]
        if (previous.transitionType == com.example.core.model.TransitionType.CROSSFADE ||
          previous.transitionType == com.example.core.model.TransitionType.DISSOLVE) {
          accumulatedMs -= previous.transitionDurationMs.coerceIn(1L, minOf(previous.effectiveDurationMs, duration))
        }
      }
      val clipStartMs = accumulatedMs
      val clipEnd = clipStartMs + duration

      // Timeline clips occupy half-open intervals so an exact cut point
      // resolves to the next clip rather than briefly keeping the previous one.
      if ((playheadMs >= clipStartMs && playheadMs < clipEnd) ||
        (i == mainClips.lastIndex && playheadMs == clipEnd)) {
        val rawOffset = (playheadMs - clipStartMs).coerceAtLeast(0L)
        val localOffset = if (clip.isFreezeFrame) 0L else sourceOffsetAtTimelinePosition(clip, rawOffset, duration)
        val localTime = if (clip.isFreezeFrame) {
          clip.freezeFrameAtMs.coerceIn(0L, clip.sourceDurationMs)
        } else if (clip.isReversed) {
          (clip.trimEndMs - 1L - localOffset).coerceIn(clip.trimStartMs, (clip.trimEndMs - 1L).coerceAtLeast(clip.trimStartMs))
        } else {
          (clip.trimStartMs + localOffset).coerceIn(clip.trimStartMs, clip.trimEndMs)
        }

        val nextClip = mainClips.getOrNull(i + 1)
        val remainingInClip = clipEnd - playheadMs
        val transitionDurationMs = if (nextClip != null &&
          (clip.transitionType == com.example.core.model.TransitionType.CROSSFADE ||
            clip.transitionType == com.example.core.model.TransitionType.DISSOLVE)) {
          clip.transitionDurationMs.coerceIn(1L, minOf(duration, nextClip.effectiveDurationMs))
        } else clip.transitionDurationMs.coerceIn(0L, duration)
        val transitionProgress = if (nextClip != null && remainingInClip <= transitionDurationMs && transitionDurationMs > 0L) {
          1f - (remainingInClip.toFloat() / transitionDurationMs.toFloat())
        } else {
          0f
        }

        val kf = interpolateKeyframes(clip, rawOffset)
        return ActiveClipState(
          clip = clip,
          clipIndex = i,
          clipStartTimelineMs = clipStartMs,
          localTimeMs = localTime,
          nextClip = nextClip,
          transitionProgress = transitionProgress.coerceIn(0f, 1f),
          interpolatedScale = kf.scale,
          interpolatedOffsetX = kf.offsetX,
          interpolatedOffsetY = kf.offsetY,
          interpolatedRotation = kf.rotation,
          interpolatedOpacity = kf.opacity
        )
      }
      accumulatedMs = clipEnd
    }

    // Do not wrap the preview back to the first clip after the project ends.
    // Returning null lets the preview show its empty/end state instead of
    // unexpectedly displaying the opening frame while the playhead is past EOF.
    return null
  }

  /**
   * Returns the instantaneous source playback rate required to follow the same
   * normalized speed curve used by resolveActiveClip. The editor's timer remains
   * authoritative for non-uniform curves, while ExoPlayer follows this rate so
   * it does not repeatedly seek back to the timeline on every frame.
   */
  fun playbackSpeedAtTimelinePosition(clip: VideoClip, timelineOffsetMs: Long): Float {
    val totalMs = clip.effectiveDurationMs.coerceAtLeast(1L)
    val p = (timelineOffsetMs.toDouble() / totalMs.toDouble()).coerceIn(0.0, 1.0)
    val (instantaneous, average) = when (clip.speedCurve) {
      SpeedCurveType.UNIFORM -> 1.0 to 1.0
      SpeedCurveType.HERO_RAMP -> (if (p < 0.35) 1.55 else if (p < 0.65) 0.45 else 1.55) to 1.22
      SpeedCurveType.BULLET -> (if (p < 0.20) 1.80 else if (p < 0.80) 0.35 else 1.80) to 0.93
      SpeedCurveType.FLASH_IN -> (2.0 - 1.2 * p) to 1.40
      SpeedCurveType.FLASH_OUT -> (0.8 + 1.4 * p) to 1.50
    }
    return (clip.speed.toDouble() * instantaneous / average)
      .toFloat()
      .coerceIn(0.2f, 5f)
  }

  /**
   * Converts timeline time to source-media time by integrating the speed curve.
   * Multiplying elapsed time by the instantaneous speed is incorrect for ramps:
   * it makes scrubbing jump to the wrong source frame and causes playback drift.
   * Curves are normalized by their mean so the final timeline frame still lands
   * exactly on trimEndMs while preserving the clip's configured overall speed.
   */
  private fun sourceOffsetAtTimelinePosition(
    clip: VideoClip,
    offsetMs: Long,
    totalMs: Long
  ): Long {
    val safeTotalMs = totalMs.coerceAtLeast(1L)
    val trimSpanMs = (clip.trimEndMs - clip.trimStartMs).coerceAtLeast(0L)
    // Avoid floating-point truncation (for example 3999.999...) at the exact
    // timeline endpoint; the normalized curve must land exactly on trimEndMs.
    if (offsetMs >= safeTotalMs) return trimSpanMs

    val progress = (offsetMs.toDouble() / safeTotalMs.toDouble()).coerceIn(0.0, 1.0)

    fun integratePiecewise(
      p: Double,
      firstEnd: Double,
      firstSpeed: Double,
      secondEnd: Double,
      secondSpeed: Double,
      finalSpeed: Double
    ): Double {
      val first = minOf(p, firstEnd) * firstSpeed
      val second = (minOf(p, secondEnd) - firstEnd).coerceAtLeast(0.0) * secondSpeed
      val third = (p - secondEnd).coerceAtLeast(0.0) * finalSpeed
      return first + second + third
    }

    val integrated = when (clip.speedCurve) {
      SpeedCurveType.UNIFORM -> progress
      SpeedCurveType.HERO_RAMP -> integratePiecewise(progress, 0.35, 1.55, 0.65, 0.45, 1.55)
      SpeedCurveType.BULLET -> integratePiecewise(progress, 0.20, 1.80, 0.80, 0.35, 1.80)
      SpeedCurveType.FLASH_IN -> 2.0 * progress - 0.6 * progress * progress
      SpeedCurveType.FLASH_OUT -> 0.8 * progress + 0.7 * progress * progress
    }
    val average = when (clip.speedCurve) {
      SpeedCurveType.UNIFORM -> 1.0
      SpeedCurveType.HERO_RAMP -> 1.22
      SpeedCurveType.BULLET -> 0.93
      SpeedCurveType.FLASH_IN -> 1.40
      SpeedCurveType.FLASH_OUT -> 1.50
    }
    val sourceOffset = safeTotalMs.toDouble() * clip.speed.coerceIn(0.2f, 5.0f) *
      (integrated / average)
    return sourceOffset.toLong().coerceIn(0L, (clip.trimEndMs - clip.trimStartMs).coerceAtLeast(0L))
  }

  private fun interpolateKeyframes(clip: VideoClip, localOffsetMs: Long): Keyframe {
    if (clip.keyframes.isEmpty()) {
      return Keyframe(
        localTimeMs = localOffsetMs,
        scale = clip.scale,
        offsetX = clip.offsetX,
        offsetY = clip.offsetY,
        rotation = clip.rotationDegrees.toFloat(),
        opacity = clip.opacity
      )
    }
    val sorted = clip.keyframes.sortedBy { it.localTimeMs }
    if (localOffsetMs <= sorted.first().localTimeMs) return sorted.first()
    if (localOffsetMs >= sorted.last().localTimeMs) return sorted.last()

    for (i in 0 until sorted.lastIndex) {
      val a = sorted[i]
      val b = sorted[i + 1]
      if (localOffsetMs in a.localTimeMs..b.localTimeMs) {
        val span = (b.localTimeMs - a.localTimeMs).coerceAtLeast(1L).toFloat()
        val t = (localOffsetMs - a.localTimeMs) / span
        return Keyframe(
          localTimeMs = localOffsetMs,
          scale = a.scale + (b.scale - a.scale) * t,
          offsetX = a.offsetX + (b.offsetX - a.offsetX) * t,
          offsetY = a.offsetY + (b.offsetY - a.offsetY) * t,
          rotation = a.rotation + (b.rotation - a.rotation) * t,
          opacity = a.opacity + (b.opacity - a.opacity) * t
        )
      }
    }
    return sorted.last()
  }

  fun splitClipAtPlayhead(
    clips: List<VideoClip>,
    playheadMs: Long
  ): List<VideoClip> {
    val activeState = resolveActiveClip(clips, playheadMs) ?: return clips
    val target = activeState.clip
    val splitLocalTime = activeState.localTimeMs

    if (splitLocalTime - target.trimStartMs < 200L || target.trimEndMs - splitLocalTime < 200L) {
      return clips
    }

    val firstHalf = target.copy(
      id = UUID.randomUUID().toString(),
      trimEndMs = splitLocalTime
    )
    val secondHalf = target.copy(
      id = UUID.randomUUID().toString(),
      trimStartMs = splitLocalTime
    )

    val mutable = clips.toMutableList()
    val actualIndex = mutable.indexOfFirst { it.id == target.id }
    if (actualIndex != -1) {
      mutable.removeAt(actualIndex)
      mutable.add(actualIndex, secondHalf)
      mutable.add(actualIndex, firstHalf)
    }
    return mutable
  }

  fun mergeWithNextClip(
    clips: List<VideoClip>,
    clipId: String
  ): List<VideoClip> {
    val idx = clips.indexOfFirst { it.id == clipId }
    if (idx == -1 || idx >= clips.lastIndex) return clips
    val first = clips[idx]
    val second = clips[idx + 1]
    if (first.uri == second.uri) {
      val merged = first.copy(
        trimStartMs = minOf(first.trimStartMs, second.trimStartMs),
        trimEndMs = maxOf(first.trimEndMs, second.trimEndMs)
      )
      val mutable = clips.toMutableList()
      mutable.removeAt(idx + 1)
      mutable[idx] = merged
      return mutable
    }
    return clips
  }

  fun createFreezeFrame(
    clips: List<VideoClip>,
    playheadMs: Long
  ): List<VideoClip> {
    val active = resolveActiveClip(clips, playheadMs) ?: return clips
    val target = active.clip
    val freezeClip = target.copy(
      id = UUID.randomUUID().toString(),
      title = "${target.title} (Freeze)",
      isFreezeFrame = true,
      freezeFrameAtMs = active.localTimeMs
    )
    val mutable = clips.toMutableList()
    val idx = mutable.indexOfFirst { it.id == target.id }
    if (idx != -1) {
      mutable.add(idx + 1, freezeClip)
    }
    return mutable
  }

  fun trimClip(
    clips: List<VideoClip>,
    clipId: String,
    newTrimStartMs: Long? = null,
    newTrimEndMs: Long? = null
  ): List<VideoClip> {
    return clips.map { clip ->
      if (clip.id == clipId) {
        val start = (newTrimStartMs ?: clip.trimStartMs).coerceIn(0L, clip.sourceDurationMs - 200L)
        val end = (newTrimEndMs ?: clip.trimEndMs).coerceIn(start + 200L, clip.sourceDurationMs)
        clip.copy(trimStartMs = start, trimEndMs = end)
      } else {
        clip
      }
    }
  }

  fun duplicateClip(
    clips: List<VideoClip>,
    clipId: String
  ): List<VideoClip> {
    val index = clips.indexOfFirst { it.id == clipId }
    if (index == -1) return clips
    val original = clips[index]
    val copy = original.copy(
      id = UUID.randomUUID().toString(),
      title = "${original.title} (Copy)"
    )
    val mutable = clips.toMutableList()
    mutable.add(index + 1, copy)
    return mutable
  }

  fun deleteClip(
    clips: List<VideoClip>,
    clipId: String
  ): List<VideoClip> {
    return clips.filterNot { it.id == clipId }
  }

  fun moveClip(
    clips: List<VideoClip>,
    fromIndex: Int,
    toIndex: Int
  ): List<VideoClip> {
    if (fromIndex !in clips.indices || toIndex !in clips.indices || fromIndex == toIndex) {
      return clips
    }
    val mutable = clips.toMutableList()
    val item = mutable.removeAt(fromIndex)
    mutable.add(toIndex, item)
    return mutable
  }

  fun probeMediaMetadata(context: Context, uriString: String): ProbedMediaMetadata {
    if (uriString.startsWith("sample://")) {
      return ProbedMediaMetadata(durationMs = 8000L, width = 1080, height = 1920, thumbnail = null)
    }
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, Uri.parse(uriString))
      val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 10000L
      val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
      val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
      // Import only lightweight metadata. Decoding a full-resolution frame here is
      // unnecessary (the picker never uses this thumbnail) and can exhaust memory or
      // crash native codec code on high-resolution/device-specific videos.
      ProbedMediaMetadata(duration.coerceAtLeast(500L), width, height, null)
    } catch (_: Exception) {
      ProbedMediaMetadata(durationMs = 10000L, width = 1080, height = 1920, thumbnail = null)
    } finally {
      try { retriever.release() } catch (_: Exception) {}
    }
  }

  fun extractThumbnailsForClip(context: Context, uriString: String, count: Int = 5): List<Bitmap> {
    if (uriString.startsWith("sample://")) return emptyList()
    val retriever = MediaMetadataRetriever()
    val bitmaps = mutableListOf<Bitmap>()
    return try {
      retriever.setDataSource(context, Uri.parse(uriString))
      val durationUs = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L) * 1000L
      for (i in 0 until count) {
        val timeUs = (durationUs * i) / count.coerceAtLeast(1)
        val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        if (frame != null) {
          val scaled = Bitmap.createScaledBitmap(frame, 120, 90, true)
          if (scaled != frame) frame.recycle()
          bitmaps.add(scaled)
        }
      }
      bitmaps
    } catch (_: Exception) {
      emptyList()
    } finally {
      try { retriever.release() } catch (_: Exception) {}
    }
  }

  fun formatTimecode(ms: Long, fps: Int = 30): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val frames = ((safeMs % 1000L) * fps / 1000L).toInt()
    return String.format("%02d:%02d:%02d", minutes, seconds, frames)
  }

  fun formatDurationFriendly(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000f
    return if (totalSeconds < 60) {
      String.format("%.1fs", totalSeconds)
    } else {
      val min = (totalSeconds / 60).toInt()
      val sec = (totalSeconds % 60).toInt()
      "${min}m ${sec}s"
    }
  }
}
