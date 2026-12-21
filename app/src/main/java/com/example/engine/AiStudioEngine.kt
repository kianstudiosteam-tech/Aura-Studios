package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.example.core.model.AspectRatio
import com.example.core.model.Project
import com.example.core.model.TextAnimType
import com.example.core.model.TextLayer
import com.example.core.model.VideoClip
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "AiStudioEngine"

data class AiSubtitleItem(
  val text: String,
  val startMs: Long,
  val durationMs: Long
)

data class AiSceneHighlightResult(
  val summary: String,
  val detectedScenes: List<DetectedSceneCut>,
  val editingSuggestions: List<String>,
  val recommendedFilter: String
)

data class DetectedSceneCut(
  val timestampMs: Long,
  val confidence: Float,
  val reason: String
)

data class AiSmartCropResult(
  val scale: Float,
  val offsetX: Float,
  val offsetY: Float,
  val rationale: String
)

object AiStudioEngine {

  private val subtitleSchema = Schema.obj(
    properties = mapOf(
      "subtitles" to Schema.array(
        items = Schema.obj(
          properties = mapOf(
            "text" to Schema.string("Short caption phrase"),
            "startMs" to Schema.integer("Start timestamp in milliseconds"),
            "durationMs" to Schema.integer("Duration in milliseconds")
          )
        ),
        description = "Time-aligned captions matching the video duration"
      )
    )
  )

  private val sceneAnalysisSchema = Schema.obj(
    properties = mapOf(
      "summary" to Schema.string("Brief director overview of the timeline"),
      "recommendedFilter" to Schema.string("One of: ORIGINAL, CINEMATIC_TEAL, NOIR, CYBERPUNK, WARM_SUNSET, COOL_ICE, VINTAGE_VHS, EMERALD, KODAK_PORTRA, BLEACH_BYPASS"),
      "scenes" to Schema.array(
        items = Schema.obj(
          properties = mapOf(
            "timestampMs" to Schema.integer("Cut or highlight timestamp in ms"),
            "confidence" to Schema.double("Confidence 0.0 to 1.0"),
            "reason" to Schema.string("Visual or pacing reason for this cut or highlight")
          )
        )
      ),
      "suggestions" to Schema.array(
        items = Schema.string(),
        description = "Actionable editing, pacing, audio, or color grading recommendations"
      )
    )
  )

  private val smartCropSchema = Schema.obj(
    properties = mapOf(
      "scale" to Schema.double("Recommended zoom scale between 1.0 and 1.8"),
      "offsetX" to Schema.double("Horizontal pan offset between -0.35 and 0.35"),
      "offsetY" to Schema.double("Vertical pan offset between -0.35 and 0.35"),
      "rationale" to Schema.string("Explanation of subject framing")
    )
  )

  private val generalModel by lazy {
    Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
  }

