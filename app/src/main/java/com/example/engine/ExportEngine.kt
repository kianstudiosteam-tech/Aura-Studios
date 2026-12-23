package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaMetadataRetriever
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.OverlaySettings
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.C
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.DefaultGainProvider
import androidx.media3.common.audio.GainProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Size
import androidx.media3.effect.CanvasOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.core.model.FilterType
import com.example.core.model.OverlayKind
import com.example.core.model.Project
import com.example.core.model.TextAnimType
import com.example.core.model.TextAlignMode
import com.example.core.model.TrackKind
import com.example.core.model.VideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.math.ceil

data class ExportSettings(
  val resolutionLabel: String = "1080p FHD",
  val width: Int = 1080,
  val height: Int = 1920,
  val fps: Int = 30,
  val bitrateMbps: Float = 16.0f,
  val videoCodec: String = "H.264 (AVC)",
  val audioCodec: String = "AAC-LC",
  val audioBitrateKbps: Int = 320
) {
  companion object {
    fun presetsFor(canvasWidth: Int, canvasHeight: Int): List<ExportSettings> {
      val ratio = if (canvasHeight > 0) canvasWidth.toFloat() / canvasHeight.toFloat() else (9f / 16f)
      fun dimsForShortEdge(targetShort: Int): Pair<Int, Int> {
        return if (ratio < 1f) {
          val w = ((targetShort / 2) * 2).coerceAtLeast(320)
          val h = (((targetShort / ratio).toInt() / 2) * 2).coerceAtLeast(320)
          w to h
        } else {
          val h = ((targetShort / 2) * 2).coerceAtLeast(320)
          val w = (((targetShort * ratio).toInt() / 2) * 2).coerceAtLeast(320)
          w to h
        }
      }
      val (w480, h480) = dimsForShortEdge(480)
      val (w720, h720) = dimsForShortEdge(720)
      val (w1080, h1080) = dimsForShortEdge(1080)
      val (w1440, h1440) = dimsForShortEdge(1440)
      val (w4k, h4k) = dimsForShortEdge(2160)

      return listOf(
        ExportSettings("480p SD", w480, h480, 30, 4f),
        ExportSettings("720p HD", w720, h720, 30, 8f),
        ExportSettings("1080p FHD", w1080, h1080, 30, 16f),
        ExportSettings("1440p QHD", w1440, h1440, 60, 28f),
        ExportSettings("4K Ultra HD", w4k, h4k, 60, 48f)
      )
    }
  }
}

sealed interface ExportState {
  data object Idle : ExportState
  data class Rendering(
    val progress: Float,
    val currentFrame: Int,
    val totalFrames: Int,
    val stage: String,
    val estimatedSecondsRemaining: Int
  ) : ExportState
  data class Completed(
    val outputPath: String,
    val galleryUriString: String?,
    val fileSizeFormatted: String,
    val durationFormatted: String
  ) : ExportState
  data class Error(val message: String) : ExportState
}

object ExportEngine {

  /**
   * Uniform speed uses Media3's SpeedProvider. Reverse clips are exported as
   * timestamped still-frame sequences; reverse audio is muted. Freeze frames
   * use a timed still-image input instead.
   */
  fun isUniformSpeedExportSupported(clip: VideoClip): Boolean =
    !clip.isFreezeFrame &&
      clip.speed.isFinite() &&
      clip.speed in 0.2f..5f &&
      clip.speedCurve == com.example.core.model.SpeedCurveType.UNIFORM

  /** Freeze frames are exported as timed still-image inputs, not normal-speed video. */
  fun isClipExportSupported(clip: VideoClip): Boolean =
    if (clip.isFreezeFrame) {
      !clip.isReversed && clip.speedCurve == com.example.core.model.SpeedCurveType.UNIFORM
    } else {
      isUniformSpeedExportSupported(clip)
    }

  /** Validates secondary tracks before they are composed as full-duration PIP sequences. */
  fun isPipTrackTimelineSupported(clips: List<VideoClip>, mainDurationMs: Long): Boolean {
    if (clips.isEmpty()) return true
    return clips.groupBy { it.trackIndex }.values.all { trackClips ->
      val ordered = trackClips.sortedBy { it.timelineStartMs }
      ordered.all { clip ->
        clip.trackIndex > 0 &&
          clip.timelineStartMs >= 0L &&
          clip.timelineStartMs + clip.effectiveDurationMs <= mainDurationMs &&
          !clip.isReversed &&
          isClipExportSupported(clip) &&
          clip.keyframes.isEmpty() &&
          !clip.chromaKey.enabled &&
          clip.cropLeft == 0f && clip.cropTop == 0f &&
          clip.cropRight == 1f && clip.cropBottom == 1f &&
          clip.transitionType == com.example.core.model.TransitionType.NONE
      } && ordered.zipWithNext().all { (first, second) ->
        first.timelineStartMs + first.effectiveDurationMs <= second.timelineStartMs
      }
    }
  }

  fun calculateMainClipTimelineStarts(clips: List<VideoClip>): Map<String, Long> {
    val starts = linkedMapOf<String, Long>()
    var cursor = 0L
    clips.forEachIndexed { index, clip ->
      if (index > 0) {
        val previous = clips[index - 1]
        if (previous.transitionType == com.example.core.model.TransitionType.CROSSFADE ||
          previous.transitionType == com.example.core.model.TransitionType.DISSOLVE) {
          cursor -= previous.transitionDurationMs.coerceIn(1L, minOf(previous.effectiveDurationMs, clip.effectiveDurationMs))
        }
      }
      starts[clip.id] = cursor
      cursor += clip.effectiveDurationMs
    }
    return starts
  }

  fun estimateFileSizeMb(durationSeconds: Float, bitrateMbps: Float, audioKbps: Int = 320): Float {
    val videoMb = (durationSeconds * bitrateMbps) / 8f
    val audioMb = (durationSeconds * (audioKbps / 1000f)) / 8f
    return videoMb + audioMb
  }

  @OptIn(UnstableApi::class)
  fun executeExport(
    context: Context,
    project: Project,
    settings: ExportSettings
  ): Flow<ExportState> = callbackFlow {
    val outputDir = File(context.filesDir, "exports").apply { mkdirs() }
    val safeName = project.name.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "AuraExport" }
    val outputFile = File(outputDir, "${safeName}_${System.currentTimeMillis()}.mp4")

