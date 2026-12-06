package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppPreferencesStore
import com.example.data.PaymentProofImageHelper
import com.example.data.ReferralCashbackValidator
import com.example.data.ReferralCodeHelper
import com.example.data.SupabaseBackend
import com.example.model.AppScreen
import com.example.model.KycStatus
import com.example.ui.auth.clearDeletedAccountSession
import com.example.ui.auth.signOutWithGoogle
import com.example.ui.components.CashbackConvertDialog
import com.example.ui.components.FrenchStatusBadge
import com.example.ui.components.One3dPillButton
import com.example.ui.components.OneButtonVariant
import com.example.ui.components.OnePrimary3dButton
import com.example.ui.components.PinSetupDialog
import com.example.ui.components.UserAvatarBadge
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
    viewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateTo(AppScreen.HOME)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val profile by oneViewModel.userProfile.collectAsState()
    val wallets by oneViewModel.fiatWallets.collectAsState()
    val securityLogs by oneViewModel.securityLogs.collectAsState()
    val referralWallet by oneViewModel.referralWallet.collectAsState()
    val referralConfig by oneViewModel.referralConfig.collectAsState()
    val invitedReferrals by oneViewModel.invitedReferrals.collectAsState()
    val kycSubmissions by oneViewModel.kycSubmissions.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()
    val isBusy by oneViewModel.isBusy.collectAsState()
    val loadingState by oneViewModel.networkLoadingState.collectAsState()
    val appPrefs by AppPreferencesStore.preferences.collectAsState()

    LaunchedEffect(Unit) {
        AppPreferencesStore.ensureLoaded(context)
    }

    val resolvedName = profile.displayName.ifBlank { "Utilisateur ONE" }
    val resolvedEmail = profile.email
    val myReferralCode = profile.referralCode.ifBlank {
        ReferralCodeHelper.deriveReferralCode(profile.userId.ifBlank { "ONE" })
    }
    val personalReferralLink = remember(myReferralCode) {
        ReferralCodeHelper.buildPersonalLink(myReferralCode)
    }
    val usdEstimate = remember(referralWallet.pointsBalance, referralConfig.pointsPerUsd) {
        ReferralCashbackValidator.pointsToUsd(referralWallet.pointsBalance, referralConfig.pointsPerUsd)
    }
    val validatedReferralsCount = remember(invitedReferrals) {
        invitedReferrals.count { it.status.equals("VALIDATED", ignoreCase = true) }
    }

    var nameInput by remember(resolvedName) { mutableStateOf(resolvedName) }
    var phoneInput by remember(profile.phoneNumber) { mutableStateOf(profile.phoneNumber) }
    var pendingPhotoDataUrl by remember(profile.photoUrl) { mutableStateOf<String?>(null) }
    var personalInfoOffsetY by remember { mutableIntStateOf(0) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showConvertDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var showSecurityLogsDialog by remember { mutableStateOf(false) }
    var showConnectedDevicesDialog by remember { mutableStateOf(false) }
    var showHelpCenterDialog by remember { mutableStateOf(false) }
    var showFaqDialog by remember { mutableStateOf(false) }
    var showClaimsDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var deleteAccountError by remember { mutableStateOf<String?>(null) }

    var showKycForm by remember { mutableStateOf(false) }
    var kycFullName by remember(resolvedName) { mutableStateOf(resolvedName) }
    var kycDocType by remember { mutableStateOf("CNI") }
    var kycDocNumber by remember { mutableStateOf("") }
    var kycCountry by remember { mutableStateOf("Haïti") }
    var kycDocUri by remember { mutableStateOf("") }

    val kycPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) kycDocUri = uri.toString()
    }

    val avatarPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            PaymentProofImageHelper.encodeUriToDataUrl(context, uri)
                .onSuccess { encoded ->
                    pendingPhotoDataUrl = encoded
                    Toast.makeText(context, "Photo prête — cliquez sur Enregistrer.", Toast.LENGTH_SHORT).show()
                }
                .onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Image invalide", Toast.LENGTH_SHORT).show()
                }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = NeonCyan,
        unfocusedBorderColor = BorderDark,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = NeonCyan,
        unfocusedLabelColor = TextSecondary
    )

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
                .padding(horizontal = 18.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Clean Fintech Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.one_official_logo),
                        contentDescription = "Logo ONE WALLET",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Profil & Paramètres",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 22.sp
                        )
                    )
                }

                if (isAdmin) {
                    One3dPillButton(
                        text = "Admin",
                        icon = Icons.Default.AdminPanelSettings,
                        accentColor = ElectricBlueHighlight,
                        onClick = { viewModel.navigateTo(AppScreen.ADMIN_DASHBOARD) },
                        testTag = "profile_admin_button"
                    )
                }
            }

            // =========================================================
            // 1. MON PROFIL
            // =========================================================
            ProfileSectionCard(modifier = Modifier.testTag("profile_identity_section")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatarBadge(
                        photoUrl = pendingPhotoDataUrl ?: profile.photoUrl,
                        displayName = resolvedName,
                        size = 64.dp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resolvedName,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (resolvedEmail.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = resolvedEmail,
                                color = TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SurfaceElevated
                            ) {
                                Text(
                                    text = profile.oneId.ifBlank { "ONE-..." },
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                onClick = {
                                    copyToClipboard(context, "Identifiant ONE WALLET", profile.oneId)
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = NeonCyan.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("profile_copy_one_id")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copier l'identifiant ONE WALLET",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Copier",
                                        color = NeonCyan,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }

                SectionDivider()

                OnePrimary3dButton(
                    text = "Modifier les informations personnelles",
                    icon = Icons.Default.Edit,
                    variant = OneButtonVariant.GLASS_SECONDARY,
                    height = 50.dp,
                    cornerRadius = 14.dp,
                    onClick = {
                        scope.launch {
                            scrollState.animateScrollTo(personalInfoOffsetY)
                        }
                    },
                    testTag = "profile_edit_personal_info_button"
                )
            }

            // =========================================================
            // 2. PARRAINAGE & CASHBACK
            // =========================================================
            ProfileSectionCard(modifier = Modifier.testTag("profile_referral_cashback_item")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { viewModel.navigateTo(AppScreen.REFERRAL_CASHBACK) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionIconBadge(icon = Icons.Default.CardGiftcard)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Parrainage & Cashback",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ColorBnb.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, ColorBnb.copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("profile_referral_coming_soon_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = "Bientôt disponible",
                                        tint = ColorBnb,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Bientôt disponible",
                                        color = ColorBnb,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Invitez vos amis et gagnez des récompenses.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Ouvrir Parrainage & Cashback",
                        tint = NeonCyan
                    )
                }

                SectionDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCard,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Points disponibles",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${referralWallet.pointsBalance} pts",
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = "≈ $${"%.2f".format(usdEstimate)} USD",
                                color = CryptoGreen,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCard,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Personnes invitées",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${invitedReferrals.size}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = "$validatedReferralsCount validé(s)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                SectionDivider()

                // Code & Lien de parrainage
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mon code de parrainage",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            text = myReferralCode,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    IconButton(
                        onClick = { copyToClipboard(context, "Code de parrainage", myReferralCode) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copier le code de parrainage",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mon lien de parrainage",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            text = personalReferralLink,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { copyToClipboard(context, "Lien de parrainage", personalReferralLink) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copier le lien de parrainage",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OnePrimary3dButton(
                        text = "Convertir en USD",
                        variant = OneButtonVariant.ELECTRIC_PRIMARY,
                        height = 50.dp,
                        cornerRadius = 14.dp,
                        fontSize = 13.sp,
                        isLoading = loadingState.isConvertingCashback,
                        enabled = !loadingState.isConvertingCashback && referralWallet.pointsBalance >= referralConfig.minConvertPoints,
                        onClick = { showConvertDialog = true },
                        modifier = Modifier.weight(1.3f),
                        testTag = "profile_convert_cashback_button"
                    )
                    OnePrimary3dButton(
                        text = "Détails",
                        variant = OneButtonVariant.GLASS_SECONDARY,
                        height = 50.dp,
                        cornerRadius = 14.dp,
                        fontSize = 13.sp,
                        onClick = { viewModel.navigateTo(AppScreen.REFERRAL_CASHBACK) },
                        modifier = Modifier.weight(1f),
                        testTag = "profile_referral_details_button"
                    )
                }
            }

            // =========================================================
            // 3. INFORMATIONS PERSONNELLES
            // =========================================================
            ProfileSectionCard(
                modifier = Modifier
                    .onGloballyPositioned { coords ->
                        personalInfoOffsetY = coords.positionInParent().y.roundToInt()
                    }
                    .testTag("profile_personal_info_section")
            ) {
                SectionHeaderRow(
                    icon = Icons.Default.Person,
                    title = "Informations personnelles",
                    subtitle = "Nom, téléphone et photo visibles pour vos transferts"
                )

                SectionDivider()

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nom complet") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = NeonCyan) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("Numéro de téléphone") },
                    placeholder = { Text("ex: +509 3700 0000") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = NeonCyan) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_phone_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OnePrimary3dButton(
                        text = if (pendingPhotoDataUrl != null) "Photo prête ✓" else "Photo",
                        icon = Icons.Default.CameraAlt,
                        variant = OneButtonVariant.GLASS_SECONDARY,
                        height = 50.dp,
                        cornerRadius = 14.dp,
                        fontSize = 13.sp,
                        onClick = {
                            avatarPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "profile_pick_avatar_button"
                    )

                    OnePrimary3dButton(
                        text = "Enregistrer",
                        variant = OneButtonVariant.ELECTRIC_PRIMARY,
                        height = 50.dp,
                        cornerRadius = 14.dp,
                        fontSize = 13.sp,
                        isLoading = isBusy,
                        enabled = !isBusy,
                        onClick = {
                            oneViewModel.updateContactAndPhoto(
                                phoneNumber = phoneInput,
                                photoDataUrl = pendingPhotoDataUrl,
                                displayName = nameInput
                            ) {
                                pendingPhotoDataUrl = null
                            }
                        },
                        modifier = Modifier.weight(1.25f),
                        testTag = "profile_save_contact_button"
                    )
                }
            }

            // =========================================================
            // 4. VÉRIFICATION EMAIL
            // =========================================================
            ProfileSectionCard(modifier = Modifier.testTag("profile_email_verification_section")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionIconBadge(
                            icon = Icons.Default.MarkEmailRead,
                            tint = if (profile.emailVerified) CryptoGreen else ColorBnb
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Vérification email",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = resolvedEmail.ifBlank { "Adresse email principale" },
                                color = TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = (if (profile.emailVerified) CryptoGreen else ColorBnb).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (profile.emailVerified) "Vérifié" else "Non vérifié",
                            color = if (profile.emailVerified) CryptoGreen else ColorBnb,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = "Compte vérifié et synchronisé avec Google Auth.",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }

            // =========================================================
            // 5. SÉCURITÉ DU COMPTE (Code PIN + Biométrie uniquement)
            // =========================================================
            ProfileSectionCard(modifier = Modifier.testTag("profile_security_section")) {
                SectionHeaderRow(
                    icon = Icons.Default.Shield,
                    title = "Sécurité du compte",
                    subtitle = "Protection obligatoire de vos retraits et transferts"
                )

                SectionDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pin,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Code PIN à 4 chiffres",
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (profile.hasPinConfigured) {
                                    "Configuré • Requis pour retraits et transferts"
                                } else {
                                    "Non configuré • Requis pour retraits et transferts"
                                },
                                color = if (profile.hasPinConfigured) CryptoGreen else ColorBnb,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    One3dPillButton(
                        text = if (profile.hasPinConfigured) "Modifier" else "Créer",
                        icon = Icons.Default.Pin,
                        accentColor = ElectricBlueHighlight,
                        selected = true,
                        onClick = { showPinDialog = true },
                        testTag = "profile_pin_button"
                    )
                }

                SectionDivider()

                SettingToggleRow(
                    icon = Icons.Default.Fingerprint,
                    title = "Authentification biométrique",
                    subtitle = "Empreinte digitale / Reconnaissance faciale",
                    checked = profile.biometricEnabled,
                    onCheckedChange = { enabled ->
                        oneViewModel.updateSecurityPref("biometricEnabled", enabled)
                    }
                )

                SectionDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OnePrimary3dButton(
                        text = "Appareils & sessions",
                        icon = Icons.Default.Devices,
                        variant = OneButtonVariant.GLASS_SECONDARY,
                        height = 48.dp,
                        cornerRadius = 14.dp,
                        fontSize = 12.sp,
                        onClick = { showConnectedDevicesDialog = true },
                        modifier = Modifier.weight(1f),
                        testTag = "profile_devices_button"
                    )
                    OnePrimary3dButton(
                        text = "Alertes (${securityLogs.size})",
                        icon = Icons.Default.Security,
                        variant = OneButtonVariant.GLASS_SECONDARY,
                        height = 48.dp,
                        cornerRadius = 14.dp,
                        fontSize = 12.sp,
                        onClick = { showSecurityLogsDialog = true },
                        modifier = Modifier.weight(1f),
                        testTag = "profile_security_alerts_button"
                    )
                }
            }

            // =========================================================
            // 6. VÉRIFICATION KYC (stockage Supabase sécurisé)
            // =========================================================
            ProfileSectionCard(modifier = Modifier.testTag("profile_kyc_section")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionIconBadge(icon = Icons.Default.Badge)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Vérification KYC",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Vérification officielle d'identité",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    FrenchStatusBadge(status = profile.kycStatus.name)
                }

                if (kycSubmissions.isNotEmpty()) {
                    val latest = kycSubmissions.first()
                    val sdf = remember { SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE) }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceCard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Suivi du dossier (${latest.documentType})",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = sdf.format(Date(latest.createdAt)),
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = latest.adminNote.ifBlank {
                                    when (latest.status.uppercase()) {
                                        "VERIFIED" -> "Identité vérifiée avec succès."
                                        "REJECTED" -> "Dossier refusé. Soumettez un document lisible."
                                        else -> "Dossier en cours d'examen par notre équipe."
                                    }
                                },
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                if (profile.kycStatus != KycStatus.VERIFIED) {
                    KycRemainingStepsCard(
                        emailVerified = profile.emailVerified,
                        hasPhone = profile.phoneNumber.isNotBlank(),
                        hasPin = profile.hasPinConfigured,
                        hasSubmission = kycSubmissions.isNotEmpty(),
                        kycStatus = profile.kycStatus
                    )
                    OnePrimary3dButton(
                        text = if (showKycForm) "Masquer le formulaire" else "Soumettre mes documents",
                        icon = Icons.Default.Badge,
                        variant = OneButtonVariant.GLASS_SECONDARY,
                        height = 50.dp,
                        cornerRadius = 14.dp,
                        onClick = { showKycForm = !showKycForm },
                        testTag = "profile_toggle_kyc_form"
                    )
                }

                AnimatedVisibility(visible = showKycForm && profile.kycStatus != KycStatus.VERIFIED) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        OutlinedTextField(
                            value = kycFullName,
                            onValueChange = { kycFullName = it },
                            label = { Text("Nom légal complet") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = kycDocType,
                            onValueChange = { kycDocType = it },
                            label = { Text("Type de document (CNI, Passeport, Permis)") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = kycDocNumber,
                            onValueChange = { kycDocNumber = it },
                            label = { Text("Numéro du document") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = kycCountry,
                            onValueChange = { kycCountry = it },
                            label = { Text("Pays de délivrance") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OnePrimary3dButton(
                            text = if (kycDocUri.isNotBlank()) "Document joint ✓" else "Joindre la photo du document",
                            icon = if (kycDocUri.isNotBlank()) Icons.Default.CheckCircle else Icons.Default.AttachFile,
                            variant = OneButtonVariant.GLASS_SECONDARY,
                            height = 50.dp,
                            cornerRadius = 14.dp,
                            onClick = {
                                kycPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            testTag = "profile_kyc_attach_button"
                        )
                        OnePrimary3dButton(
                            text = "Envoyer le dossier KYC",
                            variant = OneButtonVariant.ELECTRIC_PRIMARY,
                            height = 50.dp,
                            cornerRadius = 14.dp,
                            isLoading = isBusy,
                            enabled = !isBusy && kycFullName.isNotBlank() && kycDocNumber.isNotBlank(),
                            onClick = {
                                oneViewModel.submitKyc(kycFullName, kycDocType, kycDocNumber, kycCountry, kycDocUri)
                                showKycForm = false
                            },
                            testTag = "profile_submit_kyc_button"
                        )
                    }
                }
            }

            // =========================================================
            // 7. PRÉFÉRENCES (Langue, Notifications, Confidentialité)
            // =========================================================
            PreferencesSectionCard(
                prefs = appPrefs,
                onLanguageSelected = { lang ->
                    AppPreferencesStore.setLanguage(context, lang)
                    Toast.makeText(context, "Langue enregistrée : ${lang.label}", Toast.LENGTH_SHORT).show()
                },
                onToggleNotifyTx = { AppPreferencesStore.setNotifyTransactions(context, it) },
                onToggleNotifySec = { AppPreferencesStore.setNotifySecurityAlerts(context, it) },
                onToggleNotifyUpdates = { AppPreferencesStore.setNotifyProductUpdates(context, it) },
                onToggleHideBalance = { AppPreferencesStore.setHideBalanceByDefault(context, it) },
                onToggleHideSensitive = { AppPreferencesStore.setHideSensitiveDetailsInLists(context, it) }
            )

            // =========================================================
            // 8. ASSISTANCE & CONFORMITÉ
            // =========================================================
            AssistanceSectionCard(
                onOpenHelpCenter = { showHelpCenterDialog = true },
                onOpenFaq = { showFaqDialog = true },
                onContactSupport = { openSupportEmail(context) },
                onOpenClaims = { showClaimsDialog = true },
                onOpenTerms = { showTermsDialog = true },
                onOpenPrivacyPolicy = { showPrivacyDialog = true }
            )

            // =========================================================
            // 9. GESTION DU COMPTE (Déconnexion & Suppression)
            // =========================================================
            OnePrimary3dButton(
                text = "Déconnexion",
                icon = Icons.AutoMirrored.Filled.Logout,
                variant = OneButtonVariant.DANGER_GLASS,
                height = 52.dp,
                cornerRadius = 16.dp,
                onClick = { showLogoutConfirmDialog = true },
                testTag = "profile_sign_out_button"
            )

            OnePrimary3dButton(
                text = "Supprimer mon compte",
                icon = Icons.Default.DeleteForever,
                variant = OneButtonVariant.GLASS_SECONDARY,
                height = 50.dp,
                cornerRadius = 16.dp,
                onClick = {
                    deleteAccountError = null
                    showDeleteAccountDialog = true
                },
                testTag = "profile_delete_account_button"
            )

            Text(
                text = "ONE WALLET • Votre portefeuille sécurisé",
                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showPinDialog) {
        PinSetupDialog(
            isUpdating = profile.hasPinConfigured,
            onDismiss = { showPinDialog = false },
            onSavePin = { newPin ->
                showPinDialog = false
                oneViewModel.setupPin(newPin)
            }
        )
    }

    if (showConvertDialog) {
        CashbackConvertDialog(
            availablePoints = referralWallet.pointsBalance,
            config = referralConfig,
            isConverting = loadingState.isConvertingCashback,
            onDismiss = { showConvertDialog = false },
            onConfirmConvert = { pts ->
                oneViewModel.convertPointsToCashback(pts) {
                    showConvertDialog = false
                }
            }
        )
    }

    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            containerColor = SurfaceDark,
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = CryptoRed
                )
            },
            title = {
                Text(
                    text = "Se déconnecter ?",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Voulez-vous vraiment vous déconnecter de votre compte ONE WALLET ?",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirmDialog = false
                        viewModel.signOutCleanup()
                        oneViewModel.signOutCleanup()
                        scope.launch {
                            signOutWithGoogle(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CryptoRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("profile_confirm_sign_out_button")
                ) {
                    Text("Déconnexion", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmDialog = false }) {
                    Text("Annuler", color = TextSecondary)
                }
            },
            modifier = Modifier.testTag("profile_logout_confirm_dialog")
        )
    }

    if (showSecurityLogsDialog) {
        SecurityLogsDialog(
            logs = securityLogs,
            onDismiss = { showSecurityLogsDialog = false }
        )
    }

    if (showConnectedDevicesDialog) {
        ConnectedDevicesDialog(
            profile = profile,
            onRefreshSession = {
                scope.launch {
                    try {
                        SupabaseBackend.get(context).restoreSession()
                        Toast.makeText(context, "Session vérifiée et actualisée.", Toast.LENGTH_SHORT).show()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (e: Exception) {
                        Toast.makeText(context, "Actualisation impossible : ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onSignOut = {
                showConnectedDevicesDialog = false
                showLogoutConfirmDialog = true
            },
            onDismiss = { showConnectedDevicesDialog = false }
        )
    }

    if (showHelpCenterDialog) {
        FaqOrInfoDialog(
            title = "Centre d'aide ONE WALLET",
            items = listOf(
                "Dépôts (MonCash, NatCash, Carte)" to "Sélectionnez votre méthode et votre devise dans Dépôt, suivez les instructions affichées puis utilisez « Vérifier le statut serveur » pour actualiser votre solde.",
                "Retraits" to "Choisissez votre moyen de retrait, vérifiez les frais avant validation et confirmez avec votre code PIN à 4 chiffres.",
                "Transferts & Paiement QR" to "Envoyez instantanément vers un compte ONE WALLET par identifiant ONE-XXXX, e-mail, téléphone ou QR Code avec validation PIN/biométrique.",
                "Vérification KYC & Sécurité" to "Complétez votre e-mail, téléphone, code PIN et pièce d'identité dans votre profil pour débloquer des plafonds supérieurs."
            ),
            expandable = false,
            onDismiss = { showHelpCenterDialog = false }
        )
    }

    if (showFaqDialog) {
        FaqOrInfoDialog(
            title = "FAQ — Questions fréquentes",
            items = listOf(
                "Combien de temps prend un dépôt ?" to "Les dépôts confirmés par la passerelle serveur sont crédités automatiquement en quelques instants. En cas de délai, cliquez sur « Vérifier le statut serveur ».",
                "Quels sont les frais de transfert ONE ?" to "Les transferts internes ONE WALLET appliquent des frais transparents de 0,50 %, affichés avant votre confirmation.",
                "Pourquoi mon code PIN est-il demandé ?" to "Chaque retrait et transfert exige votre code PIN à 4 chiffres (ou votre biométrie) afin de protéger vos fonds contre tout accès non autorisé.",
                "Quand les cartes virtuelles et cartes cadeaux seront-elles actives ?" to "Elles sont en cours d'intégration avec nos partenaires officiels et s'afficheront dès activation côté serveur."
            ),
            expandable = true,
            onDismiss = { showFaqDialog = false }
        )
    }

    if (showClaimsDialog) {
        ClaimSupportDialog(
            userOneId = profile.oneId.ifBlank { "ONE" },
            userEmail = profile.email,
            context = context,
            onDismiss = { showClaimsDialog = false }
        )
    }

    if (showTermsDialog) {
        FaqOrInfoDialog(
            title = "Conditions d'utilisation",
            items = listOf(
                "1. Usage du portefeuille ONE WALLET" to "Votre compte est strictement personnel. Vous êtes responsable de la confidentialité de votre code PIN et de vos accès.",
                "2. Exactitude des opérations" to "Toute demande de transfert, dépôt ou retrait est vérifiée côté serveur. Les soldes HTG, USD et USDT restent isolés.",
                "3. Conformité & lutte anti-fraude" to "ONE WALLET se réserve le droit de demander une vérification KYC ou de suspendre temporairement une opération suspecte."
            ),
            expandable = false,
            onDismiss = { showTermsDialog = false }
        )
    }

    if (showPrivacyDialog) {
        FaqOrInfoDialog(
            title = "Politique de confidentialité",
            items = listOf(
                "Données collectées" to "Nous utilisons uniquement votre identité, coordonnées et journaux de sécurité nécessaires à la gestion de votre portefeuille.",
                "Isolation Zero-Trust" to "Vos soldes et transactions ne sont accessibles qu'à votre compte authentifié via Supabase Auth et les politiques de sécurité Postgres.",
                "Vos droits" to "Vous pouvez modifier vos préférences, exporter vos reçus ou demander la suppression sécurisée de votre compte à tout moment."
            ),
            expandable = false,
            onDismiss = { showPrivacyDialog = false }
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountDialog(
            wallets = wallets,
            isDeleting = isDeletingAccount,
            errorMessage = deleteAccountError,
            onConfirmDelete = {
                scope.launch {
                    isDeletingAccount = true
                    deleteAccountError = null
                    try {
                        val backend = SupabaseBackend.get(context)
                        if (backend.currentUser.value == null) {
                            deleteAccountError = "Aucune session active."
                            isDeletingAccount = false
                            return@launch
                        }
                        backend.invokeFunction("delete-account", JSONObject())
                        viewModel.signOutCleanup()
                        oneViewModel.signOutCleanup()
                        clearDeletedAccountSession(context)
                        showDeleteAccountDialog = false
                        Toast.makeText(context, "Compte supprimé.", Toast.LENGTH_LONG).show()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (e: Exception) {
                        val message = e.localizedMessage.orEmpty()
                        deleteAccountError = when {
                            message.contains("Sign in again", ignoreCase = true) ->
                                "Pour votre sécurité, reconnectez-vous puis réessayez de supprimer votre compte."
                            message.contains("Resolve pending", ignoreCase = true) ->
                                "Traitez vos paiements, retraits et envois crypto en attente avant de supprimer votre compte."
                            else -> message.ifBlank { "Suppression impossible pour le moment." }
                        }
                    } finally {
                        isDeletingAccount = false
                    }
                }
            },
            onDismiss = { showDeleteAccountDialog = false }
        )
    }
}

@Composable
private fun ProfileSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, BorderDark.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
private fun SectionHeaderRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionIconBadge(icon = icon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun SectionIconBadge(
    icon: ImageVector,
    tint: Color = NeonCyan
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        color = BorderDark.copy(alpha = 0.5f),
        thickness = 0.8.dp
    )
}

private fun copyToClipboard(context: Context, label: String, value: String) {
    val clean = value.trim()
    if (clean.isBlank()) return
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, clean))
    Toast.makeText(context, "$label copié", Toast.LENGTH_SHORT).show()
}

@Composable
fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = NeonCyan,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    fontSize = 14.sp
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = BackgroundDark,
                checkedTrackColor = NeonCyan,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = SurfaceElevated
            )
        )
    }
}
