package com.example.ui.auth

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class OnboardingPageSpec(
    val eyebrow: String,
    val title: String,
    val subtitle: String
)

val ONBOARDING_PAGER_PAGES = listOf(
    OnboardingPageSpec(
        eyebrow = "ONE WALLET",
        title = "Your Money.\nYour Freedom.",
        subtitle = "Gérez votre argent simplement, partout et à tout moment."
    ),
    OnboardingPageSpec(
        eyebrow = "MOYENS DE PAIEMENT",
        title = "All Your Payments\nin One Place.",
        subtitle = "USDT • MonCash • NatCash"
    ),
    OnboardingPageSpec(
        eyebrow = "EXPÉRIENCE FINTECH",
        title = "Simple. Fast.\nSecure.",
        subtitle = "Dépôt, retrait et transfert en toute simplicité."
    )
)

private data class SphereParticle(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phaseOffset: Float,
    val isCyan: Boolean
)

/**
 * Deep OLED black canvas with reference cyan/electric-blue/violet volumetric glows,
 * flowing contour waves, and soft drifting light particles.
 */
@Composable
fun ReferenceFintechAtmosphereCanvas(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "fintech_atmosphere")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
        label = "wave_phase"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(4_800, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "glow_pulse"
    )

    val particles = remember {
        listOf(
            SphereParticle(0.14f, 0.16f, 2.2f, 0.2f, true),
            SphereParticle(0.84f, 0.18f, 1.8f, 1.1f, false),
            SphereParticle(0.22f, 0.38f, 2.5f, 2.0f, true),
            SphereParticle(0.76f, 0.44f, 2.0f, 3.1f, false),
            SphereParticle(0.50f, 0.12f, 1.6f, 4.2f, true),
            SphereParticle(0.10f, 0.54f, 1.8f, 5.0f, false),
            SphereParticle(0.90f, 0.58f, 2.1f, 0.9f, true)
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(color = Color(0xFF02040A))

        // Top-left luminous cyan radial spotlight (matching reference screenshot)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF00D8FF).copy(alpha = 0.30f * glowPulse),
                    Color(0xFF0B4DFF).copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = Offset(w * 0.20f, h * 0.17f),
                radius = w * 0.72f
            )
        )

        // Mid-right vibrant violet volumetric glow (matching reference screenshot)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF8B1EFF).copy(alpha = 0.28f * glowPulse),
                    Color(0xFF4F2BFF).copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = Offset(w * 0.82f, h * 0.38f),
                radius = w * 0.65f
            )
        )

        // Center electric-blue core depth
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF0B4DFF).copy(alpha = 0.18f),
                    Color.Transparent
                ),
                center = Offset(w * 0.50f, h * 0.28f),
                radius = w * 0.58f
            )
        )

        // Subtle animated cyan and violet orbital background waves
        val dy1 = sin(phase) * 14f
        val dy2 = cos(phase * 0.8f) * 12f
        val wave1 = Path().apply {
            moveTo(0f, h * 0.24f + dy1)
            quadraticTo(w * 0.35f, h * 0.16f - dy1, w * 0.68f, h * 0.27f + dy2)
            quadraticTo(w * 0.86f, h * 0.33f, w, h * 0.25f - dy1)
        }
        drawPath(wave1, color = ElectricCyan.copy(alpha = 0.08f), style = Stroke(width = 1.4.dp.toPx()))

        val wave2 = Path().apply {
            moveTo(0f, h * 0.37f - dy2)
            quadraticTo(w * 0.42f, h * 0.45f + dy1, w * 0.75f, h * 0.34f - dy2)
            quadraticTo(w * 0.90f, h * 0.29f, w, h * 0.38f + dy2)
        }
        drawPath(wave2, color = ElectricViolet.copy(alpha = 0.09f), style = Stroke(width = 1.3.dp.toPx()))

        // Drifting luminous particles
        particles.forEach { p ->
            val driftX = sin(phase + p.phaseOffset) * 10.dp.toPx()
            val driftY = cos(phase * 0.9f + p.phaseOffset) * 8.dp.toPx()
            val alpha = 0.35f + 0.35f * sin(phase * 1.4f + p.phaseOffset)
            val color = if (p.isCyan) Color(0xFF4CE8FF) else Color(0xFFA855F7)
            drawCircle(
                color = color.copy(alpha = alpha.coerceIn(0.15f, 0.75f)),
                radius = p.radiusDp.dp.toPx(),
                center = Offset(w * p.xFrac + driftX, h * p.yFrac + driftY)
            )
        }
    }
}

private data class FestiveSparkParticle(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phaseOffset: Float,
    val colorHex: Long
)

/**
 * Page 1 Hero: Background-free Santa Claus character in the exact upper slot of the
 * home screen, with smooth 3D levitation/sway, volumetric cyan/blue/violet glow,
 * discreet festive luminous particles, and floating payment glass badges.
 */
