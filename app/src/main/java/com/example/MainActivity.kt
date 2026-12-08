package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FirestoreWalletRepository
import com.example.data.OneFinanceRepository
import com.example.data.ReferralCodeHelper
import com.example.data.SupabaseBackend
import com.example.model.AppScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.PendingOnboardingProfile
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.pendingProfileFromSignupMetadata
import com.example.ui.components.CryptoBottomNavBar
import com.example.ui.components.TranzakPaymentOverlay
import com.example.ui.components.OneOperationFeedbackBanner
import com.example.ui.screens.AccountWalletScreen
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.CryptoWalletScreen
import com.example.ui.screens.DepositScreen
import com.example.ui.screens.GiftCardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OneCardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QrPayScreen
import com.example.ui.screens.ReceiveScreen
import com.example.ui.screens.ReferralCashbackScreen
import com.example.ui.screens.SendScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TransferScreen
import com.example.ui.screens.WithdrawScreen
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.OneFinanceViewModel
import com.example.viewmodel.WalletViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import android.util.Log

class MainActivity : FragmentActivity() {

    private var deepLinkReferralState = mutableStateOf("")
    private var deepLinkTranzakTxIdState = mutableStateOf("")

    private fun extractDeepLinkReferral(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "onewallet" && data.host == "tranzak") {
            val txId = data.getQueryParameter("transaction_id").orEmpty().trim()
            if (txId.isNotBlank()) {
                deepLinkTranzakTxIdState.value = txId
            }
            return
        }
        val rawParam = data.getQueryParameter("ref") ?: data.toString()
        val parsed = ReferralCodeHelper.extractReferralCode(rawParam)
        if (ReferralCodeHelper.isValidCodeFormat(parsed)) {
            deepLinkReferralState.value = parsed
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLinkReferral(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractDeepLinkReferral(intent)

        setContent {
            MyApplicationTheme {
                val context = LocalContext.current
                val backend = remember(context) { SupabaseBackend.get(context) }
                val currentUser by backend.currentUser.collectAsStateWithLifecycle()
                var showSplash by rememberSaveable { mutableStateOf(true) }
                var autoSignInAttempted by rememberSaveable { mutableStateOf(false) }
                var isAttemptingAutoSignIn by remember { mutableStateOf(false) }
                var pendingOnboardingProfile by remember { mutableStateOf<PendingOnboardingProfile?>(null) }
                val incomingRefCode by deepLinkReferralState
                val incomingTranzakTxId by deepLinkTranzakTxIdState

                LaunchedEffect(backend) {
                    try {
                        backend.restoreSession()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Toast.makeText(
                            context,
                            error.localizedMessage ?: "Impossible de restaurer la session Supabase.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                LaunchedEffect(showSplash, currentUser) {
                    if (!showSplash && currentUser == null && !autoSignInAttempted) {
                        autoSignInAttempted = true
                        isAttemptingAutoSignIn = true
                        attemptAutoSignIn(context)
                        isAttemptingAutoSignIn = false
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BackgroundDark)
                ) {
                    Crossfade(
                        targetState = showSplash,
                        animationSpec = tween(durationMillis = 420),
                        label = "splash_to_app_crossfade"
                    ) { isSplashVisible ->
                        if (isSplashVisible) {
                            SplashScreen(
                                onSplashFinished = { showSplash = false }
                            )
                        } else if (isAttemptingAutoSignIn && currentUser == null) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = NeonCyan)
                            }
                        } else {
                            val user = currentUser
                            if (user == null) {
                                AuthScreen(
                                    initialReferralCode = incomingRefCode,
                                    onPendingProfilePrepared = { pendingOnboardingProfile = it },
                                    onAuthSuccess = {}
                                )
                            } else {
                                key(user.id) {
                                    val walletViewModel: WalletViewModel = viewModel(
                                        key = user.id,
                                        factory = viewModelFactory {
                                            initializer {
                                                val app = checkNotNull(this[APPLICATION_KEY])
                                                WalletViewModel(
                                                    FirestoreWalletRepository(SupabaseBackend.get(app))
                                                )
                                            }
                                        }
                                    )
                                    val oneViewModel: OneFinanceViewModel = viewModel(
                                        key = user.id,
                                        factory = viewModelFactory {
                                            initializer {
                                                val app = checkNotNull(this[APPLICATION_KEY])
                                                OneFinanceViewModel(
                                                    OneFinanceRepository(SupabaseBackend.get(app))
                                                )
                                            }
                                        }
                                    )

                                    LaunchedEffect(
                                        user.id,
                                        user.displayName,
                                        user.email,
                                        user.emailVerified,
                                        user.phoneNumber,
                                        user.photoUrl
                                    ) {
                                        val resolvedName = user.displayName.orEmpty().ifBlank { "Utilisateur ONE" }
                                        val resolvedEmail = user.email.orEmpty()
                                        walletViewModel.connectUserSession(
                                            uid = user.id,
                                            displayName = resolvedName,
                                            email = resolvedEmail,
                                            emailVerified = user.emailVerified
                                        )
                                        // E-mail sign-ups keep their form fields in user_metadata
                                        // (they survive e-mail confirmation); they are applied once.
                                        val signupMetadataProfile = pendingProfileFromSignupMetadata(
                                            user.pendingSignupMetadata,
                                            resolvedEmail
                                        )
                                        val pendingToApply = pendingOnboardingProfile ?: signupMetadataProfile
                                        pendingOnboardingProfile = null
                                        if (signupMetadataProfile != null) {
                                            launch {
                                                try {
                                                    backend.markSignupProfileApplied()
                                                } catch (error: CancellationException) {
                                                    throw error
                                                } catch (error: Exception) {
                                                    Log.w("MainActivity", "Unable to clear sign-up metadata flag", error)
                                                }
                                            }
                                        }
                                        oneViewModel.connectSession(
                                            uid = user.id,
                                            displayName = resolvedName,
                                            email = resolvedEmail,
                                            emailVerified = user.emailVerified,
                                            phoneNumber = user.phoneNumber.orEmpty(),
                                            photoUrl = user.photoUrl,
                                            pendingProfile = pendingToApply
                                        )
                                    }

                                    LaunchedEffect(incomingRefCode) {
                                        if (incomingRefCode.isNotBlank()) {
                                            oneViewModel.setPendingDeepLinkReferralCode(incomingRefCode)
                                            walletViewModel.navigateTo(AppScreen.REFERRAL_CASHBACK)
                                        }
                                    }

                                    LaunchedEffect(incomingTranzakTxId) {
                                        if (incomingTranzakTxId.isNotBlank()) {
                                            walletViewModel.navigateTo(AppScreen.DEPOSIT)
                                            oneViewModel.handleTranzakReturnDeepLink(incomingTranzakTxId)
                                            deepLinkTranzakTxIdState.value = ""
                                        }
                                    }

                                    WalletApp(
                                        viewModel = walletViewModel,
                                        oneViewModel = oneViewModel,
                                        initialReferralCode = incomingRefCode
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WalletApp(
    viewModel: WalletViewModel,
    oneViewModel: OneFinanceViewModel,
    initialReferralCode: String = ""
) {
    val currentScreen by viewModel.currentScreen.collectAsState()
    val userNotification by viewModel.userNotification.collectAsState()
    val actionMessage by oneViewModel.actionMessage.collectAsState()
    val actionError by oneViewModel.actionError.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(userNotification) {
        userNotification?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearNotification()
        }
    }

    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            oneViewModel.clearFeedback()
        }
    }

    LaunchedEffect(actionError) {
        actionError?.let { err ->
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            oneViewModel.clearFeedback()
        }
    }

    if (currentScreen != AppScreen.HOME) {
        BackHandler {
            when (currentScreen) {
                AppScreen.ADMIN_DASHBOARD,
                AppScreen.REFERRAL_CASHBACK -> viewModel.navigateTo(AppScreen.PROFILE)
                else -> viewModel.navigateTo(AppScreen.HOME)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                CryptoBottomNavBar(
                    currentScreen = currentScreen,
                    onNavigate = { screen -> viewModel.navigateTo(screen) }
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = ObsidianBlack
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .background(ObsidianBlack)
            ) {
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        (fadeIn() + slideInHorizontally { width -> if (targetState.ordinal > initialState.ordinal) width / 4 else -width / 4 })
                            .togetherWith(fadeOut() + slideOutHorizontally { width -> if (targetState.ordinal > initialState.ordinal) -width / 4 else width / 4 })
                    },
                    label = "screen_transition"
                ) { targetScreen ->
                    when (targetScreen) {
                        AppScreen.HOME -> HomeScreen(viewModel = viewModel, oneViewModel = oneViewModel)
                        AppScreen.GIFT_CARDS -> GiftCardScreen(walletViewModel = viewModel)
                        AppScreen.WALLET -> AccountWalletScreen(walletViewModel = viewModel, oneViewModel = oneViewModel)
                        AppScreen.ACTIVITY -> ActivityScreen(viewModel = viewModel, oneViewModel = oneViewModel)
                        AppScreen.PROFILE -> ProfileScreen(viewModel = viewModel, oneViewModel = oneViewModel)

                        AppScreen.DEPOSIT -> DepositScreen(walletViewModel = viewModel, oneViewModel = oneViewModel)
                        AppScreen.WITHDRAW -> WithdrawScreen(walletViewModel = viewModel, oneViewModel = oneViewModel)
                        AppScreen.TRANSFER -> TransferScreen(walletViewModel = viewModel, oneViewModel = oneViewModel)
                        AppScreen.QR_PAY -> QrPayScreen(walletViewModel = viewModel, oneViewModel = oneViewModel)
                        AppScreen.VIRTUAL_CARD -> OneCardScreen(walletViewModel = viewModel, oneViewModel = oneViewModel)
                        AppScreen.CRYPTO_WALLET -> CryptoWalletScreen(walletViewModel = viewModel, oneViewModel = oneViewModel)

                        AppScreen.SEND -> SendScreen(viewModel = viewModel)
                        AppScreen.RECEIVE -> ReceiveScreen(viewModel = viewModel, oneViewModel = oneViewModel)
                        AppScreen.ADMIN_DASHBOARD -> AdminDashboardScreen(viewModel = viewModel, oneViewModel = oneViewModel)
                        AppScreen.NOTIFICATIONS -> NotificationsScreen(viewModel = viewModel)
                        AppScreen.REFERRAL_CASHBACK -> ReferralCashbackScreen(
                            walletViewModel = viewModel,
                            oneViewModel = oneViewModel,
                            initialReferralCode = initialReferralCode
                        )
                    }
                }

                OneOperationFeedbackBanner(
                    successMessage = actionMessage ?: userNotification,
                    errorMessage = actionError,
                    onDismiss = {
                        oneViewModel.clearFeedback()
                        viewModel.clearNotification()
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 600.dp)
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }

        // In-app MonCash / NatCash / card page, above every screen and the nav bar
        TranzakPaymentOverlay(oneViewModel = oneViewModel)
    }
}
