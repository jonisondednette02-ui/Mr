package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ReceiptUtils
import com.example.model.AppScreen
import com.example.model.KycStatus
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.One3dIconButton
import com.example.ui.components.OneButtonVariant
import com.example.ui.components.OnePrimary3dButton
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.ElectricBlueHighlight
import com.example.ui.theme.ElectricViolet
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
fun OneCardScreen(
    walletViewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        walletViewModel.navigateTo(AppScreen.HOME)
    }

    val profile by oneViewModel.userProfile.collectAsState()
    val cardRequest by oneViewModel.cardRequest.collectAsState()
    val providerConfig by oneViewModel.providerConfig.collectAsState()
    val isBusy by oneViewModel.isBusy.collectAsState()

    var holderName by remember(profile.displayName) {
        mutableStateOf(profile.displayName.ifBlank { "Titulaire ONE" })
    }
    var plannedCardLabel by remember { mutableStateOf("Achats en ligne USD") }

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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        onClick = { walletViewModel.navigateTo(AppScreen.HOME) },
                        testTag = "one_card_back_button"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ONE CARD • VIRTUELLE",
                            color = ElectricBlueHighlight,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp
                        )
                        Text(
                            text = "Carte Virtuelle ONE",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (providerConfig.oneCardEnabled) CryptoGreen.copy(alpha = 0.16f) else ColorBnb.copy(alpha = 0.16f),
                    border = BorderStroke(
                        1.dp,
                        if (providerConfig.oneCardEnabled) CryptoGreen.copy(alpha = 0.45f) else ColorBnb.copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (providerConfig.oneCardEnabled) Icons.Default.CheckCircle else Icons.Default.Schedule,
                            contentDescription = if (providerConfig.oneCardEnabled) "Service actif" else "Bientôt disponible",
                            tint = if (providerConfig.oneCardEnabled) CryptoGreen else ColorBnb,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (providerConfig.oneCardEnabled) "Service prêt" else "Bientôt disponible",
                            color = if (providerConfig.oneCardEnabled) CryptoGreen else ColorBnb,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // Virtual Card Visual Preview
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF121C36),
                                    Color(0xFF0E2942),
                                    ElectricViolet.copy(alpha = 0.35f)
                                )
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CreditCard,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ONE CARD VISA",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp,
                                    letterSpacing = 1.2.sp
                                )
                            }
                            Text(
                                text = "USD",
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        Text(
                            text = "••••   ••••   ••••   ONE1",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = 2.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text("TITULAIRE", color = TextMuted, fontSize = 10.sp, letterSpacing = 1.sp)
                                Text(
                                    text = (cardRequest?.holderName?.ifBlank { holderName } ?: holderName).uppercase(),
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("STATUT", color = TextMuted, fontSize = 10.sp, letterSpacing = 1.sp)
                                Text(
                                    text = if (cardRequest != null) "PRÉ-INSCRIT" else "BIENTÔT DISPONIBLE",
                                    color = if (cardRequest != null) CryptoGreen else ColorBnb,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Accès prioritaire ONE Card",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Text(
                        text = "Réservez votre place pour l'ouverture des cartes virtuelles Visa ONE WALLET en USD (paiements internationaux, abonnements et contrôle en un clic).",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    HorizontalDivider(color = BorderDark)

                    if (cardRequest != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CryptoGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CryptoGreen.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Pré-inscription enregistrée",
                                    tint = CryptoGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Pré-inscription confirmée",
                                        color = CryptoGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "Titulaire : ${cardRequest!!.holderName} • Statut : ${cardRequest!!.status}",
                                        color = TextPrimary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = holderName,
                            onValueChange = { holderName = it },
                            label = { Text("Nom affiché sur la carte") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = BorderDark,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("one_card_holder_name_input")
                        )

                        OnePrimary3dButton(
                            text = "Rejoindre la liste d'attente",
                            icon = Icons.Default.CreditCard,
                            variant = OneButtonVariant.DEEP_RELIEF,
                            onClick = { oneViewModel.joinVirtualCardWaitlist(holderName) },
                            isLoading = isBusy,
                            loadingText = "Enregistrement...",
                            enabled = !isBusy && holderName.isNotBlank(),
                            testTag = "one_card_waitlist_button"
                        )
                    }
                }
            }
        }

        // Détails & statut de la demande / carte virtuelle
        item {
            val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
            CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Détails & conditions du service",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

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
                            DetailRow("Type de carte", "Visa Virtuelle ONE (USD)")
                            DetailRow(
                                "Disponibilité",
                                if (providerConfig.oneCardEnabled) {
                                    "Activé (${providerConfig.providerName.ifBlank { "Émetteur partenaire" }})"
                                } else {
                                    "Bientôt disponible"
                                }
                            )
                            DetailRow("Usage", "Paiements en ligne, SaaS & 3D Secure")
                            DetailRow("Contrôles prévus", "Gel instantané & plafonds personnalisés")
                            DetailRow(
                                "Éligibilité KYC",
                                if (profile.kycStatus == KycStatus.VERIFIED) "Compte vérifié" else "Vérification KYC requise"
                            )
                            DetailRow(
                                "Sécurité PIN",
                                if (profile.hasPinConfigured) "Code PIN configuré" else "PIN requis avant activation"
                            )
                            cardRequest?.let { req ->
                                HorizontalDivider(color = BorderDark, modifier = Modifier.padding(vertical = 4.dp))
                                DetailRow("Demande enregistrée", req.id.take(12).ifBlank { "WAITLIST" })
                                DetailRow("Statut demande", ReceiptUtils.translateStatus(req.status))
                                DetailRow("Statut émetteur", req.providerStatus)
                                DetailRow("État gel", if (req.isFrozen) "Gelée" else "Non activée")
                                DetailRow("Date d'inscription", sdf.format(Date(req.createdAt)))
                            }
                        }
                    }

                    if (providerConfig.oneCardEnabled) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Préparation d'ouverture de carte",
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                                OutlinedTextField(
                                    value = plannedCardLabel,
                                    onValueChange = { plannedCardLabel = it },
                                    label = { Text("Libellé souhaité pour votre carte") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NeonCyan,
                                        unfocusedBorderColor = BorderDark,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("one_card_label_input")
                                )
                                Text(
                                    text = "L'émission réelle de numéros Visa s'effectuera exclusivement via le serveur sécurisé ONE WALLET une fois le partenariat émetteur finalisé.",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp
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
}
