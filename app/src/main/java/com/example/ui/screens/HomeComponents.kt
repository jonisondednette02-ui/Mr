package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallReceived
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowCircleUp
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.SwapCalls
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FinancialDashboardCalculator
import com.example.data.ReceiptUtils
import com.example.model.CurrencyWalletSummary
import com.example.model.FinancialDashboardMetrics
import com.example.model.OneCurrency
import com.example.model.OneUserProfile
import com.example.model.TransactionItem
import com.example.model.TransactionType
import com.example.model.UserDirectoryEntry
import com.example.ui.components.AssetIconBadge
import com.example.ui.components.UserAvatarBadge
import com.example.ui.components.rememberPrefersReducedMotion
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.ElectricBlueHighlight
import com.example.ui.theme.HeroElectricBlue
import com.example.ui.theme.HeroIndigoMid
import com.example.ui.theme.HeroNavyBottom
import com.example.ui.theme.HeroVioletTop
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeStaggeredReveal(
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberPrefersReducedMotion()
    var visible by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            if (delayMillis > 0) delay(delayMillis.toLong())
            visible = true
        }
    }

    if (reducedMotion) {
        content()
    } else {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 10 }
                )
        ) {
            content()
        }
    }
}

@Composable
fun HomeHeroWalletCard(
    userProfile: OneUserProfile,
    combinedBalanceUsd: Double,
    totalCryptoBalance: Double,
    portfolioChange24h: String,
    currencySummaries: List<CurrencyWalletSummary>,
    unreadNotifs: Int,
    isBalanceHidden: Boolean,
    isCompactWidth: Boolean,
    isWideScreen: Boolean,
    onToggleBalanceVisibility: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenWalletForCurrency: (OneCurrency) -> Unit,
    onOpenWalletDetails: () -> Unit,
    onTransferClick: () -> Unit,
    onDepositClick: () -> Unit,
    onQrPayClick: () -> Unit,
    onWithdrawClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val shimmerOffset = if (reducedMotion) {
        0.35f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "hero_sheen")
        val value by infiniteTransition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "hero_sheen_offset"
        )
        value
    }

    val heroShape = if (isWideScreen) {
        RoundedCornerShape(32.dp)
    } else {
        RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
    }

    val firstName = remember(userProfile.firstName, userProfile.displayName) {
        userProfile.firstName.trim()
            .ifBlank {
                userProfile.displayName.trim()
                    .split(Regex("\\s+"))
                    .firstOrNull()
                    .orEmpty()
            }
            .ifBlank { "Membre" }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isWideScreen) Modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp) else Modifier)
            .shadow(
                elevation = 22.dp,
                shape = heroShape,
                ambientColor = HeroVioletTop.copy(alpha = 0.35f),
                spotColor = HeroElectricBlue.copy(alpha = 0.45f)
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f))
                ),
                shape = heroShape
            )
            .testTag("total_balance_card"),
        shape = heroShape,
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            HeroVioletTop,
                            HeroIndigoMid,
                            HeroElectricBlue,
                            HeroNavyBottom
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(900f, 1100f)
                    )
                )
                .drawWithContent {
                    drawContent()
                    // Subtle reflective diagonal sheen across the violet-blue hero card
                    val w = size.width
                    val h = size.height
                    val startX = w * shimmerOffset
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.07f),
                                Color.Transparent
                            ),
                            start = Offset(startX - w * 0.25f, 0f),
                            end = Offset(startX + w * 0.25f, h)
                        )
                    )
                }
                .then(if (!isWideScreen) Modifier.statusBarsPadding() else Modifier)
                .padding(
                    horizontal = if (isCompactWidth) 14.dp else 20.dp,
                    vertical = if (isCompactWidth) 14.dp else 18.dp
                )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Header : Real Profile Avatar + ONE WALLET Logo + Greeting + Notification Bell
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(26.dp))
                            .clickable(
                                role = Role.Button,
                                onClick = onOpenProfile
                            )
                            .padding(end = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, Color.White.copy(alpha = 0.52f), CircleShape)
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            UserAvatarBadge(
                                photoUrl = userProfile.photoUrl,
                                displayName = userProfile.displayName.ifBlank { firstName },
                                size = 44.dp
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.20f))
                                        .border(0.8.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.one_official_logo),
                                        contentDescription = "Logo ONE WALLET",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(13.dp)
                                            .clip(CircleShape)
                                    )
                                }
                                Text(
                                    text = "ONE WALLET",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 0.8.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = "Bonjour, $firstName",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCompactWidth) 16.sp else 18.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Translucent glass Notification Button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                            .clickable(
                                role = Role.Button,
                                onClick = onOpenNotifications
                            )
                            .testTag("home_notifications_bell"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Notifications",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                        if (unreadNotifs > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 7.dp, end = 7.dp)
                                    .size(if (unreadNotifs > 9) 18.dp else 16.dp)
                                    .clip(CircleShape)
                                    .background(CryptoRed)
                                    .border(1.5.dp, HeroIndigoMid, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (unreadNotifs > 9) "9+" else unreadNotifs.toString(),
                                    color = Color.White,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 2. Balance Header + Show/Hide Toggle + Change Pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Solde global estimé",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = Color.White.copy(alpha = 0.84f),
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                role = Role.Button,
                                onClick = onToggleBalanceVisibility
                            )
                            .testTag("home_toggle_balance_visibility"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isBalanceHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (isBalanceHidden) "Afficher le solde" else "Masquer le solde",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    if (totalCryptoBalance > 0.0 && !isBalanceHidden) {
                        val isNeg = portfolioChange24h.startsWith("-")
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isNeg) CryptoRed.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = portfolioChange24h,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Main USD Balance
                Text(
                    text = if (isBalanceHidden) "$ ••••••" else "$%,.2f".format(combinedBalanceUsd),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        fontSize = if (isCompactWidth) 31.sp else 36.sp,
                        letterSpacing = (-0.8).sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Account Info Pill
                val accountIdLabel = userProfile.oneId.ifBlank { "Compte ONE" }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.13f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onOpenWalletDetails)
                        .testTag("home_account_info_pill")
                ) {
                    Text(
                        text = "$accountIdLabel  •  ${userProfile.vipLevel}  •  ${userProfile.kycStatus.label}",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3. Multi-Currency Translucent Glass Panel (USD, HTG, USDT)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        currencySummaries.forEachIndexed { index, summary ->
                            if (index > 0) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(34.dp)
                                        .background(Color.White.copy(alpha = 0.20f))
                                )
                            }
                            val accent = when (summary.currency) {
                                OneCurrency.USD -> NeonCyan
                                OneCurrency.HTG -> ColorBnb
                                OneCurrency.USDT -> CryptoGreen
                            }
                            val formattedAvail = if (isBalanceHidden) {
                                "••••"
                            } else {
                                when (summary.currency) {
                                    OneCurrency.USD -> "$%,.2f".format(summary.availableBalance)
                                    OneCurrency.HTG -> "%,.0f G".format(summary.availableBalance)
                                    OneCurrency.USDT -> "%,.2f ₮".format(summary.availableBalance)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(role = Role.Button) {
                                        onOpenWalletForCurrency(summary.currency)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Text(
                                        text = summary.currency.code,
                                        color = Color.White.copy(alpha = 0.80f),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = formattedAvail,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCompactWidth) 11.5.sp else 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (summary.totalPendingOrLocked > 0.0) {
                                    Text(
                                        text = "En attente",
                                        color = Color(0xFFFDE68A),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 4. Four Integrated Glass Action Tiles (Transfert, Dépôt, Paiement QR, Retrait)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 6.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroGlassActionTile(
                        icon = Icons.AutoMirrored.Outlined.Send,
                        label = "Transfert",
                        compact = isCompactWidth,
                        onClick = onTransferClick,
                        modifier = Modifier.weight(1f),
                        testTag = "action_transfer"
                    )
                    HeroGlassActionTile(
                        icon = Icons.Outlined.Add,
                        label = "Dépôt",
                        compact = isCompactWidth,
                        onClick = onDepositClick,
                        modifier = Modifier.weight(1f),
                        testTag = "action_deposit"
                    )
                    HeroGlassActionTile(
                        icon = Icons.Outlined.QrCodeScanner,
                        label = "Paiement QR",
                        compact = isCompactWidth,
                        onClick = onQrPayClick,
                        modifier = Modifier.weight(1f),
                        testTag = "action_pay_qr"
                    )
                    HeroGlassActionTile(
                        icon = Icons.Outlined.ArrowDownward,
                        label = "Retrait",
                        compact = isCompactWidth,
                        onClick = onWithdrawClick,
                        modifier = Modifier.weight(1f),
                        testTag = "action_withdraw"
                    )
                }
            }
        }
    }
}

@Composable
fun HeroGlassActionTile(
    icon: ImageVector,
    label: String,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            reducedMotion -> 1f
            isPressed -> 0.94f
            isHovered -> 1.03f
            else -> 1f
        },
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "hero_tile_scale"
    )
    val translateY by animateFloatAsState(
        targetValue = if (!reducedMotion && isPressed) 3f else if (!reducedMotion && isHovered) -2f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.72f),
        label = "hero_tile_ty"
    )

    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .heightIn(min = 68.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = translateY
            }
            .shadow(
                elevation = if (isPressed) 2.dp else 10.dp,
                shape = shape,
                ambientColor = Color(0x88000000),
                spotColor = Color(0x66000000)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xD60C0E18), Color(0xEC07080E))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (isHovered) 0.30f else 0.18f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                shape = shape
            )
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.25f)),
                role = Role.Button,
                onClick = onClick
            )
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(if (compact) 19.dp else 21.dp)
            )
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 9.5.sp else 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun QuickTransferSection(
    recentBeneficiaries: List<UserDirectoryEntry>,
    onSelectBeneficiary: (UserDirectoryEntry) -> Unit,
    onOpenNewTransfer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Transferts rapides",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onOpenNewTransfer)
                    .padding(horizontal = 6.dp)
                    .testTag("home_quick_transfer_new")
            ) {
                Text(
                    text = "Nouveau",
                    color = ElectricBlueHighlight,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = ElectricBlueHighlight,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (recentBeneficiaries.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianGlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(role = Role.Button, onClick = onOpenNewTransfer)
                    .testTag("home_quick_transfer_empty")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ObsidianCardElevated)
                            .border(1.dp, ObsidianGlassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Group,
                            contentDescription = null,
                            tint = ElectricBlueHighlight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Aucun contact récent",
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Vos bénéficiaires récents apparaîtront ici après un transfert.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 2
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "Transférer",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_quick_transfer_list")
            ) {
                items(recentBeneficiaries, key = { it.userId }) { beneficiary ->
                    val shortName = beneficiary.displayName
                        .trim()
                        .split(Regex("\\s+"))
                        .firstOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: beneficiary.oneId.ifBlank { "ONE" }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .widthIn(min = 64.dp, max = 76.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button) {
                                onSelectBeneficiary(beneficiary)
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .testTag("quick_transfer_contact_${beneficiary.userId}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 1.4.dp,
                                    brush = Brush.linearGradient(
                                        listOf(HeroVioletTop.copy(alpha = 0.8f), HeroElectricBlue.copy(alpha = 0.8f))
                                    ),
                                    shape = CircleShape
                                )
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            UserAvatarBadge(
                                photoUrl = beneficiary.photoUrl,
                                displayName = beneficiary.displayName,
                                size = 48.dp
                            )
                        }
                        Text(
                            text = shortName,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionRowItem(
    tx: TransactionItem,
    fallbackUserName: String = "Utilisateur ONE",
    onClick: () -> Unit
) {
    HomeTransactionRow(
        tx = tx,
        fallbackUserName = fallbackUserName,
        onClick = onClick
    )
}

@Composable
fun HomeTransactionRow(
    tx: TransactionItem,
    fallbackUserName: String = "Utilisateur ONE",
    onClick: () -> Unit
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            reducedMotion -> 1f
            isPressed -> 0.985f
            isHovered -> 1.008f
            else -> 1f
        },
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.78f),
        label = "tx_row_scale"
    )

    val iconTint = when (tx.type) {
        TransactionType.SEND, TransactionType.P2P_SELL, TransactionType.WITHDRAWAL, TransactionType.TRANSFER_SENT -> Color(0xFFF59E0B)
        TransactionType.RECEIVE, TransactionType.P2P_BUY, TransactionType.DEPOSIT, TransactionType.TRANSFER_RECEIVED -> CryptoGreen
        TransactionType.SWAP, TransactionType.EXCHANGE -> Color(0xFF26A17B)
        TransactionType.BUY -> Color(0xFF6366F1)
        TransactionType.STAKE -> HeroVioletTop
        TransactionType.MERCHANT_PAY -> Color(0xFFEC4899)
        TransactionType.MERCHANT_RECEIVE -> ElectricBlueHighlight
        TransactionType.AFFILIATE_REWARD -> CryptoGreen
    }

    val coinSymbol = remember(tx) {
        val fullText = "${tx.amountCrypto} ${tx.title} ${tx.subtitle} ${tx.network} ${tx.currency}".uppercase()
        when {
            "MONCASH" in fullText -> "MONCASH"
            "NATCASH" in fullText -> "NATCASH"
            "BTC" in fullText || "BITCOIN" in fullText -> "BTC"
            "ETH" in fullText || "ETHEREUM" in fullText -> "ETH"
            "USDT" in fullText || "TETHER" in fullText -> "USDT"
            "BNB" in fullText -> "BNB"
            "SOL" in fullText -> "SOL"
            "DOGE" in fullText -> "DOGE"
            "XRP" in fullText -> "XRP"
            "ADA" in fullText -> "ADA"
            "AVAX" in fullText -> "AVAX"
            "HTG" in fullText -> "HTG"
            "USD" in fullText -> "USD"
            else -> "ONE"
        }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.FRANCE) }
    val resolvedMethod = tx.paymentMethod.ifBlank { tx.network }
    val statusUpper = tx.status.trim().uppercase()
    val (statusLabel, statusColor) = when {
        statusUpper in setOf("PENDING", "PENDING_VERIFICATION", "PROCESSING", "RESERVED", "EN ATTENTE") ->
            "En attente" to Color(0xFFF59E0B)
        FinancialDashboardCalculator.isApprovedStatus(statusUpper) ->
            ReceiptUtils.translateStatus(tx.status) to CryptoGreen
        FinancialDashboardCalculator.isRejectedOrFailedStatus(statusUpper) ->
            ReceiptUtils.translateStatus(tx.status) to CryptoRed
        else -> ReceiptUtils.translateStatus(tx.status) to TextSecondary
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(
            1.dp,
            if (isHovered) Color.White.copy(alpha = 0.16f) else ObsidianGlassBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.16f)),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(ObsidianCardElevated)
                        .border(1.dp, ObsidianGlassBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AssetIconBadge(symbol = coinSymbol, size = 34.dp)
                }

                val miniIcon = when (tx.type) {
                    TransactionType.SEND, TransactionType.P2P_SELL, TransactionType.TRANSFER_SENT -> Icons.Outlined.ArrowOutward
                    TransactionType.RECEIVE, TransactionType.P2P_BUY, TransactionType.TRANSFER_RECEIVED -> Icons.AutoMirrored.Outlined.CallReceived
                    TransactionType.SWAP, TransactionType.EXCHANGE -> Icons.Outlined.SwapCalls
                    TransactionType.BUY, TransactionType.DEPOSIT -> Icons.Default.Add
                    TransactionType.WITHDRAWAL -> Icons.Default.ArrowCircleUp
                    TransactionType.STAKE -> Icons.Default.CurrencyExchange
                    TransactionType.MERCHANT_PAY, TransactionType.MERCHANT_RECEIVE -> Icons.Default.QrCode2
                    TransactionType.AFFILIATE_REWARD -> Icons.Default.CardGiftcard
                }

                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(ObsidianBlack)
                        .border(1.dp, ObsidianGlassBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = miniIcon,
                        contentDescription = tx.type.name,
                        tint = iconTint,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (resolvedMethod.isNotBlank()) "${tx.title} • $resolvedMethod" else tx.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        fontSize = 13.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = dateFormatter.format(Date(tx.timestamp)),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontSize = 11.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = tx.formattedUsd,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (tx.isPositive) CryptoGreen else CryptoRed,
                        fontSize = 13.5.sp
                    )
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ComplementaryServicesSection(
    oneCardEnabled: Boolean,
    dashboardMetrics: FinancialDashboardMetrics,
    isCompactWidth: Boolean,
    onGiftCardClick: () -> Unit,
    onQrPayClick: () -> Unit,
    onMyQrClick: () -> Unit,
    onVirtualCardClick: () -> Unit,
    onOpenActivity: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Services complémentaires",
            style = MaterialTheme.typography.titleMedium.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ComplementaryServiceCard(
                icon = Icons.Outlined.CardGiftcard,
                title = "Carte cadeau",
                subtitle = "Bientôt disponible",
                accentColor = HeroVioletTop,
                badgeText = "Bientôt disponible",
                compact = isCompactWidth,
                onClick = onGiftCardClick,
                modifier = Modifier.weight(1f),
                testTag = "action_gift_card"
            )
            ComplementaryServiceCard(
                icon = Icons.Outlined.QrCodeScanner,
                title = "Paiement QR",
                subtitle = "Scanner & payer",
                accentColor = ElectricBlueHighlight,
                compact = isCompactWidth,
                onClick = onQrPayClick,
                modifier = Modifier.weight(1f),
                testTag = "action_pay_qr_service"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ComplementaryServiceCard(
                icon = Icons.Outlined.QrCode2,
                title = "Mon QR",
                subtitle = "Recevoir un paiement",
                accentColor = NeonCyan,
                compact = isCompactWidth,
                onClick = onMyQrClick,
                modifier = Modifier.weight(1f),
                testTag = "action_my_qr"
            )
            ComplementaryServiceCard(
                icon = Icons.Outlined.CreditCard,
                title = "Carte virtuelle",
                subtitle = if (oneCardEnabled) "Carte Visa ONE" else "Liste d'attente",
                accentColor = HeroElectricBlue,
                badgeText = if (oneCardEnabled) null else "Bientôt disponible",
                compact = isCompactWidth,
                onClick = onVirtualCardClick,
                modifier = Modifier.weight(1f),
                testTag = "action_virtual_card"
            )
        }

        // Compact Real Approved Flows Summary Strip (links to full Activity)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianGlassBorder),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = onOpenActivity)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Text(
                        text = "Flux HTG (${dashboardMetrics.htg.approvedTransactionsCount})",
                        color = ColorBnb,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "+%,.0f • -%,.0f HTG".format(
                            dashboardMetrics.htg.totalApprovedDeposits,
                            dashboardMetrics.htg.totalApprovedWithdrawals
                        ),
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianGlassBorder),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = onOpenActivity)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Text(
                        text = "Flux USD (${dashboardMetrics.usd.approvedTransactionsCount})",
                        color = ElectricBlueHighlight,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "+$%,.2f • -$%,.2f".format(
                            dashboardMetrics.usd.totalApprovedDeposits,
                            dashboardMetrics.usd.totalApprovedWithdrawals
                        ),
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ComplementaryServiceCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    badgeText: String? = null,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            reducedMotion -> 1f
            isPressed -> 0.96f
            isHovered -> 1.02f
            else -> 1f
        },
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.74f),
        label = "service_card_scale"
    )

    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = ObsidianSurface,
        border = BorderStroke(
            1.dp,
            if (isHovered) accentColor.copy(alpha = 0.45f) else ObsidianGlassBorder
        ),
        modifier = modifier
            .heightIn(min = 72.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = accentColor.copy(alpha = 0.25f)),
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(0.8.dp, accentColor.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ColorBnb.copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, ColorBnb.copy(alpha = 0.40f))
                    ) {
                        Text(
                            text = badgeText,
                            color = ColorBnb,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (compact) 12.5.sp else 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (badgeText.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = TextSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "Bientôt disponible",
                        color = ColorBnb.copy(alpha = 0.90f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
