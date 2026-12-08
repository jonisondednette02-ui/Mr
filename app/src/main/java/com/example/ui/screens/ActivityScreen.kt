package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FinancialDashboardCalculator
import com.example.model.AppScreen
import com.example.model.CurrencyFinancialTotals
import com.example.model.OneCurrency
import com.example.model.TransactionItem
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.One3dPillButton
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.ElectricBlueHighlight
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OneFinanceViewModel
import com.example.viewmodel.WalletViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    viewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateTo(AppScreen.HOME)
    }

    val transactions by viewModel.transactions.collectAsState()
    val profile by oneViewModel.userProfile.collectAsState()
    val deposits by oneViewModel.deposits.collectAsState()
    val withdrawals by oneViewModel.withdrawals.collectAsState()
    val transfers by oneViewModel.transfers.collectAsState()
    val activityFilter by viewModel.activityFilter.collectAsState()
    var selectedTx by remember { mutableStateOf<TransactionItem?>(null) }
    var dashboardCurrency by remember { mutableStateOf(OneCurrency.HTG) }

    var typeFilter by remember { mutableStateOf("Tous") }
    var currencyFilter by remember { mutableStateOf("Toutes") }
    var statusFilter by remember { mutableStateOf("Tous") }
    var dateRange by remember { mutableStateOf(FinancialDashboardCalculator.ActivityDateRange.ALL) }

    LaunchedEffect(activityFilter) {
        when (activityFilter.trim().uppercase()) {
            "ALL", "TOUT", "TOUTES", "" -> {
                typeFilter = "Tous"
                currencyFilter = "Toutes"
                statusFilter = "Tous"
            }
            "DÉPÔTS", "DEPOTS", "DEPOSIT" -> typeFilter = "Dépôts"
            "RETRAITS", "WITHDRAWAL" -> typeFilter = "Retraits"
            "TRANSFERTS", "TRANSFER" -> typeFilter = "Transferts"
            "HTG" -> currencyFilter = "HTG"
            "USD" -> currencyFilter = "USD"
            "USDT" -> currencyFilter = "USDT"
            "APPROUVÉES", "APPROUVEES", "APPROVED" -> statusFilter = "Approuvées"
            "EN ATTENTE", "PENDING" -> statusFilter = "En attente"
            "REFUSÉES", "REFUSEES", "REJECTED" -> statusFilter = "Refusées"
        }
    }

    val dashboardMetrics = remember(profile.userId, deposits, withdrawals, transfers, transactions) {
        FinancialDashboardCalculator.compute(
            currentUserId = profile.userId,
            deposits = deposits,
            withdrawals = withdrawals,
            transfers = transfers,
            otherApprovedTransactions = transactions
        )
    }

    val typeOptions = listOf("Tous", "Dépôts", "Retraits", "Transferts")
    fun typeLabel(option: String) = if (option == "Transferts") "Transferts P2P" else option
    val statusOptions = listOf("Tous", "Approuvées", "En attente", "Refusées")
    val currencyOptions = listOf("Toutes", "HTG", "USD", "USDT")
    val dateOptions = FinancialDashboardCalculator.ActivityDateRange.entries
    val hasActiveFilter = typeFilter != "Tous" || currencyFilter != "Toutes" || statusFilter != "Tous" || dateRange != FinancialDashboardCalculator.ActivityDateRange.ALL

    val filtered = remember(transactions, typeFilter, currencyFilter, statusFilter, dateRange) {
        FinancialDashboardCalculator.filterTransactionsMulti(
            transactions = transactions,
            typeFilter = typeFilter,
            currencyFilter = currencyFilter,
            statusFilter = statusFilter,
            dateRange = dateRange
        )
    }

    val groupedByDay = remember(filtered) {
        filtered
            .sortedByDescending { it.timestamp }
            .groupBy { historyDayLabel(it.timestamp) }
    }

    val ownerName = profile.displayName.ifBlank { "Utilisateur ONE" }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Historique des transactions",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Text(
                text = "Dépôts, retraits et transferts P2P. Seules les opérations approuvées entrent dans les totaux.",
                color = TextSecondary,
                fontSize = 12.sp
            )
        }

        // Tableau de bord financier (HTG vs USD strictement séparés)
        item {
            val activeTotals = if (dashboardCurrency == OneCurrency.HTG) {
                dashboardMetrics.htg
            } else {
                dashboardMetrics.usd
            }
            FinancialDashboardCard(
                selectedCurrency = dashboardCurrency,
                onSelectCurrency = { dashboardCurrency = it },
                totals = activeTotals,
                pendingExcludedCount = dashboardMetrics.pendingExcludedCount,
                rejectedExcludedCount = dashboardMetrics.rejectedExcludedCount
            )
        }

        // Filtres multi-critères (Type, Statut, Devise, Date)
        item {
            CryptoGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                borderColor = BorderDark
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Filtres (${filtered.size} résultat(s))",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        if (hasActiveFilter) {
                            Text(
                                text = "Réinitialiser",
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clickable {
                                        typeFilter = "Tous"
                                        currencyFilter = "Toutes"
                                        statusFilter = "Tous"
                                        dateRange = FinancialDashboardCalculator.ActivityDateRange.ALL
                                        viewModel.setActivityFilter("Toutes")
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("activity_filter_reset")
                            )
                        }
                    }

                    // Type
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Type :", color = TextMuted, fontSize = 11.sp)
                        typeOptions.forEach { option ->
                            val isSelected = typeFilter == option
                            FilterChip(
                                selected = isSelected,
                                onClick = { typeFilter = option },
                                label = { Text(typeLabel(option), fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = NeonCyan,
                                    containerColor = SurfaceElevated,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = if (isSelected) NeonCyan else BorderDark
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("activity_filter_${option.lowercase()}")
                            )
                        }
                    }

                    // Statut
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Statut :", color = TextMuted, fontSize = 11.sp)
                        statusOptions.forEach { option ->
                            val isSelected = statusFilter == option
                            FilterChip(
                                selected = isSelected,
                                onClick = { statusFilter = option },
                                label = { Text(option, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = NeonCyan,
                                    containerColor = SurfaceElevated,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = if (isSelected) NeonCyan else BorderDark
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("activity_filter_status_${option.lowercase()}")
                            )
                        }
                    }

                    // Devise
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Devise :", color = TextMuted, fontSize = 11.sp)
                        currencyOptions.forEach { option ->
                            val isSelected = currencyFilter == option
                            FilterChip(
                                selected = isSelected,
                                onClick = { currencyFilter = option },
                                label = { Text(option, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = NeonCyan,
                                    containerColor = SurfaceElevated,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = if (isSelected) NeonCyan else BorderDark
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("activity_filter_${option.lowercase()}")
                            )
                        }
                    }

                    // Période / Date
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Date :", color = TextMuted, fontSize = 11.sp)
                        dateOptions.forEach { option ->
                            val isSelected = dateRange == option
                            FilterChip(
                                selected = isSelected,
                                onClick = { dateRange = option },
                                label = { Text(option.label, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = NeonCyan,
                                    containerColor = SurfaceElevated,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = if (isSelected) NeonCyan else BorderDark
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("activity_filter_date_${option.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (transactions.isEmpty()) {
                            "Aucun dépôt, retrait ou transfert P2P pour l'instant"
                        } else {
                            "Aucune transaction pour ce filtre"
                        },
                        color = TextMuted
                    )
                }
            }
        } else {
            groupedByDay.forEach { (dayLabel, dayTransactions) ->
                item(key = "day_$dayLabel") {
                    Text(
                        text = dayLabel,
                        color = TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .padding(top = 6.dp, start = 4.dp)
                            .testTag("activity_day_header")
                    )
                }
                items(dayTransactions, key = { it.id }) { tx ->
                    TransactionRowItem(
                        tx = tx,
                        fallbackUserName = ownerName,
                        onClick = { selectedTx = tx }
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    selectedTx?.let { tx ->
        ModalBottomSheet(
            onDismissRequest = { selectedTx = null },
            sheetState = rememberModalBottomSheetState(),
            containerColor = SurfaceDark
        ) {
            TransactionDetailSheetContent(
                tx = tx,
                ownerName = ownerName,
                oneId = profile.oneId.ifBlank { "ONE" },
                onDismiss = { selectedTx = null }
            )
        }
    }
}

/** "Aujourd'hui", "Hier", or the full date in French, used as a section header. */
internal fun historyDayLabel(timestamp: Long, nowMs: Long = System.currentTimeMillis()): String {
    fun startOfDay(ms: Long) = Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val today = startOfDay(nowMs)
    val yesterday = startOfDay(today - 1) // DST-safe: last millisecond of the previous day
    val day = startOfDay(timestamp)
    return when {
        day == today -> "Aujourd'hui"
        day == yesterday -> "Hier"
        else -> SimpleDateFormat("EEEE d MMMM yyyy", Locale.FRANCE)
            .format(timestamp)
            .replaceFirstChar { it.titlecase(Locale.FRANCE) }
    }
}

@Composable
private fun FinancialDashboardCard(
    selectedCurrency: OneCurrency,
    onSelectCurrency: (OneCurrency) -> Unit,
    totals: CurrencyFinancialTotals,
    pendingExcludedCount: Int,
    rejectedExcludedCount: Int
) {
    val accent = if (selectedCurrency == OneCurrency.HTG) ColorBnb else NeonCyan
    fun fmt(v: Double): String = if (selectedCurrency == OneCurrency.HTG) {
        "%,.2f HTG".format(v)
    } else {
        "$%,.2f USD".format(v)
    }

    CryptoGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("financial_dashboard_card"),
        borderColor = accent.copy(alpha = 0.45f),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tableau de bord approuvé",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Devise isolée : ${selectedCurrency.code} (sans mélange)",
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(OneCurrency.HTG, OneCurrency.USD).forEach { curr ->
                        val active = selectedCurrency == curr
                        val currAccent = if (curr == OneCurrency.HTG) ColorBnb else ElectricBlueHighlight
                        One3dPillButton(
                            text = curr.code,
                            accentColor = currAccent,
                            selected = active,
                            onClick = { onSelectCurrency(curr) },
                            testTag = "dashboard_currency_${curr.code.lowercase()}"
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderDark)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardKpiTile(
                    label = "Dépôts approuvés",
                    value = fmt(totals.totalApprovedDeposits),
                    accent = CryptoGreen,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiTile(
                    label = "Retraits approuvés",
                    value = fmt(totals.totalApprovedWithdrawals),
                    accent = CryptoRed,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardKpiTile(
                    label = "Transferts entrants",
                    value = fmt(totals.totalIncomingTransfers),
                    accent = CryptoGreen,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiTile(
                    label = "Transferts sortants",
                    value = fmt(totals.totalOutgoingTransfers),
                    accent = ColorBnb,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardKpiTile(
                    label = "Transactions approuvées",
                    value = "${totals.approvedTransactionsCount}",
                    accent = NeonCyan,
                    modifier = Modifier.weight(0.9f)
                )
                DashboardKpiTile(
                    label = "Frais collectés",
                    value = fmt(totals.totalFeesCollected),
                    accent = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiTile(
                    label = "Volume total",
                    value = fmt(totals.totalVolume),
                    accent = accent,
                    modifier = Modifier.weight(1.1f)
                )
            }

            if (pendingExcludedCount > 0 || rejectedExcludedCount > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, BorderDark)
                ) {
                    Text(
                        text = "Exclus des totaux : $pendingExcludedCount en attente • $rejectedExcludedCount refusée(s)/échouée(s)",
                        color = Color(0xFFF59E0B),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, BorderDark),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 10.sp,
                maxLines = 1
            )
            Text(
                text = value,
                color = accent,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}
