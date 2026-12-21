package com.example.ui.picker

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.AudioClip
import com.example.core.model.Project
import com.example.core.model.VideoClip
import com.example.data.database.AuraDatabase
import com.example.data.repository.MediaAsset
import com.example.data.repository.PresetMediaRepository
import com.example.data.repository.ProjectRepository
import com.example.engine.AudioEngine
import com.example.engine.StudioMusicTrack
import com.example.engine.VideoEngine
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioPrimaryButton
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentIceBlue
import com.example.ui.theme.AccentMint
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TimecodeStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun MediaPickerScreen(
  projectId: Long,
  onNavigateBack: () -> Unit,
  onNavigateToMarketplace: () -> Unit,
  onMediaAdded: () -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val repository = remember {
    ProjectRepository(AuraDatabase.getDatabase(context).projectDao())
  }

  var currentProject by remember { mutableStateOf<Project?>(null) }
  var selectedTab by remember { mutableIntStateOf(0) } // 0: Video, 1: Music, 2: Sound FX

  val selectedVideoAssets = remember { mutableStateListOf<MediaAsset>() }
  val selectedAudioTracks = remember { mutableStateListOf<StudioMusicTrack>() }

  LaunchedEffect(projectId) {
    currentProject = repository.getProjectById(projectId)
  }

  // Zero-permission System Video Picker with real metadata probing
  val pickMediaLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia()
  ) { uris ->
    if (uris.isNotEmpty() && currentProject != null) {
      coroutineScope.launch {
        val proj = currentProject ?: return@launch
        val newClips = withContext(Dispatchers.IO) {
          uris.mapIndexed { idx, uri ->
            val meta = VideoEngine.probeMediaMetadata(context, uri.toString())
            VideoClip(
              id = UUID.randomUUID().toString(),
              uri = uri.toString(),
              title = "Device Clip ${idx + 1}",
              sourceDurationMs = meta.durationMs,
              trimStartMs = 0L,
              trimEndMs = meta.durationMs
            )
          }
        }
        repository.saveProject(proj.copy(videoClips = proj.videoClips + newClips))
        onMediaAdded()
      }
    }
  }

  // System Audio File Picker
  val pickAudioLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent()
  ) { uri: Uri? ->
    if (uri != null && currentProject != null) {
      coroutineScope.launch {
        val proj = currentProject ?: return@launch
        val durMs = withContext(Dispatchers.IO) {
          val retriever = MediaMetadataRetriever()
          try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 15000L
          } catch (_: Exception) {
            15000L
          } finally {
            try { retriever.release() } catch (_: Exception) {}
          }
        }.coerceAtLeast(1000L)
        val audioClip = AudioClip(
          id = UUID.randomUUID().toString(),
          uri = uri.toString(),
          title = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Audio",
          sourceDurationMs = durMs,
          trimStartMs = 0L,
          trimEndMs = durMs,
          timelineStartMs = 0L
        )
        repository.saveProject(proj.copy(audioClips = proj.audioClips + audioClip))
        onMediaAdded()
      }
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(StudioBackground)
      .statusBarsPadding()
      .navigationBarsPadding()
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Header Bar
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
          testTag = "media_picker_back_btn"
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Media Vault", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
          Text(
            text = "Import into ${currentProject?.name ?: "Timeline"}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .clickable { pickAudioLauncher.launch("audio/*") }
              .testTag("device_audio_picker_btn"),
            shape = RoundedCornerShape(12.dp),
            color = StudioSurfaceVariant,
            border = BorderStroke(1.dp, StudioCardBorder)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(Icons.Default.AudioFile, contentDescription = "Pick Audio", tint = AccentMint, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Audio", style = MaterialTheme.typography.labelSmall, color = AccentMint, fontWeight = FontWeight.Bold)
            }
          }

          Surface(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .clickable {
                pickMediaLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
              }
              .testTag("device_gallery_picker_btn"),
            shape = RoundedCornerShape(12.dp),
            color = StudioSurfaceVariant,
            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f))
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(Icons.Default.FolderOpen, contentDescription = "Pick Video", tint = AccentCyan, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Device", style = MaterialTheme.typography.labelSmall, color = AccentCyan, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // Tabs: Video / Music / Sound FX
      TabRow(
        selectedTabIndex = selectedTab,
        containerColor = StudioBackground,
        contentColor = AccentCyan,
        indicator = { tabPositions ->
          TabRowDefaults.SecondaryIndicator(
            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
            color = AccentCyan
          )
        }
      ) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Videocam, null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Video Clips")
            }
          }
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.MusicNote, null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Music")
            }
          }
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.GraphicEq, null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Sound FX")
            }
          }
        )
      }

      // Marketplace Banner
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 10.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable(onClick = onNavigateToMarketplace),
        shape = RoundedCornerShape(12.dp),
        color = StudioCard,
        border = BorderStroke(1.dp, StudioCardBorder)
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(Icons.Default.DashboardCustomize, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("Explore Templates, LUTs & Overlays", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text("Open Aura Marketplace Vault", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
          }
          Text("Browse", style = MaterialTheme.typography.labelMedium, color = AccentAmber, fontWeight = FontWeight.Bold)
        }
      }

      when (selectedTab) {
        0 -> {
          LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
              .weight(1f)
              .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            items(PresetMediaRepository.PRESET_VIDEO_CLIPS) { asset ->
              val isSelected = selectedVideoAssets.contains(asset)
              VideoAssetPickerCard(
                asset = asset,
                isSelected = isSelected,
                onToggle = {
                  if (isSelected) selectedVideoAssets.remove(asset)
                  else selectedVideoAssets.add(asset)
                }
              )
            }
          }
        }
        1 -> {
          LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            modifier = Modifier
              .weight(1f)
              .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            items(AudioEngine.STOCK_MUSIC_LIBRARY) { track ->
              val isSelected = selectedAudioTracks.contains(track)
              AudioAssetPickerCard(
                track = track,
                isSelected = isSelected,
                onToggle = {
                  if (isSelected) selectedAudioTracks.remove(track)
                  else selectedAudioTracks.add(track)
                }
              )
            }
          }
        }
        else -> {
          LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            modifier = Modifier
              .weight(1f)
              .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            items(AudioEngine.SOUND_EFFECTS_LIBRARY) { track ->
              val isSelected = selectedAudioTracks.contains(track)
              AudioAssetPickerCard(
                track = track,
                isSelected = isSelected,
                onToggle = {
                  if (isSelected) selectedAudioTracks.remove(track)
                  else selectedAudioTracks.add(track)
                }
              )
            }
          }
        }
      }
    }

    val totalSelected = selectedVideoAssets.size + selectedAudioTracks.size
    if (totalSelected > 0) {
      Surface(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .padding(16.dp),
        shape = RoundedCornerShape(18.dp),
        color = StudioCard,
        border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f))
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "$totalSelected item${if (totalSelected > 1) "s" else ""} selected",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
          )
          StudioPrimaryButton(
            text = "Add to Timeline",
            onClick = {
              coroutineScope.launch {
                val proj = currentProject ?: return@launch
                val newClips = selectedVideoAssets.map { PresetMediaRepository.createVideoClipFromAsset(it) }
                val newAudio = selectedAudioTracks.map { track ->
                  AudioClip(
                    id = UUID.randomUUID().toString(),
                    uri = track.uri,
                    title = track.title,
                    sourceDurationMs = track.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = track.durationMs,
                    timelineStartMs = 0L
                  )
                }
                repository.saveProject(
                  proj.copy(
                    videoClips = proj.videoClips + newClips,
                    audioClips = proj.audioClips + newAudio
                  )
                )
                onMediaAdded()
              }
            },
            testTag = "confirm_add_media_btn"
          )
        }
      }
    }
  }
}

@Composable
fun VideoAssetPickerCard(
  asset: MediaAsset,
  isSelected: Boolean,
  onToggle: () -> Unit
) {
  val pColor = try { Color(android.graphics.Color.parseColor(asset.primaryColorHex)) } catch (_: Exception) { AccentCyan }
  val sColor = try { Color(android.graphics.Color.parseColor(asset.secondaryColorHex)) } catch (_: Exception) { AccentIceBlue }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onToggle)
      .testTag("media_asset_${asset.id}"),
    shape = RoundedCornerShape(14.dp),
    color = StudioCard,
    border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) AccentCyan else StudioCardBorder)
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(104.dp)
          .background(Brush.linearGradient(listOf(pColor.copy(alpha = 0.55f), sColor.copy(alpha = 0.45f)))),
        contentAlignment = Alignment.Center
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(asset.category, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
          Spacer(modifier = Modifier.height(4.dp))
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(Color.Black.copy(alpha = 0.65f))
              .padding(horizontal = 6.dp, vertical = 2.dp)
          ) {
            Text(VideoEngine.formatDurationFriendly(asset.durationMs), style = TimecodeStyle, color = AccentCyan, fontSize = 10.sp)
          }
        }
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(8.dp)
            .size(22.dp)
            .clip(CircleShape)
            .background(if (isSelected) AccentCyan else Color.Black.copy(alpha = 0.5f))
            .border(1.dp, if (isSelected) AccentCyan else Color.White, CircleShape),
          contentAlignment = Alignment.Center
        ) {
          if (isSelected) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
          }
        }
      }
      Column(modifier = Modifier.padding(10.dp)) {
        Text(asset.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(asset.aspectRatio.label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
      }
    }
  }
}

@Composable
fun AudioAssetPickerCard(
  track: StudioMusicTrack,
  isSelected: Boolean,
  onToggle: () -> Unit
) {
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onToggle)
      .testTag("audio_track_${track.id}"),
    shape = RoundedCornerShape(12.dp),
    color = StudioCard,
    border = BorderStroke(1.dp, if (isSelected) AccentCyan else StudioCardBorder)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(if (isSelected) AccentCyan.copy(alpha = 0.2f) else StudioSurfaceVariant),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = if (track.isSfx) Icons.Default.GraphicEq else Icons.Default.MusicNote,
          contentDescription = null,
          tint = if (isSelected) AccentCyan else TextSecondary,
          modifier = Modifier.size(18.dp)
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(track.title, style = MaterialTheme.typography.titleMedium, color = if (isSelected) AccentCyan else TextPrimary)
        Text(
          text = if (track.bpm > 0) "${track.genre} • ${track.bpm} BPM • ${VideoEngine.formatDurationFriendly(track.durationMs)}"
          else "${track.genre} • ${VideoEngine.formatDurationFriendly(track.durationMs)}",
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary
        )
      }
      Box(
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .background(if (isSelected) AccentCyan else Color.Transparent)
          .border(1.dp, if (isSelected) AccentCyan else StudioCardBorder, CircleShape),
        contentAlignment = Alignment.Center
      ) {
        if (isSelected) {
          Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
        }
      }
    }
  }
}
