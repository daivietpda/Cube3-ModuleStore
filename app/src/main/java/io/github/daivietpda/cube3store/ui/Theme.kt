package io.github.daivietpda.cube3store.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

val Accent = Color(0xFFFF9F1C)
val Good = Color(0xFF7BD88F)
val Bad = Color(0xFFFF6B6B)
val Muted = Color(0xFFB0B8C8)

@Composable
fun Cube3Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color(0xFF1B1200),
            background = Color(0xFF11151F),
            surface = Color(0xFF11151F),
            onSurface = Color(0xFFE8ECF4),
            surfaceVariant = Color(0xFF1E2535),
            onSurfaceVariant = Color(0xFFD0D6E2),
        ),
        content = content,
    )
}
