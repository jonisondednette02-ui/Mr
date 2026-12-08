package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ReceiptUtils
import com.example.data.TranzakPaymentSession
import com.example.model.AppScreen
import com.example.model.DepositRecord
import com.example.model.OneCurrency
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.FrenchStatusBadge
import com.example.ui.components.One3dIconButton
import com.example.ui.components.OneButtonVariant
import com.example.ui.components.OnePrimary3dButton
import com.example.ui.components.PaymentRailBadge
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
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
import java.util.Date
import java.util.Locale

private val TRANZAK_HTG_ONLY_METHODS = setOf("moncash", "natcash")
private val TRANZAK_FINAL_STATUSES = setOf("completed", "failed", "cancelled", "declined", "refunded")

@Composable
fun DepositScreen(
    walletViewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val preferredCurrency by oneViewModel.preferredCurrency.collectAsState()
    val activeTranzakSession by oneViewModel.activeTranzakSession.collectAsState()
    val tranzakSessions by oneViewModel.tranzakSessions.collectAsState()
    val deposits by oneViewModel.deposits.collectAsState()
    val isTranzakLoading by oneViewModel.isTranzakLoading.collectAsState()

    var selectedCurrency by remember(preferredCurrency) {
        mutableStateOf(
            if (preferredCurrency == OneCurrency.USD) OneCurrency.USD else OneCurrency.HTG
        )
    }
    var tranzakMethod by remember { mutableStateOf("moncash") }
    var tranzakAmountInput by remember { mutableStateOf("") }
    var pendingConfirmAmount by remember { mutableStateOf<Double?>(null) }
    var selectedDepositDetail by remember { mutableStateOf<DepositRecord?>(null) }

    LaunchedEffect(Unit) {
        oneViewModel.refreshTranzakSessions()
    }

    // Tranzak always charges MonCash/NatCash in HTG (USD would be converted).
    LaunchedEffect(tranzakMethod, selectedCurrency) {
        if (tranzakMethod in TRANZAK_HTG_ONLY_METHODS && selectedCurrency != OneCurrency.HTG) {
            selectedCurrency = OneCurrency.HTG
        }
    }

    // Tranzak sends the payer to the dashboard-configured return URL, not back
    // into the app, so re-check a pending session whenever the user returns.
    val latestTranzakSession by rememberUpdatedState(activeTranzakSession)
    LifecycleResumeEffect(Unit) {
        latestTranzakSession?.let { session ->
            if (!session.credited && session.status.lowercase() !in TRANZAK_FINAL_STATUSES) {
                oneViewModel.verifyTranzakDeposit(session.transactionId, forceProviderVerify = true)
            }
        }
        onPauseOrDispose { }
    }

    BackHandler {
        walletViewModel.navigateTo(AppScreen.HOME)
    }

    // The payment page opens inside the app (WebView), never in a browser;
    // WalletApp draws it above every screen.
    val openTranzakUrl: (String) -> Unit = { url ->
        if (url.startsWith("https://")) {
            oneViewModel.openTranzakPaymentPage(url)
        } else {
            Toast.makeText(
                context,
                "Impossible d'ouvrir la page de paiement.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val methodDisplayLabel = remember(tranzakMethod) {
        when (tranzakMethod) {
            "natcash" -> "NatCash"
            "card" -> "Carte Visa / Mastercard"
            else -> "MonCash"
        }
    }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        One3dIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Retour",
                            onClick = { walletViewModel.navigateTo(AppScreen.HOME) },
                            testTag = "deposit_back_button"
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "MONCASH • NATCASH • CARTE",
                                color = ElectricBlueHighlight,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                letterSpacing = 1.1.sp
                            )
                            Text(
                                text = "Dépôt instantané",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp
                            )
                        }
                    }

                    One3dIconButton(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Actualiser les dépôts",
                        tint = ElectricBlueHighlight,
                        enabled = !isTranzakLoading,
                        isLoading = isTranzakLoading,
                        onClick = { oneViewModel.refreshTranzakSessions() },
                        testTag = "tranzak_refresh_button"
                    )
                }
            }

        item {
            TranzakCheckoutSection(
                selectedMethod = tranzakMethod,
                onMethodSelected = { tranzakMethod = it },
                selectedCurrency = selectedCurrency,
                onCurrencySelected = { selectedCurrency = it },
                amountInput = tranzakAmountInput,
                onAmountChanged = { tranzakAmountInput = it },
                isLoading = isTranzakLoading,
                activeSession = activeTranzakSession,
                onStartPayment = { amt ->
                    pendingConfirmAmount = amt
                },
                onOpenPaymentUrl = openTranzakUrl,
                onVerifyServerStatus = { txId ->
                    oneViewModel.verifyTranzakDeposit(txId, forceProviderVerify = true)
                }
            )
        }

        item {
            Text(
                text = "Sessions de paiement récentes",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        if (tranzakSessions.isEmpty()) {
            item {
                CryptoGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = "Aucun paiement enregistré pour le moment.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(tranzakSessions, key = { it.transactionId }) { sess ->
                TranzakSessionCard(
                    session = sess,
                    isLoading = isTranzakLoading,
                    onVerify = { oneViewModel.verifyTranzakDeposit(sess.transactionId, forceProviderVerify = true) }
                )
            }
        }

        item {
            Text(
                text = "Historique des dépôts",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        if (deposits.isEmpty()) {
            item {
                CryptoGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = "Aucun dépôt archivé dans votre historique pour le moment.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(deposits, key = { it.id }) { dep ->
                val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
                CryptoGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedDepositDetail = dep },
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            PaymentRailBadge(rail = dep.method, size = 36.dp, rawMethod = dep.rawMethod)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${dep.referenceCode} • ${dep.displayMethodName}",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = sdf.format(Date(dep.createdAt)),
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "+${"%.2f".format(dep.netAmount.takeIf { it > 0 } ?: dep.amount)} ${dep.currency.code}",
                                color = CryptoGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            FrenchStatusBadge(status = dep.status)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    pendingConfirmAmount?.let { confirmAmt ->
        AlertDialog(
            onDismissRequest = { if (!isTranzakLoading) pendingConfirmAmount = null },
            containerColor = SurfaceDark,
            icon = {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = "Confirmer le dépôt",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Vérifiez les paramètres avant de lancer votre session de paiement sécurisée.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, BorderDark)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DetailRow("Méthode", methodDisplayLabel)
                            DetailRow("Devise", selectedCurrency.code)
                            DetailRow("Montant", "${"%.2f".format(confirmAmt)} ${selectedCurrency.code}")
                            HorizontalDivider(color = BorderDark, modifier = Modifier.padding(vertical = 2.dp))
                            DetailRow("Validation", "Confirmation serveur Tranzak")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmAmount = null
                        oneViewModel.initiateTranzakDeposit(
                            paymentMethod = tranzakMethod,
                            currency = selectedCurrency,
                            amount = confirmAmt,
                            onPaymentUrlReady = openTranzakUrl
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("deposit_confirm_modal_button")
                ) {
                    Text("Confirmer et payer", color = BackgroundDark, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmAmount = null }) {
                    Text("Annuler", color = TextSecondary)
                }
            }
        )
    }

    selectedDepositDetail?.let { dep ->
        val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
        AlertDialog(
            onDismissRequest = { selectedDepositDetail = null },
            containerColor = SurfaceDark,
            icon = {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = NeonCyan
                )
            },
            title = {
                Text(
                    text = "Détail du dépôt ${dep.referenceCode}",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, BorderDark)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DetailRow("Statut", ReceiptUtils.translateStatus(dep.status))
                            DetailRow("Méthode", dep.displayMethodName)
                            DetailRow("Date", sdf.format(Date(dep.createdAt)))
                            DetailRow("Montant brut", "${"%.2f".format(dep.amount)} ${dep.currency.code}")
                            DetailRow("Frais", "${"%.2f".format(dep.feeAmount)} ${dep.currency.code}")
                            DetailRow("Crédit net", "${"%.2f".format(dep.netAmount)} ${dep.currency.code}")
                            if (dep.transactionNumber.isNotBlank()) {
                                DetailRow("N° Transaction", dep.transactionNumber)
                            }
                            if (dep.adminNote.isNotBlank()) {
                                DetailRow("Note", dep.adminNote)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { selectedDepositDetail = null },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Fermer", color = BackgroundDark, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun TranzakCheckoutSection(
    selectedMethod: String,
    onMethodSelected: (String) -> Unit,
    selectedCurrency: OneCurrency,
    onCurrencySelected: (OneCurrency) -> Unit,
    amountInput: String,
    onAmountChanged: (String) -> Unit,
    isLoading: Boolean,
    activeSession: TranzakPaymentSession?,
    onStartPayment: (Double) -> Unit,
    onOpenPaymentUrl: (String) -> Unit,
    onVerifyServerStatus: (String) -> Unit
) {
    val parsedAmount = amountInput.replace(',', '.').toDoubleOrNull() ?: 0.0
    val isInvalidAmount = amountInput.isNotBlank() && (parsedAmount <= 0.0 || parsedAmount > 500_000.0)
    val methods = listOf(
        "moncash" to "MonCash",
        "natcash" to "NatCash",
        "card" to "Carte Visa / MC"
    )
    val htgOnly = selectedMethod in TRANZAK_HTG_ONLY_METHODS
    val currencies = if (htgOnly) listOf(OneCurrency.HTG) else listOf(OneCurrency.HTG, OneCurrency.USD)
    val quickAmounts = remember(selectedCurrency) {
        if (selectedCurrency == OneCurrency.HTG) {
            listOf("500", "1000", "2500", "5000")
        } else {
            listOf("10", "25", "50", "100")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CryptoGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = NeonCyan.copy(alpha = 0.45f),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Paiement sécurisé (Confirmation serveur)",
                        color = ElectricBlueHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Text(
                    text = "Votre solde est crédité automatiquement après confirmation sécurisée côté serveur.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )

                Text("Moyen de paiement", color = TextSecondary, fontSize = 12.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    methods.forEach { (id, label) ->
                        val active = selectedMethod == id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) NeonCyan.copy(alpha = 0.18f) else SurfaceElevated,
                            border = BorderStroke(1.dp, if (active) NeonCyan else BorderDark),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isLoading) { onMethodSelected(id) }
                                .testTag("tranzak_method_$id")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(6.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) NeonCyan else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Text("Devise", color = TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    currencies.forEach { curr ->
                        val active = selectedCurrency == curr
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) NeonCyan.copy(alpha = 0.2f) else SurfaceElevated,
                            border = BorderStroke(1.dp, if (active) NeonCyan else BorderDark),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isLoading) { onCurrencySelected(curr) }
                                .testTag("tranzak_currency_${curr.code.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "${curr.code} (${curr.symbol})",
                                    color = if (active) NeonCyan else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
                if (htgOnly) {
                    Text(
                        text = "MonCash et NatCash sont toujours facturés en gourdes (HTG).",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = onAmountChanged,
                    enabled = !isLoading,
                    label = { Text("Montant (${selectedCurrency.code})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = isInvalidAmount,
                    supportingText = if (isInvalidAmount) {
                        { Text("Entrez un montant entre 1 et 500 000 ${selectedCurrency.code}.", color = CryptoRed) }
                    } else {
                        null
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = BorderDark,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tranzak_amount_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickAmounts.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, BorderDark),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isLoading) { onAmountChanged(preset) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$preset ${selectedCurrency.symbol}",
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                val instructions = remember(selectedMethod, selectedCurrency) {
                    when (selectedMethod) {
                        "moncash" -> listOf(
                            "1. Vérifiez le montant en ${selectedCurrency.code} puis confirmez.",
                            "2. Sur la page sécurisée MonCash, entrez votre numéro Digicel et votre code PIN MonCash.",
                            "3. Revenez ici et appuyez sur « Vérifier le statut serveur » pour créditer votre solde."
                        )
                        "natcash" -> listOf(
                            "1. Vérifiez le montant en ${selectedCurrency.code} puis confirmez.",
                            "2. Validez le paiement sur la passerelle NatCash avec votre compte Natcom.",
                            "3. Revenez dans ONE WALLET pour actualiser le statut de votre dépôt."
                        )
                        else -> listOf(
                            "1. Saisissez le montant souhaité en ${selectedCurrency.code} (Visa / Mastercard).",
                            "2. Complétez l'authentification sécurisée 3D Secure sur le checkout.",
                            "3. Votre solde est crédité automatiquement dès confirmation serveur."
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, BorderDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Instructions de paiement",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        instructions.forEach { step ->
                            Text(
                                text = step,
                                color = TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                OnePrimary3dButton(
                    text = "Recharger maintenant",
                    icon = Icons.Default.AccountBalanceWallet,
                    variant = OneButtonVariant.ELECTRIC_PRIMARY,
                    onClick = { onStartPayment(parsedAmount) },
                    isLoading = isLoading,
                    loadingText = "Création de la session...",
                    enabled = !isLoading && parsedAmount > 0.0 && parsedAmount <= 500_000.0,
                    testTag = "tranzak_pay_button"
                )
            }
        }

        if (activeSession != null) {
            CryptoGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = BorderDark,
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Session ${activeSession.reference}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${"%.2f".format(activeSession.amount)} ${activeSession.currency} • ${activeSession.paymentMethod.uppercase()}",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        FrenchStatusBadge(status = activeSession.status.uppercase())
                    }

                    if (!activeSession.clientSecret.isNullOrBlank()) {
                        Text(
                            text = "Checkout carte prêt.",
                            color = ElectricBlueHighlight,
                            fontSize = 11.sp
                        )
                    }

                    if (!activeSession.paymentUrl.isNullOrBlank() &&
                        activeSession.status.equals("pending", ignoreCase = true)
                    ) {
                        OnePrimary3dButton(
                            text = "Ouvrir la page de paiement",
                            icon = Icons.Default.OpenInBrowser,
                            variant = OneButtonVariant.LUMINOUS_BLUE,
                            height = 50.dp,
                            cornerRadius = 14.dp,
                            isLoading = isLoading,
                            enabled = !isLoading,
                            onClick = { onOpenPaymentUrl(activeSession.paymentUrl) },
                            testTag = "tranzak_open_checkout_button"
                        )
                    }

                    OnePrimary3dButton(
                        text = "Vérifier le statut serveur",
                        icon = Icons.Default.VerifiedUser,
                        variant = OneButtonVariant.GLASS_SECONDARY,
                        height = 50.dp,
                        cornerRadius = 14.dp,
                        isLoading = isLoading,
                        loadingText = "Vérification serveur...",
                        enabled = !isLoading,
                        onClick = { onVerifyServerStatus(activeSession.transactionId) },
                        testTag = "tranzak_verify_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun TranzakSessionCard(
    session: TranzakPaymentSession,
    isLoading: Boolean,
    onVerify: () -> Unit
) {
    CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.reference.ifBlank { session.transactionId },
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "${"%.2f".format(session.amount)} ${session.currency} • ${session.paymentMethod.uppercase()}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                FrenchStatusBadge(status = session.status.uppercase())
            }
            if (session.status.equals("pending", ignoreCase = true)) {
                OnePrimary3dButton(
                    text = "Vérifier le statut",
                    icon = Icons.Default.VerifiedUser,
                    variant = OneButtonVariant.GLASS_SECONDARY,
                    height = 48.dp,
                    cornerRadius = 12.dp,
                    isLoading = isLoading,
                    enabled = !isLoading,
                    onClick = onVerify
                )
            }
        }
    }
}
