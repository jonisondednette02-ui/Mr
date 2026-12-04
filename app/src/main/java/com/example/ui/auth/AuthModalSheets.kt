package com.example.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.OneCurrency
import com.example.ui.theme.BorderDark
import com.example.ui.theme.CryptoGreen
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

data class PendingOnboardingProfile(
    val firstName: String = "",
    val lastName: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val preferredCurrency: OneCurrency = OneCurrency.HTG,
    val referralCode: String = "",
    val acceptedTerms: Boolean = false
)

enum class AuthModalMode {
    SIGN_UP,
    SIGN_IN
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthFormBottomSheet(
    mode: AuthModalMode,
    initialReferralCode: String = "",
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSwitchMode: (AuthModalMode) -> Unit,
    onSubmitSignUpWithGoogle: (PendingOnboardingProfile) -> Unit,
    onSubmitSignInWithGoogle: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedDialCode by remember { mutableStateOf(SUPPORTED_DIAL_CODES.first()) }
    var dialDropdownExpanded by remember { mutableStateOf(false) }
    var phoneLocal by remember { mutableStateOf("") }
    var preferredCurrency by remember { mutableStateOf(OneCurrency.HTG) }
    var referralCode by remember(initialReferralCode) { mutableStateOf(initialReferralCode) }
    var acceptedTerms by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }

    var signUpErrors by remember { mutableStateOf(SignUpValidationResult()) }
    var hasAttemptedSignUpSubmit by remember { mutableStateOf(false) }

