package com.smartsip.dailygk.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Category/content icon names are stored as plain strings in JSON/Room (see
 * [com.smartsip.dailygk.data.local.entity.CategoryEntity.iconName]) rather than resource ids, so
 * a content pack imported at runtime (spec section 14's expansion feature) can reference any
 * icon this map knows about without recompiling the app. An unmapped/unknown name falls back to
 * a generic [Icons.Filled.Category] glyph rather than crashing.
 */
fun resolveIcon(name: String?): ImageVector = when (name) {
    "AccountBalance" -> Icons.Filled.AccountBalance
    "History" -> Icons.Filled.History
    "Map" -> Icons.Filled.Map
    "Category" -> Icons.Filled.Category
    "Flag" -> Icons.Filled.Flag
    "Public" -> Icons.Filled.Public
    "Science" -> Icons.Filled.Science
    "Bolt" -> Icons.Filled.Bolt
    "Spa" -> Icons.Filled.Spa
    "RocketLaunch" -> Icons.Filled.RocketLaunch
    "Computer" -> Icons.Filled.Computer
    "Memory" -> Icons.Filled.Memory
    "SportsSoccer" -> Icons.Filled.SportsSoccer
    "Gavel" -> Icons.Filled.Gavel
    "MenuBook" -> Icons.Filled.MenuBook
    "Person" -> Icons.Filled.Person
    "EmojiEvents" -> Icons.Filled.EmojiEvents
    "Lightbulb" -> Icons.Filled.Lightbulb
    "Park" -> Icons.Filled.Park
    "Pets" -> Icons.Filled.Pets
    "Favorite" -> Icons.Filled.Favorite
    "LocationCity" -> Icons.Filled.LocationCity
    "Palette" -> Icons.Filled.Palette
    "CalendarMonth" -> Icons.Filled.CalendarMonth
    "AttachMoney" -> Icons.Filled.AttachMoney
    "Shield" -> Icons.Filled.Shield
    else -> Icons.Filled.Category
}
