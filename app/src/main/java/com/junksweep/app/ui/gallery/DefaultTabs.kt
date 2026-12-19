package com.junksweep.app.ui.gallery

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.ui.graphics.vector.ImageVector
import com.junksweep.app.gallery.Route
import com.junksweep.app.gallery.Source
import com.junksweep.app.gallery.folderName

/** One of the menu's own places that can also be given a tab in the bottom bar. */
class DefaultTab(val key: String, val label: String, val icon: ImageVector, val route: Route)

/** Kept in the same list as the chosen folders; the "@" tells them apart from a folder path. */
val DefaultTabs = listOf(
    DefaultTab("@favorites", "Favorites", Icons.Outlined.FavoriteBorder, Route.Grid(Source.Favorites)),
    DefaultTab("@recent", "Recent", Icons.Filled.History, Route.Grid(Source.Recent)),
    DefaultTab("@private", "Private", Icons.Filled.Lock, Route.Lock),
    DefaultTab("@bin", "Bin", Icons.Outlined.Delete, Route.Grid(Source.Trash)),
)

fun defaultTab(key: String): DefaultTab? = DefaultTabs.firstOrNull { it.key == key }

/** The name shown for a chosen tab: a menu place, or a folder. */
fun tabName(key: String): String = defaultTab(key)?.label ?: folderName(key)
