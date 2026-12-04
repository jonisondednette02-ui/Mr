package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OneAppLanguage
import com.example.data.OneAppPreferences
import com.example.model.FiatWalletBalance
import com.example.model.KycStatus
import com.example.model.OneUserProfile
import com.example.model.SecurityLogEntry
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun KycRemainingStepsCard(
    emailVerified: Boolean,
    hasPhone: Boolean,
    hasPin: Boolean,
    hasSubmission: Boolean,
    kycStatus: KycStatus
) {
    if (kycStatus == KycStatus.VERIFIED) return
    val steps = listOf(
        "Adresse e-mail vérifiée" to emailVerified,
        "Numéro de téléphone renseigné" to hasPhone,
        "Code PIN de sécurité configuré" to hasPin,
        "Dossier d'identité soumis (CNI / Passeport / Permis)" to hasSubmission
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, BorderDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                text = "Étapes restantes pour la vérification complète",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
            steps.forEach { (label, completed) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (completed) CryptoGreen else ColorBnb,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        color = if (completed) TextSecondary else TextPrimary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
fun SecurityLogsDialog(
    logs: List<SecurityLogEntry>,
    onDismiss: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        icon = { Icon(Icons.Default.Security, contentDescription = null, tint = NeonCyan) },
        title = { Text("Alertes & journal de sécurité", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (logs.isEmpty()) {
                    Text(
                        text = "Aucune alerte de sécurité récente enregistrée sur ce compte.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                } else {
                    logs.take(25).forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceCard,
                            border = BorderStroke(1.dp, BorderDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = entry.eventType.ifBlank { "SÉCURITÉ" },
                                        color = NeonCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = sdf.format(Date(entry.timestamp)),
                                        color = TextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                                Text(
                                    text = entry.description,
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Fermer", color = BackgroundDark, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun ConnectedDevicesDialog(
    profile: OneUserProfile,
    onRefreshSession: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
    val currentUser = remember { Firebase.auth.currentUser }
    val deviceModel = remember {
        "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
    }
    val providers = remember(currentUser) {
        currentUser?.providerData
            ?.mapNotNull { it.providerId }
            ?.filter { it != "firebase" }
            ?.joinToString(", ")
            ?.ifBlank { "Firebase Auth" } ?: "Session active"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        icon = { Icon(Icons.Default.Devices, contentDescription = null, tint = NeonCyan) },
        title = { Text("Appareil & session active", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, CryptoGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("Appareil actuel", color = CryptoGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        DetailRow("Modèle", deviceModel)
                        DetailRow("Fournisseur", providers)
                        if (profile.lastLoginAt > 0L) {
                            DetailRow("Dernière connexion", sdf.format(Date(profile.lastLoginAt)))
                        }
                    }
                }
                Text(
                    text = "Par mesure de sécurité, si vous soupçonnez un accès non autorisé, modifiez votre code PIN et fermez votre session.",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onRefreshSession,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Actualiser la session", color = BackgroundDark, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onSignOut) {
                    Text("Déconnecter", color = CryptoRed)
                }
                TextButton(onClick = onDismiss) {
                    Text("Fermer", color = TextSecondary)
                }
            }
        }
    )
}

@Composable
fun PreferencesSectionCard(
    prefs: OneAppPreferences,
    onLanguageSelected: (OneAppLanguage) -> Unit,
    onToggleNotifyTx: (Boolean) -> Unit,
    onToggleNotifySec: (Boolean) -> Unit,
    onToggleNotifyUpdates: (Boolean) -> Unit,
    onToggleHideBalance: (Boolean) -> Unit,
    onToggleHideSensitive: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_preferences_section"),
        shape = RoundedCornerShape(20.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, BorderDark.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(NeonCyan.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Préférences", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Langue, notifications et confidentialité", color = TextSecondary, fontSize = 12.sp)
                }
            }

            HorizontalDivider(color = BorderDark.copy(alpha = 0.5f), thickness = 0.8.dp)

            Text("Langue de l'application", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OneAppLanguage.entries.forEach { lang ->
                    val active = prefs.language == lang
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) NeonCyan.copy(alpha = 0.18f) else SurfaceElevated,
                        border = BorderStroke(1.dp, if (active) NeonCyan else BorderDark),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onLanguageSelected(lang) }
                            .testTag("profile_lang_${lang.code}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                text = lang.label,
                                color = if (active) NeonCyan else TextPrimary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = BorderDark.copy(alpha = 0.5f), thickness = 0.8.dp)

            SettingToggleRow(
                icon = Icons.Default.Notifications,
                title = "Alertes de transactions",
                subtitle = "Dépôts, retraits et transferts reçus",
                checked = prefs.notifyTransactions,
                onCheckedChange = onToggleNotifyTx
            )
            SettingToggleRow(
                icon = Icons.Default.Security,
                title = "Alertes de sécurité",
                subtitle = "Connexions, modification du PIN et vérifications",
                checked = prefs.notifySecurityAlerts,
                onCheckedChange = onToggleNotifySec
            )
            SettingToggleRow(
                icon = Icons.Default.Notifications,
                title = "Nouveautés ONE WALLET",
                subtitle = "Cartes virtuelles et offres partenaires",
                checked = prefs.notifyProductUpdates,
                onCheckedChange = onToggleNotifyUpdates
            )

            HorizontalDivider(color = BorderDark.copy(alpha = 0.5f), thickness = 0.8.dp)

            SettingToggleRow(
                icon = Icons.Default.VisibilityOff,
                title = "Masquer le solde à l'ouverture",
                subtitle = "Cache automatiquement vos soldes sur l'accueil",
                checked = prefs.hideBalanceByDefault,
                onCheckedChange = onToggleHideBalance
            )
            SettingToggleRow(
                icon = Icons.Default.PrivacyTip,
                title = "Mode confidentialité renforcée",
                subtitle = "Limiter l'affichage des montants sensibles",
                checked = prefs.hideSensitiveDetailsInLists,
                onCheckedChange = onToggleHideSensitive
            )
        }
    }
}

@Composable
fun AssistanceSectionCard(
    onOpenHelpCenter: () -> Unit,
    onOpenFaq: () -> Unit,
    onContactSupport: () -> Unit,
    onOpenClaims: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_assistance_section"),
        shape = RoundedCornerShape(20.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, BorderDark.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(NeonCyan.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Assistance & Conformité", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Aide, réclamations et documents légaux", color = TextSecondary, fontSize = 12.sp)
                }
            }

            HorizontalDivider(color = BorderDark.copy(alpha = 0.5f), thickness = 0.8.dp)

            AssistanceMenuRow(Icons.AutoMirrored.Filled.HelpOutline, "Centre d'aide", "Guides dépôts, retraits, QR & sécurité", onOpenHelpCenter, "support_help_center")
            AssistanceMenuRow(Icons.Default.Description, "FAQ — Questions fréquentes", "Réponses rapides aux questions courantes", onOpenFaq, "support_faq")
            AssistanceMenuRow(Icons.Default.Email, "Contacter le support", "support@onewallet.ht", onContactSupport, "support_contact")
            AssistanceMenuRow(Icons.Default.ReportProblem, "Réclamations", "Signaler un incident sur une opération", onOpenClaims, "support_claims")
            AssistanceMenuRow(Icons.Default.Description, "Conditions d'utilisation", "Règles du service ONE WALLET", onOpenTerms, "support_terms")
            AssistanceMenuRow(Icons.Default.PrivacyTip, "Politique de confidentialité", "Protection et chiffrement de vos données", onOpenPrivacyPolicy, "support_privacy")
        }
    }
}

@Composable
private fun AssistanceMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextMuted)
    }
}

