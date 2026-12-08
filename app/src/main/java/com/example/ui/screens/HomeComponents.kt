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
    val sidePad = if (isCompactWidth) 14.dp else 20.dp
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = sidePad)
            .padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header: avatar + greeting, notification button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(role = Role.Button, onClick = onOpenProfile)
                    .padding(end = 8.dp, top = 2.dp, bottom = 2.dp)
            ) {
                UserAvatarBadge(
                    photoUrl = userProfile.photoUrl,
                    displayName = userProfile.displayName.ifBlank { firstName },
                    size = 44.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Bon retour",
                        color = TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = firstName,
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(ObsidianCard)
                    .clickable(role = Role.Button, onClick = onOpenNotifications)
                    .testTag("home_notifications_bell"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = "Notifications",
                    tint = TextPrimary,
                    modifier = Modifier.size(21.dp)
                )
                if (unreadNotifs > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 11.dp, end = 12.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(CryptoRed)
                            .border(1.5.dp, ObsidianCard, CircleShape)
                    )
                }
            }
        }

        // Balance card: one calm violet gradient, no glow, no animation
        val cardShape = RoundedCornerShape(28.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(HeroVioletTop, HeroIndigoMid, HeroNavyBottom),
                        start = Offset(0f, 0f),
                        end = Offset(1100f, 900f)
                    )
                )
                .drawWithContent {
                    // soft light falling on the top-right corner
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.95f, 0f),
                            radius = size.width * 0.75f
                        ),
                        radius = size.width * 0.75f,
                        center = Offset(size.width * 0.95f, 0f)
                    )
                    drawContent()
                }
                .testTag("total_balance_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 14.dp, top = 18.dp, bottom = 20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Solde total",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onToggleBalanceVisibility)
                                .testTag("home_toggle_balance_visibility"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isBalanceHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (isBalanceHidden) "Afficher le solde" else "Masquer le solde",
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (totalCryptoBalance > 0.0 && !isBalanceHidden && portfolioChange24h.isNotBlank()) {
                            Text(
                                text = portfolioChange24h,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isBalanceHidden) "$ • • • • • •" else "$%,.2f".format(combinedBalanceUsd),
                        color = Color.White,
                        fontSize = if (isCompactWidth) 34.sp else 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1.2).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = listOf(
                            userProfile.oneId.ifBlank { "Compte ONE" },
                            userProfile.kycStatus.label
                        ).joinToString("  ·  "),
                        color = Color.White.copy(alpha = 0.66f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button, onClick = onOpenWalletDetails)
                            .testTag("home_account_info_pill")
                    )
                }

                // Per-currency strip on a darker inset, like a card's bottom band
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black.copy(alpha = 0.22f))
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    currencySummaries.forEachIndexed { index, summary ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(30.dp)
                                    .background(Color.White.copy(alpha = 0.12f))
                            )
                        }
                        val amount = if (isBalanceHidden) {
                            "••••"
                        } else {
                            when (summary.currency) {
                                OneCurrency.USD -> "$%,.2f".format(summary.availableBalance)
                                OneCurrency.HTG -> "%,.0f G".format(summary.availableBalance)
                                OneCurrency.USDT -> "%,.2f ₮".format(summary.availableBalance)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(role = Role.Button) { onOpenWalletForCurrency(summary.currency) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (summary.currency) {
                                        OneCurrency.USD -> "$"
                                        OneCurrency.HTG -> "G"
                                        OneCurrency.USDT -> "₮"
                                    },
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (summary.totalPendingOrLocked > 0.0) {
                                        "${summary.currency.code} · en attente"
                                    } else {
                                        summary.currency.code
                                    },
                                    color = Color.White.copy(alpha = 0.66f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = amount,
                                    color = Color.White,
                                    fontSize = if (isCompactWidth) 12.5.sp else 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick actions: four quiet graphite tiles under the card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 8.dp else 10.dp)
        ) {
            HeroGlassActionTile(
                icon = Icons.Outlined.Add,
                label = "Dépôt",
                compact = isCompactWidth,
                onClick = onDepositClick,
                modifier = Modifier.weight(1f),
                testTag = "action_deposit"
            )
            HeroGlassActionTile(
                icon = Icons.Outlined.ArrowOutward,
                label = "Envoyer",
                compact = isCompactWidth,
                onClick = onTransferClick,
                modifier = Modifier.weight(1f),
                testTag = "action_transfer"
            )
            HeroGlassActionTile(
                icon = Icons.Outlined.ArrowDownward,
                label = "Retrait",
                compact = isCompactWidth,
                onClick = onWithdrawClick,
                modifier = Modifier.weight(1f),
                testTag = "action_withdraw"
            )
            HeroGlassActionTile(
                icon = Icons.Outlined.QrCodeScanner,
                label = "Payer",
                compact = isCompactWidth,
                onClick = onQrPayClick,
                modifier = Modifier.weight(1f),
                testTag = "action_pay_qr"
            )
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
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && isPressed) 0.95f else 1f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "action_tile_scale"
    )
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(ObsidianSurface)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.18f)),
                role = Role.Button,
                onClick = onClick
            )
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
            .padding(vertical = if (compact) 12.dp else 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 36.dp else 40.dp)
                .clip(CircleShape)
                .background(ObsidianCardElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(if (compact) 18.dp else 20.dp)
            )
        }
        Text(
            text = label,
            color = TextSecondary,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (compact) 11.sp else 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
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
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && isPressed) 0.985f else 1f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.8f),
        label = "tx_row_scale"
    )

    val typeIcon = when (tx.type) {
        TransactionType.DEPOSIT, TransactionType.BUY -> Icons.Outlined.Add
        TransactionType.WITHDRAWAL -> Icons.Outlined.ArrowDownward
        TransactionType.SEND, TransactionType.P2P_SELL, TransactionType.TRANSFER_SENT -> Icons.Outlined.ArrowOutward
        TransactionType.RECEIVE, TransactionType.P2P_BUY, TransactionType.TRANSFER_RECEIVED -> Icons.AutoMirrored.Outlined.CallReceived
        TransactionType.SWAP, TransactionType.EXCHANGE, TransactionType.STAKE -> Icons.Outlined.SwapCalls
        TransactionType.MERCHANT_PAY, TransactionType.MERCHANT_RECEIVE -> Icons.Outlined.QrCode2
        TransactionType.AFFILIATE_REWARD -> Icons.Outlined.CardGiftcard
    }
    val typeLabel = when (tx.type) {
        TransactionType.DEPOSIT -> "Dépôt"
        TransactionType.WITHDRAWAL -> "Retrait"
        TransactionType.TRANSFER_SENT -> "Envoyé"
        TransactionType.TRANSFER_RECEIVED -> "Reçu"
        else -> ReceiptUtils.translateStatus(tx.type.name)
    }

    val dateFormatter = remember { SimpleDateFormat("d MMM yyyy · HH:mm", Locale.FRANCE) }
    val resolvedMethod = tx.paymentMethod.ifBlank { tx.network }
        .takeUnless {
            it.equals("ONE WALLET", ignoreCase = true) ||
                it.equals("ONE_TRANSFER", ignoreCase = true) ||
                tx.title.contains(it, ignoreCase = true)
        }
        .orEmpty()
    val statusUpper = tx.status.trim().uppercase()
    val (statusLabel, statusColor) = when {
        statusUpper in setOf("PENDING", "PENDING_VERIFICATION", "PROCESSING", "RESERVED", "EN ATTENTE") ->
            "En attente" to Color(0xFFF5B544)
        FinancialDashboardCalculator.isRejectedOrFailedStatus(statusUpper) ->
            ReceiptUtils.translateStatus(tx.status) to CryptoRed
        else -> typeLabel to TextMuted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(22.dp))
            .background(ObsidianSurface)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.12f)),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(ObsidianCardElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = typeIcon,
                contentDescription = typeLabel,
                tint = TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (resolvedMethod.isNotBlank()) "${tx.title}  |  $resolvedMethod" else tx.title,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dateFormatter.format(Date(tx.timestamp)),
                color = TextMuted,
                fontSize = 12.sp,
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
                color = if (tx.isPositive) CryptoGreen else CryptoRed,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1
            )
            Text(
                text = statusLabel,
                color = statusColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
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