    val mainVideoClips = project.videoClips.filter { it.trackIndex == 0 }
    val secondaryTrackClips = project.videoClips.filter { it.trackIndex > 0 }
    val pipOverlayItems = project.overlays.filter { it.kind == OverlayKind.PIP_VIDEO }
    val maxTrackIndex = project.videoClips.maxOfOrNull { it.trackIndex } ?: 0
    val pipOverlayClips = pipOverlayItems.mapIndexed { index, overlay ->
      val durationMs = overlay.durationMs.coerceAtLeast(100L)
      VideoClip(
        id = overlay.id,
        uri = overlay.symbolOrUri,
        title = overlay.label,
        sourceDurationMs = durationMs,
        trimStartMs = 0L,
        trimEndMs = durationMs,
        trackIndex = maxTrackIndex + index + 1,
        timelineStartMs = overlay.timelineStartMs,
        scale = overlay.scale,
        rotationDegrees = overlay.rotation.toInt(),
        opacity = overlay.opacity
      )
    }
    val secondaryVideoClips = secondaryTrackClips + pipOverlayClips
    val pipPositions = buildMap {
      secondaryTrackClips.forEach { clip ->
        put(clip.id, (0.72f + clip.offsetX * 0.35f).coerceIn(0f, 1f) to
          (0.78f + clip.offsetY * 0.35f).coerceIn(0f, 1f))
      }
      pipOverlayItems.forEach { overlay ->
        put(overlay.id, overlay.positionX.coerceIn(0f, 1f) to overlay.positionY.coerceIn(0f, 1f))
      }
    }
    val mainTimelineStarts = calculateMainClipTimelineStarts(mainVideoClips)
    val mainVideoDurationMs = mainVideoClips.lastOrNull()?.let { (mainTimelineStarts[it.id] ?: 0L) + it.effectiveDurationMs } ?: 0L
    val hasOnlyRealFiles = mainVideoClips.isNotEmpty() &&
      (project.videoClips.map { it.uri } + pipOverlayItems.map { it.symbolOrUri })
        .all { !it.startsWith("sample://") }

    // sample:// entries are editor placeholders, not decodable media files.
    // The old fallback silently exported a generated gradient/title card and
    // dropped the actual source video and audio, which looked like a successful
    // export while discarding the user's edit. Fail clearly instead.
    if (!hasOnlyRealFiles) {
      trySend(
        ExportState.Error(
          "برای خروجی واقعی، کلیپ نمونه را با یک ویدیوی واردشده از دستگاه جایگزین کنید. کلیپ‌های sample:// فایل ویدیویی واقعی ندارند."
        )
      )
      close()
      return@callbackFlow
    }

    val unsupportedVideoTracks = !isPipTrackTimelineSupported(secondaryVideoClips, mainVideoDurationMs)
    val unsupportedClipEdits = mainVideoClips.any { clip ->
      !isClipExportSupported(clip) ||
        clip.opacity != 1f || clip.offsetX != 0f || clip.offsetY != 0f ||
        clip.keyframes.isNotEmpty() ||
        clip.chromaKey.enabled || clip.cropLeft != 0f || clip.cropTop != 0f ||
        clip.cropRight != 1f || clip.cropBottom != 1f
    }
    val unsupportedAudioEdits = project.audioClips.any { audioClip ->
      audioClip.eqBassDb != 0f || audioClip.eqMidDb != 0f ||
        audioClip.eqTrebleDb != 0f || audioClip.noiseReduction
    }
    val unsupportedOverlays = project.overlays.any { overlay ->
      !(overlay.symbolOrUri.startsWith("content://") || overlay.symbolOrUri.startsWith("file://"))
    }
    if (unsupportedVideoTracks || unsupportedClipEdits || unsupportedAudioEdits || unsupportedOverlays) {
      trySend(
        ExportState.Error(
          "این پروژه از قابلیت‌هایی استفاده می‌کند که هنوز در مسیر خروجی نهایی پیاده‌سازی نشده‌اند (مثل لایه ویدیویی دوم، ترنزیشن، سرعت متغیر، ماسک، جابه‌جایی Keyframe، Overlay یا EQ). برای جلوگیری از خروجی ناقص، فعلاً Export متوقف شد."
        )
      )
      close()
      return@callbackFlow
    }

    val unresolvedStockTracks = project.audioClips.filter {
      it.uri.startsWith("stock://") || it.uri.startsWith("sample://")
    }
    if (unresolvedStockTracks.isNotEmpty()) {
      trySend(
        ExportState.Error(
          "در این نسخه، موسیقی‌ها و افکت‌های صوتی نمایشی هنوز فایل صوتی واقعی ندارند. آن‌ها را با فایل صوتی واردشده جایگزین کنید."
        )
      )
      close()
      return@callbackFlow
    }

    // Decode local sticker/light overlays off the main thread so export never
    // blocks the editor while opening large image assets.
    val overlayBitmaps = try {
      withContext(Dispatchers.IO) {
        project.overlays.filter { it.kind != OverlayKind.PIP_VIDEO }.associate { overlay ->
          overlay.id to (loadOverlayBitmap(context, overlay.symbolOrUri)
            ?: throw IllegalStateException("Could not decode overlay image: ${overlay.label}"))
        }
      }
    } catch (error: Exception) {
      trySend(ExportState.Error("بارگذاری تصویر لایه ناموفق بود: ${error.localizedMessage ?: "فایل تصویر نامعتبر"}"))
      close()
      return@callbackFlow
    }

    // Extract freeze-frame sources off the main thread. Media3 Transformer
    // treats a still image with an explicit duration as a normal video segment.
    val freezeFrameFiles = try {
      withContext(Dispatchers.IO) {
        project.videoClips.filter { it.isFreezeFrame }.associate { clip ->
          clip.id to extractFreezeFrameImage(context, clip, outputDir)
        }
      }
    } catch (error: Exception) {
      overlayBitmaps.values.forEach { it.recycle() }
      trySend(ExportState.Error("استخراج فریم ثابت ناموفق بود: ${error.localizedMessage ?: "خطای فایل ویدیو"}"))
      close()
      return@callbackFlow
    }

