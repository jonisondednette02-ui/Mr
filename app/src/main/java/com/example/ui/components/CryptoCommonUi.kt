package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CryptoAsset
import com.example.ui.theme.BorderDark
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.ColorBtc
import com.example.ui.theme.ColorEth
import com.example.ui.theme.ColorSol
import com.example.ui.theme.ColorUsdt
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.GradientPurpleEnd
import com.example.ui.theme.GradientPurpleStart
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CryptoGlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    borderColor: Color = BorderDark,
    backgroundColor: Color = Color(0xCC131B2E),
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .border(1.dp, borderColor, shape)
            .shadow(14.dp, shape, ambientColor = Color(0x33000000), spotColor = Color(0x3300E5FF)),
        shape = shape,
        color = backgroundColor
    ) {
        content()
    }
}

@Composable
fun CryptoGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    loadingText: String? = null,
    enabled: Boolean = true,
    testTag: String = "gradient_button"
) {
    OnePrimary3dButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        variant = OneButtonVariant.ELECTRIC_PRIMARY,
        isLoading = isLoading,
        loadingText = loadingText,
        enabled = enabled,
        height = 56.dp,
        cornerRadius = 20.dp,
        fontSize = 15.sp,
        testTag = testTag
    )
}

@Composable
fun NetworkLoadingBanner(
    title: String,
    subtitle: String = "Communication sécurisée en cours...",
    modifier: Modifier = Modifier,
    testTag: String = "network_loading_banner"
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, NeonCyan.copy(alpha = 0.55f), shape)
            .testTag(testTag),
        shape = shape,
        color = Color(0xE6131B2E)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = NeonCyan,
                    strokeWidth = 2.2.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = subtitle,
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = NeonCyan,
                trackColor = BorderDark
            )
        }
    }
}

@Composable
fun AssetIconBadge(
    symbol: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val cleanSymbol = symbol.uppercase().trim()
    val drawableRes = when (cleanSymbol) {
        "BTC", "BITCOIN" -> com.example.R.drawable.ic_crypto_btc
        "ETH", "ETHEREUM" -> com.example.R.drawable.ic_crypto_eth
        "USDT", "TETHER" -> com.example.R.drawable.ic_crypto_usdt
        "BNB", "BINANCE" -> com.example.R.drawable.ic_crypto_bnb
        "SOL", "SOLANA" -> com.example.R.drawable.ic_crypto_sol
        "MONCASH", "MON CASH" -> com.example.R.drawable.ic_moncash
        "NATCASH", "NAT CASH" -> com.example.R.drawable.ic_natcash
        "DOGE", "DOGECOIN" -> com.example.R.drawable.ic_crypto_doge
        "XRP", "RIPPLE" -> com.example.R.drawable.ic_crypto_xrp
        "ADA", "CARDANO" -> com.example.R.drawable.ic_crypto_ada
        "AVAX", "AVALANCHE" -> com.example.R.drawable.ic_crypto_avax
        else -> null
    }

    if (drawableRes != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = symbol,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    } else {
        val (bgGradient, iconColor, label) = Triple(
            listOf(NeonCyan, Color(0xFF6A3BF0)),
            Color.White,
            cleanSymbol.take(3)
        )

        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(bgGradient)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = (size.value * 0.38f).sp,
                fontWeight = FontWeight.Black,
                color = iconColor,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun SparklineChart(
    dataPoints: List<Double>,
    modifier: Modifier = Modifier,
    isPositive: Boolean = true,
    strokeWidth: Dp = 2.dp
) {
    if (dataPoints.size < 2) return

    val lineColor = if (isPositive) CryptoGreen else CryptoRed
    val gradientColors = listOf(
        lineColor.copy(alpha = 0.35f),
        lineColor.copy(alpha = 0.0f)
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val minVal = dataPoints.minOrNull() ?: 0.0
        val maxVal = dataPoints.maxOrNull() ?: 1.0
        val range = (maxVal - minVal).coerceAtLeast(0.0001)

        val points = dataPoints.mapIndexed { index, value ->
            val x = index.toFloat() / (dataPoints.size - 1) * width
            val y = height - ((value - minVal) / range * (height * 0.85f)).toFloat() - (height * 0.05f)
            Offset(x, y)
        }

        val strokePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) / 2
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(strokePath)
            lineTo(points.last().x, height)
            lineTo(points.first().x, height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = gradientColors,
                startY = 0f,
                endY = height
            )
        )

        drawPath(
            path = strokePath,
            color = lineColor,
            style = Stroke(
                width = strokeWidth.toPx(),
                cap = StrokeCap.Round
            )
        )
    }
}

@Composable
fun QrCodeCanvas(
    content: String,
    modifier: Modifier = Modifier,
    size: Dp = 190.dp,
    centerSymbol: String = "BTC"
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        val gridCount = 21
        val seed = remember(content) { content.hashCode() }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellWidth = this.size.width / gridCount
            val cellHeight = this.size.height / gridCount

            // Pseudo-QR pattern deterministic on content
            for (r in 0 until gridCount) {
                for (c in 0 until gridCount) {
                    // QR positional detection anchors (Top-Left, Top-Right, Bottom-Left)
                    val isAnchor = (r < 7 && c < 7) ||
                            (r < 7 && c >= gridCount - 7) ||
                            (r >= gridCount - 7 && c < 7)

                    val isAnchorOuter = isAnchor && (
                            r == 0 || r == 6 || c == 0 || c == 6 ||
                                    r == 0 || r == 6 || c == gridCount - 1 || c == gridCount - 7 ||
                                    r == gridCount - 1 || r == gridCount - 7 || c == 0 || c == 6
                            )

                    val isAnchorInner = isAnchor && (
                            (r in 2..4 && c in 2..4) ||
                                    (r in 2..4 && c in (gridCount - 5)..(gridCount - 3)) ||
                                    (r in (gridCount - 5)..(gridCount - 3) && c in 2..4)
                            )

                    // Skip center for token logo
                    val isCenter = r in 8..12 && c in 8..12

                    val isFilled = when {
                        isCenter -> false
                        isAnchorOuter || isAnchorInner -> true
                        isAnchor -> false
                        else -> {
                            val hashVal = (seed xor (r * 31 + c * 17))
                            (hashVal % 3 == 0) || ((r + c) % 4 == 0)
                        }
                    }

                    if (isFilled) {
                        drawRect(
                            color = Color(0xFF131317),
                            topLeft = Offset(c * cellWidth, r * cellHeight),
                            size = Size(cellWidth * 0.92f, cellHeight * 0.92f)
                        )
                    }
                }
            }
        }

        // Center token logo
        AssetIconBadge(symbol = centerSymbol, size = (size.value * 0.22f).dp)
    }
}

@Composable
fun NetworkPillBadge(
    networkName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .border(1.dp, BorderDark, RoundedCornerShape(12.dp)),
        color = SurfaceElevated
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(CryptoGreen)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = networkName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary
                )
            )
        }
    }
}
