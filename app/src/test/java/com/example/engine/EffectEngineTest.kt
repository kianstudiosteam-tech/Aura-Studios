package com.example.engine

import com.example.core.effects.EffectBlendMode
import com.example.core.effects.EffectCatalog
import com.example.core.effects.EffectCategoryV3
import com.example.core.effects.EffectImplStatus
import com.example.core.effects.EffectKeyframe
import com.example.core.effects.EffectParam
import com.example.core.model.VideoClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectEngineTest {

  @Test
  fun catalogContainsExactly260DistinctSupportedEffectsAcross10Categories() {
    val all = EffectCatalog.allEffects
    assertEquals(260, all.size)

    val uniqueIds = all.map { it.id }.toSet()
    assertEquals(260, uniqueIds.size)

    val uniqueNames = all.map { it.name }.toSet()
    assertEquals(260, uniqueNames.size)

    assertEquals(10, EffectCategoryV3.entries.size)
    EffectCategoryV3.entries.forEach { cat ->
      val inCat = EffectCatalog.forCategory(cat)
      assertEquals("Category ${cat.displayName} count mismatch", cat.targetCount, inCat.size)
    }

    assertTrue(all.all { it.status == EffectImplStatus.SUPPORTED })
    assertTrue(all.all { EffectParam.INTENSITY in it.supportedParams })
    assertTrue(EffectCatalog.trendingEffects.isNotEmpty())
  }

  @Test
  fun catalogSearchFiltersByNameDescriptionAndCategory() {
    val tealResults = EffectCatalog.search("Teal & Orange")
    assertTrue(tealResults.any { it.name == "Teal & Orange" })

    val glitchOnly = EffectCatalog.search("Split", EffectCategoryV3.GLITCH_DIGITAL)
    assertTrue(glitchOnly.isNotEmpty())
    assertTrue(glitchOnly.all { it.category == EffectCategoryV3.GLITCH_DIGITAL })
  }

  @Test
  fun effectEngineInterpolatesKeyframesAndRespectsEnableAndDuration() {
    val def = EffectCatalog.allEffects.first()
    val item = EffectCatalog.createItem(def, intensity = 0.5f).copy(
      blendMode = EffectBlendMode.SCREEN,
      durationMs = 4000L,
      keyframes = listOf(
        EffectKeyframe(localTimeMs = 0L, intensity = 0.2f, opacity = 0.4f, scale = 1.0f),
        EffectKeyframe(localTimeMs = 2000L, intensity = 1.0f, opacity = 1.0f, scale = 1.8f)
      )
    )

    val mid = EffectEngine.resolveEffectAtTime(item, 1000L)
    assertTrue(mid.isActiveAtTime)
    assertEquals(0.6f, mid.intensity, 0.05f)
    assertEquals(0.7f, mid.opacity, 0.05f)
    assertEquals(1.4f, mid.scale, 0.05f)

    val expired = EffectEngine.resolveEffectAtTime(item, 4500L)
    assertFalse(expired.isActiveAtTime)
    assertEquals(0f, expired.intensity, 0.001f)

    val disabled = EffectEngine.resolveEffectAtTime(item.copy(enabled = false), 1000L)
    assertFalse(disabled.isActiveAtTime)
  }

  @Test
  fun maskOnlyClipsRequestTheSharedGpuShaderWithoutBuildingAndroidGlObjects() {
    val maskedClip = VideoClip(
      uri = "content://masked-video",
      title = "Masked",
      maskType = com.example.core.model.MaskType.CIRCLE,
      maskFeather = 0.25f
    )
    val plainClip = maskedClip.copy(maskType = com.example.core.model.MaskType.NONE)

    assertTrue(EffectEngine.shouldBuildAuraGlEffect(maskedClip, emptyList()))
    assertFalse(EffectEngine.shouldBuildAuraGlEffect(plainClip, emptyList()))
    assertTrue(EffectEngine.shouldBuildAuraGlEffect(plainClip, listOf(EffectCatalog.createItem(EffectCatalog.allEffects.first()))))
  }

  @Test
  fun transitionProgressUsesTheConfiguredEndWindow() {
    val clip = VideoClip(
      uri = "sample://transition",
      title = "Transition",
      sourceDurationMs = 5000L,
      trimEndMs = 5000L,
      transitionDurationMs = 1000L,
      transitionType = com.example.core.model.TransitionType.SLIDE_LEFT
    )

    assertEquals(0f, EffectEngine.transitionProgressAtTime(clip, 3999L), 0.001f)
    assertEquals(0.5f, EffectEngine.transitionProgressAtTime(clip, 4500L), 0.001f)
    assertEquals(1f, EffectEngine.transitionProgressAtTime(clip, 5000L), 0.001f)
  }

  @Test
  fun aggregateColorMatrixAndCameraMotionRespondToStackedEffects() {
    val cinematic = EffectCatalog.forCategory(EffectCategoryV3.CINEMATIC).first()
    val shake = EffectCatalog.forCategory(EffectCategoryV3.MOTION_CAMERA).first()

    val item1 = EffectCatalog.createItem(cinematic, intensity = 0.9f)
    val item2 = EffectCatalog.createItem(shake, intensity = 0.85f)

    val clip = VideoClip(
      uri = "sample://video_neon_city",
      title = "Test",
      effects = listOf(item1, item2)
    )

    val emptyClip = VideoClip(uri = "sample://video_neon_city", title = "Base")
    val baseMatrix = EffectEngine.aggregateColorMatrix(emptyClip, 1000L)
    val fxMatrix = EffectEngine.aggregateColorMatrix(clip, 1000L)
    assertEquals(20, fxMatrix.values.size)
    assertNotEquals(baseMatrix.values.toList(), fxMatrix.values.toList())

    val motion = EffectEngine.computeCameraMotion(clip.effects, 1250L, 5000L)
    assertTrue(
      motion.scaleX != 1f || motion.offsetXNorm != 0f || motion.offsetYNorm != 0f || motion.rotationDeg != 0f
    )
  }
}