    // Reverse clips become a timed sequence of still frames in reverse source order.
    // Reverse audio is intentionally muted; audio reversal is not part of this pipeline.
    val reverseFrameFiles = try {
      withContext(Dispatchers.IO) {
        mainVideoClips.filter { it.isReversed }.associate { clip ->
          clip.id to extractReverseFrames(context, clip, outputDir, settings.fps)
        }
      }
    } catch (error: Exception) {
      freezeFrameFiles.values.forEach { it.delete() }
      overlayBitmaps.values.forEach { it.recycle() }
      trySend(ExportState.Error("ساخت فریم‌های معکوس ناموفق بود: ${error.localizedMessage ?: "خطای خواندن ویدیو"}"))
      close()
      return@callbackFlow
    }

    // Generate timeline silence files off the main thread; large offsets must
    // never block the UI while the Transformer composition is being assembled.
    val transparentImageFile = if (secondaryVideoClips.isNotEmpty()) {
      withContext(Dispatchers.IO) { createTransparentImage(File(outputDir, "pip_transparent.png")) }
    } else null

    val silenceFiles = withContext(Dispatchers.IO) {
      project.audioClips.filter { it.timelineStartMs > 0L }.associate { audioClip ->
        audioClip.id to createSilenceWav(
          File(outputDir, "silence_${audioClip.id.hashCode()}.wav"),
          audioClip.timelineStartMs
        )
      }
    }

