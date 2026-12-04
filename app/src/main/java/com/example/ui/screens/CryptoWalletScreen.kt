package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FinancialCalculator
import com.example.model.AppScreen
import com.example.ui.components.AssetIconBadge
import com.example.ui.components.CryptoGlassCard
import com.example.ui.components.One3dIconButton
import com.example.ui.components.OneButtonVariant
import com.example.ui.components.OnePrimary3dButton
import com.example.ui.components.QrCodeCanvas
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BorderDark
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.CryptoRed
import com.example.ui.theme.DeepBlueFoundation
import com.example.ui.theme.ElectricBlueHighlight
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OneFinanceViewModel
import com.example.viewmodel.WalletViewModel

@Composable
fun CryptoWalletScreen(
    walletViewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        walletViewModel.navigateTo(AppScreen.HOME)
    }

    val context = LocalContext.current
    val assets by walletViewModel.assets.collectAsState()
    val totalBalanceUsd by walletViewModel.totalBalanceUsd.collectAsState()
    val profile by oneViewModel.userProfile.collectAsState()

    val evmAddress = remember(profile.walletAddress, profile.userId) {
        profile.walletAddress.ifBlank {
            if (profile.userId.isNotBlank()) FinancialCalculator.deriveEvmAddress(profile.userId) else ""
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DeepBlueFoundation),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                    size = 48.dp,
                    testTag = "crypto_wallet_back_button"
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ONE WALLET • PORTEFEUILLE CRYPTO",
                        color = ElectricBlueHighlight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        letterSpacing = 1.1.sp
                    )
                    Text(
                        text = "Portefeuille Crypto",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }
            }
        }

        // Total Crypto Balance & Quick Actions
        item {
            CryptoGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = NeonCyan.copy(alpha = 0.45f),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Valeur totale du portefeuille crypto", color = TextSecondary, fontSize = 12.sp)
                    Text(
                        text = "$${"%,.2f".format(totalBalanceUsd)} USD",
                        color = TextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 28.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OnePrimary3dButton(
                            text = "Envoyer",
                            icon = Icons.AutoMirrored.Filled.Send,
                            variant = OneButtonVariant.LUMINOUS_BLUE,
                            onClick = { walletViewModel.navigateTo(AppScreen.SEND) },
                            height = 50.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "crypto_wallet_send_button"
                        )
                        OnePrimary3dButton(
                            text = "Recevoir",
                            icon = Icons.Default.QrCode2,
                            variant = OneButtonVariant.GLASS_SECONDARY,
                            onClick = { walletViewModel.navigateTo(AppScreen.RECEIVE) },
                            height = 50.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "crypto_wallet_receive_button"
                        )
                    }
                }
            }
        }

        // EVM Address Card
        if (evmAddress.isNotBlank()) {
            item {
                CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Votre adresse réseau EVM",
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White
                        ) {
                            QrCodeCanvas(
                                content = "ethereum:$evmAddress",
                                size = 156.dp,
                                centerSymbol = "ONE",
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, BorderDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = evmAddress,
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                One3dIconButton(
                                    icon = Icons.Default.ContentCopy,
                                    contentDescription = "Copier l'adresse",
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Adresse EVM", evmAddress))
                                        Toast.makeText(context, "Adresse copiée", Toast.LENGTH_SHORT).show()
                                    },
                                    size = 48.dp,
                                    tint = ElectricBlueHighlight,
                                    testTag = "crypto_wallet_copy_button"
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Actifs suivis",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }

        if (assets.isEmpty()) {
            item {
                Text("Aucun actif configuré.", color = TextMuted, fontSize = 13.sp)
            }
        } else {
            items(assets, key = { it.symbol }) { asset ->
                CryptoGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            AssetIconBadge(symbol = asset.symbol, size = 38.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${asset.name} (${asset.symbol})",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = asset.network,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${"%.4f".format(asset.balance)} ${asset.symbol}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            val changeColor = if (asset.change24hPercent >= 0) CryptoGreen else CryptoRed
                            Text(
                                text = "$${"%,.2f".format(asset.currentPriceUsd)} (${if (asset.change24hPercent >= 0) "+" else ""}${"%.2f".format(asset.change24hPercent)}%)",
                                color = changeColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
    }
}
