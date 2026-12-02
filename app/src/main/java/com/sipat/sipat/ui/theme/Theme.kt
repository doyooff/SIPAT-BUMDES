package com.sipat.sipat.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryGreen,
    secondary = SecondaryGreen,
    tertiary = Pink80,
    background = Color.White,     // Tetap Putih
    surface = Color.White,        // Tetap Putih
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color.Black,   // Teks Tetap Hitam
    onSurface = Color.Black       // Teks Tetap Hitam
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryGreen,
    secondary = SecondaryGreen,
    tertiary = Pink40,
    background = Color.White,
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color.Black,
    onSurface = Color.Black
)

@Composable
fun SIPATTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Warna dinamis tersedia mulai Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    // Kita paksa menggunakan LightColorScheme apa pun kondisi sistemnya
    val colorScheme = LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
