package com.example.gallery.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gallery.data.media.MediaItem

/** 3-column grid grouped by day, used by Gallery, Share, Picker and Search. */
@Composable
fun DayGroupedGrid(
    items: List<MediaItem>,
    selectionMode: Boolean,
    selected: Set<Long>,
    onClick: (MediaItem) -> Unit,
    onLongClick: (MediaItem) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    grouped: Boolean = true,
    badge: ((MediaItem) -> String?)? = null,
    header: (@Composable () -> Unit)? = null,
    onToggleGroup: ((ids: List<Long>, select: Boolean) -> Unit)? = null,
) {
    val groups = remember(items, grouped) {
        if (grouped) items.groupBy { dayKey(it.dateTaken) }.values.toList() else listOf(items)
    }
    // Day ids computed once per data change, not per recomposition.
    val groupIds = remember(groups) { groups.map { g -> g.map { it.id } } }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = state,
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (header != null) item(key = "header", span = { GridItemSpan(maxLineSpan) }) { header() }
        groups.forEachIndexed { gi, group ->
            if (grouped && group.isNotEmpty()) {
                item(key = "day-${dayKey(group.first().dateTaken)}", span = { GridItemSpan(maxLineSpan) }, contentType = "day") {
                    val ids = groupIds[gi]
                    val all = selectionMode && ids.all { it in selected }
                    DateHeader(
                        dayLabel(group.first().dateTaken),
                        selectionMode = selectionMode,
                        groupSelected = all,
                        onToggleGroup = onToggleGroup?.let { cb -> { cb(ids, !all) } },
                    )
                }
            }
            items(group, key = { it.id }, contentType = { "media" }) { item ->
                MediaTile(
                    item = item,
                    selectionMode = selectionMode,
                    selected = item.id in selected,
                    onClick = { onClick(item) },
                    onLongClick = { onLongClick(item) },
                    badge = badge?.invoke(item),
                    modifier = Modifier.aspectRatio(1f).animateItem(),
                )
            }
        }
    }
}