@Composable
fun OnboardingHeroSphereStage(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "santa_hero_stage")
    val floatY by infiniteTransition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(tween(3_200, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "santa_float_y"
    )
    val swayRoll by infiniteTransition.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(tween(4_200, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "santa_sway_roll"
    )
    val tilt3DYaw by infiniteTransition.animateFloat(
        initialValue = -5.5f,
        targetValue = 5.5f,
        animationSpec = infiniteRepeatable(tween(5_400, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "santa_yaw_3d"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(3_600, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "santa_glow_pulse"
    )
    val particlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(10_000, easing = LinearEasing), RepeatMode.Restart),
        label = "santa_particle_phase"
    )

    val floatUsdt by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(2_800, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "float_usdt"
    )
    val floatMonCash by infiniteTransition.animateFloat(
        initialValue = 5f,
        targetValue = -7f,
        animationSpec = infiniteRepeatable(tween(3_200, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "float_moncash"
    )
    val floatNatCash by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(tween(3_000, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "float_natcash"
    )

    val festiveParticles = remember {
        listOf(
            FestiveSparkParticle(0.18f, 0.16f, 2.3f, 0.2f, 0xFF4CE8FF),
            FestiveSparkParticle(0.82f, 0.14f, 2.0f, 1.3f, 0xFFA855F7),
            FestiveSparkParticle(0.26f, 0.28f, 1.7f, 2.4f, 0xFFFDE68A),
            FestiveSparkParticle(0.75f, 0.30f, 2.2f, 3.1f, 0xFF38BDF8),
            FestiveSparkParticle(0.14f, 0.48f, 1.9f, 4.0f, 0xFFFDE68A),
            FestiveSparkParticle(0.86f, 0.52f, 1.8f, 5.1f, 0xFF60A5FA),
            FestiveSparkParticle(0.32f, 0.80f, 2.1f, 1.7f, 0xFF4CE8FF),
            FestiveSparkParticle(0.69f, 0.82f, 2.0f, 2.9f, 0xFFA855F7),
            FestiveSparkParticle(0.49f, 0.10f, 2.4f, 0.8f, 0xFFFFFFFF),
            FestiveSparkParticle(0.58f, 0.20f, 1.6f, 3.8f, 0xFFFDE68A)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(290.dp)
            .testTag("onboarding_hero_santa_stage"),
        contentAlignment = Alignment.Center
    ) {
        // Volumetric ONE WALLET cyan/blue/violet aura & discreet festive sparks
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.50f
            val baseRadius = size.minDimension * 0.48f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00E5FF).copy(alpha = 0.24f * glowPulse),
                        Color(0xFF0B4DFF).copy(alpha = 0.18f),
                        Color(0xFF8B1EFF).copy(alpha = 0.14f * glowPulse),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = baseRadius * 1.45f
                )
            )

            // Subtle luminous floor aura underneath Santa's boots
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00E5FF).copy(alpha = 0.26f),
                        Color(0xFF0B4DFF).copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(cx, size.height * 0.90f),
                    radius = baseRadius * 0.72f
                ),
                topLeft = Offset(cx - baseRadius * 0.68f, size.height * 0.84f),
                size = androidx.compose.ui.geometry.Size(baseRadius * 1.36f, 26.dp.toPx())
            )

            // Discreet twinkling festive light particles around Santa
            festiveParticles.forEach { p ->
                val dx = sin(particlePhase + p.phaseOffset) * 7.dp.toPx()
                val dy = cos(particlePhase * 0.85f + p.phaseOffset) * 9.dp.toPx()
                val twinkle = 0.35f + 0.50f * sin(particlePhase * 1.6f + p.phaseOffset)
                drawCircle(
                    color = Color(p.colorHex).copy(alpha = twinkle.coerceIn(0.18f, 0.88f)),
                    radius = p.radiusDp.dp.toPx(),
                    center = Offset(size.width * p.xFrac + dx, size.height * p.yFrac + dy)
                )
            }
        }

        // Background-free Santa Claus character with smooth 3D depth & natural sway
        Image(
            painter = painterResource(id = R.drawable.one_santa_hero),
            contentDescription = "Père Noël ONE WALLET",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .height(254.dp)
                .graphicsLayer {
                    translationY = floatY.dp.toPx()
                    rotationZ = swayRoll
                    rotationY = tilt3DYaw
                    cameraDistance = 14f * density
                    val breathe = 1f + (glowPulse - 1f) * 0.14f
                    scaleX = breathe
                    scaleY = breathe
                }
                .testTag("onboarding_santa_character")
        )

        // 3 Floating Glassmorphism Payment Badges framing the character
        PaymentGlassBadge(
            label = "USDT",
            accent = CryptoGreen,
            iconRes = R.drawable.ic_crypto_usdt,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 2.dp, y = (22 + floatUsdt).dp)
                .testTag("badge_payment_usdt")
        )
        PaymentGlassBadge(
            label = "MonCash",
            accent = Color(0xFFEF4444),
            iconRes = R.drawable.ic_moncash,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-2).dp, y = (22 + floatMonCash).dp)
                .testTag("badge_payment_moncash")
        )
        PaymentGlassBadge(
            label = "NatCash",
            accent = Color(0xFFF97316),
            iconRes = R.drawable.ic_natcash,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-4).dp, y = (-20 + floatNatCash).dp)
                .testTag("badge_payment_natcash")
        )
    }
}

