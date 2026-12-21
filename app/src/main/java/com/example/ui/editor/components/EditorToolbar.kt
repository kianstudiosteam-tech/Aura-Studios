package com.example.ui.editor.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropRotate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.editor.EditorToolPanel
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentIceBlue
import com.example.ui.theme.AccentMint
import com.example.ui.theme.AccentRed
import com.example.ui.theme.StudioHairline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun EditorToolbar(
  activePanel: EditorToolPanel,
  onToolSelected: (EditorToolPanel) -> Unit,
  onAddMedia: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .background(StudioSurface)
      .border(1.dp, StudioHairline)
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 8.dp, vertical = 6.dp)
      .testTag("editor_bottom_toolbar"),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    EditorToolItem(
      icon = Icons.Default.Add,
      label = "Media",
      isActive = false,
      onClick = onAddMedia,
      accentColor = AccentCyan,
      testTag = "toolbar_add_media"
    )
    EditorToolItem(
      icon = Icons.Default.ContentCut,
      label = "Trim/Split",
      isActive = activePanel == EditorToolPanel.TRIM_SPLIT,
      onClick = { onToolSelected(EditorToolPanel.TRIM_SPLIT) },
      testTag = "toolbar_trim_split"
    )
    EditorToolItem(
      icon = Icons.Default.CropRotate,
      label = "Transform",
      isActive = activePanel == EditorToolPanel.TRANSFORM,
      onClick = { onToolSelected(EditorToolPanel.TRANSFORM) },
      testTag = "toolbar_transform"
    )
    EditorToolItem(
      icon = Icons.Default.Speed,
      label = "Speed",
      isActive = activePanel == EditorToolPanel.SPEED,
      onClick = { onToolSelected(EditorToolPanel.SPEED) },
      testTag = "toolbar_speed"
    )
    EditorToolItem(
      icon = Icons.Default.ColorLens,
      label = "Color",
      isActive = activePanel == EditorToolPanel.COLOR,
      onClick = { onToolSelected(EditorToolPanel.COLOR) },
      accentColor = AccentAmber,
      testTag = "toolbar_filters"
    )
    EditorToolItem(
      icon = Icons.Default.AutoFixHigh,
      label = "Effects",
      isActive = activePanel == EditorToolPanel.EFFECTS,
      onClick = { onToolSelected(EditorToolPanel.EFFECTS) },
      accentColor = AccentIceBlue,
      testTag = "toolbar_effects"
    )
    EditorToolItem(
      icon = Icons.Default.MusicNote,
      label = "Audio",
      isActive = activePanel == EditorToolPanel.AUDIO,
      onClick = { onToolSelected(EditorToolPanel.AUDIO) },
      accentColor = AccentMint,
      testTag = "toolbar_audio"
    )
    EditorToolItem(
      icon = Icons.Default.TextFields,
      label = "Text",
      isActive = activePanel == EditorToolPanel.TEXT,
      onClick = { onToolSelected(EditorToolPanel.TEXT) },
      testTag = "toolbar_text"
    )
    EditorToolItem(
      icon = Icons.Default.AutoAwesome,
      label = "AI Studio",
      isActive = activePanel == EditorToolPanel.AI_STUDIO,
      onClick = { onToolSelected(EditorToolPanel.AI_STUDIO) },
      accentColor = AccentBlue,
      testTag = "toolbar_ai_studio"
    )
    EditorToolItem(
      icon = Icons.Default.MovieFilter,
      label = "Transitions",
      isActive = activePanel == EditorToolPanel.TRANSITIONS,
      onClick = { onToolSelected(EditorToolPanel.TRANSITIONS) },
      testTag = "toolbar_transitions"
    )
    EditorToolItem(
      icon = Icons.Default.ContentCopy,
      label = "Duplicate",
      isActive = false,
      onClick = onDuplicate,
      testTag = "toolbar_duplicate"
    )
    EditorToolItem(
      icon = Icons.Default.Delete,
      label = "Delete",
      isActive = false,
      onClick = onDelete,
      accentColor = AccentRed,
      testTag = "toolbar_delete"
    )
  }
}

@Composable
fun EditorToolItem(
  icon: ImageVector,
  label: String,
  isActive: Boolean,
  onClick: () -> Unit,
  accentColor: Color = AccentCyan,
  testTag: String = ""
) {
  Surface(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .testTag(testTag),
    shape = RoundedCornerShape(10.dp),
    color = if (isActive) accentColor.copy(alpha = 0.16f) else Color.Transparent,
    border = if (isActive) BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)) else null
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Box(
        modifier = Modifier
          .size(30.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(if (isActive) accentColor else StudioSurfaceElevated),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = if (isActive) Color.Black else (if (accentColor != AccentCyan) accentColor else TextPrimary),
          modifier = Modifier.size(17.dp)
        )
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (isActive) accentColor else TextSecondary,
        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
        fontSize = 10.sp,
        modifier = Modifier.padding(top = 3.dp)
      )
    }
  }
}
