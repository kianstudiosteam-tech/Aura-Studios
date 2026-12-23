package com.example.core.model

import java.util.UUID

enum class AspectRatio(
  val label: String,
  val ratio: Float,
  val widthFactor: Float,
  val heightFactor: Float,
  val platformTag: String,
  val orientation: CanvasOrientation
) {
  RATIO_9_16("9:16", 9f / 16f, 9f, 16f, "Reels / TikTok / Shorts", CanvasOrientation.PORTRAIT),
  RATIO_16_9("16:9", 16f / 9f, 16f, 9f, "YouTube / Cinema HD", CanvasOrientation.LANDSCAPE),
  RATIO_1_1("1:1", 1f, 1f, 1f, "Square Feed", CanvasOrientation.SQUARE),
  RATIO_4_5("4:5", 4f / 5f, 4f, 5f, "Instagram Portrait", CanvasOrientation.PORTRAIT),
  RATIO_3_4("3:4", 3f / 4f, 3f, 4f, "Classic Portrait", CanvasOrientation.PORTRAIT),
  RATIO_4_3("4:3", 4f / 3f, 4f, 3f, "Classic 4:3 Broadcast", CanvasOrientation.LANDSCAPE),
  RATIO_21_9("21:9", 21f / 9f, 21f, 9f, "Anamorphic Cinema", CanvasOrientation.LANDSCAPE),
  RATIO_2_3("2:3", 2f / 3f, 2f, 3f, "Vertical Editorial", CanvasOrientation.PORTRAIT),
  RATIO_3_2("3:2", 3f / 2f, 3f, 2f, "DSLR Photo Frame", CanvasOrientation.LANDSCAPE),
  CUSTOM("Custom", 9f / 16f, 9f, 16f, "Custom Dimensions", CanvasOrientation.CUSTOM)
}

enum class CanvasOrientation(val label: String) {
  PORTRAIT("Portrait"),
  LANDSCAPE("Landscape"),
  SQUARE("Square"),
  CUSTOM("Custom")
}

data class CustomCanvasPreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val width: Int,
  val height: Int
) {
  val aspectLabel: String
    get() {
      val g = gcd(width.coerceAtLeast(1), height.coerceAtLeast(1))
      val w = width / g
      val h = height / g
      return if (w <= 32 && h <= 32) "$w:$h" else "${width}x${height}"
    }

  private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
}

enum class FilterType(val displayName: String, val category: String) {
  ORIGINAL("Original", "Basic"),
  CINEMATIC_TEAL("Teal & Orange", "Cinema"),
  NOIR("Noir 35mm", "B&W"),
  CYBERPUNK("Cyber Neon", "Vibrant"),
  WARM_SUNSET("Golden Hour", "Mood"),
  COOL_ICE("Nordic Ice", "Mood"),
  VINTAGE_VHS("Vintage 90s", "Retro"),
  EMERALD("Emerald Lush", "Nature"),
  KODAK_PORTRA("Film Portra", "Film"),
  BLEACH_BYPASS("Bleach Bypass", "Cinema")
}

enum class EffectCategory(val displayName: String) {
  CINEMATIC("Cinematic"),
  VINTAGE("Vintage"),
  FILM("Film"),
  GLITCH("Glitch"),
  BLUR("Blur"),
  LIGHT_LEAKS("Light Leaks"),
  MOTION("Motion"),
  DISTORTION("Distortion"),
  RETRO("Retro"),
  COLOR("Color FX"),
  ARTISTIC("Artistic")
}