@Composable
fun FaqOrInfoDialog(
    title: String,
    items: List<Pair<String, String>>,
    expandable: Boolean,
    onDismiss: () -> Unit
) {
    var expandedIndex by remember { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEachIndexed { idx, (head, body) ->
                    val isOpen = !expandable || expandedIndex == idx
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, BorderDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = expandable) {
                                expandedIndex = if (expandedIndex == idx) -1 else idx
                            }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(head, color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            AnimatedVisibility(visible = isOpen) {
                                Text(body, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Fermer", color = BackgroundDark, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun ClaimSupportDialog(
    userOneId: String,
    userEmail: String,
    context: Context,
    onDismiss: () -> Unit
) {
    val categories = listOf("Dépôt non crédité", "Retrait en attente", "Transfert / QR", "Compte & KYC")
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var referenceInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        icon = { Icon(Icons.Default.ReportProblem, contentDescription = null, tint = ColorBnb) },
        title = { Text("Déposer une réclamation", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Objet :", color = TextSecondary, fontSize = 12.sp)
                categories.forEach { cat ->
                    val active = selectedCategory == cat
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) NeonCyan.copy(alpha = 0.16f) else SurfaceCard,
                        border = BorderStroke(1.dp, if (active) NeonCyan else BorderDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedCategory = cat }
                    ) {
                        Text(
                            text = cat,
                            color = if (active) NeonCyan else TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = referenceInput,
                    onValueChange = { referenceInput = it },
                    label = { Text("Référence d'opération (facultatif)") },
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
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    label = { Text("Décrivez votre problème") },
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = BorderDark,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = messageInput.trim().length >= 8,
                onClick = {
                    val subject = Uri.encode("[Réclamation ONE] $selectedCategory (${referenceInput.ifBlank { userOneId }})")
                    val body = Uri.encode(
                        "Identifiant ONE : $userOneId\nEmail : $userEmail\nCatégorie : $selectedCategory\nRéférence : ${referenceInput.ifBlank { "Non précisée" }}\n\nDétails :\n${messageInput.trim()}"
                    )
                    openSupportEmail(context, subject, body)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Envoyer", color = BackgroundDark, fontWeight = FontWeight.Bold)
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
fun DeleteAccountDialog(
    wallets: List<FiatWalletBalance>,
    isDeleting: Boolean,
    errorMessage: String?,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val hasFunds = remember(wallets) {
        wallets.any { it.availableBalance > 0.01 || it.lockedBalance > 0.01 }
    }
    var acknowledged by remember { mutableStateOf(false) }
    var confirmationText by remember { mutableStateOf("") }
    val canDelete = acknowledged && confirmationText.trim().equals("SUPPRIMER", ignoreCase = true) && !isDeleting

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        containerColor = SurfaceDark,
        icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = CryptoRed) },
        title = { Text("Suppression sécurisée du compte", color = CryptoRed, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Cette action révoque définitivement votre accès ONE WALLET. Vos journaux d'audit financiers restent archivés selon la réglementation.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                if (hasFunds) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CryptoRed.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CryptoRed.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = CryptoRed, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Attention : vous avez encore un solde actif ou réservé. Retirez ou transférez vos fonds avant de supprimer votre compte.",
                                color = CryptoRed,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { acknowledged = !acknowledged }
                ) {
                    Checkbox(
                        checked = acknowledged,
                        onCheckedChange = { acknowledged = it },
                        colors = CheckboxDefaults.colors(checkedColor = CryptoRed)
                    )
                    Text(
                        text = "Je comprends que cette suppression est irréversible.",
                        color = TextPrimary,
                        fontSize = 12.sp
                    )
                }
                OutlinedTextField(
                    value = confirmationText,
                    onValueChange = { confirmationText = it },
                    label = { Text("Tapez SUPPRIMER pour confirmer") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CryptoRed,
                        unfocusedBorderColor = BorderDark,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_delete_confirm_input")
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, color = CryptoRed, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canDelete,
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = CryptoRed),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("profile_confirm_delete_account_button")
            ) {
                Text(if (isDeleting) "Suppression..." else "Supprimer", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !isDeleting, onClick = onDismiss) {
                Text("Annuler", color = TextSecondary)
            }
        }
    )
}

fun openSupportEmail(context: Context, encodedSubject: String? = null, encodedBody: String? = null) {
    val uriString = buildString {
        append("mailto:support@onewallet.ht")
        if (!encodedSubject.isNullOrBlank() || !encodedBody.isNullOrBlank()) {
            append("?")
            if (!encodedSubject.isNullOrBlank()) append("subject=$encodedSubject")
            if (!encodedSubject.isNullOrBlank() && !encodedBody.isNullOrBlank()) append("&")
            if (!encodedBody.isNullOrBlank()) append("body=$encodedBody")
        }
    }
    try {
        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(uriString)))
    } catch (_: Exception) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Support ONE WALLET", "support@onewallet.ht"))
        Toast.makeText(context, "Adresse support copiée : support@onewallet.ht", Toast.LENGTH_LONG).show()
    }
}
