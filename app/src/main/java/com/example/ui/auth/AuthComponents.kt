package com.example.ui.auth

import android.content.Context
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.example.data.SIGNUP_PENDING_METADATA_KEY
import com.example.data.SupabaseApiException
import com.example.data.SupabaseBackend
import com.example.model.OneCurrency
import com.example.ui.components.AssetIconBadge
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class OnboardingPromoMessage(
    val title: String,
    val description: String
)

const val ONBOARDING_MESSAGE_INTERVAL_MS = 4_000L

val ONBOARDING_PROMO_MESSAGES = listOf(
    OnboardingPromoMessage(
        title = "Your Money. Your Freedom.",
        description = "Gérez votre argent simplement, partout et à tout moment."
    ),
    OnboardingPromoMessage(
        title = "Money Made Simple.",
        description = "Votre portefeuille numérique, pensé pour vous."
    ),
    OnboardingPromoMessage(
        title = "Send Money. Stay Connected.",
        description = "Envoyez et recevez de l'argent facilement."
    ),
    OnboardingPromoMessage(
        title = "Your Money, Protected.",
        description = "Vos opérations méritent une protection optimale."
    )
)

private const val TAG_AUTH = "Auth"

/**
 * Silent One-Tap Google auto sign-in attempt using authorized Google accounts.
 */
suspend fun attemptAutoSignIn(context: Context): Boolean {
    val serverClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        .takeIf { it.isNotBlank() && !it.startsWith("YOUR_") }
        ?: return false
    val credentialManager = CredentialManager.create(context)
    val googleIdOption = GetGoogleIdOption.Builder()
        .setServerClientId(serverClientId)
        .setFilterByAuthorizedAccounts(true)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val result = credentialManager.getCredential(
            context = context,
            request = request
        )
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            SupabaseBackend.get(context).signInWithGoogleIdToken(googleIdTokenCredential.idToken)
            true
        } else {
            false
        }
    } catch (e: NoCredentialException) {
        Log.d(TAG_AUTH, "No authorized Google credentials cached for auto sign-in.")
        false
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG_AUTH, "Auto Google Sign-In cancelled: ${e.message}", e)
        false
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG_AUTH, "Auto Google Sign-In failed: ${e.message}", e)
        false
    }
}

/**
 * Explicit interactive Google Sign-In via Credential Manager + Supabase Auth.
 */
suspend fun onGoogleSignInClicked(context: Context): Result<Unit> {
    val credentialManager = CredentialManager.create(context)
    val serverClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        .takeIf { it.isNotBlank() && !it.startsWith("YOUR_") }
        ?: return Result.failure(
            IllegalStateException("Configurez GOOGLE_WEB_CLIENT_ID dans le fichier .env local.")
        )

    suspend fun requestCredential(request: GetCredentialRequest): Result<Unit> {
        val result = credentialManager.getCredential(
            context = context,
            request = request
        )
        val credential = result.credential
        return if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            SupabaseBackend.get(context).signInWithGoogleIdToken(googleIdTokenCredential.idToken)
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Type d'identifiant Google inattendu."))
        }
    }

    val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(
        serverClientId = serverClientId
    ).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInWithGoogleOption)
        .build()

    return try {
        requestCredential(primaryRequest)
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG_AUTH, "Google Sign-In cancelled or rejected by Play Services: ${e.message}", e)
        Result.failure(e)
    } catch (primaryNoCred: NoCredentialException) {
        Log.w(TAG_AUTH, "GetSignInWithGoogleOption returned NoCredentialException; retrying with GetGoogleIdOption.", primaryNoCred)
        try {
            val fallbackOption = GetGoogleIdOption.Builder()
                .setServerClientId(serverClientId)
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(fallbackOption)
                .build()
            requestCredential(fallbackRequest)
        } catch (fallbackErr: NoCredentialException) {
            Log.e(TAG_AUTH, "No Google account available on device: ${fallbackErr.message}", fallbackErr)
            Result.failure(
                IllegalStateException("Aucun compte Google disponible sur cet appareil. Ajoutez un compte Google puis réessayez.")
            )
        } catch (fallbackErr: GetCredentialCancellationException) {
            Log.w(TAG_AUTH, "Fallback Google Sign-In cancelled: ${fallbackErr.message}", fallbackErr)
            Result.failure(fallbackErr)
        } catch (fallbackErr: CancellationException) {
            throw fallbackErr
        } catch (fallbackErr: Exception) {
            Log.e(TAG_AUTH, "Fallback Google Sign-In error: ${fallbackErr.message}", fallbackErr)
            Result.failure(fallbackErr)
        }
    } catch (e: GetCredentialException) {
        Log.e(TAG_AUTH, "Credential Manager error during Google Sign-In: ${e.message}", e)
        Result.failure(e)
    } catch (e: Exception) {
        Log.e(TAG_AUTH, "Unexpected error during Google Sign-In: ${e.message}", e)
        Result.failure(e)
    }
}

