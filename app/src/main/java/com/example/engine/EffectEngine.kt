package com.example.engine

import androidx.compose.ui.graphics.ColorMatrix
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import android.graphics.Canvas
import androidx.media3.effect.CanvasOverlay
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import com.example.core.effects.EffectCatalog
import com.example.core.effects.EffectDefinition
import com.example.core.effects.EffectKeyframe
import com.example.core.effects.EffectOverlayMode
import com.example.core.effects.EffectRenderSpec
import com.example.core.effects.EffectWarpMode
import com.example.core.model.VideoClip
import com.example.core.model.VideoEffectItem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class ResolvedEffectState(
  val item: VideoEffectItem,
  val definition: EffectDefinition,
  val intensity: Float,
  val opacity: Float,
  val speed: Float,
  val scale: Float,
  val rotation: Float,
  val posX: Float,
  val posY: Float,
  val blurAmount: Float,
  val isActiveAtTime: Boolean
)

data class CameraMotionState(
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
  val offsetXNorm: Float = 0f,
  val offsetYNorm: Float = 0f,
  val rotationDeg: Float = 0f,
  val brightnessPulse: Float = 0f
)

object EffectEngine {

  fun resolveEffectAtTime(item: VideoEffectItem, localTimeMs: Long): ResolvedEffectState {
    val def = EffectCatalog.resolveForItem(item)
    if (!item.enabled) {
      return ResolvedEffectState(
        item = item,
        definition = def,
        intensity = 0f,
        opacity = 0f,
        speed = item.speed,
        scale = 1f,
        rotation = 0f,
        posX = item.posX,
        posY = item.posY,
        blurAmount = 0f,
        isActiveAtTime = false
      )
    }

    if (item.durationMs > 0L && localTimeMs > item.durationMs) {
      return ResolvedEffectState(
        item = item,
        definition = def,
        intensity = 0f,
        opacity = 0f,
        speed = item.speed,
        scale = 1f,
        rotation = 0f,
        posX = item.posX,
        posY = item.posY,
        blurAmount = 0f,
        isActiveAtTime = false
      )
    }

    val kfs = item.keyframes
    if (kfs.isEmpty()) {
      return ResolvedEffectState(
        item = item,
        definition = def,
        intensity = item.intensity.coerceIn(0f, 1.5f),
        opacity = item.opacity.coerceIn(0f, 1f),
        speed = item.speed.coerceIn(0.1f, 3f),
        scale = item.scale.coerceIn(0.3f, 3f),
        rotation = item.rotation,
        posX = item.posX,
        posY = item.posY,
        blurAmount = if (item.blurAmount > 0f) item.blurAmount else def.renderSpec.blurRadiusDp,
        isActiveAtTime = true
      )
    }

    val sorted = kfs.sortedBy { it.localTimeMs }
    val kf: EffectKeyframe = when {
      localTimeMs <= sorted.first().localTimeMs -> sorted.first()
      localTimeMs >= sorted.last().localTimeMs -> sorted.last()
      else -> {
        var interpolated = sorted.last()
        for (i in 0 until sorted.lastIndex) {
          val a = sorted[i]
          val b = sorted[i + 1]
          if (localTimeMs in a.localTimeMs..b.localTimeMs) {
            val span = (b.localTimeMs - a.localTimeMs).coerceAtLeast(1L).toFloat()
            val rawT = (localTimeMs - a.localTimeMs) / span
            // Smoothstep easing for natural keyframe transitions
            val t = rawT * rawT * (3f - 2f * rawT)
            interpolated = EffectKeyframe(
              localTimeMs = localTimeMs,
              intensity = lerp(a.intensity, b.intensity, t),
              opacity = lerp(a.opacity, b.opacity, t),
              speed = lerp(a.speed, b.speed, t),
              scale = lerp(a.scale, b.scale, t),
              rotation = lerp(a.rotation, b.rotation, t),
              posX = lerp(a.posX, b.posX, t),
              posY = lerp(a.posY, b.posY, t)
            )
            break
          }
        }
        interpolated
      }
    }

    return ResolvedEffectState(
      item = item,
      definition = def,
      intensity = kf.intensity.coerceIn(0f, 1.5f),
      opacity = kf.opacity.coerceIn(0f, 1f),
      speed = kf.speed.coerceIn(0.1f, 3f),
      scale = kf.scale.coerceIn(0.3f, 3f),
      rotation = kf.rotation,
      posX = kf.posX,
      posY = kf.posY,
      blurAmount = if (item.blurAmount > 0f) item.blurAmount else def.renderSpec.blurRadiusDp,
      isActiveAtTime = true
    )
  }

