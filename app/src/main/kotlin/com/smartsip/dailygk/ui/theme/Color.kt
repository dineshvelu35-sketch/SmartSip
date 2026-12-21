package com.smartsip.dailygk.ui.theme

import androidx.compose.ui.graphics.Color

// Exact brand palette. Mirrors res/values/colors.xml 1:1 so the XML
// splash theme and the Compose runtime theme never visually disagree.
val PrimaryIndigo = Color(0xFF312E81)
val SecondaryPurple = Color(0xFF6366F1)
val AccentAmber = Color(0xFFF59E0B)
val SuccessGreen = Color(0xFF10B981)
val ErrorRed = Color(0xFFEF4444)

val LightBackground = Color(0xFFF8FAFC)
// A step darker than the background, so tiles and cards that use surfaceVariant (achievement and
// passport tiles, the calendar's fact card) are visible in Light mode instead of blending in.
val LightSurfaceVariant = Color(0xFFE9ECF3)
val LightCard = Color(0xFFFFFFFF)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF64748B)

val DarkBackground = Color(0xFF0F172A)
val DarkCard = Color(0xFF1E293B)
val DarkTextPrimary = Color(0xFFF8FAFC)
val DarkTextSecondary = Color(0xFFCBD5E1)

val OnPrimaryWhite = Color(0xFFFFFFFF)

// Explicit container tones for "correct" (green), "incorrect" (red) and "selected" (brand)
// states used by quiz answer highlighting, achievement/calendar badges and selection rows
// (bug fix: Material3's lightColorScheme()/darkColorScheme() fall back to its own default
// baseline swatches for any container role not passed in explicitly, which meant the
// "correct answer" highlight was silently rendering as Material's stock muted pink/mauve
// tertiaryContainer instead of brand green). Light/dark pairs are tuned for contrast against
// their respective on-color rather than reusing one mid-tone everywhere.
val SuccessContainerLight = Color(0xFFD1FAE5)
val OnSuccessContainerLight = Color(0xFF065F46)
val SuccessContainerDark = Color(0xFF064E3B)
val OnSuccessContainerDark = Color(0xFFD1FAE5)

val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF991B1B)
val ErrorContainerDark = Color(0xFF7F1D1D)
val OnErrorContainerDark = Color(0xFFFEE2E2)

val PrimaryContainerLight = Color(0xFFE0E7FF)
val OnPrimaryContainerLight = Color(0xFF312E81)
val PrimaryContainerDark = Color(0xFF3730A3)
val OnPrimaryContainerDark = Color(0xFFE0E7FF)
