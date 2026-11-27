package com.dailyflow.core.designsystem

import androidx.compose.ui.graphics.Color

/*
 * Focus Up brand palette. These six are the exact brand colours; nothing else in the app should
 * hard-code a hex value. Screens use MaterialTheme.colorScheme roles (see Theme.kt), never these directly.
 */
val DeepPlum = Color(0xFF211B35)      // primary text, dark surfaces, logo silhouette
val ElectricViolet = Color(0xFF7656E8) // primary actions, selection, highlights
val MutedSage = Color(0xFFA8C7A0)     // success, progress, positive feedback
val SoftWhite = Color(0xFFF6F4FA)     // main background and light surfaces
val SoftCoral = Color(0xFFFF806E)     // warnings, attention, gentle urgency
val LavenderGrey = Color(0xFFD9D3E5)  // cards, borders, dividers, secondary surfaces

/*
 * Tints DERIVED from the palette, only where a role needs a shade the six colours cannot give
 * (contrast-safe text, tonal containers, dark-theme surfaces). Each notes the reason.
 */
// Light theme
internal val VioletTint = Color(0xFFE4DCFB)        // primary/secondary container: Electric Violet at ~15% on white
internal val SageTint = Color(0xFFDCEAD8)          // success container: Muted Sage lightened
internal val PlumMuted = Color(0xFF5B5470)         // secondary text: Deep Plum lightened, 7:1 on Soft White
internal val OutlineLight = Color(0xFF8D86A3)      // input borders: 3.2:1 on Soft White (WCAG non-text)
internal val CoralDeep = Color(0xFFB3412F)         // error TEXT/icons: Soft Coral darkened, 5.3:1 on Soft White
internal val SurfaceLowestLight = Color(0xFFFFFFFF)
internal val SurfaceLowLight = Color(0xFFF0EDF6)
internal val SurfaceMidLight = Color(0xFFEAE6F2)
internal val SurfaceHighLight = Color(0xFFE2DDEC)

// Dark theme (Deep Plum based)
internal val VioletLight = Color(0xFF8E72F0)       // primary in dark: Electric Violet lightened, 4.7:1 on Deep Plum
internal val VioletDeep = Color(0xFF3B2F6B)        // primary container in dark
internal val SageDeep = Color(0xFF3C5240)          // success container in dark
internal val CoralDark = Color(0xFF8A3D31)         // warning container in dark
internal val SurfaceLowestDark = Color(0xFF1A152B)
internal val SurfaceLowDark = Color(0xFF262040)
internal val SurfaceMidDark = Color(0xFF2C2548)
internal val SurfaceHighDark = Color(0xFF342C52)
internal val SurfaceHighestDark = Color(0xFF3D3560)