  fun aggregateColorMatrix(
    clip: VideoClip,
    localTimeMs: Long,
    extraPreviewEffect: VideoEffectItem? = null
  ): ColorMatrix {
    val base = FilterEngine.calculateColorMatrix(clip.filterType, clip.resolvedColorGrading())
    val allEffects = buildList {
      addAll(clip.effects)
      if (extraPreviewEffect != null) add(extraPreviewEffect)
    }

    val result = ColorMatrix(base.values.copyOf())
    for (fxItem in allEffects) {
      val resolved = resolveEffectAtTime(fxItem, localTimeMs)
      if (!resolved.isActiveAtTime) continue
      val weight = (resolved.intensity * resolved.opacity).coerceIn(0f, 1.2f)
      if (weight <= 0.01f) continue

      val spec = resolved.definition.renderSpec
      val fxMatrix = colorMatrixForSpec(spec, weight)
      result.timesAssign(fxMatrix)
    }
    return result
  }

  fun colorMatrixForSpec(spec: EffectRenderSpec, weight: Float): ColorMatrix {
    val w = weight.coerceIn(0f, 1.2f)
    val rG = lerp(1f, spec.redGain, w)
    val gG = lerp(1f, spec.greenGain, w)
    val bG = lerp(1f, spec.blueGain, w)
    val rB = spec.redBias * w
    val gB = spec.greenBias * w
    val bB = spec.blueBias * w
    val c = lerp(1f, spec.contrast, w).coerceIn(0.3f, 2.5f)
    val cOffset = (1f - c) * 128f

    val gainMatrix = ColorMatrix(
      floatArrayOf(
        rG * c, 0f, 0f, 0f, rB + cOffset,
        0f, gG * c, 0f, 0f, gB + cOffset,
        0f, 0f, bG * c, 0f, bB + cOffset,
        0f, 0f, 0f, 1f, 0f
      )
    )

    val satMatrix = ColorMatrix()
    satMatrix.setToSaturation(lerp(1f, spec.saturation, w).coerceIn(0f, 2.5f))

    val out = ColorMatrix()
    out.timesAssign(gainMatrix)
    out.timesAssign(satMatrix)

    if (spec.sepiaMix > 0.01f) {
      val sm = (spec.sepiaMix * w).coerceIn(0f, 1f)
      val sepia = ColorMatrix(
        floatArrayOf(
          lerp(1f, 0.393f, sm), lerp(0f, 0.769f, sm), lerp(0f, 0.189f, sm), 0f, 0f,
          lerp(0f, 0.349f, sm), lerp(1f, 0.686f, sm), lerp(0f, 0.168f, sm), 0f, 0f,
          lerp(0f, 0.272f, sm), lerp(0f, 0.534f, sm), lerp(1f, 0.131f, sm), 0f, 0f,
          0f, 0f, 0f, 1f, 0f
        )
      )
      out.timesAssign(sepia)
    }

    if (abs(spec.hueShift) > 0.5f) {
      val rad = Math.toRadians((spec.hueShift * w).toDouble())
      val cosV = cos(rad).toFloat()
      val sinV = sin(rad).toFloat()
      val lR = 0.213f
      val lG = 0.715f
      val lB = 0.072f
      val hueM = ColorMatrix(
        floatArrayOf(
          lR + cosV * (1 - lR) + sinV * (-lR), lG + cosV * (-lG) + sinV * (-lG), lB + cosV * (-lB) + sinV * (1 - lB), 0f, 0f,
          lR + cosV * (-lR) + sinV * 0.143f, lG + cosV * (1 - lG) + sinV * 0.140f, lB + cosV * (-lB) + sinV * -0.283f, 0f, 0f,
          lR + cosV * (-lR) + sinV * -(1 - lR), lG + cosV * (-lG) + sinV * lG, lB + cosV * (1 - lB) + sinV * lB, 0f, 0f,
          0f, 0f, 0f, 1f, 0f
        )
      )
      out.timesAssign(hueM)
    }
    return out
  }

