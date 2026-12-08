package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timeline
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FinancialCalculator
import com.example.data.LedgerHashUtils
import com.example.data.ReceiptUtils
import com.example.data.WithdrawalInputValidator
import com.example.model.AppScreen
import com.example.model.OneCurrency
import com.example.model.PaymentRail
import com.example.model.WithdrawalRecord
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.FrenchStatusBadge
import com.example.ui.components.NetworkLoadingBanner
import com.example.ui.components.One3dIconButton
import com.example.ui.components.One3dPillButton
import com.example.ui.components.OneButtonVariant
import com.example.ui.components.OnePrimary3dButton
import com.example.ui.components.PaymentRailBadge
import com.example.ui.components.PinVerifyModal
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.ElectricBlueHighlight
import com.example.viewmodel.OneFinanceViewModel
import com.example.viewmodel.WalletViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NightBlue = Color(0xFF0A1628)
private val NightBlueCard = Color(0xFF10223D)
private val NightBlueElevated = Color(0xFF163055)
private val NightBlueBorder = Color(0xFF23426F)
private val ProBlue = Color(0xFF6A3BF0)
private val CrispWhite = Color(0xFFFFFFFF)
private val MutedSlate = Color(0xFF94A3B8)

@Composable
fun WithdrawScreen(
    walletViewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentStep by remember { mutableIntStateOf(1) }

    val profile by oneViewModel.userProfile.collectAsState()
    val wallets by oneViewModel.fiatWallets.collectAsState()
    val withdrawals by oneViewModel.withdrawals.collectAsState()
    val isBusy by oneViewModel.isBusy.collectAsState()
    val loadingState by oneViewModel.networkLoadingState.collectAsState()
    val preferredCurrency by oneViewModel.preferredCurrency.collectAsState()

    BackHandler {
        when {
            currentStep > 1 -> currentStep -= 1
            else -> walletViewModel.navigateTo(AppScreen.HOME)
        }
    }

    val withdrawRails = remember { PaymentRail.ACTIVE_FIAT_RAILS }

    var selectedRail by remember { mutableStateOf(PaymentRail.NATCASH) }
    var selectedCurrency by remember(preferredCurrency) {
        mutableStateOf(
            if (preferredCurrency == OneCurrency.USD) OneCurrency.USD else OneCurrency.HTG
        )
    }
    var amountInput by remember { mutableStateOf("") }
    var destinationAccount by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var showPinModal by remember { mutableStateOf(false) }
    var selectedWithdrawalDetail by remember { mutableStateOf<WithdrawalRecord?>(null) }
    var pendingWithdrawalFingerprint by rememberSaveable { mutableStateOf("") }
    var pendingWithdrawalIdempotencyKey by rememberSaveable { mutableStateOf("") }

    val availableWallet = wallets.find { it.currency == selectedCurrency }
    val availableBalance = availableWallet?.availableBalance ?: 0.0
    val parsedAmount = amountInput.replace(',', '.').toDoubleOrNull() ?: 0.0
    val fee = FinancialCalculator.calculateWithdrawFee(parsedAmount, selectedRail)
    val netPayout = FinancialCalculator.roundTwo((parsedAmount - fee).coerceAtLeast(0.0))

    val cleanDestination = destinationAccount.trim()
    val isBalanceInsufficient = parsedAmount > availableBalance + 0.0001
    val isNatCashBelowMin = selectedRail == PaymentRail.NATCASH &&
        selectedCurrency == OneCurrency.HTG &&
        parsedAmount > 0.0 &&
        parsedAmount < WithdrawalInputValidator.NATCASH_MIN_HTG
    val isAmountAboveMax = parsedAmount > WithdrawalInputValidator.MAX_WITHDRAWAL_AMOUNT
    val isPhoneInvalid = cleanDestination.isNotEmpty() &&
        !WithdrawalInputValidator.isValidBeneficiaryPhone(cleanDestination)

    val isStep2Valid = WithdrawalInputValidator.validate(
        rail = selectedRail,
        currency = selectedCurrency,
        amount = parsedAmount,
        availableBalance = availableBalance,
        rawDestinationPhone = cleanDestination
    ).isSuccess

    val isWithdrawNetworkActive = loadingState.isSubmittingWithdrawal || isBusy

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NightBlue),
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    One3dIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Retour",
                        onClick = {
                            when {
                                currentStep > 1 -> currentStep -= 1
                                else -> walletViewModel.navigateTo(AppScreen.HOME)
                            }
                        },
                        testTag = "withdraw_back_button"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ONE WITHDRAW • MONCASH • NATCASH",
                            color = ElectricBlueHighlight,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp
                        )
                        Text("Retirer vos fonds", color = CrispWhite, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                }
            }

        // 3-Step Indicator Bar
        item {
            WithdrawWizardStepBar(
                currentStep = currentStep,
                onSelectStep = { target ->
                    if (target < currentStep || (target == 3 && isStep2Valid)) {
                        currentStep = target
                    }
                }
            )
        }

        item {
            AnimatedVisibility(
                visible = isWithdrawNetworkActive,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                NetworkLoadingBanner(
                    title = "Enregistrement du retrait sécurisé...",
                    subtitle = "Ne fermez pas cette page pendant la validation",
                    testTag = "withdraw_loading_banner"
                )
            }
        }

        item {
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "withdraw_3_steps"
            ) { step ->
                when (step) {
                    1 -> {
                        // ÉTAPE 1 : Choisir MonCash ou NatCash
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = NightBlueCard,
                                border = BorderStroke(1.dp, NightBlueBorder),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = "Sécurité retrait",
                                        tint = ProBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "Étape 1/3 • Choisissez le réseau de retrait",
                                            color = CrispWhite,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "Retirez vos fonds en HTG ou USD directement vers votre compte MonCash ou NatCash.",
                                            color = MutedSlate,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                withdrawRails.forEach { rail ->
                                    val isSelected = selectedRail == rail
                                    val subtitle = if (rail == PaymentRail.NATCASH) {
                                        "Frais ${rail.withdrawFeePercent}% • HTG / USD • Min. 20 HTG"
                                    } else {
                                        "Frais ${rail.withdrawFeePercent}% • HTG / USD"
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable(enabled = !isWithdrawNetworkActive) {
                                                selectedRail = rail
                                                if (selectedCurrency !in rail.supportedCurrencies) {
                                                    selectedCurrency = rail.supportedCurrencies.first()
                                                }
                                            }
                                            .border(
                                                width = if (isSelected) 1.8.dp else 1.dp,
                                                color = if (isSelected) ProBlue else NightBlueBorder,
                                                shape = RoundedCornerShape(18.dp)
                                            )
                                            .testTag("withdraw_rail_${rail.id.lowercase()}"),
                                        color = if (isSelected) NightBlueElevated else NightBlueCard
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                PaymentRailBadge(rail = rail, size = 44.dp)
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column {
                                                    Text(
                                                        text = rail.displayName,
                                                        color = CrispWhite,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 16.sp
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = subtitle,
                                                        color = if (isSelected) Color(0xFFC9B6FF) else MutedSlate,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) ProBlue else NightBlue)
                                                    .border(1.dp, if (isSelected) ProBlue else NightBlueBorder, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Sélectionné",
                                                        tint = CrispWhite,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            OnePrimary3dButton(
                                text = "Continuer avec ${selectedRail.displayName}",
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                variant = OneButtonVariant.ELECTRIC_PRIMARY,
                                enabled = !isWithdrawNetworkActive,
                                isLoading = isWithdrawNetworkActive,
                                onClick = { currentStep = 2 },
                                testTag = "withdraw_step1_next"
                            )
                        }
                    }

                    2 -> {
                        // ÉTAPE 2 : Saisir numéro, vérifier NatCash si applicable, montant et note
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = NightBlueCard,
                            border = BorderStroke(1.dp, NightBlueBorder),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Étape 2/3 • Informations & Montant (${selectedRail.displayName})",
                                    color = Color(0xFFC9B6FF),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Devise", color = MutedSlate, fontSize = 12.sp)
                                    Text(
                                        text = "Disponible : ${availableWallet?.formattedAvailable() ?: "0.00"}",
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    selectedRail.supportedCurrencies.forEach { curr ->
                                        val active = selectedCurrency == curr
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (active) ProBlue.copy(alpha = 0.25f) else NightBlueElevated,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable(enabled = !isWithdrawNetworkActive) {
                                                    selectedCurrency = curr
                                                }
                                                .border(1.dp, if (active) ProBlue else NightBlueBorder, RoundedCornerShape(12.dp))
                                                .testTag("withdraw_currency_${curr.code.lowercase()}")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    text = "${curr.code} (${curr.symbol})",
                                                    color = if (active) CrispWhite else MutedSlate,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = amountInput,
                                    onValueChange = { amountInput = it },
                                    enabled = !isWithdrawNetworkActive,
                                    label = { Text("Montant à retirer (${selectedCurrency.code})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    isError = isBalanceInsufficient || isNatCashBelowMin || isAmountAboveMax,
                                    supportingText = when {
                                        isNatCashBelowMin -> {
                                            { Text("Minimum 20 HTG requis pour NatCash.", color = CryptoRed) }
                                        }
                                        isAmountAboveMax -> {
                                            { Text("Montant maximum par retrait : 500 000.", color = CryptoRed) }
                                        }
                                        isBalanceInsufficient -> {
                                            { Text("Solde disponible insuffisant (${availableWallet?.formattedAvailable() ?: "0.00"}).", color = CryptoRed) }
                                        }
                                        parsedAmount > 0.0 -> {
                                            {
                                                Text(
                                                    "Frais ${selectedRail.withdrawFeePercent}% : ${"%.2f".format(fee)} ${selectedCurrency.code} • Net envoyé : ${"%.2f".format(netPayout)} ${selectedCurrency.code}",
                                                    color = Color(0xFFC9B6FF)
                                                )
                                            }
                                        }
                                        else -> null
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ProBlue,
                                        unfocusedBorderColor = NightBlueBorder,
                                        focusedTextColor = CrispWhite,
                                        unfocusedTextColor = CrispWhite,
                                        focusedLabelColor = Color(0xFFC9B6FF),
                                        unfocusedLabelColor = MutedSlate
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_amount_input")
                                )

                                if (availableBalance > 0.0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("25%" to 0.25, "50%" to 0.50, "Max" to 1.0).forEach { (label, pct) ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (pct == 1.0) ProBlue.copy(alpha = 0.22f) else NightBlueElevated,
                                                border = BorderStroke(1.dp, if (pct == 1.0) ProBlue else NightBlueBorder),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable(enabled = !isWithdrawNetworkActive) {
                                                        val computed = FinancialCalculator.roundTwo(availableBalance * pct)
                                                        amountInput = "%.2f".format(Locale.US, computed)
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = label,
                                                        color = if (pct == 1.0) CrispWhite else MutedSlate,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = destinationAccount,
                                    onValueChange = { destinationAccount = it },
                                    enabled = !isWithdrawNetworkActive,
                                    label = {
                                        Text(
                                            if (selectedRail == PaymentRail.MONCASH) {
                                                "Numéro MonCash bénéficiaire *"
                                            } else {
                                                "Numéro NatCash bénéficiaire *"
                                            }
                                        )
                                    },
                                    placeholder = { Text("Ex : +509 3736 5699", color = MutedSlate) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    isError = isPhoneInvalid,
                                    supportingText = if (isPhoneInvalid) {
                                        { Text("Veuillez saisir au moins 8 chiffres valides.", color = CryptoRed) }
                                    } else {
                                        { Text("Vérifiez bien le numéro ${selectedRail.displayName} du destinataire.", color = MutedSlate) }
                                    },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ProBlue,
                                        unfocusedBorderColor = NightBlueBorder,
                                        focusedTextColor = CrispWhite,
                                        unfocusedTextColor = CrispWhite,
                                        focusedLabelColor = Color(0xFFC9B6FF),
                                        unfocusedLabelColor = MutedSlate
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_destination_input")
                                )

                                OutlinedTextField(
                                    value = noteInput,
                                    onValueChange = { if (it.length <= 200) noteInput = it },
                                    enabled = !isWithdrawNetworkActive,
                                    label = { Text("Note facultative (max 200 car.)") },
                                    placeholder = { Text("Ex : Paiement fournisseur", color = MutedSlate) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ProBlue,
                                        unfocusedBorderColor = NightBlueBorder,
                                        focusedTextColor = CrispWhite,
                                        unfocusedTextColor = CrispWhite,
                                        focusedLabelColor = Color(0xFFC9B6FF),
                                        unfocusedLabelColor = MutedSlate
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_note_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OnePrimary3dButton(
                                        text = "Retour",
                                        variant = OneButtonVariant.DEEP_RELIEF,
                                        height = 50.dp,
                                        cornerRadius = 14.dp,
                                        enabled = !isWithdrawNetworkActive,
                                        onClick = { currentStep = 1 },
                                        modifier = Modifier.weight(1f),
                                        testTag = "withdraw_step2_back"
                                    )
                                    OnePrimary3dButton(
                                        text = "Récapitulatif",
                                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                                        variant = OneButtonVariant.ELECTRIC_PRIMARY,
                                        height = 50.dp,
                                        cornerRadius = 14.dp,
                                        enabled = isStep2Valid && !isWithdrawNetworkActive,
                                        isLoading = isWithdrawNetworkActive,
                                        onClick = { currentStep = 3 },
                                        modifier = Modifier.weight(1.4f),
                                        testTag = "withdraw_step2_next"
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        // ÉTAPE 3 : Récapitulatif & Validation par Code PIN
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = NightBlueCard,
                            border = BorderStroke(1.2.dp, ProBlue),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PaymentRailBadge(rail = selectedRail, size = 38.dp)
                                    Column {
                                        Text(
                                            text = "Étape 3/3 • Récapitulatif du retrait",
                                            color = Color(0xFFC9B6FF),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "Confirmez avec votre code PIN ONE WALLET",
                                            color = MutedSlate,
                                            fontSize = 12.sp
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = NightBlueElevated,
                                    border = BorderStroke(1.dp, NightBlueBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        DetailRow("Canal de retrait", selectedRail.displayName)
                                        DetailRow("Numéro bénéficiaire", cleanDestination)
                                        DetailRow("Devise", selectedCurrency.code)
                                        if (noteInput.isNotBlank()) {
                                            DetailRow("Note", noteInput.trim())
                                        }
                                        HorizontalDivider(color = NightBlueBorder, modifier = Modifier.padding(vertical = 4.dp))
                                        DetailRow("Montant débité & bloqué", "${"%.2f".format(parsedAmount)} ${selectedCurrency.code}")
                                        DetailRow("Frais (${selectedRail.withdrawFeePercent}%)", "${"%.2f".format(fee)} ${selectedCurrency.code}")
                                        DetailRow("Montant net envoyé", "${"%.2f".format(netPayout)} ${selectedCurrency.code}")
                                        DetailRow("Sécurité", "Confirmation par code PIN obligatoire")
                                    }
                                }

                                OnePrimary3dButton(
                                    text = "Modifier les informations",
                                    variant = OneButtonVariant.GLASS_SECONDARY,
                                    height = 50.dp,
                                    cornerRadius = 14.dp,
                                    enabled = !isWithdrawNetworkActive,
                                    onClick = { currentStep = 2 },
                                    testTag = "withdraw_step3_back"
                                )

                                OnePrimary3dButton(
                                    text = "Confirmer le retrait avec PIN",
                                    icon = Icons.Default.ArrowDownward,
                                    variant = OneButtonVariant.DEEP_RELIEF,
                                    isLoading = isWithdrawNetworkActive,
                                    loadingText = "Traitement en cours...",
                                    enabled = isStep2Valid && !isWithdrawNetworkActive,
                                    onClick = { showPinModal = true },
                                    testTag = "withdraw_submit_button"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Withdrawal History
        item {
            Text(
                text = "Historique de vos retraits",
                style = MaterialTheme.typography.titleMedium.copy(color = CrispWhite, fontWeight = FontWeight.Bold)
            )
        }

        if (withdrawals.isEmpty()) {
            item {
                Text("Aucun retrait effectué pour le moment.", color = MutedSlate, fontSize = 13.sp)
            }
        } else {
            items(withdrawals, key = { it.id }) { wdr ->
                val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
                val ownerName = profile.displayName.ifBlank { "Utilisateur ONE" }
                val oneId = profile.oneId.ifBlank { "ONE" }

                CryptoGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedWithdrawalDetail = wdr }
                        .testTag("withdraw_history_item_${wdr.id}"),
                    shape = RoundedCornerShape(16.dp),
                    borderColor = NightBlueBorder
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NightBlueCard)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                PaymentRailBadge(rail = wdr.method, size = 34.dp, rawMethod = wdr.rawMethod)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "${wdr.referenceCode} • ${wdr.displayMethodName}",
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        "Vers ${wdr.destinationAccount} • ${sdf.format(Date(wdr.createdAt))}",
                                        color = MutedSlate,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("-${"%.2f".format(wdr.amount)} ${wdr.currency.code}", color = CryptoRed, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                FrenchStatusBadge(status = wdr.status)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            One3dPillButton(
                                text = "Télécharger",
                                icon = Icons.Default.Download,
                                accentColor = ElectricBlueHighlight,
                                onClick = {
                                    val receipt = ReceiptUtils.formatWithdrawalReceipt(wdr, ownerName, oneId)
                                    val fileName = "Recu_${wdr.referenceCode.replace("[^A-Za-z0-9_-]".toRegex(), "_")}"
                                    ReceiptUtils.saveReceiptToDownloads(context, fileName, receipt)
                                        .onSuccess { Toast.makeText(context, "Reçu enregistré : $it", Toast.LENGTH_LONG).show() }
                                        .onFailure { Toast.makeText(context, "Erreur : ${it.localizedMessage}", Toast.LENGTH_SHORT).show() }
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "withdraw_download_${wdr.id}"
                            )
                            One3dPillButton(
                                text = "Partager",
                                icon = Icons.Default.Share,
                                accentColor = ElectricBlueHighlight,
                                onClick = {
                                    val receipt = ReceiptUtils.formatWithdrawalReceipt(wdr, ownerName, oneId)
                                    ReceiptUtils.shareReceipt(context, receipt, "Reçu retrait ${wdr.referenceCode}")
                                },
                                modifier = Modifier.weight(0.9f),
                                testTag = "withdraw_share_${wdr.id}"
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    if (showPinModal) {
        PinVerifyModal(
            title = "Valider le retrait",
            subtitle = "Retrait de ${"%.2f".format(parsedAmount)} ${selectedCurrency.code} vers $cleanDestination (${selectedRail.displayName}).",
            hasPinConfigured = profile.hasPinConfigured,
            onDismiss = { showPinModal = false },
            onOpenProfileForPin = { walletViewModel.navigateTo(AppScreen.PROFILE) },
            onConfirmPin = { pin ->
                val fingerprint = listOf(
                    selectedRail.id,
                    selectedCurrency.code,
                    FinancialCalculator.roundTwo(parsedAmount).toString(),
                    cleanDestination
                ).joinToString("|")
                if (pendingWithdrawalFingerprint != fingerprint || pendingWithdrawalIdempotencyKey.isBlank()) {
                    pendingWithdrawalFingerprint = fingerprint
                    pendingWithdrawalIdempotencyKey = LedgerHashUtils.newIdempotencyKey()
                }
                showPinModal = false
                oneViewModel.submitWithdrawal(
                    rail = selectedRail,
                    currency = selectedCurrency,
                    amount = parsedAmount,
                    destinationAccount = cleanDestination,
                    pin = pin,
                    idempotencyKey = pendingWithdrawalIdempotencyKey
                ) {
                    amountInput = ""
                    destinationAccount = ""
                    noteInput = ""
                    currentStep = 1
                    pendingWithdrawalFingerprint = ""
                    pendingWithdrawalIdempotencyKey = ""
                }
            }
        )
    }

    selectedWithdrawalDetail?.let { wdr ->
        val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
        val upperStatus = wdr.status.uppercase()
        val isRejectedOrFailed = upperStatus in setOf("REJECTED", "FAILED", "CANCELLED", "REFUSÉ", "ÉCHOUÉE", "ANNULÉE")
        val isCompleted = upperStatus in setOf("COMPLETED", "CONFIRMED", "APPROVED", "SENT", "APPROUVÉ", "CONFIRMÉE")
        val trackingSteps = listOf(
            Triple(
                "1. Demande enregistrée",
                "Solde réservé en sécurité",
                true
            ),
            Triple(
                "2. Vérification & traitement",
                if (isCompleted || isRejectedOrFailed) "Contrôle terminé" else "Contrôle en cours par la passerelle",
                isCompleted || isRejectedOrFailed || upperStatus in setOf("PENDING", "PROCESSING", "PENDING_VERIFICATION")
            ),
            Triple(
                if (isRejectedOrFailed) "3. Opération annulée / refusée" else "3. Fonds envoyés",
                if (isCompleted) "Virement exécuté vers ${wdr.destinationAccount}" else if (isRejectedOrFailed) "Solde débloqué sur votre portefeuille" else "En attente de confirmation finale",
                isCompleted || isRejectedOrFailed
            )
        )

        AlertDialog(
            onDismissRequest = { selectedWithdrawalDetail = null },
            containerColor = NightBlueCard,
            icon = {
                Icon(
                    imageVector = Icons.Default.Timeline,
                    contentDescription = null,
                    tint = ElectricBlueHighlight
                )
            },
            title = {
                Text(
                    text = "Suivi du retrait ${wdr.referenceCode}",
                    color = CrispWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NightBlueElevated,
                        border = BorderStroke(1.dp, NightBlueBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            trackingSteps.forEach { (title, subtitle, reached) ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    !reached -> NightBlue
                                                    isRejectedOrFailed && title.startsWith("3.") -> CryptoRed
                                                    else -> CryptoGreen
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = NightBlue,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                    Column {
                                        Text(title, color = CrispWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(subtitle, color = MutedSlate, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NightBlue,
                        border = BorderStroke(1.dp, NightBlueBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DetailRow("Statut", ReceiptUtils.translateStatus(wdr.status))
                            DetailRow("Moyen", wdr.displayMethodName)
                            DetailRow("Destinataire", wdr.destinationAccount)
                            DetailRow("Date", sdf.format(Date(wdr.createdAt)))
                            DetailRow("Montant débité", "${"%.2f".format(wdr.amount)} ${wdr.currency.code}")
                            DetailRow("Frais", "${"%.2f".format(wdr.feeAmount)} ${wdr.currency.code}")
                            DetailRow("Net reçu", "${"%.2f".format(wdr.netPayout)} ${wdr.currency.code}")
                            if (wdr.adminNote.isNotBlank()) {
                                DetailRow("Note", wdr.adminNote)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { selectedWithdrawalDetail = null },
                    colors = ButtonDefaults.buttonColors(containerColor = ProBlue),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Fermer", color = CrispWhite, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun WithdrawWizardStepBar(
    currentStep: Int,
    onSelectStep: (Int) -> Unit
) {
    val steps = listOf(
        1 to "Réseau",
        2 to "Montant",
        3 to "PIN"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        steps.forEach { (stepNum, label) ->
            val active = stepNum == currentStep
            val completed = stepNum < currentStep
            val borderColor = when {
                active -> ProBlue
                completed -> CryptoGreen.copy(alpha = 0.7f)
                else -> NightBlueBorder
            }
            val bgBrush = when {
                active -> Brush.horizontalGradient(listOf(ProBlue.copy(alpha = 0.25f), NightBlueElevated))
                completed -> Brush.horizontalGradient(listOf(CryptoGreen.copy(alpha = 0.16f), NightBlueCard))
                else -> Brush.horizontalGradient(listOf(NightBlueCard, NightBlueCard))
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bgBrush)
                    .clickable(enabled = completed) { onSelectStep(stepNum) }
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                    .testTag("withdraw_step_indicator_$stepNum")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    active -> ProBlue
                                    completed -> CryptoGreen
                                    else -> NightBlue
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (completed) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = NightBlue, modifier = Modifier.size(12.dp))
                        } else {
                            Text(
                                text = "$stepNum",
                                color = if (active) CrispWhite else MutedSlate,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        color = when {
                            active -> CrispWhite
                            completed -> CryptoGreen
                            else -> MutedSlate
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
