package np.com.rebattbasnet.auramusic.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import np.com.rebattbasnet.auramusic.model.AuraAccentPalette
import np.com.rebattbasnet.auramusic.model.AuraAccentPalettes

val LocalAuraPalette = staticCompositionLocalOf { AuraAccentPalettes.first() }

val AuraShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AuraMusicTheme(
    palette: AuraAccentPalette = AuraAccentPalettes.first(),
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = LimePill,
        onPrimary = LimePillContent,
        secondary = palette.accent,
        onSecondary = Color.White,
        tertiary = AuraPurpleSoft,
        background = ObsidianBase,
        onBackground = AuraTextPrimary,
        surface = ObsidianTop,
        onSurface = AuraTextPrimary,
        surfaceVariant = Color(0xFF14121E),
        onSurfaceVariant = AuraTextSecondary,
        error = AuraRose,
        onError = Color.White
    )

    CompositionLocalProvider(LocalAuraPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AuraTypography,
            shapes = AuraShapes,
            content = content
        )
    }
}