  fun computeCameraMotion(
    effects: List<VideoEffectItem>,
    localTimeMs: Long,
    clipDurationMs: Long,
    extraPreviewEffect: VideoEffectItem? = null
  ): CameraMotionState {
    var scaleX = 1f
    var scaleY = 1f
    var offsetX = 0f
    var offsetY = 0f
    var rot = 0f
    var pulse = 0f

    val sec = (localTimeMs / 1000f)
    val durSec = (clipDurationMs.coerceAtLeast(1000L) / 1000f)
    val normT = (sec / durSec).coerceIn(0f, 1f)

    val list = buildList {
      addAll(effects)
      if (extraPreviewEffect != null) add(extraPreviewEffect)
    }

    for (item in list) {
      val r = resolveEffectAtTime(item, localTimeMs)
      if (!r.isActiveAtTime) continue
      val spec = r.definition.renderSpec
      val w = (spec.warpAmount.coerceAtLeast(0.35f) * r.intensity * r.opacity).coerceIn(0f, 1.5f)
      val t = sec * r.speed
      scaleX *= r.scale
      scaleY *= r.scale
      rot += r.rotation

      when (spec.warpMode) {
        EffectWarpMode.SHAKE -> {
          offsetX += sin(t * 28f) * 0.032f * w
          offsetY += cos(t * 34f) * 0.032f * w
          rot += sin(t * 21f) * 3.5f * w
        }
        EffectWarpMode.HANDHELD -> {
          offsetX += (sin(t * 2.1f) * 0.015f + sin(t * 5.7f) * 0.006f) * w
          offsetY += (cos(t * 1.7f) * 0.015f + cos(t * 4.3f) * 0.006f) * w
          rot += sin(t * 1.3f) * 1.8f * w
        }
        EffectWarpMode.ZOOM_SMOOTH -> {
          val z = 1f + normT * 0.25f * w
          scaleX *= z; scaleY *= z
        }
        EffectWarpMode.ZOOM_FAST -> {
          val p = (0.5f + 0.5f * sin(t * 6.5f))
          val z = 1f + p * 0.24f * w
          scaleX *= z; scaleY *= z
        }
        EffectWarpMode.ZOOM_SLOW -> {
          val z = 1f + normT * 0.14f * w
          scaleX *= z; scaleY *= z
        }
        EffectWarpMode.PUSH_IN -> {
          val z = 1f + normT * 0.35f * w
          scaleX *= z; scaleY *= z
        }
        EffectWarpMode.PULL_OUT -> {
          val z = 1f + (1f - normT) * 0.32f * w
          scaleX *= z; scaleY *= z
        }
        EffectWarpMode.PAN_LEFT -> offsetX -= (normT - 0.5f) * 0.14f * w
        EffectWarpMode.PAN_RIGHT -> offsetX += (normT - 0.5f) * 0.14f * w
        EffectWarpMode.TILT_UP -> offsetY -= (normT - 0.5f) * 0.14f * w
        EffectWarpMode.TILT_DOWN -> offsetY += (normT - 0.5f) * 0.14f * w
        EffectWarpMode.KEN_BURNS -> {
          val z = 1.05f + normT * 0.22f * w
          scaleX *= z; scaleY *= z
          offsetX += (normT - 0.5f) * 0.08f * w
          offsetY -= (normT - 0.5f) * 0.06f * w
        }
        EffectWarpMode.ROTATE_CW -> rot += (normT * 24f * w)
        EffectWarpMode.SPIN -> rot += (t * 120f * w) % 360f
        EffectWarpMode.SPEED_PULSE -> {
          val b = (0.5f + 0.5f * sin(t * 8f))
          val z = 1f + b * 0.12f * w
          scaleX *= z; scaleY *= z
          pulse += b * 0.18f * w
        }
        EffectWarpMode.DOLLY_ZOOM -> {
          val z = 1f + sin(normT * PI.toFloat()) * 0.35f * w
          scaleX *= z; scaleY *= z
        }
        EffectWarpMode.PARALLAX -> {
          offsetX += sin(t * 2.4f) * 0.04f * w
          scaleX *= (1.06f + 0.04f * w)
          scaleY *= (1.06f + 0.04f * w)
        }
        EffectWarpMode.STUTTER -> {
          val stepT = ((t * 8f).toInt() / 8f)
          offsetX += sin(stepT * 19f) * 0.015f * w
        }
        else -> Unit
      }
    }

    return CameraMotionState(
      scaleX = scaleX.coerceIn(0.4f, 3.0f),
      scaleY = scaleY.coerceIn(0.4f, 3.0f),
      offsetXNorm = offsetX.coerceIn(-0.45f, 0.45f),
      offsetYNorm = offsetY.coerceIn(-0.45f, 0.45f),
      rotationDeg = rot,
      brightnessPulse = pulse
    )
  }

  fun transitionProgressAtTime(clip: VideoClip, localTimeMs: Long): Float {
    val durationMs = clip.effectiveDurationMs.coerceAtLeast(1L)
    val transitionMs = clip.transitionDurationMs.coerceIn(1L, durationMs)
    val transitionStartMs = durationMs - transitionMs
    return ((localTimeMs - transitionStartMs).toFloat() / transitionMs.toFloat()).coerceIn(0f, 1f)
  }

  fun shouldBuildAuraGlEffect(clip: VideoClip, stack: List<VideoEffectItem>): Boolean =
    stack.isNotEmpty() || clip.maskType != com.example.core.model.MaskType.NONE

