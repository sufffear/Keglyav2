package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.example.ui.theme.LocalVelarisPalette

private data class VelarisNavItem(
    val destination: VelarisNavDestination,
    val icon: ImageVector,
)

private val velarisNavItems = listOf(
    VelarisNavItem(VelarisNavDestination.HOME, Icons.Default.Home),
    VelarisNavItem(VelarisNavDestination.PLAN, Icons.Default.CalendarMonth),
    VelarisNavItem(VelarisNavDestination.OPORA, Icons.AutoMirrored.Filled.MenuBook),
    VelarisNavItem(VelarisNavDestination.PROGRESS, Icons.Default.Timeline),
)

internal @Composable
fun VelarisNavigation(
    currentDestination: VelarisNavDestination,
    navigate: (VelarisNavDestination) -> Unit,
) {
    val palette = LocalVelarisPalette.current
    val compact = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 340
    val selectedDestination = when (currentDestination) {
        VelarisNavDestination.WORKOUT -> VelarisNavDestination.PLAN
        else -> currentDestination
    }

    NavigationBar(
        modifier = Modifier.testTag("velaris_bottom_nav"),
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
    ) {
        velarisNavItems.forEach { item ->
            val selected = item.destination == selectedDestination
            NavigationBarItem(
                modifier = Modifier.testTag("nav_${item.destination.id}"),
                selected = selected,
                onClick = { navigate(item.destination) },
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = if (compact) item.destination.titleRu else null,
                    )
                },
                label = {
                    if (!compact) {
                        Text(
                            text = item.destination.titleRu,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = palette.onPrimaryAccent,
                    selectedTextColor = palette.primaryAccent,
                    indicatorColor = palette.primaryAccent,
                    unselectedIconColor = palette.textSecondary,
                    unselectedTextColor = palette.textSecondary,
                ),
            )
        }
    }
}
