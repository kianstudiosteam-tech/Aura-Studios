package com.example.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import com.example.core.model.AudioClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sqrt

data class StudioMusicTrack(
  val id: String,
  val title: String,
  val artist: String,
  val durationMs: Long,
  val genre: String,
  val bpm: Int,
  val uri: String,
  val isSfx: Boolean = false
)

data class SilenceInterval(
  val startMs: Long,
  val endMs: Long,
  val durationMs: Long
)

data class AudioAnalysisResult(
  val silences: List<SilenceInterval>,
  val beatsMs: List<Long>,
  val analyzedRealStream: Boolean,
  val message: String
)

object AudioEngine {

  val STOCK_MUSIC_LIBRARY = listOf(
    StudioMusicTrack(
      id = "music_cyber_drift",
      title = "Midnight Pulse",
      artist = "Aura Sound Lab",
      durationMs = 24000L,
      genre = "Synthwave / Electronic",
      bpm = 128,
      uri = "stock://music_cyber_drift"
    ),
    StudioMusicTrack(
      id = "music_cinematic_pulse",
      title = "Horizon Orchestra",
      artist = "Studio Strings",
      durationMs = 30000L,
      genre = "Cinematic Score",
      bpm = 95,
      uri = "stock://music_cinematic_pulse"
    ),
    StudioMusicTrack(
      id = "music_lofi_sunset",
      title = "Velvet Late Night",
      artist = "Analog Tape Co.",
      durationMs = 18000L,
      genre = "Lo-Fi Chill",
      bpm = 84,
      uri = "stock://music_lofi_sunset"
    ),
    StudioMusicTrack(
      id = "music_future_bass",
      title = "Velocity Drive",
      artist = "SubZero Audio",
      durationMs = 22000L,
      genre = "Future Bass",
      bpm = 140,
      uri = "stock://music_future_bass"
    ),
    StudioMusicTrack(
      id = "music_acoustic_dawn",
      title = "Golden Meridian",
      artist = "Northbound Acoustic",
      durationMs = 28000L,
      genre = "Indie Folk",
      bpm = 105,
      uri = "stock://music_acoustic_dawn"
    )
  )

  val SOUND_EFFECTS_LIBRARY = listOf(
    StudioMusicTrack("sfx_whoosh", "Cinema Whoosh", "Aura Foley", 1400L, "Transition SFX", 0, "stock://sfx_whoosh", isSfx = true),
    StudioMusicTrack("sfx_boom", "Sub Bass Impact", "Aura Foley", 2200L, "Trailer Hit", 0, "stock://sfx_boom", isSfx = true),
    StudioMusicTrack("sfx_shutter", "35mm Shutter Click", "Aura Foley", 800L, "Camera SFX", 0, "stock://sfx_shutter", isSfx = true),
    StudioMusicTrack("sfx_glitch", "Digital Zap", "Aura Foley", 1100L, "Cyber SFX", 0, "stock://sfx_glitch", isSfx = true),
    StudioMusicTrack("sfx_riser", "Tension Riser", "Aura Foley", 3500L, "Build-up", 0, "stock://sfx_riser", isSfx = true)
  )

  fun generateWaveformBars(clipId: String, count: Int = 36): List<Float> {
    val seed = clipId.hashCode()
    val random = java.util.Random(seed.toLong())
    return List(count) {
      0.16f + (random.nextFloat() * 0.84f)
    }
  }

