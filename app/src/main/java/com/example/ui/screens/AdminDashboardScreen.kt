package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppScreen
import com.example.model.KycSubmissionRecord
import com.example.model.ReferralConfig
import com.example.model.ReferralRecord
import com.example.model.WithdrawalRecord
import com.example.ui.components.FrenchStatusBadge
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OneFinanceViewModel
import com.example.viewmodel.WalletViewModel

@Composable
fun AdminDashboardScreen(
    viewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateTo(AppScreen.PROFILE)
    }

    val allUsers by viewModel.allUsersAdmin.collectAsState()
    val adminWithdrawals by oneViewModel.adminWithdrawals.collectAsState()
    val adminKycList by oneViewModel.adminKycList.collectAsState()
    val adminReferrals by oneViewModel.adminReferrals.collectAsState()
    val referralConfig by oneViewModel.referralConfig.collectAsState()
    val reconciliationSummary by oneViewModel.adminReconciliationSummary.collectAsState()
    val auditReport by oneViewModel.adminAuditReport.collectAsState()
    val isBusy by oneViewModel.isBusy.collectAsState()

    val tabs = listOf(
        "Retraits (${adminWithdrawals.count { it.status == "PENDING" }})",
        "KYC (${adminKycList.count { it.status == "PENDING" }})",
        "Parrainages (${adminReferrals.count { it.status == "REGISTERED" }})",
        "Utilisateurs (${allUsers.size})"
    )
    var selectedTab by remember { mutableStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0E17))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.navigateTo(AppScreen.PROFILE) },
                    modifier = Modifier.testTag("admin_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = TextPrimary)
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = Color(0xFFA78BFA), modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Console Admin ONE WALLET",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    )
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = SurfaceDark,
                contentColor = Color(0xFFA78BFA),
                edgePadding = 12.dp,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = Color(0xFFA78BFA)
                    )
                }
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                color = if (selectedTab == index) Color(0xFFA78BFA) else TextSecondary,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceCard,
                border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Audit & Réconciliation des soldes",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = reconciliationSummary ?: "Vérifier tous les dépôts confirmés vs grand livre (idempotent)",
                                color = if (reconciliationSummary != null) CryptoGreen else TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
                            Button(
                                onClick = { oneViewModel.runNonDestructiveFinancialAudit() },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_audit_button")
                            ) {
                                Text(
                                    text = "Auditer",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            Button(
                                onClick = { oneViewModel.adminRunBalanceReconciliation() },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_reconcile_button")
                            ) {
                                Text(
                                    text = "Réconcilier",
                                    color = BackgroundDark,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    auditReport?.let { report ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (report.hasDiscrepancies) CryptoRed.copy(alpha = 0.55f) else CryptoGreen.copy(alpha = 0.55f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Rapport Audit (${report.usersAudited} comptes • ${report.approvedTransactionsChecked} ops approuvées)",
                                    color = if (report.hasDiscrepancies) CryptoRed else CryptoGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "HTG attendu : ${"%.2f".format(report.htgExpectedNetTotal)} • réel : ${"%.2f".format(report.htgActualWalletTotal)}",
                                    color = TextPrimary,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "USD attendu : ${"%.2f".format(report.usdExpectedNetTotal)} • réel : ${"%.2f".format(report.usdActualWalletTotal)}",
                                    color = TextPrimary,
                                    fontSize = 11.sp
                                )
                                report.anomalies.take(5).forEach { anomaly ->
                                    Text(
                                        text = "• ${anomaly.description}",
                                        color = Color(0xFFF59E0B),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (selectedTab) {
                0 -> AdminWithdrawalsTab(
                    withdrawals = adminWithdrawals,
                    onResolve = { id, approve -> oneViewModel.adminResolveWithdrawal(id, approve) }
                )
                1 -> AdminKycTab(
                    kycList = adminKycList,
                    onResolve = { id, approve -> oneViewModel.adminResolveKyc(id, approve) }
                )
                2 -> AdminReferralsTab(
                    referrals = adminReferrals,
                    config = referralConfig,
                    onApprove = { id -> oneViewModel.adminValidateReferral(id) },
                    onReject = { id -> oneViewModel.adminRejectReferral(id) },
                    onSaveConfig = { cfg -> oneViewModel.adminUpdateReferralConfig(cfg) }
                )
                3 -> UsersTabContent(users = allUsers)
            }
        }
    }
}

@Composable
private fun AdminWithdrawalsTab(
    withdrawals: List<WithdrawalRecord>,
    onResolve: (String, Boolean) -> Unit
) {
    if (withdrawals.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Aucun retrait en file.", color = TextSecondary)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(withdrawals) { wdr ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${wdr.referenceCode} • ${wdr.userName}", color = TextPrimary, fontWeight = FontWeight.Bold)
                            FrenchStatusBadge(status = wdr.status)
                        }
                        Text("${wdr.displayMethodName} • Net : ${"%.2f".format(wdr.netPayout)} ${wdr.currency.code}", color = ColorBnb, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Destination : ${wdr.destinationAccount}", color = TextSecondary, fontSize = 12.sp)
                        if (wdr.status == "PENDING") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onResolve(wdr.id, true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CryptoGreen),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("Marquer envoyé", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF04140B))
                                }
                                Button(
                                    onClick = { onResolve(wdr.id, false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CryptoRed),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("Refuser & Rembourser", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKycTab(
    kycList: List<KycSubmissionRecord>,
    onResolve: (String, Boolean) -> Unit
) {
    if (kycList.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Aucun dossier KYC en attente.", color = TextSecondary)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(kycList) { kyc ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(kyc.fullName, color = TextPrimary, fontWeight = FontWeight.Bold)
                            FrenchStatusBadge(status = kyc.status)
                        }
                        Text("${kyc.documentType} • N° ${kyc.documentNumber} (${kyc.country})", color = TextSecondary, fontSize = 12.sp)
                        if (kyc.status == "PENDING") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onResolve(kyc.id, true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CryptoGreen),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("Valider KYC", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF04140B))
                                }
                                Button(
                                    onClick = { onResolve(kyc.id, false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CryptoRed),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsersTabContent(
    users: List<Map<String, Any>>
) {
    if (users.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Aucun utilisateur.", color = TextSecondary)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(users) { usr ->
                val name = usr["displayName"] as? String ?: "Utilisateur"
                val email = usr["email"] as? String ?: "Aucun email"
                val role = usr["role"] as? String ?: "user"
                val oneId = usr["oneId"] as? String ?: "—"

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(name, color = TextPrimary, fontWeight = FontWeight.Bold)
                                if (role == "admin") {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFF7C3AED).copy(alpha = 0.3f)) {
                                        Text("ADMIN", color = Color(0xFFA78BFA), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            Text(email, color = TextSecondary, fontSize = 12.sp)
                        }
                        Text(oneId, color = ColorBnb, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminReferralsTab(
    referrals: List<ReferralRecord>,
    config: ReferralConfig,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    onSaveConfig: (ReferralConfig) -> Unit
) {
    var ptsPerRef by remember(config.pointsPerReferral) { mutableStateOf(config.pointsPerReferral.toString()) }
    var welcomePts by remember(config.refereeWelcomePoints) { mutableStateOf(config.refereeWelcomePoints.toString()) }
    var ptsPerUsd by remember(config.pointsPerUsd) { mutableStateOf(config.pointsPerUsd.toString()) }
    var minPts by remember(config.minConvertPoints) { mutableStateOf(config.minConvertPoints.toString()) }
    var enabled by remember(config.isEnabled) { mutableStateOf(config.isEnabled) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceCard,
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Configuration Taux Parrainage & Cashback",
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ptsPerRef,
                            onValueChange = { ptsPerRef = it.filter(Char::isDigit) },
                            label = { Text("Pts / parrainage") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = BorderDark,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = welcomePts,
                            onValueChange = { welcomePts = it.filter(Char::isDigit) },
                            label = { Text("Pts bienvenue") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = BorderDark,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ptsPerUsd,
                            onValueChange = { ptsPerUsd = it.filter(Char::isDigit) },
                            label = { Text("Pts pour 1 USD") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = BorderDark,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minPts,
                            onValueChange = { minPts = it.filter(Char::isDigit) },
                            label = { Text("Min. conversion") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = BorderDark,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Conversions actives", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = BackgroundDark,
                                checkedTrackColor = NeonCyan,
                                uncheckedTrackColor = SurfaceElevated
                            )
                        )
                    }
                    Button(
                        onClick = {
                            onSaveConfig(
                                ReferralConfig(
                                    pointsPerReferral = (ptsPerRef.toIntOrNull() ?: 500).coerceAtLeast(10),
                                    refereeWelcomePoints = (welcomePts.toIntOrNull() ?: 100).coerceAtLeast(0),
                                    pointsPerUsd = (ptsPerUsd.toIntOrNull() ?: 100).coerceAtLeast(10),
                                    minConvertPoints = (minPts.toIntOrNull() ?: 100).coerceAtLeast(10),
                                    maxConvertPoints = config.maxConvertPoints,
                                    isEnabled = enabled
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text("Enregistrer les taux", color = BackgroundDark, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        if (referrals.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("Aucun parrainage enregistré.", color = TextSecondary)
                }
            }
        } else {
            items(referrals, key = { it.id }) { ref ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${ref.referrerName} (${ref.referrerCode}) → ${ref.referredUserName}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            FrenchStatusBadge(status = ref.status)
                        }
                        Text(
                            text = "Filleul : ${ref.referredUserOneId.ifBlank { ref.referredUserId.take(10) }} • Points : ${ref.pointsAmount} pts",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        if (ref.status == "REGISTERED") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onApprove(ref.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CryptoGreen),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("Valider & Attribuer", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF04140B))
                                }
                                Button(
                                    onClick = { onReject(ref.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CryptoRed),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
