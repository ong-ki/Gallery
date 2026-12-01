package com.example.gallery.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.example.gallery.ui.theme.LocalAppColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Large bold page title used by the tab screens. */
@Composable
fun TabHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}

/**
 * Day header. In select mode it shows a check circle; tap toggles the day's group. Long-press
 * selects/deselects the group from anywhere (and starts select mode).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DateHeader(
    text: String,
    modifier: Modifier = Modifier,
    selectionMode: Boolean = false,
    groupSelected: Boolean = false,
    onToggleGroup: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (onToggleGroup != null) {
                    Modifier.combinedClickable(
                        onClick = { if (selectionMode) onToggleGroup() },
                        onLongClick = onToggleGroup,
                    )
                } else Modifier,
            )
            .padding(start = 4.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        AnimatedVisibility(visible = selectionMode && onToggleGroup != null, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            HeaderCheck(groupSelected)
        }
    }
}

@Composable
private fun HeaderCheck(selected: Boolean) {
    val accent = LocalAppColors.current.accent
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) accent else Color.Transparent)
            .border(1.5.dp, if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Filled.Check, "Day selected", tint = LocalAppColors.current.onAccent, modifier = Modifier.size(14.dp))
    }
}

/** Top bar shown in select mode: close, live count, Select all / Deselect all. */
@Composable
fun SelectionTopBar(
    count: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onToggleAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = LocalAppColors.current
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Close, "Exit select mode", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(14.dp))
        Text(
            if (count == 0) "Select items" else "$count selected",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (allSelected) "Deselect all" else "Select all",
            style = MaterialTheme.typography.labelLarge,
            color = if (allSelected) MaterialTheme.colorScheme.primary else extras.onAccent,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (allSelected) MaterialTheme.colorScheme.primaryContainer else extras.accent)
                .clickable(onClick = onToggleAll)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}
