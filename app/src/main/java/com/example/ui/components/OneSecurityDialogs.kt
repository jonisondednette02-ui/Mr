package com.example.ui.components

import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BiometricAuthHelper
import com.example.data.PaymentProofImageHelper
import com.example.data.PinBruteForceGuard
import com.example.data.ReceiptUtils
import com.example.data.ReferralCashbackValidator
import com.example.model.OneCurrency
import com.example.model.PaymentRail
import com.example.model.ReferralConfig
import com.example.model.TransactionItem
import com.example.model.TransferRecord
import com.example.model.UserDirectoryEntry
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UserAvatarBadge(
    photoUrl: String,
    displayName: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val cleanUrl = photoUrl.trim()
    val decodedBitmap = remember(cleanUrl) {
        if (cleanUrl.startsWith("data:image", ignoreCase = true)) {
            PaymentProofImageHelper.decodeDataUrlToBitmap(cleanUrl)
        } else null
    }
    val initials = remember(displayName) {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "ON"
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF2A2140), Color(0xFF3A2C63))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = displayName.ifBlank { "Photo utilisateur" },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            cleanUrl.startsWith("http://", ignoreCase = true) ||
                cleanUrl.startsWith("https://", ignoreCase = true) -> {
                AsyncImage(
                    model = cleanUrl,
                    contentDescription = displayName.ifBlank { "Photo utilisateur" },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            else -> {
                Text(
                    text = initials,
                    color = NeonCyan,
                    fontWeight = FontWeight.Black,
                    fontSize = (size.value * 0.36f).sp
                )
            }
        }
    }
}

@Composable
fun PaymentRailBadge(
    rail: PaymentRail,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier,
    rawMethod: String = rail.id
) {
    if (rawMethod.equals("USDT", ignoreCase = true)) {
        AssetIconBadge(symbol = "USDT", size = size, modifier = modifier)
        return
    }
    when (rail) {
        PaymentRail.MONCASH -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_moncash),
                    contentDescription = "MonCash",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
        PaymentRail.NATCASH -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_natcash),
                    contentDescription = "NatCash",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
        PaymentRail.BANK_TRANSFER -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color(0xFF1E3A8A))
                    .border(1.dp, ElectricCyan.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = "Virement bancaire",
                    tint = ElectricCyan,
                    modifier = Modifier.size(size * 0.52f)
                )
            }
        }
    }
}

