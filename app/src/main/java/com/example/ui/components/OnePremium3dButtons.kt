package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.DeepBlueCard
import com.example.ui.theme.DeepBlueElevated
import com.example.ui.theme.DeepBlueFoundation
import com.example.ui.theme.DeepBlueLip
import com.example.ui.theme.DeepBlueSurface
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueCore
import com.example.ui.theme.ElectricBlueHighlight
import com.example.ui.theme.ElectricBlueLip
import com.example.ui.theme.GlassBlueBorder
import com.example.ui.theme.GlassWhiteHighlight
import com.example.ui.theme.ShadowBlueGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

enum class OneButtonVariant {
    ELECTRIC_PRIMARY,
    DEEP_RELIEF,
    LUMINOUS_BLUE,
    GLASS_SECONDARY,
    DANGER_GLASS
}

enum class OneActionVisualState {
    IDLE,
    LOADING,
    SUCCESS,
    ERROR
}

@Composable
fun rememberPrefersReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        }.getOrDefault(false)
    }
}

private data class One3dStyleSpec(
    val fillBrush: Brush,
    val lipColor: Color,
    val borderBrush: Brush,
    val contentColor: Color,
    val shadowColor: Color,
    val badgeBg: Color,
    val badgeContentColor: Color
)

@Composable
private fun resolveOne3dStyle(
    variant: OneButtonVariant,
    enabled: Boolean,
    feedbackState: OneActionVisualState
): One3dStyleSpec {
    if (!enabled && feedbackState != OneActionVisualState.LOADING) {
        val disabledBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF16223A), Color(0xFF10192D))
        )
        return One3dStyleSpec(
            fillBrush = disabledBrush,
            lipColor = Color(0xFF0A101E),
            borderBrush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.03f))
            ),
            contentColor = TextMuted,
            shadowColor = Color.Transparent,
            badgeBg = Color(0xFF1C2944),
            badgeContentColor = TextMuted
        )
    }

    if (feedbackState == OneActionVisualState.SUCCESS) {
        return One3dStyleSpec(
            fillBrush = Brush.verticalGradient(listOf(Color(0xFF0DA674), Color(0xFF057A55))),
            lipColor = Color(0xFF034D36),
            borderBrush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.42f), CryptoGreen.copy(alpha = 0.65f))
            ),
            contentColor = Color.White,
            shadowColor = CryptoGreen.copy(alpha = 0.45f),
            badgeBg = Color.White.copy(alpha = 0.18f),
            badgeContentColor = Color.White
        )
    }

    if (feedbackState == OneActionVisualState.ERROR) {
        return One3dStyleSpec(
            fillBrush = Brush.verticalGradient(listOf(Color(0xFFD93855), Color(0xFF9F1D36))),
            lipColor = Color(0xFF660F20),
            borderBrush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.35f), CryptoRed.copy(alpha = 0.65f))
            ),
            contentColor = Color.White,
            shadowColor = CryptoRed.copy(alpha = 0.45f),
            badgeBg = Color.White.copy(alpha = 0.16f),
            badgeContentColor = Color.White
        )
    }

    return when (variant) {
        OneButtonVariant.ELECTRIC_PRIMARY -> One3dStyleSpec(
            fillBrush = Brush.linearGradient(
                colors = listOf(ElectricBlueBright, ElectricBlueCore, Color(0xFF1043C9))
            ),
            lipColor = ElectricBlueLip,
            borderBrush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.48f), ElectricBlueHighlight.copy(alpha = 0.55f))
            ),
            contentColor = Color.White,
            shadowColor = ShadowBlueGlow,
            badgeBg = Color.White.copy(alpha = 0.18f),
            badgeContentColor = Color.White
        )

        OneButtonVariant.DEEP_RELIEF -> One3dStyleSpec(
            fillBrush = Brush.verticalGradient(
                colors = listOf(DeepBlueElevated, DeepBlueCard, DeepBlueSurface)
            ),
            lipColor = DeepBlueLip,
            borderBrush = Brush.linearGradient(
                colors = listOf(GlassBlueBorder, Color.White.copy(alpha = 0.10f))
            ),
            contentColor = Color.White,
            shadowColor = Color(0x88040C1E),
            badgeBg = ElectricBlueCore.copy(alpha = 0.24f),
            badgeContentColor = ElectricBlueHighlight
        )

        OneButtonVariant.LUMINOUS_BLUE -> One3dStyleSpec(
            fillBrush = Brush.linearGradient(
                colors = listOf(Color(0xFF1D74FF), Color(0xFF0E47C2), DeepBlueElevated)
            ),
            lipColor = Color(0xFF082775),
            borderBrush = Brush.linearGradient(
                colors = listOf(ElectricBlueHighlight.copy(alpha = 0.72f), Color.White.copy(alpha = 0.24f))
            ),
            contentColor = Color.White,
            shadowColor = ElectricBlueHighlight.copy(alpha = 0.42f),
            badgeBg = Color.White.copy(alpha = 0.16f),
            badgeContentColor = Color.White
        )

        OneButtonVariant.GLASS_SECONDARY -> One3dStyleSpec(
            fillBrush = Brush.verticalGradient(
                colors = listOf(Color(0xCC162D59), Color(0xCC0D1E3F))
            ),
            lipColor = Color(0xFF061024),
            borderBrush = Brush.linearGradient(
                colors = listOf(GlassWhiteHighlight, GlassBlueBorder)
            ),
            contentColor = Color.White,
            shadowColor = Color(0x5508193A),
            badgeBg = ElectricBlueBright.copy(alpha = 0.18f),
            badgeContentColor = ElectricBlueHighlight
        )

        OneButtonVariant.DANGER_GLASS -> One3dStyleSpec(
            fillBrush = Brush.verticalGradient(
                colors = listOf(Color(0x38FF4D6A), Color(0x24991B35))
            ),
            lipColor = Color(0xFF420D1A),
            borderBrush = Brush.linearGradient(
                colors = listOf(CryptoRed.copy(alpha = 0.55f), Color.White.copy(alpha = 0.14f))
            ),
            contentColor = Color(0xFFFF8599),
            shadowColor = CryptoRed.copy(alpha = 0.25f),
            badgeBg = CryptoRed.copy(alpha = 0.18f),
            badgeContentColor = Color(0xFFFF9AAD)
        )
    }
}

