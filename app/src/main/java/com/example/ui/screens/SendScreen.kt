package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppScreen
import com.example.ui.components.AssetIconBadge
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.CryptoGradientButton
import com.example.ui.components.One3dIconButton
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.GradientPurpleEnd
import com.example.ui.theme.GradientPurpleStart
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.WalletViewModel

@Composable
fun SendScreen(
    viewModel: WalletViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateTo(AppScreen.HOME)
    }

    val sendState by viewModel.sendState.collectAsState()
    val assets by viewModel.assets.collectAsState()
    val selectedAsset = assets.find { it.symbol.equals(sendState.selectedAssetSymbol, ignoreCase = true) }
        ?: assets.firstOrNull()

    val currentPrice = selectedAsset?.currentPriceUsd ?: 0.0
    val amountNum = sendState.amountInput.toDoubleOrNull() ?: 0.0
    val amountUsdEquivalent = amountNum * currentPrice

    var showAssetMenu by remember { mutableStateOf(false) }
    var showContactPicker by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var customRecipientInput by remember { mutableStateOf("") }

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
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Top Navigation Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                One3dIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Retour",
                    onClick = { viewModel.navigateTo(AppScreen.HOME) },
                    testTag = "send_back_button"
                )

            Text(
                text = "Send Crypto",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )

            // Asset selector pill
            Box {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showAssetMenu = true }
                        .border(1.dp, BorderDark, RoundedCornerShape(12.dp)),
                    color = SurfaceElevated
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssetIconBadge(symbol = sendState.selectedAssetSymbol, size = 18.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = sendState.selectedAssetSymbol,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select Asset",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showAssetMenu,
                    onDismissRequest = { showAssetMenu = false },
                    modifier = Modifier.background(SurfaceElevated)
                ) {
                    assets.forEach { a ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AssetIconBadge(symbol = a.symbol, size = 20.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${a.symbol} (${a.name})",
                                        color = if (a.symbol == sendState.selectedAssetSymbol) NeonCyan else TextPrimary
                                    )
                                }
                            },
                            onClick = {
                                viewModel.updateSendAsset(a.symbol)
                                showAssetMenu = false
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // 1. Recipient Profile Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { showContactPicker = true }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .border(
                        2.dp,
                        Brush.linearGradient(listOf(NeonIndigo, NeonCyan)),
                        CircleShape
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.avatar_user),
                    contentDescription = "Recipient Avatar",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (sendState.recipient.isNotBlank()) sendState.recipient else "Entrer un destinataire",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 18.sp
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (sendState.recipientAddressShort.isNotBlank()) sendState.recipientAddressShort else "Adresse blockchain ou nom .eth",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                )
            }

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, BorderDark, RoundedCornerShape(10.dp)),
                color = SurfaceElevated
            ) {
                Text(
                    text = "Switch",
                    color = NeonCyan,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 2. Amount Big Glass Card
        CryptoGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("send_amount_card"),
            borderColor = BorderGlow.copy(alpha = 0.4f),
            shape = RoundedCornerShape(26.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp, horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    BasicTextField(
                        value = sendState.amountInput,
                        onValueChange = { viewModel.updateSendAmount(it) },
                        textStyle = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                            fontSize = 32.sp,
                            textAlign = TextAlign.Center
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        cursorBrush = SolidColor(NeonCyan),
                        modifier = Modifier.testTag("send_amount_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = sendState.selectedAssetSymbol,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                            fontSize = 32.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "≈ $%,.2f".format(amountUsdEquivalent),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = TextSecondary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                val availableBalance = selectedAsset?.balance ?: 0.0
                Text(
                    text = "Solde disponible : %,.4f %s".format(availableBalance, sendState.selectedAssetSymbol),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (availableBalance > 0.0) NeonCyan else TextMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Percentage Quick Select Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("25%", "50%", "75%", "MAX").forEach { pct ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val maxBal = selectedAsset?.balance ?: 0.0
                                    val calcAmount = when (pct) {
                                        "25%" -> maxBal * 0.25
                                        "50%" -> maxBal * 0.50
                                        "75%" -> maxBal * 0.75
                                        else -> maxBal
                                    }
                                    viewModel.updateSendAmount("%.4f".format(calcAmount).trimEnd('0').trimEnd('.'))
                                }
                                .border(1.dp, BorderDark, RoundedCornerShape(10.dp)),
                            color = SurfaceElevated
                        ) {
                            Text(
                                text = pct,
                                color = if (pct == "MAX") NeonCyan else TextSecondary,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 3. Message or Tag input box
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderDark, RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            color = SurfaceCard
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = sendState.note,
                    onValueChange = { viewModel.updateSendNote(it) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = TextPrimary,
                        fontSize = 14.sp
                    ),
                    cursorBrush = SolidColor(NeonCyan),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("send_note_input"),
                    decorationBox = { innerTextField ->
                        if (sendState.note.isEmpty()) {
                            Text(
                                text = "Add a message or tag",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = TextMuted,
                                    fontSize = 14.sp
                                )
                            )
                        }
                        innerTextField()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 4. Network and Gas Fee strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sendState.network,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = TextSecondary,
                    fontWeight = FontWeight.Medium
                )
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showSpeedMenu = true }
                    .padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Speed,
                    contentDescription = "Gas Fee",
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$:%.2f".format(sendState.gasFeeUsd),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = " (${sendState.gasSpeed})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = NeonCyan
                    )
                )
            }

            DropdownMenu(
                expanded = showSpeedMenu,
                onDismissRequest = { showSpeedMenu = false },
                modifier = Modifier.background(SurfaceElevated)
            ) {
                listOf(
                    Pair("Normal", 2.45),
                    Pair("Fast", 3.80),
                    Pair("Instant", 5.10)
                ).forEach { speed ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${speed.first} (~$${speed.second})",
                                color = if (speed.first == sendState.gasSpeed) NeonCyan else TextPrimary
                            )
                        },
                        onClick = {
                            viewModel.updateSendGasSpeed(speed.first)
                            showSpeedMenu = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Les envois crypto sont désactivés jusqu'à la configuration d'un serveur de signature fiable.",
            color = TextMuted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("send_unavailable_notice")
        )

        // 5. Send Gradient Button
        CryptoGradientButton(
            text = "Envoi indisponible",
            onClick = { viewModel.executeSend() },
            isLoading = sendState.isSending,
            enabled = false,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("send_action_button")
        )

        Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Contact Picker Dialog
    if (showContactPicker) {
        AlertDialog(
            onDismissRequest = { showContactPicker = false },
            containerColor = SurfaceDark,
            title = {
                Text(
                    text = "Destinataire",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Entrez l'adresse de destination blockchain ou le nom ENS :",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customRecipientInput,
                        onValueChange = { customRecipientInput = it },
                        placeholder = { Text("0x... ou nom.eth", color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = BorderDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        trailingIcon = {
                            val clipboardManager = LocalClipboardManager.current
                            IconButton(onClick = {
                                val clip = clipboardManager.getText()?.text ?: ""
                                if (clip.isNotBlank()) customRecipientInput = clip
                            }) {
                                Icon(imageVector = Icons.Default.ContentPaste, contentDescription = "Coller", tint = NeonCyan)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("recipient_address_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (customRecipientInput.isNotBlank()) {
                            viewModel.updateSendRecipient(customRecipientInput)
                            showContactPicker = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text("Valider", color = BackgroundDark, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showContactPicker = false }) {
                    Text("Annuler", color = TextSecondary)
                }
            }
        )
    }

    // Success Dialog
    if (sendState.showSuccessDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissSendSuccess() },
            containerColor = SurfaceDark,
            icon = {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Success",
                    tint = CryptoGreen,
                    modifier = Modifier.size(52.dp)
                )
            },
            title = {
                Text(
                    text = "Transfer Confirmed!",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Successfully sent ${sendState.amountInput} ${sendState.selectedAssetSymbol} to ${sendState.recipient}",
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Tx: ${sendState.lastSentTx?.txHash ?: "0x7f8...9b1"}",
                        color = NeonCyan,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissSendSuccess() },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text("Done", color = BackgroundDark, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
