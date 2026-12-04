package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FinancialDashboardCalculator
import com.example.data.ReceiptUtils
import com.example.data.WalletBreakdownHelper
import com.example.model.AppScreen
import com.example.model.CryptoAsset
import com.example.model.TransactionItem
import com.example.model.TransactionType
import com.example.ui.components.AssetIconBadge
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.ReceiptActionRow
import com.example.ui.theme.BorderDark
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.HeroElectricBlue
import com.example.ui.theme.HeroVioletTop
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OneFinanceViewModel
import com.example.viewmodel.WalletViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    val totalCryptoBalance by viewModel.totalBalanceUsd.collectAsState()
    val totalFiatBalance by oneViewModel.totalFiatEquivalentUsd.collectAsState()
    val fiatWallets by oneViewModel.fiatWallets.collectAsState()
    val deposits by oneViewModel.deposits.collectAsState()
    val withdrawals by oneViewModel.withdrawals.collectAsState()
    val transfers by oneViewModel.transfers.collectAsState()
    val recentBeneficiaries by oneViewModel.recentBeneficiaries.collectAsState()
    val userProfile by oneViewModel.userProfile.collectAsState()
    val portfolioChange24h by viewModel.portfolioChange24hText.collectAsState()
    val providerConfig by oneViewModel.providerConfig.collectAsState()
    val assets by viewModel.assets.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    val activityFilter by viewModel.activityFilter.collectAsState()
    val unreadNotifs by viewModel.unreadNotificationsCount.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val initialPrefs = remember(context) { com.example.data.AppPreferencesStore.ensureLoaded(context) }

    var isBalanceHidden by rememberSaveable { mutableStateOf(initialPrefs.hideBalanceByDefault) }
    var selectedTxForDetail by remember { mutableStateOf<TransactionItem?>(null) }

    val combinedBalanceUsd = totalCryptoBalance + totalFiatBalance
    val currencySummaries = remember(fiatWallets, deposits, withdrawals) {
        WalletBreakdownHelper.buildSummaries(fiatWallets, deposits, withdrawals)
    }
    val dashboardMetrics = remember(userProfile.userId, deposits, withdrawals, transfers, transactions) {
        FinancialDashboardCalculator.compute(
            currentUserId = userProfile.userId,
            deposits = deposits,
            withdrawals = withdrawals,
            transfers = transfers,
            otherApprovedTransactions = transactions
        )
    }
    val ownedAssets = remember(assets) {
        WalletBreakdownHelper.filterActiveCryptoAssets(assets)
    }

    // Auto-refresh wallets whenever transaction list or latest status updates
    val latestTxSignature = transactions.firstOrNull()?.let { "${it.id}_${it.status}" } ?: ""
    LaunchedEffect(transactions.size, latestTxSignature) {
        if (transactions.isNotEmpty()) {
            oneViewModel.refreshWalletsNow()
        }
    }

    val filteredTransactions = remember(transactions, activityFilter) {
        when (activityFilter) {
            "Dépôts" -> transactions.filter { it.type == TransactionType.DEPOSIT }
            "Retraits" -> transactions.filter { it.type == TransactionType.WITHDRAWAL }
            "Transferts" -> transactions.filter {
                it.type == TransactionType.TRANSFER_SENT || it.type == TransactionType.TRANSFER_RECEIVED ||
                    it.type == TransactionType.SEND || it.type == TransactionType.RECEIVE
            }
            else -> transactions
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        val isCompactWidth = maxWidth < 360.dp
        val isWideScreen = maxWidth >= 600.dp
        val horizontalPad = if (isCompactWidth) 14.dp else 20.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Hero Violet-Blue Wallet Card (Header + Balance + Currencies + 4 Primary Actions)
            item {
                HomeStaggeredReveal(delayMillis = 0) {
                    HomeHeroWalletCard(
                        userProfile = userProfile,
                        combinedBalanceUsd = combinedBalanceUsd,
                        totalCryptoBalance = totalCryptoBalance,
                        portfolioChange24h = portfolioChange24h,
                        currencySummaries = currencySummaries,
                        unreadNotifs = unreadNotifs,
                        isBalanceHidden = isBalanceHidden,
                        isCompactWidth = isCompactWidth,
                        isWideScreen = isWideScreen,
                        onToggleBalanceVisibility = { isBalanceHidden = !isBalanceHidden },
                        onOpenProfile = { viewModel.navigateTo(AppScreen.PROFILE) },
                        onOpenNotifications = { viewModel.navigateTo(AppScreen.NOTIFICATIONS) },
                        onOpenWalletForCurrency = { currency ->
                            oneViewModel.setPreferredCurrency(currency)
                            viewModel.navigateTo(AppScreen.WALLET)
                        },
                        onOpenWalletDetails = { viewModel.navigateTo(AppScreen.WALLET) },
                        onTransferClick = { viewModel.navigateTo(AppScreen.TRANSFER) },
                        onDepositClick = { viewModel.navigateTo(AppScreen.DEPOSIT) },
                        onQrPayClick = { viewModel.navigateTo(AppScreen.QR_PAY) },
                        onWithdrawClick = { viewModel.navigateTo(AppScreen.WITHDRAW) }
                    )
                }
            }

            // Owned crypto chips ONLY when real balance > 0
            if (ownedAssets.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPad)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ownedAssets.forEach { asset ->
                            BalanceAssetChip(
                                asset = asset,
                                onClick = {
                                    viewModel.updateSendAsset(asset.symbol)
                                    viewModel.navigateTo(AppScreen.SEND)
                                }
                            )
                        }
                    }
                }
            }

            // 2. Quick Transfer ("Transferts rapides" — strictly real beneficiaries)
            item {
                HomeStaggeredReveal(delayMillis = 55) {
                    QuickTransferSection(
                        recentBeneficiaries = recentBeneficiaries,
                        onSelectBeneficiary = { beneficiary ->
                            oneViewModel.selectTransferRecipient(beneficiary)
                            viewModel.navigateTo(AppScreen.TRANSFER)
                        },
                        onOpenNewTransfer = { viewModel.navigateTo(AppScreen.TRANSFER) },
                        modifier = Modifier.padding(horizontal = horizontalPad)
                    )
                }
            }

            // 3. Recent Transactions ("Transactions récentes" + "Voir tout")
            item {
                HomeStaggeredReveal(delayMillis = 110) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPad),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Transactions récentes",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 16.sp
                                )
                            )

                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Button) {
                                        viewModel.navigateTo(AppScreen.ACTIVITY)
                                    }
                                    .padding(horizontal = 8.dp)
                                    .testTag("home_see_all_transactions"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Voir tout",
                                    color = HeroVioletTop.copy(alpha = 0.95f),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Tout", "Dépôts", "Retraits", "Transferts").forEach { filter ->
                                val isSelected = activityFilter == filter || (filter == "Tout" && activityFilter == "All")
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.setActivityFilter(filter) },
                                    label = {
                                        Text(
                                            text = filter,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = HeroElectricBlue.copy(alpha = 0.24f),
                                        selectedLabelColor = Color.White,
                                        containerColor = ObsidianSurface,
                                        labelColor = TextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = if (isSelected) HeroElectricBlue.copy(alpha = 0.7f) else ObsidianGlassBorder
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (filteredTransactions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianGlassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPad)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Aucune transaction pour le moment",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                items(filteredTransactions.take(10), key = { it.id }) { tx ->
                    Box(modifier = Modifier.padding(horizontal = horizontalPad)) {
                        HomeTransactionRow(
                            tx = tx,
                            fallbackUserName = userProfile.displayName.ifBlank { "Utilisateur ONE" },
                            onClick = { selectedTxForDetail = tx }
                        )
                    }
                }
            }

            // 4. Complementary Services (Carte cadeau, Paiement QR, Mon QR, Carte virtuelle)
            item {
                HomeStaggeredReveal(delayMillis = 150) {
                    ComplementaryServicesSection(
                        oneCardEnabled = providerConfig.oneCardEnabled,
                        dashboardMetrics = dashboardMetrics,
                        isCompactWidth = isCompactWidth,
                        onGiftCardClick = { viewModel.navigateTo(AppScreen.GIFT_CARDS) },
                        onQrPayClick = { viewModel.navigateTo(AppScreen.QR_PAY) },
                        onMyQrClick = { viewModel.navigateTo(AppScreen.RECEIVE) },
                        onVirtualCardClick = { viewModel.navigateTo(AppScreen.VIRTUAL_CARD) },
                        onOpenActivity = { viewModel.navigateTo(AppScreen.ACTIVITY) },
                        modifier = Modifier.padding(horizontal = horizontalPad)
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    selectedTxForDetail?.let { tx ->
        ModalBottomSheet(
            onDismissRequest = { selectedTxForDetail = null },
            sheetState = rememberModalBottomSheetState(),
            containerColor = SurfaceDark,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .size(36.dp, 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(BorderDark)
                )
            }
        ) {
            TransactionDetailSheetContent(
                tx = tx,
                ownerName = userProfile.displayName.ifBlank { "Utilisateur ONE" },
                oneId = userProfile.oneId.ifBlank { "ONE" },
                onDismiss = { selectedTxForDetail = null }
            )
        }
    }
}

@Composable
fun BalanceAssetChip(
    asset: CryptoAsset,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(16.dp)),
        color = ObsidianSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssetIconBadge(symbol = asset.symbol, size = 24.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = asset.symbol,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
                Text(
                    text = asset.formattedBalance,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                )
            }
        }
    }
}

