package com.example.data.repository

import com.example.core.model.AspectRatio
import com.example.core.model.FilterType
import com.example.core.model.VideoClip
import java.util.UUID

data class MediaAsset(
  val id: String,
  val uri: String,
  val title: String,
  val durationMs: Long,
  val category: String,
  val aspectRatio: AspectRatio,
  val primaryColorHex: String,
  val secondaryColorHex: String
)

object PresetMediaRepository {

  val PRESET_VIDEO_CLIPS = listOf(
    MediaAsset(
      id = "asset_tokyo_neon",
      uri = "sample://video_neon_city",
      title = "Tokyo Cyber Neon",
      durationMs = 7000L,
      category = "City / Neon",
      aspectRatio = AspectRatio.RATIO_9_16,
      primaryColorHex = "#00E5FF",
      secondaryColorHex = "#9D4EDD"
    ),
    MediaAsset(
      id = "asset_highway_night",
      uri = "sample://video_speed_racer",
      title = "Highway Hyperlapse Night",
      durationMs = 8000L,
      category = "Urban / Speed",
      aspectRatio = AspectRatio.RATIO_9_16,
      primaryColorHex = "#FF007F",
      secondaryColorHex = "#3A0CA3"
    ),
    MediaAsset(
      id = "asset_synth_grid",
      uri = "sample://video_synth_wave",
      title = "Retro Wave Synth Grid",
      durationMs = 6000L,
      category = "Sci-Fi / 3D",
      aspectRatio = AspectRatio.RATIO_9_16,
      primaryColorHex = "#7928CA",
      secondaryColorHex = "#FF0080"
    ),
    MediaAsset(
      id = "asset_alpine_mist",
      uri = "sample://video_mountain_mist",
      title = "Alpine Sunrise Vista",
      durationMs = 9000L,
      category = "Nature / Vista",
      aspectRatio = AspectRatio.RATIO_16_9,
      primaryColorHex = "#FFB703",
      secondaryColorHex = "#FB8500"
    ),
    MediaAsset(
      id = "asset_emerald_waterfall",
      uri = "sample://video_forest_waterfall",
      title = "Emerald Cascade Falls",
      durationMs = 8500L,
      category = "Nature / Lush",
      aspectRatio = AspectRatio.RATIO_16_9,
      primaryColorHex = "#00F5D4",
      secondaryColorHex = "#05668D"
    ),
    MediaAsset(
      id = "asset_golden_sunset",
      uri = "sample://video_golden_coast",
      title = "Pacific Golden Hour",
      durationMs = 10000L,
      category = "Cinematic Mood",
      aspectRatio = AspectRatio.RATIO_16_9,
      primaryColorHex = "#F77F00",
      secondaryColorHex = "#D62828"
    ),
    MediaAsset(
      id = "asset_quantum_tunnel",
      uri = "sample://video_quantum_tunnel",
      title = "Quantum Vortex Tunnel",
      durationMs = 6500L,
      category = "Abstract Motion",
      aspectRatio = AspectRatio.RATIO_1_1,
      primaryColorHex = "#4CC9F0",
      secondaryColorHex = "#4361EE"
    )
  )

  fun createVideoClipFromAsset(asset: MediaAsset): VideoClip {
    return VideoClip(
      id = UUID.randomUUID().toString(),
      uri = asset.uri,
      title = asset.title,
      sourceDurationMs = asset.durationMs,
      trimStartMs = 0L,
      trimEndMs = asset.durationMs,
      filterType = when (asset.category) {
        "City / Neon" -> FilterType.CYBERPUNK
        "Nature / Lush" -> FilterType.EMERALD
        "Cinematic Mood" -> FilterType.WARM_SUNSET
        else -> FilterType.ORIGINAL
      }
    )
  }
}