@Composable
fun FrenchStatusBadge(
    status: String,
    modifier: Modifier = Modifier
) {
    val (label, color) = when (status.uppercase()) {
        "PENDING", "PENDING_VERIFICATION", "VERIFICATION", "REGISTERED", "EN ATTENTE" -> "En attente" to Color(0xFFF59E0B)
        "APPROVED", "APPROUVÉ" -> "Approuvé" to CryptoGreen
        "VALIDATED", "VALIDÉ" -> "Validé" to CryptoGreen
        "CREDITED", "CRÉDITÉ" -> "Crédité" to CryptoGreen
        "CONFIRMED", "COMPLETED", "VERIFIED", "CONFIRMÉE" -> "Confirmée" to CryptoGreen
        "REJECTED", "REFUSÉ" -> "Refusé" to CryptoRed
        "FAILED", "ÉCHOUÉE" -> "Échouée" to CryptoRed
        "CANCELLED", "ANNULÉE" -> "Annulée" to TextMuted
        "WAITLISTED" -> "Pré-inscrit" to ElectricCyan
        else -> status to TextSecondary
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun PinVerifyModal(
    title: String = "Confirmation par code PIN",
    subtitle: String = "Saisissez votre code PIN ONE WALLET (4 à 6 chiffres) pour valider cette opération.",
    hasPinConfigured: Boolean,
    onDismiss: () -> Unit,
    onOpenProfileForPin: () -> Unit,
    onConfirmPin: (String) -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        icon = {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Sécurité PIN",
                tint = NeonCyan,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = title,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (!hasPinConfigured) {
                    Text(
                        text = "Aucun code PIN de sécurité n'est encore configuré sur votre compte. Définissez un PIN dans votre Profil avant d'effectuer des retraits, transferts ou paiements.",
                        color = ColorBnb,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Text(
                        text = subtitle,
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { raw ->
                            if (raw.length <= 6 && raw.all { it.isDigit() }) {
                                pinInput = raw
                                localError = null
                            }
                        },
                        label = { Text("Code PIN (4-6 chiffres)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = BorderDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = NeonCyan,
                            unfocusedLabelColor = TextMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_verify_input")
                    )
                    localError?.let {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = it, color = CryptoRed, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (!hasPinConfigured) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenProfileForPin()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text("Configurer le PIN", color = BackgroundDark, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        if (pinInput.length !in 4..6) {
                            localError = "Le PIN doit contenir 4 à 6 chiffres."
                        } else {
                            onConfirmPin(pinInput)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                    modifier = Modifier.testTag("pin_verify_confirm_button")
                ) {
                    Text("Valider", color = BackgroundDark, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = TextSecondary)
            }
        }
    )
}

@Composable
fun TransferSummaryConfirmationDialog(
    recipient: UserDirectoryEntry,
    currency: OneCurrency,
    amount: Double,
    fee: Double,
    totalDebited: Double,
    note: String,
    hasPinConfigured: Boolean,
    biometricEnabled: Boolean,
    pinLockedUntil: Long,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onOpenProfileForPin: () -> Unit,
    onConfirmWithPin: (String) -> Unit,
    onConfirmWithBiometric: () -> Unit,
    dialogTitle: String = "Récapitulatif du transfert",
    amountLabel: String = "Montant envoyé",
    allowBiometric: Boolean = true
) {
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val now = remember(pinLockedUntil, pinInput) { System.currentTimeMillis() }
    val isLocked = PinBruteForceGuard.isLocked(pinLockedUntil, now)
    val lockSeconds = PinBruteForceGuard.remainingLockSeconds(pinLockedUntil, now)
    val canBiometric = remember(allowBiometric, biometricEnabled, context) {
        allowBiometric && biometricEnabled && BiometricAuthHelper.canAuthenticateBiometric(context)
    }

    Dialog(onDismissRequest = { if (!isSubmitting) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfaceDark,
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("transfer_summary_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = dialogTitle,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = "Vérifiez les détails avant confirmation",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                // Recipient Box
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UserAvatarBadge(
                            photoUrl = recipient.photoUrl,
                            displayName = recipient.displayName,
                            size = 46.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = recipient.displayName,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = recipient.oneId,
                                color = NeonCyan,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            val contactLine = recipient.phoneNumber.ifBlank { recipient.emailLower }
                            if (contactLine.isNotBlank()) {
                                Text(
                                    text = contactLine,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // Amounts breakdown
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryLine(amountLabel, "${"%.2f".format(amount)} ${currency.code}", TextPrimary)
                        SummaryLine("Frais (0.5%)", "${"%.2f".format(fee)} ${currency.code}", TextSecondary)
                        if (note.isNotBlank()) {
                            SummaryLine("Motif", note.trim(), TextSecondary)
                        }
                        HorizontalDivider(color = BorderDark)
                        SummaryLine("Total à débiter", "${"%.2f".format(totalDebited)} ${currency.code}", NeonCyan, bold = true)
                    }
                }

                if (isLocked) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CryptoRed.copy(alpha = 0.14f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CryptoRed.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = CryptoRed, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Sécurité PIN verrouillée pour ${lockSeconds}s suite à 3 tentatives incorrectes.",
                                color = CryptoRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (biometricEnabled && !allowBiometric) {
                    Text(
                        text = "La confirmation biométrique n'est pas encore vérifiée par le serveur. Utilisez votre code PIN.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }

                if (!hasPinConfigured) {
                    Text(
                        text = "Configurez votre code PIN dans votre Profil pour confirmer et sécuriser ce paiement.",
                        color = ColorBnb,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Annuler", color = TextSecondary)
                        }
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenProfileForPin()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Configurer PIN", color = BackgroundDark, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    if (canBiometric && !isLocked) {
                        Button(
                            onClick = {
                                BiometricAuthHelper.promptBiometricConfirmation(
                                    context = context,
                                    title = "Confirmer le transfert ONE WALLET",
                                    subtitle = "Envoi de ${"%.2f".format(totalDebited)} ${currency.code} vers ${recipient.displayName}",
                                    onSuccess = onConfirmWithBiometric,
                                    onFallbackPin = { localError = "Saisissez votre code PIN ci-dessous." },
                                    onError = { err -> localError = err }
                                )
                            },
                            enabled = !isSubmitting,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonIndigo),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("transfer_confirm_biometric_button")
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Confirmer par Biométrie", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { raw ->
                            if (raw.length <= 6 && raw.all { it.isDigit() }) {
                                pinInput = raw
                                localError = null
                            }
                        },
                        enabled = !isSubmitting && !isLocked,
                        label = { Text("Code PIN ONE (4-6 chiffres)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = BorderDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_confirm_pin_input")
                    )

                    localError?.let {
                        Text(text = it, color = CryptoRed, fontSize = 12.sp)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Annuler", color = TextSecondary)
                        }
                        Button(
                            onClick = {
                                if (pinInput.length !in 4..6) {
                                    localError = "Saisissez un PIN de 4 à 6 chiffres."
                                } else {
                                    onConfirmWithPin(pinInput)
                                }
                            },
                            enabled = !isSubmitting && !isLocked,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("transfer_confirm_pin_button")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = BackgroundDark,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Confirmer", color = BackgroundDark, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransferReceiptDialog(
    transfer: TransferRecord,
    currentUserId: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isIncoming = transfer.recipientId == currentUserId
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
    val receiptText = remember(transfer, isIncoming) {
        ReceiptUtils.formatTransferReceipt(transfer, isIncoming)
    }
    val safeFileName = remember(transfer) {
        "Recu_${transfer.referenceCode.ifBlank { transfer.id }.replace("[^A-Za-z0-9_-]".toRegex(), "_")}"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfaceDark,
            border = androidx.compose.foundation.BorderStroke(1.dp, CryptoGreen.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("transfer_receipt_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(CryptoGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CryptoGreen, modifier = Modifier.size(32.dp))
                }

                Text(
                    text = if (isIncoming) "Transfert reçu" else "Transfert confirmé",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    text = (if (isIncoming) "+" else "-") + "${"%.2f".format(transfer.amount)} ${transfer.currency.code}",
                    color = if (isIncoming) CryptoGreen else NeonCyan,
                    fontWeight = FontWeight.Black,
                    fontSize = 26.sp
                )
                FrenchStatusBadge(status = transfer.status)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryLine("Référence", transfer.referenceCode, NeonCyan, bold = true)
                        SummaryLine("Date & heure", sdf.format(Date(transfer.createdAt)), TextPrimary)
                        SummaryLine("Expéditeur", "${transfer.senderName} (${transfer.senderOneId})", TextPrimary)
                        SummaryLine("Destinataire", "${transfer.recipientName} (${transfer.recipientOneId})", TextPrimary)
                        SummaryLine("Frais appliqués", "${"%.2f".format(transfer.feeAmount)} ${transfer.currency.code}", TextSecondary)
                        SummaryLine("Total débité", "${"%.2f".format(transfer.totalDebited)} ${transfer.currency.code}", TextPrimary, bold = true)
                        if (transfer.note.isNotBlank()) {
                            SummaryLine("Motif", transfer.note, TextSecondary)
                        }
                        SummaryLine(
                            "Validation",
                            if (transfer.authMethod.equals("BIOMETRIC", ignoreCase = true)) "Biométrie sécurisée" else "Code PIN ONE",
                            TextSecondary
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            ReceiptUtils.saveReceiptToDownloads(context, safeFileName, receiptText)
                                .onSuccess { path ->
                                    Toast.makeText(context, "Reçu enregistré : $path", Toast.LENGTH_LONG).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, "Erreur : ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                                }
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Télécharger", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            ReceiptUtils.shareReceipt(context, receiptText, "Reçu ONE WALLET ${transfer.referenceCode}")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Partager", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Fermer", color = BackgroundDark, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun CashbackConvertDialog(
    availablePoints: Int,
    config: ReferralConfig,
    isConverting: Boolean,
    onDismiss: () -> Unit,
    onConfirmConvert: (Int) -> Unit
) {
    var pointsInput by remember(availablePoints) {
        val defaultPts = availablePoints.coerceAtMost(config.pointsPerReferral).takeIf { it >= config.minConvertPoints }
            ?: availablePoints
        mutableStateOf(if (defaultPts > 0) defaultPts.toString() else "")
    }
    val parsedPoints = pointsInput.toIntOrNull() ?: 0
    val estimatedUsd = ReferralCashbackValidator.pointsToUsd(parsedPoints, config.pointsPerUsd)
    val validation = remember(parsedPoints, availablePoints, config) {
        ReferralCashbackValidator.validateConversion(parsedPoints, availablePoints, config)
    }

    Dialog(onDismissRequest = { if (!isConverting) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfaceDark,
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cashback_convert_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(NeonCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.CurrencyExchange, contentDescription = null, tint = NeonCyan)
                    }
                    Column {
                        Text(
                            text = "Convertir mes points",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = "Taux : ${config.pointsPerUsd} pts = 1.00 USD",
                            color = NeonCyan,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceElevated
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Points disponibles", color = TextSecondary, fontSize = 12.sp)
                        Text("$availablePoints pts", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                OutlinedTextField(
                    value = pointsInput,
                    onValueChange = { raw ->
                        if (raw.all { it.isDigit() } && raw.length <= 7) {
                            pointsInput = raw
                        }
                    },
                    enabled = !isConverting,
                    label = { Text("Nombre de points à convertir") },
                    placeholder = { Text("Min. ${config.minConvertPoints} pts") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = BorderDark,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cashback_points_input")
                )

                // Quick presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(100, 250, 500).filter { it <= availablePoints }
                    presets.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isConverting) { pointsInput = preset.toString() }
                                .border(1.dp, BorderDark, RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = "$preset pts",
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    if (availablePoints > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = NeonCyan.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isConverting) { pointsInput = availablePoints.toString() }
                                .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = "Tout ($availablePoints)",
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // USD Preview Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CryptoGreen.copy(alpha = 0.12f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CryptoGreen.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Montant crédité (USD)", color = TextSecondary, fontSize = 12.sp)
                            Text(
                                text = "+$${"%.2f".format(estimatedUsd)} USD",
                                color = CryptoGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp
                            )
                        }
                        Text(
                            text = "Crédité directement sur votre solde principal USD ONE WALLET.",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                if (parsedPoints > 0 && validation.isFailure) {
                    Text(
                        text = validation.exceptionOrNull()?.localizedMessage ?: "Montant invalide.",
                        color = CryptoRed,
                        fontSize = 12.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isConverting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Annuler", color = TextSecondary)
                    }
                    Button(
                        onClick = { onConfirmConvert(parsedPoints) },
                        enabled = !isConverting && validation.isSuccess,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("cashback_confirm_button")
                    ) {
                        if (isConverting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = BackgroundDark,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Confirmer", color = BackgroundDark, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    valueColor: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            color = valueColor,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = if (bold) 13.sp else 12.sp
        )
    }
}

@Composable
fun PinSetupDialog(
    isUpdating: Boolean,
    onDismiss: () -> Unit,
    onSavePin: (String) -> Unit
) {
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        icon = {
            Icon(
                imageVector = Icons.Default.Pin,
                contentDescription = "Configurer PIN",
                tint = NeonCyan,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (isUpdating) "Modifier le code PIN" else "Créer un code PIN",
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ce code PIN protège vos retraits et transferts ONE WALLET.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin1 = it; errorMsg = null } },
                    label = { Text("Nouveau PIN (4 à 6 chiffres)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = BorderDark,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("pin_setup_input")
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin2 = it; errorMsg = null } },
                    label = { Text("Confirmer le PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = BorderDark,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("pin_setup_confirm_input")
                )
                errorMsg?.let {
                    Text(text = it, color = CryptoRed, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin1.length !in 4..6 -> errorMsg = "Entrez 4 à 6 chiffres."
                        pin1 != pin2 -> errorMsg = "Les deux codes PIN ne correspondent pas."
                        else -> onSavePin(pin1)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                modifier = Modifier.testTag("pin_setup_save_button")
            ) {
                Text("Enregistrer", color = BackgroundDark, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = TextSecondary)
            }
        }
    )
}

@Composable
fun ReceiptActionRow(
    tx: TransactionItem,
    ownerName: String,
    oneId: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val receiptText = remember(tx, ownerName, oneId) {
        ReceiptUtils.formatTransactionReceipt(tx, ownerName, oneId)
    }
    val fileSafeRef = remember(tx) {
        "Recu_${tx.referenceCode.ifBlank { tx.id }.replace("[^A-Za-z0-9_-]".toRegex(), "_")}"
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = {
                val res = ReceiptUtils.saveReceiptToDownloads(context, fileSafeRef, receiptText)
                res.onSuccess { path ->
                    Toast.makeText(context, "Reçu enregistré : $path", Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Erreur : ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            },
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("download_receipt_button")
        ) {
            Icon(Icons.Default.Download, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Télécharger", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }

        Button(
            onClick = {
                ReceiptUtils.shareReceipt(context, receiptText, "Reçu ONE WALLET ${tx.referenceCode}")
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("share_receipt_button")
        ) {
            Icon(Icons.Default.Share, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Partager", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}
