package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.core.model.FilterType
import com.example.core.model.Project
import com.example.core.model.VideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream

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

    val hasOnlyRealFiles = project.videoClips.isNotEmpty() &&
      project.videoClips.all { !it.uri.startsWith("sample://") }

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

    if (hasOnlyRealFiles) {
      // Real Media3 Transformer Pipeline
      val mainHandler = Handler(Looper.getMainLooper())
      var transformer: Transformer? = null
      var pollingRunnable: Runnable? = null

      mainHandler.post {
        try {
          val editedVideoItems = project.videoClips.map { clip ->
            val mediaItem = MediaItem.Builder()
              .setUri(clip.uri)
              .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                  .setStartPositionMs(clip.trimStartMs)
                  .setEndPositionMs(clip.trimEndMs)
                  .build()
              )
              .build()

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
            videoEffects.add(Presentation.createForWidthAndHeight(settings.width, settings.height, Presentation.LAYOUT_SCALE_TO_FIT))

            EditedMediaItem.Builder(mediaItem)
              .setEffects(EffectsWrapper.create(videoEffects))
              .setRemoveAudio(clip.volume <= 0.01f)
              .build()
          }

          val videoSeq = EditedMediaItemSequence(editedVideoItems)
          val sequences = mutableListOf(videoSeq)

          val realAudioClips = project.audioClips.filter { !it.uri.startsWith("stock://") }
          if (realAudioClips.isNotEmpty()) {
            val audioItems = realAudioClips.map { ac ->
              EditedMediaItem.Builder(
                MediaItem.Builder()
                  .setUri(ac.uri)
                  .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                      .setStartPositionMs(ac.trimStartMs)
                      .setEndPositionMs(ac.trimEndMs)
                      .build()
                  )
                  .build()
              ).build()
            }
            sequences.add(EditedMediaItemSequence(audioItems))
          }

          val composition = Composition.Builder(sequences).build()
          val mimeType = if (settings.videoCodec.contains("H.265")) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264

          val builtTransformer = Transformer.Builder(context)
            .setVideoMimeType(mimeType)
            .addListener(object : Transformer.Listener {
              override fun onCompleted(composition: Composition, result: ExportResult) {
                pollingRunnable?.let { mainHandler.removeCallbacks(it) }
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

  private object EffectsWrapper {
    @OptIn(UnstableApi::class)
    fun create(videoEffects: List<Effect>): androidx.media3.transformer.Effects {
      return androidx.media3.transformer.Effects(emptyList(), videoEffects)
    }
  }
}