  private val subtitleModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.8-flash",
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = subtitleSchema
      }
    )
  }

  private val sceneModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.8-flash",
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = sceneAnalysisSchema
      }
    )
  }

  private val smartCropModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.8-flash",
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = smartCropSchema
      }
    )
  }

  suspend fun generateCaptionsFromScriptOrFrames(
    context: Context,
    project: Project,
    spokenScriptOrTopic: String,
    captionStyle: String
  ): Result<List<TextLayer>> {
    return try {
      val frames = extractSampleFrames(context, project.videoClips, maxFrames = 3)
      val promptText = buildString {
        appendLine("You are an expert video subtitle editor.")
        appendLine("Project: ${project.name}, total duration: ${project.totalDurationMs}ms, aspect: ${project.effectiveAspectLabel}.")
        appendLine("Clips: ${project.videoClips.joinToString { "${it.title} (${it.effectiveDurationMs}ms)" }}.")
        if (spokenScriptOrTopic.isNotBlank()) {
          appendLine("User transcript / topic to convert into timed captions: \"$spokenScriptOrTopic\"")
        } else {
          appendLine("Generate concise, engaging editorial captions timed smoothly across 0ms..${project.totalDurationMs}ms based on the clip context and frames.")
        }
        appendLine("Keep each subtitle under 6 words and ensure startMs + durationMs <= ${project.totalDurationMs}.")
      }

      val response = withTimeout(60_000L) {
        subtitleModel.generateContent(
          content {
            frames.forEach { image(it) }
            text(promptText)
          }
        )
      }
      frames.forEach { it.recycle() }

      val jsonText = response.text ?: return Result.failure(IllegalStateException("Empty response from Gemini."))
      val json = JSONObject(jsonText)
      val arr = json.getJSONArray("subtitles")
      val layers = mutableListOf<TextLayer>()
      val colorHex = when (captionStyle) {
        "Cyber Cyan" -> "#22D3EE"
        "Cinema Amber" -> "#F59E0B"
        else -> "#F8FAFC"
      }
      val bgHex = if (captionStyle == "Bold Pill") "#CC090B10" else null

      for (i in 0 until arr.length()) {
        val item = arr.getJSONObject(i)
        val start = item.getLong("startMs").coerceIn(0L, (project.totalDurationMs - 500L).coerceAtLeast(0L))
        val dur = item.getLong("durationMs").coerceIn(800L, (project.totalDurationMs - start).coerceAtLeast(800L))
        layers.add(
          TextLayer(
            id = UUID.randomUUID().toString(),
            text = item.getString("text"),
            timelineStartMs = start,
            durationMs = dur,
            fontFamilyKey = if (captionStyle == "Cyber Cyan") "space_grotesk" else "inter",
            textColorHex = colorHex,
            fontSizeSp = 20,
            isBold = true,
            hasShadow = true,
            shadowColorHex = "#CC000000",
            hasOutline = bgHex == null,
            outlineColorHex = "#000000",
            backgroundHex = bgHex,
            positionX = 0.5f,
            positionY = 0.80f,
            animationType = TextAnimType.POP_IN
          )
        )
      }
      Result.success(layers)
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "AI caption generation timed out", e)
      Result.failure(Exception("AI request timed out after 60s. Check network and retry."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "AI caption generation failed", e)
      Result.failure(e)
    }
  }

  suspend fun analyzeProjectScenesAndHighlights(
    context: Context,
    project: Project
  ): Result<AiSceneHighlightResult> {
    return try {
      val frames = extractSampleFrames(context, project.videoClips, maxFrames = 4)
      val prompt = buildString {
        appendLine("Analyze this video editing timeline and attached video frames as a senior film director and colorist.")
        appendLine("Project: ${project.name}, ${project.resolutionWidth}x${project.resolutionHeight} @ ${project.targetFps}fps, total ${project.totalDurationMs}ms.")
        appendLine("Video clips: ${project.videoClips.joinToString { "${it.title} [${it.effectiveDurationMs}ms, filter=${it.filterType.name}, speed=${it.speed}x]" }}.")
        appendLine("Audio tracks: ${project.audioClips.joinToString { "${it.title} (${it.effectiveDurationMs}ms)" }.ifBlank { "None" }}.")
        appendLine("Return detected scene/highlight timestamps within 0..${project.totalDurationMs}ms, a recommended filter name, and concrete editing suggestions.")
      }

      val response = withTimeout(60_000L) {
        sceneModel.generateContent(
          content {
            frames.forEach { image(it) }
            text(prompt)
          }
        )
      }
      frames.forEach { it.recycle() }

      val jsonText = response.text ?: return Result.failure(IllegalStateException("Empty response from Gemini."))
      val json = JSONObject(jsonText)
      val scenesArr = json.getJSONArray("scenes")
      val cuts = (0 until scenesArr.length()).map { i ->
        val s = scenesArr.getJSONObject(i)
        DetectedSceneCut(
          timestampMs = s.getLong("timestampMs").coerceIn(0L, project.totalDurationMs),
          confidence = s.getDouble("confidence").toFloat().coerceIn(0f, 1f),
          reason = s.getString("reason")
        )
      }
      val suggArr = json.getJSONArray("suggestions")
      val suggestions = (0 until suggArr.length()).map { suggArr.getString(it) }
      Result.success(
        AiSceneHighlightResult(
          summary = json.getString("summary"),
          detectedScenes = cuts,
          editingSuggestions = suggestions,
          recommendedFilter = json.getString("recommendedFilter")
        )
      )
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "AI scene analysis timed out", e)
      Result.failure(Exception("AI scene analysis timed out after 60s."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "AI scene analysis failed", e)
      Result.failure(e)
    }
  }

  suspend fun computeSmartCrop(
    context: Context,
    clip: VideoClip,
    targetWidth: Int,
    targetHeight: Int
  ): Result<AiSmartCropResult> {
    return try {
      val frames = extractSampleFrames(context, listOf(clip), maxFrames = 1)
      val prompt = """
        Analyze the subject framing for clip "${clip.title}" when adapting to canvas ${targetWidth}x${targetHeight}.
        Return optimal scale (1.0..1.8), offsetX (-0.35..0.35), offsetY (-0.35..0.35), and a concise rationale.
      """.trimIndent()

      val response = withTimeout(60_000L) {
        smartCropModel.generateContent(
          content {
            frames.forEach { image(it) }
            text(prompt)
          }
        )
      }
      frames.forEach { it.recycle() }

      val jsonText = response.text ?: return Result.failure(IllegalStateException("Empty response from Gemini."))
      val json = JSONObject(jsonText)
      Result.success(
        AiSmartCropResult(
          scale = json.getDouble("scale").toFloat().coerceIn(1f, 1.8f),
          offsetX = json.getDouble("offsetX").toFloat().coerceIn(-0.35f, 0.35f),
          offsetY = json.getDouble("offsetY").toFloat().coerceIn(-0.35f, 0.35f),
          rationale = json.getString("rationale")
        )
      )
    } catch (e: TimeoutCancellationException) {
      Result.failure(Exception("Smart crop request timed out."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "AI smart crop failed", e)
      Result.failure(e)
    }
  }

  fun streamDirectorAdvice(project: Project, question: String): Flow<String> = flow {
    val prompt = """
      You are Aura Studio's senior post-production director.
      Project "${project.name}" (${project.resolutionWidth}x${project.resolutionHeight}, ${project.targetFps}fps, ${project.totalDurationMs}ms).
      Clips: ${project.videoClips.joinToString { it.title }}.
      Audio: ${project.audioClips.joinToString { it.title }.ifBlank { "None" }}.
      Text layers: ${project.textLayers.size}.
      User request: $question
      Give concise, actionable, technical post-production advice (pacing, LUTs, audio ducking, transitions).
    """.trimIndent()

    val sb = StringBuilder()
    withTimeout(60_000L) {
      generalModel.generateContentStream(prompt).collect { chunk ->
        val txt = chunk.text.orEmpty()
        sb.append(txt)
        emit(sb.toString())
      }
    }
  }

  private suspend fun extractSampleFrames(
    context: Context,
    clips: List<VideoClip>,
    maxFrames: Int
  ): List<Bitmap> = withContext(Dispatchers.IO) {
    val bitmaps = mutableListOf<Bitmap>()
    for (clip in clips) {
      if (bitmaps.size >= maxFrames) break
      if (clip.uri.startsWith("sample://")) continue
      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(context, Uri.parse(clip.uri))
        val midUs = ((clip.trimStartMs + clip.trimEndMs) / 2L) * 1000L
        val frame = retriever.getFrameAtTime(midUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        if (frame != null) {
          val scaled = Bitmap.createScaledBitmap(frame, 360, 360, true)
          if (scaled != frame) frame.recycle()
          bitmaps.add(scaled)
        }
      } catch (_: Exception) {
      } finally {
        try { retriever.release() } catch (_: Exception) {}
      }
    }
    bitmaps
  }
}
