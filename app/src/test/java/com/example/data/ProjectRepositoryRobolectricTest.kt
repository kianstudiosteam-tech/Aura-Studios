package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.effects.EffectBlendMode
import com.example.core.effects.EffectCatalog
import com.example.core.effects.EffectKeyframe
import com.example.core.effects.SavedCustomEffect
import com.example.core.model.AspectRatio
import com.example.core.model.ColorGrading
import com.example.core.model.CustomCanvasPreset
import com.example.core.model.OverlayItem
import com.example.core.model.OverlayKind
import com.example.core.model.Project
import com.example.core.model.VideoClip
import com.example.core.model.VideoEffectItem
import com.example.core.model.VideoEffectType
import com.example.data.database.AuraDatabase
import com.example.data.repository.ProjectRepository
import com.example.data.repository.SavedColorPreset
import com.example.data.repository.StudioPreferencesRepository
import com.example.data.repository.StudioSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProjectRepositoryRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: AuraDatabase
  private lateinit var repository: ProjectRepository

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, AuraDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    repository = ProjectRepository(db.projectDao())
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `seed save favorite rename duplicate delete and recover workflow`() = runBlocking {
    repository.seedInitialProjectsIfEmpty()
    val seeded = repository.allProjects.first()
    assertEquals(2, seeded.size)

    val customProject = Project(
      name = "Studio Custom Edit",
      aspectRatio = AspectRatio.CUSTOM,
      resolutionWidth = 1200,
      resolutionHeight = 1500,
      customAspectLabel = "4:5",
      targetFps = 60,
      isFavorite = false,
      videoClips = listOf(
        VideoClip(
          uri = "sample://video_neon_city",
          title = "Test Shot",
          colorGrading = ColorGrading(exposure = 0.25f, vibrance = 0.4f),
          effects = listOf(VideoEffectItem(type = VideoEffectType.CINEMATIC_HALO, intensity = 0.7f))
        )
      ),
      overlays = listOf(
        OverlayItem(kind = OverlayKind.STICKER, label = "REC", symbolOrUri = "● REC")
      )
    )

    val savedId = repository.saveProject(customProject)
    val loaded = repository.getProjectById(savedId)
    assertNotNull(loaded)
    assertEquals("4:5", loaded!!.customAspectLabel)
    assertEquals(1, loaded.overlays.size)
    assertEquals(0.25f, loaded.videoClips.first().resolvedColorGrading().exposure, 0.01f)

    repository.setFavorite(savedId, true)
    assertTrue(repository.getProjectById(savedId)!!.isFavorite)

    repository.renameProject(savedId, "Renamed Cut")
    assertEquals("Renamed Cut", repository.getProjectById(savedId)!!.name)

    val dupId = repository.duplicateProject(repository.getProjectById(savedId)!!)
    assertEquals("Renamed Cut (Copy)", repository.getProjectById(dupId)!!.name)

    repository.deleteProject(savedId)
    assertNull(repository.getProjectById(savedId))
  }

  @Test
  fun `datastore persists custom canvas presets color presets and studio settings`() = runBlocking {
    val prefs = StudioPreferencesRepository(context)
    prefs.saveCustomCanvasPreset(CustomCanvasPreset(id = "c1", name = "IMAX", width = 2048, height = 1080))
    val canvasList = prefs.customCanvasPresets.first()
    assertTrue(canvasList.any { it.name == "IMAX" && it.width == 2048 })

    prefs.saveColorPreset(SavedColorPreset(id = "lut1", name = "Warm Film", grading = ColorGrading(temperature = 0.35f)))
    val colorList = prefs.customColorPresets.first()
    assertTrue(colorList.any { it.name == "Warm Film" && it.grading.temperature == 0.35f })

    prefs.updateSettings(StudioSettings(hardwareAcceleration = false, defaultExportFps = 60, defaultVideoCodec = "H.265 (HEVC)"))
    val settings = prefs.studioSettings.first()
    assertEquals(60, settings.defaultExportFps)
    assertEquals("H.265 (HEVC)", settings.defaultVideoCodec)
  }

  @Test
  fun `v3 effect items with keyframes persist cleanly through Room converters`() = runBlocking {
    val def = EffectCatalog.allEffects[12]
    val v3Item = EffectCatalog.createItem(def, 0.88f).copy(
      blendMode = EffectBlendMode.ADD,
      posX = 0.35f,
      posY = 0.65f,
      keyframes = listOf(
        EffectKeyframe(localTimeMs = 250L, intensity = 0.4f, rotation = 15f),
        EffectKeyframe(localTimeMs = 1500L, intensity = 0.95f, rotation = 45f)
      )
    )
    val proj = Project(
      name = "V3 FX Persist",
      videoClips = listOf(VideoClip(uri = "sample://video_sunset_surf", title = "V3 Clip", effects = listOf(v3Item)))
    )
    val id = repository.saveProject(proj)
    val loaded = repository.getProjectById(id)!!
    val loadedFx = loaded.videoClips.first().effects.first()
    assertEquals(def.id, loadedFx.resolvedEffectId)
    assertEquals(EffectBlendMode.ADD, loadedFx.blendMode)
    assertEquals(0.35f, loadedFx.posX, 0.01f)
    assertEquals(2, loadedFx.keyframes.size)
    assertEquals(45f, loadedFx.keyframes[1].rotation, 0.01f)
  }

  @Test
  fun `preferences persist favorite effects recents and custom effect combos CRUD`() = runBlocking {
    val prefs = StudioPreferencesRepository(context)
    val fx1 = EffectCatalog.allEffects[0]
    val fx2 = EffectCatalog.allEffects[35]

    prefs.toggleFavoriteEffect(fx1.id)
    assertTrue(fx1.id in prefs.favoriteEffectIds.first())
    prefs.toggleFavoriteEffect(fx1.id)
    assertTrue(fx1.id !in prefs.favoriteEffectIds.first())

    prefs.recordRecentEffect(fx1.id)
    prefs.recordRecentEffect(fx2.id)
    val recents = prefs.recentEffectIds.first()
    assertEquals(fx2.id, recents.first())

    val combo = SavedCustomEffect(
      id = "combo_1",
      name = "Cyber Haze",
      items = listOf(EffectCatalog.createItem(fx1, 0.7f), EffectCatalog.createItem(fx2, 0.8f))
    )
    prefs.saveCustomEffect(combo)
    assertEquals("Cyber Haze", prefs.savedCustomEffects.first().first().name)

    prefs.renameCustomEffect("combo_1", "Neon Haze Pro")
    assertEquals("Neon Haze Pro", prefs.savedCustomEffects.first().first().name)

    prefs.duplicateCustomEffect("combo_1")
    assertEquals(2, prefs.savedCustomEffects.first().size)

    prefs.deleteCustomEffect("combo_1")
    assertEquals(1, prefs.savedCustomEffects.first().size)
  }
}