  /**
   * Real audio extraction from a local video URI using MediaExtractor + MediaMuxer.
   */
  suspend fun extractAudioFromVideo(
    context: Context,
    videoUriString: String,
    videoTitle: String
  ): Result<AudioClip> = withContext(Dispatchers.IO) {
    if (videoUriString.startsWith("sample://") || videoUriString.startsWith("stock://")) {
      return@withContext Result.failure(
        IllegalStateException("Audio extraction requires a real imported device video file with an audio track.")
      )
    }
    val extractor = MediaExtractor()
    var muxer: MediaMuxer? = null
    try {
      extractor.setDataSource(context, Uri.parse(videoUriString), null)
      var audioTrackIdx = -1
      var audioFormat: MediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val format = extractor.getTrackFormat(i)
        val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
        if (mime.startsWith("audio/")) {
          audioTrackIdx = i
          audioFormat = format
          break
        }
      }
      if (audioTrackIdx == -1 || audioFormat == null) {
        return@withContext Result.failure(IllegalStateException("Selected video clip contains no audio track."))
      }

      val outDir = File(context.filesDir, "extracted_audio").apply { mkdirs() }
      val outFile = File(outDir, "extracted_${System.currentTimeMillis()}.m4a")
      muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val muxTrackIdx = muxer.addTrack(audioFormat)
      muxer.start()

      extractor.selectTrack(audioTrackIdx)
      val buffer = ByteBuffer.allocate(256 * 1024)
      val bufferInfo = MediaCodec.BufferInfo()
      while (true) {
        buffer.clear()
        val sampleSize = extractor.readSampleData(buffer, 0)
        if (sampleSize < 0) break
        buffer.position(0)
        buffer.limit(sampleSize)
        bufferInfo.offset = 0
        bufferInfo.size = sampleSize
        bufferInfo.presentationTimeUs = extractor.sampleTime
        bufferInfo.flags = extractor.sampleFlags
        muxer.writeSampleData(muxTrackIdx, buffer, bufferInfo)
        extractor.advance()
      }

      val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
        audioFormat.getLong(MediaFormat.KEY_DURATION)
      } else 0L
      val durMs = (durationUs / 1000L).coerceAtLeast(1000L)
      Result.success(
        AudioClip(
          id = UUID.randomUUID().toString(),
          uri = Uri.fromFile(outFile).toString(),
          title = "$videoTitle (Audio)",
          sourceDurationMs = durMs,
          trimStartMs = 0L,
          trimEndMs = durMs,
          timelineStartMs = 0L,
          isExtracted = true
        )
      )
    } catch (e: Exception) {
      Result.failure(e)
    } finally {
      try { muxer?.stop(); muxer?.release() } catch (_: Exception) {}
      try { extractor.release() } catch (_: Exception) {}
    }
  }

  /**
   * Analyzes real audio stream sample amplitudes for silence intervals and beat transients.
   */
  /**
   * Decodes the selected audio track to PCM before measuring energy.
   * Reading compressed AAC/MP3 packet bytes directly gives meaningless amplitudes.
   */
  suspend fun analyzeRealAudioStream(
    context: Context,
    uriString: String
  ): AudioAnalysisResult = withContext(Dispatchers.IO) {
    if (uriString.startsWith("sample://") || uriString.startsWith("stock://")) {
      return@withContext AudioAnalysisResult(
        silences = emptyList(),
        beatsMs = emptyList(),
        analyzedRealStream = false,
        message = "Silence and beat detection require an imported device audio/video file or recorded voiceover."
      )
    }

    val extractor = MediaExtractor()
    var decoder: MediaCodec? = null
    var decoderStarted = false
    try {
      extractor.setDataSource(context, Uri.parse(uriString), null)
      var audioTrack = -1
      var inputFormat: MediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val format = extractor.getTrackFormat(i)
        if (format.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")) {
          audioTrack = i
          inputFormat = format
          break
        }
      }
      if (audioTrack == -1 || inputFormat == null) {
        return@withContext AudioAnalysisResult(
          silences = emptyList(),
          beatsMs = emptyList(),
          analyzedRealStream = false,
          message = "No encoded audio stream found in this media file."
        )
      }

      val selectedInputFormat = inputFormat
        ?: throw IllegalStateException("Audio track format is missing.")
      val mime = selectedInputFormat.getString(MediaFormat.KEY_MIME)
        ?: throw IllegalStateException("Audio codec MIME type is missing.")
      val activeDecoder = MediaCodec.createDecoderByType(mime)
      decoder = activeDecoder
      activeDecoder.configure(selectedInputFormat, null, null, 0)
      activeDecoder.start()
      decoderStarted = true
      extractor.selectTrack(audioTrack)

      val bufferInfo = MediaCodec.BufferInfo()
      val silences = mutableListOf<SilenceInterval>()
      val beats = mutableListOf<Long>()
      var inputEnded = false
      var outputEnded = false
      var outputFormat: MediaFormat = selectedInputFormat
      var quietStartMs: Long? = null
      var previousEnergy = 0f
      var lastBeatMs = -500L
      var decodedSamples = 0L
      var safetyIterations = 0

      while (!outputEnded && safetyIterations++ < 1_000_000) {
        if (!inputEnded) {
          val inputIndex = activeDecoder.dequeueInputBuffer(10_000L)
          if (inputIndex >= 0) {
            val inputBuffer = activeDecoder.getInputBuffer(inputIndex)
              ?: throw IllegalStateException("Decoder input buffer is unavailable.")
            inputBuffer.clear()
            val sampleSize = extractor.readSampleData(inputBuffer, 0)
            if (sampleSize < 0) {
              activeDecoder.queueInputBuffer(
                inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
              )
              inputEnded = true
            } else {
              val sampleTimeUs = extractor.sampleTime.coerceAtLeast(0L)
              activeDecoder.queueInputBuffer(
                inputIndex, 0, sampleSize, sampleTimeUs, extractor.sampleFlags
              )
              extractor.advance()
            }
          }
        }

        when (val outputIndex = activeDecoder.dequeueOutputBuffer(bufferInfo, 10_000L)) {
          MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outputFormat = activeDecoder.outputFormat
          MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
          else -> if (outputIndex >= 0) {
            if (bufferInfo.size > 0) {
              val outputBuffer = activeDecoder.getOutputBuffer(outputIndex)?.duplicate()
              if (outputBuffer != null) {
                outputBuffer.position(bufferInfo.offset)
                outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                outputBuffer.order(ByteOrder.LITTLE_ENDIAN)

                val encoding = if (outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                  outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                } else {
                  android.media.AudioFormat.ENCODING_PCM_16BIT
                }
                val sampleRate = outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(1)
                val channelCount = outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                var energySum = 0.0
                var sampleCount = 0
                when (encoding) {
                  android.media.AudioFormat.ENCODING_PCM_FLOAT -> {
                    while (outputBuffer.remaining() >= 4) {
                      val sample = outputBuffer.float.coerceIn(-1f, 1f)
                      energySum += sample * sample
                      sampleCount++
                    }
                  }
                  android.media.AudioFormat.ENCODING_PCM_16BIT -> {
                    while (outputBuffer.remaining() >= 2) {
                      val sample = outputBuffer.short / 32768f
                      energySum += sample * sample
                      sampleCount++
                    }
                  }
                  else -> throw IllegalStateException("Unsupported decoded PCM encoding: $encoding")
                }

                if (sampleCount > 0) {
                  decodedSamples += sampleCount
                  val rms = sqrt(energySum / sampleCount).toFloat()
                  val timeMs = (bufferInfo.presentationTimeUs / 1000L).coerceAtLeast(0L)
                  val chunkDurationMs = (sampleCount.toLong() * 1000L /
                    (sampleRate.toLong() * channelCount)).coerceAtLeast(1L)

                  if (rms < 0.012f) {
                    if (quietStartMs == null) quietStartMs = timeMs
                  } else {
                    val quietStart = quietStartMs
                    if (quietStart != null && timeMs - quietStart >= 400L) {
                      silences.add(SilenceInterval(quietStart, timeMs, timeMs - quietStart))
                    }
                    quietStartMs = null
                  }

                  if (rms > previousEnergy * 1.55f && rms > 0.075f &&
                    timeMs - lastBeatMs >= 300L) {
                    beats.add(timeMs)
                    lastBeatMs = timeMs
                  }
                  previousEnergy = rms
                  if (inputEnded && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    outputEnded = true
                  }
                  if (quietStartMs != null && bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                    val quietStart = quietStartMs!!
                    val endMs = timeMs + chunkDurationMs
                    if (endMs - quietStart >= 400L) {
                      silences.add(SilenceInterval(quietStart, endMs, endMs - quietStart))
                    }
                    quietStartMs = null
                  }
                }
              }
            }
            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
              outputEnded = true
            }
            activeDecoder.releaseOutputBuffer(outputIndex, false)
          }
        }
      }

      if (safetyIterations >= 1_000_000) {
        throw IllegalStateException("Audio analysis exceeded its safety limit.")
      }
      if (decodedSamples == 0L) {
        throw IllegalStateException("The audio decoder returned no PCM samples.")
      }

      AudioAnalysisResult(
        silences = silences,
        beatsMs = beats,
        analyzedRealStream = true,
        message = "Decoded PCM audio: ${silences.size} quiet pauses & ${beats.size} beat peaks found."
      )
    } catch (e: Exception) {
      AudioAnalysisResult(
        silences = emptyList(),
        beatsMs = emptyList(),
        analyzedRealStream = false,
        message = "Audio stream analysis error: ${e.localizedMessage ?: "Unknown"}"
      )
    } finally {
      if (decoderStarted) {
        try { decoder?.stop() } catch (_: Exception) {}
      }
      try { decoder?.release() } catch (_: Exception) {}
      try { extractor.release() } catch (_: Exception) {}
    }
  }
}