@Composable
fun TransactionDetailSheetContent(
    tx: TransactionItem,
    ownerName: String = "Utilisateur ONE",
    oneId: String = "ONE",
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val detailSymbol = remember(tx) {
            val text = "${tx.amountCrypto} ${tx.title} ${tx.subtitle} ${tx.network} ${tx.currency}".uppercase()
            when {
                "MONCASH" in text -> "MONCASH"
                "NATCASH" in text -> "NATCASH"
                "BTC" in text || "BITCOIN" in text -> "BTC"
                "ETH" in text || "ETHEREUM" in text -> "ETH"
                "USDT" in text || "TETHER" in text -> "USDT"
                "BNB" in text -> "BNB"
                "SOL" in text -> "SOL"
                "DOGE" in text -> "DOGE"
                "XRP" in text -> "XRP"
                "ADA" in text -> "ADA"
                "AVAX" in text -> "AVAX"
                "HTG" in text -> "HTG"
                "USD" in text -> "USD"
                else -> "ONE"
            }
        }
        AssetIconBadge(symbol = detailSymbol, size = 64.dp)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = tx.formattedUsd,
            style = MaterialTheme.typography.displayMedium.copy(
                fontWeight = FontWeight.Bold,
                color = if (tx.isPositive) CryptoGreen else CryptoRed
            )
        )
        Text(
            text = tx.amountCrypto,
            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
        )

        Spacer(modifier = Modifier.height(16.dp))

        val detailDateFormatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE) }
        CryptoGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                val statusLabel = ReceiptUtils.translateStatus(tx.status)
                DetailRow("ID transaction", tx.id)
                DetailRow("Nom d'utilisateur", tx.userName.ifBlank { ownerName })
                DetailRow("Type", tx.type.name)
                DetailRow("Moyen de paiement", tx.paymentMethod.ifBlank { tx.network })
                DetailRow("Montant", "${"%.2f".format(tx.nativeAmount)} ${tx.currency}")
                DetailRow("Devise", tx.currency)
                DetailRow("Frais", "${"%.2f".format(tx.feeUsd)} ${tx.currency}")
                DetailRow("Date et heure", detailDateFormatter.format(Date(tx.timestamp)))
                DetailRow("Statut", statusLabel)
                DetailRow("Référence de paiement", tx.referenceCode.ifBlank { tx.txHash })
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        ReceiptActionRow(
            tx = tx,
            ownerName = ownerName,
            oneId = oneId
        )

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onDismiss),
            color = SurfaceElevated
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("Fermer", color = NeonCyan, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall.copy(color = TextMuted))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
        )
    }
}
