package com.example.ui.home

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.model.FilterType
import com.example.core.model.Project
import com.example.engine.VideoEngine
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCardItem
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioPrimaryButton
import com.example.ui.components.StudioSecondaryButton
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentIceBlue
import com.example.ui.theme.AccentMagenta
import com.example.ui.theme.AccentMint
import com.example.ui.theme.AccentRed
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioHairline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.TimecodeStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class CreativeShortcut(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val accent: Color,
  val actionTag: String,
  val onClick: () -> Unit
)

@Composable
fun HomeScreen(
  viewModel: HomeViewModel,
  onNavigateToNewProject: () -> Unit,
  onNavigateToEditor: (Long, String) -> Unit,
  onNavigateToMarketplace: () -> Unit,
  onNavigateToSettings: () -> Unit
) {
  val projects by viewModel.projects.collectAsStateWithLifecycle()
  val allProjects by viewModel.allProjects.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()
  val favoritesOnly by viewModel.favoritesOnly.collectAsStateWithLifecycle()
  val recentlyDeleted by viewModel.recentlyDeletedProject.collectAsStateWithLifecycle()
  val notifications by viewModel.notifications.collectAsStateWithLifecycle()

  var renamingProject by remember { mutableStateOf<Project?>(null) }
  var renameInput by remember { mutableStateOf("") }
  var deletingProject by remember { mutableStateOf<Project?>(null) }
  var showNotificationsDialog by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }

  // Zero-permission Photo/Video Picker for direct Import Media workflow
  val importMediaLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia()
  ) { uris ->
    if (uris.isNotEmpty()) {
      viewModel.importMediaAsNewProject(uris) { newId ->
        onNavigateToEditor(newId, "NONE")
      }
    }
  }

  LaunchedEffect(recentlyDeleted) {
    val deleted = recentlyDeleted
    if (deleted != null) {
      val result = snackbarHostState.showSnackbar(
        message = "Deleted '${deleted.name}'",
        actionLabel = "Recover",
        duration = SnackbarDuration.Long
      )
      if (result == SnackbarResult.ActionPerformed) {
        viewModel.recoverDeletedProject()
      } else {
        viewModel.clearDeletedProject()
      }
    }
  }

  Scaffold(
    containerColor = StudioBackground,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .statusBarsPadding()
        .navigationBarsPadding(),
      contentPadding = PaddingValues(bottom = 36.dp)
    ) {
      // A. Studio Header
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurfaceElevated)
                .border(1.dp, StudioCardBorder, RoundedCornerShape(12.dp)),
              contentAlignment = Alignment.Center
            ) {
              Image(
                painter = painterResource(id = R.drawable.aura_studio_emblem_clean),
                contentDescription = "Aura Studio Logo",
                modifier = Modifier
                  .size(34.dp)
                  .clip(RoundedCornerShape(9.dp)),
                contentScale = ContentScale.Crop
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = "AURA STUDIO",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                  color = TextPrimary,
                  letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                StudioBadge(text = "3.0", color = AccentCyan)
              }
              Text(
                text = "CREATIVE PRODUCTION SUITE",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            if (recentlyDeleted != null) {
              StudioIconButton(
                icon = Icons.Default.RestoreFromTrash,
                contentDescription = "Recover Deleted Project",
                onClick = { viewModel.recoverDeletedProject() },
                tint = AccentAmber,
                testTag = "home_recover_btn"
              )
            }
            StudioIconButton(
              icon = Icons.Default.Notifications,
              contentDescription = "Studio Notifications",
              onClick = { showNotificationsDialog = true },
              tint = TextSecondary,
              testTag = "home_notifications_btn"
            )
            StudioIconButton(
              icon = Icons.Default.Settings,
              contentDescription = "Studio Settings",
              onClick = onNavigateToSettings,
              tint = TextSecondary,
              testTag = "home_settings_btn"
            )
          }
        }
      }

      // B. Main Creation Workspace
      item {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
          shape = RoundedCornerShape(20.dp),
          color = StudioSurface,
          border = BorderStroke(1.dp, StudioCardBorder)
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(
                Brush.verticalGradient(
                  listOf(Color(0xFF131826), StudioSurface)
                )
              )
              .padding(20.dp)
          ) {
            Column {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  StudioBadge(text = "MULTI-TRACK", color = AccentCyan)
                  StudioBadge(text = "260 GPU FX", color = AccentIceBlue)
                  StudioBadge(text = "GEMINI AI", color = AccentBlue)
                }
                Text(
                  text = "${allProjects.size} PROJECTS",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextTertiary
                )
              }

              Spacer(modifier = Modifier.height(14.dp))

              Text(
                text = "Precision Mobile Post-Production",
                style = MaterialTheme.typography.displayMedium,
                color = TextPrimary
              )
              Text(
                text = "Frame-accurate multi-track editing, 260 real-time OpenGL ES effects, cinema color grading, and Media3 hardware export.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                StudioPrimaryButton(
                  text = "New Project",
                  icon = Icons.Default.Add,
                  onClick = onNavigateToNewProject,
                  modifier = Modifier.weight(1f),
                  testTag = "home_new_project_btn"
                )
                StudioSecondaryButton(
                  text = "Import Media",
                  icon = Icons.Default.FileOpen,
                  onClick = {
                    importMediaLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                  },
                  modifier = Modifier.weight(1f),
                  accentColor = AccentCyan,
                  testTag = "home_import_media_btn"
                )
              }
            }
          }
        }
      }

      // D. Creative Studio Shortcuts
      item {
        Column(modifier = Modifier.padding(top = 20.dp)) {
          StudioSectionHeader(
            title = "CREATIVE STUDIOS",
            trailingText = "Templates & Assets",
            onTrailingClick = onNavigateToMarketplace,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 8.dp)
          )

          val shortcuts = listOf(
            CreativeShortcut("Video Editor", "Multi-track cut", Icons.Default.MovieCreation, AccentCyan, "shortcut_editor") {
              viewModel.openStudioShortcut("NONE", onNavigateToEditor)
            },
            CreativeShortcut("AI Studio", "Gemini 3.8 Flash", Icons.Default.AutoAwesome, AccentBlue, "shortcut_ai") {
              viewModel.openStudioShortcut("AI_STUDIO", onNavigateToEditor)
            },
            CreativeShortcut("Color Studio", "Curves & LUTs", Icons.Default.ColorLens, AccentAmber, "shortcut_color") {
              viewModel.openStudioShortcut("COLOR", onNavigateToEditor)
            },
            CreativeShortcut("Audio Studio", "Mixer & Voice", Icons.Default.GraphicEq, AccentMint, "shortcut_audio") {
              viewModel.openStudioShortcut("AUDIO", onNavigateToEditor)
            },
            CreativeShortcut("Effects Lab", "260 FX Engine", Icons.Default.AutoFixHigh, AccentIceBlue, "shortcut_effects") {
              viewModel.openStudioShortcut("EFFECTS", onNavigateToEditor)
            },
            CreativeShortcut("Templates", "Asset Vault", Icons.Default.DashboardCustomize, AccentMagenta, "shortcut_templates") {
              onNavigateToMarketplace()
            }
          )

          LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            items(shortcuts) { item ->
              Surface(
                modifier = Modifier
                  .width(126.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .clickable(onClick = item.onClick)
                  .testTag(item.actionTag),
                shape = RoundedCornerShape(14.dp),
                color = StudioCard,
                border = BorderStroke(1.dp, StudioCardBorder)
              ) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Box(
                    modifier = Modifier
                      .size(34.dp)
                      .clip(RoundedCornerShape(9.dp))
                      .background(item.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = item.icon,
                      contentDescription = item.title,
                      tint = item.accent,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                  Spacer(modifier = Modifier.height(10.dp))
                  Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
        }
      }

      // E. Search & Sort Controls + Project Gallery Header
      item {
        Column(modifier = Modifier.padding(top = 22.dp, start = 20.dp, end = 20.dp)) {
          StudioSectionHeader(
            title = "PROJECT GALLERY (${projects.size})",
            modifier = Modifier.fillMaxWidth()
          )

          Spacer(modifier = Modifier.height(10.dp))

          OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.setSearchQuery(it) },
            placeholder = { Text("Search projects, aspect ratios...", color = TextTertiary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                  Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = TextSecondary)
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedTextColor = TextPrimary,
              unfocusedTextColor = TextPrimary,
              focusedBorderColor = AccentCyan,
              unfocusedBorderColor = StudioCardBorder,
              focusedContainerColor = StudioCard,
              unfocusedContainerColor = StudioCard
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("home_search_field")
          )

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            ProjectSortMode.entries.forEach { mode ->
              val selected = sortMode == mode
              Surface(
                modifier = Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { viewModel.setSortMode(mode) }
                  .testTag("sort_chip_${mode.name}"),
                shape = RoundedCornerShape(10.dp),
                color = if (selected) AccentCyan.copy(alpha = 0.16f) else StudioCard,
                border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
              ) {
                Text(
                  text = mode.label,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) AccentCyan else TextSecondary,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
              }
            }

            Surface(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { viewModel.toggleFavoritesOnly() }
                .testTag("filter_favorites_chip"),
              shape = RoundedCornerShape(10.dp),
              color = if (favoritesOnly) AccentAmber.copy(alpha = 0.16f) else StudioCard,
              border = BorderStroke(1.dp, if (favoritesOnly) AccentAmber else StudioCardBorder)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = if (favoritesOnly) Icons.Default.Star else Icons.Default.StarBorder,
                  contentDescription = "Favorites Filter",
                  tint = if (favoritesOnly) AccentAmber else TextSecondary,
                  modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "Starred",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (favoritesOnly) AccentAmber else TextSecondary,
                  fontWeight = FontWeight.Medium
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(8.dp))
        }
      }

      // C. Project Gallery Cards
      if (projects.isEmpty()) {
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(36.dp),
            contentAlignment = Alignment.Center
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                imageVector = Icons.Default.Videocam,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(44.dp)
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = if (searchQuery.isNotBlank() || favoritesOnly) "No matching projects" else "No projects yet",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
              )
              Text(
                text = if (searchQuery.isNotBlank() || favoritesOnly) "Clear search or filter to see all edits"
                else "Tap 'New Project' or 'Import Media' to begin",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
              )
            }
          }
        }
      } else {
        items(projects, key = { it.id }) { project ->
          ProjectGalleryCard(
            project = project,
            onOpen = { onNavigateToEditor(project.id, "NONE") },
            onToggleFavorite = { viewModel.toggleFavorite(project) },
            onRename = {
              renamingProject = project
              renameInput = project.name
            },
            onDuplicate = { viewModel.duplicateProject(project) },
            onDelete = { deletingProject = project }
          )
        }
      }
    }
  }

  // Notifications / Engine Status Dialog
  if (showNotificationsDialog) {
    AlertDialog(
      onDismissRequest = { showNotificationsDialog = false },
      containerColor = StudioSurfaceElevated,
      title = {
        Text("Studio Activity & Status", color = TextPrimary, fontWeight = FontWeight.Bold)
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          notifications.forEach { n ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = StudioCard,
              border = BorderStroke(1.dp, StudioHairline)
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                StudioBadge(text = n.tag, color = AccentCyan)
                Spacer(modifier = Modifier.height(6.dp))
                Text(n.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(n.detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showNotificationsDialog = false }) {
          Text("Close", color = AccentCyan, fontWeight = FontWeight.Bold)
        }
      }
    )
  }

  // Rename Dialog
  if (renamingProject != null) {
    AlertDialog(
      onDismissRequest = { renamingProject = null },
      containerColor = StudioSurfaceElevated,
      title = { Text("Rename Project", color = TextPrimary, fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = renameInput,
          onValueChange = { renameInput = it },
          singleLine = true,
          colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = AccentCyan,
            unfocusedBorderColor = StudioCardBorder
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rename_project_input")
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            renamingProject?.let { viewModel.renameProject(it.id, renameInput) }
            renamingProject = null
          }
        ) { Text("Save", color = AccentCyan, fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { renamingProject = null }) {
          Text("Cancel", color = TextSecondary)
        }
      }
    )
  }

  // Delete Confirmation Dialog
  if (deletingProject != null) {
    AlertDialog(
      onDismissRequest = { deletingProject = null },
      containerColor = StudioSurfaceElevated,
      title = { Text("Move to Trash?", color = TextPrimary, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "Delete '${deletingProject?.name}'? You can immediately recover it using the Undo banner.",
          color = TextSecondary
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            deletingProject?.let { viewModel.deleteProject(it) }
            deletingProject = null
          }
        ) { Text("Delete", color = AccentRed, fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { deletingProject = null }) {
          Text("Cancel", color = TextSecondary)
        }
      }
    )
  }
}

