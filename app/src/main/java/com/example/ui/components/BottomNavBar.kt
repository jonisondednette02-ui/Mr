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
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueCore
import com.example.ui.theme.ElectricBlueHighlight
import com.example.ui.theme.HeroElectricBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted

sealed class NavItem(
    val screen: AppScreen,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    object Home : NavItem(AppScreen.HOME, "Accueil", Icons.Filled.Home, Icons.Outlined.Home, "nav_home")
    object GiftCard : NavItem(AppScreen.GIFT_CARDS, "Carte cadeau", Icons.Filled.CardGiftcard, Icons.Outlined.CardGiftcard, "nav_gift_card")
    object Activity : NavItem(AppScreen.ACTIVITY, "Transactions", Icons.Filled.History, Icons.Outlined.History, "nav_activity")
    object Profile : NavItem(AppScreen.PROFILE, "Profil", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
}

@Composable
fun CryptoBottomNavBar(
    currentScreen: AppScreen,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val items = listOf(
        NavItem.Home,
        NavItem.GiftCard,
        NavItem.Activity,
        NavItem.Profile
    )

    val barShape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.88f), ObsidianBlack)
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
                .shadow(
                    elevation = 20.dp,
                    shape = barShape,
                    ambientColor = Color(0x99000000),
                    spotColor = HeroElectricBlue.copy(alpha = 0.35f)
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f))
                    ),
                    shape = barShape
                ),
            color = Color(0xEC0C0E16),
            shape = barShape
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val isSelected = when (item.screen) {
                        AppScreen.HOME -> currentScreen in listOf(
                            AppScreen.HOME,
                            AppScreen.WALLET,
                            AppScreen.SEND,
                            AppScreen.RECEIVE,
                            AppScreen.NOTIFICATIONS,
                            AppScreen.DEPOSIT,
                            AppScreen.WITHDRAW,
                            AppScreen.TRANSFER,
                            AppScreen.QR_PAY,
                            AppScreen.VIRTUAL_CARD,
                            AppScreen.CRYPTO_WALLET
                        )
                        AppScreen.GIFT_CARDS -> currentScreen == AppScreen.GIFT_CARDS
                        AppScreen.ACTIVITY -> currentScreen == AppScreen.ACTIVITY
                        AppScreen.PROFILE -> currentScreen in listOf(
                            AppScreen.PROFILE,
                            AppScreen.ADMIN_DASHBOARD,
                            AppScreen.REFERRAL_CASHBACK
                        )
                        else -> currentScreen == item.screen
                    }

                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val isHovered by interactionSource.collectIsHoveredAsState()

                    val tint by animateColorAsState(
                        targetValue = when {
                            isSelected -> Color.White
                            isHovered -> Color.White.copy(alpha = 0.85f)
                            else -> TextMuted
                        },
                        animationSpec = if (reducedMotion) tween(0) else tween(180),
                        label = "nav_tint"
                    )
                    val itemScale by animateFloatAsState(
                        targetValue = when {
                            reducedMotion -> 1f
                            isPressed -> 0.93f
                            isSelected -> 1.03f
                            isHovered -> 1.02f
                            else -> 1f
                        },
                        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                        label = "nav_scale"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            }
                            .clip(RoundedCornerShape(20.dp))
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    ElectricBlueCore.copy(alpha = 0.28f),
                                                    HeroElectricBlue.copy(alpha = 0.14f)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.dp,
                                            brush = Brush.linearGradient(
                                                listOf(
                                                    ElectricBlueHighlight.copy(alpha = 0.50f),
                                                    Color.White.copy(alpha = 0.12f)
                                                )
                                            ),
                                            shape = RoundedCornerShape(20.dp)
                                        )
                                } else {
                                    Modifier
                                }
                            )
                            .hoverable(interactionSource = interactionSource)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true, color = ElectricBlueBright),
                                role = Role.Tab,
                                onClick = { onNavigate(item.screen) }
                            )
                            .testTag(item.tag)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.title,
                            tint = if (isSelected) ElectricBlueHighlight else tint,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = item.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = tint
                            )
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(width = 16.dp, height = 3.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(listOf(ElectricBlueCore, ElectricBlueHighlight))
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}
