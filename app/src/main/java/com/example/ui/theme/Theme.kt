package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.PortalRole

data class TractorPortalColors(
    val isDriverTheme: Boolean,
    val headerGradientStart: Color,
    val headerGradientEnd: Color,
    val headerTextPrimary: Color,
    val headerTextSecondary: Color,
    val bottomBarContainer: Color,
    val bottomBarContent: Color,
    val bottomBarInactive: Color,
    val centerFabBg: Color,
    val centerFabIcon: Color,
    val primaryActionBg: Color,
    val primaryActionText: Color,
    val sectionHeaderBg: Color,
    val sectionHeaderText: Color,
    val statCard1Bg: Color,
    val statCard2Bg: Color,
    val statCard3Bg: Color,
    val statCard4Bg: Color,
    val scaffoldBg: Color,
    val cardBorder: Color
)

private val DriverPortalColors = TractorPortalColors(
    isDriverTheme = true,
    headerGradientStart = DriverRedDeep,
    headerGradientEnd = DriverRedAccent,
    headerTextPrimary = Color.White,
    headerTextSecondary = TextOnDarkMuted,
    bottomBarContainer = DriverRedPrimary,
    bottomBarContent = Color.White,
    bottomBarInactive = Color(0xFFFFCDD2),
    centerFabBg = Color.White,
    centerFabIcon = DriverRedAccent,
    primaryActionBg = DriverRedAccent,
    primaryActionText = Color.White,
    sectionHeaderBg = DriverRedPrimary,
    sectionHeaderText = Color.White,
    statCard1Bg = Color.White,
    statCard2Bg = Color.White,
    statCard3Bg = Color.White,
    statCard4Bg = Color.White,
    scaffoldBg = DriverScaffoldBg,
    cardBorder = Color(0xFFEDE4E4)
)

private val OwnerPortalColors = TractorPortalColors(
    isDriverTheme = false,
    headerGradientStart = Color.White,
    headerGradientEnd = Color(0xFFF9FAFB),
    headerTextPrimary = OwnerBlackPrimary,
    headerTextSecondary = TextSecondaryDark,
    bottomBarContainer = Color.White,
    bottomBarContent = OwnerBlackPrimary,
    bottomBarInactive = Color(0xFF6B7280),
    centerFabBg = OwnerBlackPrimary,
    centerFabIcon = Color.White,
    primaryActionBg = OwnerBlackPrimary,
    primaryActionText = Color.White,
    sectionHeaderBg = Color.White,
    sectionHeaderText = OwnerBlackPrimary,
    statCard1Bg = PastelGreenCard,
    statCard2Bg = PastelBlueCard,
    statCard3Bg = PastelMintCard,
    statCard4Bg = PastelPeachCard,
    scaffoldBg = OwnerScaffoldBg,
    cardBorder = OwnerBorderLight
)

val LocalPortalColors = staticCompositionLocalOf { DriverPortalColors }

private val DriverColorScheme = lightColorScheme(
    primary = DriverRedAccent,
    onPrimary = Color.White,
    primaryContainer = DriverRedLightSurface,
    onPrimaryContainer = DriverRedDeep,
    secondary = AgriGreen,
    onSecondary = Color.White,
    secondaryContainer = AgriGreenLight,
    onSecondaryContainer = AgriGreen,
    background = DriverScaffoldBg,
    onBackground = TextPrimaryDark,
    surface = Color.White,
    onSurface = TextPrimaryDark,
    surfaceVariant = Color(0xFFF3EEEE),
    onSurfaceVariant = TextSecondaryDark,
    outline = Color(0xFFE0D5D5)
)

private val OwnerColorScheme = lightColorScheme(
    primary = OwnerBlackPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDEDEF),
    onPrimaryContainer = OwnerBlackPrimary,
    secondary = DriverRedAccent,
    onSecondary = Color.White,
    secondaryContainer = AgriGreenLight,
    onSecondaryContainer = AgriGreen,
    background = OwnerScaffoldBg,
    onBackground = OwnerBlackPrimary,
    surface = Color.White,
    onSurface = OwnerBlackPrimary,
    surfaceVariant = Color(0xFFF1F3F5),
    onSurfaceVariant = TextSecondaryDark,
    outline = OwnerBorderLight
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun TractorBondhuTheme(
    portalRole: PortalRole = PortalRole.DRIVER,
    content: @Composable () -> Unit
) {
    val colorScheme = DriverColorScheme
    val portalColors = DriverPortalColors

    CompositionLocalProvider(LocalPortalColors provides portalColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
