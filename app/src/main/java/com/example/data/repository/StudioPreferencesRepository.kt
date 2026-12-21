package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.effects.EffectBlendMode
import com.example.core.effects.SavedCustomEffect
import com.example.core.model.ColorGrading
import com.example.core.model.CustomCanvasPreset
import com.example.core.model.VideoEffectItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_studio_prefs")

data class SavedColorPreset(
  val id: String,
  val name: String,
  val grading: ColorGrading
)

data class StudioSettings(
  val hardwareAcceleration: Boolean = true,
  val autoSaveEnabled: Boolean = true,
  val snapToGridDefault: Boolean = true,
  val previewQuality: String = "High (1080p)",
  val defaultExportFps: Int = 30,
  val defaultVideoCodec: String = "H.264 (AVC)"
)

class StudioPreferencesRepository(private val context: Context) {

  private object Keys {
    val CUSTOM_CANVAS_PRESETS = stringPreferencesKey("custom_canvas_presets")
    val CUSTOM_COLOR_PRESETS = stringPreferencesKey("custom_color_presets")
    val FAVORITE_EFFECT_IDS = stringPreferencesKey("favorite_effect_ids")
    val RECENT_EFFECT_IDS = stringPreferencesKey("recent_effect_ids")
    val CUSTOM_EFFECT_COMBOS = stringPreferencesKey("custom_effect_combos")
    val HARDWARE_ACCEL = booleanPreferencesKey("hardware_accel")
    val AUTO_SAVE = booleanPreferencesKey("auto_save")
    val SNAP_DEFAULT = booleanPreferencesKey("snap_default")
    val PREVIEW_QUALITY = stringPreferencesKey("preview_quality")
    val DEFAULT_FPS = intPreferencesKey("default_fps")
    val DEFAULT_CODEC = stringPreferencesKey("default_codec")
  }

  val customCanvasPresets: Flow<List<CustomCanvasPreset>> = context.studioDataStore.data.map { prefs ->
    parseCanvasPresets(prefs[Keys.CUSTOM_CANVAS_PRESETS])
  }

  val customColorPresets: Flow<List<SavedColorPreset>> = context.studioDataStore.data.map { prefs ->
    parseColorPresets(prefs[Keys.CUSTOM_COLOR_PRESETS])
  }

  val favoriteEffectIds: Flow<Set<String>> = context.studioDataStore.data.map { prefs ->
    parseStringList(prefs[Keys.FAVORITE_EFFECT_IDS]).toSet()
  }

  val recentEffectIds: Flow<List<String>> = context.studioDataStore.data.map { prefs ->
    parseStringList(prefs[Keys.RECENT_EFFECT_IDS])
  }

  val savedCustomEffects: Flow<List<SavedCustomEffect>> = context.studioDataStore.data.map { prefs ->
    parseSavedEffects(prefs[Keys.CUSTOM_EFFECT_COMBOS])
  }

