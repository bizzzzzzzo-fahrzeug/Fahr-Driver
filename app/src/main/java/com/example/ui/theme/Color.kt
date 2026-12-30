package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light palette: ivory paint of a German cab (RAL 1015) with sign-black ink.
val LightBackground = Color(0xFFEFE3CC)
val LightForeground = Color(0xFF16130D)
val LightCard = Color(0xFFF8F0E0)
val LightPrimary = Color(0xFF16130D)
val LightPrimaryForeground = Color(0xFFFFD21F)
val LightSecondary = Color(0xFFE0D5BF)
val LightMutedForeground = Color(0xFF5E5646)
val LightDestructive = Color(0xFFA8201A)
val LightDestructiveForeground = Color(0xFFFFFFFF)
val LightBorder = Color(0xFFD7CCB6)

// Dark palette: night street with the roof sign lit.
val DarkBackground = Color(0xFF12110E)
val DarkForeground = Color(0xFFF4EBD8)
val DarkCard = Color(0xFF1E1C17)
val DarkPrimary = Color(0xFFFFD21F)
val DarkPrimaryForeground = Color(0xFF16130D)
val DarkSecondary = Color(0xFF2A2721)
val DarkMutedForeground = Color(0xFFA9A08D)
val DarkDestructive = Color(0xFFFF6B5E)
val DarkDestructiveForeground = Color(0xFF16130D)
val DarkBorder = Color(0xFF37332B)

// Constant object colors day and night: roof sign & German Euro number plate.
val SignFill = Color(0xFFFFD21F)
val SignInk = Color(0xFF16130D)

// Live driver-to-rider approach route colors (contrasts cleanly with yellow booking route).
val ApproachRouteLight = Color(0xFF16A34A)
val ApproachRouteDark = Color(0xFF22C55E)
val ApproachRouteCasing = Color(0xFF052E16)

val PlateFace = Color(0xFFF6F5EF)
val PlateInk = Color(0xFF16130D)
val PlateBand = Color(0xFF0A3A9C)
val PlateBandInk = Color(0xFFFFFFFF)

// Subtle depth ring colors matching Fahr repo
val LightDepthBorder = Color(0x1216130D)
val DarkDepthBorder = Color(0x1AF4EBD8)

// Compatibility aliases for status badges
val TaxiYellow = SignFill
val SignalGreen = ApproachRouteLight
val SlateInk = SignInk
val AlertRed = LightDestructive
val AmberStatus = Color(0xFFD97706)
val InfoBlue = Color(0xFF2563EB)
val PureWhite = Color(0xFFFFFFFF)
val AsphaltCard = DarkCard