/** Result of an e-mail sign-up: either signed in right away or waiting for e-mail confirmation. */
enum class EmailSignUpOutcome { SIGNED_IN, CONFIRMATION_REQUIRED }

/**
 * Classic e-mail + password sign-up. The form's profile fields travel in
 * user_metadata so they survive e-mail confirmation (and an app restart) and are
 * applied once at the first sign-in.
 */
suspend fun signUpWithEmailPassword(
    context: Context,
    profile: PendingOnboardingProfile,
    password: String
): Result<EmailSignUpOutcome> = runCatching {
    val metadata = JSONObject()
        .put("full_name", profile.fullName)
        .put("first_name", profile.firstName)
        .put("last_name", profile.lastName)
        .put("phone_number", profile.phoneNumber)
        .put("referral_code", profile.referralCode)
        .put("preferred_currency", profile.preferredCurrency.code)
        .put("accepted_terms_at", System.currentTimeMillis())
        .put(SIGNUP_PENDING_METADATA_KEY, true)
    val signedIn = SupabaseBackend.get(context).signUpWithEmail(
        email = profile.email.trim().lowercase(),
        password = password,
        metadata = metadata
    )
    if (signedIn) EmailSignUpOutcome.SIGNED_IN else EmailSignUpOutcome.CONFIRMATION_REQUIRED
}.onFailure { if (it is CancellationException) throw it }

suspend fun signInWithEmailPassword(
    context: Context,
    email: String,
    password: String
): Result<Unit> = runCatching {
    SupabaseBackend.get(context).signInWithEmail(email.trim().lowercase(), password)
    Unit
}.onFailure { if (it is CancellationException) throw it }

suspend fun resendEmailConfirmation(context: Context, email: String): Result<Unit> = runCatching {
    SupabaseBackend.get(context).resendSignupConfirmation(email.trim().lowercase())
}.onFailure { if (it is CancellationException) throw it }

/** Rebuilds the sign-up form profile stored in user_metadata (see [signUpWithEmailPassword]). */
fun pendingProfileFromSignupMetadata(metadata: Map<String, String>, email: String): PendingOnboardingProfile? {
    if (metadata.isEmpty()) return null
    return PendingOnboardingProfile(
        firstName = metadata["first_name"].orEmpty(),
        lastName = metadata["last_name"].orEmpty(),
        fullName = metadata["full_name"].orEmpty(),
        email = email,
        phoneNumber = metadata["phone_number"].orEmpty(),
        preferredCurrency = if (metadata["preferred_currency"] == OneCurrency.USD.code) OneCurrency.USD else OneCurrency.HTG,
        referralCode = metadata["referral_code"].orEmpty(),
        acceptedTerms = true
    )
}

/** French messages for Supabase Auth e-mail/password errors. */
fun emailAuthErrorMessage(error: Throwable): String {
    val api = error as? SupabaseApiException
    val code = api?.errorCode.orEmpty()
    val raw = error.localizedMessage.orEmpty()
    return when {
        code == "invalid_credentials" || raw.contains("Invalid login credentials", ignoreCase = true) ->
            "E-mail ou mot de passe incorrect."
        code == "email_not_confirmed" || raw.contains("Email not confirmed", ignoreCase = true) ->
            "Confirmez d'abord votre adresse e-mail : cliquez sur le lien reçu par e-mail, puis reconnectez-vous."
        code == "user_already_exists" || code == "email_exists" || raw.contains("already registered", ignoreCase = true) ->
            "Un compte existe déjà avec cette adresse e-mail. Connectez-vous à la place."
        code == "weak_password" ->
            "Mot de passe trop faible. Choisissez-en un plus long avec lettres et chiffres."
        code == "over_email_send_rate_limit" || code == "over_request_rate_limit" || api?.statusCode == 429 ->
            "Trop de tentatives. Patientez quelques minutes avant de réessayer."
        code == "signup_disabled" || code == "email_provider_disabled" ->
            "La création de compte par e-mail est désactivée pour le moment."
        code == "email_address_invalid" ->
            "Cette adresse e-mail n'est pas acceptée. Utilisez une autre adresse."
        error is java.io.IOException && api == null ->
            "Connexion impossible. Vérifiez votre connexion Internet."
        else -> raw.ifBlank { "Une erreur est survenue. Réessayez." }
    }
}