  val studioSettings: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
    StudioSettings(
      hardwareAcceleration = prefs[Keys.HARDWARE_ACCEL] ?: true,
      autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
      snapToGridDefault = prefs[Keys.SNAP_DEFAULT] ?: true,
      previewQuality = prefs[Keys.PREVIEW_QUALITY] ?: "High (1080p)",
      defaultExportFps = prefs[Keys.DEFAULT_FPS] ?: 30,
      defaultVideoCodec = prefs[Keys.DEFAULT_CODEC] ?: "H.264 (AVC)"
    )
  }

  suspend fun toggleFavoriteEffect(effectId: String) {
    context.studioDataStore.edit { prefs ->
      val current = parseStringList(prefs[Keys.FAVORITE_EFFECT_IDS]).toMutableSet()
      if (!current.add(effectId)) current.remove(effectId)
      prefs[Keys.FAVORITE_EFFECT_IDS] = JSONArray(current.toList()).toString()
    }
  }

  suspend fun recordRecentEffect(effectId: String) {
    context.studioDataStore.edit { prefs ->
      val current = parseStringList(prefs[Keys.RECENT_EFFECT_IDS]).toMutableList()
      current.removeAll { it == effectId }
      current.add(0, effectId)
      prefs[Keys.RECENT_EFFECT_IDS] = JSONArray(current.take(20)).toString()
    }
  }

  suspend fun saveCustomEffect(effect: SavedCustomEffect) {
    context.studioDataStore.edit { prefs ->
      val current = parseSavedEffects(prefs[Keys.CUSTOM_EFFECT_COMBOS]).toMutableList()
      current.removeAll { it.id == effect.id }
      current.add(0, effect)
      prefs[Keys.CUSTOM_EFFECT_COMBOS] = encodeSavedEffects(current)
    }
  }

  suspend fun renameCustomEffect(id: String, newName: String) {
    if (newName.isBlank()) return
    context.studioDataStore.edit { prefs ->
      val current = parseSavedEffects(prefs[Keys.CUSTOM_EFFECT_COMBOS]).map {
        if (it.id == id) it.copy(name = newName.trim()) else it
      }
      prefs[Keys.CUSTOM_EFFECT_COMBOS] = encodeSavedEffects(current)
    }
  }

  suspend fun duplicateCustomEffect(id: String) {
    context.studioDataStore.edit { prefs ->
      val current = parseSavedEffects(prefs[Keys.CUSTOM_EFFECT_COMBOS]).toMutableList()
      val src = current.firstOrNull { it.id == id } ?: return@edit
      val copy = src.copy(
        id = UUID.randomUUID().toString(),
        name = "${src.name} (Copy)",
        createdAt = System.currentTimeMillis()
      )
      current.add(0, copy)
      prefs[Keys.CUSTOM_EFFECT_COMBOS] = encodeSavedEffects(current)
    }
  }

  suspend fun deleteCustomEffect(id: String) {
    context.studioDataStore.edit { prefs ->
      val current = parseSavedEffects(prefs[Keys.CUSTOM_EFFECT_COMBOS]).filterNot { it.id == id }
      prefs[Keys.CUSTOM_EFFECT_COMBOS] = encodeSavedEffects(current)
    }
  }

  suspend fun saveCustomCanvasPreset(preset: CustomCanvasPreset) {
    context.studioDataStore.edit { prefs ->
      val current = parseCanvasPresets(prefs[Keys.CUSTOM_CANVAS_PRESETS]).toMutableList()
      current.removeAll { it.id == preset.id }
      current.add(0, preset)
      val arr = JSONArray()
      current.forEach { p ->
        arr.put(JSONObject().apply {
          put("id", p.id)
          put("name", p.name)
          put("width", p.width)
          put("height", p.height)
        })
      }
      prefs[Keys.CUSTOM_CANVAS_PRESETS] = arr.toString()
    }
  }

  suspend fun deleteCustomCanvasPreset(id: String) {
    context.studioDataStore.edit { prefs ->
      val current = parseCanvasPresets(prefs[Keys.CUSTOM_CANVAS_PRESETS]).filterNot { it.id == id }
      val arr = JSONArray()
      current.forEach { p ->
        arr.put(JSONObject().apply {
          put("id", p.id)
          put("name", p.name)
          put("width", p.width)
          put("height", p.height)
        })
      }
      prefs[Keys.CUSTOM_CANVAS_PRESETS] = arr.toString()
    }
  }

  suspend fun saveColorPreset(preset: SavedColorPreset) {
    context.studioDataStore.edit { prefs ->
      val current = parseColorPresets(prefs[Keys.CUSTOM_COLOR_PRESETS]).toMutableList()
      current.removeAll { it.id == preset.id }
      current.add(0, preset)
      val arr = JSONArray()
      current.forEach { p ->
        val g = p.grading
        arr.put(JSONObject().apply {
          put("id", p.id)
          put("name", p.name)
          put("exposure", g.exposure.toDouble())
          put("brightness", g.brightness.toDouble())
          put("contrast", g.contrast.toDouble())
          put("highlights", g.highlights.toDouble())
          put("shadows", g.shadows.toDouble())
          put("whites", g.whites.toDouble())
          put("blacks", g.blacks.toDouble())
          put("saturation", g.saturation.toDouble())
          put("vibrance", g.vibrance.toDouble())
          put("temperature", g.temperature.toDouble())
          put("tint", g.tint.toDouble())
          put("hue", g.hue.toDouble())
          put("sharpening", g.sharpening.toDouble())
          put("vignette", g.vignette.toDouble())
        })
      }
      prefs[Keys.CUSTOM_COLOR_PRESETS] = arr.toString()
    }
  }

  suspend fun updateSettings(settings: StudioSettings) {
    context.studioDataStore.edit { prefs ->
      prefs[Keys.HARDWARE_ACCEL] = settings.hardwareAcceleration
      prefs[Keys.AUTO_SAVE] = settings.autoSaveEnabled
      prefs[Keys.SNAP_DEFAULT] = settings.snapToGridDefault
      prefs[Keys.PREVIEW_QUALITY] = settings.previewQuality
      prefs[Keys.DEFAULT_FPS] = settings.defaultExportFps
      prefs[Keys.DEFAULT_CODEC] = settings.defaultVideoCodec
    }
  }

  private fun parseStringList(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val list = mutableListOf<String>()
    try {
      val arr = JSONArray(raw)
      for (i in 0 until arr.length()) {
        arr.optString(i).takeIf { it.isNotBlank() }?.let { list.add(it) }
      }
    } catch (_: Exception) {}
    return list
  }

  private fun encodeSavedEffects(effects: List<SavedCustomEffect>): String {
    val arr = JSONArray()
    effects.forEach { combo ->
      arr.put(JSONObject().apply {
        put("id", combo.id)
        put("name", combo.name)
        put("createdAt", combo.createdAt)
        val itemsArr = JSONArray()
        combo.items.forEach { fx ->
          itemsArr.put(JSONObject().apply {
            put("id", fx.id)
            put("effectId", fx.resolvedEffectId)
            put("intensity", fx.intensity.toDouble())
            put("opacity", fx.opacity.toDouble())
            put("speed", fx.speed.toDouble())
            put("scale", fx.scale.toDouble())
            put("rotation", fx.rotation.toDouble())
            put("blurAmount", fx.blurAmount.toDouble())
            put("colorHex", fx.colorHex)
            put("blendMode", fx.blendMode.name)
            put("posX", fx.posX.toDouble())
            put("posY", fx.posY.toDouble())
            put("durationMs", fx.durationMs)
            put("enabled", fx.enabled)
          })
        }
        put("items", itemsArr)
      })
    }
    return arr.toString()
  }

  private fun parseSavedEffects(raw: String?): List<SavedCustomEffect> {
    if (raw.isNullOrBlank()) return emptyList()
    val list = mutableListOf<SavedCustomEffect>()
    try {
      val arr = JSONArray(raw)
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        val itemsArr = o.optJSONArray("items") ?: JSONArray()
        val items = mutableListOf<VideoEffectItem>()
        for (j in 0 until itemsArr.length()) {
          val f = itemsArr.getJSONObject(j)
          val blend = try { EffectBlendMode.valueOf(f.optString("blendMode", "NORMAL")) } catch (_: Exception) { EffectBlendMode.NORMAL }
          items.add(
            VideoEffectItem(
              id = f.optString("id").ifBlank { UUID.randomUUID().toString() },
              effectId = f.optString("effectId", "cin_warmth"),
              intensity = f.optDouble("intensity", 0.72).toFloat(),
              opacity = f.optDouble("opacity", 1.0).toFloat(),
              speed = f.optDouble("speed", 1.0).toFloat(),
              scale = f.optDouble("scale", 1.0).toFloat(),
              rotation = f.optDouble("rotation", 0.0).toFloat(),
              blurAmount = f.optDouble("blurAmount", 0.0).toFloat(),
              colorHex = f.optString("colorHex", "#22D3EE"),
              blendMode = blend,
              posX = f.optDouble("posX", 0.5).toFloat(),
              posY = f.optDouble("posY", 0.5).toFloat(),
              durationMs = f.optLong("durationMs", 0L),
              enabled = f.optBoolean("enabled", true)
            )
          )
        }
        list.add(
          SavedCustomEffect(
            id = o.optString("id"),
            name = o.optString("name", "Custom FX"),
            items = items,
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
          )
        )
      }
    } catch (_: Exception) {}
    return list
  }

  private fun parseCanvasPresets(raw: String?): List<CustomCanvasPreset> {
    if (raw.isNullOrBlank()) return emptyList()
    val list = mutableListOf<CustomCanvasPreset>()
    try {
      val arr = JSONArray(raw)
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        list.add(
          CustomCanvasPreset(
            id = o.optString("id"),
            name = o.optString("name", "Custom"),
            width = o.optInt("width", 1080),
            height = o.optInt("height", 1920)
          )
        )
      }
    } catch (_: Exception) {}
    return list
  }

  private fun parseColorPresets(raw: String?): List<SavedColorPreset> {
    if (raw.isNullOrBlank()) return emptyList()
    val list = mutableListOf<SavedColorPreset>()
    try {
      val arr = JSONArray(raw)
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        list.add(
          SavedColorPreset(
            id = o.optString("id"),
            name = o.optString("name", "Preset"),
            grading = ColorGrading(
              exposure = o.optDouble("exposure", 0.0).toFloat(),
              brightness = o.optDouble("brightness", 0.0).toFloat(),
              contrast = o.optDouble("contrast", 1.0).toFloat(),
              highlights = o.optDouble("highlights", 0.0).toFloat(),
              shadows = o.optDouble("shadows", 0.0).toFloat(),
              whites = o.optDouble("whites", 0.0).toFloat(),
              blacks = o.optDouble("blacks", 0.0).toFloat(),
              saturation = o.optDouble("saturation", 1.0).toFloat(),
              vibrance = o.optDouble("vibrance", 0.0).toFloat(),
              temperature = o.optDouble("temperature", 0.0).toFloat(),
              tint = o.optDouble("tint", 0.0).toFloat(),
              hue = o.optDouble("hue", 0.0).toFloat(),
              sharpening = o.optDouble("sharpening", 0.0).toFloat(),
              vignette = o.optDouble("vignette", 0.0).toFloat()
            )
          )
        )
      }
    } catch (_: Exception) {}
    return list
  }
}

