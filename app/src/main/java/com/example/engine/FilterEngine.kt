package com.example.engine

import androidx.compose.ui.graphics.ColorMatrix
import androidx.media3.common.Effect
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbMatrix
import com.example.core.model.ColorGrading
import com.example.core.model.FilterType
import kotlin.math.cos
import kotlin.math.sin

object FilterEngine {

  fun calculateColorMatrix(
    filterType: FilterType,
    grading: ColorGrading
  ): ColorMatrix {
    val presetArray = presetMatrixArray(filterType)
    val baseCm = ColorMatrix(presetArray)

    // Saturation + Vibrance combined
    val satCm = ColorMatrix()
    val effectiveSat = (grading.saturation + grading.vibrance * 0.45f).coerceIn(0f, 2.2f)
    satCm.setToSaturation(effectiveSat)

    // Hue rotation
    val hueCm = hueRotationMatrix(grading.hue)

    // Exposure, Brightness, Contrast, Whites/Blacks, Highlights/Shadows, Temp/Tint, Lift/Gamma/Gain
    val c = (grading.contrast + (grading.whites - grading.blacks) * 0.25f).coerceIn(0.4f, 2.2f)
    val expShift = grading.exposure * 70f
    val brightShift = grading.brightness * 120f
    val shadowLift = (grading.shadows + grading.liftOffset) * 35f
    val highLift = (grading.highlights + grading.gainOffset) * 30f
    val midGamma = grading.gammaOffset * 25f
    val baseOffset = expShift + brightShift + shadowLift + highLift + midGamma + ((grading.curveMidtones - 0.5f) * 60f)

    val tempShift = grading.temperature * 38f
    val tintShift = grading.tint * 28f

    val rShift = baseOffset + tempShift
    val gShift = baseOffset + (tempShift * 0.15f) - tintShift
    val bShift = baseOffset - tempShift

    val adjCm = ColorMatrix(
      floatArrayOf(
        c, 0f, 0f, 0f, rShift,
        0f, c, 0f, 0f, gShift,
        0f, 0f, c, 0f, bShift,
        0f, 0f, 0f, 1f, 0f
      )
    )

    val result = ColorMatrix()
    result.timesAssign(adjCm)
    result.timesAssign(hueCm)
    result.timesAssign(satCm)
    result.timesAssign(baseCm)
    return result
  }

  // Backwards-compatible overload used by existing callers and tests
  fun calculateColorMatrix(
    filterType: FilterType,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    temperature: Float
  ): ColorMatrix {
    return calculateColorMatrix(
      filterType = filterType,
      grading = ColorGrading(
        brightness = brightness,
        contrast = contrast,
        saturation = saturation,
        temperature = temperature
      )
    )
  }

  /**
   * Builds real Media3 GL shader Effect instances matching the ColorGrading & FilterType.
   */
  fun buildMedia3ColorEffects(filterType: FilterType, grading: ColorGrading): List<Effect> {
    val effects = mutableListOf<Effect>()
    val cm = calculateColorMatrix(filterType, grading)
    val v = cm.values
    // Convert 5x4 ColorMatrix (row-major, translation 0..255) to 4x4 column-major GL matrix
    val glMatrix = floatArrayOf(
      v[0], v[5], v[10], 0f,
      v[1], v[6], v[11], 0f,
      v[2], v[7], v[12], 0f,
      v[4] / 255f, v[9] / 255f, v[14] / 255f, 1f
    )
    effects.add(RgbMatrix { _, _ -> glMatrix })

    if (grading.contrast != 1f) {
      effects.add(Contrast((grading.contrast - 1f).coerceIn(-0.9f, 0.9f)))
    }
    if (grading.hue != 0f || grading.saturation != 1f) {
      effects.add(
        HslAdjustment.Builder()
          .adjustHue(grading.hue.coerceIn(-180f, 180f))
          .adjustSaturation(((grading.saturation - 1f) * 100f).coerceIn(-100f, 100f))
          .build()
      )
    }
    return effects
  }

