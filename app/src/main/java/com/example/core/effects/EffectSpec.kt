package com.example.core.effects

import com.example.core.model.VideoEffectType
import java.util.UUID

enum class EffectCategoryV3(val displayName: String, val targetCount: Int, val accentHex: String) {
  CINEMATIC("Cinematic", 30, "#22D3EE"),
  GLITCH_DIGITAL("Glitch & Digital", 25, "#38BDF8"),
  VINTAGE_RETRO("Vintage & Retro", 25, "#F59E0B"),
  BLUR_FOCUS("Blur & Focus", 20, "#60A5FA"),
  LIGHT_GLOW("Light & Glow", 30, "#FBBF24"),
  MOTION_CAMERA("Motion & Camera", 25, "#10B981"),
  ARTISTIC("Artistic", 30, "#F43F5E"),
  RGB_DISTORTION("RGB & Distortion", 20, "#06B6D4"),
  FILM_TEXTURE("Film & Texture", 25, "#94A3B8"),
  PARTY_CREATIVE("Party & Creative", 30, "#EC4899")
}

enum class EffectParam(val label: String) {
  INTENSITY("Intensity"),
  OPACITY("Opacity"),
  SPEED("Speed"),
  SCALE("Scale"),
  ROTATION("Rotation"),
  BLUR_AMOUNT("Blur"),
  COLOR("Tint Color"),
  BLEND_MODE("Blend Mode"),
  POSITION("Position"),
  DURATION("Duration")
}

enum class EffectBlendMode(val label: String) {
  NORMAL("Normal"),
  SCREEN("Screen"),
  ADD("Linear Dodge"),
  MULTIPLY("Multiply"),
  OVERLAY("Overlay"),
  SOFT_LIGHT("Soft Light")
}

enum class EffectOverlayMode {
  NONE,
  ANAMORPHIC,
  VIGNETTE_SOFT,
  VIGNETTE_HEAVY,
  SCANLINES,
  CRT_GRID,
  VHS_TRACKING,
  DATAMOSH,
  PIXEL_SORT,
  RGB_SPLIT_BARS,
  DIGITAL_NOISE,
  FILM_GRAIN,
  DUST_SCRATCHES,
  FILM_BURN,
  FILM_GATE,
  OLD_FRAME,
  LIGHT_LEAK,
  SUN_RAYS,
  LENS_FLARE,
  PRISM_BEAM,
  HALO_BLOOM,
  SPOTLIGHT,
  NEON_EDGE,
  PAPER_GRAIN,
  CANVAS_WEAVE,
  HALFTONE_DOTS,
  EMBOSS_RELIEF,
  WATERCOLOR_BLEED,
  OIL_STROKES,
  CHARCOAL_SKETCH,
  SILHOUETTE_MATTE,
  MOSAIC_TILES,
  RAIN_STREAKS,
  SNOW_FLURRIES,
  CONFETTI_BURST,
  SPARKLES,
  STARFIELD,
  HEARTS,
  FIREWORKS,
  BUBBLES,
  DISCO_LIGHTS,
  HOLOGRAPHIC_WAVE,
  RAINBOW_SWEEP,
  AURORA_RIBBON
}

enum class EffectWarpMode {
  NONE,
  SHAKE,
  HANDHELD,
  ZOOM_SMOOTH,
  ZOOM_FAST,
  ZOOM_SLOW,
  PUSH_IN,
  PULL_OUT,
  PAN_LEFT,
  PAN_RIGHT,
  TILT_UP,
  TILT_DOWN,
  KEN_BURNS,
  ROTATE_CW,
  SPIN,
  ECHO_TRAIL,
  STUTTER,
  SPEED_PULSE,
  DOLLY_ZOOM,
  PARALLAX,
  WAVE,
  RIPPLE,
  SWIRL,
  BULGE,
  PINCH,
  FISHEYE,
  BARREL,
  PERSPECTIVE,
  HEAT_HAZE,
  LIQUID,
  WAVY_GLASS,
  MIRROR,
  KALEIDOSCOPE,
  PIXEL_WARP
}

enum class EffectImplStatus(val label: String) {
  SUPPORTED("Preview + Export Supported")
}

data class EffectRenderSpec(
  val redGain: Float = 1f,
  val greenGain: Float = 1f,
  val blueGain: Float = 1f,
  val redBias: Float = 0f,
  val greenBias: Float = 0f,
  val blueBias: Float = 0f,
  val contrast: Float = 1f,
  val saturation: Float = 1f,
  val hueShift: Float = 0f,
  val sepiaMix: Float = 0f,
  val invertMix: Float = 0f,
  val posterizeLevels: Int = 0,
  val solarizeMix: Float = 0f,
  val edgeMix: Float = 0f,
  val duotoneLowHex: String? = null,
  val duotoneHighHex: String? = null,
  val blurRadiusDp: Float = 0f,
  val radialBlurMix: Float = 0f,
  val directionalAngleDeg: Float = 0f,
  val tiltShiftBand: Float = 0f,
  val rgbSplitPx: Float = 0f,
  val pixelBlockPx: Float = 0f,
  val warpMode: EffectWarpMode = EffectWarpMode.NONE,
  val warpAmount: Float = 0f,
  val overlayMode: EffectOverlayMode = EffectOverlayMode.NONE,
  val primaryColorHex: String = "#22D3EE",
  val secondaryColorHex: String = "#38BDF8",
  val defaultBlend: EffectBlendMode = EffectBlendMode.NORMAL,
  val seed: Int = 1
)

data class EffectDefinition(
  val id: String,
  val name: String,
  val category: EffectCategoryV3,
  val description: String,
  val renderSpec: EffectRenderSpec,
  val supportedParams: Set<EffectParam>,
  val isTrending: Boolean = false,
  val defaultIntensity: Float = 0.72f,
  val defaultDurationMs: Long = 0L, // 0 = full clip duration
  val legacyType: VideoEffectType? = null,
  val status: EffectImplStatus = EffectImplStatus.SUPPORTED
)

data class EffectKeyframe(
  val id: String = UUID.randomUUID().toString(),
  val localTimeMs: Long,
  val intensity: Float = 0.7f,
  val opacity: Float = 1f,
  val speed: Float = 1f,
  val scale: Float = 1f,
  val rotation: Float = 0f,
  val posX: Float = 0.5f,
  val posY: Float = 0.5f
)

data class SavedCustomEffect(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val items: List<com.example.core.model.VideoEffectItem>,
  val createdAt: Long = System.currentTimeMillis()
)
