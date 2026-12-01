package com.example.gallery.ui.share

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gallery.ui.MainViewModel
import com.example.gallery.ui.components.DayGroupedGrid
import com.example.gallery.ui.components.EmptyState
import com.example.gallery.ui.components.TabHeader
import com.example.gallery.ui.components.shareMedia
import com.example.gallery.ui.components.softShadow
import com.example.gallery.ui.gallery.GalleryViewModel
import com.example.gallery.ui.theme.LocalAppColors

/** Pick several photos/videos and hand them to the system share sheet. */
@Composable
fun ShareScreen(
    main: MainViewModel,
    bottomInset: Dp,
    viewModel: GalleryViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val media by viewModel.media.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { main.setSelectionMode(true) }
    val count = main.selected.size
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TabHeader("Share", subtitle = "Tap photos to pick, then share") {
                if (count > 0) {
                    TextButton(onClick = { main.clearSelected() }) {
                        Text("Clear", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            val list = media
            when {
                list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                list.isEmpty() -> EmptyState(
                    Icons.Outlined.PhotoLibrary,
                    "Nothing to share",
                    "Take some photos and they'll show up here.",
                    modifier = Modifier.fillMaxSize().padding(bottom = bottomInset),
                )
                else -> DayGroupedGrid(
                    items = list,
                    selectionMode = true,
                    selected = main.selected,
                    onClick = { main.toggle(it.id) },
                    onLongClick = { main.toggle(it.id) },
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomInset + 80.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = count > 0,
            enter = slideInVertically(spring(dampingRatio = 0.7f)) { it * 2 },
            exit = slideOutVertically { it * 2 } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = bottomInset + 10.dp),
        ) {
            val shape = RoundedCornerShape(50)
            Button(
                onClick = { shareMedia(context, main.selectedItems()) },
                shape = shape,
                colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.accent, contentColor = LocalAppColors.current.onAccent),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                modifier = Modifier.softShadow(14.dp, shape),
            ) {
                Icon(Icons.Outlined.IosShare, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Share $count", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
