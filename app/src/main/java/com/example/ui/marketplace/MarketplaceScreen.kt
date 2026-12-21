package com.example.ui.marketplace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.AspectRatio
import com.example.core.model.AudioClip
import com.example.core.model.ColorGrading
import com.example.core.model.FilterType
import com.example.core.model.OverlayItem
import com.example.core.model.OverlayKind
import com.example.core.model.Project
import com.example.core.model.TextAnimType
import com.example.core.model.TextLayer
import com.example.core.model.TransitionType
import com.example.core.model.VideoClip
import com.example.core.model.VideoEffectItem
import com.example.core.effects.EffectCatalog
import com.example.core.model.VideoEffectType
import com.example.data.database.AuraDatabase
import com.example.data.repository.PresetMediaRepository
import com.example.data.repository.ProjectRepository
import com.example.engine.AudioEngine
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCardItem
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioPrimaryButton
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentIceBlue
import com.example.ui.theme.AccentMagenta
import com.example.ui.theme.AccentMint
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.StudioFontCatalog
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.util.UUID

enum class MarketplaceCategory(val label: String) {
  TEMPLATES("Templates"),
  LUTS("Color & LUTs"),
  TRANSITIONS("Transitions"),
  FONTS("Fonts & Titles"),
  AUDIO("Music & SFX"),
  OVERLAYS("Stickers & FX")
}

private data class StudioTemplateSpec(
  val id: String,
  val title: String,
  val subtitle: String,
  val aspectRatio: AspectRatio,
  val fps: Int,
  val tag: String,
  val accent: Color,
  val builder: () -> Project
)

