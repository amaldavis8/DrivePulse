package com.drivepulse.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Midnight Indigo & Violet base surfaces
val ObsidianBg = Color(0xFF070811)
val IndigoSurface = Color(0xFF111222)
val IndigoSurfaceElevated = Color(0xFF181A30)
val HairlineBorder = Color(0xFF1F2138)
val UnlitBarTrack = Color(0xFF1D1F33)
val DrivePlumFill = Color(0xFF21142D)

// Signature calm, low-brightness gradient (NO bright orange)
val VioletDeep = Color(0xFF5B21B6)
val OrchidSoft = Color(0xFF8B5CF6)
val DustyRosePlum = Color(0xFFB85D7A)
val LavenderAccent = Color(0xFFA78BFA)

// Subtle ambient hero glow stops
val GlowVioletDark = Color(0xFF3B1D7A)
val GlowVioletMid = Color(0xFF6D28D9)
val GlowRoseMuted = Color(0xFF9D446E)

// Warnings / low scores (< 80) / harsh brakes ONLY
val AmberWarning = Color(0xFFD98A4E)
val CoralSoft = Color(0xFFD95B72)

// Stealth 85/10/5 neutral controls & semantic tints
val SlateControlFill = Color(0xFF222436)
val SlateControlBorder = Color(0xFF343750)
val CoolSilver = Color(0xFF9496B0)
val NeutralBarFill = Color(0xFFD6D8E6)
val ScoreEdgeIndigo = Color(0xFF7C5CFF)
val ScoreTextNeutral = Color(0xFFEAEAF2)
val QuietMutedGrey = Color(0xFF7A7D99)
val SageMint = Color(0xFF8ED1B2)
val CoralMuted = Color(0xFFE07A8C)
val ChampagneGold = Color(0xFFD4AF6A)
val SwitchTrackActive = Color(0xFF4C3A7A)

// Action buttons (rounded-rectangle dark slate, distinct from capsule filter pills)
val ActionButtonFill = Color(0xFF1F2134)
val ActionButtonActiveFill = Color(0xFF282B44)
val ActionButtonBorder = Color(0xFF363954)
val ActionButtonActiveBorder = Color(0xFF4E5278)
val ActionButtonContent = Color(0xFFF4F4F8)

// Typography (brightened ~12–15% for daytime / in-car legibility)
val TextPrimary = Color(0xFFF4F4F8)
val TextSecondary = Color(0xFFA8ABC4)
val TextMuted = Color(0xFF8588A6)

val PulseSignatureStops = listOf(VioletDeep, OrchidSoft, DustyRosePlum)

val PulseSignatureBrush = Brush.horizontalGradient(PulseSignatureStops)

val PulseDriveRimBrush = Brush.sweepGradient(
    listOf(OrchidSoft, DustyRosePlum, VioletDeep, OrchidSoft)
)
