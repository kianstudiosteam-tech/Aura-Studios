package com.example.ui.editor.panels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.FilterType
import com.example.engine.VideoEngine
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioPrimaryButton
import com.example.ui.components.StudioSecondaryButton
import com.example.ui.editor.AiStudioUiState
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentMint
import com.example.ui.theme.AccentRed
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AiStudioPanel(
  aiState: AiStudioUiState,
  onGenerateSubtitles: (script: String, style: String) -> Unit,
  onAnalyzeScenes: () -> Unit,
  onSmartCrop: () -> Unit,
  onAskDirector: (String) -> Unit,
  onAnalyzeAudioStream: () -> Unit,
  onApplySilenceTrim: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onApplyRecommendedFilter: (FilterType) -> Unit
) {
  var scriptInput by remember { mutableStateOf("") }
  var selectedCaptionStyle by remember { mutableStateOf("Cyber Cyan") }
  var directorQuestion by remember { mutableStateOf("How should I pace transitions and grade color for this timeline?") }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(max = 310.dp)
      .verticalScroll(rememberScrollState())
      .padding(14.dp)
      .testTag("panel_ai_studio"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("AI CREATIVE STUDIO", style = MaterialTheme.typography.labelMedium, color = AccentBlue)
      }
      StudioBadge(text = "GEMINI 3.8 FLASH", color = AccentCyan)
    }

    // 1. Auto Subtitles
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = StudioSurfaceElevated,
      border = BorderStroke(1.dp, StudioCardBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Automatic Subtitles & Caption Styling", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        OutlinedTextField(
          value = scriptInput,
          onValueChange = { scriptInput = it },
          placeholder = { Text("Optional transcript or topic (leave blank to analyze frames)...", color = TextSecondary) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = AccentCyan,
            unfocusedBorderColor = StudioCardBorder
          )
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          listOf("Cyber Cyan", "Cinema Amber", "Studio White", "Bold Pill").forEach { style ->
            val selected = selectedCaptionStyle == style
            Surface(
              modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { selectedCaptionStyle = style },
              shape = RoundedCornerShape(8.dp),
              color = if (selected) AccentCyan.copy(alpha = 0.18f) else StudioCard,
              border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
            ) {
              Text(style, style = MaterialTheme.typography.labelSmall, color = if (selected) AccentCyan else TextSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
            }
          }
        }
        StudioPrimaryButton(
          text = if (aiState.isLoadingCaptions) "Generating Captions..." else "Generate Timed Captions",
          icon = Icons.Default.Subtitles,
          enabled = !aiState.isLoadingCaptions,
          onClick = { onGenerateSubtitles(scriptInput, selectedCaptionStyle) },
          modifier = Modifier.fillMaxWidth(),
          testTag = "ai_auto_subtitles_btn"
        )
        if (aiState.isLoadingCaptions) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AccentCyan)
        }
        aiState.captionStatus?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = AccentMint) }
        aiState.captionError?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = AccentRed) }
      }
    }

    // 2. Scene Detection & Smart Crop
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      StudioSecondaryButton(
        text = if (aiState.isAnalyzingScenes) "Analyzing..." else "Scene Cuts",
        icon = Icons.Default.MovieFilter,
        accentColor = AccentAmber,
        onClick = { if (!aiState.isAnalyzingScenes) onAnalyzeScenes() },
        modifier = Modifier.weight(1f),
        testTag = "ai_scene_analyze_btn"
      )
      StudioSecondaryButton(
        text = if (aiState.isSmartCropping) "Framing..." else "Smart Crop",
        icon = Icons.Default.CropFree,
        accentColor = AccentCyan,
        onClick = { if (!aiState.isSmartCropping) onSmartCrop() },
        modifier = Modifier.weight(1f),
        testTag = "ai_smart_crop_btn"
      )
    }

    aiState.sceneError?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = AccentRed) }
    aiState.smartCropError?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = AccentRed) }

    aiState.smartCropResult?.let { crop ->
      Surface(shape = RoundedCornerShape(10.dp), color = StudioCard, border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.4f))) {
        Text(
          text = "Smart Crop Applied (${String.format("%.2fx", crop.scale)}): ${crop.rationale}",
          style = MaterialTheme.typography.labelSmall,
          color = AccentCyan,
          modifier = Modifier.padding(10.dp)
        )
      }
    }

    aiState.sceneResult?.let { result ->
      Surface(shape = RoundedCornerShape(12.dp), color = StudioCard, border = BorderStroke(1.dp, StudioCardBorder)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(result.summary, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
          val matchedFilter = FilterType.entries.firstOrNull { it.name == result.recommendedFilter }
          if (matchedFilter != null) {
            Surface(
              modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onApplyRecommendedFilter(matchedFilter) },
              shape = RoundedCornerShape(8.dp),
              color = AccentAmber.copy(alpha = 0.18f),
              border = BorderStroke(1.dp, AccentAmber)
            ) {
              Text(
                text = "Apply Recommended LUT: ${matchedFilter.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = AccentAmber,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
              )
            }
          }
          result.detectedScenes.forEach { cut ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .clickable { onSeekTo(cut.timestampMs) }
                .padding(vertical = 3.dp),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(VideoEngine.formatTimecode(cut.timestampMs), style = MaterialTheme.typography.labelSmall, color = AccentCyan)
              Text(cut.reason, style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(1f).padding(start = 8.dp))
            }
          }
          result.editingSuggestions.forEach { tip ->
            Text("• $tip", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
          }
        }
      }
    }

    // 3. Real On-Device PCM Audio Silence & Beat Analysis
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = StudioSurfaceElevated,
      border = BorderStroke(1.dp, StudioCardBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StudioSecondaryButton(
          text = if (aiState.isAnalyzingAudio) "Scanning Audio Stream..." else "On-Device Silence & Beat Scan",
          icon = Icons.Default.GraphicEq,
          accentColor = AccentMint,
          onClick = onAnalyzeAudioStream,
          modifier = Modifier.fillMaxWidth(),
          testTag = "ai_silence_removal_btn"
        )
        aiState.audioAnalysis?.let { analysis ->
          Text(analysis.message, style = MaterialTheme.typography.labelSmall, color = if (analysis.analyzedRealStream) AccentMint else TextSecondary)
          if (analysis.silences.isNotEmpty()) {
            StudioPrimaryButton(
              text = "Trim Leading Silence (${analysis.silences.first().durationMs}ms)",
              accentColor = AccentMint,
              onClick = onApplySilenceTrim,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }
    }

    // 4. Streaming AI Post-Production Director
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = StudioSurfaceElevated,
      border = BorderStroke(1.dp, StudioCardBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("AI Director Assistant (Streaming)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        OutlinedTextField(
          value = directorQuestion,
          onValueChange = { directorQuestion = it },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = AccentBlue,
            unfocusedBorderColor = StudioCardBorder
          )
        )
        StudioPrimaryButton(
          text = if (aiState.isStreamingDirector) "Streaming Advice..." else "Ask AI Director",
          icon = Icons.Default.Send,
          accentColor = AccentBlue,
          enabled = !aiState.isStreamingDirector,
          onClick = { onAskDirector(directorQuestion) },
          modifier = Modifier.fillMaxWidth(),
          testTag = "ai_director_send_btn"
        )
        if (aiState.directorAdvice.isNotBlank()) {
          Text(aiState.directorAdvice, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
        aiState.directorError?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = AccentRed) }
      }
    }
  }
}
