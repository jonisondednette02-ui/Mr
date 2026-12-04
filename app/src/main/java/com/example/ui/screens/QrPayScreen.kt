package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.FinancialCalculator
import com.example.data.FxRatesState
import com.example.data.LedgerHashUtils
import com.example.data.TransferValidator
import com.example.model.AppScreen
import com.example.model.OneCurrency
import com.example.model.UserDirectoryEntry
import com.example.ui.components.CryptoGlassCard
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
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OneFinanceViewModel
import com.example.viewmodel.WalletViewModel
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun QrPayScreen(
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
    val preferredCurrency by oneViewModel.preferredCurrency.collectAsState()
    val fxRatesState by oneViewModel.fxRatesState.collectAsState()
    val loadingState by oneViewModel.networkLoadingState.collectAsState()
    val isBusy by oneViewModel.isBusy.collectAsState()
    val lastCompletedTransfer by oneViewModel.lastCompletedTransfer.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraPermissionDenied by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraPermissionDenied = !granted
    }

    LaunchedEffect(Unit) {
        oneViewModel.clearLastCompletedTransfer()
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var verifiedRecipient by remember { mutableStateOf<UserDirectoryEntry?>(null) }
    var selectedCurrency by remember(preferredCurrency) { mutableStateOf(preferredCurrency) }
    var amountInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var qrError by remember { mutableStateOf<String?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }
    var isScanPaused by remember { mutableStateOf(false) }
    var showConfirmationDialog by remember { mutableStateOf(false) }
    var pendingIdempotencyKey by remember { mutableStateOf("") }

    fun handleDecodedQrValue(rawValue: String) {
        if (isScanPaused || verifiedRecipient != null) return
        isScanPaused = true
        qrError = null
        oneViewModel.verifyQrRecipient(
            rawQrContent = rawValue,
            onVerified = { recipient, parsed ->
                verifiedRecipient = recipient
                parsed.currency?.let { selectedCurrency = it }
                parsed.amount?.let { amount ->
                    amountInput = "%.2f".format(Locale.US, amount)
                }
                formError = null
                qrError = null
            },
            onError = { err ->
                qrError = err
                isScanPaused = true
            }
        )
    }

    // Zero-permission gallery QR code decoder helper
    val galleryQrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        qrError = null
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        val scanner = BarcodeScanning.getClient(options)
        try {
            val image = InputImage.fromFilePath(context, uri)
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                    if (raw != null) {
                        isScanPaused = false
                        handleDecodedQrValue(raw)
                    } else {
                        qrError = "Aucun QR Code ONE WALLET détecté sur cette image."
                        isScanPaused = true
                    }
                }
                .addOnFailureListener {
                    qrError = "Impossible d'analyser le QR Code de l'image sélectionnée."
                    isScanPaused = true
                }
                .addOnCompleteListener {
                    scanner.close()
                }
        } catch (_: Exception) {
            scanner.close()
            qrError = "Image sélectionnée illisible."
            isScanPaused = true
        }
    }

    val currentWallet = fiatWallets.firstOrNull { it.currency == selectedCurrency }
    val availableBalance = currentWallet?.availableBalance ?: 0.0
    val amountValue = amountInput.replace(',', '.').toDoubleOrNull() ?: 0.0
    val feeAmount = remember(amountValue) { FinancialCalculator.calculateTransferFee(amountValue) }
    val totalDebited = remember(amountValue, feeAmount) { FinancialCalculator.roundTwo(amountValue + feeAmount) }
    val isNetworkBusy = loadingState.isSearchingRecipients || loadingState.isExecutingTransfer || isBusy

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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                One3dIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Retour",
                    onClick = { walletViewModel.navigateTo(AppScreen.HOME) },
                    testTag = "qr_pay_back_button"
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ONE QR PAY",
                        color = ElectricBlueHighlight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "Payer par QR Code",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    )
                }
                One3dPillButton(
                    text = "Mon QR",
                    icon = Icons.Default.QrCode2,
                    accentColor = ElectricBlueHighlight,
                    onClick = { walletViewModel.navigateTo(AppScreen.RECEIVE) },
                    testTag = "qr_pay_show_my_qr_button"
                )
            }

        AnimatedVisibility(
            visible = isNetworkBusy,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            NetworkLoadingBanner(
                title = if (loadingState.isExecutingTransfer) {
                    "Validation du paiement QR..."
                } else {
                    "Vérification du compte bénéficiaire ONE..."
                },
                subtitle = "Contrôle d'intégrité et sécurité PIN ONE WALLET",
                testTag = "qr_pay_loading_banner"
            )
        }

        if (verifiedRecipient == null) {
            // STEP 1: Live Camera QR Scanner
            CryptoGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = NeonCyan.copy(alpha = 0.45f),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Scanner un QR Code ONE WALLET",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    if (hasCameraPermission) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black)
                                .border(1.5.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                                .testTag("qr_camera_preview_box"),
                            contentAlignment = Alignment.Center
                        ) {
                            QrCameraPreview(
                                isPaused = isScanPaused || loadingState.isSearchingRecipients,
                                onQrDetected = { raw -> handleDecodedQrValue(raw) },
                                onCameraError = { err -> qrError = err },
                                modifier = Modifier.fillMaxSize()
                            )

                            // Viewfinder corner guides
                            QrScannerReticleOverlay(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(36.dp)
                            )

                            if (loadingState.isSearchingRecipients) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SurfaceElevated.copy(alpha = 0.92f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = NeonCyan,
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = "Vérification ONE...",
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Placez le QR Code ONE WALLET du bénéficiaire au centre du cadre.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, BorderDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Caméra requise",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (cameraPermissionDenied) {
                                        "Accès caméra refusé"
                                    } else {
                                        "Autorisation caméra requise"
                                    },
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "Autorisez la caméra pour scanner un QR Code ONE WALLET en direct, ou importez une image QR depuis votre appareil.",
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                                OnePrimary3dButton(
                                    text = "Autoriser la caméra",
                                    icon = Icons.Default.CameraAlt,
                                    variant = OneButtonVariant.ELECTRIC_PRIMARY,
                                    height = 50.dp,
                                    cornerRadius = 14.dp,
                                    onClick = {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    },
                                    testTag = "qr_request_camera_button"
                                )
                            }
                        }
                    }

                    qrError?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CryptoRed.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CryptoRed.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qr_pay_error_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = "Erreur QR",
                                        tint = CryptoRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = err,
                                        color = CryptoRed,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (hasCameraPermission) {
                                    OnePrimary3dButton(
                                        text = "Scanner à nouveau",
                                        icon = Icons.Default.Refresh,
                                        variant = OneButtonVariant.DANGER_GLASS,
                                        height = 48.dp,
                                        cornerRadius = 12.dp,
                                        onClick = {
                                            qrError = null
                                            isScanPaused = false
                                        },
                                        testTag = "qr_retry_scan_button"
                                    )
                                }
                            }
                        }
                    }

                    OnePrimary3dButton(
                        text = "Importer un QR Code depuis la galerie",
                        icon = Icons.Default.PhotoLibrary,
                        variant = OneButtonVariant.GLASS_SECONDARY,
                        height = 50.dp,
                        cornerRadius = 14.dp,
                        onClick = {
                            galleryQrLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        testTag = "qr_import_gallery_button"
                    )
                }
            }
        } else {
            // STEP 2: Verified Beneficiary & Payment Form
            val beneficiary = verifiedRecipient!!
            CryptoGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = CryptoGreen.copy(alpha = 0.55f),
                shape = RoundedCornerShape(22.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserAvatarBadge(
                        photoUrl = beneficiary.photoUrl,
                        displayName = beneficiary.displayName,
                        size = 50.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = beneficiary.displayName,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Bénéficiaire ONE vérifié",
                                tint = CryptoGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = beneficiary.oneId,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Compte ONE WALLET actif",
                            color = CryptoGreen,
                            fontSize = 11.sp
                        )
                    }
                    TextButton(
                        onClick = {
                            verifiedRecipient = null
                            qrError = null
                            formError = null
                            isScanPaused = false
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("qr_pay_rescan_button")
                    ) {
                        Text("Rescanner", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            // Currency Selector (USD, HTG, USDT)
            CryptoGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Devise de paiement",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OneCurrency.entries.forEach { currency ->
                            val isSelected = selectedCurrency == currency
                            val walletBal = fiatWallets.firstOrNull { it.currency == currency }?.availableBalance ?: 0.0
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) NeonCyan.copy(alpha = 0.16f) else SurfaceElevated,
                                border = BorderStroke(1.dp, if (isSelected) NeonCyan else BorderDark),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        selectedCurrency = currency
                                        formError = null
                                    }
                                    .testTag("qr_pay_currency_${currency.code.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "${currency.symbol} ${currency.code}",
                                        color = if (isSelected) NeonCyan else TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "%.2f".format(walletBal),
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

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
                            text = "${"%.2f".format(availableBalance)} ${selectedCurrency.code}",
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = {
                            amountInput = it
                            formError = null
                        },
                        label = { Text("Montant (${selectedCurrency.code})") },
                        placeholder = { Text("Ex : 25.00", color = TextMuted) },
                        trailingIcon = {
                            val maxAmt = TransferValidator.maxSendableAmount(availableBalance)
                            TextButton(
                                onClick = {
                                    if (maxAmt > 0.0) {
                                        amountInput = "%.2f".format(Locale.US, maxAmt)
                                        formError = null
                                    }
                                }
                            ) {
                                Text("MAX", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        },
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
                            .testTag("qr_pay_amount_input")
                    )

                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = {
                            if (it.length <= TransferValidator.MAX_TRANSFER_NOTE_LENGTH) {
                                noteInput = it
                            }
                        },
                        label = { Text("Motif (facultatif)") },
                        placeholder = { Text("Ex : Achat boutique, facture...", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = BorderDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("qr_pay_note_input")
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, BorderDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QrSummaryRow("Montant du paiement", "${"%.2f".format(amountValue)} ${selectedCurrency.code}", TextPrimary)
                            QrSummaryRow("Frais ONE WALLET (0.5%)", "${"%.2f".format(feeAmount)} ${selectedCurrency.code}", TextSecondary)
                            HorizontalDivider(color = BorderDark)
                            QrSummaryRow("Total à débiter", "${"%.2f".format(totalDebited)} ${selectedCurrency.code}", NeonCyan, bold = true)
                        }
                    }

                    formError?.let { err ->
                        Text(
                            text = err,
                            color = CryptoRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("qr_pay_form_error")
                        )
                    }

                    OnePrimary3dButton(
                        text = "Continuer",
                        icon = Icons.Default.QrCodeScanner,
                        variant = OneButtonVariant.ELECTRIC_PRIMARY,
                        onClick = {
                            val parsedAmount = amountInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                            val fx = fxRatesState as? FxRatesState.Available
                            val approxUsd = FinancialCalculator.convertToUsdApprox(
                                amount = parsedAmount,
                                currency = selectedCurrency,
                                usdToHtgRate = fx?.usdToHtg,
                                usdtToUsdRate = fx?.usdtToUsd
                            )
                            val check = TransferValidator.validatePreFlight(
                                senderUid = profile.userId,
                                recipient = beneficiary,
                                amount = parsedAmount,
                                availableBalance = availableBalance,
                                note = noteInput,
                                singleLimitUsd = profile.singleTxLimitUsd,
                                approxUsd = approxUsd
                            )
                            check.onFailure { err ->
                                formError = err.localizedMessage ?: "Paramètres de paiement invalides."
                            }.onSuccess {
                                formError = null
                                pendingIdempotencyKey = LedgerHashUtils.newIdempotencyKey()
                                showConfirmationDialog = true
                            }
                        },
                        isLoading = loadingState.isExecutingTransfer,
                        loadingText = "Exécution...",
                        enabled = !isNetworkBusy && amountValue > 0.0,
                        testTag = "qr_pay_continue_button"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        }
    }

    val beneficiarySnapshot = verifiedRecipient
    if (showConfirmationDialog && beneficiarySnapshot != null) {
        val paymentNote = noteInput.trim().ifBlank { "Paiement QR • ${beneficiarySnapshot.oneId}" }
        TransferSummaryConfirmationDialog(
            recipient = beneficiarySnapshot,
            currency = selectedCurrency,
            amount = amountValue,
            fee = feeAmount,
            totalDebited = totalDebited,
            note = paymentNote,
            hasPinConfigured = profile.hasPinConfigured,
            biometricEnabled = profile.biometricEnabled,
            pinLockedUntil = profile.pinLockedUntil,
            isSubmitting = loadingState.isExecutingTransfer,
            onDismiss = { showConfirmationDialog = false },
            onOpenProfileForPin = { walletViewModel.navigateTo(AppScreen.PROFILE) },
            onConfirmWithPin = { pin ->
                oneViewModel.executeTransfer(
                    recipient = beneficiarySnapshot,
                    currency = selectedCurrency,
                    amount = amountValue,
                    note = paymentNote,
                    pin = pin,
                    biometricVerified = false,
                    idempotencyKey = pendingIdempotencyKey,
                    onSuccess = {
                        showConfirmationDialog = false
                        verifiedRecipient = null
                        amountInput = ""
                        noteInput = ""
                        isScanPaused = false
                    }
                )
            },
            onConfirmWithBiometric = {
                oneViewModel.executeTransfer(
                    recipient = beneficiarySnapshot,
                    currency = selectedCurrency,
                    amount = amountValue,
                    note = paymentNote,
                    pin = "",
                    biometricVerified = true,
                    idempotencyKey = pendingIdempotencyKey,
                    onSuccess = {
                        showConfirmationDialog = false
                        verifiedRecipient = null
                        amountInput = ""
                        noteInput = ""
                        isScanPaused = false
                    }
                )
            },
            dialogTitle = "Récapitulatif paiement QR",
            amountLabel = "Montant à payer",
            allowBiometric = true
        )
    }

    lastCompletedTransfer?.let { transfer ->
        TransferReceiptDialog(
            transfer = transfer,
            currentUserId = profile.userId,
            onDismiss = { oneViewModel.clearLastCompletedTransfer() }
        )
    }
}

@Composable
private fun QrSummaryRow(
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
        Text(text = label, color = TextSecondary, fontSize = 12.sp)
        Text(
            text = value,
            color = valueColor,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = if (bold) 14.sp else 12.sp
        )
    }
}

@Composable
private fun QrScannerReticleOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val len = size.minDimension * 0.16f
        val stroke = 4.dp.toPx()
        val c = NeonCyan
        // Top-Left
        drawLine(c, Offset(0f, 0f), Offset(len, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(0f, 0f), Offset(0f, len), strokeWidth = stroke, cap = StrokeCap.Round)
        // Top-Right
        drawLine(c, Offset(size.width, 0f), Offset(size.width - len, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(size.width, 0f), Offset(size.width, len), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-Left
        drawLine(c, Offset(0f, size.height), Offset(len, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(0f, size.height), Offset(0f, size.height - len), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-Right
        drawLine(c, Offset(size.width, size.height), Offset(size.width - len, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(size.width, size.height), Offset(size.width, size.height - len), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun QrCameraPreview(
    isPaused: Boolean,
    onQrDetected: (String) -> Unit,
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentPaused by rememberUpdatedState(isPaused)
    val currentOnQrDetected by rememberUpdatedState(onQrDetected)
    val currentOnCameraError by rememberUpdatedState(onCameraError)

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }
    val inFlight = remember { AtomicBoolean(false) }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null

        val listener = Runnable {
            try {
                val cameraProvider = cameraProviderFuture.get()
                boundProvider = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage == null || currentPaused || !inFlight.compareAndSet(false, true)) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                    scanner.process(inputImage)
                        .addOnSuccessListener(mainExecutor) { barcodes ->
                            if (!currentPaused) {
                                val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                if (!raw.isNullOrBlank()) {
                                    currentOnQrDetected(raw)
                                }
                            }
                        }
                        .addOnCompleteListener {
                            inFlight.set(false)
                            imageProxy.close()
                        }
                }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis
                )
            } catch (_: Exception) {
                currentOnCameraError("Impossible d'ouvrir la caméra de l'appareil. Vous pouvez importer le QR Code depuis la galerie.")
            }
        }

        cameraProviderFuture.addListener(listener, mainExecutor)

        onDispose {
            runCatching { boundProvider?.unbindAll() }
            runCatching { scanner.close() }
            runCatching { analysisExecutor.shutdown() }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}
