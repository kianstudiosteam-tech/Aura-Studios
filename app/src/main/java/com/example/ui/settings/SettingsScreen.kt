package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.StudioPreferencesRepository
import com.example.data.repository.StudioSettings
import com.example.ui.components.StudioCardItem
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentMint
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
  onNavigateBack: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val prefsRepo = remember { StudioPreferencesRepository(context) }
  val settings by prefsRepo.studioSettings.collectAsStateWithLifecycle(initialValue = StudioSettings())

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(StudioBackground)
      .statusBarsPadding()
      .navigationBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(bottom = 40.dp)
  ) {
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
        testTag = "settings_back_btn"
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "Studio Preferences",
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary
      )
    }

    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
      StudioSectionHeader(title = "RENDER & TIMELINE ENGINE")
      Spacer(modifier = Modifier.height(8.dp))

      StudioCardItem(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
          SettingsToggleRow(
            icon = Icons.Default.Bolt,
            title = "GPU Hardware Acceleration",
            subtitle = "Media3 OpenGL shader composition for preview & export",
            checked = settings.hardwareAcceleration,
            onCheckedChange = {
              scope.launch { prefsRepo.updateSettings(settings.copy(hardwareAcceleration = it)) }
            },
            testTag = "switch_hw_accel"
          )

          SettingsToggleRow(
            icon = Icons.Default.Tune,
            title = "Auto-Save Recovery Engine",
            subtitle = "Persist every timeline edit to Room database",
            checked = settings.autoSaveEnabled,
            onCheckedChange = {
              scope.launch { prefsRepo.updateSettings(settings.copy(autoSaveEnabled = it)) }
            },
            testTag = "switch_auto_save"
          )

          SettingsToggleRow(
            icon = Icons.Default.GridOn,
            title = "Magnetic Timeline Snapping",
            subtitle = "Snap clips, text, and audio edges to playhead by default",
            checked = settings.snapToGridDefault,
            onCheckedChange = {
              scope.launch { prefsRepo.updateSettings(settings.copy(snapToGridDefault = it)) }
            },
            testTag = "switch_snap_default"
          )
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      StudioSectionHeader(title = "DEFAULT EXPORT & PREVIEW QUALITY")
      Spacer(modifier = Modifier.height(8.dp))

      StudioCardItem(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Text("Preview Playback Resolution", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("Proxy 480p", "Studio 720p", "Master 1080p").forEach { q ->
              val selected = settings.previewQuality == q
              Surface(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { scope.launch { prefsRepo.updateSettings(settings.copy(previewQuality = q)) } },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) AccentCyan.copy(alpha = 0.16f) else StudioSurfaceVariant,
                border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
              ) {
                Text(
                  text = q,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (selected) AccentCyan else TextSecondary,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                )
              }
            }
          }

          Text("Default Video Codec", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("H.264 (AVC)", "H.265 (HEVC)").forEach { codec ->
              val selected = settings.defaultVideoCodec == codec
              Surface(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { scope.launch { prefsRepo.updateSettings(settings.copy(defaultVideoCodec = codec)) } },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) AccentCyan.copy(alpha = 0.16f) else StudioSurfaceVariant,
                border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
              ) {
                Text(
                  text = codec,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) AccentCyan else TextSecondary,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      StudioSectionHeader(title = "AI & PRIVACY COMPLIANCE")
      Spacer(modifier = Modifier.height(8.dp))

      StudioCardItem(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text("Firebase AI Logic (Gemini 3.8 Flash)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text("App Check protected cloud inference on free-tier eligible models.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Security, contentDescription = null, tint = AccentMint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text("Zero-Permission Android Photo Picker", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text("Only user-selected media is accessed; microphone is requested only during voiceover.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text("Aura Studio 3.0", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text("Multi-track timeline, 260 OpenGL ES effects across 10 categories, 14-control Color Studio & Media3 MP4 export.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
      Icon(icon, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(22.dp))
      Spacer(modifier = Modifier.width(12.dp))
      Column {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
      }
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color.Black,
        checkedTrackColor = AccentCyan,
        uncheckedThumbColor = TextSecondary,
        uncheckedTrackColor = StudioSurfaceVariant
      )
    )
  }
}