  private fun presetMatrixArray(filterType: FilterType): FloatArray = when (filterType) {
    FilterType.ORIGINAL -> floatArrayOf(
      1f, 0f, 0f, 0f, 0f,
      0f, 1f, 0f, 0f, 0f,
      0f, 0f, 1f, 0f, 0f,
      0f, 0f, 0f, 1f, 0f
    )
    FilterType.CINEMATIC_TEAL -> floatArrayOf(
      1.15f, 0f, 0f, 0f, 14f,
      0f, 1.05f, 0f, 0f, 4f,
      0f, 0f, 1.24f, 0f, 22f,
      0f, 0f, 0f, 1f, 0f
    )
    FilterType.NOIR -> floatArrayOf(
      0.33f, 0.33f, 0.33f, 0f, -8f,
      0.33f, 0.33f, 0.33f, 0f, -8f,
      0.33f, 0.33f, 0.33f, 0f, -8f,
      0f, 0f, 0f, 1f, 0f
    )
    FilterType.CYBERPUNK -> floatArrayOf(
      1.28f, 0f, 0.18f, 0f, 18f,
      0f, 0.92f, 0.18f, 0f, -8f,
      0.18f, 0f, 1.38f, 0f, 28f,
      0f, 0f, 0f, 1f, 0f
    )
    FilterType.WARM_SUNSET -> floatArrayOf(
      1.24f, 0f, 0f, 0f, 22f,
      0f, 1.08f, 0f, 0f, 8f,
      0f, 0f, 0.84f, 0f, -14f,
      0f, 0f, 0f, 1f, 0f
    )
    FilterType.COOL_ICE -> floatArrayOf(
      0.86f, 0f, 0f, 0f, -12f,
      0f, 1.04f, 0f, 0f, 4f,
      0f, 0f, 1.32f, 0f, 28f,
      0f, 0f, 0f, 1f, 0f
    )
    FilterType.VINTAGE_VHS -> floatArrayOf(
      1.12f, 0.06f, 0f, 0f, 10f,
      0.04f, 1.0f, 0.04f, 0f, 6f,
      0f, 0.05f, 0.88f, 0f, -8f,
      0f, 0f, 0f, 1f, 0f
    )
    FilterType.EMERALD -> floatArrayOf(
      0.9f, 0f, 0f, 0f, -4f,
      0f, 1.28f, 0f, 0f, 18f,
      0f, 0f, 1.06f, 0f, 6f,
      0f, 0f, 0f, 1f, 0f
    )
    FilterType.KODAK_PORTRA -> floatArrayOf(
      1.12f, 0.04f, 0f, 0f, 12f,
      0.02f, 1.08f, 0.02f, 0f, 6f,
      0f, 0.04f, 0.96f, 0f, 2f,
      0f, 0f, 0f, 1f, 0f
    )
    FilterType.BLEACH_BYPASS -> floatArrayOf(
      0.85f, 0.25f, 0.15f, 0f, -12f,
      0.2f, 0.85f, 0.2f, 0f, -12f,
      0.15f, 0.2f, 0.85f, 0f, -10f,
      0f, 0f, 0f, 1f, 0f
    )
  }

  private fun hueRotationMatrix(degrees: Float): ColorMatrix {
    if (degrees == 0f) return ColorMatrix()
    val rad = Math.toRadians(degrees.toDouble())
    val cosVal = cos(rad).toFloat()
    val sinVal = sin(rad).toFloat()
    val lumR = 0.213f
    val lumG = 0.715f
    val lumB = 0.072f
    return ColorMatrix(
      floatArrayOf(
        lumR + cosVal * (1 - lumR) + sinVal * (-lumR),
        lumG + cosVal * (-lumG) + sinVal * (-lumG),
        lumB + cosVal * (-lumB) + sinVal * (1 - lumB), 0f, 0f,
        lumR + cosVal * (-lumR) + sinVal * (0.143f),
        lumG + cosVal * (1 - lumG) + sinVal * (0.140f),
        lumB + cosVal * (-lumB) + sinVal * (-0.283f), 0f, 0f,
        lumR + cosVal * (-lumR) + sinVal * (-(1 - lumR)),
        lumG + cosVal * (-lumG) + sinVal * (lumG),
        lumB + cosVal * (1 - lumB) + sinVal * (lumB), 0f, 0f,
        0f, 0f, 0f, 1f, 0f
      )
    )
  }
}
