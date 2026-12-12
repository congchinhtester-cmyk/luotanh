package com.luotanh.gallery.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Bg = Color(0xFF0E0E14)
val BgTop = Color(0xFF1B1530)
val Surface1 = Color(0xFF1C1C26)
val Surface2 = Color(0xFF262633)
val Pink = Color(0xFFFF4F7B)
val Orange = Color(0xFFFF8A5B)
val KeepGreen = Color(0xFF2EE59D)
val DeleteRed = Color(0xFFFF4D67)
val TextDim = Color(0xFF9A9AB0)

val BgBrush = Brush.verticalGradient(listOf(BgTop, Bg, Bg))
val AccentBrush = Brush.linearGradient(listOf(Pink, Orange))

@Composable
fun LuotAnhTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pink,
            onPrimary = Color.White,
            secondary = Orange,
            background = Bg,
            surface = Surface1,
            surfaceVariant = Surface2,
            onBackground = Color.White,
            onSurface = Color.White,
            error = DeleteRed,
        ),
        content = content,
    )
}

private val dateFmt = SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale("vi", "VN"))

fun formatDate(millis: Long): String = if (millis <= 0) "" else dateFmt.format(Date(millis))

fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
