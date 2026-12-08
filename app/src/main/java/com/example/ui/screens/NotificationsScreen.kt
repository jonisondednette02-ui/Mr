package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowCircleUp
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppScreen
import com.example.model.WalletNotification
import com.example.ui.theme.BorderDark
import com.example.ui.theme.ColorBnb
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.WalletViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun NotificationsScreen(
    viewModel: WalletViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateTo(AppScreen.HOME)
    }
    val notifications by viewModel.notifications.collectAsState()
    var filterMode by remember { mutableStateOf("Toutes") }

    val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
    val hasRead = remember(notifications) { notifications.any { it.isRead } }
    val visibleNotifications = remember(notifications, filterMode) {
        if (filterMode == "Non lues") notifications.filter { !it.isRead } else notifications
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF131317))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.navigateTo(AppScreen.HOME) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Retour",
                        tint = TextPrimary
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notifications",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 20.sp
                        )
                    )
                    if (unreadCount > 0) {
                        Text(
                            text = "$unreadCount non lue(s)",
                            color = NeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (unreadCount > 0) {
                    TextButton(
                        onClick = { viewModel.markAllNotificationsRead() },
                        modifier = Modifier.testTag("mark_all_read_button")
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tout lire", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (hasRead) {
                    TextButton(
                        onClick = { viewModel.clearReadNotifications() },
                        modifier = Modifier.testTag("clear_read_notifications_button")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Effacer lues", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }

            if (notifications.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("Toutes", "Non lues").forEach { tab ->
                        val selected = filterMode == tab
                        val countLabel = if (tab == "Non lues") "Non lues ($unreadCount)" else "Toutes (${notifications.size})"
                        FilterChip(
                            selected = selected,
                            onClick = { filterMode = tab },
                            label = {
                                Text(
                                    text = countLabel,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.18f),
                                selectedLabelColor = NeonCyan,
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = if (selected) NeonCyan else BorderDark
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (visibleNotifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsNone,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (filterMode == "Non lues") "Aucune notification non lue" else "Aucune notification pour le moment",
                            color = TextSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Vos alertes de dépôts, retraits, transferts, parrainages et sécurité apparaîtront ici.",
                            color = TextSecondary.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleNotifications, key = { it.id }) { notif ->
                        NotificationItemCard(
                            notification = notif,
                            onDelete = { viewModel.deleteNotification(notif.id) },
                            onClick = {
                                if (!notif.isRead) {
                                    viewModel.markNotificationRead(notif.id)
                                }
                                when {
                                    notif.type.startsWith("DEPOSIT") -> viewModel.navigateTo(AppScreen.DEPOSIT)
                                    notif.type.startsWith("WITHDRAWAL") -> viewModel.navigateTo(AppScreen.WITHDRAW)
                                    notif.type.startsWith("TRANSFER") -> viewModel.navigateTo(AppScreen.TRANSFER)
                                    notif.type.startsWith("REFERRAL") ||
                                        notif.type == "POINTS_AWARDED" ||
                                        notif.type == "CASHBACK_CONVERTED" -> viewModel.navigateTo(AppScreen.REFERRAL_CASHBACK)
                                    notif.type == "CARD_STATUS" -> viewModel.navigateTo(AppScreen.VIRTUAL_CARD)
                                    notif.type == "KYC_UPDATE" || notif.type == "SECURITY_ALERT" -> viewModel.navigateTo(AppScreen.PROFILE)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationItemCard(
    notification: WalletNotification,
    onDelete: () -> Unit = {},
    onClick: () -> Unit
) {
    val (icon, iconColor) = when {
        notification.type == "DEPOSIT_CONFIRMED" ||
            notification.type == "WITHDRAWAL_COMPLETED" ||
            notification.type == "CASHBACK_CONVERTED" ->
            Pair(Icons.Default.CheckCircle, CryptoGreen)
        notification.type == "DEPOSIT_PENDING" ->
            Pair(Icons.Default.AddCircleOutline, NeonCyan)
        notification.type == "WITHDRAWAL_PENDING" ->
            Pair(Icons.Default.ArrowCircleUp, ColorBnb)
        notification.type.endsWith("REJECTED") || notification.type == "TRANSFER_FAILED" ->
            Pair(Icons.Default.ErrorOutline, CryptoRed)
        notification.type == "SECURITY_ALERT" ->
            Pair(Icons.Default.Warning, CryptoRed)
        notification.type.startsWith("REFERRAL") || notification.type == "POINTS_AWARDED" ->
            Pair(Icons.Default.CardGiftcard, NeonCyan)
        notification.type.startsWith("TRANSFER") ->
            Pair(Icons.AutoMirrored.Filled.Send, ElectricViolet)
        notification.type == "CARD_STATUS" ->
            Pair(Icons.Default.CreditCard, ColorBnb)
        notification.type == "KYC_UPDATE" ->
            Pair(Icons.Default.VerifiedUser, NeonCyan)
        else -> Pair(Icons.Default.NotificationsNone, TextPrimary)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (!notification.isRead) SurfaceElevated else SurfaceCard,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (!notification.isRead) NeonCyan.copy(alpha = 0.45f) else BorderDark
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!notification.isRead) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(NeonCyan)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = notification.title,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formatNotificationTime(notification.timestamp),
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = notification.body,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Supprimer la notification",
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun formatNotificationTime(timestamp: Long): String {
    val nowCal = Calendar.getInstance()
    val targetCal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameYear = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)
    val dayDiff = nowCal.get(Calendar.DAY_OF_YEAR) - targetCal.get(Calendar.DAY_OF_YEAR)
    val timePart = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(timestamp))
    return when {
        sameYear && dayDiff == 0 -> "Aujourd'hui • $timePart"
        sameYear && dayDiff == 1 -> "Hier • $timePart"
        else -> SimpleDateFormat("dd MMM • HH:mm", Locale.FRANCE).format(Date(timestamp))
    }
}
