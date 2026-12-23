package com.example.ui.editor.panels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.TextAlignMode
import com.example.core.model.TextAnimType
import com.example.core.model.TextLayer
import com.example.ui.components.StudioPrimaryButton
import com.example.ui.components.StudioSecondaryButton
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioFontCatalog
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TextStudioPanel(
  selectedTextLayer: TextLayer?,
  onUpdateLayer: (TextLayer) -> Unit,
  onAddTextLayer: (String) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(max = 275.dp)
      .verticalScroll(rememberScrollState())
      .padding(14.dp)
      .testTag("panel_text")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("TYPOGRAPHY & CAPTION STUDIO", style = MaterialTheme.typography.labelMedium, color = AccentCyan)
      StudioSecondaryButton(
        text = "+ New Text",
        accentColor = AccentCyan,
        onClick = { onAddTextLayer("Your text") },
        testTag = "add_text_layer_btn"
      )
    }

    if (selectedTextLayer == null) {
      Spacer(modifier = Modifier.height(10.dp))
      Text("Tap '+ New Text' or select a text block on the timeline to style.", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
      return
    }

    var layer by remember(selectedTextLayer.id, selectedTextLayer) { mutableStateOf(selectedTextLayer) }
    var showAdvanced by remember(selectedTextLayer.id) { mutableStateOf(false) }
    fun commit(next: TextLayer) {
      layer = next
      onUpdateLayer(next)
    }

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
      value = layer.text,
      onValueChange = { commit(layer.copy(text = it)) },
      label = { Text("Caption / Title Text") },
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("text_layer_input"),
      colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedBorderColor = AccentCyan,
        unfocusedBorderColor = StudioCardBorder
      )
    )

    Spacer(modifier = Modifier.height(8.dp))
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .clickable { showAdvanced = !showAdvanced },
      color = StudioSurfaceElevated,
      border = BorderStroke(1.dp, StudioCardBorder),
      shape = RoundedCornerShape(10.dp)
    ) {
      Text(
        if (showAdvanced) "Hide advanced settings" else "More text settings",
        color = AccentCyan,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(12.dp)
      )
    }

    if (showAdvanced) {
    Spacer(modifier = Modifier.height(10.dp))
    Text("FONT FAMILY", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    Spacer(modifier = Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      StudioFontCatalog.fonts.forEachIndexed { idx, fontOpt ->
        val selected = layer.fontFamilyKey == fontOpt.key
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { commit(layer.copy(fontFamilyKey = fontOpt.key, fontIndex = idx)) },
          shape = RoundedCornerShape(8.dp),
          color = if (selected) AccentCyan.copy(alpha = 0.2f) else StudioCard,
          border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
        ) {
          Text(
            text = fontOpt.displayName,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = fontOpt.family),
            color = if (selected) AccentCyan else TextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text("COLOR & PILL STYLE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    Spacer(modifier = Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      listOf("#F8FAFC", "#22D3EE", "#F59E0B", "#F43F5E", "#10B981", "#A855F7").forEach { hex ->
        val c = Color(android.graphics.Color.parseColor(hex))
        val selected = layer.textColorHex.equals(hex, ignoreCase = true)
        Box(
          modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(c)
            .clickable { commit(layer.copy(textColorHex = hex)) }
            .padding(2.dp)
        ) {
          if (selected) {
            Box(modifier = Modifier.size(10.dp).align(Alignment.Center).clip(CircleShape).background(Color.Black))
          }
        }
      }

      Surface(
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable {
            val nextBg = if (layer.backgroundHex == null) "#CC06070B" else null
            commit(layer.copy(backgroundHex = nextBg))
          },
        shape = RoundedCornerShape(8.dp),
        color = if (layer.backgroundHex != null) AccentCyan.copy(alpha = 0.2f) else StudioSurfaceElevated,
        border = BorderStroke(1.dp, if (layer.backgroundHex != null) AccentCyan else StudioCardBorder)
      ) {
        Text("Caption Pill", style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    PanelSlider("Font Size (${layer.fontSizeSp}sp)", layer.fontSizeSp.toFloat(), 14f..54f, AccentCyan) {
      commit(layer.copy(fontSizeSp = it.toInt()))
    }
    PanelSlider("Letter Spacing (${String.format("%.1f", layer.letterSpacingSp)})", layer.letterSpacingSp, 0f..8f, AccentCyan) {
      commit(layer.copy(letterSpacingSp = it))
    }

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      listOf(0.22f to "Top", 0.5f to "Center", 0.8f to "Bottom").forEach { (yPos, label) ->
        val selected = kotlin.math.abs(layer.positionY - yPos) < 0.1f
        Surface(
          modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { commit(layer.copy(positionY = yPos)) },
          shape = RoundedCornerShape(8.dp),
          color = if (selected) AccentAmber.copy(alpha = 0.2f) else StudioCard,
          border = BorderStroke(1.dp, if (selected) AccentAmber else StudioCardBorder)
        ) {
          Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) AccentAmber else TextSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
      }
      TextAlignMode.entries.forEach { align ->
        val selected = layer.alignment == align
        Surface(
          modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { commit(layer.copy(alignment = align)) },
          shape = RoundedCornerShape(8.dp),
          color = if (selected) AccentCyan.copy(alpha = 0.2f) else StudioCard,
          border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
        ) {
          Text(align.displayName, style = MaterialTheme.typography.labelSmall, color = if (selected) AccentCyan else TextSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("Drop Shadow", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
      Switch(
        checked = layer.hasShadow,
        onCheckedChange = { commit(layer.copy(hasShadow = it)) },
        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentCyan)
      )
    }

    Spacer(modifier = Modifier.height(6.dp))
    Text("ANIMATION", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    Spacer(modifier = Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      TextAnimType.entries.forEach { anim ->
        val selected = layer.animationType == anim
        Surface(
          modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { commit(layer.copy(animationType = anim)) },
          shape = RoundedCornerShape(8.dp),
          color = if (selected) AccentCyan.copy(alpha = 0.2f) else StudioSurfaceVariant,
          border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
        ) {
          Text(anim.displayName, style = MaterialTheme.typography.labelSmall, color = if (selected) AccentCyan else TextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
      }
    }
    }
  }
}
