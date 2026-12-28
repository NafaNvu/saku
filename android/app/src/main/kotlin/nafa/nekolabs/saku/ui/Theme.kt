package nafa.nekolabs.saku.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Aqua = Color(0xFF5EEAD4)
private val Ink = Color(0xFF0B1012)
private val Raised = Color(0xFF151C1F)
private val Line = Color(0xFF263136)

/** Accents that tell cards apart. All are light enough for [Ink] text and icons. */
val Accents = listOf(Aqua, Color(0xFF7DD3FC), Color(0xFFC4B5FD), Color(0xFFFCD34D), Color(0xFFFDA4AF))
val HeroEnd = Color(0xFF38BDF8)

private val Colors = darkColorScheme(
    primary = Aqua,
    onPrimary = Ink,
    primaryContainer = Color(0xFF134E47),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Aqua,
    secondaryContainer = Color(0xFF134E47),
    onSecondaryContainer = Color(0xFFCCFBF1),
    background = Ink,
    surface = Ink,
    onSurfaceVariant = Color(0xFF9FB0B5),
    surfaceVariant = Raised,
    surfaceContainer = Raised,
    surfaceContainerLow = Raised,
    surfaceContainerHigh = Color(0xFF1C2529),
    surfaceContainerHighest = Color(0xFF222C31),
    outline = Color(0xFF455359),
    outlineVariant = Line,
)

private val Rounded = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SakuTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Colors, shapes = Rounded, content = content)
