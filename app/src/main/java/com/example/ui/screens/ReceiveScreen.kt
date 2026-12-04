package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.FinancialCalculator
import com.example.data.OneReceiveHelper
import com.example.data.QrBitmapExporter
import com.example.data.WalletBreakdownHelper
import com.example.model.AppScreen
import com.example.model.OneCurrency
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.One3dIconButton
import com.example.ui.components.OneActionVisualState
import com.example.ui.components.OneButtonVariant
import com.example.ui.components.OnePrimary3dButton
import com.example.ui.components.QrCodeCanvas
import com.example.ui.components.UserAvatarBadge
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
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
fun ReceiveScreen(
    viewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateTo(AppScreen.HOME)
    }

    val context = LocalContext.current
    val profile by oneViewModel.userProfile.collectAsState()
    val preferredCurrency by oneViewModel.preferredCurrency.collectAsState()
    val assets by viewModel.assets.collectAsState()

    val uid = profile.userId
    val effectiveOneId = remember(profile.oneId, uid) {
        profile.oneId.ifBlank { if (uid.isNotBlank()) FinancialCalculator.deriveOneId(uid) else "" }
    }
    val activeCryptoAssets = remember(assets) {
        WalletBreakdownHelper.filterActiveCryptoAssets(assets)
    }
    val derivedEvmAddress = remember(uid) {
        if (uid.isNotBlank()) FinancialCalculator.deriveEvmAddress(uid) else ""
    }

    var selectedCurrency by remember(preferredCurrency) { mutableStateOf(preferredCurrency) }
    var requestedAmountInput by remember { mutableStateOf("") }
    var showCryptoEvmMode by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

    val parsedAmount = requestedAmountInput.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
    val qrPayload = remember(effectiveOneId, selectedCurrency, parsedAmount, showCryptoEvmMode, derivedEvmAddress) {
        if (showCryptoEvmMode && derivedEvmAddress.isNotBlank()) {
            "ethereum:$derivedEvmAddress"
        } else {
            OneReceiveHelper.buildPayUri(
                oneId = effectiveOneId,
                currency = selectedCurrency,
                amount = parsedAmount
            )
        }
    }
    val valueToCopy = if (showCryptoEvmMode && derivedEvmAddress.isNotBlank()) derivedEvmAddress else effectiveOneId

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                One3dIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Retour",
                    onClick = { viewModel.navigateTo(AppScreen.HOME) },
                    testTag = "receive_back_button"
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "ONE RECEIVE",
                        color = ElectricBlueHighlight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "Recevoir de l'argent",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                }

                Box(modifier = Modifier.size(48.dp))
            }

        Spacer(modifier = Modifier.height(16.dp))

        // Owner Identity Header
        CryptoGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = NeonCyan.copy(alpha = 0.35f),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UserAvatarBadge(
                    photoUrl = profile.photoUrl,
                    displayName = profile.displayName.ifBlank { "Membre ONE" },
                    size = 46.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = profile.displayName.ifBlank { "Compte ONE WALLET" },
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Compte actif",
                            tint = CryptoGreen,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = if (effectiveOneId.isNotBlank()) "Identifiant ONE : $effectiveOneId" else "Chargement de votre identifiant ONE...",
                        color = NeonCyan,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Optional toggle between ONE WALLET transfer and active EVM crypto address (only if user has active crypto)
        if (activeCryptoAssets.isNotEmpty() && derivedEvmAddress.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (!showCryptoEvmMode) NeonCyan.copy(alpha = 0.16f) else SurfaceElevated,
                    border = BorderStroke(1.dp, if (!showCryptoEvmMode) NeonCyan else BorderDark),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showCryptoEvmMode = false
                            copied = false
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = "Compte ONE (P2P)",
                            color = if (!showCryptoEvmMode) NeonCyan else TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (showCryptoEvmMode) NeonCyan.copy(alpha = 0.16f) else SurfaceElevated,
                    border = BorderStroke(1.dp, if (showCryptoEvmMode) NeonCyan else BorderDark),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showCryptoEvmMode = true
                            copied = false
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = "Adresse EVM active",
                            color = if (showCryptoEvmMode) NeonCyan else TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (!showCryptoEvmMode) {
            Text(
                text = "Devise à recevoir",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = TextSecondary,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OneCurrency.entries.forEach { currency ->
                    val isSelected = selectedCurrency == currency
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                selectedCurrency = currency
                                copied = false
                            }
                            .border(
                                1.dp,
                                if (isSelected) NeonCyan else BorderDark,
                                RoundedCornerShape(14.dp)
                            )
                            .testTag("receive_currency_${currency.code.lowercase()}"),
                        color = if (isSelected) NeonCyan.copy(alpha = 0.15f) else SurfaceElevated
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = "${currency.symbol} ${currency.code}",
                                color = if (isSelected) NeonCyan else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = requestedAmountInput,
                onValueChange = { requestedAmountInput = it },
                label = { Text("Montant souhaité en ${selectedCurrency.code} (facultatif)") },
                placeholder = { Text("Ex : 50.00", color = TextMuted) },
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
                    .testTag("receive_amount_input")
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // QR Code Glass Container
        CryptoGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                QrCodeCanvas(
                    content = qrPayload.ifBlank { "ONE-WALLET" },
                    size = 204.dp,
                    centerSymbol = if (selectedCurrency == OneCurrency.USDT && !showCryptoEvmMode) "USDT" else "ONE",
                    modifier = Modifier.testTag("receive_qr_canvas")
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = if (showCryptoEvmMode) "Votre adresse réseau EVM" else "Votre identifiant ONE WALLET",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, BorderDark)
                ) {
                    Text(
                        text = valueToCopy.ifBlank { "Indisponible" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = NeonCyan,
                            fontSize = if (showCryptoEvmMode) 12.sp else 18.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            letterSpacing = if (showCryptoEvmMode) 0.sp else 1.sp
                        ),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }

                if (!showCryptoEvmMode && parsedAmount != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Demande QR : ${"%.2f".format(parsedAmount)} ${selectedCurrency.code}",
                        color = CryptoGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OnePrimary3dButton(
                        text = if (copied) "Copié !" else "Copier",
                        icon = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                        variant = OneButtonVariant.ELECTRIC_PRIMARY,
                        actionState = if (copied) OneActionVisualState.SUCCESS else OneActionVisualState.IDLE,
                        height = 50.dp,
                        cornerRadius = 16.dp,
                        enabled = valueToCopy.isNotBlank(),
                        onClick = {
                            if (valueToCopy.isNotBlank()) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("ONE WALLET", valueToCopy))
                                copied = true
                                Toast.makeText(
                                    context,
                                    if (showCryptoEvmMode) "Adresse copiée !" else "Identifiant ONE copié : $valueToCopy",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.weight(1.2f),
                        testTag = "copy_address_button"
                    )

                    OnePrimary3dButton(
                        text = "Partager",
                        icon = Icons.Default.Share,
                        variant = OneButtonVariant.GLASS_SECONDARY,
                        height = 50.dp,
                        cornerRadius = 16.dp,
                        enabled = valueToCopy.isNotBlank(),
                        onClick = {
                            val shareText = if (showCryptoEvmMode) {
                                "Adresse ONE WALLET EVM : $valueToCopy"
                            } else {
                                OneReceiveHelper.buildShareReceiveMessage(
                                    displayName = profile.displayName,
                                    oneId = effectiveOneId,
                                    currency = selectedCurrency,
                                    amount = parsedAmount
                                )
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Recevoir sur ONE WALLET ($effectiveOneId)")
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Partager mon identifiant ONE"))
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "share_receive_button"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OnePrimary3dButton(
                    text = "Enregistrer QR",
                    icon = Icons.Default.Download,
                    variant = OneButtonVariant.DEEP_RELIEF,
                    height = 48.dp,
                    cornerRadius = 16.dp,
                    enabled = valueToCopy.isNotBlank(),
                    onClick = {
                        val currencyLine = if (showCryptoEvmMode) {
                            "Réseau EVM compatible"
                        } else if (parsedAmount != null) {
                            "Montant demandé : ${"%.2f".format(parsedAmount)} ${selectedCurrency.code}"
                        } else {
                            "Devise : ${selectedCurrency.code}"
                        }
                        QrBitmapExporter.saveQrCardToGallery(
                            context = context,
                            content = qrPayload.ifBlank { "ONE-WALLET" },
                            ownerName = profile.displayName.ifBlank { "Membre ONE WALLET" },
                            identifierLabel = valueToCopy,
                            currencyLabel = currencyLine
                        ).onSuccess { savedPath ->
                            Toast.makeText(
                                context,
                                "QR enregistré dans $savedPath",
                                Toast.LENGTH_LONG
                            ).show()
                        }.onFailure { err ->
                            Toast.makeText(
                                context,
                                "Impossible d'enregistrer le QR : ${err.localizedMessage ?: "erreur"}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    testTag = "save_qr_button"
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Info Box
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderDark, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            color = SurfaceCard
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Information",
                    tint = NeonCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (showCryptoEvmMode) {
                        "Envoyez uniquement des actifs compatibles réseau EVM vers cette adresse."
                    } else {
                        "Partagez votre identifiant ONE ($effectiveOneId) ou ce QR Code pour recevoir instantanément des fonds en USD, HTG ou USDT depuis un autre compte ONE WALLET."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