    if (hasOnlyRealFiles) {
      // Real Media3 Transformer Pipeline
      val mainHandler = Handler(Looper.getMainLooper())
      var transformer: Transformer? = null
      var pollingRunnable: Runnable? = null

      mainHandler.post {
        try {
          var clipTimelineCursorMs = 0L
          val mainClipEditedItems = mainVideoClips.map { clip ->
            val clipTimelineStartMs = mainTimelineStarts[clip.id] ?: clipTimelineCursorMs
            clipTimelineCursorMs = clipTimelineStartMs + clip.effectiveDurationMs
            val mediaItems = if (clip.isReversed) {
              val frames = reverseFrameFiles[clip.id] ?: throw IllegalStateException("Reverse frames were not prepared.")
              val frameMs = (1000L / settings.fps.coerceIn(24, 60)).coerceAtLeast(1L)
              frames.mapIndexed { index, frame ->
                val duration = minOf(frameMs, (clip.effectiveDurationMs - index * frameMs).coerceAtLeast(1L))
                MediaItem.Builder().setUri(Uri.fromFile(frame)).setImageDurationMs(duration).build()
              }
            } else listOf(if (clip.isFreezeFrame) {
              val stillFile = freezeFrameFiles[clip.id]
                ?: throw IllegalStateException("Freeze-frame image was not prepared.")
              MediaItem.Builder()
                .setUri(Uri.fromFile(stillFile))
                .setImageDurationMs(clip.effectiveDurationMs)
                .build()
            } else {
              MediaItem.Builder()
                .setUri(clip.uri)
                .setClippingConfiguration(
                  MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs)
                    .setEndPositionMs(clip.trimEndMs)
                    .build()
                )
                .build()
            })

            val videoEffects = mutableListOf<Effect>()
            if (clip.rotationDegrees != 0 || clip.scale != 1f) {
              videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                  .setRotationDegrees(clip.rotationDegrees.toFloat())
                  .setScale(clip.scale, clip.scale)
                  .build()
              )
            }
            videoEffects.addAll(
              EffectEngine.buildMedia3EffectsForClip(clip)
            )

            // Text layers were visible in the editor preview but were not part of
            // the real Media3 export path. Render them as timestamp-aware overlays.
            if (project.textLayers.isNotEmpty() || overlayBitmaps.isNotEmpty()) {
              val textOverlay = object : CanvasOverlay(true) {
                override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
                  val frameTimeMs = clipTimelineStartMs + (presentationTimeUs / 1000L)
                  val baseTextScale = minOf(canvas.width, canvas.height) / 390f
                  project.textLayers.forEach { layer ->
                    val layerEndMs = layer.timelineStartMs + layer.durationMs.coerceAtLeast(1L)
                    if (frameTimeMs < layer.timelineStartMs || frameTimeMs >= layerEndMs) return@forEach

                    val progress = ((frameTimeMs - layer.timelineStartMs).toFloat() /
                      layer.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                    val visibleText = if (layer.animationType == TextAnimType.TYPEWRITER) {
                      val count = (layer.text.length * (progress / 0.7f).coerceIn(0f, 1f)).toInt()
                      layer.text.take(count)
                    } else layer.text
                    if (visibleText.isEmpty()) return@forEach

                    val alpha = when (layer.animationType) {
                      TextAnimType.FADE -> if (progress < 0.2f) progress / 0.2f
                        else if (progress > 0.8f) (1f - progress) / 0.2f else 1f
                      else -> 1f
                    }.coerceIn(0f, 1f)
                    val animationScale = when (layer.animationType) {
                      TextAnimType.POP_IN -> if (progress < 0.15f) 0.7f + (progress / 0.15f) * 0.3f else 1f
                      TextAnimType.BOUNCE -> if (progress < 0.2f) 0.8f + (progress / 0.2f) * 0.25f else 1f
                      else -> 1f
                    }
                    val slideOffsetY = if (layer.animationType == TextAnimType.SLIDE_UP && progress < 0.25f) {
                      (1f - progress / 0.25f) * 48f * baseTextScale
                    } else 0f
                    val glowRadius = if (layer.animationType == TextAnimType.GLOW_PULSE) {
                      6f + kotlin.math.abs(kotlin.math.sin(progress * 6f)) * 12f
                    } else layer.shadowBlur

                    val fontSizePx = (layer.fontSizeSp * baseTextScale).coerceAtLeast(8f)
                    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                      color = runCatching { Color.parseColor(layer.textColorHex) }.getOrDefault(Color.WHITE)
                      this.alpha = (Color.alpha(color) * alpha).toInt().coerceIn(0, 255)
                      textSize = fontSizePx
                      typeface = Typeface.create(
                        layer.fontFamilyKey,
                        if (layer.isBold) Typeface.BOLD else Typeface.NORMAL
                      )
                      if (layer.hasShadow || layer.animationType == TextAnimType.GLOW_PULSE) {
                        val shadow = if (layer.animationType == TextAnimType.GLOW_PULSE) color
                          else runCatching { Color.parseColor(layer.shadowColorHex) }.getOrDefault(Color.BLACK)
                        setShadowLayer(
                          glowRadius * baseTextScale,
                          if (layer.animationType == TextAnimType.GLOW_PULSE) 0f else 2f,
                          if (layer.animationType == TextAnimType.GLOW_PULSE) 0f else 2f,
                          shadow
                        )
                      }
                    }
                    val alignment = when (layer.alignment) {
                      TextAlignMode.LEFT -> Layout.Alignment.ALIGN_NORMAL
                      TextAlignMode.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                      TextAlignMode.CENTER -> Layout.Alignment.ALIGN_CENTER
                    }
                    val maxTextWidth = (canvas.width - 32f * baseTextScale).toInt().coerceAtLeast(1)
                    val layout = StaticLayout.Builder.obtain(
                      visibleText, 0, visibleText.length, textPaint, maxTextWidth
                    ).setAlignment(alignment)
                      .setIncludePad(false)
                      .setLineSpacing(0f, layer.lineHeightMultiplier.coerceIn(0.7f, 2f))
                      .build()

                    val centerX = canvas.width * layer.positionX.coerceIn(0f, 1f)
                    val centerY = canvas.height * layer.positionY.coerceIn(0f, 1f) + slideOffsetY
                    val left = centerX - layout.width / 2f
                    val top = centerY - layout.height / 2f
                    canvas.save()
                    canvas.rotate(layer.rotation, centerX, centerY)
                    canvas.scale(
                      layer.scale.coerceIn(0.1f, 5f) * animationScale,
                      layer.scale.coerceIn(0.1f, 5f) * animationScale,
                      centerX,
                      centerY
                    )
                    layer.backgroundHex?.let { hex ->
                      val bgColor = runCatching { Color.parseColor(hex) }.getOrNull()
                      if (bgColor != null) {
                        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                          color = bgColor
                          this.alpha = (Color.alpha(bgColor) * alpha).toInt().coerceIn(0, 255)
                        }
                        val padX = 12f * baseTextScale
                        val padY = 6f * baseTextScale
                        canvas.drawRoundRect(
                          left - padX, top - padY, left + layout.width + padX, top + layout.height + padY,
                          layer.backgroundRadiusDp * baseTextScale, layer.backgroundRadiusDp * baseTextScale, bgPaint
                        )
                      }
                    }
                    canvas.translate(left, top)
                    layout.draw(canvas)
                    canvas.restore()
                  }

                  project.overlays.forEach { overlay ->
                    val overlayEndMs = overlay.timelineStartMs + overlay.durationMs.coerceAtLeast(1L)
                    if (frameTimeMs < overlay.timelineStartMs || frameTimeMs >= overlayEndMs) return@forEach
                    val bitmap = overlayBitmaps[overlay.id] ?: return@forEach
                    val targetWidth = minOf(canvas.width, canvas.height) * 0.22f *
                      overlay.scale.coerceIn(0.1f, 5f)
                    val targetHeight = targetWidth * bitmap.height.toFloat() / bitmap.width.toFloat()
                    val centerX = canvas.width * overlay.positionX.coerceIn(0f, 1f)
                    val centerY = canvas.height * overlay.positionY.coerceIn(0f, 1f)
                    val destination = RectF(
                      centerX - targetWidth / 2f,
                      centerY - targetHeight / 2f,
                      centerX + targetWidth / 2f,
                      centerY + targetHeight / 2f
                    )
                    val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                      alpha = (overlay.opacity.coerceIn(0f, 1f) * 255f).toInt()
                    }
                    canvas.save()
                    canvas.rotate(overlay.rotation, centerX, centerY)
                    canvas.drawBitmap(bitmap, null, destination, overlayPaint)
                    canvas.restore()
                  }
                }
              }
              videoEffects.add(OverlayEffect(listOf(textOverlay)))
            }
            videoEffects.add(Presentation.createForWidthAndHeight(settings.width, settings.height, Presentation.LAYOUT_SCALE_TO_FIT))

            val videoTrack = project.tracks.firstOrNull {
              it.kind == TrackKind.VIDEO && it.trackIndex == clip.trackIndex
            }
            val effectiveVideoVolume = if (clip.isReversed || videoTrack?.isMuted == true) 0f else {
              clip.volume.coerceIn(0f, 1f) * (videoTrack?.volume ?: 1f).coerceIn(0f, 1f)
            }
            val sourceAudioProcessors = if (effectiveVideoVolume <= 0.01f) {
              emptyList()
            } else {
              listOf(
                GainProcessor(
                  DefaultGainProvider.Builder(effectiveVideoVolume).build()
                )
              )
            }
            val editedItems = mediaItems.map { mediaItem ->
              val editedItemBuilder = EditedMediaItem.Builder(mediaItem)
                .setEffects(androidx.media3.transformer.Effects(sourceAudioProcessors, videoEffects))
                .setRemoveAudio(effectiveVideoVolume <= 0.01f)
                .setFrameRate(settings.fps.coerceIn(24, 60))
              if (!clip.isFreezeFrame && !clip.isReversed && clip.speed != 1f) {
                val speed = clip.speed.coerceIn(0.2f, 5f)
                editedItemBuilder.setSpeed(object : SpeedProvider {
                  override fun getSpeed(timeUs: Long): Float = speed
                  override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                })
              }
              editedItemBuilder.build()
            }
            clip to editedItems
          }

          val mainClipSequences = mainClipEditedItems.map { (clip, clipItems) ->
            val startMs = mainTimelineStarts[clip.id] ?: 0L
            val sequenceItems = mutableListOf<EditedMediaItem>()
            if (startMs > 0L) {
              val gapFile = transparentImageFile ?: createTransparentImage(File(outputDir, "main_transparent.png"))
              sequenceItems.add(createTransparentGapItem(gapFile, startMs, settings.fps))
            }
            sequenceItems.addAll(clipItems)
            EditedMediaItemSequence.withVideoFrom(sequenceItems)
          }
          val secondaryTrackIndexes = secondaryVideoClips.map { it.trackIndex }.distinct().sortedDescending()
          val secondarySequences = secondaryTrackIndexes.map { trackIndex ->
            val trackItems = mutableListOf<EditedMediaItem>()
            var trackCursorMs = 0L
            val transparentFile = transparentImageFile
              ?: throw IllegalStateException("PIP transparent frame was not prepared.")
            secondaryVideoClips.filter { it.trackIndex == trackIndex }
              .sortedBy { it.timelineStartMs }
              .forEach { clip ->
                if (clip.timelineStartMs > trackCursorMs) {
                  trackItems.add(
                    createTransparentGapItem(
                      transparentFile,
                      clip.timelineStartMs - trackCursorMs,
                      settings.fps
                    )
                  )
                }
                val layerMediaItem = if (clip.isFreezeFrame) {
                  val stillFile = freezeFrameFiles[clip.id]
                    ?: throw IllegalStateException("PIP freeze-frame image was not prepared.")
                  MediaItem.Builder()
                    .setUri(Uri.fromFile(stillFile))
                    .setImageDurationMs(clip.effectiveDurationMs)
                    .build()
                } else {
                  MediaItem.Builder()
                    .setUri(clip.uri)
                    .setClippingConfiguration(
                      MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs)
                        .setEndPositionMs(clip.trimEndMs)
                        .build()
                    )
                    .build()
                }
                val layerEffects = mutableListOf<Effect>()
                if (clip.rotationDegrees != 0) {
                  layerEffects.add(
                    ScaleAndRotateTransformation.Builder()
                      .setRotationDegrees(clip.rotationDegrees.toFloat())
                      .build()
                  )
                }
                layerEffects.addAll(EffectEngine.buildMedia3EffectsForClip(clip))
                layerEffects.add(
                  Presentation.createForWidthAndHeight(
                    settings.width,
                    settings.height,
                    Presentation.LAYOUT_SCALE_TO_FIT
                  )
                )
                val layerBuilder = EditedMediaItem.Builder(layerMediaItem)
                  .setRemoveAudio(true)
                  .setFrameRate(settings.fps.coerceIn(24, 60))
                  .setEffects(androidx.media3.transformer.Effects(emptyList(), layerEffects))
                if (!clip.isFreezeFrame && clip.speed != 1f) {
                  val speed = clip.speed.coerceIn(0.2f, 5f)
                  layerBuilder.setSpeed(object : SpeedProvider {
                    override fun getSpeed(timeUs: Long): Float = speed
                    override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                  })
                }
                trackItems.add(layerBuilder.build())
                trackCursorMs = clip.timelineStartMs + clip.effectiveDurationMs
              }
            if (trackCursorMs < mainVideoDurationMs) {
              trackItems.add(
                createTransparentGapItem(
                  transparentFile,
                  mainVideoDurationMs - trackCursorMs,
                  settings.fps
                )
              )
            }
            EditedMediaItemSequence.withVideoFrom(trackItems)
          }

          // Register PIP sequences first (top layers), then the main video sequence.
          val sequences = mutableListOf<EditedMediaItemSequence>()
          sequences.addAll(secondarySequences)
          sequences.addAll(mainClipSequences)

          // Keep every audio clip in its own sequence. This allows overlapping
          // clips and uses a real silent WAV prefix to preserve timelineStartMs.
          project.audioClips.forEachIndexed { trackIndex, ac ->
            val audioItems = mutableListOf<EditedMediaItem>()
            if (ac.timelineStartMs > 0L) {
              val silenceFile = silenceFiles[ac.id]
                ?: throw IllegalStateException("Could not prepare audio timeline offset.")
              audioItems.add(
                EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silenceFile))).build()
              )
            }

            val audioTrack = project.tracks.firstOrNull {
              it.kind == TrackKind.AUDIO && it.trackIndex == ac.trackIndex
            }
            val effectiveAudioVolume = if (audioTrack?.isMuted == true) 0f else {
              ac.volume.coerceIn(0f, 1f) * (audioTrack?.volume ?: 1f).coerceIn(0f, 1f)
            }
            val gainBuilder = DefaultGainProvider.Builder(effectiveAudioVolume)
            val fadeInMs = ac.fadeInMs.coerceIn(0L, ac.effectiveDurationMs)
            val fadeOutMs = ac.fadeOutMs.coerceIn(0L, ac.effectiveDurationMs)
            if (fadeInMs > 0L) {
              gainBuilder.addFadeAt(0L, fadeInMs * 1000L, DefaultGainProvider.FADE_IN_LINEAR)
            }
            if (fadeOutMs > 0L) {
              gainBuilder.addFadeAt(
                (ac.effectiveDurationMs - fadeOutMs).coerceAtLeast(0L) * 1000L,
                fadeOutMs * 1000L,
                DefaultGainProvider.FADE_OUT_LINEAR
              )
            }

            val audioMediaItem = MediaItem.Builder()
              .setUri(ac.uri)
              .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                  .setStartPositionMs(ac.trimStartMs)
                  .setEndPositionMs(ac.trimEndMs)
                  .build()
              )
              .build()
            audioItems.add(
              EditedMediaItem.Builder(audioMediaItem)
                .setEffects(
                  androidx.media3.transformer.Effects(
                    listOf(GainProcessor(gainBuilder.build())),
                    emptyList()
                  )
                )
                .build()
            )
            sequences.add(EditedMediaItemSequence.withAudioFrom(audioItems))
          }

          val compositionBuilder = Composition.Builder(sequences)
          if (secondaryTrackIndexes.isNotEmpty() || mainClipSequences.size > 1) {
            compositionBuilder.setVideoCompositorSettings(object : VideoCompositorSettings {
              override fun getOutputSize(inputSizes: List<Size>): Size = Size(settings.width, settings.height)

              override fun getOverlaySettings(inputId: Int, presentationTimeUs: Long): OverlaySettings {
                val timeMs = presentationTimeUs / 1000L
                if (inputId >= secondaryTrackIndexes.size) {
                  val mainIndex = inputId - secondaryTrackIndexes.size
                  val mainClip = mainVideoClips.getOrNull(mainIndex) ?: return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
                  val start = mainTimelineStarts[mainClip.id] ?: 0L
                  val end = start + mainClip.effectiveDurationMs
                  if (timeMs < start || timeMs >= end) return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
                  var alpha = 1f
                  val previousClip = mainVideoClips.getOrNull(mainIndex - 1)
                  if (previousClip != null && (previousClip.transitionType == com.example.core.model.TransitionType.CROSSFADE ||
                      previousClip.transitionType == com.example.core.model.TransitionType.DISSOLVE)) {
                    val d = previousClip.transitionDurationMs.coerceIn(1L, minOf(previousClip.effectiveDurationMs, mainClip.effectiveDurationMs))
                    if (timeMs < start + d) alpha = ((timeMs - start).toFloat() / d).coerceIn(0f, 1f)
                  }
                  val next = mainVideoClips.getOrNull(mainIndex + 1)
                  if (next != null && (mainClip.transitionType == com.example.core.model.TransitionType.CROSSFADE ||
                      mainClip.transitionType == com.example.core.model.TransitionType.DISSOLVE)) {
                    val nextStart = mainTimelineStarts[next.id] ?: Long.MAX_VALUE
                    val d = mainClip.transitionDurationMs.coerceIn(1L, minOf(mainClip.effectiveDurationMs, next.effectiveDurationMs))
                    if (timeMs >= nextStart) alpha = minOf(alpha, (1f - (timeMs - nextStart).toFloat() / d).coerceIn(0f, 1f))
                  }
                  return StaticOverlaySettings.Builder().setAlphaScale(alpha).build()
                }
                val trackIndex = secondaryTrackIndexes.getOrNull(inputId)
                  ?: return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
                val activeLayer = secondaryVideoClips.firstOrNull { clip ->
                  clip.trackIndex == trackIndex &&
                    timeMs >= clip.timelineStartMs &&
                    timeMs < clip.timelineStartMs + clip.effectiveDurationMs
                } ?: return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
                val pipScale = (0.34f * activeLayer.scale.coerceIn(0.25f, 2.5f)).coerceIn(0.08f, 0.85f)
                val position = pipPositions[activeLayer.id] ?: (0.72f to 0.78f)
                val anchorX = position.first * 2f - 1f
                val anchorY = 1f - position.second * 2f
                return StaticOverlaySettings.Builder()
                  .setScale(pipScale, pipScale)
                  .setOverlayFrameAnchor(0f, 0f)
                  .setBackgroundFrameAnchor(anchorX, anchorY)
                  .setAlphaScale(activeLayer.opacity.coerceIn(0f, 1f))
                  .build()
              }
            })
          }
          val composition = compositionBuilder.build()
          val mimeType = if (settings.videoCodec.contains("H.265")) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264

          val builtTransformer = Transformer.Builder(context)
            .setVideoMimeType(mimeType)
            .addListener(object : Transformer.Listener {
              override fun onCompleted(composition: Composition, result: ExportResult) {
                pollingRunnable?.let { mainHandler.removeCallbacks(it) }
                freezeFrameFiles.values.forEach { it.delete() }
                reverseFrameFiles.values.flatten().forEach { it.delete() }
                transparentImageFile?.delete()
                overlayBitmaps.values.forEach { it.recycle() }
                launch(Dispatchers.IO) {
                  val galleryUri = saveToMediaStore(context, outputFile, safeName)
                  val bytes = if (outputFile.exists()) outputFile.length() else result.fileSizeBytes
                  val sizeMb = String.format("%.2f MB", bytes / (1024f * 1024f))
                  trySend(
                    ExportState.Completed(
                      outputPath = outputFile.absolutePath,
                      galleryUriString = galleryUri,
                      fileSizeFormatted = sizeMb,
                      durationFormatted = VideoEngine.formatDurationFriendly(project.totalDurationMs)
                    )
                  )
                  close()
                }
              }

              override fun onError(composition: Composition, result: ExportResult, exception: ExportException) {
                pollingRunnable?.let { mainHandler.removeCallbacks(it) }
                freezeFrameFiles.values.forEach { it.delete() }
                reverseFrameFiles.values.flatten().forEach { it.delete() }
                trySend(ExportState.Error("Transformer export error: ${exception.localizedMessage ?: exception.errorCodeName}"))
                close()
              }
            })
            .build()

          transformer = builtTransformer
          builtTransformer.start(composition, outputFile.absolutePath)

          val totalFrames = ((project.totalDurationMs / 1000f) * settings.fps).toInt().coerceAtLeast(30)
          val holder = ProgressHolder()
          val runnable = object : Runnable {
            override fun run() {
              val state = builtTransformer.getProgress(holder)
              if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                val p = (holder.progress / 100f).coerceIn(0f, 1f)
                trySend(
                  ExportState.Rendering(
                    progress = p,
                    currentFrame = (p * totalFrames).toInt(),
                    totalFrames = totalFrames,
                    stage = "Media3 Hardware Transcoding (${settings.videoCodec})...",
                    estimatedSecondsRemaining = ((1f - p) * 10).toInt()
                  )
                )
              }
              if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                mainHandler.postDelayed(this, 250L)
              }
            }
          }
          pollingRunnable = runnable
          mainHandler.post(runnable)
        } catch (e: Exception) {
          freezeFrameFiles.values.forEach { it.delete() }
          reverseFrameFiles.values.flatten().forEach { it.delete() }
          transparentImageFile?.delete()
          overlayBitmaps.values.forEach { it.recycle() }
          trySend(ExportState.Error("Failed to start Media3 Transformer: ${e.localizedMessage}"))
          close()
        }
      }

      awaitClose {
        mainHandler.post {
          pollingRunnable?.let { mainHandler.removeCallbacks(it) }
          try { transformer?.cancel() } catch (_: Exception) {}
        }
      }
    } else {
      // Real On-Device MediaCodec H.264 + MediaMuxer MP4 Synthesis matching the timeline & grading!
      val renderJob = launch(Dispatchers.Default) {
        try {
          val encW = ((settings.width.coerceAtMost(1080) / 16) * 16).coerceAtLeast(320)
          val encH = ((settings.height.coerceAtMost(1920) / 16) * 16).coerceAtLeast(320)
          val fps = settings.fps.coerceIn(24, 60)
          val totalDurationMs = project.totalDurationMs.coerceAtMost(20_000L).coerceAtLeast(1000L)
          val totalFrames = ((totalDurationMs / 1000f) * fps).toInt().coerceAtLeast(fps)

          val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, encW, encH).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, (settings.bitrateMbps * 1_000_000).toInt())
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
          }

          val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
          codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
          val inputSurface = codec.createInputSurface()
          codec.start()

          val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
          var trackIndex = -1
          var muxerStarted = false
          val bufferInfo = MediaCodec.BufferInfo()

          val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
          }
          val bgPaint = Paint()

          fun drainEncoder(endOfStream: Boolean) {
            if (endOfStream) codec.signalEndOfInputStream()
            while (true) {
              val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
              if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) break
              } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                trackIndex = muxer.addTrack(codec.outputFormat)
                muxer.start()
                muxerStarted = true
              } else if (outIdx >= 0) {
                val encodedData = codec.getOutputBuffer(outIdx)
                if (encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                  if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    encodedData.position(bufferInfo.offset)
                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                    muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                  }
                }
                codec.releaseOutputBuffer(outIdx, false)
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
              }
            }
          }

          for (frameIdx in 0 until totalFrames) {
            if (!isActive) break
            val playheadMs = ((frameIdx.toLong() * 1000L) / fps).coerceAtMost(totalDurationMs)
            val active = VideoEngine.resolveActiveClip(project.videoClips, playheadMs)

            val canvas: Canvas = inputSurface.lockCanvas(null)
            try {
              drawTimelineFrameToCanvas(canvas, encW, encH, project, active, playheadMs, bgPaint, textPaint)
            } finally {
              inputSurface.unlockCanvasAndPost(canvas)
            }

            drainEncoder(false)

            if (frameIdx % 4 == 0 || frameIdx == totalFrames - 1) {
              val p = (frameIdx + 1).toFloat() / totalFrames.toFloat()
              trySend(
                ExportState.Rendering(
                  progress = p,
                  currentFrame = frameIdx + 1,
                  totalFrames = totalFrames,
                  stage = when {
                    p < 0.35f -> "Encoding timeline frames (${encW}x${encH})..."
                    p < 0.70f -> "Compositing LUTs, vignettes & text overlays..."
                    else -> "Finalizing H.264 MP4 container..."
                  },
                  estimatedSecondsRemaining = ((1f - p) * 6).toInt()
                )
              )
            }
          }

          drainEncoder(true)
          try { codec.stop(); codec.release() } catch (_: Exception) {}
          try { if (muxerStarted) muxer.stop(); muxer.release() } catch (_: Exception) {}
          try { inputSurface.release() } catch (_: Exception) {}

          if (isActive && outputFile.exists() && outputFile.length() > 0L) {
            val galleryUri = saveToMediaStore(context, outputFile, safeName)
            val sizeMb = String.format("%.2f MB", outputFile.length() / (1024f * 1024f))
            trySend(
              ExportState.Completed(
                outputPath = outputFile.absolutePath,
                galleryUriString = galleryUri,
                fileSizeFormatted = sizeMb,
                durationFormatted = VideoEngine.formatDurationFriendly(project.totalDurationMs)
              )
            )
          } else if (isActive) {
            trySend(ExportState.Error("Export cancelled or produced an empty file."))
          }
        } catch (e: Exception) {
          trySend(ExportState.Error("Hardware MediaCodec export error: ${e.localizedMessage ?: "Unsupported encoder config"}"))
        } finally {
          close()
        }
      }
      awaitClose { renderJob.cancel() }
    }
  }.flowOn(Dispatchers.IO)

  private fun drawTimelineFrameToCanvas(
    canvas: Canvas,
    w: Int,
    h: Int,
    project: Project,
    active: ActiveClipState?,
    playheadMs: Long,
    bgPaint: Paint,
    textPaint: Paint
  ) {
    val clip = active?.clip
    val localTimeMs = active?.localTimeMs ?: 0L
    val (c1, c2) = when (clip?.filterType) {
      FilterType.CYBERPUNK -> Color.parseColor("#0F172A") to Color.parseColor("#0891B2")
      FilterType.CINEMATIC_TEAL -> Color.parseColor("#0B3B49") to Color.parseColor("#9A3412")
      FilterType.NOIR -> Color.parseColor("#18181B") to Color.parseColor("#52525B")
      FilterType.WARM_SUNSET -> Color.parseColor("#451A03") to Color.parseColor("#EA580C")
      FilterType.EMERALD -> Color.parseColor("#064E3B") to Color.parseColor("#10B981")
      else -> Color.parseColor("#090B14") to Color.parseColor("#1D4ED8")
    }

    canvas.save()
    if (clip != null && clip.effects.isNotEmpty()) {
      val motion = EffectEngine.computeCameraMotion(clip.effects, localTimeMs, clip.effectiveDurationMs)
      canvas.translate(motion.offsetXNorm * w, motion.offsetYNorm * h)
      canvas.scale(motion.scaleX, motion.scaleY, w / 2f, h / 2f)
      canvas.rotate(motion.rotationDeg, w / 2f, h / 2f)
    }

    val shift = ((playheadMs % 4000L) / 4000f) * w * 0.25f
    bgPaint.shader = LinearGradient(shift, 0f, w.toFloat(), h.toFloat(), c1, c2, Shader.TileMode.MIRROR)
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    if (clip != null) {
      textPaint.color = Color.argb(90, 255, 255, 255)
      textPaint.textSize = (w * 0.045f)
      canvas.drawText(clip.title.uppercase(), w / 2f, h * 0.48f, textPaint)
      EffectCanvasRenderer.drawEffectsToNativeCanvas(canvas, w, h, clip, localTimeMs)
    }
    canvas.restore()

    // Active Text Overlays
    project.textLayers.filter {
      playheadMs in it.timelineStartMs..(it.timelineStartMs + it.durationMs)
    }.forEach { layer ->
      textPaint.color = try { Color.parseColor(layer.textColorHex) } catch (_: Exception) { Color.WHITE }
      textPaint.textSize = (w * (layer.fontSizeSp / 420f)).coerceIn(22f, 96f)
      val y = h * layer.positionY.coerceIn(0.15f, 0.88f)
      canvas.drawText(layer.text, w * layer.positionX, y, textPaint)
    }
  }

  private fun saveToMediaStore(context: Context, sourceFile: File, title: String): String? {
    if (!sourceFile.exists()) return null
    return try {
      val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "${title}_${System.currentTimeMillis()}.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/AuraStudio")
          put(MediaStore.Video.Media.IS_PENDING, 1)
        }
      }
      val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
      context.contentResolver.openOutputStream(uri)?.use { out ->
        FileInputStream(sourceFile).use { input -> input.copyTo(out) }
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
      }
      uri.toString()
    } catch (_: Exception) {
      null
    }
  }


  private fun extractReverseFrames(context: Context, clip: VideoClip, outputDir: File, requestedFps: Int): List<File> {
    require(clip.isReversed && !clip.isFreezeFrame) { "Reverse frame extraction requires a reversed video clip." }
    val fps = requestedFps.coerceIn(24, 60)
    val frameMs = (1000L / fps).coerceAtLeast(1L)
    val count = ceil(clip.effectiveDurationMs.toDouble() / frameMs).toInt().coerceAtLeast(1)
    require(count <= 18000) { "Reverse export is limited to 10 minutes per clip at 30 fps." }
    val retriever = MediaMetadataRetriever()
    val files = mutableListOf<File>()
    try {
      retriever.setDataSource(context, Uri.parse(clip.uri))
      repeat(count) { index ->
        val sourceMs = (clip.trimEndMs - 1L - (index * frameMs * clip.speed.coerceIn(0.2f, 5f)).toLong())
          .coerceIn(clip.trimStartMs, (clip.trimEndMs - 1L).coerceAtLeast(clip.trimStartMs))
        val bitmap = retriever.getFrameAtTime(sourceMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
          ?: throw IllegalStateException("Could not decode reverse frame at " + sourceMs + "ms.")
        val file = File(outputDir, "reverse_" + clip.id.hashCode() + "_" + index + "_" + System.currentTimeMillis() + ".jpg")
        try {
          file.outputStream().buffered().use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) throw IllegalStateException("Could not save reverse frame " + index)
          }
        } finally { bitmap.recycle() }
        files.add(file)
      }
      return files
    } catch (error: Exception) {
      files.forEach { it.delete() }
      throw error
    } finally { retriever.release() }
  }

  private fun createTransparentImage(file: File): File {
    file.parentFile?.mkdirs()
    val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    try {
      file.outputStream().buffered().use { output ->
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
          throw IllegalStateException("Could not prepare transparent PIP padding image.")
        }
      }
    } finally {
      bitmap.recycle()
    }
    return file
  }

  private fun createTransparentGapItem(file: File, durationMs: Long, fps: Int): EditedMediaItem {
    val image = MediaItem.Builder()
      .setUri(Uri.fromFile(file))
      .setImageDurationMs(durationMs.coerceAtLeast(1L))
      .build()
    return EditedMediaItem.Builder(image)
      .setFrameRate(fps.coerceIn(24, 60))
      .build()
  }

  private fun loadOverlayBitmap(context: Context, uriString: String): Bitmap? {
    val uri = Uri.parse(uriString)
    if (uri.scheme != "content" && uri.scheme != "file") return null
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
  }

  private fun extractFreezeFrameImage(context: Context, clip: VideoClip, outputDir: File): File {
    val retriever = MediaMetadataRetriever()
    try {
      retriever.setDataSource(context, Uri.parse(clip.uri))
      val lastValidMs = (clip.trimEndMs - 1L).coerceAtLeast(clip.trimStartMs)
      val sourceTimeMs = clip.freezeFrameAtMs.coerceIn(clip.trimStartMs, lastValidMs)
      val bitmap = retriever.getFrameAtTime(
        sourceTimeMs * 1000L,
        MediaMetadataRetriever.OPTION_CLOSEST
      ) ?: throw IllegalStateException("Could not decode the selected freeze frame.")
      val imageFile = File(outputDir, "freeze_${clip.id.hashCode()}_${System.currentTimeMillis()}.jpg")
      try {
        imageFile.outputStream().buffered().use { output ->
          if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output)) {
            throw IllegalStateException("Could not encode the selected freeze frame.")
          }
        }
      } finally {
        bitmap.recycle()
      }
      return imageFile
    } finally {
      retriever.release()
    }
  }

  private fun createSilenceWav(file: File, durationMs: Long): File {
    val sampleRate = 44_100
    val channels = 2
    val bitsPerSample = 16
    val frameCount = durationMs.coerceAtLeast(1L) * sampleRate / 1000L
    val dataSizeLong = frameCount * channels * (bitsPerSample / 8)
    require(dataSizeLong <= Int.MAX_VALUE - 44L) { "Audio timeline offset is too long." }
    val dataSize = dataSizeLong.toInt()
    file.parentFile?.mkdirs()
    file.outputStream().buffered().use { raw ->
      fun writeAscii(value: String) = raw.write(value.toByteArray(Charsets.US_ASCII))
      fun writeLe(value: Int, bytes: Int) {
        repeat(bytes) { shift -> raw.write((value ushr (shift * 8)) and 0xFF) }
      }
      writeAscii("RIFF")
      writeLe(36 + dataSize, 4)
      writeAscii("WAVE")
      writeAscii("fmt ")
      writeLe(16, 4)
      writeLe(1, 2)
      writeLe(channels, 2)
      writeLe(sampleRate, 4)
      writeLe(sampleRate * channels * bitsPerSample / 8, 4)
      writeLe(channels * bitsPerSample / 8, 2)
      writeLe(bitsPerSample, 2)
      writeAscii("data")
      writeLe(dataSize, 4)
      val zeros = ByteArray(64 * 1024)
      var remaining = dataSize
      while (remaining > 0) {
        val count = minOf(remaining, zeros.size)
        raw.write(zeros, 0, count)
        remaining -= count
      }
    }
    return file
  }

  private object EffectsWrapper {
    @OptIn(UnstableApi::class)
    fun create(videoEffects: List<Effect>): androidx.media3.transformer.Effects {
      return androidx.media3.transformer.Effects(emptyList(), videoEffects)
    }
  }
}