/**
 * Atomic, non-cancellable sign-out clearing Credential Manager state and Supabase Auth session.
 */
suspend fun signOutWithGoogle(context: Context) {
    withContext(NonCancellable) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w(TAG_AUTH, "Unable to clear credential state: ${e.message}", e)
        } finally {
            SupabaseBackend.get(context).signOut()
        }
    }
}

suspend fun clearDeletedAccountSession(context: Context) {
    withContext(NonCancellable) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w(TAG_AUTH, "Unable to clear credential state after account deletion: ${e.message}", e)
        } finally {
            SupabaseBackend.get(context).clearLocalSession()
        }
    }
}

@Composable
fun AuthScreen(
    initialReferralCode: String = "",
    onPendingProfilePrepared: (PendingOnboardingProfile) -> Unit = {},
    onAuthSuccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var activeModal by remember { mutableStateOf<AuthModalMode?>(null) }
    var signInPrefillEmail by remember { mutableStateOf("") }
    var canResendConfirmation by remember { mutableStateOf(false) }

    fun launchEmailSignUp(profile: PendingOnboardingProfile, password: String) {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                signUpWithEmailPassword(context, profile, password)
                    .onSuccess { outcome ->
                        if (outcome == EmailSignUpOutcome.SIGNED_IN) {
                            activeModal = null
                            onAuthSuccess()
                        } else {
                            signInPrefillEmail = profile.email
                            canResendConfirmation = true
                            infoMessage = "Compte créé ! Un e-mail de confirmation a été envoyé à ${profile.email}. " +
                                "Cliquez sur le lien qu'il contient, puis connectez-vous ici."
                            activeModal = AuthModalMode.SIGN_IN
                        }
                    }
                    .onFailure { errorMessage = emailAuthErrorMessage(it) }
            } finally {
                isLoading = false
            }
        }
    }

    fun launchEmailSignIn(email: String, password: String) {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                signInWithEmailPassword(context, email, password)
                    .onSuccess {
                        activeModal = null
                        onAuthSuccess()
                    }
                    .onFailure { err ->
                        val code = (err as? SupabaseApiException)?.errorCode.orEmpty()
                        if (code == "email_not_confirmed" ||
                            err.localizedMessage.orEmpty().contains("Email not confirmed", ignoreCase = true)
                        ) {
                            canResendConfirmation = true
                            signInPrefillEmail = email
                        }
                        errorMessage = emailAuthErrorMessage(err)
                    }
            } finally {
                isLoading = false
            }
        }
    }

    fun launchResendConfirmation(email: String) {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        scope.launch {
            try {
                resendEmailConfirmation(context, email)
                    .onSuccess {
                        infoMessage = "Nouvel e-mail de confirmation envoyé à ${email.trim()}."
                    }
                    .onFailure { errorMessage = emailAuthErrorMessage(it) }
            } finally {
                isLoading = false
            }
        }
    }

    fun launchGoogleAuth(pendingProfile: PendingOnboardingProfile? = null) {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        infoMessage = null
        if (pendingProfile != null) {
            onPendingProfilePrepared(pendingProfile)
        }
        scope.launch {
            try {
                val result = onGoogleSignInClicked(context)
                result.onSuccess {
                    activeModal = null
                    onAuthSuccess()
                }.onFailure { err ->
                    errorMessage = when (err) {
                        is GetCredentialCancellationException ->
                            "Connexion Google annulée. Vous pouvez réessayer à tout moment."
                        is NoCredentialException ->
                            "Aucun compte Google disponible sur cet appareil. Ajoutez un compte Google dans les paramètres Android."
                        else ->
                            err.localizedMessage?.takeIf { it.isNotBlank() }
                                ?: "Échec de la connexion Google. Vérifiez votre connexion Internet."
                    }
                }
            } finally {
                isLoading = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF08080A))
            .systemBarsPadding()
    ) {
        ReferenceFintechAtmosphereCanvas()

        OnboardingView(
            isLoading = isLoading,
            errorMessage = errorMessage,
            isModalOpen = activeModal != null,
            onOpenSignUpForm = {
                errorMessage = null
                infoMessage = null
                activeModal = AuthModalMode.SIGN_UP
            },
            onOpenSignInForm = {
                errorMessage = null
                infoMessage = null
                activeModal = AuthModalMode.SIGN_IN
            },
            onGoogleSignIn = { launchGoogleAuth(null) }
        )

        activeModal?.let { modalMode ->
            AuthFormBottomSheet(
                mode = modalMode,
                initialReferralCode = initialReferralCode,
                isLoading = isLoading,
                errorMessage = errorMessage,
                infoMessage = infoMessage,
                signInPrefillEmail = signInPrefillEmail,
                canResendConfirmation = canResendConfirmation,
                onDismiss = { if (!isLoading) activeModal = null },
                onSwitchMode = { next ->
                    errorMessage = null
                    infoMessage = null
                    activeModal = next
                },
                onSubmitSignUpWithEmail = { profile, password -> launchEmailSignUp(profile, password) },
                onSubmitSignInWithEmail = { email, password -> launchEmailSignIn(email, password) },
                onResendConfirmation = { email -> launchResendConfirmation(email) },
                onSubmitSignInWithGoogle = { launchGoogleAuth(null) }
            )
        }
    }
}

