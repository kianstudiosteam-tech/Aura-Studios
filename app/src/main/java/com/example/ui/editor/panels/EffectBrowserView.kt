package com.example.ui.editor.panels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.effects.EffectCatalog
import com.example.core.effects.EffectCategoryV3
import com.example.core.effects.EffectDefinition
import com.example.core.model.VideoEffectItem
import com.example.engine.EffectCanvasRenderer.drawAuraEffects
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentIceBlue
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

private enum class BrowserFilterMode(val label: String) {
  ALL("All 260"),
  TRENDING("Trending"),
  FAVORITES("Favorites"),
  RECENT("Recent")
}

@Composable
fun EffectBrowserView(
  activeClipEffects: List<VideoEffectItem>,
  previewingEffectId: String?,
  favoriteIds: Set<String>,
  recentIds: List<String>,
  onPreviewEffect: (String) -> Unit,
  onApplyEffect: (String) -> Unit,
  onToggleFavorite: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  var searchQuery by remember { mutableStateOf("") }
  var filterMode by remember { mutableStateOf(BrowserFilterMode.ALL) }
  var selectedCategory by remember { mutableStateOf<EffectCategoryV3?>(EffectCategoryV3.CINEMATIC) }

  val displayedEffects = remember(searchQuery, filterMode, selectedCategory, favoriteIds, recentIds) {
    val q = searchQuery.trim().lowercase()
    val pool = when (filterMode) {
      BrowserFilterMode.TRENDING -> EffectCatalog.trendingEffects
      BrowserFilterMode.FAVORITES -> EffectCatalog.allEffects.filter { favoriteIds.contains(it.id) }
      BrowserFilterMode.RECENT -> recentIds.mapNotNull { EffectCatalog.findById(it) }
      BrowserFilterMode.ALL -> {
        if (q.isNotEmpty() || selectedCategory == null) EffectCatalog.allEffects
        else EffectCatalog.forCategory(selectedCategory!!)
      }
    }
    if (q.isEmpty()) pool
    else pool.filter {
      it.name.lowercase().contains(q) ||
        it.description.lowercase().contains(q) ||
        it.category.displayName.lowercase().contains(q)
    }
  }

  Column(modifier = modifier.fillMaxWidth()) {
    // Search Bar + Quick Filters
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search 260 effects...", color = TextTertiary, fontSize = 12.sp) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp)) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
              Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = TextSecondary, modifier = Modifier.size(15.dp))
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedTextColor = TextPrimary,
          unfocusedTextColor = TextPrimary,
          focusedBorderColor = AccentCyan,
          unfocusedBorderColor = StudioCardBorder,
          focusedContainerColor = StudioSurfaceElevated,
          unfocusedContainerColor = StudioSurfaceElevated
        ),
        modifier = Modifier
          .weight(1f)
          .height(46.dp)
          .testTag("effect_search_input")
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Quick Filter Mode Pills (All 260, Trending, Favorites, Recent)
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      BrowserFilterMode.entries.forEach { mode ->
        val selected = filterMode == mode
        val badgeCount = when (mode) {
          BrowserFilterMode.FAVORITES -> " (${favoriteIds.size})"
          BrowserFilterMode.RECENT -> " (${recentIds.size})"
          else -> ""
        }
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { filterMode = mode }
            .testTag("effect_filter_${mode.name}"),
          shape = RoundedCornerShape(8.dp),
          color = if (selected) AccentIceBlue.copy(alpha = 0.18f) else StudioSurfaceElevated,
          border = BorderStroke(1.dp, if (selected) AccentIceBlue else StudioCardBorder)
        ) {
          Text(
            text = "${mode.label}$badgeCount",
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) AccentIceBlue else TextSecondary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
          )
        }
      }
    }

    // 10 Category Tabs (shown when in ALL mode & search empty or always navigable)
    if (filterMode == BrowserFilterMode.ALL && searchQuery.isBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Surface(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { selectedCategory = null }
            .testTag("effect_cat_ALL"),
          shape = RoundedCornerShape(8.dp),
          color = if (selectedCategory == null) AccentCyan.copy(alpha = 0.18f) else StudioCard,
          border = BorderStroke(1.dp, if (selectedCategory == null) AccentCyan else StudioCardBorder)
        ) {
          Text(
            text = "Everything (260)",
            style = MaterialTheme.typography.labelSmall,
            color = if (selectedCategory == null) AccentCyan else TextSecondary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
          )
        }
        EffectCategoryV3.entries.forEach { cat ->
          val selected = selectedCategory == cat
          Surface(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { selectedCategory = cat }
              .testTag("effect_cat_${cat.name}"),
            shape = RoundedCornerShape(8.dp),
            color = if (selected) AccentCyan.copy(alpha = 0.18f) else StudioCard,
            border = BorderStroke(1.dp, if (selected) AccentCyan else StudioCardBorder)
          ) {
            Text(
              text = "${cat.displayName} (${cat.targetCount})",
              style = MaterialTheme.typography.labelSmall,
              color = if (selected) AccentCyan else TextSecondary,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    if (displayedEffects.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = when (filterMode) {
            BrowserFilterMode.FAVORITES -> "Tap ★ on any effect to save favorites"
            BrowserFilterMode.RECENT -> "Recently applied effects will appear here"
            else -> "No matching effects for '$searchQuery'"
          },
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary
        )
      }
    } else {
      LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .testTag("effects_browser_grid"),
        contentPadding = PaddingValues(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(displayedEffects, key = { it.id }) { def ->
          val activeCount = activeClipEffects.count { it.resolvedEffectId == def.id }
          val isPreviewing = previewingEffectId == def.id
          val isFav = favoriteIds.contains(def.id)

          EffectThumbnailCard(
            def = def,
            activeCount = activeCount,
            isPreviewing = isPreviewing,
            isFavorite = isFav,
            onPreview = { onPreviewEffect(def.id) },
            onApply = { onApplyEffect(def.id) },
            onToggleFavorite = { onToggleFavorite(def.id) }
          )
        }
      }
    }
  }
}