    var loginEmailHint by remember { mutableStateOf("") }
    var loginEmailError by remember { mutableStateOf<String?>(null) }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            containerColor = Color(0xFF0D1426),
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    text = "Conditions d'utilisation ONE WALLET",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "1. Authentification sécurisée : Votre compte ONE WALLET utilise Google Sign-In OAuth 2.0 ainsi qu'un code PIN / Biométrie locale pour valider les transactions.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "2. Confidentialité des données : Aucune donnée bancaire sensible ni mot de passe en clair n'est enregistré. Vos informations (Nom, Prénom, E-mail, Téléphone) servent uniquement à identifier votre portefeuille et vos transferts.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "3. Paiements & Conformité : Les dépôts MonCash, NatCash et Carte passent par les passerelles vérifiées et les règles KYC applicables.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        acceptedTerms = true
                        signUpErrors = signUpErrors.copy(termsError = null)
                        showTermsDialog = false
                    }
                ) {
                    Text("Accepter", color = NeonCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTermsDialog = false }) {
                    Text("Fermer", color = TextSecondary)
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isLoading) onDismiss() },
        sheetState = sheetState,
        containerColor = Color(0xFF080E1E),
        contentColor = TextPrimary,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0D1730),
                            Color(0xFF080E1E),
                            Color(0xFF050812)
                        )
                    )
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.one_official_logo),
                        contentDescription = "ONE WALLET",
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .border(1.dp, NeonCyan.copy(alpha = 0.45f), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (mode == AuthModalMode.SIGN_UP) "INSCRIPTION" else "CONNEXION",
                            color = NeonCyan,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = if (mode == AuthModalMode.SIGN_UP) {
                                "Ouvrir un compte ONE WALLET"
                            } else {
                                "Accéder à votre compte"
                            },
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }
                IconButton(
                    onClick = { if (!isLoading) onDismiss() },
                    enabled = !isLoading,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("auth_modal_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fermer",
                        tint = TextSecondary
                    )
                }
            }

            // Remote Auth Error Banner
            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.48f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_modal_error_banner")
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            AnimatedContent(
                targetState = mode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "auth_modal_mode_content"
            ) { currentMode ->
                if (currentMode == AuthModalMode.SIGN_UP) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Prénom & Nom
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = firstName,
                                    onValueChange = {
                                        firstName = it
                                        if (hasAttemptedSignUpSubmit) {
                                            signUpErrors = signUpErrors.copy(
                                                firstNameError = AuthFormValidator.validateFirstName(it)
                                            )
                                        } else {
                                            signUpErrors = signUpErrors.copy(firstNameError = null)
                                        }
                                    },
                                    enabled = !isLoading,
                                    isError = signUpErrors.firstNameError != null,
                                    label = { Text("Prénom *") },
                                    placeholder = { Text("Jean", color = TextMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = NeonCyan)
                                    },
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    singleLine = true,
                                    colors = authFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_first_name_input")
                                )
                                FieldErrorText(
                                    error = signUpErrors.firstNameError,
                                    tag = "signup_first_name_error"
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = lastName,
                                    onValueChange = {
                                        lastName = it
                                        if (hasAttemptedSignUpSubmit) {
                                            signUpErrors = signUpErrors.copy(
                                                lastNameError = AuthFormValidator.validateLastName(it)
                                            )
                                        } else {
                                            signUpErrors = signUpErrors.copy(lastNameError = null)
                                        }
                                    },
                                    enabled = !isLoading,
                                    isError = signUpErrors.lastNameError != null,
                                    label = { Text("Nom *") },
                                    placeholder = { Text("Marc", color = TextMuted) },
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    singleLine = true,
                                    colors = authFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_last_name_input")
                                )
                                FieldErrorText(
                                    error = signUpErrors.lastNameError,
                                    tag = "signup_last_name_error"
                                )
                            }
                        }

                        // Adresse e-mail
                        Column {
                            OutlinedTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    if (hasAttemptedSignUpSubmit) {
                                        signUpErrors = signUpErrors.copy(
                                            emailError = AuthFormValidator.validateEmail(it, required = true)
                                        )
                                    } else {
                                        signUpErrors = signUpErrors.copy(emailError = null)
                                    }
                                },
                                enabled = !isLoading,
                                isError = signUpErrors.emailError != null,
                                label = { Text("Adresse e-mail Google *") },
                                placeholder = { Text("exemple@gmail.com", color = TextMuted) },
                                leadingIcon = {
                                    Icon(Icons.Default.Email, contentDescription = null, tint = NeonCyan)
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                colors = authFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signup_email_input")
                            )
                            FieldErrorText(
                                error = signUpErrors.emailError,
                                tag = "signup_email_error"
                            )
                        }

                        // Numéro de téléphone avec indicatif international
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = SurfaceElevated,
                                        border = BorderStroke(1.dp, BorderDark),
                                        modifier = Modifier
                                            .height(56.dp)
                                            .padding(top = 6.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !isLoading) {
                                                dialDropdownExpanded = true
                                            }
                                            .testTag("signup_dial_code_selector")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${selectedDialCode.flag} ${selectedDialCode.dialCode}",
                                                color = TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                            Icon(
                                                imageVector = Icons.Default.ArrowDropDown,
                                                contentDescription = "Choisir l'indicatif pays",
                                                tint = NeonCyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = dialDropdownExpanded,
                                        onDismissRequest = { dialDropdownExpanded = false },
                                        modifier = Modifier.background(Color(0xFF0F172A))
                                    ) {
                                        SUPPORTED_DIAL_CODES.forEach { item ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "${item.flag} ${item.name} (${item.dialCode})",
                                                        color = TextPrimary,
                                                        fontSize = 13.sp
                                                    )
                                                },
                                                onClick = {
                                                    selectedDialCode = item
                                                    dialDropdownExpanded = false
                                                    if (hasAttemptedSignUpSubmit) {
                                                        signUpErrors = signUpErrors.copy(
                                                            phoneError = AuthFormValidator.validateInternationalPhone(
                                                                item,
                                                                phoneLocal,
                                                                required = true
                                                            )
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = phoneLocal,
                                    onValueChange = { raw ->
                                        phoneLocal = raw.filter { it.isDigit() || it == ' ' || it == '-' }
                                        if (hasAttemptedSignUpSubmit) {
                                            signUpErrors = signUpErrors.copy(
                                                phoneError = AuthFormValidator.validateInternationalPhone(
                                                    selectedDialCode,
                                                    phoneLocal,
                                                    required = true
                                                )
                                            )
                                        } else {
                                            signUpErrors = signUpErrors.copy(phoneError = null)
                                        }
                                    },
                                    enabled = !isLoading,
                                    isError = signUpErrors.phoneError != null,
                                    label = { Text("Téléphone *") },
                                    placeholder = { Text("3700 0000", color = TextMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Phone, contentDescription = null, tint = NeonCyan)
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    colors = authFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("signup_phone_input")
                                )
                            }
                            FieldErrorText(
                                error = signUpErrors.phoneError,
                                tag = "signup_phone_error"
                            )
                        }

                        // Devise principale
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Devise principale", color = TextSecondary, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(OneCurrency.HTG, OneCurrency.USD).forEach { curr ->
                                    val selected = preferredCurrency == curr
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) Color(0xFF0B4DFF).copy(alpha = 0.24f) else SurfaceElevated,
                                        border = BorderStroke(1.dp, if (selected) NeonCyan else BorderDark),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !isLoading) { preferredCurrency = curr }
                                            .testTag("signup_currency_${curr.code.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "${curr.code} (${curr.symbol})",
                                                color = if (selected) NeonCyan else TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Code de parrainage (optionnel)
                        Column {
                            OutlinedTextField(
                                value = referralCode,
                                onValueChange = {
                                    referralCode = it.uppercase()
                                    signUpErrors = signUpErrors.copy(referralError = null)
                                },
                                enabled = !isLoading,
                                isError = signUpErrors.referralError != null,
                                label = { Text("Code de parrainage (optionnel)") },
                                placeholder = { Text("Ex : ONE8X2K", color = TextMuted) },
                                leadingIcon = {
                                    Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = NeonCyan)
                                },
                                singleLine = true,
                                colors = authFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signup_referral_input")
                            )
                            FieldErrorText(
                                error = signUpErrors.referralError,
                                tag = "signup_referral_error"
                            )
                        }

                        // Info sécurité Google OAuth 2.0
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xCC11192E),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.24f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = CryptoGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Compte sécurisé par Google Sign-In OAuth 2.0 : aucun mot de passe n'est stocké, et vos données existantes sont toujours préservées.",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }

                        // Case obligatoire d'acceptation des conditions d'utilisation
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isLoading) {
                                        acceptedTerms = !acceptedTerms
                                        signUpErrors = signUpErrors.copy(termsError = null)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = acceptedTerms,
                                    onCheckedChange = { checked ->
                                        acceptedTerms = checked
                                        signUpErrors = signUpErrors.copy(termsError = null)
                                    },
                                    enabled = !isLoading,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = NeonCyan,
                                        uncheckedColor = BorderDark,
                                        checkmarkColor = Color(0xFF04101E)
                                    ),
                                    modifier = Modifier.testTag("signup_terms_checkbox")
                                )
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = TextSecondary)) {
                                            append("J'accepte les ")
                                        }
                                        withStyle(
                                            SpanStyle(
                                                color = NeonCyan,
                                                fontWeight = FontWeight.SemiBold,
                                                textDecoration = TextDecoration.Underline
                                            )
                                        ) {
                                            append("conditions d'utilisation")
                                        }
                                        withStyle(SpanStyle(color = TextSecondary)) {
                                            append(" de ONE WALLET.")
                                        }
                                    },
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(enabled = !isLoading) { showTermsDialog = true }
                                        .testTag("signup_terms_read_button")
                                )
                            }
                            FieldErrorText(
                                error = signUpErrors.termsError,
                                tag = "signup_terms_error"
                            )
                        }

                        // Bouton principal "Créer mon compte"
                        Button(
                            onClick = {
                                if (isLoading) return@Button
                                hasAttemptedSignUpSubmit = true
                                val validation = AuthFormValidator.validateSignUpForm(
                                    firstName = firstName,
                                    lastName = lastName,
                                    email = email,
                                    dialCode = selectedDialCode,
                                    phoneLocal = phoneLocal,
                                    referralCode = referralCode,
                                    acceptedTerms = acceptedTerms
                                )
                                signUpErrors = validation
                                if (!validation.isValid) return@Button

                                onSubmitSignUpWithGoogle(
                                    PendingOnboardingProfile(
                                        firstName = validation.cleanFirstName,
                                        lastName = validation.cleanLastName,
                                        fullName = validation.fullName,
                                        email = validation.cleanEmail,
                                        phoneNumber = validation.formattedPhone,
                                        preferredCurrency = preferredCurrency,
                                        referralCode = validation.cleanReferralCode,
                                        acceptedTerms = true
                                    )
                                )
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            contentPadding = PaddingValues(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .shadow(14.dp, RoundedCornerShape(28.dp), spotColor = Color(0xFF0B4DFF).copy(alpha = 0.55f))
                                .testTag("signup_submit_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF0B4DFF), Color(0xFF1D6FFF), ElectricViolet)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isLoading) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.4.dp
                                        )
                                        Text(
                                            text = "Création sécurisée...",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_google_logo),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Créer mon compte",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                    }
                                }
                            }
                        }

                        OrAuthDivider()

                        // Bouton secondaire rapide "Continuer avec Google"
                        GoogleGlassContinueButton(
                            text = "Continuer avec Google",
                            isLoading = isLoading,
                            onClick = onSubmitSignInWithGoogle,
                            testTagName = "signup_google_quick_button"
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Adresse e-mail Google (optionnel / vérification de format)
                        Column {
                            OutlinedTextField(
                                value = loginEmailHint,
                                onValueChange = {
                                    loginEmailHint = it
                                    loginEmailError = null
                                },
                                enabled = !isLoading,
                                isError = loginEmailError != null,
                                label = { Text("Adresse e-mail (optionnel)") },
                                placeholder = { Text("exemple@gmail.com", color = TextMuted) },
                                leadingIcon = {
                                    Icon(Icons.Default.Email, contentDescription = null, tint = NeonCyan)
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                colors = authFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signin_identifier_input")
                            )
                            FieldErrorText(
                                error = loginEmailError,
                                tag = "signin_email_error"
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SurfaceCard,
                            border = BorderStroke(1.dp, BorderDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = CryptoGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Votre compte ONE WALLET est authentifié par Google Sign-In OAuth 2.0 et protégé par votre code PIN / Biométrie.",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }

                        GoogleGlassContinueButton(
                            text = "Continuer avec Google",
                            isLoading = isLoading,
                            onClick = {
                                if (isLoading) return@GoogleGlassContinueButton
                                val emailErr = AuthFormValidator.validateSignInEmailHint(loginEmailHint)
                                if (emailErr != null) {
                                    loginEmailError = emailErr
                                    return@GoogleGlassContinueButton
                                }
                                loginEmailError = null
                                onSubmitSignInWithGoogle()
                            },
                            testTagName = "signin_submit_button"
                        )

                        OrAuthDivider()
                    }
                }
            }

            // Switch Mode Link
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isLoading) {
                        signUpErrors = SignUpValidationResult()
                        loginEmailError = null
                        hasAttemptedSignUpSubmit = false
                        onSwitchMode(
                            if (mode == AuthModalMode.SIGN_UP) AuthModalMode.SIGN_IN else AuthModalMode.SIGN_UP
                        )
                    }
                    .testTag("auth_modal_switch_mode"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = TextSecondary)) {
                            append(
                                if (mode == AuthModalMode.SIGN_UP) {
                                    "Déjà un compte ? "
                                } else {
                                    "Pas encore de compte ? "
                                }
                            )
                        }
                        withStyle(SpanStyle(color = Color(0xFF3B82F6), fontWeight = FontWeight.Bold)) {
                            append(
                                if (mode == AuthModalMode.SIGN_UP) {
                                    "Se connecter"
                                } else {
                                    "Créer un compte"
                                }
                            )
                        }
                    },
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonCyan,
    unfocusedBorderColor = BorderDark,
    errorBorderColor = MaterialTheme.colorScheme.error,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = NeonCyan,
    unfocusedLabelColor = TextSecondary
)

@Composable
private fun FieldErrorText(
    error: String?,
    tag: String
) {
    if (!error.isNullOrBlank()) {
        Text(
            text = error,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .padding(start = 4.dp, top = 4.dp)
                .testTag(tag)
        )
    }
}

@Composable
private fun OrAuthDivider() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = Color.White.copy(alpha = 0.14f)
        )
        Text(
            text = "OU",
            color = TextSecondary,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.4.sp,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = Color.White.copy(alpha = 0.14f)
        )
    }
}

@Composable
private fun GoogleGlassContinueButton(
    text: String,
    isLoading: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xCC12192B),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(28.dp))
            .clickable(enabled = !isLoading, onClick = onClick)
            .testTag(testTagName)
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
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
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
                        text = text,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}
