package com.museai.container.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Semantic color tokens with a light and a dark value each.
 * Every text/background pair used in the app is checked against WCAG AA in ContrastTest.
 */
object MuseColors {
    /** Snapshot state, so every reader recomposes when the theme flips. */
    var isDark by mutableStateOf(false)
        internal set

    val CanvasBg: Color get() = if (isDark) Color(0xFF0F1115) else Color(0xFFF4F5F7)
    val SurfaceWhite: Color get() = if (isDark) Color(0xFF181B21) else Color(0xFFFFFFFF)
    val SurfaceSoft: Color get() = if (isDark) Color(0xFF21252D) else Color(0xFFEEF0F3)
    val SurfaceMuted: Color get() = if (isDark) Color(0xFF2E333D) else Color(0xFFDFE2E8)
    val BorderSubtle: Color get() = if (isDark) Color(0xFF282D36) else Color(0xFFE3E5EA)
    val BorderStrong: Color get() = if (isDark) Color(0xFF4A5262) else Color(0xFFC4C9D3)
    val TextPrimary: Color get() = if (isDark) Color(0xFFF1F3F6) else Color(0xFF14161B)
    val TextSecondary: Color get() = if (isDark) Color(0xFFB4BAC6) else Color(0xFF4B505C)
    val TextMuted: Color get() = if (isDark) Color(0xFF9BA2B0) else Color(0xFF5E6472)
    val Accent: Color get() = if (isDark) Color(0xFFFF8F5A) else Color(0xFFC2410C)
    val AccentSoft: Color get() = if (isDark) Color(0xFF3A2216) else Color(0xFFFFEDE3)
    val AccentBorder: Color get() = if (isDark) Color(0xFF6B3A20) else Color(0xFFF2C4A8)
    val AccentText: Color get() = if (isDark) Color(0xFFFFB08A) else Color(0xFFA8360A)
    val InkOnAccent: Color get() = if (isDark) Color(0xFF1C0E06) else Color(0xFFFFFFFF)
    val StatusLive: Color get() = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
    val StatusLiveBg: Color get() = if (isDark) Color(0xFF14301F) else Color(0xFFE3F5E9)
    val StatusLiveText: Color get() = if (isDark) Color(0xFF86EFAC) else Color(0xFF14632F)
    val StatusInfo: Color get() = if (isDark) Color(0xFF7FB0FF) else Color(0xFF2563EB)
    val StatusInfoBg: Color get() = if (isDark) Color(0xFF17263F) else Color(0xFFE6EEFF)
    val StatusInfoText: Color get() = if (isDark) Color(0xFFA9C9FF) else Color(0xFF1B4DB8)
    val StatusWarn: Color get() = if (isDark) Color(0xFFF5B041) else Color(0xFFB45309)
    val StatusWarnBg: Color get() = if (isDark) Color(0xFF3A2A10) else Color(0xFFFEF1DC)
    val StatusWarnText: Color get() = if (isDark) Color(0xFFFBCB78) else Color(0xFF8A3F06)
    val StatusDanger: Color get() = if (isDark) Color(0xFFFF7A8A) else Color(0xFFC8283F)
    val StatusDangerBg: Color get() = if (isDark) Color(0xFF3D181E) else Color(0xFFFCE8EB)
    val StatusDangerText: Color get() = if (isDark) Color(0xFFFFA6B0) else Color(0xFF9C1B31)
    val InkOnDanger: Color get() = if (isDark) Color(0xFF2A0A0F) else Color(0xFFFFFFFF)
    val UserBubble: Color get() = if (isDark) Color(0xFF2B3240) else Color(0xFF22262F)
    val UserBubbleBorder: Color get() = if (isDark) Color(0xFF3A4354) else Color(0xFF22262F)
    val UserBubbleMeta: Color get() = if (isDark) Color(0xFFB4BAC6) else Color(0xFFC3C8D2)
}

private fun museColorScheme(dark: Boolean) = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = MuseColors.Accent,
    onPrimary = MuseColors.InkOnAccent,
    primaryContainer = MuseColors.AccentSoft,
    onPrimaryContainer = MuseColors.AccentText,
    secondaryContainer = MuseColors.AccentSoft,
    onSecondaryContainer = MuseColors.AccentText,
    background = MuseColors.CanvasBg,
    onBackground = MuseColors.TextPrimary,
    surface = MuseColors.SurfaceWhite,
    onSurface = MuseColors.TextPrimary,
    surfaceVariant = MuseColors.SurfaceSoft,
    onSurfaceVariant = MuseColors.TextSecondary,
    surfaceContainer = MuseColors.SurfaceWhite,
    surfaceContainerHigh = MuseColors.SurfaceWhite,
    surfaceContainerLow = MuseColors.SurfaceWhite,
    outline = MuseColors.BorderStrong,
    outlineVariant = MuseColors.BorderSubtle,
    error = MuseColors.StatusDanger,
    onError = MuseColors.InkOnDanger
)

val MuseTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.5).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun MuseVaultTheme(
    dark: Boolean = false,
    content: @Composable () -> Unit
) {
    if (MuseColors.isDark != dark) MuseColors.isDark = dark
    MaterialTheme(
        colorScheme = remember(dark) { museColorScheme(dark) },
        typography = MuseTypography,
        content = content
    )
}

@Composable
fun MonitorCanvasBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MuseColors.CanvasBg),
        content = content
    )
}

@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color = MuseColors.SurfaceWhite,
    borderColor: Color = MuseColors.BorderSubtle,
    borderWidth: Dp = 1.dp,
    shadowElevation: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor),
            shadowElevation = shadowElevation,
            content = content
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor),
            shadowElevation = shadowElevation,
            content = content
        )
    }
}

fun avatarPresetVector(preset: AvatarIconPreset): ImageVector? = when (preset) {
    AvatarIconPreset.INITIALS -> null
    AvatarIconPreset.PERSON -> Icons.Rounded.Person
    AvatarIconPreset.HEADPHONES -> Icons.Rounded.Headphones
    AvatarIconPreset.WORK -> Icons.Rounded.WorkOutline
    AvatarIconPreset.CODE -> Icons.Rounded.Code
    AvatarIconPreset.FACE -> Icons.Rounded.Face
    AvatarIconPreset.BOLT -> Icons.Rounded.Bolt
}

private val avatarCache = LruCache<String, ImageBitmap>(24)

@Composable
fun AccountAvatar(
    account: MuseAccount,
    size: Dp = 46.dp,
    showLiveDot: Boolean = false,
    modifier: Modifier = Modifier
) {
    // Decode off the main thread and share the result between every place showing this avatar.
    val path = account.avatarPath
    val bitmap by produceState(initialValue = path?.let { avatarCache.get(it) }, path) {
        value = path?.let { p ->
            avatarCache.get(p) ?: withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(p)?.asImageBitmap() }.getOrNull()
            }?.also { avatarCache.put(p, it) }
        }
    }
    val iconVector = avatarPresetVector(AvatarIconPreset.fromId(account.avatarIconId))

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = "Avatar ${account.label}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(1.5.dp, account.accentColor.copy(alpha = 0.45f), CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(account.accentColor),
                contentAlignment = Alignment.Center
            ) {
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = "Avatar ${account.label}",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.48f)
                    )
                } else {
                    Text(
                        text = account.initials,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = (size.value * 0.33f).sp
                        ),
                        color = Color.White
                    )
                }
            }
        }

        if (showLiveDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(MuseColors.SurfaceWhite)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(MuseColors.StatusLive)
            )
        }
    }
}