enum class VideoEffectType(val displayName: String, val category: EffectCategory) {
  ANAMORPHIC_BARS("Letterbox 2.39:1", EffectCategory.CINEMATIC),
  CINEMATIC_HALO("Halation Glow", EffectCategory.CINEMATIC),
  VINTAGE_SEPIA("Sepia Archive", EffectCategory.VINTAGE),
  DUST_SCRATCHES("Dust & Scratches", EffectCategory.VINTAGE),
  FILM_GRAIN("35mm Film Grain", EffectCategory.FILM),
  RGB_SPLIT("RGB Chromatic", EffectCategory.GLITCH),
  SCANLINE_GLITCH("Digital Glitch", EffectCategory.GLITCH),
  GAUSSIAN_BLUR("Soft Gaussian Blur", EffectCategory.BLUR),
  RADIAL_BLUR("Focus Radial Blur", EffectCategory.BLUR),
  WARM_LIGHT_LEAK("Amber Light Leak", EffectCategory.LIGHT_LEAKS),
  PRISM_FLARE("Prism Flare", EffectCategory.LIGHT_LEAKS),
  MOTION_ZOOM("Dynamic Zoom Pulse", EffectCategory.MOTION),
  SHAKE_IMPACT("Camera Shake", EffectCategory.MOTION),
  FISHEYE_LENS("Wide Lens Curve", EffectCategory.DISTORTION),
  WAVE_WARP("Liquid Ripple", EffectCategory.DISTORTION),
  CRT_SCANLINES("CRT Monitor", EffectCategory.RETRO),
  VHS_TRACKING("VHS Tracking", EffectCategory.RETRO),
  DUOTONE_CYBER("Cyber Duotone", EffectCategory.COLOR),
  SOLARIZE("Solarize Shift", EffectCategory.COLOR),
  SKETCH_EDGE("Ink Outline", EffectCategory.ARTISTIC),
  POSTERIZE("Pop Posterize", EffectCategory.ARTISTIC)
}

data class VideoEffectItem(
  val id: String = UUID.randomUUID().toString(),
  val effectId: String = "",
  val type: VideoEffectType? = null,
  val intensity: Float = 0.72f,
  val opacity: Float = 1.0f,
  val speed: Float = 1.0f,
  val scale: Float = 1.0f,
  val rotation: Float = 0f,
  val blurAmount: Float = 0f,
  val colorHex: String = "#22D3EE",
  val blendMode: com.example.core.effects.EffectBlendMode = com.example.core.effects.EffectBlendMode.NORMAL,
  val posX: Float = 0.5f,
  val posY: Float = 0.5f,
  val durationMs: Long = 0L,
  val enabled: Boolean = true,
  val keyframes: List<com.example.core.effects.EffectKeyframe> = emptyList(),
  val customLabel: String? = null
) {
  val resolvedEffectId: String
    get() = effectId.ifBlank {
      type?.let { com.example.core.effects.EffectCatalog.findByLegacyType(it)?.id } ?: "cin_warmth"
    }
}

enum class MaskType(val displayName: String) {
  NONE("No Mask"),
  CIRCLE("Radial Circle"),
  RECTANGLE("Frame Crop"),
  LINEAR_TOP("Horizon Fade"),
  SPLIT_VERTICAL("Split Screen")
}

enum class SpeedCurveType(val displayName: String) {
  UNIFORM("Uniform"),
  HERO_RAMP("Hero Ramp"),
  BULLET("Bullet Slow"),
  FLASH_IN("Flash In"),
  FLASH_OUT("Flash Out")
}

data class Keyframe(
  val id: String = UUID.randomUUID().toString(),
  val localTimeMs: Long,
  val scale: Float = 1f,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val rotation: Float = 0f,
  val opacity: Float = 1f
)

data class ChromaKeyConfig(
  val enabled: Boolean = false,
  val keyColorHex: String = "#00FF00",
  val similarity: Float = 0.35f,
  val smoothness: Float = 0.15f
)

data class ColorGrading(
  val exposure: Float = 0f,        // -1f..1f
  val brightness: Float = 0f,      // -1f..1f
  val contrast: Float = 1f,        // 0.5f..2f
  val highlights: Float = 0f,      // -1f..1f
  val shadows: Float = 0f,         // -1f..1f
  val whites: Float = 0f,          // -1f..1f
  val blacks: Float = 0f,          // -1f..1f
  val saturation: Float = 1f,      // 0f..2f
  val vibrance: Float = 0f,        // -1f..1f
  val temperature: Float = 0f,     // -1f..1f
  val tint: Float = 0f,            // -1f..1f
  val hue: Float = 0f,             // -180f..180f
  val sharpening: Float = 0f,      // 0f..1f
  val vignette: Float = 0f,        // 0f..1f
  val liftOffset: Float = 0f,      // Shadows color wheel shift (-1..1)
  val gammaOffset: Float = 0f,     // Midtones color wheel shift (-1..1)
  val gainOffset: Float = 0f,      // Highlights color wheel shift (-1..1)
  val curveShadows: Float = 0.25f, // 0..1
  val curveMidtones: Float = 0.5f, // 0..1
  val curveHighlights: Float = 0.75f // 0..1
)

enum class TransitionType(val displayName: String) {
  NONE("None"),
  CROSSFADE("Crossfade"),
  DISSOLVE("Dissolve"),
  SLIDE_LEFT("Slide Left"),
  ZOOM_IN("Zoom In"),
  FLASH_WHITE("Flash"),
  WIPE_RIGHT("Cinema Wipe"),
  GLITCH_CUT("Glitch Cut")
}

