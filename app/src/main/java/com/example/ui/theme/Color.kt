package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light Palette - Clean DevOps Telemetry
val LightBackground = Color(0xFFF6F8FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEAEFF5)
val LightSurfaceContainerLow = Color(0xFFF0F4F9)
val LightSurfaceContainerHigh = Color(0xFFE2E8F0)
val LightPrimary = Color(0xFF0F5CE6)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFDCE7FF)
val LightOnPrimaryContainer = Color(0xFF001B4D)
val LightSecondary = Color(0xFF0D9488)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFCCFBF1)
val LightOnSecondaryContainer = Color(0xFF042F2E)
val LightTertiary = Color(0xFF4F46E5)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFE0E7FF)
val LightOnTertiaryContainer = Color(0xFF1E1B4B)
val LightError = Color(0xFFDC2626)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFEE2E2)
val LightOnErrorContainer = Color(0xFF7F1D1D)
val LightOnBackground = Color(0xFF0F172A)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF475569)
val LightOutline = Color(0xFFCBD5E1)
val LightOutlineVariant = Color(0xFFE2E8F0)

// Dark Palette - Midnight DevOps Slate
val DarkBackground = Color(0xFF0D1117)
val DarkSurface = Color(0xFF161B22)
val DarkSurfaceVariant = Color(0xFF21262D)
val DarkSurfaceContainerLow = Color(0xFF12171E)
val DarkSurfaceContainerHigh = Color(0xFF262C36)
val DarkPrimary = Color(0xFF58A6FF)
val DarkOnPrimary = Color(0xFF00244D)
val DarkPrimaryContainer = Color(0xFF11315B)
val DarkOnPrimaryContainer = Color(0xFFD6E6FF)
val DarkSecondary = Color(0xFF2DD4BF)
val DarkOnSecondary = Color(0xFF003731)
val DarkSecondaryContainer = Color(0xFF0E3B37)
val DarkOnSecondaryContainer = Color(0xFFCCFBF1)
val DarkTertiary = Color(0xFFA5B4FC)
val DarkOnTertiary = Color(0xFF1E1B4B)
val DarkTertiaryContainer = Color(0xFF2A265E)
val DarkOnTertiaryContainer = Color(0xFFE0E7FF)
val DarkError = Color(0xFFF85149)
val DarkOnError = Color(0xFF490202)
val DarkErrorContainer = Color(0xFF491215)
val DarkOnErrorContainer = Color(0xFFFFD8D6)
val DarkOnBackground = Color(0xFFE6EDF3)
val DarkOnSurface = Color(0xFFE6EDF3)
val DarkOnSurfaceVariant = Color(0xFF8B949E)
val DarkOutline = Color(0xFF30363D)
val DarkOutlineVariant = Color(0xFF21262D)

@Immutable
data class TailDeskStatusColors(
    val online: Color,
    val onlineContainer: Color,
    val onOnlineContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val booting: Color,
    val bootingContainer: Color,
    val onBootingContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val neutral: Color,
    val neutralContainer: Color,
    val onNeutralContainer: Color,
    val viewerBarSurface: Color,
    val viewerBarOnSurface: Color
)

val LightStatusColors = TailDeskStatusColors(
    online = Color(0xFF0D9488),
    onlineContainer = Color(0xFFCCFBF1),
    onOnlineContainer = Color(0xFF115E59),
    warning = Color(0xFFD97706),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF92400E),
    booting = Color(0xFF0F5CE6),
    bootingContainer = Color(0xFFDBEAFE),
    onBootingContainer = Color(0xFF1E3A8A),
    danger = Color(0xFFDC2626),
    dangerContainer = Color(0xFFFEE2E2),
    onDangerContainer = Color(0xFF991B1B),
    neutral = Color(0xFF64748B),
    neutralContainer = Color(0xFFE2E8F0),
    onNeutralContainer = Color(0xFF334155),
    viewerBarSurface = Color(0xEB0F172A),
    viewerBarOnSurface = Color(0xFFF1F5F9)
)

val DarkStatusColors = TailDeskStatusColors(
    online = Color(0xFF2DD4BF),
    onlineContainer = Color(0xFF0F3D39),
    onOnlineContainer = Color(0xFF99F6E4),
    warning = Color(0xFFF59E0B),
    warningContainer = Color(0xFF422C08),
    onWarningContainer = Color(0xFFFDE68A),
    booting = Color(0xFF58A6FF),
    bootingContainer = Color(0xFF132D4F),
    onBootingContainer = Color(0xFFBFDBFE),
    danger = Color(0xFFF85149),
    dangerContainer = Color(0xFF491215),
    onDangerContainer = Color(0xFFFECACA),
    neutral = Color(0xFF8B949E),
    neutralContainer = Color(0xFF262C36),
    onNeutralContainer = Color(0xFFC9D1D9),
    viewerBarSurface = Color(0xEB0D1117),
    viewerBarOnSurface = Color(0xFFE6EDF3)
)
