package com.example.ui.editor.panels

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.core.content.ContextCompat
import com.example.core.model.AudioClip
import com.example.engine.AudioEngine
import com.example.engine.VoiceRecorderController
import com.example.ui.components.StudioPrimaryButton
import com.example.ui.components.StudioSecondaryButton
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentMint
import com.example.ui.theme.AccentRed
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.UUID

@Composable
fun AudioStudioPanel(
  selectedAudioClip: AudioClip?,
  onUpdateAudio: (String, (AudioClip) -> AudioClip) -> Unit,
  onAddAudioClip: (AudioClip) -> Unit,
  onExtractFromVideo: () -> Unit,
  onAddMusicClick: () -> Unit,
  onAnalyzeAudio: () -> Unit
) {
  val context = LocalContext.current
  val recorder = remember { VoiceRecorderController(context) }
  var isRecording by remember { mutableStateOf(false) }
  var micLevel by remember { mutableFloatStateOf(0.1f) }
  var recorderError by remember { mutableStateOf<String?>(null) }

  fun beginVoiceRecording() {
    recorderError = null
    recorder.startRecording()
      .onSuccess { isRecording = true }
      .onFailure { recorderError = it.localizedMessage ?: "Failed to start microphone recorder" }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      beginVoiceRecording()
    } else {
      recorderError = "Microphone permission is required to record voiceover."
    }
  }

  LaunchedEffect(isRecording) {
    while (isRecording) {
      micLevel = recorder.currentAmplitudeNormalized()
      delay(100L)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(max = 275.dp)
      .verticalScroll(rememberScrollState())
      .padding(14.dp)
      .testTag("panel_audio")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("AUDIO STUDIO & MIXER", style = MaterialTheme.typography.labelMedium, color = AccentMint)
      Text(selectedAudioClip?.title ?: "No track selected", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Primary Audio Actions: Import Music, Extract from Video, Record Voiceover, Beat/Silence Scan
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      StudioSecondaryButton(
        text = "Music / SFX",
        icon = Icons.Default.MusicNote,
        accentColor = AccentMint,
        onClick = onAddMusicClick,
        modifier = Modifier.weight(1f),
        testTag = "add_music_btn"
      )
      StudioSecondaryButton(
        text = "Extract Video",
        icon = Icons.Default.AudioFile,
        onClick = onExtractFromVideo,
        modifier = Modifier.weight(1f),
        testTag = "extract_audio_btn"
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      StudioPrimaryButton(
        text = if (isRecording) "Stop Recording" else "Voiceover",
        icon = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
        accentColor = if (isRecording) AccentRed else AccentCyan,
        onClick = {
          if (isRecording) {
            isRecording = false
            recorder.stopRecording()?.let { recordedClip ->
              onAddAudioClip(recordedClip)
            }
          } else {
            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
              PackageManager.PERMISSION_GRANTED
            if (hasPerm) beginVoiceRecording()
            else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
          }
        },
        modifier = Modifier.weight(1f),
        testTag = "voiceover_record_btn"
      )
      StudioSecondaryButton(
        text = "Beat/Silence",
        icon = Icons.Default.GraphicEq,
        accentColor = AccentCyan,
        onClick = onAnalyzeAudio,
        modifier = Modifier.weight(1f),
        testTag = "analyze_audio_btn"
      )
    }

    if (isRecording) {
      Spacer(modifier = Modifier.height(8.dp))
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("LIVE MIC", style = MaterialTheme.typography.labelSmall, color = AccentRed)
        Box(
          modifier = Modifier
            .weight(1f)
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(StudioSurfaceVariant)
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(micLevel)
              .height(8.dp)
              .background(AccentRed)
          )
        }
      }
    }

    if (recorderError != null) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(recorderError!!, style = MaterialTheme.typography.labelSmall, color = AccentRed)
    }

    // Quick SFX Strip
    Spacer(modifier = Modifier.height(10.dp))
    Text("QUICK FOLEY & SFX", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    Spacer(modifier = Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      AudioEngine.SOUND_EFFECTS_LIBRARY.forEach { sfx ->
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable {
              onAddAudioClip(
                AudioClip(
                  id = UUID.randomUUID().toString(),
                  uri = sfx.uri,
                  title = sfx.title,
                  sourceDurationMs = sfx.durationMs,
                  trimEndMs = sfx.durationMs
                )
              )
            },
          shape = RoundedCornerShape(8.dp),
          color = StudioSurfaceElevated,
          border = BorderStroke(1.dp, StudioCardBorder)
        ) {
          Text("+ ${sfx.title}", style = MaterialTheme.typography.labelSmall, color = AccentMint, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
      }
    }

    // Mixer Controls for Selected Audio Clip
    if (selectedAudioClip != null) {
      Spacer(modifier = Modifier.height(12.dp))
      PanelSlider("Volume (${(selectedAudioClip.volume * 100).toInt()}%)", selectedAudioClip.volume, 0f..1.5f, AccentMint) { v ->
        onUpdateAudio(selectedAudioClip.id) { it.copy(volume = v) }
      }
      PanelSlider("Fade In (${selectedAudioClip.fadeInMs}ms)", selectedAudioClip.fadeInMs.toFloat(), 0f..3000f, AccentMint) { v ->
        onUpdateAudio(selectedAudioClip.id) { it.copy(fadeInMs = v.toLong()) }
      }
      PanelSlider("Fade Out (${selectedAudioClip.fadeOutMs}ms)", selectedAudioClip.fadeOutMs.toFloat(), 0f..3000f, AccentMint) { v ->
        onUpdateAudio(selectedAudioClip.id) { it.copy(fadeOutMs = v.toLong()) }
      }
      PanelSlider("EQ Bass (dB)", selectedAudioClip.eqBassDb, -12f..12f, AccentCyan) { v ->
        onUpdateAudio(selectedAudioClip.id) { it.copy(eqBassDb = v) }
      }
      PanelSlider("EQ Mid (dB)", selectedAudioClip.eqMidDb, -12f..12f, AccentCyan) { v ->
        onUpdateAudio(selectedAudioClip.id) { it.copy(eqMidDb = v) }
      }
      PanelSlider("EQ Treble (dB)", selectedAudioClip.eqTrebleDb, -12f..12f, AccentCyan) { v ->
        onUpdateAudio(selectedAudioClip.id) { it.copy(eqTrebleDb = v) }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Vocal Noise Reduction", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        Switch(
          checked = selectedAudioClip.noiseReduction,
          onCheckedChange = { onUpdateAudio(selectedAudioClip.id) { c -> c.copy(noiseReduction = it) } },
          colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentMint)
        )
      }
    }
  }
}
