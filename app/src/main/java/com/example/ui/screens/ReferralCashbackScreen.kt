package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ReferralCashbackValidator
import com.example.data.ReferralCodeHelper
import com.example.model.AppScreen
import com.example.ui.components.CashbackConvertDialog
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.CryptoGradientButton
import com.example.ui.components.FrenchStatusBadge
import com.example.ui.components.NetworkLoadingBanner
import com.example.ui.components.One3dIconButton
import com.example.ui.components.OneButtonVariant
import com.example.ui.components.OnePrimary3dButton
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CryptoGreen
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
fun ReferralCashbackScreen(
    walletViewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    initialReferralCode: String = "",
    modifier: Modifier = Modifier
) {
    BackHandler {
        walletViewModel.navigateTo(AppScreen.PROFILE)
    }

    val context = LocalContext.current
    val profile by oneViewModel.userProfile.collectAsState()
    val config by oneViewModel.referralConfig.collectAsState()
    val referralWallet by oneViewModel.referralWallet.collectAsState()
    val invitedReferrals by oneViewModel.invitedReferrals.collectAsState()
    val mySponsorReferral by oneViewModel.mySponsorReferral.collectAsState()
    val referralTransactions by oneViewModel.referralTransactions.collectAsState()
    val pendingDeepLinkCode by oneViewModel.pendingDeepLinkReferralCode.collectAsState()
    val loadingState by oneViewModel.networkLoadingState.collectAsState()
    val isBusy by oneViewModel.isBusy.collectAsState()

    val myCode = remember(profile.referralCode, profile.userId) {
        profile.referralCode.ifBlank {
            if (profile.userId.isNotBlank()) ReferralCodeHelper.deriveReferralCode(profile.userId) else ""
        }
    }
    val personalLink = remember(myCode) { ReferralCodeHelper.buildPersonalLink(myCode) }
    val estimatedUsd = remember(referralWallet.pointsBalance, config.pointsPerUsd) {
        ReferralCashbackValidator.pointsToUsd(referralWallet.pointsBalance, config.pointsPerUsd)
    }
    val invitedCount = invitedReferrals.size
    val validatedCount = remember(invitedReferrals) {
        invitedReferrals.count { it.status.equals("VALIDATED", ignoreCase = true) }
    }

    val prefillCode = remember(initialReferralCode, pendingDeepLinkCode) {
        initialReferralCode.ifBlank { pendingDeepLinkCode }
    }
    var sponsorCodeInput by remember(prefillCode) { mutableStateOf(prefillCode) }
    var showConvertDialog by remember { mutableStateOf(false) }

    val isReferralActive = loadingState.isAnyReferralRequestActive || isBusy
    val loadingBannerTitle = when {
        loadingState.isConvertingCashback -> "Conversion en cashback USD..."
        loadingState.isSubmittingReferral -> "Vérification du parrainage..."
        else -> "Synchronisation sécurisée ONE..."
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    One3dIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Retour au Profil",
                        onClick = { walletViewModel.navigateTo(AppScreen.PROFILE) },
                        testTag = "referral_back_button"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PROGRAMME FIDÉLITÉ ONE",
                            color = ElectricBlueHighlight,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "Parrainage & Cashback",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = com.example.ui.theme.ColorBnb.copy(alpha = 0.16f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.ColorBnb.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("referral_coming_soon_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Bientôt disponible",
                            tint = com.example.ui.theme.ColorBnb,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Bientôt disponible",
                            color = com.example.ui.theme.ColorBnb,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Bientôt disponible notice (preserves all referral data & stats)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = com.example.ui.theme.ColorBnb.copy(alpha = 0.10f),
                border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.ColorBnb.copy(alpha = 0.38f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CardGiftcard,
                        contentDescription = null,
                        tint = com.example.ui.theme.ColorBnb,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Le programme Parrainage & Cashback sera pleinement activé très prochainement. Vos points, codes et invitations existants restent enregistrés.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Loading banner
        item {
            AnimatedVisibility(
                visible = isReferralActive,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                NetworkLoadingBanner(
                    title = loadingBannerTitle,
                    subtitle = "Vérification serveur & registre ONE WALLET",
                    testTag = "referral_loading_banner"
                )
            }
        }

        // Hero Points & Conversion Card
        item {
            CryptoGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = BorderGlow.copy(alpha = 0.65f),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0E1B36), SurfaceCard)
                            )
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Mes points disponibles",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${referralWallet.pointsBalance}",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 34.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "pts",
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CryptoGreen.copy(alpha = 0.14f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CryptoGreen.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("Valeur estimée (USD)", color = TextSecondary, fontSize = 10.sp)
                                Text(
                                    text = "$${"%.2f".format(estimatedUsd)} USD",
                                    color = CryptoGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 17.sp
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceElevated
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Taux cashback officiel",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "${config.pointsPerUsd} pts = 1.00 USD (Min. ${config.minConvertPoints} pts)",
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }

                    val canConvert = config.isEnabled && referralWallet.pointsBalance >= config.minConvertPoints && !isReferralActive
                    CryptoGradientButton(
                        text = "Convertir mes points",
                        onClick = { showConvertDialog = true },
                        isLoading = loadingState.isConvertingCashback,
                        loadingText = "Conversion USD...",
                        enabled = canConvert,
                        testTag = "referral_convert_button"
                    )

                    if (!config.isEnabled) {
                        Text(
                            text = "Les conversions sont temporairement suspendues par l'administration.",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    } else if (referralWallet.pointsBalance < config.minConvertPoints) {
                        Text(
                            text = "Cumulez au moins ${config.minConvertPoints} points pour convertir en cashback USD sur votre solde principal.",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // KPI Stats Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReferralStatCard(
                    icon = Icons.Default.GroupAdd,
                    label = "Invités",
                    value = invitedCount.toString(),
                    accent = NeonCyan,
                    modifier = Modifier.weight(1f)
                )
                ReferralStatCard(
                    icon = Icons.Default.Verified,
                    label = "Validés",
                    value = validatedCount.toString(),
                    accent = CryptoGreen,
                    modifier = Modifier.weight(1f)
                )
                ReferralStatCard(
                    icon = Icons.Default.CurrencyExchange,
                    label = "Cashback",
                    value = "$${"%.2f".format(referralWallet.totalCashbackUsd)}",
                    accent = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Personal Referral Code & Link Card
        item {
            CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Stars, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Partagez votre lien personnel",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Text(
                        text = "Gagnez +${config.pointsPerReferral} points par ami vérifié inscrit avec votre lien. Votre ami reçoit +${config.refereeWelcomePoints} points de bienvenue.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )

                    // Code badge
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceElevated,
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = myCode.isNotBlank()) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Code Parrainage ONE", myCode))
                                Toast.makeText(context, "Code copié : $myCode", Toast.LENGTH_SHORT).show()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Mon code de parrainage", color = TextSecondary, fontSize = 10.sp)
                                Text(
                                    text = myCode.ifBlank { "Génération..." },
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp,
                                    letterSpacing = 1.4.sp
                                )
                            }
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copier le code", tint = NeonCyan, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Personal link preview
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCard,
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                            Text(
                                text = personalLink.ifBlank { "Lien indisponible" },
                                color = TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OnePrimary3dButton(
                            text = "Copier le lien",
                            icon = Icons.Default.ContentCopy,
                            variant = OneButtonVariant.GLASS_SECONDARY,
                            height = 50.dp,
                            cornerRadius = 14.dp,
                            fontSize = 12.sp,
                            enabled = personalLink.isNotBlank(),
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Lien Parrainage ONE WALLET", personalLink))
                                Toast.makeText(context, "Lien personnel copié !", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "referral_copy_link_button"
                        )

                        OnePrimary3dButton(
                            text = "Partager",
                            icon = Icons.Default.Share,
                            variant = OneButtonVariant.ELECTRIC_PRIMARY,
                            height = 50.dp,
                            cornerRadius = 14.dp,
                            fontSize = 12.sp,
                            enabled = personalLink.isNotBlank(),
                            onClick = {
                                val msg = ReferralCodeHelper.buildShareMessage(myCode, personalLink)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Invitation ONE WALLET")
                                    putExtra(Intent.EXTRA_TEXT, msg)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Partager mon lien de parrainage"))
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "referral_share_button"
                        )
                    }
                }
            }
        }

        // Sponsor / Enter Referral Code Card
        item {
            CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Mon parrain ONE WALLET",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    val sponsorRecord = mySponsorReferral
                    if (sponsorRecord == null && profile.referredBy.isBlank()) {
                        Text(
                            text = "Vous avez reçu un code ou lien d'invitation d'un ami ? Saisissez-le ci-dessous pour l'associer à votre compte.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = sponsorCodeInput,
                            onValueChange = { sponsorCodeInput = it },
                            enabled = !isReferralActive,
                            label = { Text("Code ou lien de parrainage") },
                            placeholder = { Text("ex: ONE12AB34") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = BorderDark,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("referral_apply_input")
                        )
                        OnePrimary3dButton(
                            text = "Appliquer le code",
                            variant = OneButtonVariant.LUMINOUS_BLUE,
                            height = 50.dp,
                            cornerRadius = 14.dp,
                            isLoading = isReferralActive,
                            enabled = sponsorCodeInput.trim().length >= 5 && !isReferralActive,
                            onClick = {
                                oneViewModel.applyReferralCode(sponsorCodeInput) {
                                    sponsorCodeInput = ""
                                }
                            },
                            testTag = "referral_apply_button"
                        )
                    } else if (sponsorRecord != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sponsorRecord.referrerName.ifBlank { "Parrain ONE" },
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Code : ${sponsorRecord.referrerCode}",
                                    color = NeonCyan,
                                    fontSize = 12.sp
                                )
                            }
                            FrenchStatusBadge(status = sponsorRecord.status)
                        }
                        if (sponsorRecord.status.equals("REGISTERED", ignoreCase = true)) {
                            Text(
                                text = "Vérifiez votre email pour débloquer automatiquement la récompense de bienvenue (+${config.refereeWelcomePoints} pts).",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            OnePrimary3dButton(
                                text = "Valider mon parrainage",
                                icon = Icons.Default.CheckCircle,
                                variant = OneButtonVariant.GLASS_SECONDARY,
                                height = 48.dp,
                                cornerRadius = 12.dp,
                                isLoading = isReferralActive,
                                enabled = !isReferralActive,
                                onClick = { oneViewModel.validateMyPendingReferral() },
                                testTag = "referral_validate_pending_button"
                            )
                        }
                    } else {
                        Text(
                            text = "Parrainage associé au compte.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Invited Friends Status Summary (if any)
        if (invitedReferrals.isNotEmpty()) {
            item {
                Text(
                    text = "Filleuls invités (${invitedReferrals.size})",
                    style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                )
            }
            items(invitedReferrals.take(6), key = { "inv_${it.id}" }) { inv ->
                val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = inv.referredUserName.ifBlank { "Membre ONE" },
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "${inv.referredUserOneId.ifBlank { inv.referredUserId.take(8) }} • ${sdf.format(Date(inv.createdAt))}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (inv.pointsAmount > 0) {
                                Text("+${inv.pointsAmount} pts", color = CryptoGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            FrenchStatusBadge(status = inv.status)
                        }
                    }
                }
            }
        }

        // Detailed Points & Cashback History
        item {
            Text(
                text = "Historique des points & cashback",
                style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
            )
        }

        if (referralTransactions.isEmpty()) {
            item {
                CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Aucune opération de parrainage ou cashback enregistrée.",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            items(referralTransactions, key = { it.id }) { tx ->
                val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
                val isConversion = tx.type == "CASHBACK_CONVERTED" || tx.pointsConverted > 0

                CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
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
                                    text = tx.counterpartyName.ifBlank {
                                        if (isConversion) "Cashback vers solde USD" else "Récompense parrainage"
                                    },
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = buildString {
                                    if (tx.counterpartyOneId.isNotBlank()) append("${tx.counterpartyOneId} • ")
                                    append(sdf.format(Date(tx.createdAt)))
                                }
                                Text(text = sub, color = TextSecondary, fontSize = 11.sp)
                            }

                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (tx.pointsReceived > 0) {
                                    Text(
                                        text = "+${tx.pointsReceived} pts",
                                        color = CryptoGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                if (tx.usdCredited > 0.0) {
                                    Text(
                                        text = "+$${"%.2f".format(tx.usdCredited)} USD",
                                        color = NeonCyan,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp
                                    )
                                }
                                FrenchStatusBadge(status = tx.status)
                            }
                        }

                        HorizontalDivider(color = BorderDark.copy(alpha = 0.7f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Réf : ${tx.referenceCode}",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                            if (tx.pointsConverted > 0) {
                                Text(
                                    text = "Points convertis : -${tx.pointsConverted} pts",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else if (tx.pointsReceived > 0) {
                                Text(
                                    text = "Points reçus : +${tx.pointsReceived} pts",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showConvertDialog) {
        CashbackConvertDialog(
            availablePoints = referralWallet.pointsBalance,
            config = config,
            isConverting = loadingState.isConvertingCashback,
            onDismiss = { showConvertDialog = false },
            onConfirmConvert = { pts ->
                oneViewModel.convertPointsToCashback(pts) {
                    showConvertDialog = false
                }
            }
        )
    }
}

@Composable
private fun ReferralStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    CryptoGlassCard(modifier = modifier, shape = RoundedCornerShape(18.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            Text(
                text = value,
                color = TextPrimary,
                fontWeight = FontWeight.Black,
                fontSize = 16.sp,
                maxLines = 1
            )
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}
