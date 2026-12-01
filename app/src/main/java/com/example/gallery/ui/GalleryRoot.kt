package com.example.gallery.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.gallery.ui.settings.SettingsSheet
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import com.example.gallery.ui.components.ConfirmDialog
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.compose.animation.AnimatedContentScope
import com.example.gallery.data.repo.MediaCollection
import com.example.gallery.ui.components.AlbumPickerSheet
import com.example.gallery.ui.components.BarAction
import com.example.gallery.ui.components.BottomArea
import com.example.gallery.ui.components.ConfirmDialog
import com.example.gallery.ui.components.FAB_LIFT
import com.example.gallery.ui.components.FloatingNavBar
import com.example.gallery.ui.components.NAV_BAR_HEIGHT
import com.example.gallery.ui.components.NameDialog
import com.example.gallery.ui.components.SelectionBar
import com.example.gallery.ui.components.shareMedia
import com.example.gallery.ui.collection.CollectionScreen
import com.example.gallery.ui.gallery.GalleryScreen
import com.example.gallery.ui.picker.PickerScreen
import com.example.gallery.ui.search.SearchScreen
import com.example.gallery.ui.viewer.ViewerScreen
import com.example.gallery.ui.home.HomeScreen
import com.example.gallery.ui.nav.LocalNavScope
import com.example.gallery.ui.nav.LocalSharedScope
import com.example.gallery.ui.nav.Routes
import com.example.gallery.ui.permission.MediaPermissions
import com.example.gallery.ui.permission.PermissionScreen
import com.example.gallery.ui.share.ShareScreen
import com.example.gallery.ui.theme.LocalAppColors
import com.example.gallery.ui.trash.TrashScreen

