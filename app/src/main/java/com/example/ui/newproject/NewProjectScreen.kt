package com.example.ui.newproject

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.AspectRatio
import com.example.core.model.CanvasOrientation
import com.example.core.model.CustomCanvasPreset
import com.example.core.model.Project
import com.example.data.database.AuraDatabase
import com.example.data.repository.PresetMediaRepository
import com.example.data.repository.ProjectRepository
import com.example.data.repository.StudioPreferencesRepository
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioPrimaryButton
import com.example.ui.components.StudioSecondaryButton
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TimecodeStyle
import kotlinx.coroutines.launch

private enum class ResolutionTier(val label: String, val baseShortPx: Int) {
  HD_720("720p", 720),
  FHD_1080("1080p", 1080),
  QHD_1440("1440p", 1440),
  UHD_4K("4K", 2160)
}

@Composable
fun NewProjectScreen(
  onNavigateBack: () -> Unit,
  onProjectCreated: (Long) -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val repository = remember {
    ProjectRepository(AuraDatabase.getDatabase(context).projectDao())
  }
  val prefsRepo = remember { StudioPreferencesRepository(context) }
  val savedCustomPresets by prefsRepo.customCanvasPresets.collectAsStateWithLifecycle(initialValue = emptyList())

  var projectName by remember { mutableStateOf("Untitled Edit ${(System.currentTimeMillis() % 900) + 100}") }
  var selectedOrientation by remember { mutableStateOf<CanvasOrientation?>(null) } // null = All
  var selectedRatio by remember { mutableStateOf(AspectRatio.RATIO_9_16) }
  var selectedTier by remember { mutableStateOf(ResolutionTier.FHD_1080) }
  var selectedFps by remember { mutableIntStateOf(30) }

  var customWidthText by remember { mutableStateOf("1080") }
  var customHeightText by remember { mutableStateOf("1350") }
  var customPresetName by remember { mutableStateOf("Custom Frame") }

  val customW = (customWidthText.toIntOrNull() ?: 1080).coerceIn(240, 4096)
  val customH = (customHeightText.toIntOrNull() ?: 1350).coerceIn(240, 4096)

  val (resolvedWidth, resolvedHeight) = remember(selectedRatio, selectedTier, customW, customH) {
    if (selectedRatio == AspectRatio.CUSTOM) {
      ((customW / 2) * 2) to ((customH / 2) * 2)
    } else {
      val base = selectedTier.baseShortPx
      if (selectedRatio.widthFactor <= selectedRatio.heightFactor) {
        val w = base
        val h = (((base * selectedRatio.heightFactor) / selectedRatio.widthFactor).toInt() / 2) * 2
        w to h
      } else {
        val h = base
        val w = (((base * selectedRatio.widthFactor) / selectedRatio.heightFactor).toInt() / 2) * 2
        w to h
      }
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(StudioBackground)
      .statusBarsPadding()
      .navigationBarsPadding()
  ) {
    // Top Bar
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
        testTag = "new_project_back_btn"
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column {
        Text(
          text = "New Canvas & Project",
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary
        )
        Text(
          text = "${resolvedWidth} × ${resolvedHeight}px • ${selectedFps} FPS",
          style = TimecodeStyle,
          color = AccentCyan,
          fontSize = 11.sp
        )
      }
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
      StudioSectionHeader(title = "PROJECT NAME")
      Spacer(modifier = Modifier.height(6.dp))
      OutlinedTextField(
        value = projectName,
        onValueChange = { projectName = it },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("new_project_name_field"),
        colors = OutlinedTextFieldDefaults.colors(
          focusedTextColor = TextPrimary,
          unfocusedTextColor = TextPrimary,
          focusedBorderColor = AccentCyan,
          unfocusedBorderColor = StudioCardBorder,
          focusedContainerColor = StudioCard,
          unfocusedContainerColor = StudioCard
        ),
        shape = RoundedCornerShape(12.dp)
      )

      Spacer(modifier = Modifier.height(20.dp))

      // Orientation Filter Tabs
      StudioSectionHeader(title = "CANVAS ORIENTATION & ASPECT RATIO")
      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        val tabs: List<Pair<String, CanvasOrientation?>> = listOf(
          "All Presets" to null,
          "Portrait" to CanvasOrientation.PORTRAIT,
          "Landscape" to CanvasOrientation.LANDSCAPE,
          "Square" to CanvasOrientation.SQUARE,
          "Custom" to CanvasOrientation.CUSTOM
        )
        tabs.forEach { (label, orientation) ->
          val active = selectedOrientation == orientation
          Surface(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .clickable {
                selectedOrientation = orientation
                if (orientation == CanvasOrientation.CUSTOM) {
                  selectedRatio = AspectRatio.CUSTOM
                }
              }
              .testTag("orientation_tab_${label.lowercase().replace(" ", "_")}"),
            shape = RoundedCornerShape(10.dp),
            color = if (active) AccentCyan.copy(alpha = 0.16f) else StudioCard,
            border = BorderStroke(1.dp, if (active) AccentCyan else StudioCardBorder)
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelMedium,
              color = if (active) AccentCyan else TextSecondary,
              fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Saved Custom Canvas Presets (if any)
      if (savedCustomPresets.isNotEmpty()) {
        StudioSectionHeader(title = "SAVED CUSTOM PRESETS")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          savedCustomPresets.forEach { preset ->
            Surface(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                  selectedRatio = AspectRatio.CUSTOM
                  selectedOrientation = CanvasOrientation.CUSTOM
                  customWidthText = preset.width.toString()
                  customHeightText = preset.height.toString()
                  customPresetName = preset.name
                },
              shape = RoundedCornerShape(10.dp),
              color = StudioSurfaceElevated,
              border = BorderStroke(1.dp, StudioCardBorder)
            ) {
              Row(
                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column {
                  Text(preset.name, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                  Text("${preset.width}×${preset.height} (${preset.aspectLabel})", style = MaterialTheme.typography.labelSmall, color = AccentCyan)
                }
                IconButton(
                  onClick = { coroutineScope.launch { prefsRepo.deleteCustomCanvasPreset(preset.id) } },
                  modifier = Modifier.size(28.dp)
                ) {
                  Icon(Icons.Default.Close, contentDescription = "Delete Preset", tint = TextSecondary, modifier = Modifier.size(14.dp))
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(14.dp))
      }

      // Custom Width / Height Builder when CUSTOM selected
      if (selectedRatio == AspectRatio.CUSTOM || selectedOrientation == CanvasOrientation.CUSTOM) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = StudioSurfaceElevated,
          border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text("Custom Canvas Dimensions", style = MaterialTheme.typography.titleMedium, color = AccentCyan)
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedTextField(
                value = customWidthText,
                onValueChange = { customWidthText = it.filter { ch -> ch.isDigit() }.take(4) },
                label = { Text("Width (px)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("custom_canvas_width"),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedTextColor = TextPrimary,
                  unfocusedTextColor = TextPrimary,
                  focusedBorderColor = AccentCyan,
                  unfocusedBorderColor = StudioCardBorder
                )
              )
              OutlinedTextField(
                value = customHeightText,
                onValueChange = { customHeightText = it.filter { ch -> ch.isDigit() }.take(4) },
                label = { Text("Height (px)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("custom_canvas_height"),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedTextColor = TextPrimary,
                  unfocusedTextColor = TextPrimary,
                  focusedBorderColor = AccentCyan,
                  unfocusedBorderColor = StudioCardBorder
                )
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              OutlinedTextField(
                value = customPresetName,
                onValueChange = { customPresetName = it },
                label = { Text("Preset Name") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedTextColor = TextPrimary,
                  unfocusedTextColor = TextPrimary,
                  focusedBorderColor = AccentCyan,
                  unfocusedBorderColor = StudioCardBorder
                )
              )
              StudioSecondaryButton(
                text = "Save Preset",
                icon = Icons.Default.BookmarkAdd,
                accentColor = AccentCyan,
                onClick = {
                  coroutineScope.launch {
                    prefsRepo.saveCustomCanvasPreset(
                      CustomCanvasPreset(
                        name = customPresetName.ifBlank { "${customW}x${customH}" },
                        width = customW,
                        height = customH
                      )
                    )
                  }
                },
                testTag = "save_custom_canvas_btn"
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(14.dp))
      }

      // All Presets Grid / List (all 9 ratios + Custom)
      val visibleRatios = AspectRatio.entries.filter {
        selectedOrientation == null || it.orientation == selectedOrientation
      }
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        visibleRatios.forEach { ratio ->
          val isSelected = ratio == selectedRatio
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .clickable { selectedRatio = ratio }
              .testTag("ratio_card_${ratio.name}"),
            shape = RoundedCornerShape(12.dp),
            color = if (isSelected) StudioSurfaceVariant else StudioCard,
            border = BorderStroke(1.dp, if (isSelected) AccentCyan else StudioCardBorder)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(Color(0xFF0A0C12))
                  .border(1.dp, if (isSelected) AccentCyan else StudioCardBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
              ) {
                Box(
                  modifier = Modifier
                    .size(
                      width = (22 * (ratio.widthFactor / maxOf(ratio.widthFactor, ratio.heightFactor))).dp,
                      height = (22 * (ratio.heightFactor / maxOf(ratio.widthFactor, ratio.heightFactor))).dp
                    )
                    .background(if (isSelected) AccentCyan else TextSecondary.copy(alpha = 0.6f))
                )
              }
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = ratio.label,
                  style = MaterialTheme.typography.titleMedium,
                  color = if (isSelected) AccentCyan else TextPrimary
                )
                Text(
                  text = ratio.platformTag,
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary
                )
              }
              if (isSelected) {
                Icon(Icons.Default.Check, contentDescription = "Selected", tint = AccentCyan, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      // Resolution Tier Selector
      if (selectedRatio != AspectRatio.CUSTOM) {
        StudioSectionHeader(title = "CANVAS RESOLUTION")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          ResolutionTier.entries.forEach { tier ->
            val selected = tier == selectedTier
            Surface(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable { selectedTier = tier }
                .testTag("res_tier_${tier.name}"),
              shape = RoundedCornerShape(10.dp),
              color = if (selected) AccentCyan.copy(alpha = 0.16f) else StudioCard,
              border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
            ) {
              Box(
                modifier = Modifier.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = tier.label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) AccentCyan else TextPrimary
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(20.dp))
      }

      // Target Frame Rate
      StudioSectionHeader(title = "FRAME RATE")
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        listOf(24, 25, 30, 50, 60).forEach { fps ->
          val isSelected = fps == selectedFps
          Surface(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(10.dp))
              .clickable { selectedFps = fps }
              .testTag("fps_option_$fps"),
            shape = RoundedCornerShape(10.dp),
            color = if (isSelected) AccentCyan.copy(alpha = 0.16f) else StudioCard,
            border = BorderStroke(1.dp, if (isSelected) AccentCyan else StudioCardBorder)
          ) {
            Column(
              modifier = Modifier.padding(vertical = 10.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Text(
                text = "$fps",
                style = MaterialTheme.typography.titleMedium,
                color = if (isSelected) AccentCyan else TextPrimary
              )
              Text(
                text = "FPS",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }

    // Bottom Sticky Create CTA
    Surface(
      color = StudioSurfaceElevated,
      border = BorderStroke(1.dp, StudioCardBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        StudioPrimaryButton(
          text = "Create Project (${resolvedWidth}×${resolvedHeight})",
          onClick = {
            coroutineScope.launch {
              val asset = PresetMediaRepository.PRESET_VIDEO_CLIPS.firstOrNull { it.aspectRatio == selectedRatio }
                ?: PresetMediaRepository.PRESET_VIDEO_CLIPS.first()
              val clip = PresetMediaRepository.createVideoClipFromAsset(asset)
              val customLabel = if (selectedRatio == AspectRatio.CUSTOM) {
                CustomCanvasPreset(name = customPresetName, width = resolvedWidth, height = resolvedHeight).aspectLabel
              } else null

              val project = Project(
                name = projectName.ifBlank { "Untitled Project" },
                aspectRatio = selectedRatio,
                resolutionWidth = resolvedWidth,
                resolutionHeight = resolvedHeight,
                customAspectLabel = customLabel,
                targetFps = selectedFps,
                videoClips = listOf(clip)
              )
              val newId = repository.saveProject(project)
              onProjectCreated(newId)
            }
          },
          modifier = Modifier.fillMaxWidth(),
          testTag = "create_project_confirm_btn"
        )
      }
    }
  }
}
