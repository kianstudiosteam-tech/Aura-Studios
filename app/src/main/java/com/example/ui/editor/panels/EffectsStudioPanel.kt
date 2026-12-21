package com.example.ui.editor.panels

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.effects.EffectCatalog
import com.example.core.effects.SavedCustomEffect
import com.example.core.model.ChromaKeyConfig
import com.example.core.model.MaskType
import com.example.core.model.OverlayItem
import com.example.core.model.OverlayKind
import com.example.core.model.VideoClip
import com.example.core.model.VideoEffectItem
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentIceBlue
import com.example.ui.theme.AccentMint
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun EffectsStudioPanel(
  selectedClip: VideoClip?,
  playheadLocalMs: Long,
  selectedEffectItemId: String?,
  previewingEffect: VideoEffectItem?,
  favoriteEffectIds: Set<String>,
  recentEffectIds: List<String>,
  savedCustomEffects: List<SavedCustomEffect>,
  onPreviewEffect: (String) -> Unit,
  onUpdatePreviewIntensity: (Float) -> Unit,
  onClearPreview: () -> Unit,
  onCommitPreview: () -> Unit,
  onAddEffect: (String) -> Unit,
  onSelectEffectInStack: (String) -> Unit,
  onUpdateEffectInStack: (String, (VideoEffectItem) -> VideoEffectItem) -> Unit,
  onReorderEffect: (Int, Int) -> Unit,
  onToggleEffectEnabled: (String) -> Unit,
  onDuplicateEffect: (String) -> Unit,
  onRemoveEffectFromStack: (String) -> Unit,
  onAddEffectKeyframe: (String) -> Unit,
  onClearEffectKeyframes: (String) -> Unit,
  onToggleFavoriteEffect: (String) -> Unit,
  onSaveStackAsCustom: (String) -> Unit,
  onApplyCustomCombo: (SavedCustomEffect, Boolean) -> Unit,
  onRenameCustomCombo: (String, String) -> Unit,
  onDuplicateCustomCombo: (String) -> Unit,
  onDeleteCustomCombo: (String) -> Unit,
  onSetMask: (MaskType, Float) -> Unit,
  onSetChromaKey: (ChromaKeyConfig) -> Unit,
  onAddOverlay: (OverlayItem) -> Unit
) {
  if (selectedClip == null) {
    Text("Select a video clip to apply effects", color = TextSecondary, modifier = Modifier.padding(16.dp))
    return
  }

  var activeTab by remember { mutableIntStateOf(0) } // 0: Browse 260, 1: Stack, 2: My Effects, 3: Masks, 4: Chroma & PiP
  var showCoverageDialog by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .height(325.dp)
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("panel_effects")
  ) {
    // Header Row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "EFFECTS STUDIO 3.0",
          style = MaterialTheme.typography.labelMedium,
          color = AccentCyan,
          fontWeight = FontWeight.Bold
        )
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { showCoverageDialog = true }
            .testTag("fx_verified_badge"),
          shape = RoundedCornerShape(6.dp),
          color = AccentMint.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, AccentMint.copy(alpha = 0.5f))
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.Verified, contentDescription = null, tint = AccentMint, modifier = Modifier.size(11.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("260 FX Verified", style = MaterialTheme.typography.labelSmall, color = AccentMint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(6.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, StudioCardBorder)
      ) {
        Text(
          text = "${selectedClip.effects.size} active FX",
          style = MaterialTheme.typography.labelSmall,
          color = AccentIceBlue,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
      }
    }

    // Preview-Before-Applying Banner
    if (previewingEffect != null) {
      Spacer(modifier = Modifier.height(6.dp))
      val previewDef = remember(previewingEffect.resolvedEffectId) {
        EffectCatalog.resolveForItem(previewingEffect)
      }
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = StudioSurfaceVariant,
        border = BorderStroke(1.dp, AccentAmber),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("fx_preview_banner")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "LIVE PREVIEW: ${previewDef.name}",
              style = MaterialTheme.typography.labelSmall,
              color = AccentAmber,
              fontWeight = FontWeight.Bold,
              fontSize = 10.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Slider(
              value = previewingEffect.intensity,
              onValueChange = onUpdatePreviewIntensity,
              valueRange = 0.05f..1.4f,
              modifier = Modifier.height(22.dp),
              colors = SliderDefaults.colors(thumbColor = AccentAmber, activeTrackColor = AccentAmber)
            )
          }
          Surface(
            modifier = Modifier
              .clip(RoundedCornerShape(7.dp))
              .clickable(onClick = onCommitPreview)
              .testTag("fx_commit_preview_btn"),
            shape = RoundedCornerShape(7.dp),
            color = AccentCyan
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(Icons.Default.Check, contentDescription = "Apply previewed effect", tint = Color.Black, modifier = Modifier.size(12.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("Apply FX", style = MaterialTheme.typography.labelSmall, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
          }
          Surface(
            modifier = Modifier
              .clip(RoundedCornerShape(7.dp))
              .clickable(onClick = onClearPreview)
              .testTag("fx_cancel_preview_btn"),
            shape = RoundedCornerShape(7.dp),
            color = StudioSurfaceElevated,
            border = BorderStroke(1.dp, StudioCardBorder)
          ) {
            Icon(
              Icons.Default.Close,
              contentDescription = "Cancel preview",
              tint = TextSecondary,
              modifier = Modifier.padding(5.dp).size(13.dp)
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // 5 Primary Tabs
    val tabs = listOf(
      "Browse 260",
      "Stack (${selectedClip.effects.size})",
      "My Effects (${savedCustomEffects.size})",
      "Masks",
      "Chroma & PiP"
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      tabs.forEachIndexed { idx, label ->
        val selected = activeTab == idx
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { activeTab = idx }
            .testTag("fx_tab_$idx"),
          shape = RoundedCornerShape(8.dp),
          color = if (selected) AccentCyan.copy(alpha = 0.18f) else StudioSurfaceElevated,
          border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) AccentCyan else TextSecondary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Bounded Tab Content (no nested verticalScroll around LazyVerticalGrid!)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
    ) {
      when (activeTab) {
        0 -> EffectBrowserView(
          activeClipEffects = selectedClip.effects,
          previewingEffectId = previewingEffect?.resolvedEffectId,
          favoriteIds = favoriteEffectIds,
          recentIds = recentEffectIds,
          onPreviewEffect = onPreviewEffect,
          onApplyEffect = onAddEffect,
          onToggleFavorite = onToggleFavoriteEffect,
          modifier = Modifier.fillMaxSize()
        )

        1 -> EffectStackAndControls(
          effects = selectedClip.effects,
          selectedEffectId = selectedEffectItemId,
          clipDurationMs = selectedClip.effectiveDurationMs,
          playheadLocalMs = playheadLocalMs,
          onSelectEffect = onSelectEffectInStack,
          onUpdateEffect = onUpdateEffectInStack,
          onReorderEffect = onReorderEffect,
          onToggleEnabled = onToggleEffectEnabled,
          onDuplicateEffect = onDuplicateEffect,
          onRemoveEffect = onRemoveEffectFromStack,
          onAddKeyframe = onAddEffectKeyframe,
          onClearKeyframes = onClearEffectKeyframes,
          onSaveAsCustom = onSaveStackAsCustom,
          modifier = Modifier.fillMaxSize()
        )

        2 -> MyEffectsView(
          savedCustomEffects = savedCustomEffects,
          onApplyCombo = onApplyCustomCombo,
          onRenameCombo = onRenameCustomCombo,
          onDuplicateCombo = onDuplicateCustomCombo,
          onDeleteCombo = onDeleteCustomCombo,
          modifier = Modifier.fillMaxSize()
        )

        3 -> Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            MaskType.entries.forEach { mask ->
              val selected = selectedClip.maskType == mask
              Surface(
                modifier = Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { onSetMask(mask, selectedClip.maskFeather) },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) AccentCyan.copy(alpha = 0.2f) else StudioCard,
                border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
              ) {
                Text(
                  text = mask.displayName,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) AccentCyan else TextPrimary,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
          PanelSlider("Mask Feather", selectedClip.maskFeather, 0f..0.6f, AccentCyan) {
            onSetMask(selectedClip.maskType, it)
          }
        }

        4 -> Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
        ) {
          val ck = selectedClip.chromaKey
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text("Green / Blue Screen Chroma Key", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text("Key Color: ${ck.keyColorHex}", style = MaterialTheme.typography.labelSmall, color = AccentMint)
            }
            Switch(
              checked = ck.enabled,
              onCheckedChange = { onSetChromaKey(ck.copy(enabled = it)) },
              colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentMint)
            )
          }
          Spacer(modifier = Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("#00FF00" to "Green Screen", "#0044FF" to "Blue Screen").forEach { (hex, label) ->
              val active = ck.keyColorHex == hex
              Surface(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onSetChromaKey(ck.copy(keyColorHex = hex, enabled = true)) },
                shape = RoundedCornerShape(8.dp),
                color = if (active) AccentMint.copy(alpha = 0.2f) else StudioCard,
                border = BorderStroke(1.dp, if (active) AccentMint else StudioCardBorder)
              ) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
              }
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          PanelSlider("Color Similarity", ck.similarity, 0.05f..0.8f, AccentMint) {
            onSetChromaKey(ck.copy(similarity = it))
          }
          PanelSlider("Edge Smoothness", ck.smoothness, 0f..0.6f, AccentMint) {
            onSetChromaKey(ck.copy(smoothness = it))
          }
          Spacer(modifier = Modifier.height(10.dp))
          Text("ADD STICKERS, MOTION GRAPHICS & PIP", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
          Spacer(modifier = Modifier.height(6.dp))
          val stickers = listOf(
            Triple(OverlayKind.STICKER, "REC Badge", "● REC"),
            Triple(OverlayKind.MOTION_GRAPHIC, "Subscribe Pill", "▶ SUB"),
            Triple(OverlayKind.LIGHT_OVERLAY, "Anamorphic Flare", "✦ FLARE"),
            Triple(OverlayKind.PIP_VIDEO, "PiP Frame Layer", "▣ PiP")
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            stickers.forEach { (kind, label, symbol) ->
              Surface(
                modifier = Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .clickable {
                    onAddOverlay(OverlayItem(kind = kind, label = label, symbolOrUri = symbol, durationMs = 3500L))
                  },
                shape = RoundedCornerShape(10.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.5f))
              ) {
                Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                  Text(symbol, style = MaterialTheme.typography.titleMedium, color = AccentAmber)
                  Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCoverageDialog) {
    EffectsCoverageDialog(onDismiss = { showCoverageDialog = false })
  }
}
