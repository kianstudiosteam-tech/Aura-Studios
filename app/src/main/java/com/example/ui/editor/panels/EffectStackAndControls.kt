package com.example.ui.editor.panels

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.effects.EffectBlendMode
import com.example.core.effects.EffectCatalog
import com.example.core.effects.EffectParam
import com.example.core.model.VideoEffectItem
import com.example.engine.VideoEngine
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentIceBlue
import com.example.ui.theme.AccentRed
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.TimecodeStyle

private val fxTintPalette = listOf(
  "#22D3EE", "#38BDF8", "#F59E0B", "#F43F5E", "#10B981", "#E2E8F0", "#FB7185"
)

@Composable
fun EffectStackAndControls(
  effects: List<VideoEffectItem>,
  selectedEffectId: String?,
  clipDurationMs: Long,
  playheadLocalMs: Long,
  onSelectEffect: (String) -> Unit,
  onUpdateEffect: (String, (VideoEffectItem) -> VideoEffectItem) -> Unit,
  onReorderEffect: (Int, Int) -> Unit,
  onToggleEnabled: (String) -> Unit,
  onDuplicateEffect: (String) -> Unit,
  onRemoveEffect: (String) -> Unit,
  onAddKeyframe: (String) -> Unit,
  onClearKeyframes: (String) -> Unit,
  onSaveAsCustom: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  var showSaveDialog by remember { mutableStateOf(false) }
  var comboNameInput by remember { mutableStateOf("") }

  if (effects.isEmpty()) {
    Box(
      modifier = modifier
        .fillMaxWidth()
        .padding(20.dp),
      contentAlignment = Alignment.Center
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Effect Stack Empty", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          "Browse 260 effects and tap Apply to stack multiple GPU effects cleanly.",
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary
        )
      }
    }
    return
  }

  val activeItem = effects.find { it.id == selectedEffectId } ?: effects.last()
  val activeDef = remember(activeItem.resolvedEffectId) { EffectCatalog.resolveForItem(activeItem) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
  ) {
    // Top Stack Action Row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "STACKED LAYERS (${effects.size})",
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
        fontWeight = FontWeight.Bold
      )
      Surface(
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable {
            comboNameInput = "${activeDef.name} Mix"
            showSaveDialog = true
          }
          .testTag("fx_save_combo_btn"),
        shape = RoundedCornerShape(8.dp),
        color = AccentCyan.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f))
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(13.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Save Combo", style = MaterialTheme.typography.labelSmall, color = AccentCyan, fontWeight = FontWeight.Bold)
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Stack Layer Rows
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      effects.forEachIndexed { idx, fx ->
        val def = EffectCatalog.resolveForItem(fx)
        val isSelected = fx.id == activeItem.id
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onSelectEffect(fx.id) }
            .testTag("fx_stack_item_${fx.id}"),
          shape = RoundedCornerShape(10.dp),
          color = if (isSelected) StudioSurfaceVariant else StudioCard,
          border = BorderStroke(1.dp, if (isSelected) AccentCyan else StudioCardBorder)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "#${idx + 1}",
              style = TimecodeStyle,
              color = if (isSelected) AccentCyan else TextTertiary,
              fontSize = 10.sp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = fx.customLabel ?: def.name,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (fx.enabled) TextPrimary else TextTertiary,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                if (fx.keyframes.isNotEmpty()) {
                  Spacer(modifier = Modifier.width(4.dp))
                  Icon(Icons.Default.Diamond, contentDescription = "Keyframed", tint = AccentAmber, modifier = Modifier.size(11.dp))
                }
              }
              Text(
                text = "${def.category.displayName} • ${(fx.intensity * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                fontSize = 9.sp
              )
            }

            IconButton(
              onClick = { if (idx > 0) onReorderEffect(idx, idx - 1) },
              enabled = idx > 0,
              modifier = Modifier.size(28.dp)
            ) {
              Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = if (idx > 0) TextSecondary else StudioCardBorder, modifier = Modifier.size(14.dp))
            }
            IconButton(
              onClick = { if (idx < effects.lastIndex) onReorderEffect(idx, idx + 1) },
              enabled = idx < effects.lastIndex,
              modifier = Modifier.size(28.dp)
            ) {
              Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = if (idx < effects.lastIndex) TextSecondary else StudioCardBorder, modifier = Modifier.size(14.dp))
            }
            IconButton(onClick = { onDuplicateEffect(fx.id) }, modifier = Modifier.size(28.dp)) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = AccentIceBlue, modifier = Modifier.size(14.dp))
            }
            Switch(
              checked = fx.enabled,
              onCheckedChange = { onToggleEnabled(fx.id) },
              colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentCyan),
              modifier = Modifier.padding(horizontal = 2.dp)
            )
            IconButton(onClick = { onRemoveEffect(fx.id) }, modifier = Modifier.size(28.dp)) {
              Icon(Icons.Default.Delete, contentDescription = "Remove Effect", tint = AccentRed, modifier = Modifier.size(15.dp))
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Contextual Parameter Controls for Selected Stacked Effect
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = StudioSurfaceElevated,
      border = BorderStroke(1.dp, StudioCardBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "CONTROLS: ${activeDef.name.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = AccentCyan,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = activeDef.status.label,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            fontSize = 9.sp
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        val params = activeDef.supportedParams
        if (EffectParam.INTENSITY in params) {
          PanelSlider("Intensity", activeItem.intensity, 0.05f..1.4f, AccentCyan) { v ->
            onUpdateEffect(activeItem.id) { it.copy(intensity = v) }
          }
        }
        if (EffectParam.OPACITY in params) {
          PanelSlider("Opacity", activeItem.opacity, 0.0f..1.0f, AccentIceBlue) { v ->
            onUpdateEffect(activeItem.id) { it.copy(opacity = v) }
          }
        }
        if (EffectParam.SPEED in params) {
          PanelSlider("Animation Speed", activeItem.speed, 0.2f..3.0f, AccentCyan) { v ->
            onUpdateEffect(activeItem.id) { it.copy(speed = v) }
          }
        }
        if (EffectParam.SCALE in params) {
          PanelSlider("Scale", activeItem.scale, 0.4f..2.5f, AccentIceBlue) { v ->
            onUpdateEffect(activeItem.id) { it.copy(scale = v) }
          }
        }
        if (EffectParam.ROTATION in params) {
          PanelSlider("Rotation (${activeItem.rotation.toInt()}°)", activeItem.rotation, -180f..180f, AccentAmber) { v ->
            onUpdateEffect(activeItem.id) { it.copy(rotation = v) }
          }
        }
        if (EffectParam.BLUR_AMOUNT in params) {
          PanelSlider("Blur Radius", activeItem.blurAmount, 0f..24f, AccentCyan) { v ->
            onUpdateEffect(activeItem.id) { it.copy(blurAmount = v) }
          }
        }
        if (EffectParam.POSITION in params) {
          PanelSlider("Anchor X", activeItem.posX, 0.05f..0.95f, AccentIceBlue) { v ->
            onUpdateEffect(activeItem.id) { it.copy(posX = v) }
          }
          PanelSlider("Anchor Y", activeItem.posY, 0.05f..0.95f, AccentIceBlue) { v ->
            onUpdateEffect(activeItem.id) { it.copy(posY = v) }
          }
        }
        if (EffectParam.DURATION in params) {
          val maxDur = clipDurationMs.coerceAtLeast(1000L).toFloat()
          val durSec = if (activeItem.durationMs <= 0L) "Full Clip" else VideoEngine.formatDurationFriendly(activeItem.durationMs)
          PanelSlider("Duration ($durSec)", activeItem.durationMs.toFloat().coerceIn(0f, maxDur), 0f..maxDur, AccentAmber) { v ->
            onUpdateEffect(activeItem.id) { it.copy(durationMs = if (v < 300f) 0L else v.toLong()) }
          }
        }
        if (EffectParam.COLOR in params) {
          Text("Tint Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
          Spacer(modifier = Modifier.height(4.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fxTintPalette.forEach { hex ->
              val col = try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { AccentCyan }
              val selected = activeItem.colorHex.equals(hex, ignoreCase = true)
              Box(
                modifier = Modifier
                  .size(26.dp)
                  .clip(CircleShape)
                  .background(col)
                  .border(if (selected) 2.5.dp else 1.dp, if (selected) Color.White else StudioCardBorder, CircleShape)
                  .clickable { onUpdateEffect(activeItem.id) { it.copy(colorHex = hex) } }
              )
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
        }
        if (EffectParam.BLEND_MODE in params) {
          Text("Blend Mode", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
          Spacer(modifier = Modifier.height(4.dp))
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            EffectBlendMode.entries.forEach { bm ->
              val sel = activeItem.blendMode == bm
              Surface(
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                  onUpdateEffect(activeItem.id) { it.copy(blendMode = bm) }
                },
                shape = RoundedCornerShape(6.dp),
                color = if (sel) AccentCyan.copy(alpha = 0.18f) else StudioCard,
                border = BorderStroke(1.dp, if (sel) AccentCyan else StudioCardBorder)
              ) {
                Text(
                  text = bm.label,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (sel) AccentCyan else TextSecondary,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
        }

        // Effect Keyframe Timeline Strip
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = StudioCard,
          border = BorderStroke(1.dp, StudioCardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Diamond, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = "FX KEYFRAMES (${activeItem.keyframes.size}) @ ${VideoEngine.formatTimecode(playheadLocalMs)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextPrimary,
                  fontWeight = FontWeight.Bold,
                  fontSize = 10.sp
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onAddKeyframe(activeItem.id) }
                    .testTag("fx_add_keyframe_btn"),
                  shape = RoundedCornerShape(6.dp),
                  color = AccentAmber.copy(alpha = 0.18f),
                  border = BorderStroke(1.dp, AccentAmber)
                ) {
                  Text(
                    text = "+ Keyframe",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentAmber,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                  )
                }
                if (activeItem.keyframes.isNotEmpty()) {
                  Surface(
                    modifier = Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .clickable { onClearKeyframes(activeItem.id) },
                    shape = RoundedCornerShape(6.dp),
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, StudioCardBorder)
                  ) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                  }
                }
              }
            }
            if (activeItem.keyframes.isNotEmpty()) {
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                activeItem.keyframes.forEach { kf ->
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = StudioSurfaceVariant,
                    border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.45f))
                  ) {
                    Text(
                      text = "◆ ${VideoEngine.formatTimecode(kf.localTimeMs)} (${(kf.intensity * 100).toInt()}%)",
                      style = TimecodeStyle,
                      color = AccentAmber,
                      fontSize = 9.sp,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showSaveDialog) {
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      containerColor = StudioSurfaceElevated,
      title = { Text("Save to My Effects", color = TextPrimary, fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = comboNameInput,
          onValueChange = { comboNameInput = it },
          label = { Text("Effect Combo Name") },
          singleLine = true,
          colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = AccentCyan,
            unfocusedBorderColor = StudioCardBorder
          )
        )
      },
      confirmButton = {
        TextButton(onClick = {
          onSaveAsCustom(comboNameInput)
          showSaveDialog = false
        }) { Text("Save", color = AccentCyan, fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { showSaveDialog = false }) { Text("Cancel", color = TextSecondary) }
      }
    )
  }
}
