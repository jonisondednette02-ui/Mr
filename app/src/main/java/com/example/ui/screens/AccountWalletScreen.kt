package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FinancialCalculator
import com.example.data.FxRatesState
import com.example.data.WalletBreakdownHelper
import com.example.model.AppScreen
import com.example.model.CurrencyWalletSummary
import com.example.model.OneCurrency
import com.example.ui.components.AssetIconBadge
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.One3dIconButton
import com.example.ui.components.One3dPillButton
import com.example.ui.components.OneButtonVariant
import com.example.ui.components.OnePrimary3dButton
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.ElectricBlueHighlight
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OneFinanceViewModel
import com.example.viewmodel.WalletViewModel

@Composable
fun AccountWalletScreen(
    walletViewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        walletViewModel.navigateTo(AppScreen.HOME)
    }

    val context = LocalContext.current
    val profile by oneViewModel.userProfile.collectAsState()
    val fiatWallets by oneViewModel.fiatWallets.collectAsState()
    val totalFiatUsd by oneViewModel.totalFiatEquivalentUsd.collectAsState()
    val totalCryptoUsd by walletViewModel.totalBalanceUsd.collectAsState()
    val assets by walletViewModel.assets.collectAsState()
    val deposits by oneViewModel.deposits.collectAsState()
    val withdrawals by oneViewModel.withdrawals.collectAsState()
    val fxRatesState by oneViewModel.fxRatesState.collectAsState()

    val summaries = remember(fiatWallets, deposits, withdrawals) {
        WalletBreakdownHelper.buildSummaries(fiatWallets, deposits, withdrawals)
    }
    val activeCryptoAssets = remember(assets) {
        WalletBreakdownHelper.filterActiveCryptoAssets(assets)
    }

    val pendingWithdrawsCount = withdrawals.count { it.status == "PENDING" }
    val combinedTotalUsd = totalFiatUsd + totalCryptoUsd

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ONE WALLET",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = NeonCyan,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp
                        )
                    )
                    Text(
                        text = "Portefeuille multi-devises",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (profile.oneId.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceElevated,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("ONE ID", profile.oneId))
                                    Toast.makeText(context, "Identifiant ${profile.oneId} copié", Toast.LENGTH_SHORT).show()
                                }
                                .testTag("wallet_copy_one_id")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = profile.oneId,
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copier identifiant ONE",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    One3dIconButton(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Actualiser le portefeuille",
                        tint = ElectricBlueHighlight,
                        onClick = {
                            oneViewModel.refreshWalletsNow()
                            oneViewModel.refreshFxRates()
                            Toast.makeText(context, "Soldes et taux actualisés", Toast.LENGTH_SHORT).show()
                        },
                        testTag = "wallet_refresh_button"
                    )
                }
            }
        }

        // Combined Summary Card
        item {
            CryptoGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = BorderGlow.copy(alpha = 0.6f),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(SurfaceElevated.copy(alpha = 0.8f), SurfaceCard)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Solde global estimé (USD)",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CryptoGreen.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = CryptoGreen,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = profile.kycStatus.label,
                                    color = CryptoGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "$%,.2f USD".format(combinedTotalUsd),
                        style = MaterialTheme.typography.displayMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 30.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val pendingLine = if (pendingWithdrawsCount == 0) {
                        "Aucune opération en attente • Soldes 100% disponibles"
                    } else {
                        "En attente : $pendingWithdrawsCount retrait(s)"
                    }
                    Text(
                        text = pendingLine,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (pendingWithdrawsCount > 0) Color(0xFFF59E0B) else TextMuted
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Actions principales 3D: Dépôt, Retrait, Transfert, Recevoir, Crypto
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OnePrimary3dButton(
                            text = "Dépôt",
                            icon = Icons.Default.AccountBalanceWallet,
                            variant = OneButtonVariant.ELECTRIC_PRIMARY,
                            height = 50.dp,
                            cornerRadius = 16.dp,
                            onClick = { walletViewModel.navigateTo(AppScreen.DEPOSIT) },
                            modifier = Modifier.weight(1f),
                            testTag = "wallet_deposit_button"
                        )
                        OnePrimary3dButton(
                            text = "Retrait",
                            icon = Icons.Default.ArrowDownward,
                            variant = OneButtonVariant.DEEP_RELIEF,
                            height = 50.dp,
                            cornerRadius = 16.dp,
                            onClick = { walletViewModel.navigateTo(AppScreen.WITHDRAW) },
                            modifier = Modifier.weight(1f),
                            testTag = "wallet_withdraw_button"
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OnePrimary3dButton(
                            text = "Transfert",
                            icon = Icons.AutoMirrored.Filled.Send,
                            variant = OneButtonVariant.LUMINOUS_BLUE,
                            height = 50.dp,
                            cornerRadius = 16.dp,
                            onClick = { walletViewModel.navigateTo(AppScreen.TRANSFER) },
                            modifier = Modifier.weight(1f),
                            testTag = "wallet_transfer_button"
                        )
                        OnePrimary3dButton(
                            text = "Recevoir",
                            icon = Icons.Default.QrCode2,
                            variant = OneButtonVariant.GLASS_SECONDARY,
                            height = 50.dp,
                            cornerRadius = 16.dp,
                            onClick = { walletViewModel.navigateTo(AppScreen.RECEIVE) },
                            modifier = Modifier.weight(1f),
                            testTag = "wallet_receive_button"
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OnePrimary3dButton(
                        text = "Portefeuille Crypto (USDT / USDC)",
                        icon = Icons.Default.AccountBalanceWallet,
                        variant = OneButtonVariant.GLASS_SECONDARY,
                        height = 50.dp,
                        cornerRadius = 16.dp,
                        onClick = { walletViewModel.navigateTo(AppScreen.CRYPTO_WALLET) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "wallet_crypto_button"
                    )
                }
            }
        }

        // Fiat & Stablecoin Balances Section (USD, HTG, USDT)
        item {
            Text(
                text = "Comptes Devises (USD • HTG • USDT)",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        items(summaries, key = { it.currency.code }) { summary ->
            CurrencySummaryWalletCard(
                summary = summary,
                fxRatesState = fxRatesState,
                onDepositClick = {
                    oneViewModel.setPreferredCurrency(summary.currency)
                    walletViewModel.navigateTo(AppScreen.DEPOSIT)
                },
                onWithdrawClick = {
                    oneViewModel.setPreferredCurrency(summary.currency)
                    walletViewModel.navigateTo(AppScreen.WITHDRAW)
                },
                onTransferClick = {
                    oneViewModel.setPreferredCurrency(summary.currency)
                    walletViewModel.navigateTo(AppScreen.TRANSFER)
                },
                onReceiveClick = {
                    oneViewModel.setPreferredCurrency(summary.currency)
                    walletViewModel.navigateTo(AppScreen.RECEIVE)
                }
            )
        }

        // Only display active/configured crypto assets (balance > 0)
        if (activeCryptoAssets.isNotEmpty()) {
            item {
                Text(
                    text = "Actifs Cryptomonnaies configurés",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            items(activeCryptoAssets, key = { it.id }) { asset ->
                CryptoGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            walletViewModel.updateSendAsset(asset.symbol)
                            walletViewModel.navigateTo(AppScreen.SEND)
                        },
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssetIconBadge(symbol = asset.symbol, size = 38.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = asset.name,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${asset.symbol} • ${asset.network}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${asset.formattedBalance} ${asset.symbol}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (asset.currentPriceUsd > 0.0) asset.formattedBalanceUsd else "Cours indisponible",
                                color = if (asset.balanceUsd > 0.0) NeonCyan else TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun CurrencySummaryWalletCard(
    summary: CurrencyWalletSummary,
    fxRatesState: FxRatesState,
    onDepositClick: () -> Unit,
    onWithdrawClick: () -> Unit,
    onTransferClick: () -> Unit,
    onReceiveClick: () -> Unit
) {
    val accent = when (summary.currency) {
        OneCurrency.USD -> NeonCyan
        OneCurrency.HTG -> ColorBnb
        OneCurrency.USDT -> CryptoGreen
    }
    val fxAvailable = fxRatesState as? FxRatesState.Available
    val usdEquivalentLine = when (summary.currency) {
        OneCurrency.USD -> "Devise de référence ONE WALLET"
        OneCurrency.HTG -> if (fxAvailable != null && fxAvailable.usdToHtg > 0.0) {
            val eqUsd = FinancialCalculator.convertToUsdApprox(
                amount = summary.availableBalance,
                currency = OneCurrency.HTG,
                usdToHtgRate = fxAvailable.usdToHtg,
                usdtToUsdRate = fxAvailable.usdtToUsd
            )
            "≈ $%,.2f USD • 1 USD = %,.2f HTG".format(eqUsd, fxAvailable.usdToHtg)
        } else {
            "Taux USD/HTG en cours d'actualisation"
        }
        OneCurrency.USDT -> if (fxAvailable != null) {
            val eqUsd = FinancialCalculator.convertToUsdApprox(
                amount = summary.availableBalance,
                currency = OneCurrency.USDT,
                usdToHtgRate = fxAvailable.usdToHtg,
                usdtToUsdRate = fxAvailable.usdtToUsd
            )
            "≈ $%,.2f USD • 1 USDT = $%.4f".format(eqUsd, fxAvailable.usdtToUsd)
        } else {
            "Stablecoin dollar indexé (USDT)"
        }
    }

    CryptoGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_card_${summary.currency.code.lowercase()}"),
        borderColor = accent.copy(alpha = 0.38f),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = summary.currency.symbol,
                            color = accent,
                            fontWeight = FontWeight.Black,
                            fontSize = 17.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "${summary.currency.code} — ${summary.currency.displayName}",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = usdEquivalentLine,
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Available vs Pending/Locked breakdown
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceElevated,
                border = BorderStroke(1.dp, BorderDark)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Solde disponible",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                        Text(
                            text = formatAmountForCurrency(summary.availableBalance, summary.currency),
                            color = accent,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = if (summary.totalPendingOrLocked > 0.0) Color(0xFFF59E0B) else TextMuted,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "En attente / bloqué",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = formatAmountForCurrency(summary.totalPendingOrLocked, summary.currency),
                            color = if (summary.totalPendingOrLocked > 0.0) Color(0xFFF59E0B) else TextMuted,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }

                    if (summary.pendingDepositAmount > 0.0) {
                        Text(
                            text = "• Fonds en attente de confirmation : +${formatAmountForCurrency(summary.pendingDepositAmount, summary.currency)}",
                            color = Color(0xFFF59E0B),
                            fontSize = 11.sp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Fonds bloqués",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            text = formatAmountForCurrency(summary.lockedBalance, summary.currency),
                            color = if (summary.lockedBalance > 0.0) Color(0xFFF59E0B) else TextMuted,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total dépôts confirmés",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "+${formatAmountForCurrency(summary.confirmedDepositsTotal, summary.currency)}",
                            color = CryptoGreen,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total retraits confirmés",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            text = formatAmountForCurrency(summary.confirmedWithdrawalsTotal, summary.currency),
                            color = TextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Per-currency Quick Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (summary.currency != OneCurrency.USDT) {
                    WalletActionPill(
                        label = "Dépôt",
                        accent = accent,
                        onClick = onDepositClick,
                        testTag = "wallet_${summary.currency.code.lowercase()}_deposit"
                    )
                    WalletActionPill(
                        label = "Retrait",
                        accent = TextPrimary,
                        onClick = onWithdrawClick,
                        testTag = "wallet_${summary.currency.code.lowercase()}_withdraw"
                    )
                }

                WalletActionPill(
                    label = "Transfert",
                    accent = Color(0xFFC4B5FD),
                    onClick = onTransferClick,
                    testTag = "wallet_${summary.currency.code.lowercase()}_transfer"
                )
                WalletActionPill(
                    label = "Recevoir",
                    accent = NeonCyan,
                    onClick = onReceiveClick,
                    testTag = "wallet_${summary.currency.code.lowercase()}_receive"
                )

                if (summary.currency == OneCurrency.USDT) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, BorderDark)
                    ) {
                        Text(
                            text = "Historique (lecture seule)",
                            color = TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletActionPill(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    One3dPillButton(
        text = label,
        accentColor = accent,
        onClick = onClick,
        testTag = testTag
    )
}

private fun formatAmountForCurrency(amount: Double, currency: OneCurrency): String {
    return when (currency) {
        OneCurrency.USD -> "$%,.2f USD".format(amount)
        OneCurrency.HTG -> "%,.2f HTG".format(amount)
        OneCurrency.USDT -> "%,.2f USDT".format(amount)
    }
}
