package com.example.eldenele.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    secondary = LightSecondary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer
)
private val BlackColorScheme = darkColorScheme(
    background = BlackBackground,
    surface = BlackSurface,
    primary = BlackPrimary,
    onPrimary = BlackOnPrimary,
    secondary = BlackSecondary,
    surfaceVariant = BlackSurfaceVariant,
    primaryContainer = BlackPrimaryContainer,
    onPrimaryContainer = BlackOnPrimaryContainer,
    errorContainer = BlackErrorContainer,
    onSurface = BlackOnSurface,
    onBackground = BlackOnBackground
)

@Composable
fun EldenEleTheme(
    isBlackMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (isBlackMode) BlackColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isBlackMode
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}