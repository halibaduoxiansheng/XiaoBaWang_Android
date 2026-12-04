package com.harley.xiaobawang.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 小霸王配色：深色底 + 经典红。
 * 只提供深色主题，复古游戏机不需要浅色模式。
 */
private val XiaoBaWangColors = darkColorScheme(
    primary = Color(0xFFE53935),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF5C1A18),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFF2B705),
    onSecondary = Color(0xFF2A1E00),
    background = Color(0xFF0E0E12),
    onBackground = Color(0xFFEDEDF2),
    surface = Color(0xFF17171D),
    onSurface = Color(0xFFEDEDF2),
    surfaceVariant = Color(0xFF23232C),
    onSurfaceVariant = Color(0xFF9E9EA8),
    outline = Color(0xFF3A3A46)
)

/**
 * 全局主题包装。
 *
 * @param content 页面内容
 */
@Composable
fun XiaoBaWangTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = XiaoBaWangColors,
        content = content
    )
}