@Composable
fun OnePrimary3dButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: OneButtonVariant = OneButtonVariant.ELECTRIC_PRIMARY,
    icon: ImageVector? = null,
    isLoading: Boolean = false,
    loadingText: String? = null,
    actionState: OneActionVisualState = if (isLoading) OneActionVisualState.LOADING else OneActionVisualState.IDLE,
    enabled: Boolean = true,
    height: Dp = 54.dp,
    cornerRadius: Dp = 18.dp,
    fontSize: TextUnit = 14.sp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    testTag: String = "one_3d_button"
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val effectiveState = if (isLoading) OneActionVisualState.LOADING else actionState
    val isInteractive = enabled && !isLoading
    val spec = resolveOne3dStyle(variant = variant, enabled = enabled, feedbackState = effectiveState)

    val targetScale = when {
        reducedMotion || !isInteractive -> 1f
        isPressed -> 0.968f
        isHovered -> 1.015f
        else -> 1f
    }
    val targetTranslationY = when {
        reducedMotion || !isInteractive -> 0f
        isPressed -> 5f
        isHovered -> -3f
        else -> 0f
    }
    val targetRotationX = when {
        reducedMotion || !isInteractive -> 0f
        isPressed -> -2.8f
        isHovered -> 2.2f
        else -> 0f
    }
    val targetElevation = when {
        !enabled && !isLoading -> 0.dp
        isPressed -> 3.dp
        isHovered -> 16.dp
        else -> 10.dp
    }

    val animSpecFloat = if (reducedMotion) {
        tween<Float>(durationMillis = 0)
    } else {
        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
    }
    val scale by animateFloatAsState(targetScale, animSpecFloat, label = "btn_scale")
    val translationY by animateFloatAsState(targetTranslationY, animSpecFloat, label = "btn_ty")
    val rotationX by animateFloatAsState(targetRotationX, animSpecFloat, label = "btn_rx")
    val iconScale by animateFloatAsState(
        targetValue = if (!reducedMotion && isPressed && isInteractive) 1.12f else 1f,
        animationSpec = if (reducedMotion) tween(0) else tween(160, easing = FastOutSlowInEasing),
        label = "btn_icon_scale"
    )
    val shadowDp by animateDpAsState(
        targetValue = targetElevation,
        animationSpec = if (reducedMotion) tween(0) else tween(180),
        label = "btn_shadow"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val lipHeightDp = if (isPressed && isInteractive) 1.5.dp else 3.5.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.translationY = translationY
                this.rotationX = rotationX
                cameraDistance = 14f * density
            }
            .shadow(
                elevation = shadowDp,
                shape = shape,
                ambientColor = spec.shadowColor,
                spotColor = spec.shadowColor
            )
            .clip(shape)
            .background(spec.lipColor)
            .hoverable(interactionSource = interactionSource, enabled = isInteractive)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.28f)),
                enabled = isInteractive,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        // Upper 3D glass face raised above bottom 3D bevel lip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height - lipHeightDp)
                .clip(shape)
                .background(spec.fillBrush)
                .border(1.dp, spec.borderBrush, shape)
                .drawWithContent {
                    drawContent()
                    // Subtle glass top specular sheen
                    if (enabled || isLoading) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isHovered) 0.24f else 0.16f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = size.height * 0.48f
                            ),
                            topLeft = Offset(1f, 1f),
                            size = Size(size.width - 2f, size.height * 0.48f),
                            cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                        )
                    }
                }
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            when (effectiveState) {
                OneActionVisualState.LOADING -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = spec.contentColor,
                            strokeWidth = 2.3.dp
                        )
                        val labelToShow = loadingText ?: text
                        if (labelToShow.isNotBlank()) {
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = labelToShow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = fontSize,
                                    color = spec.contentColor
                                )
                            )
                        }
                    }
                }

                OneActionVisualState.SUCCESS -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Succès",
                            tint = spec.contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = fontSize,
                                color = spec.contentColor
                            )
                        )
                    }
                }

                OneActionVisualState.ERROR -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Erreur",
                            tint = spec.contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = fontSize,
                                color = spec.contentColor
                            )
                        )
                    }
                }

                OneActionVisualState.IDLE -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = spec.contentColor,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = fontSize,
                                color = spec.contentColor
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun One3dActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: OneButtonVariant = OneButtonVariant.DEEP_RELIEF,
    subLabel: String = "",
    badgeText: String? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    compact: Boolean = false,
    testTag: String = "one_3d_tile"
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isInteractive = enabled && !isLoading

    val spec = resolveOne3dStyle(
        variant = variant,
        enabled = enabled,
        feedbackState = if (isLoading) OneActionVisualState.LOADING else OneActionVisualState.IDLE
    )

    val animFloat = if (reducedMotion) {
        tween<Float>(0)
    } else {
        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
    }
    val scale by animateFloatAsState(
        targetValue = when {
            reducedMotion || !isInteractive -> 1f
            isPressed -> 0.96f
            isHovered -> 1.02f
            else -> 1f
        },
        animationSpec = animFloat,
        label = "tile_scale"
    )
    val translationY by animateFloatAsState(
        targetValue = when {
            reducedMotion || !isInteractive -> 0f
            isPressed -> 5f
            isHovered -> -4f
            else -> 0f
        },
        animationSpec = animFloat,
        label = "tile_ty"
    )
    val rotationX by animateFloatAsState(
        targetValue = when {
            reducedMotion || !isInteractive -> 0f
            isPressed -> -3.5f
            isHovered -> 3f
            else -> 0f
        },
        animationSpec = animFloat,
        label = "tile_rx"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (!reducedMotion && isPressed && isInteractive) 1.15f else if (!reducedMotion && isHovered) 1.07f else 1f,
        animationSpec = if (reducedMotion) tween(0) else tween(170, easing = FastOutSlowInEasing),
        label = "tile_icon_scale"
    )
    val shadowDp by animateDpAsState(
        targetValue = when {
            !enabled && !isLoading -> 0.dp
            isPressed -> 3.dp
            isHovered -> 18.dp
            else -> 11.dp
        },
        animationSpec = if (reducedMotion) tween(0) else tween(180),
        label = "tile_shadow"
    )

    val corner = if (compact) 18.dp else 20.dp
    val shape = RoundedCornerShape(corner)
    val lipHeight = if (isPressed && isInteractive) 1.5.dp else 3.5.dp

    Box(
        modifier = modifier
            .heightIn(min = if (compact) 98.dp else 108.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.translationY = translationY
                this.rotationX = rotationX
                cameraDistance = 14f * density
            }
            .shadow(
                elevation = shadowDp,
                shape = shape,
                ambientColor = spec.shadowColor,
                spotColor = spec.shadowColor
            )
            .clip(shape)
            .background(spec.lipColor)
            .padding(bottom = lipHeight)
            .hoverable(interactionSource = interactionSource, enabled = isInteractive)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.25f)),
                enabled = isInteractive,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 94.dp else 104.dp)
                .clip(shape)
                .background(spec.fillBrush)
                .border(1.dp, spec.borderBrush, shape)
                .drawWithContent {
                    drawContent()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isHovered) 0.22f else 0.14f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.45f
                        ),
                        topLeft = Offset(1f, 1f),
                        size = Size(size.width - 2f, size.height * 0.45f),
                        cornerRadius = CornerRadius(corner.toPx(), corner.toPx())
                    )
                }
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 11.dp else 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 40.dp else 44.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                    .clip(CircleShape)
                    .background(spec.badgeBg)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.08f))
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = spec.badgeContentColor,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = spec.badgeContentColor,
                        modifier = Modifier.size(if (compact) 20.dp else 22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 7.dp else 8.dp))

            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = spec.contentColor,
                    fontSize = if (compact) 12.sp else 13.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            if (!badgeText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ColorBnb.copy(alpha = 0.18f),
                    border = BorderStroke(0.8.dp, ColorBnb.copy(alpha = 0.48f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = ColorBnb,
                            modifier = Modifier.size(9.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = badgeText,
                            color = ColorBnb,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else if (subLabel.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = spec.contentColor.copy(alpha = 0.78f),
                        fontSize = if (compact) 9.5.sp else 10.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun One3dIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color = Color.White,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    testTag: String = "one_3d_icon_button"
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isInteractive = enabled && !isLoading

    val scale by animateFloatAsState(
        targetValue = when {
            reducedMotion || !isInteractive -> 1f
            isPressed -> 0.93f
            isHovered -> 1.05f
            else -> 1f
        },
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.7f),
        label = "icon_btn_scale"
    )
    val shadowDp by animateDpAsState(
        targetValue = if (isPressed) 2.dp else if (isHovered) 12.dp else 7.dp,
        animationSpec = if (reducedMotion) tween(0) else tween(160),
        label = "icon_btn_shadow"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(shadowDp, CircleShape, ambientColor = ShadowBlueGlow, spotColor = ShadowBlueGlow)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepBlueElevated, DeepBlueCard)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        if (isHovered) ElectricBlueHighlight.copy(alpha = 0.7f) else GlassWhiteHighlight,
                        GlassBlueBorder
                    )
                ),
                shape = CircleShape
            )
            .hoverable(interactionSource = interactionSource, enabled = isInteractive)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = ElectricBlueHighlight),
                enabled = isInteractive,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = tint,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun One3dPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = ElectricBlueHighlight,
    selected: Boolean = false,
    enabled: Boolean = true,
    testTag: String = "one_3d_pill"
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            reducedMotion || !enabled -> 1f
            isPressed -> 0.96f
            isHovered -> 1.02f
            else -> 1f
        },
        animationSpec = if (reducedMotion) tween(0) else tween(150),
        label = "pill_scale"
    )
    val bgTop by animateColorAsState(
        targetValue = if (selected) ElectricBlueCore.copy(alpha = 0.34f) else DeepBlueElevated,
        animationSpec = if (reducedMotion) tween(0) else tween(180),
        label = "pill_bg"
    )
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isPressed) 2.dp else if (isHovered) 10.dp else 6.dp,
                shape = shape,
                ambientColor = ShadowBlueGlow,
                spotColor = ShadowBlueGlow
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(bgTop, DeepBlueCard))
            )
            .border(
                width = if (selected || isHovered) 1.2.dp else 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        if (selected || isHovered) accentColor.copy(alpha = 0.75f) else GlassWhiteHighlight,
                        GlassBlueBorder
                    )
                ),
                shape = shape
            )
            .hoverable(interactionSource = interactionSource, enabled = enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = accentColor),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accentColor else TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = if (enabled) TextPrimary else TextMuted,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OneOperationFeedbackBanner(
    successMessage: String?,
    errorMessage: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberPrefersReducedMotion()
    var lastShownText by remember { mutableStateOf<String?>(null) }
    var lastIsError by remember { mutableStateOf(false) }

    LaunchedEffect(successMessage, errorMessage) {
        when {
            !errorMessage.isNullOrBlank() -> {
                lastShownText = errorMessage
                lastIsError = true
                delay(4200)
                lastShownText = null
                onDismiss()
            }
            !successMessage.isNullOrBlank() -> {
                lastShownText = successMessage
                lastIsError = false
                delay(3000)
                lastShownText = null
                onDismiss()
            }
        }
    }

    AnimatedVisibility(
        visible = !lastShownText.isNullOrBlank(),
        enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(200)) + expandVertically(),
        exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(200)) + shrinkVertically(),
        modifier = modifier
    ) {
        val accent = if (lastIsError) CryptoRed else CryptoGreen
        val shape = RoundedCornerShape(16.dp)
        Surface(
            shape = shape,
            color = DeepBlueFoundation.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(14.dp, shape, ambientColor = accent.copy(alpha = 0.3f), spotColor = accent.copy(alpha = 0.35f))
                .clickable(onClick = {
                    lastShownText = null
                    onDismiss()
                })
                .testTag(if (lastIsError) "one_feedback_error_banner" else "one_feedback_success_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (lastIsError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                    contentDescription = if (lastIsError) "Erreur" else "Succès",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = lastShownText.orEmpty(),
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun OneGlassShapeSurface(
    shape: Shape = RoundedCornerShape(22.dp),
    borderBrush: Brush = Brush.linearGradient(listOf(GlassWhiteHighlight, GlassBlueBorder)),
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .shadow(12.dp, shape, ambientColor = Color(0x44030917), spotColor = ShadowBlueGlow)
            .border(1.dp, borderBrush, shape),
        shape = shape,
        color = DeepBlueCard.copy(alpha = 0.88f)
    ) {
        content()
    }
}
