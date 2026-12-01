package com.example.gallery.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.gallery.ui.nav.Routes
import com.example.gallery.ui.theme.LocalAppColors

private data class Tab(val route: String, val icon: ImageVector, val label: String)

private val tabs = listOf(
    Tab(Routes.HOME, Icons.Outlined.Home, "Home"),
    Tab(Routes.GALLERY, Icons.Outlined.PhotoLibrary, "Gallery"),
    Tab(Routes.TRASH, Icons.Outlined.Delete, "Trash"),
    Tab(Routes.SHARE, Icons.Outlined.IosShare, "Share"),
)

/** Height of the pill and of the square select button. */
val NAV_BAR_HEIGHT = 56.dp
private val PILL_WIDTH = 236.dp
private val NAV_GAP = 10.dp
private val FAB_SIZE = 52.dp
/** How far the "+" FAB's centre sits above the pill's top edge. */
val FAB_LIFT = 22.dp

/**
 * Floating nav: fixed-width pill (4 tabs) + separate purple rounded-square select button,
 * centred as a group, with the "+" FAB centred on screen overlapping the pill's top edge.
 */
@Composable
fun FloatingNavBar(
    current: String,
    selectionActive: Boolean,
    onTab: (String) -> Unit,
    onCreate: () -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = LocalAppColors.current
    // Pill top sits FAB_LIFT below the FAB centre.
    val pillTop = FAB_SIZE / 2 + FAB_LIFT
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
            .height(NAV_BAR_HEIGHT + pillTop),
    ) {
        Row(
            Modifier.align(Alignment.BottomCenter).height(NAV_BAR_HEIGHT),
            horizontalArrangement = Arrangement.spacedBy(NAV_GAP),
        ) {
            val pillShape = RoundedCornerShape(50)
            Row(
                Modifier
                    .width(PILL_WIDTH)
                    .fillMaxHeight()
                    .softShadow(16.dp, pillShape)
                    .clip(pillShape)
                    .background(extras.navSurface)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                tabs.forEach { tab ->
                    NavItem(tab, selected = current == tab.route, onClick = { onTab(tab.route) })
                }
            }
            PurpleFab(
                icon = if (selectionActive) Icons.Outlined.Close else SelectEditIcon,
                contentDescription = if (selectionActive) "Exit select mode" else "Select",
                onClick = onSelect,
                size = NAV_BAR_HEIGHT,
                iconSize = 24.dp,
                shape = RoundedCornerShape(20.dp),
            )
        }
        PurpleFab(
            icon = Icons.Outlined.Add,
            contentDescription = "Create album",
            onClick = onCreate,
            size = FAB_SIZE,
            iconSize = 24.dp,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun NavItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "navColor",
    )
    val indicator by animateDpAsState(
        if (selected) 16.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "navIndicator",
    )
    Box(
        Modifier
            .width(44.dp)
            .fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, ripple(bounded = false, radius = 22.dp), onClick = onClick),
    ) {
        // Active indicator sits on the pill's top edge, above the icon.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .width(indicator)
                .height(3.dp)
                .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
        Icon(tab.icon, tab.label, tint = color, modifier = Modifier.align(Alignment.Center).size(22.dp))
    }
}

data class BarAction(val icon: ImageVector, val label: String, val onClick: () -> Unit, val danger: Boolean = false)

/** Contextual action bar shown while items are selected. */
@Composable
fun SelectionBar(
    count: Int,
    actions: List<BarAction>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = LocalAppColors.current
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            .softShadow(18.dp, shape)
            .clip(shape)
            .background(extras.navSurface)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(58.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            actions.forEach { action ->
                val enabled = count > 0
                val tint = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    action.danger -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = enabled, onClick = action.onClick),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(action.icon, action.label, tint = tint, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(action.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                }
            }
        }
    }
}

/** Animated swap between nav bar and selection bar. */
@Composable
fun BottomArea(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.9f, animationSpec = spring(dampingRatio = 0.7f)),
        exit = fadeOut() + scaleOut(targetScale = 0.9f),
    ) { content() }
}