/**
 * Page 2 Hero: 3D Electronic Wallet centerpiece with USDT (3D transparent coin),
 * MonCash, and NatCash floating glassmorphism badges around it.
 */
@Composable
fun OnboardingPaymentsHubStage(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "payments_hub_stage")
    val orbitPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit_phase"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(290.dp)
            .testTag("onboarding_payments_hub_stage"),
        contentAlignment = Alignment.Center
    ) {
        // Orbital glow & rings
        Canvas(modifier = Modifier.size(250.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonCyan.copy(alpha = 0.24f),
                        ElectricViolet.copy(alpha = 0.16f),
                        Color.Transparent
                    )
                ),
                radius = size.minDimension * 0.52f
            )
            drawCircle(
                color = NeonCyan.copy(alpha = 0.26f),
                radius = size.minDimension * 0.42f,
                style = Stroke(width = 1.4.dp.toPx())
            )
            drawCircle(
                color = ElectricViolet.copy(alpha = 0.24f),
                radius = size.minDimension * 0.30f,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        // 3D Glass Wallet Core
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xCC0D182E),
            border = BorderStroke(1.5.dp, Brush.linearGradient(listOf(NeonCyan, ElectricViolet))),
            modifier = Modifier
                .size(104.dp)
                .shadow(20.dp, RoundedCornerShape(28.dp), spotColor = NeonCyan.copy(alpha = 0.45f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.AccountBalanceWallet,
                    contentDescription = "Portefeuille 3D ONE WALLET",
                    tint = NeonCyan,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        // Orbiting Glass Badges
        val y1 = (sin(orbitPhase) * 8f)
        val y2 = (sin(orbitPhase + 2.1f) * 8f)
        val y3 = (sin(orbitPhase + 4.2f) * 8f)

        PaymentGlassBadge(
            label = "USDT",
            accent = CryptoGreen,
            iconRes = R.drawable.ic_crypto_usdt,
            subtitle = "Stablecoin 3D",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (16 + y1).dp)
        )
        PaymentGlassBadge(
            label = "MonCash",
            accent = Color(0xFFEF4444),
            iconRes = R.drawable.ic_moncash,
            subtitle = "HTG / USD",
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = 8.dp, y = (-26 + y2).dp)
        )
        PaymentGlassBadge(
            label = "NatCash",
            accent = Color(0xFFF97316),
            iconRes = R.drawable.ic_natcash,
            subtitle = "Instantané",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-8).dp, y = (-26 + y3).dp)
        )
    }
}

/**
 * Page 3 Hero: 3D Electronic Wallet with luminous security rings and
 * floating Deposit / Withdraw / Transfer action badges.
 */
@Composable
fun OnboardingSecurityWalletStage(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "security_wallet_stage")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(2_400, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "wallet_pulse"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(290.dp)
            .testTag("onboarding_security_wallet_stage"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(240.dp)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0B4DFF).copy(alpha = 0.28f),
                        ElectricCyan.copy(alpha = 0.16f),
                        Color.Transparent
                    )
                ),
                radius = size.minDimension * 0.50f * pulse
            )
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(NeonCyan, ElectricViolet, Color(0xFF0B4DFF), NeonCyan)
                ),
                radius = size.minDimension * 0.38f,
                style = Stroke(width = 2.dp.toPx()),
                alpha = 0.45f
            )
        }

        Surface(
            shape = RoundedCornerShape(30.dp),
            color = Color(0xD90E172A),
            border = BorderStroke(1.5.dp, Brush.linearGradient(listOf(NeonCyan, Color(0xFF0B4DFF)))),
            modifier = Modifier
                .size(116.dp)
                .shadow(22.dp, RoundedCornerShape(30.dp), spotColor = Color(0xFF0B4DFF))
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "Protection ONE WALLET",
                    tint = NeonCyan,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ONE 3D",
                    color = TextPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp
                )
            }
        }

        FinancialActionGlassPill(
            label = "Dépôt",
            icon = Icons.Default.ArrowDownward,
            accent = CryptoGreen,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 12.dp, y = 40.dp)
        )
        FinancialActionGlassPill(
            label = "Retrait",
            icon = Icons.Default.ArrowUpward,
            accent = NeonCyan,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-12).dp, y = 40.dp)
        )
        FinancialActionGlassPill(
            label = "Transfert",
            icon = Icons.AutoMirrored.Filled.CompareArrows,
            accent = Color(0xFFA855F7),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = (-24).dp)
        )
    }
}

@Composable
private fun PaymentGlassBadge(
    label: String,
    accent: Color,
    iconRes: Int,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Surface(
        modifier = modifier
            .shadow(14.dp, RoundedCornerShape(18.dp), spotColor = accent.copy(alpha = 0.40f))
            .border(
                width = 1.1.dp,
                brush = Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.80f), Color.White.copy(alpha = 0.25f))
                ),
                shape = RoundedCornerShape(18.dp)
            ),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xCC11192E)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun FinancialActionGlassPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .shadow(10.dp, RoundedCornerShape(16.dp), spotColor = accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xCC101A30),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}
