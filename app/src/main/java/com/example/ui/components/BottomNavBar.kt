package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppScreen
import androidx.compose.material.icons.outlined.QrCodeScanner
import com.example.ui.theme.HeroElectricBlue
import com.example.ui.theme.HeroVioletTop
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

sealed class NavItem(
    val screen: AppScreen,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    object Home : NavItem(AppScreen.HOME, "Accueil", Icons.Filled.Home, Icons.Outlined.Home, "nav_home")
    object GiftCard : NavItem(AppScreen.GIFT_CARDS, "Cadeaux", Icons.Filled.CardGiftcard, Icons.Outlined.CardGiftcard, "nav_gift_card")
    object Activity : NavItem(AppScreen.ACTIVITY, "Transactions", Icons.Filled.History, Icons.Outlined.History, "nav_activity")
    object Profile : NavItem(AppScreen.PROFILE, "Profil", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
}

@Composable
fun CryptoBottomNavBar(
    currentScreen: AppScreen,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val leftItems = listOf(NavItem.Home, NavItem.Activity)
    val rightItems = listOf(NavItem.GiftCard, NavItem.Profile)
    val barShape = RoundedCornerShape(30.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.92f), ObsidianBlack)
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .shadow(elevation = 16.dp, shape = barShape, ambientColor = Color.Black, spotColor = Color.Black),
            color = ObsidianSurface,
            shape = barShape
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                leftItems.forEach { item ->
                    BottomNavEntry(item, isNavItemSelected(item, currentScreen), onNavigate, Modifier.weight(1f))
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val scanSource = remember { MutableInteractionSource() }
                    val scanPressed by scanSource.collectIsPressedAsState()
                    val scanScale by animateFloatAsState(
                        targetValue = if (scanPressed) 0.92f else 1f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
                        label = "scan_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .graphicsLayer {
                                scaleX = scanScale
                                scaleY = scanScale
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(HeroVioletTop, HeroElectricBlue))
                            )
                            .clickable(
                                interactionSource = scanSource,
                                indication = ripple(bounded = true, color = Color.White),
                                role = Role.Button,
                                onClick = { onNavigate(AppScreen.QR_PAY) }
                            )
                            .testTag("nav_scan_pay"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCodeScanner,
                            contentDescription = "Scanner pour payer",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                rightItems.forEach { item ->
                    BottomNavEntry(item, isNavItemSelected(item, currentScreen), onNavigate, Modifier.weight(1f))
                }
            }
        }
    }
}

private fun isNavItemSelected(item: NavItem, currentScreen: AppScreen): Boolean = when (item.screen) {
    AppScreen.HOME -> currentScreen in listOf(
        AppScreen.HOME,
        AppScreen.WALLET,
        AppScreen.SEND,
        AppScreen.RECEIVE,
        AppScreen.NOTIFICATIONS,
        AppScreen.DEPOSIT,
        AppScreen.WITHDRAW,
        AppScreen.TRANSFER,
        AppScreen.VIRTUAL_CARD,
        AppScreen.CRYPTO_WALLET
    )
    AppScreen.PROFILE -> currentScreen in listOf(
        AppScreen.PROFILE,
        AppScreen.ADMIN_DASHBOARD,
        AppScreen.REFERRAL_CASHBACK
    )
    else -> currentScreen == item.screen
}

@Composable
private fun BottomNavEntry(
    item: NavItem,
    isSelected: Boolean,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val tint by animateColorAsState(
        targetValue = if (isSelected) TextPrimary else TextMuted,
        animationSpec = if (reducedMotion) tween(0) else tween(180),
        label = "nav_tint"
    )
    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.12f)),
                interactionSource = remember { MutableInteractionSource() },
                role = Role.Tab,
                onClick = { onNavigate(item.screen) }
            )
            .testTag(item.tag)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
            contentDescription = item.title,
            tint = if (isSelected) NeonCyan else tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = item.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = tint
            )
        )
    }
}
