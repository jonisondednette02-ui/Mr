package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppScreen
import com.example.model.OneCurrency
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.One3dIconButton
import com.example.ui.components.OneButtonVariant
import com.example.ui.components.OnePrimary3dButton
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.ElectricBlueHighlight
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.WalletViewModel

private enum class GiftCardTab(val label: String, val icon: ImageVector) {
    CATALOGUE("Catalogue", Icons.Default.Storefront),
    ACHETER("Acheter", Icons.Default.ShoppingBag),
    ENVOYER("Envoyer", Icons.AutoMirrored.Filled.Send),
    RECUES("Reçues", Icons.Default.Inbox),
    ENVOYEES("Envoyées", Icons.Default.CardGiftcard),
    HISTORIQUE("Historique", Icons.Default.History)
}

@Composable
fun GiftCardScreen(
    walletViewModel: WalletViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        walletViewModel.navigateTo(AppScreen.HOME)
    }

    var selectedTab by remember { mutableStateOf(GiftCardTab.CATALOGUE) }
    var selectedCategory by remember { mutableStateOf("Streaming & Divertissement") }
    var purchaseCurrency by remember { mutableStateOf(OneCurrency.USD) }
    var purchaseAmountInput by remember { mutableStateOf("") }
    var recipientInput by remember { mutableStateOf("") }
    var giftMessageInput by remember { mutableStateOf("") }

    val plannedCategories = remember {
        listOf(
            "Streaming & Divertissement" to "Cartes cadeaux digitales internationales",
            "Shopping & E-commerce" to "Achats en ligne et boutiques partenaires",
            "Gaming & Mobile" to "Crédits jeux et boutiques d'applications",
            "ONE WALLET Direct" to "Cartes cadeaux utilisables entre comptes ONE"
        )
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
                        contentDescription = "Retour à l'accueil",
                        onClick = { walletViewModel.navigateTo(AppScreen.HOME) },
                        testTag = "gift_card_back_button"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ONE WALLET",
                            color = ElectricBlueHighlight,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "Carte cadeau",
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ColorBnb.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ColorBnb.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("gift_card_coming_soon_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = "Bientôt disponible",
                                tint = ColorBnb,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Bientôt disponible",
                                color = ColorBnb,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                CryptoGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = NeonCyan.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(26.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(SurfaceElevated.copy(alpha = 0.85f), SurfaceCard)
                                )
                            )
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(NeonCyan.copy(alpha = 0.14f))
                                .border(1.5.dp, NeonCyan.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = "Carte cadeau ONE WALLET",
                                tint = NeonCyan,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Text(
                            text = "Cartes cadeaux ONE WALLET",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "Service en cours d'intégration officielle. Aucune carte n'est émise ni débitée tant que nos partenaires certifiés ne sont pas activés côté serveur.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Navigation par options : Catalogue / Acheter / Envoyer / Reçues / Envoyées / Historique
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GiftCardTab.entries.forEach { tab ->
                        val active = selectedTab == tab
                        FilterChip(
                            selected = active,
                            onClick = { selectedTab = tab },
                            leadingIcon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                selectedLabelColor = NeonCyan,
                                selectedLeadingIconColor = NeonCyan,
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary,
                                iconColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = if (active) NeonCyan else BorderDark
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("gift_card_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            item {
                when (selectedTab) {
                    GiftCardTab.CATALOGUE -> {
                        CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Catalogue prévu (Bientôt disponible)",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "Découvrez les catégories en cours de préparation. Aucune carte simulée n'est proposée à l'achat pour le moment.",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                                plannedCategories.forEach { (title, subtitle) ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = SurfaceCard,
                                        border = BorderStroke(1.dp, BorderDark),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedCategory = title
                                                selectedTab = GiftCardTab.ACHETER
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                Text(subtitle, color = TextSecondary, fontSize = 11.sp)
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = ColorBnb.copy(alpha = 0.14f),
                                                border = BorderStroke(1.dp, ColorBnb.copy(alpha = 0.4f))
                                            ) {
                                                Text(
                                                    text = "Bientôt",
                                                    color = ColorBnb,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GiftCardTab.ACHETER -> {
                        CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Acheter une carte cadeau",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "Catégorie sélectionnée : $selectedCategory",
                                    color = NeonCyan,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(OneCurrency.USD, OneCurrency.HTG).forEach { curr ->
                                        val active = purchaseCurrency == curr
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (active) NeonCyan.copy(alpha = 0.2f) else SurfaceElevated,
                                            border = BorderStroke(1.dp, if (active) NeonCyan else BorderDark),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { purchaseCurrency = curr }
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            ) {
                                                Text(
                                                    text = curr.code,
                                                    color = if (active) NeonCyan else TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = purchaseAmountInput,
                                    onValueChange = { purchaseAmountInput = it },
                                    label = { Text("Montant souhaité (${purchaseCurrency.code})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NeonCyan,
                                        unfocusedBorderColor = BorderDark,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ColorBnb.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, ColorBnb.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "Service bientôt disponible — Aucun achat ni débit ne peut être effectué tant que l'émetteur officiel n'est pas activé.",
                                        color = ColorBnb,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                                OnePrimary3dButton(
                                    text = "Achat bientôt disponible",
                                    icon = Icons.Default.Lock,
                                    variant = OneButtonVariant.GLASS_SECONDARY,
                                    enabled = false,
                                    onClick = {},
                                    testTag = "gift_card_buy_disabled_button"
                                )
                            }
                        }
                    }

                    GiftCardTab.ENVOYER -> {
                        CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Envoyer une carte cadeau",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                OutlinedTextField(
                                    value = recipientInput,
                                    onValueChange = { recipientInput = it },
                                    label = { Text("Destinataire (ONE ID, e-mail ou téléphone)") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NeonCyan,
                                        unfocusedBorderColor = BorderDark,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = giftMessageInput,
                                    onValueChange = { giftMessageInput = it },
                                    label = { Text("Message personnel (facultatif)") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NeonCyan,
                                        unfocusedBorderColor = BorderDark,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ColorBnb.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, ColorBnb.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "L'envoi réel de cartes cadeaux sera activé dès l'ouverture du service partenaire.",
                                        color = ColorBnb,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                                OnePrimary3dButton(
                                    text = "Envoi bientôt disponible",
                                    icon = Icons.AutoMirrored.Filled.Send,
                                    variant = OneButtonVariant.GLASS_SECONDARY,
                                    enabled = false,
                                    onClick = {},
                                    testTag = "gift_card_send_disabled_button"
                                )
                            }
                        }
                    }

                    GiftCardTab.RECUES -> {
                        GiftCardEmptyStateCard(
                            title = "Cartes reçues",
                            description = "Aucune carte cadeau reçue sur votre compte pour le moment.",
                            icon = Icons.Default.Inbox
                        )
                    }

                    GiftCardTab.ENVOYEES -> {
                        GiftCardEmptyStateCard(
                            title = "Cartes envoyées",
                            description = "Aucune carte cadeau envoyée depuis votre compte pour le moment.",
                            icon = Icons.Default.CardGiftcard
                        )
                    }

                    GiftCardTab.HISTORIQUE -> {
                        GiftCardEmptyStateCard(
                            title = "Historique des cartes cadeaux",
                            description = "Aucune opération de carte cadeau enregistrée. Vos futurs achats et envois certifiés apparaîtront ici.",
                            icon = Icons.Default.History
                        )
                    }
                }
            }

            item {
                CryptoGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Garanties ONE WALLET",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        GiftCardGuaranteeRow(
                            icon = Icons.Default.VerifiedUser,
                            title = "Émission authentifiée",
                            subtitle = "Uniquement via partenaires certifiés dès l'activation officielle."
                        )
                        HorizontalDivider(color = BorderDark)
                        GiftCardGuaranteeRow(
                            icon = Icons.Default.Lock,
                            title = "Aucun débit anticipé",
                            subtitle = "Vos soldes USD, HTG et USDT restent intacts et disponibles."
                        )
                    }
                }
            }

            item {
                OnePrimary3dButton(
                    text = "Retour à l'accueil",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    variant = OneButtonVariant.ELECTRIC_PRIMARY,
                    onClick = { walletViewModel.navigateTo(AppScreen.HOME) },
                    testTag = "gift_card_home_button"
                )
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun GiftCardEmptyStateCard(
    title: String,
    description: String,
    icon: ImageVector
) {
    CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(22.dp))
            }
            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
                text = description,
                color = TextMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun GiftCardGuaranteeRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(SurfaceElevated)
                .border(1.dp, BorderDark, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NeonCyan,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
    }
}
