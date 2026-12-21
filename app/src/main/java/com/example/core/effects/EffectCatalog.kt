package com.example.core.effects

import com.example.core.model.VideoEffectItem
import com.example.core.model.VideoEffectType

object EffectCatalog {

  val allEffects: List<EffectDefinition> by lazy {
    EffectCatalogPart1.effects + EffectCatalogPart2.effects
  }

  private val byIdMap: Map<String, EffectDefinition> by lazy {
    allEffects.associateBy { it.id }
  }

  private val byLegacyMap: Map<VideoEffectType, EffectDefinition> by lazy {
    allEffects.mapNotNull { def -> def.legacyType?.let { it to def } }.toMap()
  }

  val trendingEffects: List<EffectDefinition> by lazy {
    allEffects.filter { it.isTrending }
  }

  fun findById(id: String): EffectDefinition? = byIdMap[id]

  fun findByLegacyType(type: VideoEffectType): EffectDefinition? = byLegacyMap[type]

  fun resolveForItem(item: VideoEffectItem): EffectDefinition {
    return byIdMap[item.effectId]
      ?: item.type?.let { byLegacyMap[it] }
      ?: allEffects.first()
  }

  fun forCategory(category: EffectCategoryV3): List<EffectDefinition> =
    allEffects.filter { it.category == category }

  fun search(query: String, category: EffectCategoryV3? = null): List<EffectDefinition> {
    val q = query.trim().lowercase()
    return allEffects.filter { def ->
      val catMatch = category == null || def.category == category
      val textMatch = q.isEmpty() ||
        def.name.lowercase().contains(q) ||
        def.description.lowercase().contains(q) ||
        def.category.displayName.lowercase().contains(q)
      catMatch && textMatch
    }
  }

  fun createItem(def: EffectDefinition, intensity: Float = def.defaultIntensity): VideoEffectItem {
    return VideoEffectItem(
      effectId = def.id,
      type = def.legacyType,
      intensity = intensity,
      opacity = 1f,
      speed = 1f,
      scale = 1f,
      rotation = 0f,
      blurAmount = def.renderSpec.blurRadiusDp,
      colorHex = def.renderSpec.primaryColorHex,
      blendMode = def.renderSpec.defaultBlend,
      durationMs = def.defaultDurationMs,
      enabled = true
    )
  }
}
