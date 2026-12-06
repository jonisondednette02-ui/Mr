package com.example.ui.auth

import com.example.data.PhoneNumberHelper
import com.example.data.ReferralCodeHelper

data class CountryDialCode(
    val iso: String,
    val name: String,
    val dialCode: String,
    val flag: String,
    val minLocalDigits: Int,
    val maxLocalDigits: Int
)

val SUPPORTED_DIAL_CODES = listOf(
    CountryDialCode("HT", "Haïti", "+509", "🇭🇹", 8, 8),
    CountryDialCode("US", "USA / Canada", "+1", "🇺🇸", 10, 10),
    CountryDialCode("DO", "Rép. Dom.", "+1809", "🇩🇴", 7, 7),
    CountryDialCode("FR", "France", "+33", "🇫🇷", 9, 9),
    CountryDialCode("BR", "Brésil", "+55", "🇧🇷", 10, 11),
    CountryDialCode("CL", "Chili", "+56", "🇨🇱", 9, 9),
    CountryDialCode("MX", "Mexique", "+52", "🇲🇽", 10, 10),
    CountryDialCode("GB", "Royaume-Uni", "+44", "🇬🇧", 10, 10),
    CountryDialCode("INT", "International", "+", "🌍", 7, 15)
)

data class SignUpValidationResult(
    val firstNameError: String? = null,
    val lastNameError: String? = null,
    val emailError: String? = null,
    val phoneError: String? = null,
    val referralError: String? = null,
    val termsError: String? = null,
    val passwordError: String? = null,
    val passwordConfirmationError: String? = null,
    val cleanFirstName: String = "",
    val cleanLastName: String = "",
    val cleanEmail: String = "",
    val formattedPhone: String = "",
    val cleanReferralCode: String = ""
) {
    val isValid: Boolean
        get() = firstNameError == null &&
            lastNameError == null &&
            emailError == null &&
            phoneError == null &&
            referralError == null &&
            termsError == null &&
            passwordError == null &&
            passwordConfirmationError == null

    val fullName: String
        get() = listOf(cleanFirstName, cleanLastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
}

object AuthFormValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val NAME_REGEX = Regex("^[\\p{L}][\\p{L}\\s'\\-.]{0,59}$")

    fun validateFirstName(raw: String): String? {
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> "Le prénom est obligatoire."
            clean.length < 2 -> "Le prénom doit contenir au moins 2 caractères."
            clean.length > 60 -> "Le prénom ne peut pas dépasser 60 caractères."
            !NAME_REGEX.matches(clean) -> "Le prénom contient des caractères invalides."
            else -> null
        }
    }

    fun validateLastName(raw: String): String? {
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> "Le nom est obligatoire."
            clean.length < 2 -> "Le nom doit contenir au moins 2 caractères."
            clean.length > 60 -> "Le nom ne peut pas dépasser 60 caractères."
            !NAME_REGEX.matches(clean) -> "Le nom contient des caractères invalides."
            else -> null
        }
    }

    fun validateEmail(raw: String, required: Boolean = true): String? {
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> if (required) "L'adresse e-mail est obligatoire." else null
            clean.length > 200 -> "Adresse e-mail trop longue (200 caractères max)."
            !EMAIL_REGEX.matches(clean) -> "Format d'adresse e-mail invalide (ex : nom@gmail.com)."
            else -> null
        }
    }

    fun formatInternationalPhone(dialCode: CountryDialCode, rawLocalNumber: String): String {
        val localDigits = PhoneNumberHelper.normalize(rawLocalNumber)
        if (localDigits.isEmpty()) return ""
        val prefixDigits = PhoneNumberHelper.normalize(dialCode.dialCode)
        val combinedDigits = if (
            prefixDigits.isNotEmpty() &&
            localDigits.startsWith(prefixDigits) &&
            localDigits.length >= prefixDigits.length + dialCode.minLocalDigits
        ) {
            localDigits
        } else {
            prefixDigits + localDigits
        }
        return "+$combinedDigits"
    }

    fun validateInternationalPhone(
        dialCode: CountryDialCode,
        rawLocalNumber: String,
        required: Boolean = true
    ): String? {
        val trimmed = rawLocalNumber.trim()
        if (trimmed.isEmpty()) {
            return if (required) "Le numéro de téléphone est obligatoire." else null
        }
        val rawDigits = PhoneNumberHelper.normalize(trimmed)
        val prefixDigits = PhoneNumberHelper.normalize(dialCode.dialCode)
        val effectiveLocalDigits = if (
            prefixDigits.isNotEmpty() &&
            rawDigits.startsWith(prefixDigits) &&
            rawDigits.length >= prefixDigits.length + dialCode.minLocalDigits
        ) {
            rawDigits.removePrefix(prefixDigits)
        } else {
            rawDigits
        }

        if (effectiveLocalDigits.length !in dialCode.minLocalDigits..dialCode.maxLocalDigits) {
            return if (dialCode.minLocalDigits == dialCode.maxLocalDigits) {
                "Numéro ${dialCode.name} invalide (${dialCode.minLocalDigits} chiffres attendus après ${dialCode.dialCode})."
            } else {
                "Numéro ${dialCode.name} invalide (${dialCode.minLocalDigits} à ${dialCode.maxLocalDigits} chiffres requis)."
            }
        }

        val fullInternational = formatInternationalPhone(dialCode, trimmed)
        val totalDigits = PhoneNumberHelper.normalize(fullInternational).length
        if (totalDigits !in 7..15) {
            return "Le numéro complet avec indicatif doit contenir entre 7 et 15 chiffres."
        }
        return null
    }

    const val PASSWORD_MIN_LENGTH = 8
    private const val PASSWORD_MAX_LENGTH = 72

    fun validatePassword(raw: String): String? = when {
        raw.isEmpty() -> "Le mot de passe est obligatoire."
        raw.length < PASSWORD_MIN_LENGTH -> "Le mot de passe doit contenir au moins $PASSWORD_MIN_LENGTH caractères."
        raw.length > PASSWORD_MAX_LENGTH -> "Le mot de passe ne peut pas dépasser $PASSWORD_MAX_LENGTH caractères."
        raw.isBlank() || raw.none { it.isLetter() } || raw.none { it.isDigit() } ->
            "Le mot de passe doit contenir au moins une lettre et un chiffre."
        else -> null
    }

    fun validatePasswordConfirmation(password: String, confirmation: String): String? = when {
        confirmation.isEmpty() -> "Confirmez votre mot de passe."
        confirmation != password -> "Les mots de passe ne correspondent pas."
        else -> null
    }

    fun validateSignInForm(email: String, password: String): Pair<String?, String?> =
        validateEmail(email, required = true) to
            (if (password.isEmpty()) "Le mot de passe est obligatoire." else null)

    /**
     * [password] / [passwordConfirmation] are validated only when provided
     * (e-mail + password sign-up); null keeps the Google-only flow unchanged.
     */
    fun validateSignUpForm(
        firstName: String,
        lastName: String,
        email: String,
        dialCode: CountryDialCode,
        phoneLocal: String,
        referralCode: String,
        acceptedTerms: Boolean,
        password: String? = null,
        passwordConfirmation: String? = null
    ): SignUpValidationResult {
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        val cleanMail = email.trim()
        val cleanRef = ReferralCodeHelper.extractReferralCode(referralCode)

        val firstErr = validateFirstName(cleanFirst)
        val lastErr = validateLastName(cleanLast)
        val emailErr = validateEmail(cleanMail, required = true)
        val phoneErr = validateInternationalPhone(dialCode, phoneLocal, required = true)
        val refErr = if (referralCode.trim().isNotEmpty() && !ReferralCodeHelper.isValidCodeFormat(cleanRef)) {
            "Code de parrainage invalide (ex : ONE8X2K)."
        } else {
            null
        }
        val termsErr = if (!acceptedTerms) {
            "Vous devez accepter les conditions d'utilisation pour continuer."
        } else {
            null
        }

        val formattedPhone = if (phoneErr == null) {
            formatInternationalPhone(dialCode, phoneLocal)
        } else {
            ""
        }

        return SignUpValidationResult(
            firstNameError = firstErr,
            lastNameError = lastErr,
            emailError = emailErr,
            phoneError = phoneErr,
            referralError = refErr,
            termsError = termsErr,
            passwordError = password?.let { validatePassword(it) },
            passwordConfirmationError = if (password != null && passwordConfirmation != null) {
                validatePasswordConfirmation(password, passwordConfirmation)
            } else {
                null
            },
            cleanFirstName = cleanFirst,
            cleanLastName = cleanLast,
            cleanEmail = cleanMail,
            formattedPhone = formattedPhone,
            cleanReferralCode = cleanRef
        )
    }

    fun validateSignInEmailHint(rawEmail: String): String? {
        return validateEmail(rawEmail, required = false)
    }

    fun deriveFirstAndLastName(displayName: String): Pair<String, String> {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "" to ""
            parts.size == 1 -> parts[0] to ""
            else -> parts.first() to parts.drop(1).joinToString(" ")
        }
    }
}