@Composable
private fun OnboardingView(
    isLoading: Boolean,
    errorMessage: String?,
    isModalOpen: Boolean,
    onOpenSignUpForm: () -> Unit,
    onOpenSignInForm: () -> Unit,
    onGoogleSignIn: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGER_PAGES.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(isModalOpen, pagerState.isScrollInProgress) {
        if (!isModalOpen && !pagerState.isScrollInProgress) {
            while (true) {
                delay(5_500L)
                val next = (pagerState.currentPage + 1) % ONBOARDING_PAGER_PAGES.size
                pagerState.animateScrollToPage(
                    page = next,
                    animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val openAccountInteraction = remember { MutableInteractionSource() }
    val isOpenAccountPressed by openAccountInteraction.collectIsPressedAsState()
    val openAccountScale by animateFloatAsState(
        targetValue = if (isOpenAccountPressed) 0.97f else 1f,
        animationSpec = tween(140),
        label = "open_account_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand Header with Official ONE WALLET Logo
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.one_official_logo),
                contentDescription = "Logo officiel ONE WALLET",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = NeonCyan, fontWeight = FontWeight.Black)) {
                        append("ONE ")
                    }
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                        append("WALLET")
                    }
                },
                fontSize = 21.sp,
                letterSpacing = 2.0.sp
            )
        }

        // 3 Interactive Onboarding Screens (Sphere -> Payments Hub -> Security)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("onboarding_horizontal_pager")
        ) { pageIndex ->
            val page = ONBOARDING_PAGER_PAGES[pageIndex]
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                when (pageIndex) {
                    0 -> OnboardingHeroSphereStage()
                    1 -> OnboardingPaymentsHubStage()
                    else -> OnboardingSecurityWalletStage()
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        fadeIn(tween(380, easing = EaseInOutSine)) togetherWith fadeOut(tween(220))
                    },
                    label = "onboarding_copy"
                ) { current ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = current.eyebrow,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = NeonCyan,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.2.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 31.sp,
                                lineHeight = 36.sp,
                                letterSpacing = (-0.5).sp
                            ),
                            modifier = Modifier.testTag("onboarding_headline_title")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = current.subtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = Color(0xFFA7B3C9),
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            ),
                            modifier = Modifier.testTag("onboarding_headline_description")
                        )
                    }
                }
            }
        }

        // Bottom Controls: Indicators + 3 Required Auth Actions
        Column(
            horizontalAlignment = Alignment.Start,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(top = 14.dp)
        ) {
            // Reference-style Page Indicators (Blue active pill + white dots)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(bottom = 18.dp)
                    .testTag("onboarding_headline_indicators")
            ) {
                ONBOARDING_PAGER_PAGES.forEachIndexed { index, _ ->
                    val isSelected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (isSelected) 24.dp else 6.dp,
                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                        label = "indicator_width_$index"
                    )
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) Color(0xFF7B5BF2) else Color.White.copy(alpha = 0.85f)
                            )
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                    )
                }
            }

            errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("auth_error_banner")
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall.copy(textAlign = TextAlign.Center),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Primary Electric-Blue Pill Button: "Ouvrir un compte"
            Button(
                onClick = onOpenSignUpForm,
                enabled = !isLoading,
                interactionSource = openAccountInteraction,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .scale(openAccountScale)
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(28.dp),
                        spotColor = Color(0xFF7B5BF2).copy(alpha = 0.65f)
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .testTag("open_account_button")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0048FF), Color(0xFF7B5BF2), Color(0xFF6A3BF0))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Ouvrir un compte",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 15.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Secondary Dark Glassmorphic Pill Button: "Continuer avec Google"
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xB8111624),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .clickable(enabled = !isLoading, onClick = onGoogleSignIn)
                    .testTag("google_sign_in_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = NeonCyan,
                                strokeWidth = 2.4.dp
                            )
                            Text(
                                text = "Connexion en cours...",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_google_logo),
                                contentDescription = "Google",
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Continuer avec Google",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    fontSize = 15.sp
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom Action Link: "Déjà un compte ? Se connecter"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isLoading, onClick = onOpenSignInForm)
                    .testTag("already_have_account_sign_in_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color(0xFFB4BED1))) {
                            append("Déjà un compte ? ")
                        }
                        withStyle(SpanStyle(color = Color(0xFF2E7DFF), fontWeight = FontWeight.Bold)) {
                            append("Se connecter")
                        }
                    },
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * ONE WALLET Logo with pulsing cyan and blue glowing aura
 */
