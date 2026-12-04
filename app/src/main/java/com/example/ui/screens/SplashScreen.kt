package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // GPU-driven Animatables for choreographed 4-step FinTech entrance (2.6s total)
    val ambientAlpha = remember { Animatable(0f) }
    val centerCircleScale = remember { Animatable(0.35f) }
    val centerCircleAlpha = remember { Animatable(0f) }

    val logoScale = remember { Animatable(0.62f) }
    val logoAlpha = remember { Animatable(0f) }
    val ringRotation = remember { Animatable(-30f) }

    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(18f) }
    val shimmerProgress = remember { Animatable(-0.5f) }

    val signatureAlpha = remember { Animatable(0f) }

    // Smooth 60 FPS subtle breathing pulse
    val infiniteTransition = rememberInfiniteTransition(label = "splash_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.036f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_breath"
    )
    val continuousHaloGlow by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_glow"
    )

    LaunchedEffect(Unit) {
        // Step 1: Deep night-navy -> ambient cyan & violet light + central luminous circle (0 - 650ms)
        launch {
            ambientAlpha.animateTo(1f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
        }
        launch {
            centerCircleAlpha.animateTo(1f, tween(durationMillis = 550, easing = FastOutSlowInEasing))
        }
        launch {
            centerCircleScale.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
        }

        // Step 2: Official ONE logo progressive zoom + glow + slight luminous ring rotation (260 - 1500ms)
        delay(260)
        launch {
            logoAlpha.animateTo(1f, tween(durationMillis = 550, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(1f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
        }
        launch {
            ringRotation.animateTo(65f, tween(durationMillis = 2200, easing = LinearEasing))
        }

        // Step 3: "ONE" name Fade In + luminous reflection shimmer (580 - 1750ms)
        delay(560)
        launch {
            titleAlpha.animateTo(1f, tween(durationMillis = 550, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffsetY.animateTo(0f, tween(durationMillis = 550, easing = FastOutSlowInEasing))
        }
        delay(220)
        launch {
            shimmerProgress.animateTo(1.6f, tween(durationMillis = 950, easing = EaseInOutSine))
        }

        // Step 4: Discreet developer signature Fade In (1150 - 2000ms)
        delay(180)
        launch {
            signatureAlpha.animateTo(0.86f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
        }

        // Finish total splash around 2.6 seconds
        delay(1380)
        onSplashFinished()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF050812),
                        Color(0xFF080D1C),
                        Color(0xFF060914)
                    )
                )
            )
            .testTag("splash_screen")
    ) {
        val minDimension = minOf(maxWidth, maxHeight)
        val logoDiameter = (minDimension * 0.36f).coerceIn(132.dp, 176.dp)
        val haloDiameter = logoDiameter * 1.95f
        val ringDiameter = logoDiameter * 1.16f

        // Ambient cyan & violet volumetric lighting canvas (Step 1)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val a = ambientAlpha.value
            if (a > 0f) {
                val center = Offset(size.width / 2f, size.height * 0.46f)
                // Upper-left luminous violet aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ElectricViolet.copy(alpha = 0.24f * a),
                            Color(0xFF4C1D95).copy(alpha = 0.09f * a),
                            Color.Transparent
                        ),
                        center = Offset(center.x - size.width * 0.16f, center.y - size.height * 0.12f),
                        radius = size.minDimension * 0.65f
                    ),
                    radius = size.minDimension * 0.65f,
                    center = Offset(center.x - size.width * 0.16f, center.y - size.height * 0.12f)
                )
                // Lower-right electric cyan aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ElectricCyan.copy(alpha = 0.22f * a),
                            ElectricBlue.copy(alpha = 0.08f * a),
                            Color.Transparent
                        ),
                        center = Offset(center.x + size.width * 0.16f, center.y + size.height * 0.10f),
                        radius = size.minDimension * 0.62f
                    ),
                    radius = size.minDimension * 0.62f,
                    center = Offset(center.x + size.width * 0.16f, center.y + size.height * 0.10f)
                )
            }
        }

        // Centered brand emblem + "ONE" wordmark
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(haloDiameter),
                contentAlignment = Alignment.Center
            ) {
                // Step 1: Central luminous glowing circle
                Box(
                    modifier = Modifier
                        .size(haloDiameter)
                        .graphicsLayer {
                            val s = centerCircleScale.value * (0.98f + 0.04f * continuousHaloGlow)
                            scaleX = s
                            scaleY = s
                            alpha = centerCircleAlpha.value * continuousHaloGlow
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    NeonCyan.copy(alpha = 0.30f),
                                    ElectricViolet.copy(alpha = 0.16f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Step 2: Subtle rotating luminous outer energy ring around the logo
                Canvas(
                    modifier = Modifier
                        .size(ringDiameter)
                        .graphicsLayer {
                            val s = logoScale.value * pulseScale
                            scaleX = s
                            scaleY = s
                            alpha = logoAlpha.value * 0.85f
                            rotationZ = ringRotation.value
                        }
                ) {
                    val strokePx = 2.4.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                ElectricViolet.copy(alpha = 0.75f),
                                ElectricBlue.copy(alpha = 0.90f),
                                ElectricCyan,
                                Color.Transparent,
                                ElectricCyan.copy(alpha = 0.45f),
                                Color.Transparent
                            )
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                // Step 2: Exact Official ONE Logo with progressive zoom & breathing pulse
                Image(
                    painter = painterResource(id = R.drawable.one_official_logo),
                    contentDescription = "ONE Wallet Official Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(logoDiameter)
                        .graphicsLayer {
                            val s = logoScale.value * pulseScale
                            scaleX = s
                            scaleY = s
                            alpha = logoAlpha.value
                        }
                        .clip(CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Step 3: "ONE" Application Name with Fade In & diagonal luminous reflection
            val shimmerX = shimmerProgress.value
            val reflectionBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    (shimmerX - 0.35f).coerceIn(0f, 1f) to Color.White,
                    shimmerX.coerceIn(0f, 1f) to Color(0xFFBDFBFF),
                    (shimmerX + 0.15f).coerceIn(0f, 1f) to ElectricCyan,
                    (shimmerX + 0.38f).coerceIn(0f, 1f) to Color.White
                ),
                start = Offset(0f, 0f),
                end = Offset(420f, 110f)
            )

            Text(
                text = "ONE",
                style = TextStyle(
                    brush = if (shimmerX in -0.3f..1.4f) reflectionBrush else Brush.linearGradient(listOf(Color.White, Color(0xFFE2F8FF))),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 11.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .graphicsLayer {
                        alpha = titleAlpha.value
                        translationY = titleOffsetY.value * density
                    }
                    .testTag("splash_app_name")
            )
        }

        // Step 4: Discreet, modern developer signature at bottom
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .graphicsLayer {
                    alpha = signatureAlpha.value
                }
        ) {
            Text(
                text = "DÉVELOPPÉ PAR JS DEV",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.6.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("splash_developer_signature")
            )
        }
    }
}
