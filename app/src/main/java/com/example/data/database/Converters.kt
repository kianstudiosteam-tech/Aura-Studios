package com.example.data.database

import androidx.room.TypeConverter
import com.example.core.model.AspectRatio
import com.example.core.model.AudioClip
import com.example.core.model.ChromaKeyConfig
import com.example.core.model.ColorGrading
import com.example.core.model.FilterType
import com.example.core.model.Keyframe
import com.example.core.model.MaskType
import com.example.core.model.OverlayItem
import com.example.core.model.OverlayKind
import com.example.core.model.Project
import com.example.core.model.SpeedCurveType
import com.example.core.model.TextAlignMode
import com.example.core.model.TextAnimType
import com.example.core.model.TextLayer
import com.example.core.model.TrackKind
import com.example.core.model.TrackMeta
import com.example.core.model.TransitionType
import com.example.core.model.VideoClip
import com.example.core.model.VideoEffectItem
import com.example.core.model.VideoEffectType
import org.json.JSONArray
import org.json.JSONObject

class ProjectTypeConverters {

  @TypeConverter
  fun fromAspectRatio(value: AspectRatio): String = value.name

  @TypeConverter
  fun toAspectRatio(value: String): AspectRatio = try {
    AspectRatio.valueOf(value)
  } catch (e: Exception) {
    AspectRatio.RATIO_9_16
  }

  @TypeConverter
  fun fromVideoClips(clips: List<VideoClip>): String {
    val array = JSONArray()
    for (clip in clips) {
      val obj = JSONObject().apply {
        put("id", clip.id)
        put("uri", clip.uri)
        put("title", clip.title)
        put("sourceDurationMs", clip.sourceDurationMs)
        put("trimStartMs", clip.trimStartMs)
        put("trimEndMs", clip.trimEndMs)
        put("trackIndex", clip.trackIndex)
        put("timelineStartMs", clip.timelineStartMs)
        put("speed", clip.speed.toDouble())
        put("speedCurve", clip.speedCurve.name)
        put("volume", clip.volume.toDouble())
        put("rotationDegrees", clip.rotationDegrees)
        put("scale", clip.scale.toDouble())
        put("offsetX", clip.offsetX.toDouble())
        put("offsetY", clip.offsetY.toDouble())
        put("opacity", clip.opacity.toDouble())
        put("cropLeft", clip.cropLeft.toDouble())
        put("cropTop", clip.cropTop.toDouble())
        put("cropRight", clip.cropRight.toDouble())
        put("cropBottom", clip.cropBottom.toDouble())
        put("isReversed", clip.isReversed)
        put("isFreezeFrame", clip.isFreezeFrame)
        put("freezeFrameAtMs", clip.freezeFrameAtMs)
        put("filterType", clip.filterType.name)
        put("brightness", clip.brightness.toDouble())
        put("contrast", clip.contrast.toDouble())
        put("saturation", clip.saturation.toDouble())
        put("temperature", clip.temperature.toDouble())
        put("vignette", clip.vignette.toDouble())
        put("maskType", clip.maskType.name)
        put("maskFeather", clip.maskFeather.toDouble())
        put("transitionType", clip.transitionType.name)
        put("transitionDurationMs", clip.transitionDurationMs)

        val g = clip.resolvedColorGrading()
        put("grading", JSONObject().apply {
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
          put("liftOffset", g.liftOffset.toDouble())
          put("gammaOffset", g.gammaOffset.toDouble())
          put("gainOffset", g.gainOffset.toDouble())
          put("curveShadows", g.curveShadows.toDouble())
          put("curveMidtones", g.curveMidtones.toDouble())
          put("curveHighlights", g.curveHighlights.toDouble())
        })

        put("chroma", JSONObject().apply {
          put("enabled", clip.chromaKey.enabled)
          put("keyColorHex", clip.chromaKey.keyColorHex)
          put("similarity", clip.chromaKey.similarity.toDouble())
          put("smoothness", clip.chromaKey.smoothness.toDouble())
        })

        val fxArr = JSONArray()
        clip.effects.forEach { fx ->
          fxArr.put(JSONObject().apply {
            put("id", fx.id)
            put("effectId", fx.resolvedEffectId)
            fx.type?.let { put("type", it.name) }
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
            fx.customLabel?.let { put("customLabel", it) }
            val ekfArr = JSONArray()
            fx.keyframes.forEach { ekf ->
              ekfArr.put(JSONObject().apply {
                put("id", ekf.id)
                put("localTimeMs", ekf.localTimeMs)
                put("intensity", ekf.intensity.toDouble())
                put("opacity", ekf.opacity.toDouble())
                put("speed", ekf.speed.toDouble())
                put("scale", ekf.scale.toDouble())
                put("rotation", ekf.rotation.toDouble())
                put("posX", ekf.posX.toDouble())
                put("posY", ekf.posY.toDouble())
              })
            }
            put("keyframes", ekfArr)
          })
        }
        put("effects", fxArr)

        val kfArr = JSONArray()
        clip.keyframes.forEach { kf ->
          kfArr.put(JSONObject().apply {
            put("id", kf.id)
            put("localTimeMs", kf.localTimeMs)
            put("scale", kf.scale.toDouble())
            put("offsetX", kf.offsetX.toDouble())
            put("offsetY", kf.offsetY.toDouble())
            put("rotation", kf.rotation.toDouble())
            put("opacity", kf.opacity.toDouble())
          })
        }
        put("keyframes", kfArr)
      }
      array.put(obj)
    }
    return array.toString()
  }