enum class TextAnimType(val displayName: String) {
  NONE("Static"),
  FADE("Smooth Fade"),
  TYPEWRITER("Typewriter"),
  BOUNCE("Bounce"),
  POP_IN("Pop In"),
  SLIDE_UP("Slide Up"),
  GLOW_PULSE("Glow Pulse")
}

enum class TextAlignMode(val displayName: String) {
  LEFT("Left"),
  CENTER("Center"),
  RIGHT("Right")
}

enum class TrackKind {
  VIDEO,
  AUDIO,
  TEXT,
  OVERLAY
}

data class TrackMeta(
  val id: String = UUID.randomUUID().toString(),
  val kind: TrackKind,
  val trackIndex: Int,
  val label: String,
  val isVisible: Boolean = true,
  val isMuted: Boolean = false,
  val isLocked: Boolean = false,
  val volume: Float = 1.0f
)

data class VideoClip(
  val id: String = UUID.randomUUID().toString(),
  val uri: String,
  val title: String,
  val sourceDurationMs: Long = 10000L,
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = sourceDurationMs,
  val trackIndex: Int = 0,
  val timelineStartMs: Long = 0L,
  val speed: Float = 1.0f,
  val speedCurve: SpeedCurveType = SpeedCurveType.UNIFORM,
  val volume: Float = 1.0f,
  val rotationDegrees: Int = 0,
  val scale: Float = 1.0f,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val opacity: Float = 1.0f,
  val cropLeft: Float = 0f,
  val cropTop: Float = 0f,
  val cropRight: Float = 1f,
  val cropBottom: Float = 1f,
  val isReversed: Boolean = false,
  val isFreezeFrame: Boolean = false,
  val freezeFrameAtMs: Long = 0L,
  val filterType: FilterType = FilterType.ORIGINAL,
  val brightness: Float = 0f,
  val contrast: Float = 1f,
  val saturation: Float = 1f,
  val temperature: Float = 0f,
  val vignette: Float = 0f,
  val colorGrading: ColorGrading = ColorGrading(),
  val effects: List<VideoEffectItem> = emptyList(),
  val maskType: MaskType = MaskType.NONE,
  val maskFeather: Float = 0.1f,
  val chromaKey: ChromaKeyConfig = ChromaKeyConfig(),
  val keyframes: List<Keyframe> = emptyList(),
  val transitionType: TransitionType = TransitionType.NONE,
  val transitionDurationMs: Long = 400L
) {
  val effectiveDurationMs: Long
    get() {
      if (isFreezeFrame) return 3000L
      val trimmed = (trimEndMs - trimStartMs).coerceAtLeast(100L)
      return (trimmed / speed.coerceIn(0.2f, 5.0f)).toLong()
    }

  fun resolvedColorGrading(): ColorGrading {
    return if (colorGrading == ColorGrading() &&
      (brightness != 0f || contrast != 1f || saturation != 1f || temperature != 0f || vignette != 0f)
    ) {
      colorGrading.copy(
        brightness = brightness,
        contrast = contrast,
        saturation = saturation,
        temperature = temperature,
        vignette = vignette
      )
    } else {
      colorGrading
    }
  }
}

data class AudioClip(
  val id: String = UUID.randomUUID().toString(),
  val uri: String,
  val title: String,
  val sourceDurationMs: Long = 15000L,
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = sourceDurationMs,
  val timelineStartMs: Long = 0L,
  val trackIndex: Int = 0,
  val volume: Float = 1.0f,
  val fadeInMs: Long = 0L,
  val fadeOutMs: Long = 0L,
  val eqBassDb: Float = 0f,
  val eqMidDb: Float = 0f,
  val eqTrebleDb: Float = 0f,
  val noiseReduction: Boolean = false,
  val isVoiceover: Boolean = false,
  val isExtracted: Boolean = false,
  val beatMarkersMs: List<Long> = emptyList()
) {
  val effectiveDurationMs: Long
    get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)
}

