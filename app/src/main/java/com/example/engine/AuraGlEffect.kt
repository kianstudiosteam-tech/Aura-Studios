package com.example.engine

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import com.example.core.effects.EffectCatalog
import com.example.core.effects.EffectOverlayMode
import com.example.core.effects.EffectWarpMode
import com.example.core.model.VideoEffectItem
import com.example.core.model.MaskType

/**
 * Hardware-accelerated OpenGL ES 2.0 fragment shader effect compatible with both
 * Media3 ExoPlayer.setVideoEffects() live playback and Media3 Transformer MP4 export.
 */
@UnstableApi
class AuraGlEffect(
  private val clipEffects: List<VideoEffectItem>,
  private val clipDurationMs: Long,
  private val maskType: MaskType = MaskType.NONE,
  private val maskFeather: Float = 0.1f
) : GlEffect {

  override fun toGlShaderProgram(context: Context, useHdr: Boolean): BaseGlShaderProgram {
    return AuraGlShaderProgram(clipEffects, clipDurationMs, maskType, maskFeather, useHdr)
  }

  override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
    return maskType == MaskType.NONE && clipEffects.none { it.enabled && it.intensity > 0.01f && it.opacity > 0.01f }
  }
}

@UnstableApi
private class AuraGlShaderProgram(
  private val clipEffects: List<VideoEffectItem>,
  private val clipDurationMs: Long,
  private val maskType: MaskType,
  private val maskFeather: Float,
  useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

  private var glProgram: GlProgram? = null
  private var inputWidth = 1080
  private var inputHeight = 1920

  init {
    try {
      glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
        setBufferAttribute(
          "aFramePosition",
          GlUtil.getNormalizedCoordinateBounds(),
          GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
        )
      }
    } catch (e: GlUtil.GlException) {
      throw VideoFrameProcessingException(e)
    }
  }

  override fun configure(inputWidth: Int, inputHeight: Int): Size {
    this.inputWidth = inputWidth.coerceAtLeast(1)
    this.inputHeight = inputHeight.coerceAtLeast(1)
    return Size(this.inputWidth, this.inputHeight)
  }

  override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
    val program = glProgram ?: return
    val timeMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
    val timeSec = timeMs / 1000f

    // Aggregate shader uniforms across active stacked effects for the current timestamp
    var rgbGainR = 1f
    var rgbGainG = 1f
    var rgbGainB = 1f
    var rgbBiasR = 0f
    var rgbBiasG = 0f
    var rgbBiasB = 0f
    var contrast = 1f
    var saturation = 1f
    var sepiaMix = 0f
    var posterizeLevels = 0f
    var solarizeMix = 0f
    var edgeMix = 0f
    var blurAmt = 0f
    var radialBlur = 0f
    var directionalAngle = 0f
    var tiltShiftBand = 0f
    var rgbSplit = 0f
    var pixelSize = 0f
    var waveAmp = 0f
    var rippleAmp = 0f
    var swirlAmp = 0f
    var lensWarp = 0f // >0 bulge/fisheye, <0 pinch
    var mirrorMode = 0f // 1 mirror, 2 kaleidoscope
    var grainAmt = 0f
    var scanlineAmt = 0f
    var lightLeakAmt = 0f
    var rainbowAmt = 0f
    var vignetteAmt = 0f
    var anamorphicAmt = 0f
    var hueShiftDeg = 0f
    var invertMix = 0f
    var duotoneMix = 0f
    var duotoneLowR = 0f
    var duotoneLowG = 0f
    var duotoneLowB = 0f
    var duotoneHighR = 1f
    var duotoneHighG = 1f
    var duotoneHighB = 1f
    var tintR = 0.13f
    var tintG = 0.83f
    var tintB = 0.93f

    for (item in clipEffects) {
      val r = EffectEngine.resolveEffectAtTime(item, timeMs)
      if (!r.isActiveAtTime) continue
      val w = (r.intensity * r.opacity).coerceIn(0f, 1.35f)
      if (w <= 0.01f) continue
      val spec = r.definition.renderSpec

      rgbGainR *= lerp(1f, spec.redGain, w)
      rgbGainG *= lerp(1f, spec.greenGain, w)
      rgbGainB *= lerp(1f, spec.blueGain, w)
      rgbBiasR += (spec.redBias / 255f) * w
      rgbBiasG += (spec.greenBias / 255f) * w
      rgbBiasB += (spec.blueBias / 255f) * w
      contrast *= lerp(1f, spec.contrast, w)
      saturation *= lerp(1f, spec.saturation, w)
      sepiaMix = maxOf(sepiaMix, spec.sepiaMix * w)
      hueShiftDeg += spec.hueShift * w
      invertMix = maxOf(invertMix, spec.invertMix * w)
      if (spec.duotoneLowHex != null && spec.duotoneHighHex != null) {
        try {
          val low = android.graphics.Color.parseColor(spec.duotoneLowHex)
          val high = android.graphics.Color.parseColor(spec.duotoneHighHex)
          duotoneLowR = android.graphics.Color.red(low) / 255f
          duotoneLowG = android.graphics.Color.green(low) / 255f
          duotoneLowB = android.graphics.Color.blue(low) / 255f
          duotoneHighR = android.graphics.Color.red(high) / 255f
          duotoneHighG = android.graphics.Color.green(high) / 255f
          duotoneHighB = android.graphics.Color.blue(high) / 255f
          duotoneMix = maxOf(duotoneMix, w)
        } catch (_: IllegalArgumentException) {
          // Ignore malformed catalog colors and keep the remaining effect active.
        }
      }
      if (spec.posterizeLevels > 0) posterizeLevels = spec.posterizeLevels.toFloat()
      solarizeMix = maxOf(solarizeMix, spec.solarizeMix * w)
      edgeMix = maxOf(edgeMix, spec.edgeMix * w)
      blurAmt = maxOf(blurAmt, (r.blurAmount / 12f) * w)
      radialBlur = maxOf(radialBlur, spec.radialBlurMix * w)
      if (spec.directionalAngleDeg != 0f) directionalAngle = spec.directionalAngleDeg
      tiltShiftBand = maxOf(tiltShiftBand, spec.tiltShiftBand * w)
      rgbSplit += (spec.rgbSplitPx / inputWidth.toFloat()) * w
      if (spec.pixelBlockPx > 1f) pixelSize = maxOf(pixelSize, (spec.pixelBlockPx / inputWidth.toFloat()) * w * 1.4f)

      when (spec.warpMode) {
        EffectWarpMode.WAVE, EffectWarpMode.HEAT_HAZE, EffectWarpMode.LIQUID, EffectWarpMode.WAVY_GLASS ->
          waveAmp += 0.024f * spec.warpAmount.coerceAtLeast(0.4f) * w
        EffectWarpMode.PIXEL_WARP -> {
          waveAmp += 0.018f * spec.warpAmount.coerceAtLeast(0.4f) * w
          if (spec.pixelBlockPx <= 1f) pixelSize = maxOf(pixelSize, 0.018f * w)
        }
        EffectWarpMode.PERSPECTIVE -> {
          lensWarp += 0.24f * spec.warpAmount.coerceAtLeast(0.4f) * w
          waveAmp += 0.008f * w
        }
        EffectWarpMode.ECHO_TRAIL -> {
          rgbSplit += 0.006f * spec.warpAmount.coerceAtLeast(0.4f) * w
          blurAmt = maxOf(blurAmt, 0.35f * w)
        }
        EffectWarpMode.RIPPLE -> rippleAmp += 0.032f * spec.warpAmount.coerceAtLeast(0.4f) * w
        EffectWarpMode.SWIRL -> swirlAmp += 2.2f * spec.warpAmount.coerceAtLeast(0.4f) * w
        EffectWarpMode.BULGE, EffectWarpMode.FISHEYE, EffectWarpMode.BARREL ->
          lensWarp += 0.55f * spec.warpAmount.coerceAtLeast(0.4f) * w
        EffectWarpMode.PINCH -> lensWarp -= 0.5f * spec.warpAmount.coerceAtLeast(0.4f) * w
        EffectWarpMode.MIRROR -> mirrorMode = maxOf(mirrorMode, 1f)
        EffectWarpMode.KALEIDOSCOPE -> mirrorMode = 2f
        else -> Unit
      }

      when (spec.overlayMode) {
        EffectOverlayMode.ANAMORPHIC, EffectOverlayMode.FILM_GATE, EffectOverlayMode.OLD_FRAME ->
          anamorphicAmt = maxOf(anamorphicAmt, 0.115f * w)
        EffectOverlayMode.VIGNETTE_SOFT -> vignetteAmt = maxOf(vignetteAmt, 0.45f * w)
        EffectOverlayMode.VIGNETTE_HEAVY, EffectOverlayMode.SILHOUETTE_MATTE ->
          vignetteAmt = maxOf(vignetteAmt, 0.78f * w)
        EffectOverlayMode.SCANLINES, EffectOverlayMode.CRT_GRID, EffectOverlayMode.VHS_TRACKING ->
          scanlineAmt = maxOf(scanlineAmt, 0.55f * w)
        EffectOverlayMode.FILM_GRAIN, EffectOverlayMode.DIGITAL_NOISE, EffectOverlayMode.DUST_SCRATCHES, EffectOverlayMode.PAPER_GRAIN, EffectOverlayMode.CANVAS_WEAVE ->
          grainAmt = maxOf(grainAmt, 0.35f * w)
        EffectOverlayMode.LIGHT_LEAK, EffectOverlayMode.FILM_BURN, EffectOverlayMode.SUN_RAYS, EffectOverlayMode.LENS_FLARE, EffectOverlayMode.HALO_BLOOM, EffectOverlayMode.SPOTLIGHT, EffectOverlayMode.PRISM_BEAM ->
          lightLeakAmt = maxOf(lightLeakAmt, 0.45f * w)
        EffectOverlayMode.RAINBOW_SWEEP, EffectOverlayMode.HOLOGRAPHIC_WAVE, EffectOverlayMode.AURORA_RIBBON, EffectOverlayMode.DISCO_LIGHTS ->
          rainbowAmt = maxOf(rainbowAmt, 0.4f * w)
        else -> Unit
      }

      try {
        val cInt = android.graphics.Color.parseColor(item.colorHex.ifBlank { spec.primaryColorHex })
        tintR = android.graphics.Color.red(cInt) / 255f
        tintG = android.graphics.Color.green(cInt) / 255f
        tintB = android.graphics.Color.blue(cInt) / 255f
      } catch (_: Exception) {}
    }

    try {
      program.use()
      program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
      program.setFloatsUniform("uTexTransformationMatrix", GlUtil.create4x4IdentityMatrix())
      program.setFloatsUniform("uTransformationMatrix", GlUtil.create4x4IdentityMatrix())
      program.setFloatUniform("uTime", timeSec)
      program.setFloatsUniform("uRgbGain", floatArrayOf(rgbGainR, rgbGainG, rgbGainB))
      program.setFloatsUniform("uRgbBias", floatArrayOf(rgbBiasR, rgbBiasG, rgbBiasB))
      program.setFloatsUniform("uColorCtrl", floatArrayOf(contrast, saturation, sepiaMix, posterizeLevels))
      program.setFloatsUniform("uFxCtrl", floatArrayOf(solarizeMix, edgeMix, blurAmt, rgbSplit))
      program.setFloatsUniform("uBlurShape", floatArrayOf(radialBlur, directionalAngle, tiltShiftBand))
      program.setFloatsUniform("uWarpCtrl", floatArrayOf(pixelSize, waveAmp, rippleAmp, swirlAmp))
      program.setFloatsUniform("uLensCtrl", floatArrayOf(lensWarp, mirrorMode, grainAmt, scanlineAmt))
      program.setFloatsUniform("uLightCtrl", floatArrayOf(lightLeakAmt, rainbowAmt, vignetteAmt, anamorphicAmt))
      program.setFloatsUniform("uToneCtrl", floatArrayOf(hueShiftDeg, invertMix, duotoneMix, 0f))
      program.setFloatsUniform("uDuotoneLow", floatArrayOf(duotoneLowR, duotoneLowG, duotoneLowB))
      program.setFloatsUniform("uDuotoneHigh", floatArrayOf(duotoneHighR, duotoneHighG, duotoneHighB))
      program.setFloatsUniform("uTintColor", floatArrayOf(tintR, tintG, tintB))
      val maskCode = when (maskType) {
        MaskType.NONE -> 0f
        MaskType.CIRCLE -> 1f
        MaskType.RECTANGLE -> 2f
        MaskType.LINEAR_TOP -> 3f
        MaskType.SPLIT_VERTICAL -> 4f
      }
      program.setFloatsUniform(
        "uMaskCtrl",
        floatArrayOf(maskCode, maskFeather.coerceIn(0f, 1f) * 0.08f, inputWidth.toFloat() / inputHeight.toFloat())
      )
      program.bindAttributesAndUniforms()

      GLES20.glClearColor(0f, 0f, 0f, 1f)
      GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
      GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    } catch (e: GlUtil.GlException) {
      throw VideoFrameProcessingException(e)
    }
  }

  override fun release() {
    super.release()
    try {
      glProgram?.delete()
    } catch (e: GlUtil.GlException) {
      throw VideoFrameProcessingException(e)
    }
  }

  private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

  companion object {
    private const val VERTEX_SHADER = """
      attribute vec4 aFramePosition;
      uniform mat4 uTransformationMatrix;
      uniform mat4 uTexTransformationMatrix;
      varying vec2 vTexSamplingCoord;
      void main() {
        gl_Position = uTransformationMatrix * aFramePosition;
        vec4 texCoord = vec4(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5, 0.0, 1.0);
        vTexSamplingCoord = (uTexTransformationMatrix * texCoord).xy;
      }
    """

    private const val FRAGMENT_SHADER = """
      precision mediump float;
      uniform sampler2D uTexSampler;
      varying vec2 vTexSamplingCoord;
      uniform float uTime;
      uniform vec3 uRgbGain;
      uniform vec3 uRgbBias;
      uniform vec4 uColorCtrl;   // contrast, saturation, sepia, posterize
      uniform vec4 uFxCtrl;      // solarize, edge, blur, rgbSplit
      uniform vec3 uBlurShape;   // radial blur, directional angle, tilt-shift band
      uniform vec4 uWarpCtrl;    // pixelSize, wave, ripple, swirl
      uniform vec4 uLensCtrl;    // lensWarp, mirrorMode, grain, scanlines
      uniform vec4 uLightCtrl;   // lightLeak, rainbow, vignette, anamorphic
      uniform vec3 uTintColor;
      uniform vec4 uToneCtrl; // hue shift degrees, invert mix, duotone mix
      uniform vec3 uDuotoneLow;
      uniform vec3 uDuotoneHigh;
      uniform vec3 uMaskCtrl; // type, feather width, frame aspect ratio

      vec3 hueRotate(vec3 color, float degrees) {
        float angle = radians(mod(degrees, 360.0));
        float c = cos(angle);
        float sn = sin(angle);
        mat3 m = mat3(
          0.213 + c * 0.787 - sn * 0.213,
          0.213 - c * 0.213 + sn * 0.143,
          0.213 - c * 0.213 - sn * 0.787,
          0.715 - c * 0.715 - sn * 0.715,
          0.715 + c * 0.285 + sn * 0.140,
          0.715 - c * 0.715 + sn * 0.715,
          0.072 - c * 0.072 + sn * 0.928,
          0.072 - c * 0.072 - sn * 0.283,
          0.072 + c * 0.928 + sn * 0.072
        );
        return clamp(color * m, 0.0, 1.0);
      }

      float rand(vec2 co) {
        return fract(sin(dot(co.xy, vec2(12.9898, 78.233)) + uTime) * 43758.5453);
      }

      void main() {
        vec2 uv = vTexSamplingCoord;

        // Anamorphic bars early cutout
        if (uLightCtrl.w > 0.01 && (uv.y < uLightCtrl.w || uv.y > 1.0 - uLightCtrl.w)) {
          gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
          return;
        }

        // Mirror / Kaleidoscope UV folding
        if (uLensCtrl.y > 1.5) {
          vec2 p = uv - 0.5;
          float angle = atan(p.y, p.x);
          float r = length(p);
          float seg = 3.14159 / 3.0;
          angle = mod(angle, seg);
          angle = abs(angle - seg * 0.5);
          uv = vec2(cos(angle), sin(angle)) * r + 0.5;
        } else if (uLensCtrl.y > 0.5) {
          if (uv.x > 0.5) uv.x = 1.0 - uv.x;
        }

        // Swirl + Lens warp (Bulge / Fisheye / Pinch)
        vec2 centered = uv - 0.5;
        float dist = length(centered);
        if (abs(uWarpCtrl.w) > 0.01 && dist < 0.7) {
          float sw = uWarpCtrl.w * (0.7 - dist);
          float s = sin(sw);
          float c = cos(sw);
          centered = vec2(centered.x * c - centered.y * s, centered.x * s + centered.y * c);
        }
        if (abs(uLensCtrl.x) > 0.01) {
          float k = 1.0 + uLensCtrl.x * (dist * dist - 0.25);
          centered *= k;
        }
        uv = centered + 0.5;

        // Wave & Ripple warps
        if (uWarpCtrl.y > 0.001) {
          uv.x += sin(uv.y * 18.0 + uTime * 5.0) * uWarpCtrl.y;
        }
        if (uWarpCtrl.z > 0.001) {
          uv += normalize(uv - 0.5 + 0.0001) * sin(dist * 32.0 - uTime * 7.0) * uWarpCtrl.z;
        }

        // Pixelation / Mosaic
        if (uWarpCtrl.x > 0.002) {
          uv = floor(uv / uWarpCtrl.x) * uWarpCtrl.x;
        }
        uv = clamp(uv, vec2(0.001), vec2(0.999));

        // Base + RGB Split + Gaussian / directional / radial / tilt-shift blur.
        float split = uFxCtrl.w;
        float blur = uFxCtrl.z * 0.008;
        float tiltDistance = abs(uv.y - 0.5);
        float tiltBlur = uBlurShape.z > 0.001
          ? smoothstep(uBlurShape.z, uBlurShape.z + 0.22, tiltDistance) * 0.0035
          : 0.0;
        float radialAmount = uBlurShape.x * 0.0035;
        vec2 blurDirection = vec2(cos(radians(uBlurShape.y)), sin(radians(uBlurShape.y)));
        vec2 radialDirection = normalize(uv - 0.5 + vec2(0.0001));
        vec2 directionalOffset = blurDirection * (blur + tiltBlur);
        vec2 radialOffset = radialDirection * radialAmount;
        vec4 baseColor;
        if (blur > 0.0008 || tiltBlur > 0.0001 || radialAmount > 0.0001) {
          vec4 acc = texture2D(uTexSampler, uv) * 0.4;
          acc += texture2D(uTexSampler, clamp(uv + directionalOffset + radialOffset, 0.0, 1.0)) * 0.15;
          acc += texture2D(uTexSampler, clamp(uv - directionalOffset - radialOffset, 0.0, 1.0)) * 0.15;
          acc += texture2D(uTexSampler, clamp(uv + directionalOffset - radialOffset, 0.0, 1.0)) * 0.15;
          acc += texture2D(uTexSampler, clamp(uv - directionalOffset + radialOffset, 0.0, 1.0)) * 0.15;
          baseColor = acc;
        } else {
          baseColor = texture2D(uTexSampler, uv);
        }

        if (split > 0.001) {
          float rChan = texture2D(uTexSampler, clamp(uv + vec2(split, 0.0), 0.0, 1.0)).r;
          float bChan = texture2D(uTexSampler, clamp(uv - vec2(split, 0.0), 0.0, 1.0)).b;
          baseColor.r = rChan;
          baseColor.b = bChan;
        }

        vec3 rgb = baseColor.rgb * uRgbGain + uRgbBias;

        // Edge Detection / Neon Edges
        if (uFxCtrl.y > 0.01) {
          vec3 n1 = texture2D(uTexSampler, clamp(uv + vec2(0.003, 0.0), 0.0, 1.0)).rgb;
          vec3 n2 = texture2D(uTexSampler, clamp(uv + vec2(0.0, 0.003), 0.0, 1.0)).rgb;
          float edge = length(rgb - n1) + length(rgb - n2);
          rgb = mix(rgb, uTintColor * clamp(edge * 4.5, 0.0, 1.5), uFxCtrl.y);
        }

        // Solarize
        if (uFxCtrl.x > 0.01) {
          vec3 sol = mix(rgb, 1.0 - rgb, step(0.5, rgb));
          rgb = mix(rgb, sol, uFxCtrl.x);
        }

        // Posterize
        if (uColorCtrl.w > 1.5) {
          rgb = floor(rgb * uColorCtrl.w) / uColorCtrl.w;
        }

        // Contrast & Saturation
        rgb = (rgb - 0.5) * uColorCtrl.x + 0.5;
        float luma = dot(rgb, vec3(0.299, 0.587, 0.114));
        rgb = mix(vec3(luma), rgb, uColorCtrl.y);

        // Sepia
        if (uColorCtrl.z > 0.01) {
          vec3 sep = vec3(
            dot(rgb, vec3(0.393, 0.769, 0.189)),
            dot(rgb, vec3(0.349, 0.686, 0.168)),
            dot(rgb, vec3(0.272, 0.534, 0.131))
          );
          rgb = mix(rgb, sep, uColorCtrl.z);
        }

        // Hue shift, invert and duotone were previously catalog-only values:
        // they are now applied by the same shader in preview and Transformer export.
        if (abs(uToneCtrl.x) > 0.01) {
          rgb = hueRotate(rgb, uToneCtrl.x);
        }
        if (uToneCtrl.y > 0.001) {
          rgb = mix(rgb, 1.0 - rgb, clamp(uToneCtrl.y, 0.0, 1.0));
        }
        if (uToneCtrl.z > 0.001) {
          float toneLuma = dot(rgb, vec3(0.299, 0.587, 0.114));
          vec3 duotone = mix(uDuotoneLow, uDuotoneHigh, toneLuma);
          rgb = mix(rgb, duotone, clamp(uToneCtrl.z, 0.0, 1.0));
        }

        // Scanlines / CRT
        if (uLensCtrl.w > 0.01) {
          float sl = 0.5 + 0.5 * sin(uv.y * 520.0);
          rgb *= mix(1.0, 0.65 + 0.35 * sl, uLensCtrl.w);
        }

        // Film Grain / Noise
        if (uLensCtrl.z > 0.01) {
          rgb += (rand(uv) - 0.5) * uLensCtrl.z * 0.25;
        }

        // Light Leak / Glow
        if (uLightCtrl.x > 0.01) {
          float leak = 1.0 - smoothstep(0.1, 0.95, length(uv - vec2(0.18 + 0.1 * sin(uTime), 0.22)));
          rgb += uTintColor * leak * uLightCtrl.x * 0.65;
        }

        // Rainbow / Holographic Sweep
        if (uLightCtrl.y > 0.01) {
          vec3 rb = 0.5 + 0.5 * cos(uTime * 2.0 + uv.xyx * 5.0 + vec3(0.0, 2.0, 4.0));
          rgb = mix(rgb, rgb + rb * 0.45, uLightCtrl.y);
        }

        // Vignette
        if (uLightCtrl.z > 0.01) {
          float vig = smoothstep(0.85, 0.25, dist);
          rgb *= mix(1.0, vig, uLightCtrl.z);
        }

        float maskAlpha = 1.0;
        float feather = max(uMaskCtrl.y, 0.0005);
        if (uMaskCtrl.x > 0.5 && uMaskCtrl.x < 1.5) {
          float radius = min(uMaskCtrl.z, 1.0) * 0.5;
          float distanceFromCenter = length((uv - 0.5) * vec2(uMaskCtrl.z, 1.0));
          maskAlpha = 1.0 - smoothstep(radius - feather, radius + feather, distanceFromCenter);
        } else if (uMaskCtrl.x > 1.5 && uMaskCtrl.x < 2.5) {
          float edgeDistance = min(
            min(uv.x * uMaskCtrl.z, (1.0 - uv.x) * uMaskCtrl.z),
            min(uv.y, 1.0 - uv.y)
          );
          maskAlpha = smoothstep(0.0, feather, edgeDistance);
        } else if (uMaskCtrl.x > 2.5 && uMaskCtrl.x < 3.5) {
          maskAlpha = smoothstep(0.15 - feather, 0.15 + feather, uv.y);
        } else if (uMaskCtrl.x > 3.5) {
          maskAlpha = 1.0 - smoothstep(0.5 - feather, 0.5 + feather, uv.x);
        }
        gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), baseColor.a * maskAlpha);
      }
    """
  }
}
