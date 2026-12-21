package com.example.ui.editor.panels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.ColorGrading
import com.example.core.model.FilterType
import com.example.core.model.VideoClip
import com.example.data.repository.SavedColorPreset
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentMagenta
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ColorStudioPanel(
  selectedClip: VideoClip?,
  customPresets: List<SavedColorPreset>,
  beforeAfterActive: Boolean,
  onFilterSelected: (FilterType) -> Unit,
  onGradingChanged: (ColorGrading) -> Unit,
  onResetGrading: () -> Unit,
  onToggleCompare: () -> Unit,
  onSavePreset: (String) -> Unit
) {
  if (selectedClip == null) {
    Text("Select a video clip to grade colors", color = TextSecondary, modifier = Modifier.padding(16.dp))
    return
  }

  var activeTab by remember { mutableIntStateOf(0) } // 0: LUTs, 1: Light, 2: Color, 3: Curves & Wheels
  var grading by remember(selectedClip.id, selectedClip.colorGrading) {
    mutableStateOf(selectedClip.resolvedColorGrading())
  }

  fun update(next: ColorGrading) {
    grading = next
    onGradingChanged(next)
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(max = 275.dp)
      .verticalScroll(rememberScrollState())
      .padding(14.dp)
      .testTag("panel_filters")
  ) {
    // Top Header + Reset / Compare / Save Preset
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("COLOR STUDIO", style = MaterialTheme.typography.labelMedium, color = AccentAmber)
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SmallToolChip(
          icon = Icons.Default.Compare,
          label = if (beforeAfterActive) "Raw" else "Compare",
          active = beforeAfterActive,
          onClick = onToggleCompare
        )
        SmallToolChip(
          icon = Icons.Default.BookmarkAdd,
          label = "Save Look",
          active = false,
          onClick = { onSavePreset("Look ${(customPresets.size + 1)}") }
        )
        SmallToolChip(
          icon = Icons.Default.RestartAlt,
          label = "Reset",
          active = false,
          onClick = {
            grading = ColorGrading()
            onResetGrading()
          }
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Sub-tabs
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      listOf("LUT Presets", "Light & Tone", "Color & Detail", "Curves & Wheels").forEachIndexed { idx, title ->
        val selected = activeTab == idx
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { activeTab = idx }
            .testTag("color_tab_$idx"),
          shape = RoundedCornerShape(8.dp),
          color = if (selected) AccentAmber.copy(alpha = 0.18f) else StudioSurfaceElevated,
          border = BorderStroke(1.dp, if (selected) AccentAmber else StudioCardBorder)
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) AccentAmber else TextSecondary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    when (activeTab) {
      0 -> {
        LazyRow(
          contentPadding = PaddingValues(end = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(FilterType.entries) { filter ->
            val selected = selectedClip.filterType == filter
            Surface(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onFilterSelected(filter) }
                .testTag("filter_preset_${filter.name}"),
              shape = RoundedCornerShape(10.dp),
              color = if (selected) StudioSurfaceVariant else StudioCard,
              border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
            ) {
              Column(
                modifier = Modifier.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                      Brush.linearGradient(
                        when (filter) {
                          FilterType.CYBERPUNK -> listOf(Color(0xFF22D3EE), Color(0xFF7C3AED))
                          FilterType.CINEMATIC_TEAL -> listOf(Color(0xFF0F766E), Color(0xFFF59E0B))
                          FilterType.NOIR -> listOf(Color(0xFF94A3B8), Color(0xFF1E293B))
                          FilterType.WARM_SUNSET -> listOf(Color(0xFFF59E0B), Color(0xFFDC2626))
                          FilterType.EMERALD -> listOf(Color(0xFF10B981), Color(0xFF064E3B))
                          FilterType.KODAK_PORTRA -> listOf(Color(0xFFFBBF24), Color(0xFF78350F))
                          FilterType.BLEACH_BYPASS -> listOf(Color(0xFF64748B), Color(0xFF0F172A))
                          else -> listOf(AccentBlue, StudioSurfaceElevated)
                        }
                      )
                    )
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(filter.displayName, style = MaterialTheme.typography.labelSmall, color = if (selected) AccentCyan else TextPrimary)
              }
            }
          }
        }

        if (customPresets.isNotEmpty()) {
          Spacer(modifier = Modifier.height(10.dp))
          Text("SAVED CUSTOM PRESETS", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            customPresets.forEach { preset ->
              Surface(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { update(preset.grading) },
                shape = RoundedCornerShape(8.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.5f))
              ) {
                Text(preset.name, style = MaterialTheme.typography.labelSmall, color = AccentAmber, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
              }
            }
          }
        }
      }

      1 -> {
        PanelSlider("Exposure", grading.exposure, -1f..1f, AccentAmber) { update(grading.copy(exposure = it)) }
        PanelSlider("Brightness", grading.brightness, -1f..1f, AccentAmber) { update(grading.copy(brightness = it)) }
        PanelSlider("Contrast", grading.contrast, 0.5f..2f, AccentAmber) { update(grading.copy(contrast = it)) }
        PanelSlider("Highlights", grading.highlights, -1f..1f, AccentAmber) { update(grading.copy(highlights = it)) }
        PanelSlider("Shadows", grading.shadows, -1f..1f, AccentAmber) { update(grading.copy(shadows = it)) }
        PanelSlider("Whites", grading.whites, -1f..1f, AccentAmber) { update(grading.copy(whites = it)) }
        PanelSlider("Blacks", grading.blacks, -1f..1f, AccentAmber) { update(grading.copy(blacks = it)) }
      }

      2 -> {
        PanelSlider("Saturation", grading.saturation, 0f..2f, AccentCyan) { update(grading.copy(saturation = it)) }
        PanelSlider("Vibrance", grading.vibrance, -1f..1f, AccentCyan) { update(grading.copy(vibrance = it)) }
        PanelSlider("Temperature", grading.temperature, -1f..1f, AccentAmber) { update(grading.copy(temperature = it)) }
        PanelSlider("Tint", grading.tint, -1f..1f, AccentMagenta) { update(grading.copy(tint = it)) }
        PanelSlider("Hue Shift", grading.hue, -180f..180f, AccentBlue) { update(grading.copy(hue = it)) }
        PanelSlider("Sharpening", grading.sharpening, 0f..1f, AccentCyan) { update(grading.copy(sharpening = it)) }
        PanelSlider("Vignette", grading.vignette, 0f..1f, TextPrimary) { update(grading.copy(vignette = it)) }
      }

      3 -> {
        // Tone Curve Preview Canvas + Curve Sliders + Lift / Gamma / Gain Wheels
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFF07090E),
          border = BorderStroke(1.dp, StudioCardBorder),
          modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
        ) {
          Canvas(modifier = Modifier.fillMaxWidth().height(92.dp).padding(8.dp)) {
            drawLine(
              color = Color(0xFF1E293B),
              start = Offset(0f, size.height),
              end = Offset(size.width, 0f),
              strokeWidth = 2f
            )
            val p0 = Offset(0f, size.height)
            val p1 = Offset(size.width * 0.28f, size.height * (1f - grading.curveShadows.coerceIn(0f, 1f)))
            val p2 = Offset(size.width * 0.5f, size.height * (1f - grading.curveMidtones.coerceIn(0f, 1f)))
            val p3 = Offset(size.width * 0.75f, size.height * (1f - grading.curveHighlights.coerceIn(0f, 1f)))
            val p4 = Offset(size.width, 0f)

            val path = Path().apply {
              moveTo(p0.x, p0.y)
              lineTo(p1.x, p1.y)
              lineTo(p2.x, p2.y)
              lineTo(p3.x, p3.y)
              lineTo(p4.x, p4.y)
            }
            drawPath(path, color = AccentCyan, style = Stroke(width = 3.5f))
            listOf(p1, p2, p3).forEach { pt ->
              drawCircle(AccentAmber, radius = 6f, center = pt)
            }
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        PanelSlider("Curve Shadows", grading.curveShadows, 0.05f..0.6f, AccentCyan) { update(grading.copy(curveShadows = it)) }
        PanelSlider("Curve Midtones", grading.curveMidtones, 0.2f..0.85f, AccentCyan) { update(grading.copy(curveMidtones = it)) }
        PanelSlider("Curve Highlights", grading.curveHighlights, 0.4f..0.95f, AccentCyan) { update(grading.copy(curveHighlights = it)) }
        PanelSlider("Lift Wheel (Shadows)", grading.liftOffset, -1f..1f, AccentBlue) { update(grading.copy(liftOffset = it)) }
        PanelSlider("Gamma Wheel (Midtones)", grading.gammaOffset, -1f..1f, AccentAmber) { update(grading.copy(gammaOffset = it)) }
        PanelSlider("Gain Wheel (Highlights)", grading.gainOffset, -1f..1f, AccentMagenta) { update(grading.copy(gainOffset = it)) }
      }
    }
  }
}

@Composable
private fun SmallToolChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit
) {
  Surface(
    modifier = Modifier
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(8.dp),
    color = if (active) AccentCyan.copy(alpha = 0.2f) else StudioSurfaceElevated,
    border = BorderStroke(1.dp, if (active) AccentCyan else StudioCardBorder)
  ) {
    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      Icon(icon, contentDescription = label, tint = if (active) AccentCyan else TextSecondary, modifier = Modifier.size(13.dp))
      Spacer(modifier = Modifier.width(4.dp))
      Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) AccentCyan else TextPrimary, fontSize = 10.sp)
    }
  }
}