private val NAV_INSET = 120.dp

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GalleryRoot() {
    val context = LocalContext.current
    val main: MainViewModel = hiltViewModel()
    var granted by remember { mutableStateOf(MediaPermissions.hasAccess(context)) }
    var partial by remember { mutableStateOf(MediaPermissions.isPartial(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = MediaPermissions.hasAccess(context)
        partial = MediaPermissions.isPartial(context)
        if (granted) main.onPermissionGranted()
    }
    LifecycleResumeEffect(Unit) {
        val now = MediaPermissions.hasAccess(context)
        partial = MediaPermissions.isPartial(context)
        if (now) main.onPermissionGranted()
        granted = now
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(MediaPermissions.required)
    }

    Box(Modifier.fillMaxSize().background(LocalAppColors.current.backgroundBrush)) {
        if (!granted) {
            PermissionScreen { permissionLauncher.launch(MediaPermissions.required) }
        } else {
            GalleryNav(main, partial, onManagePartial = { permissionLauncher.launch(MediaPermissions.required) })
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun GalleryNav(main: MainViewModel, partial: Boolean, onManagePartial: () -> Unit) {
    val context = LocalContext.current
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: Routes.HOME
    val snackbar = remember { SnackbarHostState() }
    val albums by main.albums.collectAsStateWithLifecycle()

    var showCreate by remember { mutableStateOf(false) }
    var showAlbumSheet by remember { mutableStateOf(false) }
    var showNewAlbumForSelection by remember { mutableStateOf(false) }
    var confirmDeleteForever by remember { mutableStateOf(false) }
    var bulkConfirm by remember { mutableStateOf<BulkConfirm?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<List<Long>>(emptyList()) }

    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        main.onDeleteResult(pendingDelete, result.resultCode == android.app.Activity.RESULT_OK)
        pendingDelete = emptyList()
    }

    LaunchedEffect(Unit) {
        main.events.collect { event ->
            when (event) {
                is UiEvent.Message -> {
                    val result = snackbar.showSnackbar(
                        message = event.text,
                        actionLabel = if (event.undo != null) "Undo" else null,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) event.undo?.invoke()
                }
                is UiEvent.ConfirmDelete -> {
                    pendingDelete = event.ids
                    deleteLauncher.launch(IntentSenderRequest.Builder(event.sender).build())
                }
                is UiEvent.OpenCollection -> nav.navigate(Routes.collection(event.collection))
            }
        }
    }

    // Selection never carries over between screens (except the Home -> Gallery select shortcut).
    var selectOnArrive by remember { mutableStateOf(false) }
    LaunchedEffect(route) {
        if (route != Routes.SHARE) main.setSelectionMode(selectOnArrive && route == Routes.GALLERY)
        selectOnArrive = false
    }

    fun navigateTab(target: String) {
        if (target == route) return
        nav.navigate(target) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openViewer: (MediaCollection, Long) -> Unit = { c, id -> nav.navigate(Routes.viewer(c, id)) }
    val openCollection: (MediaCollection) -> Unit = { nav.navigate(Routes.collection(it)) }
    val openSearch: () -> Unit = { nav.navigate(Routes.SEARCH) }

    SharedTransitionLayout(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSharedScope provides this) {
            NavHost(
                navController = nav,
                startDestination = Routes.HOME,
                enterTransition = { fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(260)) },
                popExitTransition = { fadeOut(tween(200)) + scaleOut(targetScale = 0.96f, animationSpec = tween(200)) },
            ) {
                screen(Routes.HOME) {
                    HomeScreen(onOpenCollection = openCollection, onSearch = openSearch, onSettings = { showSettings = true }, bottomInset = 16.dp + NAV_BAR_HEIGHT + FAB_LIFT)
                }
                screen(Routes.GALLERY) {
                    GalleryScreen(
                        main = main,
                        bottomInset = NAV_INSET,
                        onOpenViewer = openViewer,
                        onOpenCollection = openCollection,
                        onSearch = openSearch,
                        onCreateAlbum = { showCreate = true },
                    )
                }
                screen(Routes.TRASH) {
                    TrashScreen(main = main, bottomInset = NAV_INSET, onOpenViewer = openViewer)
                }
                screen(Routes.SHARE) {
                    ShareScreen(main = main, bottomInset = NAV_INSET)
                }
                screen(Routes.COLLECTION, listOf(navArgument("key") { type = NavType.StringType })) {
                    CollectionScreen(
                        main = main,
                        onBack = { nav.popBackStack() },
                        onSearch = openSearch,
                        onOpenViewer = openViewer,
                        onCreateAlbum = { showCreate = true },
                        onAddPhotos = { nav.navigate(Routes.picker(it)) },
                    )
                }
                screen(
                    Routes.VIEWER,
                    listOf(
                        navArgument("key") { type = NavType.StringType },
                        navArgument("id") { type = NavType.LongType },
                    ),
                ) {
                    ViewerScreen(main = main, onBack = { nav.popBackStack() })
                }
                screen(Routes.SEARCH) {
                    SearchScreen(onBack = { nav.popBackStack() }, onOpenViewer = openViewer)
                }
                screen(Routes.PICKER, listOf(navArgument("albumId") { type = NavType.LongType })) {
                    PickerScreen(onBack = { nav.popBackStack() })
                }
            }
        }
    }

    // Registered after NavHost so it wins: Back exits select mode before popping the screen.
    BackHandler(enabled = main.selectionActive && route != Routes.SHARE) { main.setSelectionMode(false) }

    if (partial && route in Routes.tabs && !main.selectionActive) {
        Row(
            Modifier
                .fillMaxSize()
                .wrapContentHeight(Alignment.Bottom)
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = NAV_INSET - 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(onClick = onManagePartial)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                "Limited access · Tap to choose more photos",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }

    // ---- Bottom controls ----
    val isTab = route in Routes.tabs
    val isCollection = route == Routes.COLLECTION
    val albumId = if (isCollection) {
        (MediaCollection.parse(backStack?.arguments?.getString("key").orEmpty()) as? MediaCollection.Album)?.id
    } else {
        null
    }
    val showSelectionBar = main.selectionActive && route != Routes.SHARE && (isTab || isCollection)
    val showNav = isTab && !showSelectionBar

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        BottomArea(visible = showNav) {
            FloatingNavBar(
                current = route,
                selectionActive = main.selectionActive && route != Routes.SHARE,
                onTab = ::navigateTab,
                onCreate = { showCreate = true },
                onSelect = {
                    when (route) {
                        Routes.HOME -> {
                            selectOnArrive = true
                            navigateTab(Routes.GALLERY)
                        }
                        Routes.SHARE -> main.selectAllVisible()
                        else -> main.setSelectionMode(!main.selectionActive)
                    }
                },
            )
        }
        BottomArea(visible = showSelectionBar) {
            val n = main.selected.size
            fun confirmIfMany(title: String, label: String, verb: String, danger: Boolean, run: () -> Unit) {
                if (n > BULK_CONFIRM) bulkConfirm = BulkConfirm(title, "$verb $n items?", label, danger, run) else run()
            }
            val actions = if (route == Routes.TRASH) {
                listOf(
                    BarAction(Icons.Outlined.Restore, "Restore", {
                        confirmIfMany("Restore items?", "Restore", "Restore", danger = false, run = main::restoreSelected)
                    }),
                    BarAction(Icons.Outlined.DeleteForever, "Delete forever", { confirmDeleteForever = true }, danger = true),
                )
            } else {
                buildList {
                    add(BarAction(Icons.Outlined.IosShare, "Share", {
                        main.shareSelected { items, total ->
                            if (total > items.size) {
                                scope.launch { snackbar.showSnackbar("Sharing first ${items.size} of $total items") }
                            }
                            shareMedia(context, items)
                        }
                    }))
                    add(BarAction(Icons.Outlined.FavoriteBorder, "Favorite", main::favoriteSelected))
                    add(BarAction(Icons.Outlined.LibraryAdd, "Album", { showAlbumSheet = true }))
                    if (albumId != null) {
                        add(BarAction(Icons.Outlined.RemoveCircleOutline, "Remove", { main.removeSelectedFrom(albumId) }))
                    }
                    add(BarAction(Icons.Outlined.DeleteOutline, "Delete", {
                        confirmIfMany("Move to Trash?", "Move to Trash", "Move", danger = true, run = main::trashSelected)
                    }, danger = true))
                }
            }
            SelectionBar(count = main.selected.size, actions = actions, onClose = { main.setSelectionMode(false) })
        }
        SnackbarHost(
            snackbar,
            modifier = Modifier.navigationBarsPadding().padding(bottom = if (showNav || showSelectionBar) NAV_INSET + 24.dp else 110.dp),
        ) { data ->
            Snackbar(
                data,
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                actionColor = MaterialTheme.colorScheme.inversePrimary,
            )
        }
    }

    main.progress?.let { p ->
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 12.dp), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth(0.8f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.inverseSurface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    if (p.done > 0) "${p.label} · ${p.done}/${p.total}" else "${p.label}…",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                )
                Spacer(Modifier.height(8.dp))
                if (p.done > 0) {
                    LinearProgressIndicator(
                        progress = { p.done.toFloat() / p.total },
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.inversePrimary,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.inversePrimary,
                    )
                }
            }
        }
    }
    if (showSettings) {
        SettingsSheet(viewModel = hiltViewModel(), onDismiss = { showSettings = false })
    }
    bulkConfirm?.let { c ->
        ConfirmDialog(
            title = c.title,
            message = c.message,
            confirmLabel = c.label,
            onDismiss = { bulkConfirm = null },
        ) {
            bulkConfirm = null
            c.run()
        }
    }

    if (showCreate) {
        val withSelection = main.selectionActive && main.selected.isNotEmpty()
        NameDialog(
            title = if (withSelection) "New album with ${main.selected.size} items" else "New album",
            confirmLabel = "Create",
            onDismiss = { showCreate = false },
        ) {
            showCreate = false
            main.createAlbum(it, withSelection)
        }
    }
    if (showAlbumSheet) {
        AlbumPickerSheet(
            albums = albums,
            onDismiss = { showAlbumSheet = false },
            onPick = {
                showAlbumSheet = false
                main.addSelectedTo(it.album.id, it.album.name)
            },
            onCreateNew = {
                showAlbumSheet = false
                showNewAlbumForSelection = true
            },
        )
    }
    if (showNewAlbumForSelection) {
        NameDialog("New album", "Create", onDismiss = { showNewAlbumForSelection = false }) {
            showNewAlbumForSelection = false
            main.createAlbumFromSelection(it)
        }
    }
    if (confirmDeleteForever) {
        ConfirmDialog(
            title = "Delete permanently?",
            message = "${main.selected.size} item(s) will be removed from this device. This can't be undone.",
            confirmLabel = "Delete",
            onDismiss = { confirmDeleteForever = false },
        ) {
            confirmDeleteForever = false
            main.deleteSelectedForever()
        }
    }
}

private const val BULK_CONFIRM = 10

private class BulkConfirm(val title: String, val message: String, val label: String, val danger: Boolean, val run: () -> Unit)

/** Registers a destination and exposes its AnimatedContentScope for shared elements. */
fun NavGraphBuilder.screen(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(route, arguments = arguments) { entry ->
        CompositionLocalProvider(LocalNavScope provides this) { content(entry) }
    }
}
