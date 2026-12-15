package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Minimalist "Quiet Paper & Ink" Palette — Light Mode
val InkPrimary = Color(0xFF111827)           // Deep calm charcoal ink for primary buttons & titles
val InkSecondary = Color(0xFF1F2937)
val IndigoAccent = Color(0xFF2563EB)         // Subtle crisp cobalt for interactive highlights
val IndigoSoft = Color(0xFFEFF6FF)
val OnIndigoSoft = Color(0xFF1E40AF)

val EmeraldAccent = Color(0xFF047857)        // Money/approved green; 5.5:1 on white (WCAG 1.4.3)
val EmeraldSoft = Color(0xFFECFDF5)
val OnEmeraldSoft = Color(0xFF065F46)

val AmberAccent = Color(0xFFB45309)          // Pending/attention amber; 5.0:1 on white (WCAG 1.4.3)
val AmberSoft = Color(0xFFFFFBEB)
val OnAmberSoft = Color(0xFF92400E)

val CrimsonError = Color(0xFFDC2626)         // Crisp danger/absent red
val CrimsonSoft = Color(0xFFFEF2F2)
val OnCrimsonSoft = Color(0xFF991B1B)

val CanvasLight = Color(0xFFFAFAFA)          // Warm alabaster paper canvas
val SurfaceLight = Color(0xFFFFFFFF)         // Pure white minimalist card
val SurfaceMutedLight = Color(0xFFF3F4F6)    // Whisper-soft pill & track surface
val HairlineLight = Color(0xFFE5E7EB)        // 1dp hairline border
val OutlineLight = Color(0xFF6B7280) // input borders need 3:1 on white (WCAG 1.4.11)
val TextPrimaryLight = Color(0xFF111827)
val TextSecondaryLight = Color(0xFF4B5563) // 6.9:1 on SurfaceMutedLight; #6B7280 was 4.39:1

// Minimalist "Midnight Graphite" Palette — Dark Mode
val InkPrimaryDark = Color(0xFFF9FAFB)
val IndigoAccentDark = Color(0xFF60A5FA)
val IndigoSoftDark = Color(0xFF172554)
val EmeraldAccentDark = Color(0xFF34D399)
val EmeraldSoftDark = Color(0xFF064E3B)
val AmberAccentDark = Color(0xFFFBBF24)
val AmberSoftDark = Color(0xFF451A03)

val CanvasDark = Color(0xFF0B0F17)
val SurfaceDark = Color(0xFF131924)
val SurfaceMutedDark = Color(0xFF1C2433)
val HairlineDark = Color(0xFF232C3D)
val OutlineDark = Color(0xFF64748B)
val TextPrimaryDark = Color(0xFFF9FAFB)
val TextSecondaryDark = Color(0xFF9CA3AF)

// Legacy aliases retained so any existing references remain source-compatible
val IndigoPrimary = InkPrimary
val IndigoLight = InkSecondary
val IndigoContainer = IndigoSoft
val OnIndigoContainer = OnIndigoSoft
val EmeraldContainer = EmeraldSoft
val OnEmeraldContainer = OnEmeraldSoft
val SaffronAccent = AmberAccent
val SaffronContainer = AmberSoft
val OnSaffronContainer = OnAmberSoft
val CrimsonContainer = CrimsonSoft
val OnCrimsonContainer = OnCrimsonSoft
val SurfaceVariantLight = SurfaceMutedLight
val IndigoPrimaryDark = IndigoAccentDark
val IndigoContainerDark = IndigoSoftDark
val EmeraldContainerDark = EmeraldSoftDark
val SaffronAccentDark = AmberAccentDark
val SaffronContainerDark = AmberSoftDark
val SurfaceVariantDark = SurfaceMutedDark