@Composable
fun OneWalletGlowingLogo(
    scale: Float = 1.0f,
    size: Dp = 118.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ElectricCyan.copy(alpha = 0.24f),
                            ElectricViolet.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
        )
        Image(
            painter = painterResource(id = R.drawable.one_official_logo),
            contentDescription = "ONE WALLET Official Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(size * 0.90f)
                .clip(CircleShape)
        )
    }
}

/**
 * Floating glassmorphism token card for BTC, ETH, USDT, XRP, SOL, DOGE
 */
@Composable
fun FloatingCryptoPill(
    symbol: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .shadow(
                12.dp,
                RoundedCornerShape(16.dp),
                ambientColor = Color(0x33A98BFF),
                spotColor = Color(0x33A98BFF)
            )
            .border(1.dp, BorderGlow.copy(alpha = 0.8f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xCC11192C)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssetIconBadge(symbol = symbol, size = 26.dp)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = symbol,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    fontSize = 13.sp
                )
            )
        }
    }
}

/**
 * Futuristic background canvas with subtle waves and neon spotlights
 */
@Composable
fun ContourAtmosphereCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ElectricCyan.copy(alpha = 0.12f),
                    ElectricViolet.copy(alpha = 0.05f),
                    Color.Transparent
                ),
                center = Offset(width * 0.5f, height * 0.22f),
                radius = width * 0.65f
            )
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ElectricViolet.copy(alpha = 0.14f),
                    NeonIndigo.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = Offset(width * 0.85f, height * 0.85f),
                radius = width * 0.6f
            )
        )

        val contourColor1 = ElectricCyan.copy(alpha = 0.08f)
        val contourColor2 = ElectricViolet.copy(alpha = 0.07f)

        val path1 = Path().apply {
            moveTo(0f, height * 0.28f)
            quadraticTo(width * 0.35f, height * 0.22f, width * 0.65f, height * 0.32f)
            quadraticTo(width * 0.85f, height * 0.38f, width, height * 0.30f)
        }
        drawPath(path = path1, color = contourColor1, style = Stroke(width = 1.5.dp.toPx()))

        val path2 = Path().apply {
            moveTo(0f, height * 0.36f)
            quadraticTo(width * 0.4f, height * 0.44f, width * 0.75f, height * 0.34f)
            quadraticTo(width * 0.9f, height * 0.30f, width, height * 0.35f)
        }
        drawPath(path = path2, color = contourColor2, style = Stroke(width = 1.5.dp.toPx()))

        val path3 = Path().apply {
            moveTo(0f, height * 0.72f)
            quadraticTo(width * 0.3f, height * 0.65f, width * 0.7f, height * 0.75f)
            quadraticTo(width * 0.85f, height * 0.80f, width, height * 0.70f)
        }
        drawPath(path = path3, color = contourColor1, style = Stroke(width = 1.5.dp.toPx()))
    }
}
