package com.example.gallery.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gallery.ui.theme.LocalAppColors

private val CardShape = RoundedCornerShape(24.dp)

/** Small uppercase label above a settings card. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 8.dp, bottom = 8.dp),
    )
}

/** Rounded surface card (24dp) with a hairline border and soft shadow. */
@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalAppColors.current
    Column(
        modifier
            .fillMaxWidth()
            .shadow(if (c.isDark) 0.dp else 2.dp, CardShape, ambientColor = c.shadow, spotColor = c.shadow)
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (c.isDark) 0.9f else 0.6f), CardShape),
        content = content,
    )
}

/** 36dp tinted purple circle holding a row's leading icon. */
@Composable
fun IconBadge(icon: ImageVector) {
    val c = LocalAppColors.current
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(c.accent.copy(alpha = if (c.isDark) 0.28f else 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (c.isDark) MaterialTheme.colorScheme.primary else c.accent, modifier = Modifier.size(20.dp))
    }
}

/** Hairline divider inset past the leading icon (16 + 36 + 16). */
@Composable
fun RowDivider() {
    val px = with(LocalDensity.current) { 1.toDp() }
    Box(
        Modifier.padding(start = 68.dp).fillMaxWidth().height(px)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = if (LocalAppColors.current.isDark) 1f else 0.8f)),
    )
}

/**
 * Settings row: icon badge, title (16sp medium), subtitle (13sp, ≤2 lines), optional trailing
 * control and optional [below] content (e.g. a segmented control). Dimmed when disabled.
 */
@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    subtitleMaxLines: Int = 2,
    trailing: (@Composable () -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.45f)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(icon)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = subtitleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
        if (below != null) {
            Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) { below() }
        }
    }
}

/** Row whose whole surface toggles [checked]; emits a haptic tick on change. */
@Composable
fun SwitchSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onToggle: (Boolean) -> Unit,
) {
    val view = LocalView.current
    SettingsRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        enabled = enabled,
        modifier = Modifier.toggleable(checked, enabled = enabled, role = Role.Switch) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onToggle(it)
        },
        trailing = { AppSwitch(checked, enabled) },
    )
}

/** Visual-only switch (the row handles input): outlined off state, purple on state. */
@Composable
fun AppSwitch(checked: Boolean, enabled: Boolean = true) {
    val c = LocalAppColors.current
    val cs = MaterialTheme.colorScheme
    val track by animateColorAsState(if (checked) c.accent else cs.surfaceVariant, label = "track")
    val border by animateColorAsState(if (checked) c.accent else cs.onSurfaceVariant.copy(alpha = 0.7f), label = "border")
    val thumb by animateColorAsState(if (checked) c.onAccent else cs.onSurfaceVariant, label = "thumb")
    val thumbSize by animateDpAsState(if (checked) 24.dp else 16.dp, spring(stiffness = 800f), label = "size")
    val x by animateDpAsState(if (checked) 24.dp else 8.dp, spring(dampingRatio = 0.7f, stiffness = 800f), label = "x")
    Box(
        Modifier.size(52.dp, 32.dp).clip(CircleShape).background(track).border(2.dp, border, CircleShape).alpha(if (enabled) 1f else 0.8f),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = x).size(thumbSize).clip(CircleShape).background(thumb))
    }
}

data class Segment(val label: String, val icon: ImageVector? = null)

/** Equal-width segmented control with an animated purple selection pill. */
@Composable
fun SegmentedControl(segments: List<Segment>, selected: Int, modifier: Modifier = Modifier, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    val c = LocalAppColors.current
    val view = LocalView.current
    var widthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val segW = with(density) { (widthPx / segments.size).toDp() }
    val pillX by animateDpAsState(segW * selected, spring(dampingRatio = 0.8f, stiffness = 600f), label = "pill")
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .onSizeChanged { widthPx = it.width - with(density) { 8.dp.roundToPx() } }
            .padding(4.dp),
    ) {
        Box(Modifier.matchParentSize()) {
            if (widthPx > 0) {
                Box(Modifier.offset(x = pillX).width(segW).fillMaxHeight().clip(RoundedCornerShape(50)).background(c.accent))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            segments.forEachIndexed { i, s ->
                val sel = i == selected
                val fg by animateColorAsState(if (sel) c.onAccent else MaterialTheme.colorScheme.onSurface, label = "fg")
                Row(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(50))
                        .selectable(sel, enabled = enabled, role = Role.Tab) {
                            if (!sel) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onSelect(i)
                        }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (s.icon != null) {
                        Icon(s.icon, null, tint = fg, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(s.label, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