@Composable
private fun ProjectGalleryCard(
  project: Project,
  onOpen: () -> Unit,
  onToggleFavorite: () -> Unit,
  onRename: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit
) {
  val context = LocalContext.current
  var menuExpanded by remember { mutableStateOf(false) }
  var thumbBitmap by remember(project.id, project.videoClips.firstOrNull()?.uri) {
    mutableStateOf<Bitmap?>(null)
  }

  LaunchedEffect(project.videoClips.firstOrNull()?.uri) {
    val firstUri = project.videoClips.firstOrNull()?.uri
    if (firstUri != null && !firstUri.startsWith("sample://")) {
      thumbBitmap = withContext(Dispatchers.IO) {
        VideoEngine.probeMediaMetadata(context, firstUri).thumbnail
      }
    }
  }

  val dateFormatted = remember(project.lastModifiedAt) {
    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(project.lastModifiedAt))
  }

  val firstFilter = project.videoClips.firstOrNull()?.filterType ?: FilterType.ORIGINAL
  val (thumbC1, thumbC2) = when (firstFilter) {
    FilterType.CYBERPUNK -> Color(0xFF0E2A47) to Color(0xFF4C1D95)
    FilterType.CINEMATIC_TEAL -> Color(0xFF0F3D4C) to Color(0xFF7C2D12)
    FilterType.WARM_SUNSET -> Color(0xFF451A03) to Color(0xFFB45309)
    FilterType.EMERALD -> Color(0xFF064E3B) to Color(0xFF0F766E)
    FilterType.NOIR -> Color(0xFF18181B) to Color(0xFF3F3F46)
    else -> Color(0xFF111827) to Color(0xFF1E3A8A)
  }

  StudioCardItem(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 7.dp)
      .testTag("project_item_${project.id}"),
    onClick = onOpen
  ) {
    Column {
      // Visual Thumbnail Banner
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(136.dp)
          .background(Brush.linearGradient(listOf(thumbC1, thumbC2)))
      ) {
        if (thumbBitmap != null) {
          Image(
            bitmap = thumbBitmap!!.asImageBitmap(),
            contentDescription = "${project.name} thumbnail",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        } else {
          // Stylized Cinema Frame Preview
          Column(
            modifier = Modifier
              .align(Alignment.Center)
              .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text(
              text = project.textLayers.firstOrNull()?.text ?: project.videoClips.firstOrNull()?.title?.uppercase() ?: "TIMELINE EMPTY",
              style = MaterialTheme.typography.titleMedium,
              color = Color.White.copy(alpha = 0.78f),
              fontWeight = FontWeight.Bold,
              letterSpacing = 1.6.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Default.PlayArrow, contentDescription = "Open Project", tint = AccentCyan)
            }
          }
        }

        // Top-Left Aspect + Resolution Badge
        Box(
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(10.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xBB06070B))
            .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
          Text(
            text = "${project.effectiveAspectLabel} • ${project.resolutionWidth}×${project.resolutionHeight}",
            style = TimecodeStyle,
            color = TextPrimary,
            fontSize = 10.sp
          )
        }

        // Top-Right Favorite Star
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(6.dp)
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(0x9906070B))
            .clickable(onClick = onToggleFavorite)
            .testTag("project_fav_btn_${project.id}"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (project.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
            contentDescription = "Favorite Project",
            tint = if (project.isFavorite) AccentAmber else TextSecondary,
            modifier = Modifier.size(20.dp)
          )
        }

        // Bottom-Right Duration Badge
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(10.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xCC06070B))
            .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
          Text(
            text = VideoEngine.formatDurationFriendly(project.totalDurationMs),
            style = TimecodeStyle,
            color = AccentCyan,
            fontSize = 11.sp
          )
        }
      }

      // Metadata Footer + Context Menu
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = project.name,
            style = MaterialTheme.typography.titleLarge,
            fontSize = 16.sp,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = "${project.videoClips.size} clips • ${project.audioClips.size} audio • ${project.targetFps} FPS • Edited $dateFormatted",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Box {
          StudioIconButton(
            icon = Icons.Default.MoreVert,
            contentDescription = "Project Options",
            onClick = { menuExpanded = true },
            testTag = "project_menu_btn_${project.id}"
          )
          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            modifier = Modifier.background(StudioSurfaceElevated)
          ) {
            DropdownMenuItem(
              text = { Text("Open in Editor", color = TextPrimary) },
              leadingIcon = { Icon(Icons.Default.PlayArrow, null, tint = AccentCyan) },
              onClick = { menuExpanded = false; onOpen() }
            )
            DropdownMenuItem(
              text = { Text("Rename", color = TextPrimary) },
              leadingIcon = { Icon(Icons.Default.Edit, null, tint = AccentBlue) },
              onClick = { menuExpanded = false; onRename() }
            )
            DropdownMenuItem(
              text = { Text("Duplicate", color = TextPrimary) },
              leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = AccentMint) },
              onClick = { menuExpanded = false; onDuplicate() }
            )
            DropdownMenuItem(
              text = { Text("Delete", color = AccentRed) },
              leadingIcon = { Icon(Icons.Default.Delete, null, tint = AccentRed) },
              onClick = { menuExpanded = false; onDelete() }
            )
          }
        }
      }
    }
  }
}
