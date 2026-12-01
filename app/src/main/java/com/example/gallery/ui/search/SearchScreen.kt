package com.example.gallery.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBackIosNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gallery.data.repo.MediaCollection
import com.example.gallery.ui.components.CircleIconButton
import com.example.gallery.ui.components.DayGroupedGrid
import com.example.gallery.ui.components.EmptyState
import com.example.gallery.ui.components.softShadow
import com.example.gallery.ui.theme.LocalAppColors

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenViewer: (MediaCollection, Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val albums by viewModel.albumOptions.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(Icons.Outlined.ArrowBackIosNew, "Back", onBack, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            val shape = RoundedCornerShape(50)
            Row(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .softShadow(8.dp, shape)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            when (filters.field) {
                                SearchField.ALL -> "Name, date or album"
                                SearchField.NAME -> "File name"
                                SearchField.DATE -> "e.g. March 2025, Monday"
                                SearchField.ALBUM -> "Album name"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = viewModel::setQuery,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setQuery("") }) {
                        Icon(Icons.Outlined.Close, "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        ChipRow(SearchField.entries, { it.label }, { it == filters.field }, viewModel::setField)
        ChipRow(DateRange.entries, { it.label }, { it == filters.range }, viewModel::setRange)
        if (albums.isNotEmpty()) {
            val options: List<AlbumOption?> = listOf(null) + albums
            ChipRow(options, { it?.label ?: "All albums" }, { it?.collection == filters.album }) { viewModel.setAlbum(it?.collection) }
        }

        val list = results.items
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            !results.active -> EmptyState(
                Icons.Outlined.ImageSearch,
                "Search your memories",
                "Find photos by file name, date or album. Use the filters to narrow things down.",
                modifier = Modifier.fillMaxSize().padding(bottom = 60.dp),
            )
            list.isEmpty() -> EmptyState(
                Icons.Outlined.SearchOff,
                "No matches",
                "Try another word or loosen the filters.",
                modifier = Modifier.fillMaxSize().padding(bottom = 60.dp),
            )
            else -> Column {
                Text(
                    "${list.size} result${if (list.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, top = 4.dp),
                )
                DayGroupedGrid(
                    items = list,
                    selectionMode = false,
                    selected = emptySet(),
                    onClick = {
                        viewModel.prepareViewer(list)
                        onOpenViewer(MediaCollection.Adhoc, it.id)
                    },
                    onLongClick = {},
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun <T> ChipRow(options: List<T>, label: (T) -> String, selected: (T) -> Boolean, onSelect: (T) -> Unit) {
    val extras = LocalAppColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 2.dp),
    ) {
        items(options) { option ->
            FilterChip(
                selected = selected(option),
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = extras.accent,
                    selectedLabelColor = extras.onAccent,
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        }
    }
}
