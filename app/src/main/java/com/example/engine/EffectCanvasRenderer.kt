package com.example.engine

import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.core.effects.EffectBlendMode
import com.example.core.effects.EffectOverlayMode
import com.example.core.effects.EffectRenderSpec
import com.example.core.effects.EffectWarpMode
import com.example.core.model.VideoClip
import com.example.core.model.VideoEffectItem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object EffectCanvasRenderer {

  private val matrixCache = LruCache<String, ColorMatrix>(96)

  fun getOrComputeSpecMatrix(specKey: String, spec: EffectRenderSpec, weight: Float): ColorMatrix {
    val qWeight = ((weight * 20).toInt() / 20f)
    val key = "$specKey@$qWeight"
    return matrixCache.get(key) ?: EffectEngine.colorMatrixForSpec(spec, qWeight).also {
      matrixCache.put(key, it)
    }
  }

  fun particleFactorForQuality(previewQuality: String): Float = when {
    previewQuality.contains("Proxy", ignoreCase = true) || previewQuality.contains("480") -> 0.45f
    previewQuality.contains("Studio", ignoreCase = true) || previewQuality.contains("720") -> 0.75f
    else -> 1.0f
  }

  private fun parseComposeColor(hex: String, fallback: Color = Color(0xFF22D3EE)): Color {
    return try { Color(AndroidColor.parseColor(hex)) } catch (_: Exception) { fallback }
  }

  private fun parseAndroidColor(hex: String, fallback: Int = AndroidColor.CYAN): Int {
    return try { AndroidColor.parseColor(hex) } catch (_: Exception) { fallback }
  }

  private fun toComposeBlend(mode: EffectBlendMode): BlendMode = when (mode) {
    EffectBlendMode.NORMAL -> BlendMode.SrcOver
    EffectBlendMode.SCREEN -> BlendMode.Screen
    EffectBlendMode.ADD -> BlendMode.Plus
    EffectBlendMode.MULTIPLY -> BlendMode.Multiply
    EffectBlendMode.OVERLAY -> BlendMode.Overlay
    EffectBlendMode.SOFT_LIGHT -> BlendMode.Softlight
  }

  fun DrawScope.drawAuraEffects(
    effects: List<VideoEffectItem>,
    localTimeMs: Long,
    extraPreviewEffect: VideoEffectItem? = null,
    qualityFactor: Float = 1f,
    drawColorWashForSample: Boolean = true
  ) {
    val all = buildList {
      addAll(effects)
      if (extraPreviewEffect != null) add(extraPreviewEffect)
    }
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    for (item in all) {
      val r = EffectEngine.resolveEffectAtTime(item, localTimeMs)
      if (!r.isActiveAtTime) continue
      val alpha = (r.intensity * r.opacity).coerceIn(0f, 1.2f)
      if (alpha <= 0.01f) continue

      val spec = r.definition.renderSpec
      val primary = parseComposeColor(item.colorHex.ifBlank { spec.primaryColorHex })
      val secondary = parseComposeColor(spec.secondaryColorHex, primary)
      val blend = toComposeBlend(item.blendMode)
      val t = (localTimeMs / 1000f) * r.speed
      val center = Offset(w * r.posX.coerceIn(0.05f, 0.95f), h * r.posY.coerceIn(0.05f, 0.95f))
      val fxScale = r.scale.coerceIn(0.4f, 2.5f)
      val countScale = qualityFactor.coerceIn(0.35f, 1f)

      // Subtle atmospheric wash for color-heavy cinematic/artistic effects on procedural preview/thumbnails
      if (drawColorWashForSample && (spec.sepiaMix > 0.1f || spec.duotoneLowHex != null || spec.invertMix > 0.1f)) {
        val washColor = spec.duotoneHighHex?.let { parseComposeColor(it, primary) } ?: primary
        drawRect(
          color = washColor.copy(alpha = (0.18f * alpha).coerceIn(0f, 0.45f)),
          blendMode = if (spec.invertMix > 0.3f) BlendMode.Difference else blend
        )
      }

      // RGB Split / Chromatic Aberration visual bars on Canvas
      if (spec.rgbSplitPx > 0.5f) {
        val shift = (spec.rgbSplitPx * alpha * 0.45f).coerceIn(2f, 24f)
        drawRect(color = Color.Red.copy(alpha = (0.10f * alpha).coerceAtMost(0.28f)), topLeft = Offset(-shift, 0f), blendMode = BlendMode.Plus)
        drawRect(color = Color.Cyan.copy(alpha = (0.10f * alpha).coerceAtMost(0.28f)), topLeft = Offset(shift, 0f), blendMode = BlendMode.Plus)
      }

      // Warp / Edge indicators (Mirror, Kaleidoscope, Pixelate)
      when (spec.warpMode) {
        EffectWarpMode.MIRROR -> {
          drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, primary.copy(alpha = 0.14f * alpha), Color.Transparent)),
            topLeft = Offset(w * 0.495f, 0f),
            size = Size(w * 0.01f, h)
          )
        }
        EffectWarpMode.KALEIDOSCOPE -> {
          val spokes = 6
          for (s in 0 until spokes) {
            val ang = (s * 60f + t * 24f) * (PI / 180.0)
            drawLine(
              color = primary.copy(alpha = (0.22f * alpha).coerceAtMost(0.45f)),
              start = center,
              end = Offset(center.x + cos(ang).toFloat() * w * 0.7f, center.y + sin(ang).toFloat() * h * 0.7f),
              strokeWidth = 2f,
              blendMode = BlendMode.Screen
            )
          }
        }
        EffectWarpMode.WAVE, EffectWarpMode.RIPPLE, EffectWarpMode.LIQUID, EffectWarpMode.WAVY_GLASS, EffectWarpMode.HEAT_HAZE -> {
          val rings = (4 * countScale).toInt().coerceAtLeast(2)
          for (i in 1..rings) {
            val phase = ((t * 0.5f + i / rings.toFloat()) % 1f)
            drawCircle(
              color = primary.copy(alpha = ((1f - phase) * 0.25f * alpha).coerceIn(0f, 0.4f)),
              radius = w * 0.48f * phase * fxScale,
              center = center,
              style = Stroke(width = 3f)
            )
          }
        }
        else -> Unit
      }

      // Overlay Mode Procedural Composition
      rotate(degrees = r.rotation, pivot = center) {
        when (spec.overlayMode) {
          EffectOverlayMode.NONE -> Unit

          EffectOverlayMode.ANAMORPHIC, EffectOverlayMode.FILM_GATE -> {
            val barH = h * (0.11f * alpha.coerceIn(0.25f, 1.1f))
            drawRect(Color.Black, topLeft = Offset.Zero, size = Size(w, barH))
            drawRect(Color.Black, topLeft = Offset(0f, h - barH), size = Size(w, barH))
            if (spec.overlayMode == EffectOverlayMode.FILM_GATE) {
              drawRect(Color.White.copy(alpha = 0.18f), topLeft = Offset(w * 0.04f, barH), size = Size(w * 0.92f, h - barH * 2), style = Stroke(width = 2f))
            }
          }

          EffectOverlayMode.OLD_FRAME -> {
            val pad = w * 0.045f
            drawRoundRect(
              color = Color(0xFF0A0908),
              topLeft = Offset.Zero,
              size = Size(w, h),
              style = Stroke(width = pad * 2f)
            )
            drawRoundRect(
              color = primary.copy(alpha = 0.35f * alpha),
              topLeft = Offset(pad, pad),
              size = Size(w - pad * 2f, h - pad * 2f),
              cornerRadius = CornerRadius(14f, 14f),
              style = Stroke(width = 3f)
            )
          }

          EffectOverlayMode.VIGNETTE_SOFT, EffectOverlayMode.VIGNETTE_HEAVY, EffectOverlayMode.SILHOUETTE_MATTE -> {
            val factor = when (spec.overlayMode) {
              EffectOverlayMode.SILHOUETTE_MATTE -> 0.85f
              EffectOverlayMode.VIGNETTE_HEAVY -> 0.72f
              else -> 0.48f
            }
            drawRect(
              brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = (factor * alpha).coerceIn(0f, 0.95f))),
                center = center,
                radius = maxOf(w, h) * 0.68f * fxScale
              )
            )
          }

          EffectOverlayMode.SCANLINES, EffectOverlayMode.CRT_GRID -> {
            val step = if (countScale < 0.6f) 10f else 6f
            var y = 0f
            while (y < h) {
              drawLine(
                color = Color.Black.copy(alpha = (0.32f * alpha).coerceAtMost(0.65f)),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 2f
              )
              y += step
            }
            if (spec.overlayMode == EffectOverlayMode.CRT_GRID) {
              var x = 0f
              while (x < w) {
                drawLine(
                  color = primary.copy(alpha = 0.08f * alpha),
                  start = Offset(x, 0f),
                  end = Offset(x, h),
                  strokeWidth = 1f
                )
                x += 8f
              }
            }
          }

          EffectOverlayMode.VHS_TRACKING, EffectOverlayMode.DATAMOSH, EffectOverlayMode.RGB_SPLIT_BARS -> {
            val rng = Random(spec.seed + (t * 14f).toInt())
            val bandCount = (6 * countScale).toInt().coerceAtLeast(3)
            for (i in 0 until bandCount) {
              val by = rng.nextFloat() * h
              val bh = (4f + rng.nextFloat() * 14f) * fxScale
              val col = when {
                spec.overlayMode == EffectOverlayMode.RGB_SPLIT_BARS && i % 2 == 0 -> secondary
                else -> primary
              }
              drawRect(
                color = col.copy(alpha = (0.28f * alpha).coerceAtMost(0.6f)),
                topLeft = Offset(rng.nextFloat() * w * 0.15f, by),
                size = Size(w * (0.5f + rng.nextFloat() * 0.5f), bh),
                blendMode = BlendMode.Screen
              )
            }
          }

          EffectOverlayMode.PIXEL_SORT -> {
            val rng = Random(spec.seed + (t * 10f).toInt())
            val streaks = (18 * countScale).toInt().coerceAtLeast(8)
            for (i in 0 until streaks) {
              val sx = rng.nextFloat() * w
              val sy = rng.nextFloat() * h * 0.5f
              val len = h * (0.2f + rng.nextFloat() * 0.5f) * alpha
              drawLine(
                color = (if (i % 2 == 0) primary else secondary).copy(alpha = (0.35f * alpha).coerceAtMost(0.7f)),
                start = Offset(sx, sy),
                end = Offset(sx, sy + len),
                strokeWidth = 3f + rng.nextFloat() * 4f,
                blendMode = BlendMode.Plus
              )
            }
          }

          EffectOverlayMode.DIGITAL_NOISE, EffectOverlayMode.FILM_GRAIN, EffectOverlayMode.PAPER_GRAIN -> {
            val rng = Random(spec.seed + (t * 24f).toInt())
            val dots = (90 * countScale).toInt().coerceAtLeast(30)
            for (i in 0 until dots) {
              val gx = rng.nextFloat() * w
              val gy = rng.nextFloat() * h
              val bright = rng.nextBoolean()
              val c = if (spec.overlayMode == EffectOverlayMode.DIGITAL_NOISE && i % 4 == 0) primary
              else if (bright) Color.White else Color.Black
              drawCircle(
                color = c.copy(alpha = (0.22f * alpha).coerceAtMost(0.5f)),
                radius = (1.1f + rng.nextFloat() * 1.4f) * fxScale,
                center = Offset(gx, gy)
              )
            }
          }

          EffectOverlayMode.DUST_SCRATCHES -> {
            val rng = Random(spec.seed + (t * 12f).toInt())
            val scratches = (8 * countScale).toInt().coerceAtLeast(4)
            for (i in 0 until scratches) {
              val sx = rng.nextFloat() * w
              drawLine(
                color = Color.White.copy(alpha = (0.25f * alpha).coerceAtMost(0.55f)),
                start = Offset(sx, rng.nextFloat() * h * 0.3f),
                end = Offset(sx + (rng.nextFloat() - 0.5f) * 8f, h * (0.5f + rng.nextFloat() * 0.5f)),
                strokeWidth = 1.2f
              )
            }
            val specks = (24 * countScale).toInt().coerceAtLeast(10)
            for (i in 0 until specks) {
              drawCircle(
                color = Color(0xFFE7D7C1).copy(alpha = (0.3f * alpha).coerceAtMost(0.6f)),
                radius = 1.5f + rng.nextFloat() * 2f,
                center = Offset(rng.nextFloat() * w, rng.nextFloat() * h)
              )
            }
          }

          EffectOverlayMode.FILM_BURN, EffectOverlayMode.LIGHT_LEAK -> {
            val driftX = sin(t * 1.6f) * w * 0.14f
            val leakCenter = Offset(center.x - w * 0.25f + driftX, center.y - h * 0.18f)
            drawRect(
              brush = Brush.radialGradient(
                colors = listOf(
                  primary.copy(alpha = (0.58f * alpha).coerceAtMost(0.85f)),
                  secondary.copy(alpha = (0.28f * alpha).coerceAtMost(0.5f)),
                  Color.Transparent
                ),
                center = leakCenter,
                radius = maxOf(w, h) * 0.72f * fxScale
              ),
              blendMode = BlendMode.Screen
            )
          }

          EffectOverlayMode.SUN_RAYS, EffectOverlayMode.PRISM_BEAM -> {
            val rays = if (spec.overlayMode == EffectOverlayMode.PRISM_BEAM) 7 else 5
            for (i in 0 until rays) {
              val rayAng = (-0.5f + i / rays.toFloat()) * 1.1f + sin(t * 0.8f) * 0.15f
              val endX = center.x + cos(rayAng) * w * 1.2f
              val endY = center.y + sin(rayAng) * h * 1.2f
              val rayColor = if (spec.overlayMode == EffectOverlayMode.PRISM_BEAM && i % 2 == 1) secondary else primary
              drawLine(
                brush = Brush.linearGradient(
                  listOf(rayColor.copy(alpha = (0.4f * alpha).coerceAtMost(0.75f)), Color.Transparent),
                  start = Offset(w * 0.1f, 0f),
                  end = Offset(endX, endY)
                ),
                start = Offset(w * 0.1f, 0f),
                end = Offset(endX, endY),
                strokeWidth = (22f + i * 6f) * fxScale,
                blendMode = BlendMode.Screen
              )
            }
          }

          EffectOverlayMode.LENS_FLARE, EffectOverlayMode.HALO_BLOOM, EffectOverlayMode.SPOTLIGHT -> {
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(
                  Color.White.copy(alpha = (0.42f * alpha).coerceAtMost(0.75f)),
                  primary.copy(alpha = (0.28f * alpha).coerceAtMost(0.55f)),
                  Color.Transparent
                ),
                center = center,
                radius = w * 0.45f * fxScale
              ),
              radius = w * 0.45f * fxScale,
              center = center,
              blendMode = BlendMode.Screen
            )
            if (spec.overlayMode == EffectOverlayMode.LENS_FLARE) {
              for (ring in 1..3) {
                val frac = 0.25f * ring
                val p = Offset(w * (0.2f + frac * 0.7f), h * (0.25f + frac * 0.55f))
                drawCircle(
                  color = secondary.copy(alpha = (0.22f * alpha).coerceAtMost(0.5f)),
                  radius = (18f / ring + 10f) * fxScale,
                  center = p,
                  blendMode = BlendMode.Plus
                )
              }
            }
          }

          EffectOverlayMode.NEON_EDGE, EffectOverlayMode.EMBOSS_RELIEF -> {
            drawRoundRect(
              brush = Brush.linearGradient(listOf(primary, secondary, primary)),
              topLeft = Offset(6f, 6f),
              size = Size(w - 12f, h - 12f),
              cornerRadius = CornerRadius(18f, 18f),
              style = Stroke(width = 4f * fxScale),
              alpha = (0.65f * alpha).coerceAtMost(0.9f)
            )
          }

          EffectOverlayMode.CANVAS_WEAVE -> {
            val step = 12f
            var y = 0f
            while (y < h) {
              drawLine(color = primary.copy(alpha = 0.12f * alpha), start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
              y += step
            }
            var x = 0f
            while (x < w) {
              drawLine(color = secondary.copy(alpha = 0.10f * alpha), start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 1f)
              x += step
            }
          }

          EffectOverlayMode.HALFTONE_DOTS, EffectOverlayMode.MOSAIC_TILES -> {
            val step = (if (countScale < 0.6f) 24f else 18f) * fxScale.coerceIn(0.7f, 1.8f)
            var y = step * 0.5f
            while (y < h) {
              var x = step * 0.5f
              while (x < w) {
                if (spec.overlayMode == EffectOverlayMode.HALFTONE_DOTS) {
                  drawCircle(color = primary.copy(alpha = (0.22f * alpha).coerceAtMost(0.45f)), radius = step * 0.24f, center = Offset(x, y))
                } else {
                  drawRect(color = primary.copy(alpha = (0.14f * alpha).coerceAtMost(0.35f)), topLeft = Offset(x - step * 0.4f, y - step * 0.4f), size = Size(step * 0.8f, step * 0.8f), style = Stroke(width = 1.5f))
                }
                x += step
              }
              y += step
            }
          }

          EffectOverlayMode.WATERCOLOR_BLEED, EffectOverlayMode.OIL_STROKES -> {
            val rng = Random(spec.seed)
            val blobs = (8 * countScale).toInt().coerceAtLeast(4)
            for (i in 0 until blobs) {
              val bx = rng.nextFloat() * w
              val by = rng.nextFloat() * h
              drawCircle(
                brush = Brush.radialGradient(
                  listOf((if (i % 2 == 0) primary else secondary).copy(alpha = (0.28f * alpha).coerceAtMost(0.5f)), Color.Transparent),
                  center = Offset(bx, by),
                  radius = w * 0.28f * fxScale
                ),
                radius = w * 0.28f * fxScale,
                center = Offset(bx, by),
                blendMode = blend
              )
            }
          }

          EffectOverlayMode.CHARCOAL_SKETCH -> {
            val rng = Random(spec.seed)
            val strokes = (22 * countScale).toInt().coerceAtLeast(10)
            for (i in 0 until strokes) {
              val sx = rng.nextFloat() * w
              val sy = rng.nextFloat() * h
              drawLine(
                color = Color(0xFF1F2937).copy(alpha = (0.35f * alpha).coerceAtMost(0.6f)),
                start = Offset(sx, sy),
                end = Offset(sx + 32f * fxScale, sy - 24f * fxScale),
                strokeWidth = 2f
              )
            }
          }

          EffectOverlayMode.RAIN_STREAKS -> {
            val rng = Random(spec.seed)
            val drops = (36 * countScale).toInt().coerceAtLeast(16)
            for (i in 0 until drops) {
              val rx = (rng.nextFloat() * w + t * 40f * i * 0.02f) % w
              val ry = (rng.nextFloat() * h + t * (280f + (i % 5) * 45f)) % h
              drawLine(
                color = primary.copy(alpha = (0.45f * alpha).coerceAtMost(0.8f)),
                start = Offset(rx, ry),
                end = Offset(rx - 6f * fxScale, ry + 26f * fxScale),
                strokeWidth = 1.8f,
                blendMode = BlendMode.Screen
              )
            }
          }

          EffectOverlayMode.SNOW_FLURRIES -> {
            val rng = Random(spec.seed)
            val flakes = (32 * countScale).toInt().coerceAtLeast(14)
            for (i in 0 until flakes) {
              val sx = (rng.nextFloat() * w + sin(t * 2f + i) * 20f + w) % w
              val sy = (rng.nextFloat() * h + t * (65f + (i % 4) * 22f)) % h
              drawCircle(
                color = Color.White.copy(alpha = (0.55f * alpha).coerceAtMost(0.88f)),
                radius = (2.2f + (i % 4) * 1.1f) * fxScale,
                center = Offset(sx, sy)
              )
            }
          }

          EffectOverlayMode.CONFETTI_BURST -> {
            val palette = listOf(Color(0xFF22D3EE), Color(0xFFF59E0B), Color(0xFFF43F5E), Color(0xFF10B981), Color(0xFF38BDF8))
            val rng = Random(spec.seed)
            val pieces = (32 * countScale).toInt().coerceAtLeast(14)
            for (i in 0 until pieces) {
              val cx = (rng.nextFloat() * w + sin(t * 3f + i) * 18f + w) % w
              val cy = (rng.nextFloat() * h + t * (95f + (i % 5) * 20f)) % h
              drawRect(
                color = palette[i % palette.size].copy(alpha = (0.72f * alpha).coerceAtMost(0.95f)),
                topLeft = Offset(cx, cy),
                size = Size(7f * fxScale, 4f * fxScale)
              )
            }
          }

          EffectOverlayMode.SPARKLES, EffectOverlayMode.STARFIELD -> {
            val rng = Random(spec.seed)
            val stars = (26 * countScale).toInt().coerceAtLeast(12)
            for (i in 0 until stars) {
              val sx = rng.nextFloat() * w
              val sy = rng.nextFloat() * h
              val twinkle = 0.4f + 0.6f * abs(sin(t * 3.5f + i))
              val arm = (5f + (i % 4) * 2.5f) * fxScale * twinkle
              val col = if (i % 2 == 0) primary else Color.White
              drawLine(color = col.copy(alpha = alpha * twinkle), start = Offset(sx - arm, sy), end = Offset(sx + arm, sy), strokeWidth = 2f, blendMode = BlendMode.Plus)
              drawLine(color = col.copy(alpha = alpha * twinkle), start = Offset(sx, sy - arm), end = Offset(sx, sy + arm), strokeWidth = 2f, blendMode = BlendMode.Plus)
            }
          }

          EffectOverlayMode.HEARTS -> {
            val rng = Random(spec.seed)
            val hearts = (14 * countScale).toInt().coerceAtLeast(6)
            for (i in 0 until hearts) {
              val hx = (rng.nextFloat() * w + sin(t * 1.8f + i) * 16f + w) % w
              val hy = h - ((rng.nextFloat() * h + t * 75f) % h)
              val hs = (7f + (i % 3) * 3f) * fxScale
              val path = ComposePath().apply {
                moveTo(hx, hy + hs * 0.4f)
                cubicTo(hx - hs, hy - hs * 0.4f, hx - hs * 0.5f, hy - hs * 1.1f, hx, hy - hs * 0.35f)
                cubicTo(hx + hs * 0.5f, hy - hs * 1.1f, hx + hs, hy - hs * 0.4f, hx, hy + hs * 0.4f)
                close()
              }
              drawPath(path = path, color = primary.copy(alpha = (0.65f * alpha).coerceAtMost(0.9f)))
            }
          }

          EffectOverlayMode.FIREWORKS -> {
            val bursts = 2
            for (b in 0 until bursts) {
              val bx = w * (0.3f + b * 0.4f)
              val by = h * (0.35f + (b % 2) * 0.2f)
              val expand = ((t * 0.8f + b * 0.5f) % 1f)
              val spokes = 12
              for (s in 0 until spokes) {
                val a = (s / spokes.toFloat()) * 2f * PI.toFloat()
                val rad = w * 0.25f * expand * fxScale
                drawLine(
                  color = (if (s % 2 == 0) primary else secondary).copy(alpha = (1f - expand) * alpha),
                  start = Offset(bx + cos(a) * rad * 0.35f, by + sin(a) * rad * 0.35f),
                  end = Offset(bx + cos(a) * rad, by + sin(a) * rad),
                  strokeWidth = 2.5f,
                  blendMode = BlendMode.Plus
                )
              }
            }
          }

          EffectOverlayMode.BUBBLES -> {
            val rng = Random(spec.seed)
            val bubbles = (16 * countScale).toInt().coerceAtLeast(8)
            for (i in 0 until bubbles) {
              val bx = (rng.nextFloat() * w + sin(t * 2f + i) * 14f + w) % w
              val by = h - ((rng.nextFloat() * h + t * (55f + (i % 4) * 18f)) % h)
              val rad = (7f + (i % 4) * 4.5f) * fxScale
              drawCircle(color = primary.copy(alpha = (0.45f * alpha).coerceAtMost(0.75f)), radius = rad, center = Offset(bx, by), style = Stroke(width = 2f))
              drawCircle(color = Color.White.copy(alpha = (0.4f * alpha).coerceAtMost(0.7f)), radius = rad * 0.22f, center = Offset(bx - rad * 0.3f, by - rad * 0.3f))
            }
          }

          EffectOverlayMode.DISCO_LIGHTS -> {
            val palette = listOf(primary, secondary, Color(0xFF22D3EE), Color(0xFFF59E0B))
            val idx = ((t * 5f).toInt()) % palette.size
            val col = palette[idx]
            drawCircle(
              brush = Brush.radialGradient(
                listOf(col.copy(alpha = (0.45f * alpha).coerceAtMost(0.75f)), Color.Transparent),
                center = Offset(w * (0.25f + 0.5f * ((idx % 2))), h * 0.35f),
                radius = maxOf(w, h) * 0.6f * fxScale
              ),
              radius = maxOf(w, h) * 0.6f * fxScale,
              center = Offset(w * (0.25f + 0.5f * ((idx % 2))), h * 0.35f),
              blendMode = BlendMode.Screen
            )
          }

          EffectOverlayMode.HOLOGRAPHIC_WAVE, EffectOverlayMode.RAINBOW_SWEEP, EffectOverlayMode.AURORA_RIBBON -> {
            val shift = (sin(t * 1.8f) * 0.5f + 0.5f)
            drawRect(
              brush = Brush.linearGradient(
                colors = listOf(
                  primary.copy(alpha = (0.34f * alpha).coerceAtMost(0.65f)),
                  secondary.copy(alpha = (0.26f * alpha).coerceAtMost(0.55f)),
                  Color(0xFF38BDF8).copy(alpha = (0.24f * alpha).coerceAtMost(0.5f))
                ),
                start = Offset(w * shift, 0f),
                end = Offset(w * (1f - shift), h)
              ),
              blendMode = BlendMode.Screen
            )
          }
        }
      }
    }
  }

  /**
   * Renders active effects + aggregated color matrix onto a native Android Canvas
   * for MediaCodec H.264 sample timeline exports.
   */
  fun drawEffectsToNativeCanvas(
    canvas: android.graphics.Canvas,
    w: Int,
    h: Int,
    clip: VideoClip,
    localTimeMs: Long
  ) {
    if (w <= 0 || h <= 0) return
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val wf = w.toFloat()
    val hf = h.toFloat()

    // Apply subtle color wash matching aggregated effect colorMatrix tint
    for (item in clip.effects) {
      val r = EffectEngine.resolveEffectAtTime(item, localTimeMs)
      if (!r.isActiveAtTime) continue
      val alpha = (r.intensity * r.opacity).coerceIn(0f, 1f)
      if (alpha <= 0.01f) continue

      val spec = r.definition.renderSpec
      val pCol = parseAndroidColor(item.colorHex.ifBlank { spec.primaryColorHex })
      val sCol = parseAndroidColor(spec.secondaryColorHex, pCol)
      val t = (localTimeMs / 1000f) * r.speed

      // Color tint overlay for LUT-like/artistic effects
      if (spec.sepiaMix > 0.1f || spec.duotoneHighHex != null) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        val tintCol = spec.duotoneHighHex?.let { parseAndroidColor(it, pCol) } ?: pCol
        paint.color = tintCol
        paint.alpha = (alpha * 55).toInt().coerceIn(0, 120)
        canvas.drawRect(0f, 0f, wf, hf, paint)
      }

      when (spec.overlayMode) {
        EffectOverlayMode.ANAMORPHIC, EffectOverlayMode.FILM_GATE -> {
          paint.shader = null
          paint.style = Paint.Style.FILL
          paint.color = AndroidColor.BLACK
          paint.alpha = 255
          val barH = hf * 0.11f * alpha.coerceIn(0.25f, 1f)
          canvas.drawRect(0f, 0f, wf, barH, paint)
          canvas.drawRect(0f, hf - barH, wf, hf, paint)
        }
        EffectOverlayMode.OLD_FRAME -> {
          paint.shader = null
          paint.style = Paint.Style.STROKE
          paint.strokeWidth = wf * 0.05f
          paint.color = AndroidColor.rgb(12, 10, 9)
          paint.alpha = 240
          canvas.drawRect(0f, 0f, wf, hf, paint)
        }
        EffectOverlayMode.VIGNETTE_SOFT, EffectOverlayMode.VIGNETTE_HEAVY, EffectOverlayMode.SILHOUETTE_MATTE -> {
          paint.style = Paint.Style.FILL
          val darkAlpha = (alpha * 195).toInt().coerceIn(40, 230)
          paint.shader = RadialGradient(
            wf * 0.5f, hf * 0.5f, maxOf(wf, hf) * 0.65f,
            intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.argb(darkAlpha, 0, 0, 0)),
            null, Shader.TileMode.CLAMP
          )
          canvas.drawRect(0f, 0f, wf, hf, paint)
        }
        EffectOverlayMode.SCANLINES, EffectOverlayMode.CRT_GRID -> {
          paint.shader = null
          paint.color = AndroidColor.argb((alpha * 90).toInt().coerceIn(20, 160), 0, 0, 0)
          paint.strokeWidth = 2f
          var y = 0f
          while (y < hf) {
            canvas.drawLine(0f, y, wf, y, paint)
            y += 7f
          }
        }
        EffectOverlayMode.LIGHT_LEAK, EffectOverlayMode.FILM_BURN, EffectOverlayMode.HALO_BLOOM, EffectOverlayMode.LENS_FLARE, EffectOverlayMode.SPOTLIGHT -> {
          paint.style = Paint.Style.FILL
          paint.shader = RadialGradient(
            wf * (0.3f + 0.1f * sin(t)), hf * 0.35f, maxOf(wf, hf) * 0.6f,
            intArrayOf(
              AndroidColor.argb((alpha * 130).toInt().coerceIn(20, 190), AndroidColor.red(pCol), AndroidColor.green(pCol), AndroidColor.blue(pCol)),
              AndroidColor.TRANSPARENT
            ),
            null, Shader.TileMode.CLAMP
          )
          canvas.drawRect(0f, 0f, wf, hf, paint)
        }
        EffectOverlayMode.RAINBOW_SWEEP, EffectOverlayMode.HOLOGRAPHIC_WAVE, EffectOverlayMode.AURORA_RIBBON, EffectOverlayMode.DISCO_LIGHTS -> {
          paint.style = Paint.Style.FILL
          paint.shader = LinearGradient(
            0f, 0f, wf, hf,
            AndroidColor.argb((alpha * 85).toInt(), AndroidColor.red(pCol), AndroidColor.green(pCol), AndroidColor.blue(pCol)),
            AndroidColor.argb((alpha * 70).toInt(), AndroidColor.red(sCol), AndroidColor.green(sCol), AndroidColor.blue(sCol)),
            Shader.TileMode.MIRROR
          )
          canvas.drawRect(0f, 0f, wf, hf, paint)
        }
        EffectOverlayMode.RAIN_STREAKS, EffectOverlayMode.SNOW_FLURRIES, EffectOverlayMode.CONFETTI_BURST, EffectOverlayMode.SPARKLES, EffectOverlayMode.STARFIELD, EffectOverlayMode.BUBBLES -> {
          paint.shader = null
          paint.color = AndroidColor.argb((alpha * 170).toInt().coerceIn(40, 220), AndroidColor.red(pCol), AndroidColor.green(pCol), AndroidColor.blue(pCol))
          val rng = Random(spec.seed)
          for (i in 0 until 24) {
            val px = (rng.nextFloat() * wf + t * 35f) % wf
            val py = (rng.nextFloat() * hf + t * 90f) % hf
            if (spec.overlayMode == EffectOverlayMode.RAIN_STREAKS) {
              paint.strokeWidth = 2f
              canvas.drawLine(px, py, px - 5f, py + 24f, paint)
            } else {
              paint.style = Paint.Style.FILL
              canvas.drawCircle(px, py, 3f + (i % 3), paint)
            }
          }
        }
        EffectOverlayMode.VHS_TRACKING, EffectOverlayMode.DATAMOSH, EffectOverlayMode.RGB_SPLIT_BARS -> {
          paint.shader = null
          paint.style = Paint.Style.FILL
          val rng = Random(spec.seed + (t * 14f).toInt())
          repeat(8) { i ->
            val y = rng.nextFloat() * hf
            val bandH = 3f + rng.nextFloat() * 18f
            paint.color = if (i % 2 == 0) pCol else sCol
            paint.alpha = (alpha * 115).toInt().coerceIn(20, 150)
            val left = rng.nextFloat() * wf * 0.22f
            canvas.drawRect(left, y, minOf(wf, left + wf * (0.45f + rng.nextFloat() * 0.55f)), y + bandH, paint)
          }
        }
        EffectOverlayMode.PIXEL_SORT -> {
          paint.shader = null
          paint.style = Paint.Style.STROKE
          val rng = Random(spec.seed + (t * 10f).toInt())
          paint.strokeWidth = 3f
          repeat(24) { i ->
            paint.color = if (i % 2 == 0) pCol else sCol
            paint.alpha = (alpha * 125).toInt().coerceIn(20, 160)
            val x = rng.nextFloat() * wf
            val y = rng.nextFloat() * hf
            canvas.drawLine(x, y, x, minOf(hf, y + hf * (0.08f + rng.nextFloat() * 0.35f)), paint)
          }
        }
        EffectOverlayMode.DIGITAL_NOISE, EffectOverlayMode.FILM_GRAIN, EffectOverlayMode.PAPER_GRAIN -> {
          paint.shader = null
          paint.style = Paint.Style.FILL
          val rng = Random(spec.seed + (t * 24f).toInt())
          repeat(180) { i ->
            paint.color = if (i % 5 == 0) pCol else if (rng.nextBoolean()) AndroidColor.WHITE else AndroidColor.BLACK
            paint.alpha = (alpha * 65).toInt().coerceIn(8, 90)
            val x = rng.nextFloat() * wf
            val y = rng.nextFloat() * hf
            canvas.drawCircle(x, y, 1f + rng.nextFloat() * 2.2f, paint)
          }
        }
        EffectOverlayMode.DUST_SCRATCHES -> {
          paint.shader = null
          paint.style = Paint.Style.STROKE
          paint.color = AndroidColor.WHITE
          paint.alpha = (alpha * 115).toInt().coerceIn(20, 150)
          val rng = Random(spec.seed + (t * 12f).toInt())
          paint.strokeWidth = 1.5f
          repeat(14) {
            val x = rng.nextFloat() * wf
            val y = rng.nextFloat() * hf * 0.25f
            canvas.drawLine(x, y, x + (rng.nextFloat() - 0.5f) * 12f, hf, paint)
          }
        }
        EffectOverlayMode.SUN_RAYS, EffectOverlayMode.PRISM_BEAM -> {
          paint.style = Paint.Style.STROKE
          paint.strokeWidth = if (spec.overlayMode == EffectOverlayMode.PRISM_BEAM) 8f else 5f
          paint.shader = LinearGradient(
            0f, 0f, wf, hf,
            AndroidColor.argb((alpha * 150).toInt().coerceIn(20, 180), AndroidColor.red(pCol), AndroidColor.green(pCol), AndroidColor.blue(pCol)),
            AndroidColor.TRANSPARENT,
            Shader.TileMode.CLAMP
          )
          repeat(if (spec.overlayMode == EffectOverlayMode.PRISM_BEAM) 7 else 5) { i ->
            val x = wf * (0.12f + i * 0.13f)
            canvas.drawLine(x, 0f, x + wf * 0.18f, hf, paint)
          }
        }
        EffectOverlayMode.NEON_EDGE, EffectOverlayMode.EMBOSS_RELIEF -> {
          paint.shader = LinearGradient(0f, 0f, wf, hf, pCol, sCol, Shader.TileMode.MIRROR)
          paint.style = Paint.Style.STROKE
          paint.strokeWidth = if (spec.overlayMode == EffectOverlayMode.NEON_EDGE) 5f else 3f
          paint.alpha = (alpha * 210).toInt().coerceIn(30, 220)
          canvas.drawRoundRect(RectF(8f, 8f, wf - 8f, hf - 8f), 18f, 18f, paint)
          if (spec.overlayMode == EffectOverlayMode.EMBOSS_RELIEF) {
            paint.shader = null
            paint.color = AndroidColor.WHITE
            paint.alpha = (alpha * 75).toInt().coerceIn(10, 100)
            for (i in 0..8) {
              val y = hf * i / 8f
              canvas.drawLine(0f, y, wf, y + 10f, paint)
            }
          }
        }
        EffectOverlayMode.HALFTONE_DOTS, EffectOverlayMode.MOSAIC_TILES -> {
          paint.shader = null
          paint.style = if (spec.overlayMode == EffectOverlayMode.HALFTONE_DOTS) Paint.Style.FILL else Paint.Style.STROKE
          paint.color = pCol
          paint.alpha = (alpha * 95).toInt().coerceIn(15, 120)
          paint.strokeWidth = 1.5f
          val step = 22f
          var y = step / 2f
          while (y < hf) {
            var x = step / 2f
            while (x < wf) {
              if (spec.overlayMode == EffectOverlayMode.HALFTONE_DOTS) {
                canvas.drawCircle(x, y, step * 0.22f, paint)
              } else {
                canvas.drawRect(x - step * 0.4f, y - step * 0.4f, x + step * 0.4f, y + step * 0.4f, paint)
              }
              x += step
            }
            y += step
          }
        }
        EffectOverlayMode.WATERCOLOR_BLEED, EffectOverlayMode.OIL_STROKES, EffectOverlayMode.CHARCOAL_SKETCH -> {
          paint.shader = null
          paint.style = if (spec.overlayMode == EffectOverlayMode.CHARCOAL_SKETCH) Paint.Style.STROKE else Paint.Style.FILL
          val rng = Random(spec.seed)
          repeat(22) { i ->
            paint.color = if (i % 2 == 0) pCol else sCol
            paint.alpha = (alpha * 75).toInt().coerceIn(10, 100)
            val x = rng.nextFloat() * wf
            val y = rng.nextFloat() * hf
            val radius = 8f + rng.nextFloat() * 28f
            if (spec.overlayMode == EffectOverlayMode.CHARCOAL_SKETCH) {
              paint.strokeWidth = 2f
              canvas.drawLine(x, y, x + radius * 2f, y + radius, paint)
            } else {
              canvas.drawCircle(x, y, radius, paint)
            }
          }
        }
        EffectOverlayMode.SILHOUETTE_MATTE -> {
          paint.style = Paint.Style.FILL
          paint.shader = RadialGradient(
            wf * 0.5f, hf * 0.5f, maxOf(wf, hf) * 0.68f,
            intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.argb((alpha * 220).toInt().coerceIn(30, 230), 0, 0, 0)),
            null, Shader.TileMode.CLAMP
          )
          canvas.drawRect(0f, 0f, wf, hf, paint)
        }
        EffectOverlayMode.HEARTS -> {
          paint.shader = null
          paint.style = Paint.Style.FILL
          paint.textSize = maxOf(18f, wf * 0.035f)
          paint.color = pCol
          paint.alpha = (alpha * 185).toInt().coerceIn(20, 210)
          val rng = Random(spec.seed)
          repeat(12) {
            val x = rng.nextFloat() * wf
            val y = (rng.nextFloat() * hf + t * 70f) % hf
            canvas.drawText("♥", x, y, paint)
          }
        }
        EffectOverlayMode.FIREWORKS -> {
          paint.shader = null
          paint.style = Paint.Style.STROKE
          paint.strokeWidth = 3f
          repeat(2) { burst ->
            val cx = wf * (0.3f + burst * 0.4f)
            val cy = hf * (0.35f + burst * 0.2f)
            val radius = wf * (0.08f + ((t * 0.45f + burst * 0.4f) % 0.35f))
            paint.color = if (burst == 0) pCol else sCol
            paint.alpha = (alpha * 170).toInt().coerceIn(10, 190)
            repeat(12) { ray ->
              val angle = ray * (2f * PI.toFloat() / 12f)
              canvas.drawLine(
                cx + cos(angle) * radius * 0.25f,
                cy + sin(angle) * radius * 0.25f,
                cx + cos(angle) * radius,
                cy + sin(angle) * radius,
                paint
              )
            }
          }
        }
        EffectOverlayMode.CANVAS_WEAVE -> {
          paint.shader = null
          paint.style = Paint.Style.STROKE
          paint.strokeWidth = 1f
          paint.color = pCol
          paint.alpha = (alpha * 70).toInt().coerceIn(10, 90)
          var y = 0f
          while (y < hf) {
            canvas.drawLine(0f, y, wf, y, paint)
            y += 12f
          }
          var x = 0f
          while (x < wf) {
            canvas.drawLine(x, 0f, x, hf, paint)
            x += 12f
          }
        }
        else -> {
          if (spec.overlayMode != EffectOverlayMode.NONE) {
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 4f
            paint.color = AndroidColor.argb((alpha * 90).toInt().coerceIn(20, 140), AndroidColor.red(pCol), AndroidColor.green(pCol), AndroidColor.blue(pCol))
            canvas.drawRoundRect(RectF(8f, 8f, wf - 8f, hf - 8f), 16f, 16f, paint)
          }
        }
      }
      paint.shader = null
      paint.style = Paint.Style.FILL
    }
  }
}
