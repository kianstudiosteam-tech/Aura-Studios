package com.example.ui.editor.panels

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.Project
import com.example.engine.ExportEngine
import com.example.engine.ExportSettings
import com.example.engine.ExportState
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioPrimaryButton
import com.example.ui.components.StudioSecondaryButton
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentMint
import com.example.ui.theme.AccentRed
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TimecodeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBottomSheet(
  project: Project,
  exportState: ExportState,
  onDismiss: () -> Unit,
  onStartExport: (ExportSettings) -> Unit,
  onCancelExport: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val presets = remember(project.resolutionWidth, project.resolutionHeight) {
    ExportSettings.presetsFor(project.resolutionWidth, project.resolutionHeight)
  }
  var selectedPresetIndex by remember { mutableIntStateOf(2.coerceAtMost(presets.lastIndex)) } // 1080p default
  var selectedFps by remember(project.targetFps) { mutableIntStateOf(project.targetFps) }
  var selectedVideoCodec by remember { mutableStateOf("H.264 (AVC)") }
  var selectedAudioCodec by remember { mutableStateOf("AAC-LC") }
  var audioBitrateKbps by remember { mutableIntStateOf(320) }
  var customBitrateMbps by remember(selectedPresetIndex) { mutableFloatStateOf(presets[selectedPresetIndex].bitrateMbps) }

  val basePreset = presets[selectedPresetIndex]
  val currentSetting = basePreset.copy(
    fps = selectedFps,
    bitrateMbps = customBitrateMbps,
    videoCodec = selectedVideoCodec,
    audioCodec = selectedAudioCodec,
    audioBitrateKbps = audioBitrateKbps
  )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = StudioBackground,
    scrimColor = Color.Black.copy(alpha = 0.78f)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp)
        .testTag("export_modal_sheet")
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text("EXPORT CENTER", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
          Text(
            text = "${project.name} • ${project.effectiveAspectLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
          )
        }
        StudioIconButton(icon = Icons.Default.Close, contentDescription = "Close", onClick = onDismiss)
      }

      Spacer(modifier = Modifier.height(14.dp))

      when (exportState) {
        is ExportState.Idle -> {
          Text("RESOLUTION", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
          Spacer(modifier = Modifier.height(6.dp))
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEachIndexed { index, preset ->
              val isSelected = index == selectedPresetIndex
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { selectedPresetIndex = index }
                  .testTag("export_preset_$index"),
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) StudioSurfaceVariant else StudioCard,
                border = BorderStroke(1.dp, if (isSelected) AccentCyan else StudioCardBorder)
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column {
                    Text(preset.resolutionLabel, style = MaterialTheme.typography.titleMedium, color = if (isSelected) AccentCyan else TextPrimary)
                    Text("${preset.width}×${preset.height}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                  }
                  val estMb = ExportEngine.estimateFileSizeMb(project.totalDurationMs / 1000f, preset.bitrateMbps, audioBitrateKbps)
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .background(if (isSelected) AccentCyan.copy(alpha = 0.18f) else StudioSurfaceElevated)
                      .padding(horizontal = 8.dp, vertical = 4.dp)
                  ) {
                    Text(String.format("~%.1f MB", estMb), style = TimecodeStyle, color = if (isSelected) AccentCyan else TextPrimary, fontSize = 11.sp)
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          // Frame Rate
          Text("FRAME RATE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf(24, 25, 30, 50, 60).forEach { fps ->
              val selected = selectedFps == fps
              Surface(
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { selectedFps = fps },
                shape = RoundedCornerShape(8.dp),
                color = if (selected) AccentCyan.copy(alpha = 0.2f) else StudioCard,
                border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
              ) {
                Text("${fps} FPS", style = MaterialTheme.typography.labelSmall, color = if (selected) AccentCyan else TextPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          // Video Codec & Audio Quality
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("H.264 (AVC)", "H.265 (HEVC)").forEach { codec ->
              val selected = selectedVideoCodec == codec
              Surface(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { selectedVideoCodec = codec },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) AccentCyan.copy(alpha = 0.16f) else StudioCard,
                border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
              ) {
                Text(codec, style = MaterialTheme.typography.labelMedium, color = if (selected) AccentCyan else TextPrimary, modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp))
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Video Bitrate", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("${customBitrateMbps.toInt()} Mbps • $selectedAudioCodec ${audioBitrateKbps}k", style = TimecodeStyle, color = AccentCyan, fontSize = 11.sp)
          }
          Slider(
            value = customBitrateMbps,
            onValueChange = { customBitrateMbps = it },
            valueRange = 2f..60f,
            colors = SliderDefaults.colors(thumbColor = AccentCyan, activeTrackColor = AccentCyan)
          )

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("AAC-LC" to 320, "HE-AAC" to 192).forEach { (ac, kbps) ->
              val selected = selectedAudioCodec == ac
              Surface(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable {
                  selectedAudioCodec = ac
                  audioBitrateKbps = kbps
                },
                shape = RoundedCornerShape(8.dp),
                color = if (selected) AccentMint.copy(alpha = 0.16f) else StudioCard,
                border = BorderStroke(1.dp, if (selected) AccentMint else StudioCardBorder)
              ) {
                Text("$ac ($kbps kbps)", style = MaterialTheme.typography.labelSmall, color = if (selected) AccentMint else TextSecondary, modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp))
              }
            }
          }

          Spacer(modifier = Modifier.height(18.dp))

          val finalEst = ExportEngine.estimateFileSizeMb(project.totalDurationMs / 1000f, customBitrateMbps, audioBitrateKbps)
          StudioPrimaryButton(
            text = "Render MP4 (${String.format("~%.1f MB", finalEst)})",
            icon = Icons.Default.Download,
            onClick = { onStartExport(currentSetting) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "start_export_btn"
          )
        }

        is ExportState.Rendering -> {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text("${(exportState.progress * 100).toInt()}%", style = MaterialTheme.typography.displayLarge, color = AccentCyan)
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
              progress = { exportState.progress },
              modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
              color = AccentCyan,
              trackColor = StudioSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(exportState.stage, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(
              text = "Frame ${exportState.currentFrame} / ${exportState.totalFrames} • ~${exportState.estimatedSecondsRemaining}s left",
              style = TimecodeStyle,
              color = TextSecondary,
              fontSize = 11.sp,
              modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            StudioSecondaryButton(
              text = "Cancel Export",
              accentColor = AccentRed,
              onClick = onCancelExport
            )
          }
        }

        is ExportState.Completed -> {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AccentMint, modifier = Modifier.size(52.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text("Export Saved to Device", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text(
              text = "${exportState.fileSizeFormatted} • ${exportState.durationFormatted}",
              style = MaterialTheme.typography.bodyMedium,
              color = AccentCyan,
              modifier = Modifier.padding(top = 4.dp)
            )
            Text(
              text = exportState.galleryUriString?.let { "Saved to Movies/AuraStudio Gallery" } ?: exportState.outputPath,
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
              modifier = Modifier.padding(top = 6.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Button(
                onClick = {
                  val sendIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    val uri = exportState.galleryUriString?.let { android.net.Uri.parse(it) }
                    if (uri != null) {
                      putExtra(Intent.EXTRA_STREAM, uri)
                      type = "video/mp4"
                      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } else {
                      putExtra(Intent.EXTRA_TEXT, "Rendered with Aura Studio: ${project.name}")
                      type = "text/plain"
                    }
                  }
                  context.startActivity(Intent.createChooser(sendIntent, "Share Video"))
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = Color.Black),
                shape = RoundedCornerShape(14.dp)
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share", fontWeight = FontWeight.Bold)
              }
              StudioSecondaryButton(
                text = "Done",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
              )
            }
          }
        }

        is ExportState.Error -> {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = AccentRed, modifier = Modifier.size(44.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(exportState.message, color = AccentRed, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(14.dp))
            StudioSecondaryButton(text = "Back to Settings", onClick = onCancelExport)
          }
        }
      }

      Spacer(modifier = Modifier.height(20.dp))
    }
  }
}
