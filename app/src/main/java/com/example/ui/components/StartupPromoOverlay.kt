package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

/**
 * Pure session-scoped guard ensuring the startup flyer appears at most once per app launch,
 * stays closed for the remainder of the session once dismissed, and never logs out or resets user state.
 */
class StartupPromoSessionController(
    initialDismissedInSession: Boolean = false
) {
    var isDismissedInSession: Boolean = initialDismissedInSession
        private set

    fun shouldShowPromo(isSplashVisible: Boolean): Boolean {
        return !isSplashVisible && !isDismissedInSession
    }

    fun dismissForCurrentSession() {
        isDismissedInSession = true
    }
}

data class StartupPromoLayoutSpec(
    val flyerSideDp: Float,
    val useLandscapeSplit: Boolean,
    val horizontalPaddingDp: Float
) {
    companion object {
        fun calculate(maxWidthDp: Float, maxHeightDp: Float): StartupPromoLayoutSpec {
            val safeW = maxWidthDp.coerceAtLeast(240f)
            val safeH = maxHeightDp.coerceAtLeast(240f)
            val useLandscapeSplit = safeW >= 520f && safeH < 480f
            val horizontalPadding = if (safeW >= 600f) 32f else 16f

            val flyerSide = if (useLandscapeSplit) {
                val availW = (safeW * 0.48f - horizontalPadding).coerceAtLeast(150f)
                val availH = (safeH - 32f).coerceAtLeast(150f)
                minOf(availW, availH, 360f)
            } else {
                val availW = (safeW - horizontalPadding * 2f).coerceAtLeast(180f)
                val topRowReserve = 58f
                val bottomCtaReserve = 88f
                val availH = (safeH - topRowReserve - bottomCtaReserve - 20f).coerceAtLeast(180f)
                val cap = if (safeW >= 600f) 540f else 480f
                minOf(availW, availH, cap)
            }

            return StartupPromoLayoutSpec(
                flyerSideDp = flyerSide,
                useLandscapeSplit = useLandscapeSplit,
                horizontalPaddingDp = horizontalPadding
            )
        }
    }
}

@Composable
fun StartupPromoOverlay(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alphaAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(0.93f) }

    LaunchedEffect(Unit) {
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            )
        }
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    BackHandler(enabled = true) {
        onDismiss()
    }

    val noopInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xF50B1633),
                        Color(0xF7050812)
                    )
                )
            )
            .clickable(
                interactionSource = noopInteraction,
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("startup_promo_overlay")
    ) {
        val spec = remember(maxWidth, maxHeight) {
            StartupPromoLayoutSpec.calculate(maxWidth.value, maxHeight.value)
        }

        if (spec.useLandscapeSplit) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spec.horizontalPaddingDp.dp, vertical = 12.dp)
            ) {
                PromoCloseButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("promo_close_button")
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = 12.dp)
                        .graphicsLayer {
                            alpha = alphaAnim.value
                            scaleX = scaleAnim.value
                            scaleY = scaleAnim.value
                        },
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PromoFlyerFrame(
                        sideDp = spec.flyerSideDp,
                        onCloseOverlay = null
                    )

                    Column(
                        modifier = Modifier
                            .widthIn(min = 210.dp, max = 300.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.promo_fallback_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            ),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.promo_fallback_body),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                lineHeight = 18.sp
                            ),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        PromoContinueButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("promo_continue_button")
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spec.horizontalPaddingDp.dp, vertical = 12.dp)
                    .graphicsLayer {
                        alpha = alphaAnim.value
                        scaleX = scaleAnim.value
                        scaleY = scaleAnim.value
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = spec.flyerSideDp.dp)
                        .fillMaxWidth()
                ) {
                    PromoCloseButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .testTag("promo_close_button")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                PromoFlyerFrame(
                    sideDp = spec.flyerSideDp,
                    onCloseOverlay = null
                )

                Spacer(modifier = Modifier.height(18.dp))

                PromoContinueButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .width(spec.flyerSideDp.dp.coerceAtLeast(240.dp))
                        .testTag("promo_continue_button")
                )
            }
        }
    }
}

@Composable
private fun PromoCloseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = Color(0xE610182E),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.78f)),
        shadowElevation = 10.dp,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        IconButton(
            onClick = onClick,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = Color.White
            ),
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.promo_close_cd),
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun PromoContinueButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = NeonCyan,
            contentColor = Color(0xFF040914)
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .heightIn(min = 52.dp)
            .minimumInteractiveComponentSize()
    ) {
        Text(
            text = stringResource(R.string.promo_continue_cta),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.3.sp
            )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PromoFlyerFrame(
    sideDp: Float,
    onCloseOverlay: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }

    val imageRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.promo_referral_flyer)
            .crossfade(true)
            .build()
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SurfaceDark,
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    NeonCyan.copy(alpha = 0.72f),
                    ElectricBlue.copy(alpha = 0.35f),
                    Color.White.copy(alpha = 0.25f)
                )
            )
        ),
        shadowElevation = 20.dp,
        modifier = modifier.size(sideDp.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (!loadError) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = stringResource(R.string.promo_flyer_cd),
                    contentScale = ContentScale.Fit,
                    onLoading = { isLoading = true },
                    onSuccess = {
                        isLoading = false
                        loadError = false
                    },
                    onError = {
                        isLoading = false
                        loadError = true
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("promo_flyer_image")
                )

                if (isLoading) {
                    CircularProgressIndicator(
                        color = NeonCyan,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(34.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SurfaceCard)
                        .padding(24.dp)
                        .testTag("promo_fallback_card"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = NeonCyan.copy(alpha = 0.16f),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.promo_fallback_badge),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.promo_fallback_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.promo_fallback_body),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            lineHeight = 19.sp
                        ),
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (onCloseOverlay != null) {
                PromoCloseButton(
                    onClick = onCloseOverlay,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                )
            }
        }
    }
}
