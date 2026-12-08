package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import com.example.viewmodel.OneFinanceViewModel
import kotlinx.coroutines.delay
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import android.view.ViewGroup
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.ElectricBlueHighlight
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

/**
 * True when the page is Tranzak sending the payer back (our Edge Function's
 * return/cancel routes): the payment flow is over and the page can close.
 */
internal fun isTranzakReturnUrl(url: String?): Boolean {
    val path = runCatching { Uri.parse(url ?: return false).path }.getOrNull() ?: return false
    return path.contains("/api/tranzak/return") || path.contains("/api/tranzak/cancel")
}

/**
 * Full-screen, in-app payment page (MonCash, NatCash, card), drawn above the
 * whole app (not in a Dialog: Compose dialogs get no keyboard insets on
 * Android 15+, so the form would hide behind the keyboard). The page never
 * leaves the app; it closes once the server confirms the payment. Leaving the
 * page is never proof of payment: the server is always asked.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TranzakPaymentPage(
    url: String,
    title: String,
    onClose: () -> Unit,
    onReturnDetected: () -> Unit
) {
    val latestOnClose by rememberUpdatedState(onClose)
    val latestOnReturn by rememberUpdatedState(onReturnDetected)
    var progress by remember { mutableStateOf(0) }
    var currentHost by remember { mutableStateOf(Uri.parse(url).host.orEmpty()) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var returnHandled by remember { mutableStateOf(false) }

    fun handleReturn() {
        if (!returnHandled) {
            returnHandled = true
            latestOnReturn()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            // swallow taps so nothing underneath the page reacts
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        BackHandler {
            val view = webView
            if (view != null && view.canGoBack()) view.goBack() else latestOnClose()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundDark)
                // status bar, navigation bar and keyboard: the form (number,
                // PIN, Pay) always stays visible above the keyboard
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("tranzak_payment_webview")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceDark)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = { latestOnClose() },
                    modifier = Modifier.testTag("tranzak_webview_close")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Fermer le paiement", tint = TextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = CryptoGreen,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text(
                            text = currentHost,
                            color = TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = ElectricBlueHighlight,
                    trackColor = Color.Transparent
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            // AndroidView defaults to WRAP_CONTENT, which makes Chromium use a
                            // 0px layout viewport (100vh = 0): vertically-centred pages such as
                            // MonCash's form are then pushed off the top and cannot scroll.
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webChromeClient = object : android.webkit.WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val target = request?.url ?: return false
                                    if (isTranzakReturnUrl(target.toString())) {
                                        handleReturn()
                                        return true
                                    }
                                    return when (target.scheme?.lowercase()) {
                                        "https" -> false
                                        "http" -> true // never load an unencrypted payment page
                                        else -> {
                                            // tel:, intent:, wallet app links: hand them to the
                                            // matching app; nothing opens a browser.
                                            try {
                                                val intent = if (target.scheme.equals("intent", true)) {
                                                    Intent.parseUri(target.toString(), Intent.URI_INTENT_SCHEME).apply {
                                                        addCategory(Intent.CATEGORY_BROWSABLE)
                                                        component = null
                                                        selector = null
                                                    }
                                                } else {
                                                    Intent(Intent.ACTION_VIEW, target)
                                                }
                                                context.startActivity(intent)
                                            } catch (_: ActivityNotFoundException) {
                                            } catch (_: Exception) {
                                            }
                                            true
                                        }
                                    }
                                }

                                override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                                    pageUrl?.let { currentHost = Uri.parse(it).host.orEmpty() }
                                    if (isTranzakReturnUrl(pageUrl)) handleReturn()
                                }
                            }
                            loadUrl(url)
                            webView = this
                        }
                    }
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                destroy()
            }
            webView = null
        }
    }
}

private val PAGE_FINAL_STATUSES = setOf("completed", "failed", "cancelled", "declined", "refunded")
private const val PAGE_POLL_INTERVAL_MS = 4_000L

/**
 * Shows the payment page while [OneFinanceViewModel.tranzakPaymentPageUrl] is
 * set, asks the server every few seconds, and closes it automatically as soon
 * as the server reports a final outcome.
 */
@Composable
fun TranzakPaymentOverlay(oneViewModel: OneFinanceViewModel) {
    val pageUrl by oneViewModel.tranzakPaymentPageUrl.collectAsState()
    val session by oneViewModel.activeTranzakSession.collectAsState()
    val url = pageUrl ?: return
    val pendingTxId = session?.transactionId.orEmpty()

    val closeAndVerify: () -> Unit = {
        oneViewModel.closeTranzakPaymentPage()
        if (pendingTxId.isNotBlank()) {
            oneViewModel.verifyTranzakDeposit(pendingTxId, forceProviderVerify = true)
        }
    }

    LaunchedEffect(url, pendingTxId) {
        if (pendingTxId.isBlank()) return@LaunchedEffect
        var tick = 0
        while (true) {
            delay(PAGE_POLL_INTERVAL_MS)
            tick += 1
            runCatching {
                oneViewModel.pollTranzakDeposit(pendingTxId, forceProviderVerify = tick % 3 == 0)
            }
        }
    }

    val sessionDone = session?.let {
        it.transactionId == pendingTxId &&
            (it.credited || it.status.lowercase() in PAGE_FINAL_STATUSES)
    } == true
    LaunchedEffect(sessionDone) {
        if (sessionDone) {
            delay(1200) // let the payer see the provider's confirmation
            oneViewModel.closeTranzakPaymentPage()
        }
    }

    key(url) {
        TranzakPaymentPage(
            url = url,
            title = "Paiement " + when (session?.paymentMethod?.lowercase()) {
                "natcash" -> "NatCash"
                "card" -> "par carte"
                else -> "MonCash"
            },
            onClose = closeAndVerify,
            onReturnDetected = closeAndVerify
        )
    }
}
