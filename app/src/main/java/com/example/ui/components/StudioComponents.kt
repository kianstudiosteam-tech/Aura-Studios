package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentIceBlue
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioHairline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TimecodeStyle

@Composable
fun StudioPrimaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  accentColor: Color = AccentCyan,
  testTag: String = "studio_primary_btn"
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (pressed) 0.97f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "btn_scale"
  )

  val bg = if (enabled) {
    Brush.horizontalGradient(listOf(accentColor, AccentIceBlue))
  } else {
    Brush.horizontalGradient(listOf(StudioSurfaceVariant, StudioSurfaceVariant))
  }
  val contentColor = if (enabled) Color(0xFF03080E) else TextSecondary

  Surface(
    modifier = modifier
      .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
      .testTag(testTag)
      .clip(RoundedCornerShape(12.dp))
      .clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(),
        enabled = enabled,
        onClick = onClick
      ),
    shape = RoundedCornerShape(12.dp),
    color = Color.Transparent,
    border = if (enabled) BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)) else null
  ) {
    Box(
      modifier = Modifier
        .background(bg)
        .padding(horizontal = 18.dp, vertical = 12.dp)
        .defaultMinSize(minHeight = 24.dp),
      contentAlignment = Alignment.Center
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
      ) {
        if (icon != null) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
          text = text,
          color = contentColor,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold
        )
      }
    }
  }
}

@Composable
fun StudioGradientButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  testTag: String = "studio_gradient_btn"
) {
  StudioPrimaryButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    icon = icon,
    enabled = enabled,
    accentColor = AccentCyan,
    testTag = testTag
  )
}

@Composable
fun StudioSecondaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  accentColor: Color = TextPrimary,
  testTag: String = "studio_secondary_btn"
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (pressed) 0.97f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "sec_btn_scale"
  )

  Surface(
    modifier = modifier
      .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
      .testTag(testTag)
      .clip(RoundedCornerShape(12.dp))
      .clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(),
        onClick = onClick
      ),
    shape = RoundedCornerShape(12.dp),
    color = StudioSurfaceElevated,
    border = BorderStroke(1.dp, StudioCardBorder)
  ) {
    Row(
      modifier = Modifier
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .defaultMinSize(minHeight = 24.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
      }
      Text(
        text = text,
        color = accentColor,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
      )
    }
  }
}

@Composable
fun StudioIconButton(
  icon: ImageVector,
  onClick: () -> Unit,
  contentDescription: String,
  modifier: Modifier = Modifier,
  isActive: Boolean = false,
  tint: Color = if (isActive) AccentCyan else TextPrimary,
  containerColor: Color = if (isActive) AccentCyan.copy(alpha = 0.14f) else Color.Transparent,
  testTag: String = "studio_icon_btn"
) {
  Box(
    modifier = modifier
      .testTag(testTag)
      .size(48.dp)
      .clip(CircleShape)
      .background(containerColor)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = tint,
      modifier = Modifier.size(21.dp)
    )
  }
}

@Composable
fun StudioBadge(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = AccentCyan,
  backgroundColor: Color = color.copy(alpha = 0.12f)
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = backgroundColor,
    border = BorderStroke(1.dp, color.copy(alpha = 0.28f))
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = color,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
    )
  }
}

@Composable
fun StudioSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  trailingText: String? = null,
  onTrailingClick: (() -> Unit)? = null
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelMedium,
      color = TextSecondary,
      fontWeight = FontWeight.Bold,
      letterSpacing = 1.1.sp
    )
    if (trailingText != null) {
      Text(
        text = trailingText,
        style = MaterialTheme.typography.labelMedium,
        color = AccentCyan,
        fontWeight = FontWeight.SemiBold,
        modifier = if (onTrailingClick != null) Modifier.clickable(onClick = onTrailingClick) else Modifier
      )
    }
  }
}

@Composable
fun TimecodeBadge(
  currentTimecode: String,
  totalTimecode: String,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = Color(0xCC06070B),
    border = BorderStroke(1.dp, StudioHairline)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = currentTimecode,
        style = TimecodeStyle,
        color = AccentCyan,
        fontSize = 11.sp
      )
      Text(
        text = " / ",
        style = TimecodeStyle,
        color = TextSecondary,
        fontSize = 11.sp
      )
      Text(
        text = totalTimecode,
        style = TimecodeStyle,
        color = TextPrimary.copy(alpha = 0.75f),
        fontSize = 11.sp
      )
    }
  }
}

@Composable
fun StudioCardItem(
  modifier: Modifier = Modifier,
  isSelected: Boolean = false,
  onClick: (() -> Unit)? = null,
  content: @Composable () -> Unit
) {
  Surface(
    modifier = modifier.then(
      if (onClick != null) {
        Modifier.clickable(onClick = onClick)
      } else Modifier
    ),
    shape = RoundedCornerShape(14.dp),
    color = if (isSelected) StudioSurfaceVariant else StudioCard,
    border = BorderStroke(1.dp, if (isSelected) AccentCyan else StudioCardBorder)
  ) {
    content()
  }
}