data class TextLayer(
  val id: String = UUID.randomUUID().toString(),
  val text: String = "Double tap to edit",
  val timelineStartMs: Long = 0L,
  val durationMs: Long = 3000L,
  val trackIndex: Int = 0,
  val fontIndex: Int = 0,
  val fontFamilyKey: String = "space_grotesk",
  val textColorHex: String = "#F8FAFC",
  val gradientEndHex: String? = null,
  val fontSizeSp: Int = 24,
  val isBold: Boolean = true,
  val letterSpacingSp: Float = 0.8f,
  val lineHeightMultiplier: Float = 1.2f,
  val alignment: TextAlignMode = TextAlignMode.CENTER,
  val hasShadow: Boolean = true,
  val shadowColorHex: String = "#80000000",
  val shadowBlur: Float = 8f,
  val hasOutline: Boolean = false,
  val outlineColorHex: String = "#000000",
  val outlineWidth: Float = 2f,
  val backgroundHex: String? = null,
  val backgroundRadiusDp: Int = 8,
  val positionX: Float = 0.5f,
  val positionY: Float = 0.5f,
  val scale: Float = 1f,
  val rotation: Float = 0f,
  val animationType: TextAnimType = TextAnimType.NONE
)

enum class OverlayKind {
  STICKER,
  MOTION_GRAPHIC,
  PIP_VIDEO,
  LIGHT_OVERLAY
}

data class OverlayItem(
  val id: String = UUID.randomUUID().toString(),
  val kind: OverlayKind,
  val label: String,
  val symbolOrUri: String,
  val timelineStartMs: Long = 0L,
  val durationMs: Long = 3000L,
  val trackIndex: Int = 0,
  val positionX: Float = 0.5f,
  val positionY: Float = 0.5f,
  val scale: Float = 1f,
  val rotation: Float = 0f,
  val opacity: Float = 0.9f
)

data class Project(
  val id: Long = 0L,
  val name: String,
  val createdAt: Long = System.currentTimeMillis(),
  val lastModifiedAt: Long = System.currentTimeMillis(),
  val aspectRatio: AspectRatio = AspectRatio.RATIO_9_16,
  val resolutionWidth: Int = 1080,
  val resolutionHeight: Int = 1920,
  val customAspectLabel: String? = null,
  val targetFps: Int = 30,
  val isFavorite: Boolean = false,
  val videoClips: List<VideoClip> = emptyList(),
  val audioClips: List<AudioClip> = emptyList(),
  val textLayers: List<TextLayer> = emptyList(),
  val overlays: List<OverlayItem> = emptyList(),
  val tracks: List<TrackMeta> = defaultTracks(),
  val thumbnailUri: String? = null
) {
  val effectiveAspectRatioFloat: Float
    get() = if (resolutionHeight > 0) resolutionWidth.toFloat() / resolutionHeight.toFloat() else aspectRatio.ratio

  val effectiveAspectLabel: String
    get() = customAspectLabel ?: aspectRatio.label

  val totalDurationMs: Long
    get() {
      val mainClips = videoClips.filter { it.trackIndex == 0 }
      var mainVideoDuration = 0L
      mainClips.forEachIndexed { index, clip ->
        if (index > 0) {
          val previous = mainClips[index - 1]
          if (previous.transitionType == TransitionType.CROSSFADE || previous.transitionType == TransitionType.DISSOLVE) {
            mainVideoDuration -= previous.transitionDurationMs.coerceIn(1L, minOf(previous.effectiveDurationMs, clip.effectiveDurationMs))
          }
        }
        mainVideoDuration += clip.effectiveDurationMs
      }
      val overlayVideoMax = videoClips.filter { it.trackIndex > 0 }.maxOfOrNull { it.timelineStartMs + it.effectiveDurationMs } ?: 0L
      val audioMax = audioClips.maxOfOrNull { it.timelineStartMs + it.effectiveDurationMs } ?: 0L
      val textMax = textLayers.maxOfOrNull { it.timelineStartMs + it.durationMs } ?: 0L
      val overlayMax = overlays.maxOfOrNull { it.timelineStartMs + it.durationMs } ?: 0L
      return maxOf(mainVideoDuration, overlayVideoMax, audioMax, textMax, overlayMax).coerceAtLeast(1000L)
    }

  companion object {
    fun defaultTracks(): List<TrackMeta> = listOf(
      TrackMeta(id = "v0", kind = TrackKind.VIDEO, trackIndex = 0, label = "V1"),
      TrackMeta(id = "a0", kind = TrackKind.AUDIO, trackIndex = 0, label = "A1"),
      TrackMeta(id = "t0", kind = TrackKind.TEXT, trackIndex = 0, label = "T1"),
      TrackMeta(id = "o0", kind = TrackKind.OVERLAY, trackIndex = 0, label = "FX1")
    )
  }
}
