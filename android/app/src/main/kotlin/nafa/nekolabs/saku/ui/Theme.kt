package nafa.nekolabs.saku.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Aqua = Color(0xFF5EEAD4)
private val Ink = Color(0xFF0E1112)
private val Raised = Color(0xFF171B1D)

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
    surfaceVariant = Raised,
    surfaceContainer = Raised,
    surfaceContainerLow = Raised,
    surfaceContainerHigh = Color(0xFF1F2527),
    surfaceContainerHighest = Color(0xFF262D30),
)

@Composable
fun SakuTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Colors, content = content)
