package com.example.gallery.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.gallery.data.media.MediaItem
import com.example.gallery.ui.nav.sharedMedia
import com.example.gallery.ui.theme.LocalAppColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaTile(
    item: MediaItem,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    chip: String? = null,
    badge: String? = null,
) {
    val thumb = rememberThumbRequest(item)
    val backdrop = rememberBackdrop(thumb)
    val scale by animateFloatAsState(
        targetValue = if (selected) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "tileScale",
    )
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        AsyncImage(
            model = thumb,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .sharedMedia("media-${item.id}", enabled = !selectionMode)
                .backdropSource(backdrop),
        )
        if (item.isVideo) {
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(LocalAppColors.current.mediaScrim.copy(alpha = 0.45f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.PlayArrow, null, tint = LocalAppColors.current.onMedia, modifier = Modifier.size(12.dp))
                val duration = rememberVideoDuration(item)
                if (duration > 0) {
                    Spacer(Modifier.width(2.dp))
                    Text(formatDuration(duration), color = LocalAppColors.current.onMedia, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        if (chip != null) {
            GlassSurface(
                backdrop = backdrop,
                shape = RoundedCornerShape(50),
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            ) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.LocationOn, null, tint = LocalAppColors.current.onGlass, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        chip,
                        color = LocalAppColors.current.onGlass,
                        fontSize = 10.sp,
                        style = TextStyle(shadow = LocalAppColors.current.glassTextShadow),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 96.dp),
                    )
                }
            }
        }
        if (badge != null) {
            Text(
                badge,
                color = LocalAppColors.current.onMedia,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(LocalAppColors.current.mediaScrim.copy(alpha = 0.5f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        val overlay by animateFloatAsState(if (selected) 1f else 0f, label = "selOverlay")
        if (overlay > 0f) {
            val accent = LocalAppColors.current.accent
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = overlay }
                    .background(accent.copy(alpha = 0.22f))
                    .border(2.5.dp, accent, shape),
            )
        }
        AnimatedVisibility(
            visible = selectionMode,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.TopEnd).padding(7.dp),
        ) {
            SelectDot(selected)
        }
    }
}


@Composable
fun SelectDot(selected: Boolean) {
    val accent = LocalAppColors.current.accent
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) accent else LocalAppColors.current.mediaScrim.copy(alpha = 0.2f))
            .border(1.5.dp, LocalAppColors.current.onMedia, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Filled.Check, "Selected", tint = LocalAppColors.current.onAccent, modifier = Modifier.size(14.dp))
    }
}