@Composable
fun MarketplaceScreen(
  projectId: Long,
  onNavigateBack: () -> Unit,
  onOpenProjectInEditor: (Long, String) -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val repository = remember { ProjectRepository(AuraDatabase.getDatabase(context).projectDao()) }
  var selectedCategory by remember { mutableStateOf(MarketplaceCategory.TEMPLATES) }

  val templates = remember { buildStudioTemplates() }

  suspend fun ensureProjectAndApply(panel: String, mutator: (Project) -> Project) {
    val existing = if (projectId > 0L) repository.getProjectById(projectId) else null
    val base = existing ?: templates.first().builder()
    val updated = mutator(base)
    val savedId = repository.saveProject(updated)
    onOpenProjectInEditor(if (existing != null) existing.id else savedId, panel)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(StudioBackground)
      .statusBarsPadding()
      .navigationBarsPadding()
  ) {
    // Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      StudioIconButton(
        icon = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "Back",
        onClick = onNavigateBack,
        testTag = "marketplace_back_btn"
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column {
        Text("Templates & Asset Vault", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text(
          text = if (projectId > 0L) "Apply assets directly to current project" else "Instantiate multi-track studio projects",
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary
        )
      }
    }

    // Category Strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      MarketplaceCategory.entries.forEach { cat ->
        val selected = selectedCategory == cat
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { selectedCategory = cat }
            .testTag("marketplace_cat_${cat.name}"),
          shape = RoundedCornerShape(10.dp),
          color = if (selected) AccentCyan.copy(alpha = 0.16f) else StudioCard,
          border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
        ) {
          Text(
            text = cat.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) AccentCyan else TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
          )
        }
      }
    }

    // Content List
    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .testTag("marketplace_lazy_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      when (selectedCategory) {
        MarketplaceCategory.TEMPLATES -> {
          items(templates, key = { it.id }) { tpl ->
            StudioCardItem(modifier = Modifier.fillMaxWidth()) {
              Column {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(
                      Brush.linearGradient(
                        listOf(tpl.accent.copy(alpha = 0.3f), Color(0xFF0D111D))
                      )
                    )
                    .padding(14.dp)
                ) {
                  Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    StudioBadge(text = "${tpl.aspectRatio.label} • ${tpl.fps} FPS • ${tpl.tag}", color = tpl.accent)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(tpl.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                  }
                }
                Column(modifier = Modifier.padding(14.dp)) {
                  Text(tpl.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                  Spacer(modifier = Modifier.height(12.dp))
                  StudioPrimaryButton(
                    text = "Use Template in Studio",
                    icon = Icons.Default.PlayArrow,
                    accentColor = tpl.accent,
                    onClick = {
                      scope.launch {
                        val id = repository.saveProject(tpl.builder())
                        onOpenProjectInEditor(id, "NONE")
                      }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "use_template_${tpl.id}"
                  )
                }
              }
            }
          }
        }

        MarketplaceCategory.LUTS -> {
          items(FilterType.entries) { lut ->
            AssetApplyCard(
              icon = Icons.Default.ColorLens,
              title = lut.displayName,
              subtitle = "Cinema LUT Pack • Category: ${lut.category}",
              accent = AccentAmber,
              actionLabel = "Apply LUT"
            ) {
              scope.launch {
                ensureProjectAndApply("COLOR") { proj ->
                  val updatedClips = proj.videoClips.mapIndexed { idx, c ->
                    if (idx == 0) c.copy(filterType = lut) else c
                  }
                  proj.copy(videoClips = updatedClips)
                }
              }
            }
          }
        }

        MarketplaceCategory.TRANSITIONS -> {
          items(TransitionType.entries.filter { it != TransitionType.NONE }) { tr ->
            AssetApplyCard(
              icon = Icons.Default.MovieFilter,
              title = tr.displayName,
              subtitle = "400ms frame-blended clip transition",
              accent = AccentBlue,
              actionLabel = "Apply Transition"
            ) {
              scope.launch {
                ensureProjectAndApply("TRANSITIONS") { proj ->
                  val updatedClips = proj.videoClips.mapIndexed { idx, c ->
                    if (idx == 0) c.copy(transitionType = tr, transitionDurationMs = 450L) else c
                  }
                  proj.copy(videoClips = updatedClips)
                }
              }
            }
          }
        }

        MarketplaceCategory.FONTS -> {
          items(StudioFontCatalog.fonts) { font ->
            AssetApplyCard(
              icon = Icons.Default.TextFields,
              title = font.displayName,
              subtitle = "Bundled typography face • Animated title layer",
              accent = AccentIceBlue,
              actionLabel = "Add Title Layer"
            ) {
              scope.launch {
                ensureProjectAndApply("TEXT") { proj ->
                  val layer = TextLayer(
                    text = font.displayName.uppercase(),
                    fontFamilyKey = font.key,
                    fontIndex = StudioFontCatalog.fonts.indexOf(font).coerceAtLeast(0),
                    fontSizeSp = 28,
                    animationType = TextAnimType.POP_IN
                  )
                  proj.copy(textLayers = proj.textLayers + layer)
                }
              }
            }
          }
        }

        MarketplaceCategory.AUDIO -> {
          items(AudioEngine.STOCK_MUSIC_LIBRARY + AudioEngine.SOUND_EFFECTS_LIBRARY) { track ->
            AssetApplyCard(
              icon = Icons.Default.MusicNote,
              title = track.title,
              subtitle = "${track.artist} • ${track.genre} (${track.durationMs / 1000}s)",
              accent = AccentMint,
              actionLabel = "Add Audio"
            ) {
              scope.launch {
                ensureProjectAndApply("AUDIO") { proj ->
                  val clip = AudioClip(
                    id = UUID.randomUUID().toString(),
                    uri = track.uri,
                    title = track.title,
                    sourceDurationMs = track.durationMs,
                    trimEndMs = track.durationMs
                  )
                  proj.copy(audioClips = proj.audioClips + clip)
                }
              }
            }
          }
        }

        MarketplaceCategory.OVERLAYS -> {
          items(VideoEffectType.entries) { fx ->
            AssetApplyCard(
              icon = Icons.Default.AutoFixHigh,
              title = fx.displayName,
              subtitle = "${fx.category.displayName} Shader Overlay",
              accent = AccentMagenta,
              actionLabel = "Add Effect"
            ) {
              scope.launch {
                ensureProjectAndApply("EFFECTS") { proj ->
                  val updatedClips = proj.videoClips.mapIndexed { idx, c ->
                    if (idx == 0) {
                      val fxItem = EffectCatalog.findByLegacyType(fx)?.let { EffectCatalog.createItem(it, 0.7f) }
                        ?: VideoEffectItem(type = fx, intensity = 0.7f)
                      c.copy(effects = c.effects + fxItem)
                    } else c
                  }
                  val overlay = OverlayItem(
                    kind = OverlayKind.MOTION_GRAPHIC,
                    label = fx.displayName,
                    symbolOrUri = fx.name,
                    durationMs = 3000L
                  )
                  proj.copy(videoClips = updatedClips, overlays = proj.overlays + overlay)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AssetApplyCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  accent: Color,
  actionLabel: String,
  onApply: () -> Unit
) {
  StudioCardItem(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier = Modifier
          .size(42.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
      }
      Surface(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .clickable(onClick = onApply),
        shape = RoundedCornerShape(10.dp),
        color = StudioSurfaceVariant,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelMedium,
          color = accent,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
      }
    }
  }
}

private fun buildStudioTemplates(): List<StudioTemplateSpec> {
  return listOf(
    StudioTemplateSpec(
      id = "tpl_cyber_reel",
      title = "Cyberpunk Velocity Reel",
      subtitle = "9:16 vertical reel with 60fps speed ramp, halation glow, Bebas title & synthwave score.",
      aspectRatio = AspectRatio.RATIO_9_16,
      fps = 60,
      tag = "REELS / SHORTS",
      accent = AccentCyan
    ) {
      val c1 = PresetMediaRepository.createVideoClipFromAsset(PresetMediaRepository.PRESET_VIDEO_CLIPS[0]).copy(
        filterType = FilterType.CYBERPUNK,
        effects = listOf(VideoEffectItem(type = VideoEffectType.CINEMATIC_HALO, intensity = 0.6f)),
        transitionType = TransitionType.GLITCH_CUT
      )
      val c2 = PresetMediaRepository.createVideoClipFromAsset(PresetMediaRepository.PRESET_VIDEO_CLIPS[1]).copy(
        speed = 1.4f,
        filterType = FilterType.CINEMATIC_TEAL
      )
      Project(
        name = "Cyberpunk Velocity Reel",
        aspectRatio = AspectRatio.RATIO_9_16,
        resolutionWidth = 1080,
        resolutionHeight = 1920,
        targetFps = 60,
        videoClips = listOf(c1, c2),
        audioClips = listOf(
          AudioClip(uri = "stock://music_cyber_drift", title = "Midnight Pulse", sourceDurationMs = 24000L, trimEndMs = 12000L)
        ),
        textLayers = listOf(
          TextLayer(
            text = "MIDNIGHT VELOCITY",
            fontFamilyKey = "bebas_neue",
            textColorHex = "#22D3EE",
            fontSizeSp = 32,
            positionY = 0.25f,
            animationType = TextAnimType.POP_IN
          )
        )
      )
    },
    StudioTemplateSpec(
      id = "tpl_alpine_cinema",
      title = "21:9 Anamorphic Cinema",
      subtitle = "Ultra-wide 24fps film cut with Kodak Portra LUT, letterbox bars, and orchestral strings.",
      aspectRatio = AspectRatio.RATIO_21_9,
      fps = 24,
      tag = "FILM / 24FPS",
      accent = AccentAmber
    ) {
      val c1 = PresetMediaRepository.createVideoClipFromAsset(PresetMediaRepository.PRESET_VIDEO_CLIPS[3]).copy(
        filterType = FilterType.KODAK_PORTRA,
        effects = listOf(VideoEffectItem(type = VideoEffectType.ANAMORPHIC_BARS, intensity = 0.9f)),
        colorGrading = ColorGrading(contrast = 1.15f, highlights = -0.1f, shadows = 0.15f, vignette = 0.3f),
        transitionType = TransitionType.DISSOLVE
      )
      Project(
        name = "21:9 Anamorphic Cinema",
        aspectRatio = AspectRatio.RATIO_21_9,
        resolutionWidth = 2520,
        resolutionHeight = 1080,
        targetFps = 24,
        videoClips = listOf(c1),
        audioClips = listOf(
          AudioClip(uri = "stock://music_cinematic_pulse", title = "Horizon Orchestra", sourceDurationMs = 30000L, trimEndMs = 9000L, fadeInMs = 800L, fadeOutMs = 1000L)
        ),
        textLayers = listOf(
          TextLayer(
            text = "CHAPTER I — SILENT PEAKS",
            fontFamilyKey = "playfair",
            textColorHex = "#F8FAFC",
            fontSizeSp = 22,
            positionY = 0.78f,
            animationType = TextAnimType.FADE
          )
        )
      )
    },
    StudioTemplateSpec(
      id = "tpl_editorial_4_5",
      title = "Editorial Lookbook 4:5",
      subtitle = "Clean portrait showcase with warm sunset grading, Syne typography, and lo-fi groove.",
      aspectRatio = AspectRatio.RATIO_4_5,
      fps = 30,
      tag = "INSTAGRAM 4:5",
      accent = AccentMagenta
    ) {
      val c1 = PresetMediaRepository.createVideoClipFromAsset(PresetMediaRepository.PRESET_VIDEO_CLIPS[5]).copy(
        filterType = FilterType.WARM_SUNSET,
        effects = listOf(VideoEffectItem(type = VideoEffectType.WARM_LIGHT_LEAK, intensity = 0.5f))
      )
      Project(
        name = "Editorial Lookbook 4:5",
        aspectRatio = AspectRatio.RATIO_4_5,
        resolutionWidth = 1080,
        resolutionHeight = 1350,
        targetFps = 30,
        videoClips = listOf(c1),
        audioClips = listOf(
          AudioClip(uri = "stock://music_lofi_sunset", title = "Velvet Late Night", sourceDurationMs = 18000L, trimEndMs = 10000L)
        ),
        textLayers = listOf(
          TextLayer(
            text = "AUTUMN COLLECTION",
            fontFamilyKey = "syne",
            textColorHex = "#F59E0B",
            fontSizeSp = 26,
            backgroundHex = "#AA06070B",
            animationType = TextAnimType.SLIDE_UP
          )
        )
      )
    }
  )
}
