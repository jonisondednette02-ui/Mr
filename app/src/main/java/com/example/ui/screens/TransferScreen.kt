package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FinancialCalculator
import com.example.data.FxRatesState
import com.example.data.LedgerHashUtils
import com.example.data.TransferValidator
import com.example.model.AppScreen
import com.example.model.OneCurrency
import com.example.model.TransferRecord
import com.example.model.UserDirectoryEntry
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.FrenchStatusBadge
import com.example.ui.components.NetworkLoadingBanner
import com.example.ui.components.One3dIconButton
import com.example.ui.components.One3dPillButton
import com.example.ui.components.OneButtonVariant
import com.example.ui.components.OnePrimary3dButton
import com.example.ui.components.TransferReceiptDialog
import com.example.ui.components.TransferSummaryConfirmationDialog
import com.example.ui.components.UserAvatarBadge
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.ElectricBlueHighlight
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OneFinanceViewModel
import com.example.viewmodel.WalletViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransferScreen(
    walletViewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        walletViewModel.navigateTo(AppScreen.HOME)
    }

    val profile by oneViewModel.userProfile.collectAsState()
    val wallets by oneViewModel.fiatWallets.collectAsState()
    val matches by oneViewModel.recipientMatches.collectAsState()
    val recentBeneficiaries by oneViewModel.recentBeneficiaries.collectAsState()
    val transfers by oneViewModel.transfers.collectAsState()
    val lastCompletedTransfer by oneViewModel.lastCompletedTransfer.collectAsState()
    val isBusy by oneViewModel.isBusy.collectAsState()
    val loadingState by oneViewModel.networkLoadingState.collectAsState()
    val fxRatesState by oneViewModel.fxRatesState.collectAsState()
    val preferredCurrency by oneViewModel.preferredCurrency.collectAsState()
    val preselectedRecipient by oneViewModel.preselectedTransferRecipient.collectAsState()

    val isTransferBusy = loadingState.isExecutingTransfer || isBusy
    val isTransferNetworkActive = loadingState.isAnyTransferRequestActive || isBusy
    val transferLoadingTitle = when {
        loadingState.isExecutingTransfer -> "Exécution du transfert atomique..."
        loadingState.isSearchingRecipients -> "Vérification & annuaire ONE..."
        else -> "Opération réseau en cours..."
    }

    var query by remember { mutableStateOf("") }
    var selectedRecipient by remember { mutableStateOf<UserDirectoryEntry?>(null) }
    var selectedCurrency by remember(preferredCurrency) { mutableStateOf(preferredCurrency) }
    var amountInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var historyFilter by remember { mutableStateOf("Tous") }
    var showSummaryModal by remember { mutableStateOf(false) }
    var activeIdempotencyKey by rememberSaveable { mutableStateOf("") }
    var activeIdempotencyFingerprint by rememberSaveable { mutableStateOf("") }
    var receiptToView by remember { mutableStateOf<TransferRecord?>(null) }
    var localPreFlightError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preselectedRecipient) {
        preselectedRecipient?.let { target ->
            selectedRecipient = target
            activeIdempotencyKey = ""
            activeIdempotencyFingerprint = ""
            localPreFlightError = null
            oneViewModel.consumePreselectedTransferRecipient()
        }
    }

    LaunchedEffect(lastCompletedTransfer) {
        lastCompletedTransfer?.let { completed ->
            receiptToView = completed
            oneViewModel.clearLastCompletedTransfer()
        }
    }

    val availableBalance = wallets.find { it.currency == selectedCurrency }?.availableBalance ?: 0.0
    val parsedAmount = amountInput.replace(",", ".").toDoubleOrNull() ?: 0.0
    val fee = FinancialCalculator.calculateTransferFee(parsedAmount)
    val totalDebited = FinancialCalculator.roundTwo(parsedAmount + fee)
    fun idempotencyKeyForCurrentTransfer(): String {
        val recipient = selectedRecipient ?: return ""
        val fingerprint = listOf(
            recipient.userId,
            selectedCurrency.code,
            FinancialCalculator.roundTwo(parsedAmount).toString(),
            noteInput.trim()
        ).joinToString("|")
        if (activeIdempotencyFingerprint != fingerprint || activeIdempotencyKey.isBlank()) {
            activeIdempotencyFingerprint = fingerprint
            activeIdempotencyKey = LedgerHashUtils.newIdempotencyKey()
        }
        return activeIdempotencyKey
    }
    val maxSendable = remember(availableBalance) {
        TransferValidator.maxSendableAmount(availableBalance)
    }
    val fxAvailable = fxRatesState as? FxRatesState.Available
    val approxUsd = remember(parsedAmount, selectedCurrency, fxAvailable) {
        FinancialCalculator.convertToUsdApprox(
            amount = parsedAmount,
            currency = selectedCurrency,
            usdToHtgRate = fxAvailable?.usdToHtg,
            usdtToUsdRate = fxAvailable?.usdtToUsd
        )
    }
    val preFlightValidation = remember(selectedRecipient, parsedAmount, availableBalance, noteInput, profile.singleTxLimitUsd, approxUsd) {
        val rec = selectedRecipient
        if (rec == null || parsedAmount <= 0.0) null
        else TransferValidator.validatePreFlight(
            senderUid = profile.userId,
            recipient = rec,
            amount = parsedAmount,
            availableBalance = availableBalance,
            note = noteInput,
            singleLimitUsd = profile.singleTxLimitUsd,
            approxUsd = approxUsd
        )
    }

    val filteredTransfers = remember(transfers, historyFilter, profile.userId) {
        when (historyFilter) {
            "Envoyés" -> transfers.filter { it.senderId == profile.userId }
            "Reçus" -> transfers.filter { it.recipientId == profile.userId }
            else -> transfers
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
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    One3dIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Retour",
                        onClick = { walletViewModel.navigateTo(AppScreen.HOME) },
                        testTag = "transfer_back_button"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "TRANSFERT ONE WALLET",
                            color = ElectricBlueHighlight,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "Envoyer & recevoir entre membres ONE",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }
            }

        item {
            AnimatedVisibility(
                visible = isTransferNetworkActive,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                NetworkLoadingBanner(
                    title = transferLoadingTitle,
                    subtitle = "Vérification serveur et transaction atomique ONE",
                    testTag = "transfer_loading_banner"
                )
            }
        }

        // Recent Beneficiaries (strictly derived from real transfers)
        if (recentBeneficiaries.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Bénéficiaires récents",
                        color = TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 8.dp),
                        modifier = Modifier.testTag("transfer_recent_beneficiaries")
                    ) {
                        items(recentBeneficiaries, key = { it.userId }) { beneficiary ->
                            val isSelected = selectedRecipient?.userId == beneficiary.userId
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) NeonCyan.copy(alpha = 0.16f) else SurfaceCard,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSelected) NeonCyan else BorderDark
                                ),
                                modifier = Modifier
                                    .width(112.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = !isTransferBusy) {
                                        selectedRecipient = beneficiary
                                        localPreFlightError = null
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    UserAvatarBadge(
                                        photoUrl = beneficiary.photoUrl,
                                        displayName = beneficiary.displayName,
                                        size = 42.dp
                                    )
                                    Text(
                                        text = beneficiary.displayName,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = beneficiary.oneId,
                                        color = NeonCyan,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recipient search & transfer form
        item {
            CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "1. Destinataire ONE WALLET",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )

                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            localPreFlightError = null
                            oneViewModel.searchRecipients(it)
                        },
                        enabled = !isTransferBusy,
                        label = { Text("Téléphone, Email ou Identifiant ONE") },
                        placeholder = { Text("ex: +509..., email@..., ONE-A1B2C3D4") },
                        leadingIcon = { Icon(Icons.Default.PersonSearch, contentDescription = null, tint = NeonCyan) },
                        trailingIcon = if (loadingState.isSearchingRecipients) {
                            {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .testTag("transfer_search_loading"),
                                    color = NeonCyan,
                                    strokeWidth = 2.dp
                                )
                            }
                        } else null,
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = BorderDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_recipient_search")
                    )

                    AnimatedVisibility(visible = loadingState.isSearchingRecipients && selectedRecipient == null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = NeonCyan, strokeWidth = 2.dp)
                            Text("Vérification dans l'annuaire ONE...", color = TextSecondary, fontSize = 12.sp)
                        }
                    }

                    selectedRecipient?.let { rec ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CryptoGreen.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, CryptoGreen.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    UserAvatarBadge(
                                        photoUrl = rec.photoUrl,
                                        displayName = rec.displayName,
                                        size = 44.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(rec.displayName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Icon(Icons.Default.Verified, contentDescription = "Compte actif", tint = CryptoGreen, modifier = Modifier.size(14.dp))
                                        }
                                        Text(rec.oneId, color = NeonCyan, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                        val contactInfo = listOf(rec.phoneNumber, rec.emailLower).filter { it.isNotBlank() }.joinToString(" • ")
                                        if (contactInfo.isNotBlank()) {
                                            Text(contactInfo, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                                Text(
                                    text = "Changer",
                                    color = NeonCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedRecipient = null }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (selectedRecipient == null && matches.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            matches.forEach { m ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SurfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            selectedRecipient = m
                                            localPreFlightError = null
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        UserAvatarBadge(
                                            photoUrl = m.photoUrl,
                                            displayName = m.displayName,
                                            size = 38.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(m.displayName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(
                                                text = m.phoneNumber.ifBlank { m.emailLower },
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(m.oneId, color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CryptoGreen, modifier = Modifier.size(11.dp))
                                                Text("Actif", color = CryptoGreen, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (selectedRecipient == null && query.trim().length >= 3 && !loadingState.isSearchingRecipients) {
                        Text(
                            text = "Aucun compte ONE actif trouvé pour \"$query\".",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }

                    HorizontalDivider(color = BorderDark)

                    // Currency & Available Balance
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("2. Devise & Montant", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            if (fxRatesState is FxRatesState.Loading) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.testTag("transfer_fx_loading")
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), color = NeonCyan, strokeWidth = 1.8.dp)
                                    Text("FX...", color = TextMuted, fontSize = 10.sp)
                                }
                            }
                        }
                        Text(
                            text = "Solde : ${"%.2f".format(availableBalance)} ${selectedCurrency.code}",
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(OneCurrency.USDT, OneCurrency.USD, OneCurrency.HTG).forEach { curr ->
                            val active = selectedCurrency == curr
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) NeonCyan.copy(alpha = 0.2f) else SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isTransferBusy) { selectedCurrency = curr }
                                    .border(1.dp, if (active) NeonCyan else BorderDark, RoundedCornerShape(12.dp))
                            ) {
                                Text(
                                    text = if (curr == OneCurrency.USDT) "USDT" else curr.code,
                                    color = if (active) NeonCyan else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = {
                            amountInput = it
                            localPreFlightError = null
                        },
                        enabled = !isTransferBusy,
                        label = { Text("Montant à envoyer (${selectedCurrency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = BorderDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_amount_input")
                    )

                    // Quick amount chips + Max button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val quickAmounts = when (selectedCurrency) {
                            OneCurrency.HTG -> listOf("250", "1000", "2500")
                            else -> listOf("10", "50", "100")
                        }
                        quickAmounts.forEach { preset ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isTransferBusy) { amountInput = preset }
                                    .border(1.dp, BorderDark, RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = "$preset ${selectedCurrency.code}",
                                    color = TextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (maxSendable > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = NeonCyan.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isTransferBusy) { amountInput = "%.2f".format(Locale.US, maxSendable) }
                                    .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = "Max",
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = {
                            if (it.length <= TransferValidator.MAX_TRANSFER_NOTE_LENGTH) {
                                noteInput = it
                            }
                        },
                        enabled = !isTransferBusy,
                        label = { Text("Motif facultatif (${noteInput.length}/${TransferValidator.MAX_TRANSFER_NOTE_LENGTH})") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = BorderDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Transparent fee & total summary
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceElevated,
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DetailRow("Montant envoyé", "${"%.2f".format(parsedAmount)} ${selectedCurrency.code}")
                            DetailRow("Frais de transfert (0.5%)", "${"%.2f".format(fee)} ${selectedCurrency.code}")
                            DetailRow("Total à débiter", "${"%.2f".format(totalDebited)} ${selectedCurrency.code}")
                            DetailRow(
                                "Solde disponible après",
                                "${"%.2f".format((availableBalance - totalDebited).coerceAtLeast(0.0))} ${selectedCurrency.code}"
                            )
                        }
                    }

                    val displayError = localPreFlightError ?: preFlightValidation?.exceptionOrNull()?.localizedMessage
                    if (!displayError.isNullOrBlank()) {
                        Text(
                            text = displayError,
                            color = CryptoRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    OnePrimary3dButton(
                        text = "Continuer",
                        icon = Icons.AutoMirrored.Filled.Send,
                        variant = OneButtonVariant.LUMINOUS_BLUE,
                        onClick = {
                            val rec = selectedRecipient ?: return@OnePrimary3dButton
                            val check = TransferValidator.validatePreFlight(
                                senderUid = profile.userId,
                                recipient = rec,
                                amount = parsedAmount,
                                availableBalance = availableBalance,
                                note = noteInput,
                                singleLimitUsd = profile.singleTxLimitUsd,
                                approxUsd = approxUsd
                            )
                            check.onFailure { err ->
                                localPreFlightError = err.localizedMessage
                                return@OnePrimary3dButton
                            }
                            localPreFlightError = null
                            oneViewModel.verifyRecipientForTransfer(
                                recipientUid = rec.userId,
                                onVerified = { verifiedEntry ->
                                    selectedRecipient = verifiedEntry
                                    activeIdempotencyKey = ""
                                    activeIdempotencyFingerprint = ""
                                    showSummaryModal = true
                                },
                                onError = { err ->
                                    localPreFlightError = err
                                }
                            )
                        },
                        isLoading = isTransferBusy,
                        loadingText = "Traitement en cours...",
                        enabled = selectedRecipient != null && parsedAmount > 0.0 && !isTransferBusy,
                        testTag = "transfer_submit_button"
                    )
                }
            }
        }

        // Transfer History + Direction Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Historique des transferts ONE",
                    style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Tous", "Envoyés", "Reçus").forEach { filter ->
                        val selected = historyFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { historyFilter = filter },
                            label = {
                                Text(
                                    text = filter,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                selectedLabelColor = NeonCyan,
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = if (selected) NeonCyan else BorderDark
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        }

        if (filteredTransfers.isEmpty()) {
            item {
                CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("Aucun transfert dans cette catégorie.", color = TextMuted, fontSize = 13.sp)
                    }
                }
            }
        } else {
            items(filteredTransfers, key = { it.id }) { tr ->
                val isIncoming = tr.recipientId == profile.userId
                val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
                val counterpartName = if (isIncoming) tr.senderName else tr.recipientName
                val counterpartOneId = if (isIncoming) tr.senderOneId else tr.recipientOneId
                val counterpartPhoto = if (isIncoming) tr.senderPhotoUrl else tr.recipientPhotoUrl

                CryptoGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { receiptToView = tr },
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box {
                                UserAvatarBadge(
                                    photoUrl = counterpartPhoto,
                                    displayName = counterpartName,
                                    size = 42.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(if (isIncoming) CryptoGreen else ElectricCyan),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isIncoming) Icons.AutoMirrored.Filled.CallReceived else Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = BackgroundDark,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isIncoming) "Reçu de $counterpartName" else "Envoyé à $counterpartName",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${counterpartOneId.ifBlank { "ONE" }} • ${sdf.format(Date(tr.createdAt))}",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "Réf : ${tr.referenceCode} • Frais : ${"%.2f".format(tr.feeAmount)} ${tr.currency.code}",
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }

                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = (if (isIncoming) "+" else "-") + "${"%.2f".format(tr.amount)} ${tr.currency.code}",
                                    color = if (isIncoming) CryptoGreen else CryptoRed,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                FrenchStatusBadge(status = tr.status)
                            }
                        }

                        if (tr.note.isNotBlank()) {
                            Text(
                                text = "Motif : ${tr.note}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }

                        One3dPillButton(
                            text = "Reçu numérique (Partager / Télécharger)",
                            icon = Icons.Default.ReceiptLong,
                            accentColor = ElectricBlueHighlight,
                            onClick = { receiptToView = tr },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "transfer_receipt_${tr.id}"
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    if (showSummaryModal && selectedRecipient != null) {
        TransferSummaryConfirmationDialog(
            recipient = selectedRecipient!!,
            currency = selectedCurrency,
            amount = parsedAmount,
            fee = fee,
            totalDebited = totalDebited,
            note = noteInput,
            hasPinConfigured = profile.hasPinConfigured,
            biometricEnabled = profile.biometricEnabled,
            pinLockedUntil = profile.pinLockedUntil,
            isSubmitting = isTransferBusy,
            allowBiometric = false,
            onDismiss = { showSummaryModal = false },
            onOpenProfileForPin = { walletViewModel.navigateTo(AppScreen.PROFILE) },
            onConfirmWithPin = { pin ->
                val target = selectedRecipient!!
                val idem = idempotencyKeyForCurrentTransfer()
                showSummaryModal = false
                oneViewModel.executeTransfer(
                    recipient = target,
                    currency = selectedCurrency,
                    amount = parsedAmount,
                    note = noteInput,
                    pin = pin,
                    biometricVerified = false,
                    idempotencyKey = idem
                ) {
                    amountInput = ""
                    noteInput = ""
                    selectedRecipient = null
                    query = ""
                    activeIdempotencyKey = ""
                    activeIdempotencyFingerprint = ""
                }
            },
            onConfirmWithBiometric = {}
        )
    }

    receiptToView?.let { tr ->
        TransferReceiptDialog(
            transfer = tr,
            currentUserId = profile.userId,
            onDismiss = { receiptToView = null }
        )
    }
}
