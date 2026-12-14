package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// User-Specified Light Palette
val WarmCreamBg = Color(0xFFF9F7F2)         // Primary Background
val SoftAlabasterCard = Color(0xFFFFFFFF)   // Secondary Surface (Cards, Input Fields)
val SoftAlabasterWarm = Color(0xFFF2EFE9)   // Secondary Surface (Bottom Sheets, Subtle Tiles)
val PaleSageMist = Color(0xFFE6ECE8)        // Subtle Surface / Tint (Selected pills, progress tracks, tags)

val DeepForestCharcoal = Color(0xFF1E2923)  // Primary Foreground (Text) - ~13.8:1 on WarmCreamBg
val MutedOliveGray = Color(0xFF58665E)      // Secondary Foreground - ~5.8:1 on WarmCreamBg, ~5.1:1 on PaleSageMist

val DeepSageGreen = Color(0xFF4A7C59)       // Primary Brand / Action - 4.87:1 with white text
val CalmTealAccent = Color(0xFF2B7A78)      // Accent Foreground (Streaks, highlights, notifications, secondary CTAs) - 5.05:1 with white
val CalmTealWash = Color(0xFFE0EFEF)        // Soft Calm Teal pill background
val CalmTealInk = Color(0xFF1E5957)         // High-contrast teal ink on light washes

val SoftCoralAccent = Color(0xFFE07A5F)     // Warm Coral Accent (Urgent notifications, missed bars/borders)
val SoftCoralText = Color(0xFF9E3820)       // >= 5.5:1 coral text on SoftCoralBg
val SoftCoralBg = Color(0xFFFBECE8)
val SoftCoralBorder = Color(0xFFF1C6BA)

val WarmSandBorder = Color(0xFFE2DDD3)      // Borders & Dividers

// Status Colors
val TakenFillGreen = Color(0xFF4A7C59)      // Deep Sage Green
val TakenTextGreen = Color(0xFF2D593A)      // 7.1:1 on TakenBgGreen
val TakenBgGreen = Color(0xFFE6ECE8)        // Pale Sage Mist

val SkippedFillAmber = Color(0xFFD4972A)
val SkippedTextAmber = Color(0xFF784D00)    // 6.3:1 on SkippedBgAmber
val SkippedBgAmber = Color(0xFFFDF2DB)
val SkippedBorderAmber = Color(0xFFEBD4A0)

// Dark Balance Summary Card
val DarkBalanceBg = Color(0xFF1E2923)       // Deep Forest Charcoal
val DarkBalanceAccent = Color(0xFF7EC8C5)   // Soft Calm Teal highlight
val DarkBalanceMuted = Color(0xFFC5D1CA)

// Harmonized Dark Mode Palette
val DarkBackground = Color(0xFF141B17)
val DarkSurface = Color(0xFF1C2520)
val DarkSurfaceVariant = Color(0xFF24302A)
val DarkOutline = Color(0xFF33413A)
val DarkInk = Color(0xFFF4F2EC)
val DarkMuted = Color(0xFFB5C1BA)
val DarkSagePrimary = Color(0xFF7BB38B)
val DarkTealAccent = Color(0xFF6BC2BF)
val DarkCoralBg = Color(0xFF3A201A)
val DarkAmberBg = Color(0xFF352810)
val DarkTakenBg = Color(0xFF1D3324)

@Immutable
data class DoseKeeperSemanticColors(
    val cardBorder: Color,
    val sageSupportBg: Color,
    val sageSupportText: Color,
    val accentTeal: Color,
    val accentCoral: Color,
    val takenFill: Color,
    val takenText: Color,
    val takenBg: Color,
    val skippedFill: Color,
    val skippedText: Color,
    val skippedBg: Color,
    val skippedBorder: Color,
    val missedFill: Color,
    val missedText: Color,
    val missedBg: Color,
    val missedBorder: Color,
    val upcomingText: Color,
    val upcomingBg: Color,
    val darkSummaryBg: Color,
    val darkSummaryAccent: Color,
    val darkSummaryMuted: Color,
    val mutedText: Color,
    val trackBg: Color,
)

val LightDoseKeeperSemanticColors = DoseKeeperSemanticColors(
    cardBorder = WarmSandBorder,
    sageSupportBg = PaleSageMist,
    sageSupportText = DeepForestCharcoal,
    accentTeal = CalmTealAccent,
    accentCoral = SoftCoralAccent,
    takenFill = TakenFillGreen,
    takenText = TakenTextGreen,
    takenBg = TakenBgGreen,
    skippedFill = SkippedFillAmber,
    skippedText = SkippedTextAmber,
    skippedBg = SkippedBgAmber,
    skippedBorder = SkippedBorderAmber,
    missedFill = SoftCoralAccent,
    missedText = SoftCoralText,
    missedBg = SoftCoralBg,
    missedBorder = SoftCoralBorder,
    upcomingText = CalmTealInk,
    upcomingBg = CalmTealWash,
    darkSummaryBg = DarkBalanceBg,
    darkSummaryAccent = DarkBalanceAccent,
    darkSummaryMuted = DarkBalanceMuted,
    mutedText = MutedOliveGray,
    trackBg = PaleSageMist,
)

val DarkDoseKeeperSemanticColors = DoseKeeperSemanticColors(
    cardBorder = DarkOutline,
    sageSupportBg = Color(0xFF233229),
    sageSupportText = DarkInk,
    accentTeal = DarkTealAccent,
    accentCoral = Color(0xFFEA9078),
    takenFill = DarkSagePrimary,
    takenText = Color(0xFF9AD0AA),
    takenBg = DarkTakenBg,
    skippedFill = SkippedFillAmber,
    skippedText = Color(0xFFF5CA72),
    skippedBg = DarkAmberBg,
    skippedBorder = Color(0xFF604A1A),
    missedFill = Color(0xFFEA9078),
    missedText = Color(0xFFF5B19E),
    missedBg = DarkCoralBg,
    missedBorder = Color(0xFF68382D),
    upcomingText = DarkTealAccent,
    upcomingBg = Color(0xFF1A3736),
    darkSummaryBg = Color(0xFF101814),
    darkSummaryAccent = DarkTealAccent,
    darkSummaryMuted = DarkBalanceMuted,
    mutedText = DarkMuted,
    trackBg = Color(0xFF28372F),
)
