package com.bridge.serial.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bridge.serial.model.BridgeThemeMode

object SerialBrandColors {
    val DeepNavy = Color(0xFF070D19)
    val CardNavy = Color(0xFF101A2D)
    val CardElevated = Color(0xFF16233B)
    val CardBorder = Color(0xFF233658)
    val ElectricBlue = Color(0xFF0EA5E9)
    val ElectricCyan = Color(0xFF38BDF8)
    val EmeraldActive = Color(0xFF10B981)
    val AmberWarning = Color(0xFFF59E0B)
    val CrimsonError = Color(0xFFEF4444)
    val VioletWireGuard = Color(0xFF8B5CF6)
    val TerminalBg = Color(0xFF050912)
}

private val SerialDarkColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF041E2E),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF10B981),
    onSecondary = Color(0xFF022C22),
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color(0xFF2D1600),
    background = SerialBrandColors.DeepNavy,
    onBackground = Color(0xFFF1F5F9),
    surface = SerialBrandColors.CardNavy,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = SerialBrandColors.CardElevated,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = SerialBrandColors.CardBorder,
    error = SerialBrandColors.CrimsonError
)

private val SerialLightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626)
)

private val BridgeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun SerialBridgeTheme(
    themeMode: BridgeThemeMode,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        BridgeThemeMode.DARK -> true
        BridgeThemeMode.LIGHT -> false
        BridgeThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (useDark) SerialDarkColorScheme else SerialLightColorScheme,
        shapes = BridgeShapes,
        content = content
    )
}