  @androidx.annotation.OptIn(UnstableApi::class)
  fun buildMedia3EffectsForClip(
    clip: VideoClip,
    extraPreviewEffect: VideoEffectItem? = null
  ): List<Effect> {
    val effects = mutableListOf<Effect>()
    effects.addAll(FilterEngine.buildMedia3ColorEffects(clip.filterType, clip.resolvedColorGrading()))

    val stack = buildList {
      addAll(clip.effects.filter { it.enabled })
      if (extraPreviewEffect != null && extraPreviewEffect.enabled) add(extraPreviewEffect)
    }

    if (shouldBuildAuraGlEffect(clip, stack)) {
      // Dynamic time-driven MatrixTransformation for Motion, Camera & Keyframe scale/pan/rotation
      val hasMotion = stack.any {
        val def = EffectCatalog.resolveForItem(it)
        def.renderSpec.warpMode != EffectWarpMode.NONE || it.keyframes.isNotEmpty() || it.scale != 1f || it.rotation != 0f
      }
      if (hasMotion) {
        effects.add(
          MatrixTransformation { presentationTimeUs ->
            val timeMs = presentationTimeUs / 1000L
            val motion = computeCameraMotion(stack, timeMs, clip.effectiveDurationMs)
            android.graphics.Matrix().apply {
              postScale(motion.scaleX, motion.scaleY)
              postRotate(motion.rotationDeg)
              postTranslate(motion.offsetXNorm * 2f, motion.offsetYNorm * 2f)
            }
          }
        )
      }

      // GPU shader applies pixel-level transforms consistently in preview and export.
      effects.add(AuraGlEffect(clipEffects = stack, clipDurationMs = clip.effectiveDurationMs, maskType = clip.maskType, maskFeather = clip.maskFeather))

      // Canvas-based procedural overlays must also be part of the Transformer pipeline.
      // They were previously drawn only as a Compose preview layer, so many effects
      // disappeared from the rendered MP4 even though they looked active in preview.
      val exportOverlay = object : CanvasOverlay(true) {
        override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
          EffectCanvasRenderer.drawEffectsToNativeCanvas(
            canvas = canvas,
            w = canvas.width,
            h = canvas.height,
            clip = clip,
            localTimeMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
          )
        }
      }
      effects.add(OverlayEffect(listOf(exportOverlay)))
    }

    val transitionType = clip.transitionType
    if (transitionType != com.example.core.model.TransitionType.NONE &&
      transitionType != com.example.core.model.TransitionType.CROSSFADE &&
      transitionType != com.example.core.model.TransitionType.DISSOLVE
    ) {
      if (transitionType == com.example.core.model.TransitionType.ZOOM_IN ||
        transitionType == com.example.core.model.TransitionType.SLIDE_LEFT ||
        transitionType == com.example.core.model.TransitionType.GLITCH_CUT
      ) {
        effects.add(
          MatrixTransformation { presentationTimeUs ->
            val progress = transitionProgressAtTime(clip, presentationTimeUs / 1000L)
            android.graphics.Matrix().apply {
              when (transitionType) {
                com.example.core.model.TransitionType.ZOOM_IN -> {
                  val scale = 1f + 0.28f * progress
                  postScale(scale, scale)
                }
                com.example.core.model.TransitionType.SLIDE_LEFT -> postTranslate(-2f * progress, 0f)
                com.example.core.model.TransitionType.GLITCH_CUT -> {
                  val time = presentationTimeUs / 100000f
                  postTranslate(
                    sin(time * 17f) * 0.018f * progress,
                    cos(time * 23f) * 0.012f * progress
                  )
                }
                else -> Unit
              }
            }
          }
        )
      }
      if (transitionType == com.example.core.model.TransitionType.FLASH_WHITE ||
        transitionType == com.example.core.model.TransitionType.WIPE_RIGHT
      ) {
        val transitionOverlay = object : CanvasOverlay(true) {
          override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
            val progress = transitionProgressAtTime(clip, presentationTimeUs / 1000L)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            when (transitionType) {
              com.example.core.model.TransitionType.FLASH_WHITE -> {
                val pulse = sin(progress * PI).toFloat().coerceIn(0f, 1f)
                paint.color = android.graphics.Color.WHITE
                paint.alpha = (pulse * 235f).toInt()
                canvas.drawRect(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(), paint)
              }
              com.example.core.model.TransitionType.WIPE_RIGHT -> {
                val visibleWidth = canvas.width * (1f - progress)
                paint.color = android.graphics.Color.BLACK
                canvas.drawRect(visibleWidth, 0f, canvas.width.toFloat(), canvas.height.toFloat(), paint)
              }
              else -> Unit
            }
          }
        }
        effects.add(OverlayEffect(listOf(transitionOverlay)))
      }
    }

    return effects
  }

  private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
