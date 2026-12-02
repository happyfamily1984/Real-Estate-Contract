package com.happyfamily.contract.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** 디자인 시안 색상 */
object Brand {
    val Blue = Color(0xFF3A57E8)
    val BlueLight = Color(0xFF6C86F5)
    val Violet = Color(0xFF7457E6)
    val Navy = Color(0xFF151B33)
    val TextSub = Color(0xFF6A7088)
    val Background = Color(0xFFF4F6FB)
    val CardTint = Color(0xFFECEFFD)
    val Divider = Color(0xFFDDE1EE)

    /** 카드 테두리 (그림자 대신 얇은 선) */
    val Border = Color(0xFFE6E9F2)
    val Green = Color(0xFF14946B)
    val GreenTint = Color(0xFFE3F5EE)
    val Orange = Color(0xFFE07B1A)
    val OrangeTint = Color(0xFFFDF0E2)
    val Red = Color(0xFFD9443A)
    val RedTint = Color(0xFFFCE9E7)

    /** 주요 버튼의 가로 그라데이션 */
    val ButtonGradient = Brush.horizontalGradient(listOf(BlueLight, Blue))

    /** 화면 배경: 차분한 단색 */
    val ScreenGradient = Brush.verticalGradient(listOf(Background, Background))
}

private val LightColors = lightColorScheme(
    primary = Brand.Blue,
    onPrimary = Color.White,
    primaryContainer = Brand.CardTint,
    onPrimaryContainer = Brand.Navy,
    secondary = Brand.Violet,
    background = Brand.Background,
    onBackground = Brand.Navy,
    surface = Color.White,
    onSurface = Brand.Navy,
    surfaceVariant = Brand.CardTint,
    onSurfaceVariant = Brand.TextSub,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Brand.CardTint,
    outline = Brand.Divider,
    outlineVariant = Brand.Divider,
)

/** 시안이 밝은 화면 기준이라 항상 밝은 테마를 쓴다. */
@Composable
fun ContractTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, content = content)
}
