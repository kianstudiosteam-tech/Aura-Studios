package com.example.ui.editor.panels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.SpeedCurveType
import com.example.core.model.TransitionType
import com.example.core.model.VideoClip
import com.example.engine.VideoEngine
import com.example.ui.components.StudioPrimaryButton
import com.example.ui.components.StudioSecondaryButton
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentMagenta
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TimecodeStyle

@Composable
fun TrimSplitPanel(
  selectedClip: VideoClip?,
  selectedIndex: Int,
  totalClips: Int,
  playheadMs: Long,
  onSplit: () -> Unit,
  onMergeNext: () -> Unit,
  onFreezeFrame: () -> Unit,
  onToggleReverse: () -> Unit,
  onMoveClip: (Int, Int) -> Unit,
  onTrimStart: (Long) -> Unit,
  onTrimEnd: (Long) -> Unit
) {
  if (selectedClip == null) {
    Text("Select a video clip to edit", color = TextSecondary, modifier = Modifier.padding(16.dp))
    return
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(max = 260.dp)
      .verticalScroll(rememberScrollState())
      .padding(14.dp)
      .testTag("panel_trim_split")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("TRIM, SPLIT & SEQUENCE", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      Text(
        text = "${VideoEngine.formatDurationFriendly(selectedClip.effectiveDurationMs)} • ${VideoEngine.formatTimecode(playheadMs)}",
        style = TimecodeStyle,
        color = AccentCyan,
        fontSize = 11.sp
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      StudioPrimaryButton(
        text = "Split",
        icon = Icons.Default.ContentCut,
        onClick = onSplit,
        modifier = Modifier.weight(1f),
        testTag = "split_clip_btn"
      )
      StudioSecondaryButton(
        text = "Freeze",
        icon = Icons.Default.AcUnit,
        accentColor = AccentCyan,
        onClick = onFreezeFrame,
        modifier = Modifier.weight(1f),
        testTag = "freeze_frame_btn"
      )
      StudioSecondaryButton(
        text = "Merge",
        icon = Icons.Default.Merge,
        onClick = onMergeNext,
        modifier = Modifier.weight(1f),
        testTag = "merge_clip_btn"
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      StudioSecondaryButton(
        text = if (selectedClip.isReversed) "Reversed ON" else "Reverse",
        icon = Icons.Default.SwapHoriz,
        accentColor = if (selectedClip.isReversed) AccentAmber else TextPrimary,
        onClick = onToggleReverse,
        modifier = Modifier.weight(1f),
        testTag = "reverse_clip_btn"
      )
      StudioSecondaryButton(
        text = "Move Left",
        icon = Icons.AutoMirrored.Filled.ArrowBack,
        onClick = { if (selectedIndex > 0) onMoveClip(selectedIndex, selectedIndex - 1) },
        modifier = Modifier.weight(1f)
      )
      StudioSecondaryButton(
        text = "Move Right",
        icon = Icons.AutoMirrored.Filled.ArrowForward,
        onClick = { if (selectedIndex in 0 until totalClips - 1) onMoveClip(selectedIndex, selectedIndex + 1) },
        modifier = Modifier.weight(1f)
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    var startSlider by remember(selectedClip.id, selectedClip.trimStartMs) { mutableFloatStateOf(selectedClip.trimStartMs.toFloat()) }
    Text("In Point: ${VideoEngine.formatDurationFriendly(startSlider.toLong())}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    Slider(
      value = startSlider,
      onValueChange = { startSlider = it },
      onValueChangeFinished = { onTrimStart(startSlider.toLong()) },
      valueRange = 0f..(selectedClip.trimEndMs - 300L).coerceAtLeast(300L).toFloat(),
      colors = SliderDefaults.colors(thumbColor = AccentCyan, activeTrackColor = AccentCyan)
    )

    var endSlider by remember(selectedClip.id, selectedClip.trimEndMs) { mutableFloatStateOf(selectedClip.trimEndMs.toFloat()) }
    Text("Out Point: ${VideoEngine.formatDurationFriendly(endSlider.toLong())}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    Slider(
      value = endSlider,
      onValueChange = { endSlider = it },
      onValueChangeFinished = { onTrimEnd(endSlider.toLong()) },
      valueRange = (selectedClip.trimStartMs + 300L).toFloat()..selectedClip.sourceDurationMs.coerceAtLeast(600L).toFloat(),
      colors = SliderDefaults.colors(thumbColor = AccentMagenta, activeTrackColor = AccentMagenta)
    )
  }
}

@Composable
fun TransformKeyframePanel(
  selectedClip: VideoClip?,
  onRotate90: () -> Unit,
  onTransformChanged: (scale: Float, offsetX: Float, offsetY: Float, opacity: Float) -> Unit,
  onCropChanged: (left: Float, top: Float, right: Float, bottom: Float) -> Unit,
  onAddKeyframe: () -> Unit,
  onClearKeyframes: () -> Unit
) {
  if (selectedClip == null) {
    Text("Select a video clip to transform or crop", color = TextSecondary, modifier = Modifier.padding(16.dp))
    return
  }

  var scale by remember(selectedClip.id, selectedClip.scale) { mutableFloatStateOf(selectedClip.scale) }
  var offsetX by remember(selectedClip.id, selectedClip.offsetX) { mutableFloatStateOf(selectedClip.offsetX) }
  var offsetY by remember(selectedClip.id, selectedClip.offsetY) { mutableFloatStateOf(selectedClip.offsetY) }
  var opacity by remember(selectedClip.id, selectedClip.opacity) { mutableFloatStateOf(selectedClip.opacity) }
  var cropInset by remember(selectedClip.id, selectedClip.cropLeft) { mutableFloatStateOf(selectedClip.cropLeft) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(max = 260.dp)
      .verticalScroll(rememberScrollState())
      .padding(14.dp)
      .testTag("panel_transform")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("CROP, ROTATE, RESIZE & KEYFRAMES", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      Text("${selectedClip.rotationDegrees}° • ${selectedClip.keyframes.size} KF", style = TimecodeStyle, color = AccentAmber, fontSize = 11.sp)
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      StudioSecondaryButton(
        text = "Rotate +90°",
        icon = Icons.Default.RotateRight,
        onClick = onRotate90,
        modifier = Modifier.weight(1f),
        testTag = "rotate_90_btn"
      )
      StudioPrimaryButton(
        text = "Add Keyframe",
        icon = Icons.Default.Diamond,
        accentColor = AccentAmber,
        onClick = onAddKeyframe,
        modifier = Modifier.weight(1f),
        testTag = "add_keyframe_btn"
      )
      if (selectedClip.keyframes.isNotEmpty()) {
        StudioSecondaryButton(
          text = "Clear KF",
          onClick = onClearKeyframes,
          modifier = Modifier.weight(0.8f)
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    PanelSlider("Scale (${String.format("%.2fx", scale)})", scale, 0.5f..2.5f) {
      scale = it; onTransformChanged(scale, offsetX, offsetY, opacity)
    }
    PanelSlider("Crop Inset (${(cropInset * 100).toInt()}%)", cropInset, 0f..0.35f) {
      cropInset = it; onCropChanged(it, it, 1f - it, 1f - it)
    }
    PanelSlider("Position X", offsetX, -0.4f..0.4f) {
      offsetX = it; onTransformChanged(scale, offsetX, offsetY, opacity)
    }
    PanelSlider("Position Y", offsetY, -0.4f..0.4f) {
      offsetY = it; onTransformChanged(scale, offsetX, offsetY, opacity)
    }
    PanelSlider("Opacity (${(opacity * 100).toInt()}%)", opacity, 0.1f..1f) {
      opacity = it; onTransformChanged(scale, offsetX, offsetY, opacity)
    }
  }
}

@Composable
fun SpeedPanel(
  currentSpeed: Float,
  currentCurve: SpeedCurveType,
  onSpeedSelected: (Float) -> Unit,
  onCurveSelected: (SpeedCurveType) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(14.dp)
      .testTag("panel_speed")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Speed, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("SPEED & RAMP CURVES", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      }
      Text("${String.format("%.2f", currentSpeed)}x", style = TimecodeStyle, color = AccentCyan)
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f).forEach { sp ->
        val selected = kotlin.math.abs(currentSpeed - sp) < 0.05f
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onSpeedSelected(sp) }
            .testTag("speed_preset_${sp}"),
          shape = RoundedCornerShape(10.dp),
          color = if (selected) AccentCyan else StudioSurfaceElevated,
          border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
        ) {
          Text(
            text = "${sp}x",
            color = if (selected) Color.Black else TextPrimary,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text("SPEED CURVE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    Spacer(modifier = Modifier.height(6.dp))

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      SpeedCurveType.entries.forEach { curve ->
        val selected = curve == currentCurve
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCurveSelected(curve) }
            .testTag("speed_curve_${curve.name}"),
          shape = RoundedCornerShape(10.dp),
          color = if (selected) AccentAmber.copy(alpha = 0.2f) else StudioCard,
          border = BorderStroke(1.dp, if (selected) AccentAmber else StudioCardBorder)
        ) {
          Text(
            text = curve.displayName,
            color = if (selected) AccentAmber else TextPrimary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
          )
        }
      }
    }
  }
}

@Composable
fun TransitionsPanel(
  selectedClip: VideoClip?,
  onTransitionSelected: (TransitionType) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(14.dp)
      .testTag("panel_transitions")
  ) {
    Text("CLIP TRANSITIONS", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    Spacer(modifier = Modifier.height(10.dp))
    LazyRow(
      contentPadding = PaddingValues(end = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      items(TransitionType.entries) { type ->
        val selected = selectedClip?.transitionType == type
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onTransitionSelected(type) }
            .testTag("transition_preset_${type.name}"),
          shape = RoundedCornerShape(10.dp),
          color = if (selected) StudioSurfaceVariant else StudioCard,
          border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
        ) {
          Text(
            text = type.displayName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (selected) AccentCyan else TextPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
          )
        }
      }
    }
  }
}

@Composable
internal fun PanelSlider(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  accent: Color = AccentCyan,
  onValueChange: (Float) -> Unit
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
      Text(String.format("%.2f", value), style = TimecodeStyle, color = TextPrimary, fontSize = 10.sp)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = StudioSurfaceVariant)
    )
  }
}