class VoiceRecorderController(private val context: Context) {
  private var recorder: MediaRecorder? = null
  private var outputFile: File? = null
  private var startTimeMs: Long = 0L

  fun startRecording(): Result<File> {
    return try {
      val dir = File(context.filesDir, "voiceovers").apply { mkdirs() }
      val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
      val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(context)
      } else {
        @Suppress("DEPRECATION")
        MediaRecorder()
      }
      mr.apply {
        setAudioSource(MediaRecorder.AudioSource.MIC)
        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        setAudioEncodingBitRate(192000)
        setAudioSamplingRate(44100)
        setOutputFile(file.absolutePath)
        prepare()
        start()
      }
      recorder = mr
      outputFile = file
      startTimeMs = System.currentTimeMillis()
      Result.success(file)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun currentAmplitudeNormalized(): Float {
    return try {
      val maxAmp = recorder?.maxAmplitude ?: 0
      (maxAmp / 32767f).coerceIn(0.05f, 1f)
    } catch (_: Exception) {
      0.05f
    }
  }

  fun stopRecording(): AudioClip? {
    val file = outputFile
    val elapsed = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(500L)
    try {
      recorder?.stop()
    } catch (_: Exception) {
    } finally {
      try { recorder?.release() } catch (_: Exception) {}
      recorder = null
    }
    if (file == null || !file.exists() || file.length() == 0L) return null
    return AudioClip(
      id = UUID.randomUUID().toString(),
      uri = Uri.fromFile(file).toString(),
      title = "Voiceover (${VideoEngine.formatDurationFriendly(elapsed)})",
      sourceDurationMs = elapsed,
      trimStartMs = 0L,
      trimEndMs = elapsed,
      timelineStartMs = 0L,
      isVoiceover = true
    )
  }
}