@Composable
private fun EffectThumbnailCard(
  def: EffectDefinition,
  activeCount: Int,
  isPreviewing: Boolean,
  isFavorite: Boolean,
  onPreview: () -> Unit,
  onApply: () -> Unit,
  onToggleFavorite: () -> Unit
) {
  val sampleItem = remember(def.id) { EffectCatalog.createItem(def, 0.85f) }
  val primaryCol = remember(def.id) {
    try { Color(android.graphics.Color.parseColor(def.renderSpec.primaryColorHex)) } catch (_: Exception) { AccentCyan }
  }
  val secondaryCol = remember(def.id) {
    try { Color(android.graphics.Color.parseColor(def.renderSpec.secondaryColorHex)) } catch (_: Exception) { AccentIceBlue }
  }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onPreview)
      .testTag("effect_card_${def.id}"),
    shape = RoundedCornerShape(12.dp),
    color = if (activeCount > 0 || isPreviewing) StudioSurfaceVariant else StudioCard,
    border = BorderStroke(
      width = if (activeCount > 0 || isPreviewing) 1.5.dp else 1.dp,
      color = when {
        isPreviewing -> AccentAmber
        activeCount > 0 -> AccentCyan
        else -> StudioCardBorder
      }
    )
  ) {
    Column {
      // Visual Procedural Miniature Thumbnail
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .background(Color(0xFF070910))
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          drawRect(
            brush = Brush.linearGradient(
              colors = listOf(primaryCol.copy(alpha = 0.55f), secondaryCol.copy(alpha = 0.35f), Color(0xFF0A0D16)),
              start = Offset.Zero,
              end = Offset(size.width, size.height)
            )
          )
          drawAuraEffects(
            effects = listOf(sampleItem),
            localTimeMs = 1450L,
            qualityFactor = 0.5f,
            drawColorWashForSample = true
          )
        }

        // Top-left active / preview pill
        if (activeCount > 0 || isPreviewing) {
          Box(
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(5.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(if (isPreviewing) AccentAmber else AccentCyan)
              .padding(horizontal = 5.dp, vertical = 1.dp)
          ) {
            Text(
              text = if (isPreviewing) "PREVIEW" else "${activeCount}x ON",
              style = MaterialTheme.typography.labelSmall,
              color = Color.Black,
              fontWeight = FontWeight.Bold,
              fontSize = 8.sp
            )
          }
        } else if (def.isTrending) {
          Box(
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(5.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(Color(0xBB05070C))
              .padding(horizontal = 5.dp, vertical = 1.dp)
          ) {
            Text("HOT", style = MaterialTheme.typography.labelSmall, color = AccentAmber, fontSize = 8.sp, fontWeight = FontWeight.Bold)
          }
        }

        // Favorite star top-right
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(4.dp)
            .size(24.dp)
            .clip(CircleShape)
            .background(Color(0xAA05070C))
            .clickable(onClick = onToggleFavorite)
            .testTag("effect_fav_${def.id}"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
            contentDescription = "Favorite ${def.name}",
            tint = if (isFavorite) AccentAmber else TextSecondary,
            modifier = Modifier.size(13.dp)
          )
        }
      }

      Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
        Text(
          text = def.name,
          style = MaterialTheme.typography.labelMedium,
          color = if (activeCount > 0) AccentCyan else TextPrimary,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = def.description,
          style = MaterialTheme.typography.labelSmall,
          color = TextTertiary,
          fontSize = 9.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(6.dp))
              .clickable(onClick = onPreview),
            shape = RoundedCornerShape(6.dp),
            color = StudioSurfaceElevated,
            border = BorderStroke(1.dp, StudioCardBorder)
          ) {
            Row(
              modifier = Modifier.padding(vertical = 4.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(Icons.Default.Visibility, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(11.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("Try", style = MaterialTheme.typography.labelSmall, color = TextSecondary, fontSize = 9.sp)
            }
          }
          Surface(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(6.dp))
              .clickable(onClick = onApply)
              .testTag("apply_effect_${def.id}"),
            shape = RoundedCornerShape(6.dp),
            color = AccentCyan.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.55f))
          ) {
            Row(
              modifier = Modifier.padding(vertical = 4.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(Icons.Default.Add, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(11.dp))
              Spacer(modifier = Modifier.width(2.dp))
              Text("Apply", style = MaterialTheme.typography.labelSmall, color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 9.sp)
            }
          }
        }
      }
    }
  }
}
