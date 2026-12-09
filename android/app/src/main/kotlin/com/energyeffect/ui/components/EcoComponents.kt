package com.energyeffect.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.energyeffect.ui.theme.EcoColors

@Composable
fun EcoCard(
    modifier: Modifier = Modifier,
    glow: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(EcoColors.Surface)
            .border(BorderStroke(1.dp, glow ?: EcoColors.Stroke), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun EcoPrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val bgColor = if (enabled) EcoColors.Emerald else EcoColors.SurfaceRaised
    val contentColor = if (enabled) Color(0xFF06210F) else EcoColors.TextMuted
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = contentColor)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = contentColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun EcoSecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val tint = if (enabled) EcoColors.TextPrimary else EcoColors.TextMuted
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(Color.Transparent)
            .border(1.dp, EcoColors.Stroke, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = tint)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun EcoRewardButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Bolt,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(EcoColors.Amber)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF1F1500))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F1500), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun StatPill(
    icon: ImageVector,
    value: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    tint: Color = EcoColors.Emerald,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(EcoColors.SurfaceRaised)
            .border(1.dp, EcoColors.Stroke, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = EcoColors.TextPrimary, maxLines = 1)
        if (label != null) {
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = EcoColors.TextSecondary, maxLines = 1)
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = EcoColors.TextPrimary, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun EcoChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) EcoColors.Emerald else Color.Transparent)
            .border(1.dp, if (selected) EcoColors.Emerald else EcoColors.Stroke, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Color(0xFF06210F) else EcoColors.TextSecondary, maxLines = 1)
    }
}

@Composable
fun EnergyClassBadge(letter: String, modifier: Modifier = Modifier) {
    val color = EcoColors.energyClass(letter)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(EcoColors.SurfaceRaised)
            .border(1.dp, color, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(letter, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun EcoProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Int = 6,
    color: Color = EcoColors.Emerald,
    track: Color = EcoColors.SurfaceRaised,
) {
    Box(modifier = modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(height.dp)).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).clip(RoundedCornerShape(height.dp)).background(color))
    }
}

@Composable
fun MetricBlock(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    tint: Color = EcoColors.TextPrimary,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = tint, maxLines = 1)
            if (unit != null) {
                Spacer(Modifier.width(4.dp))
                Text(unit, style = MaterialTheme.typography.bodySmall, color = EcoColors.TextSecondary, modifier = Modifier.padding(bottom = 4.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = EcoColors.TextSecondary, maxLines = 2)
    }
}

@Composable
fun IconAvatar(
    icon: ImageVector,
    tint: Color = EcoColors.Emerald,
    modifier: Modifier = Modifier,
    size: Int = 40,
) {
    Box(
        modifier = modifier.size(size.dp).clip(RoundedCornerShape(10.dp)).background(EcoColors.SurfaceRaised).border(1.dp, EcoColors.Stroke, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.5).dp))
    }
}