  @TypeConverter
  fun toVideoClips(data: String?): List<VideoClip> {
    if (data.isNullOrEmpty()) return emptyList()
    val list = mutableListOf<VideoClip>()
    try {
      val array = JSONArray(data)
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val gObj = obj.optJSONObject("grading")
        val brightness = obj.optDouble("brightness", 0.0).toFloat()
        val contrast = obj.optDouble("contrast", 1.0).toFloat()
        val saturation = obj.optDouble("saturation", 1.0).toFloat()
        val temperature = obj.optDouble("temperature", 0.0).toFloat()
        val vignette = obj.optDouble("vignette", 0.0).toFloat()

        val grading = if (gObj != null) {
          ColorGrading(
            exposure = gObj.optDouble("exposure", 0.0).toFloat(),
            brightness = gObj.optDouble("brightness", brightness.toDouble()).toFloat(),
            contrast = gObj.optDouble("contrast", contrast.toDouble()).toFloat(),
            highlights = gObj.optDouble("highlights", 0.0).toFloat(),
            shadows = gObj.optDouble("shadows", 0.0).toFloat(),
            whites = gObj.optDouble("whites", 0.0).toFloat(),
            blacks = gObj.optDouble("blacks", 0.0).toFloat(),
            saturation = gObj.optDouble("saturation", saturation.toDouble()).toFloat(),
            vibrance = gObj.optDouble("vibrance", 0.0).toFloat(),
            temperature = gObj.optDouble("temperature", temperature.toDouble()).toFloat(),
            tint = gObj.optDouble("tint", 0.0).toFloat(),
            hue = gObj.optDouble("hue", 0.0).toFloat(),
            sharpening = gObj.optDouble("sharpening", 0.0).toFloat(),
            vignette = gObj.optDouble("vignette", vignette.toDouble()).toFloat(),
            liftOffset = gObj.optDouble("liftOffset", 0.0).toFloat(),
            gammaOffset = gObj.optDouble("gammaOffset", 0.0).toFloat(),
            gainOffset = gObj.optDouble("gainOffset", 0.0).toFloat(),
            curveShadows = gObj.optDouble("curveShadows", 0.25).toFloat(),
            curveMidtones = gObj.optDouble("curveMidtones", 0.5).toFloat(),
            curveHighlights = gObj.optDouble("curveHighlights", 0.75).toFloat()
          )
        } else {
          ColorGrading(
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            temperature = temperature,
            vignette = vignette
          )
        }

        val cObj = obj.optJSONObject("chroma")
        val chroma = if (cObj != null) {
          ChromaKeyConfig(
            enabled = cObj.optBoolean("enabled", false),
            keyColorHex = cObj.optString("keyColorHex", "#00FF00"),
            similarity = cObj.optDouble("similarity", 0.35).toFloat(),
            smoothness = cObj.optDouble("smoothness", 0.15).toFloat()
          )
        } else ChromaKeyConfig()

        val fxList = mutableListOf<VideoEffectItem>()
        val fxArr = obj.optJSONArray("effects")
        if (fxArr != null) {
          for (j in 0 until fxArr.length()) {
            val f = fxArr.getJSONObject(j)
            val fxType = f.optString("type", "").takeIf { it.isNotBlank() }?.let { tName ->
              try { VideoEffectType.valueOf(tName) } catch (_: Exception) { null }
            }
            val effId = f.optString("effectId", "").ifBlank {
              fxType?.let { com.example.core.effects.EffectCatalog.findByLegacyType(it)?.id } ?: ""
            }
            if (effId.isNotBlank() || fxType != null) {
              val blend = try {
                com.example.core.effects.EffectBlendMode.valueOf(f.optString("blendMode", "NORMAL"))
              } catch (_: Exception) {
                com.example.core.effects.EffectBlendMode.NORMAL
              }
              val ekfList = mutableListOf<com.example.core.effects.EffectKeyframe>()
              val ekfArr = f.optJSONArray("keyframes")
              if (ekfArr != null) {
                for (m in 0 until ekfArr.length()) {
                  val ek = ekfArr.getJSONObject(m)
                  ekfList.add(
                    com.example.core.effects.EffectKeyframe(
                      id = ek.optString("id"),
                      localTimeMs = ek.optLong("localTimeMs", 0L),
                      intensity = ek.optDouble("intensity", 0.7).toFloat(),
                      opacity = ek.optDouble("opacity", 1.0).toFloat(),
                      speed = ek.optDouble("speed", 1.0).toFloat(),
                      scale = ek.optDouble("scale", 1.0).toFloat(),
                      rotation = ek.optDouble("rotation", 0.0).toFloat(),
                      posX = ek.optDouble("posX", 0.5).toFloat(),
                      posY = ek.optDouble("posY", 0.5).toFloat()
                    )
                  )
                }
              }
              fxList.add(
                VideoEffectItem(
                  id = f.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                  effectId = effId,
                  type = fxType,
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
                  enabled = f.optBoolean("enabled", true),
                  keyframes = ekfList,
                  customLabel = f.optString("customLabel", "").ifBlank { null }
                )
              )
            }
          }
        }

        val kfList = mutableListOf<Keyframe>()
        val kfArr = obj.optJSONArray("keyframes")
        if (kfArr != null) {
          for (j in 0 until kfArr.length()) {
            val k = kfArr.getJSONObject(j)
            kfList.add(
              Keyframe(
                id = k.optString("id"),
                localTimeMs = k.optLong("localTimeMs", 0L),
                scale = k.optDouble("scale", 1.0).toFloat(),
                offsetX = k.optDouble("offsetX", 0.0).toFloat(),
                offsetY = k.optDouble("offsetY", 0.0).toFloat(),
                rotation = k.optDouble("rotation", 0.0).toFloat(),
                opacity = k.optDouble("opacity", 1.0).toFloat()
              )
            )
          }
        }

        list.add(
          VideoClip(
            id = obj.optString("id"),
            uri = obj.optString("uri"),
            title = obj.optString("title"),
            sourceDurationMs = obj.optLong("sourceDurationMs", 10000L),
            trimStartMs = obj.optLong("trimStartMs", 0L),
            trimEndMs = obj.optLong("trimEndMs", 10000L),
            trackIndex = obj.optInt("trackIndex", 0),
            timelineStartMs = obj.optLong("timelineStartMs", 0L),
            speed = obj.optDouble("speed", 1.0).toFloat(),
            speedCurve = try { SpeedCurveType.valueOf(obj.optString("speedCurve", "UNIFORM")) } catch (_: Exception) { SpeedCurveType.UNIFORM },
            volume = obj.optDouble("volume", 1.0).toFloat(),
            rotationDegrees = obj.optInt("rotationDegrees", 0),
            scale = obj.optDouble("scale", 1.0).toFloat(),
            offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
            offsetY = obj.optDouble("offsetY", 0.0).toFloat(),
            opacity = obj.optDouble("opacity", 1.0).toFloat(),
            cropLeft = obj.optDouble("cropLeft", 0.0).toFloat(),
            cropTop = obj.optDouble("cropTop", 0.0).toFloat(),
            cropRight = obj.optDouble("cropRight", 1.0).toFloat(),
            cropBottom = obj.optDouble("cropBottom", 1.0).toFloat(),
            isReversed = obj.optBoolean("isReversed", false),
            isFreezeFrame = obj.optBoolean("isFreezeFrame", false),
            freezeFrameAtMs = obj.optLong("freezeFrameAtMs", 0L),
            filterType = try { FilterType.valueOf(obj.optString("filterType", "ORIGINAL")) } catch (_: Exception) { FilterType.ORIGINAL },
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            temperature = temperature,
            vignette = vignette,
            colorGrading = grading,
            effects = fxList,
            maskType = try { MaskType.valueOf(obj.optString("maskType", "NONE")) } catch (_: Exception) { MaskType.NONE },
            maskFeather = obj.optDouble("maskFeather", 0.1).toFloat(),
            chromaKey = chroma,
            keyframes = kfList,
            transitionType = try { TransitionType.valueOf(obj.optString("transitionType", "NONE")) } catch (_: Exception) { TransitionType.NONE },
            transitionDurationMs = obj.optLong("transitionDurationMs", 400L)
          )
        )
      }
    } catch (e: Exception) {
      e.printStackTrace()
    }
    return list
  }

  @TypeConverter
  fun fromAudioClips(clips: List<AudioClip>): String {
    val array = JSONArray()
    for (clip in clips) {
      val obj = JSONObject().apply {
        put("id", clip.id)
        put("uri", clip.uri)
        put("title", clip.title)
        put("sourceDurationMs", clip.sourceDurationMs)
        put("trimStartMs", clip.trimStartMs)
        put("trimEndMs", clip.trimEndMs)
        put("timelineStartMs", clip.timelineStartMs)
        put("trackIndex", clip.trackIndex)
        put("volume", clip.volume.toDouble())
        put("fadeInMs", clip.fadeInMs)
        put("fadeOutMs", clip.fadeOutMs)
        put("eqBassDb", clip.eqBassDb.toDouble())
        put("eqMidDb", clip.eqMidDb.toDouble())
        put("eqTrebleDb", clip.eqTrebleDb.toDouble())
        put("noiseReduction", clip.noiseReduction)
        put("isVoiceover", clip.isVoiceover)
        put("isExtracted", clip.isExtracted)
        val beatsArr = JSONArray()
        clip.beatMarkersMs.forEach { beatsArr.put(it) }
        put("beatMarkersMs", beatsArr)
      }
      array.put(obj)
    }
    return array.toString()
  }

  @TypeConverter
  fun toAudioClips(data: String?): List<AudioClip> {
    if (data.isNullOrEmpty()) return emptyList()
    val list = mutableListOf<AudioClip>()
    try {
      val array = JSONArray(data)
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val beats = mutableListOf<Long>()
        val beatsArr = obj.optJSONArray("beatMarkersMs")
        if (beatsArr != null) {
          for (j in 0 until beatsArr.length()) beats.add(beatsArr.optLong(j))
        }
        list.add(
          AudioClip(
            id = obj.optString("id"),
            uri = obj.optString("uri"),
            title = obj.optString("title"),
            sourceDurationMs = obj.optLong("sourceDurationMs", 15000L),
            trimStartMs = obj.optLong("trimStartMs", 0L),
            trimEndMs = obj.optLong("trimEndMs", 15000L),
            timelineStartMs = obj.optLong("timelineStartMs", 0L),
            trackIndex = obj.optInt("trackIndex", 0),
            volume = obj.optDouble("volume", 1.0).toFloat(),
            fadeInMs = obj.optLong("fadeInMs", 0L),
            fadeOutMs = obj.optLong("fadeOutMs", 0L),
            eqBassDb = obj.optDouble("eqBassDb", 0.0).toFloat(),
            eqMidDb = obj.optDouble("eqMidDb", 0.0).toFloat(),
            eqTrebleDb = obj.optDouble("eqTrebleDb", 0.0).toFloat(),
            noiseReduction = obj.optBoolean("noiseReduction", false),
            isVoiceover = obj.optBoolean("isVoiceover", false),
            isExtracted = obj.optBoolean("isExtracted", false),
            beatMarkersMs = beats
          )
        )
      }
    } catch (e: Exception) {
      e.printStackTrace()
    }
    return list
  }

  @TypeConverter
  fun fromTextLayers(layers: List<TextLayer>): String {
    val array = JSONArray()
    for (layer in layers) {
      val obj = JSONObject().apply {
        put("id", layer.id)
        put("text", layer.text)
        put("timelineStartMs", layer.timelineStartMs)
        put("durationMs", layer.durationMs)
        put("trackIndex", layer.trackIndex)
        put("fontIndex", layer.fontIndex)
        put("fontFamilyKey", layer.fontFamilyKey)
        put("textColorHex", layer.textColorHex)
        put("gradientEndHex", layer.gradientEndHex ?: "")
        put("fontSizeSp", layer.fontSizeSp)
        put("isBold", layer.isBold)
        put("letterSpacingSp", layer.letterSpacingSp.toDouble())
        put("lineHeightMultiplier", layer.lineHeightMultiplier.toDouble())
        put("alignment", layer.alignment.name)
        put("hasShadow", layer.hasShadow)
        put("shadowColorHex", layer.shadowColorHex)
        put("shadowBlur", layer.shadowBlur.toDouble())
        put("hasOutline", layer.hasOutline)
        put("outlineColorHex", layer.outlineColorHex)
        put("outlineWidth", layer.outlineWidth.toDouble())
        put("backgroundHex", layer.backgroundHex ?: "")
        put("backgroundRadiusDp", layer.backgroundRadiusDp)
        put("positionX", layer.positionX.toDouble())
        put("positionY", layer.positionY.toDouble())
        put("scale", layer.scale.toDouble())
        put("rotation", layer.rotation.toDouble())
        put("animationType", layer.animationType.name)
      }
      array.put(obj)
    }
    return array.toString()
  }

  @TypeConverter
  fun toTextLayers(data: String?): List<TextLayer> {
    if (data.isNullOrEmpty()) return emptyList()
    val list = mutableListOf<TextLayer>()
    try {
      val array = JSONArray(data)
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        list.add(
          TextLayer(
            id = obj.optString("id"),
            text = obj.optString("text", "Text"),
            timelineStartMs = obj.optLong("timelineStartMs", 0L),
            durationMs = obj.optLong("durationMs", 3000L),
            trackIndex = obj.optInt("trackIndex", 0),
            fontIndex = obj.optInt("fontIndex", 0),
            fontFamilyKey = obj.optString("fontFamilyKey", "space_grotesk"),
            textColorHex = obj.optString("textColorHex", "#F8FAFC"),
            gradientEndHex = obj.optString("gradientEndHex", "").ifBlank { null },
            fontSizeSp = obj.optInt("fontSizeSp", 24),
            isBold = obj.optBoolean("isBold", true),
            letterSpacingSp = obj.optDouble("letterSpacingSp", 0.8).toFloat(),
            lineHeightMultiplier = obj.optDouble("lineHeightMultiplier", 1.2).toFloat(),
            alignment = try { TextAlignMode.valueOf(obj.optString("alignment", "CENTER")) } catch (_: Exception) { TextAlignMode.CENTER },
            hasShadow = obj.optBoolean("hasShadow", true),
            shadowColorHex = obj.optString("shadowColorHex", "#80000000"),
            shadowBlur = obj.optDouble("shadowBlur", 8.0).toFloat(),
            hasOutline = obj.optBoolean("hasOutline", false),
            outlineColorHex = obj.optString("outlineColorHex", "#000000"),
            outlineWidth = obj.optDouble("outlineWidth", 2.0).toFloat(),
            backgroundHex = obj.optString("backgroundHex", "").ifBlank { null },
            backgroundRadiusDp = obj.optInt("backgroundRadiusDp", 8),
            positionX = obj.optDouble("positionX", 0.5).toFloat(),
            positionY = obj.optDouble("positionY", 0.5).toFloat(),
            scale = obj.optDouble("scale", 1.0).toFloat(),
            rotation = obj.optDouble("rotation", 0.0).toFloat(),
            animationType = try { TextAnimType.valueOf(obj.optString("animationType", "NONE")) } catch (_: Exception) { TextAnimType.NONE }
          )
        )
      }
    } catch (e: Exception) {
      e.printStackTrace()
    }
    return list
  }

  @TypeConverter
  fun fromOverlays(items: List<OverlayItem>): String {
    val array = JSONArray()
    for (item in items) {
      array.put(JSONObject().apply {
        put("id", item.id)
        put("kind", item.kind.name)
        put("label", item.label)
        put("symbolOrUri", item.symbolOrUri)
        put("timelineStartMs", item.timelineStartMs)
        put("durationMs", item.durationMs)
        put("trackIndex", item.trackIndex)
        put("positionX", item.positionX.toDouble())
        put("positionY", item.positionY.toDouble())
        put("scale", item.scale.toDouble())
        put("rotation", item.rotation.toDouble())
        put("opacity", item.opacity.toDouble())
      })
    }
    return array.toString()
  }

  @TypeConverter
  fun toOverlays(data: String?): List<OverlayItem> {
    if (data.isNullOrEmpty()) return emptyList()
    val list = mutableListOf<OverlayItem>()
    try {
      val array = JSONArray(data)
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        list.add(
          OverlayItem(
            id = obj.optString("id"),
            kind = try { OverlayKind.valueOf(obj.optString("kind", "STICKER")) } catch (_: Exception) { OverlayKind.STICKER },
            label = obj.optString("label", "Overlay"),
            symbolOrUri = obj.optString("symbolOrUri", ""),
            timelineStartMs = obj.optLong("timelineStartMs", 0L),
            durationMs = obj.optLong("durationMs", 3000L),
            trackIndex = obj.optInt("trackIndex", 0),
            positionX = obj.optDouble("positionX", 0.5).toFloat(),
            positionY = obj.optDouble("positionY", 0.5).toFloat(),
            scale = obj.optDouble("scale", 1.0).toFloat(),
            rotation = obj.optDouble("rotation", 0.0).toFloat(),
            opacity = obj.optDouble("opacity", 0.9).toFloat()
          )
        )
      }
    } catch (e: Exception) {
      e.printStackTrace()
    }
    return list
  }

  @TypeConverter
  fun fromTracks(tracks: List<TrackMeta>): String {
    val array = JSONArray()
    for (t in tracks) {
      array.put(JSONObject().apply {
        put("id", t.id)
        put("kind", t.kind.name)
        put("trackIndex", t.trackIndex)
        put("label", t.label)
        put("isVisible", t.isVisible)
        put("isMuted", t.isMuted)
        put("isLocked", t.isLocked)
        put("volume", t.volume.toDouble())
      })
    }
    return array.toString()
  }

  @TypeConverter
  fun toTracks(data: String?): List<TrackMeta> {
    if (data.isNullOrEmpty()) return Project.defaultTracks()
    val list = mutableListOf<TrackMeta>()
    try {
      val array = JSONArray(data)
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        list.add(
          TrackMeta(
            id = obj.optString("id"),
            kind = try { TrackKind.valueOf(obj.optString("kind", "VIDEO")) } catch (_: Exception) { TrackKind.VIDEO },
            trackIndex = obj.optInt("trackIndex", 0),
            label = obj.optString("label", "Track"),
            isVisible = obj.optBoolean("isVisible", true),
            isMuted = obj.optBoolean("isMuted", false),
            isLocked = obj.optBoolean("isLocked", false),
            volume = obj.optDouble("volume", 1.0).toFloat()
          )
        )
      }
    } catch (e: Exception) {
      e.printStackTrace()
    }
    return list.ifEmpty { Project.defaultTracks() }
  }
}
