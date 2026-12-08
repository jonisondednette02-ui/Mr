package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FiatRateService
import com.example.data.FinancialCalculator
import com.example.data.FinancialDashboardCalculator
import com.example.data.FxRatesState
import com.example.data.LedgerHashUtils
import com.example.data.OneFinanceRepository
import com.example.data.PhoneNumberHelper
import com.example.data.TranzakPaymentClient
import com.example.data.TranzakPaymentSession
import com.example.ui.auth.PendingOnboardingProfile
import com.example.model.AdminConfig
import com.example.model.DepositRecord
import com.example.model.FiatWalletBalance
import com.example.model.FinancialAuditReport
import com.example.model.FinancialDashboardMetrics
import com.example.model.KycSubmissionRecord
import com.example.model.OneCurrency
import com.example.model.OneUserProfile
import com.example.model.PaymentRail
import com.example.model.ProviderConfig
import com.example.model.ReferralConfig
import com.example.model.ReferralRecord
import com.example.model.ReferralTransactionRecord
import com.example.model.ReferralWallet
import com.example.model.SecurityLogEntry
import com.example.model.TransactionItem
import com.example.model.TransferRecord
import com.example.model.UserDirectoryEntry
import com.example.model.VirtualCardRequestRecord
import com.example.model.WithdrawalRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NetworkRequestLoadingState(
    val isSubmittingDeposit: Boolean = false,
    val isSubmittingWithdrawal: Boolean = false,
    val isSearchingRecipients: Boolean = false,
    val isExecutingTransfer: Boolean = false,
    val isSubmittingReferral: Boolean = false,
    val isConvertingCashback: Boolean = false
) {
    val isAnyDepositRequestActive: Boolean
        get() = isSubmittingDeposit

    val isAnyTransferRequestActive: Boolean
        get() = isSearchingRecipients || isExecutingTransfer

    val isAnyReferralRequestActive: Boolean
        get() = isSubmittingReferral || isConvertingCashback
}

class OneFinanceViewModel(
    private val repository: OneFinanceRepository,
    private val tranzakClient: TranzakPaymentClient = TranzakPaymentClient()
) : ViewModel() {

    private val fxService = FiatRateService()

    val fxRatesState: StateFlow<FxRatesState> = fxService.fxState

    private val _userProfile = MutableStateFlow(OneUserProfile())
    val userProfile: StateFlow<OneUserProfile> = _userProfile.asStateFlow()

    private val _fiatWallets = MutableStateFlow(
        OneCurrency.entries.map { FiatWalletBalance(currency = it) }
    )
    val fiatWallets: StateFlow<List<FiatWalletBalance>> = _fiatWallets.asStateFlow()

    private val _deposits = MutableStateFlow<List<DepositRecord>>(emptyList())
    val deposits: StateFlow<List<DepositRecord>> = _deposits.asStateFlow()

    private val _withdrawals = MutableStateFlow<List<WithdrawalRecord>>(emptyList())
    val withdrawals: StateFlow<List<WithdrawalRecord>> = _withdrawals.asStateFlow()

    private val _transfers = MutableStateFlow<List<TransferRecord>>(emptyList())
    val transfers: StateFlow<List<TransferRecord>> = _transfers.asStateFlow()

    private val _recentBeneficiaries = MutableStateFlow<List<UserDirectoryEntry>>(emptyList())
    val recentBeneficiaries: StateFlow<List<UserDirectoryEntry>> = _recentBeneficiaries.asStateFlow()

    private val _preselectedTransferRecipient = MutableStateFlow<UserDirectoryEntry?>(null)
    val preselectedTransferRecipient: StateFlow<UserDirectoryEntry?> = _preselectedTransferRecipient.asStateFlow()

    private val _lastCompletedTransfer = MutableStateFlow<TransferRecord?>(null)
    val lastCompletedTransfer: StateFlow<TransferRecord?> = _lastCompletedTransfer.asStateFlow()

    private val _cardRequest = MutableStateFlow<VirtualCardRequestRecord?>(null)
    val cardRequest: StateFlow<VirtualCardRequestRecord?> = _cardRequest.asStateFlow()

    private val _kycSubmissions = MutableStateFlow<List<KycSubmissionRecord>>(emptyList())
    val kycSubmissions: StateFlow<List<KycSubmissionRecord>> = _kycSubmissions.asStateFlow()

    private val _securityLogs = MutableStateFlow<List<SecurityLogEntry>>(emptyList())
    val securityLogs: StateFlow<List<SecurityLogEntry>> = _securityLogs.asStateFlow()

    // Parrainage & Cashback states
    private val _referralConfig = MutableStateFlow(ReferralConfig())
    val referralConfig: StateFlow<ReferralConfig> = _referralConfig.asStateFlow()

    private val _referralWallet = MutableStateFlow(ReferralWallet())
    val referralWallet: StateFlow<ReferralWallet> = _referralWallet.asStateFlow()

    private val _invitedReferrals = MutableStateFlow<List<ReferralRecord>>(emptyList())
    val invitedReferrals: StateFlow<List<ReferralRecord>> = _invitedReferrals.asStateFlow()

    private val _mySponsorReferral = MutableStateFlow<ReferralRecord?>(null)
    val mySponsorReferral: StateFlow<ReferralRecord?> = _mySponsorReferral.asStateFlow()

    private val _referralTransactions = MutableStateFlow<List<ReferralTransactionRecord>>(emptyList())
    val referralTransactions: StateFlow<List<ReferralTransactionRecord>> = _referralTransactions.asStateFlow()

    private val _pendingDeepLinkReferralCode = MutableStateFlow("")
    val pendingDeepLinkReferralCode: StateFlow<String> = _pendingDeepLinkReferralCode.asStateFlow()

    // Admin queues
    private val _adminDeposits = MutableStateFlow<List<DepositRecord>>(emptyList())
    val adminDeposits: StateFlow<List<DepositRecord>> = _adminDeposits.asStateFlow()

    private val _adminWithdrawals = MutableStateFlow<List<WithdrawalRecord>>(emptyList())
    val adminWithdrawals: StateFlow<List<WithdrawalRecord>> = _adminWithdrawals.asStateFlow()

    private val _adminKycList = MutableStateFlow<List<KycSubmissionRecord>>(emptyList())
    val adminKycList: StateFlow<List<KycSubmissionRecord>> = _adminKycList.asStateFlow()

    private val _adminReferrals = MutableStateFlow<List<ReferralRecord>>(emptyList())
    val adminReferrals: StateFlow<List<ReferralRecord>> = _adminReferrals.asStateFlow()

    // Recipient lookup
    private val _recipientMatches = MutableStateFlow<List<UserDirectoryEntry>>(emptyList())
    val recipientMatches: StateFlow<List<UserDirectoryEntry>> = _recipientMatches.asStateFlow()

    // Action feedback & busy flag
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _networkLoadingState = MutableStateFlow(NetworkRequestLoadingState())
    val networkLoadingState: StateFlow<NetworkRequestLoadingState> = _networkLoadingState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    // Provider readiness configuration (ONE Card)
    private val _providerConfig = MutableStateFlow(ProviderConfig())
    val providerConfig: StateFlow<ProviderConfig> = _providerConfig.asStateFlow()

    // Pre-selected currency when launching Deposit/Withdraw/Transfer/Receive from Wallet cards
    private val _preferredCurrency = MutableStateFlow(OneCurrency.HTG)
    val preferredCurrency: StateFlow<OneCurrency> = _preferredCurrency.asStateFlow()

    private val _adminReconciliationSummary = MutableStateFlow<String?>(null)
    val adminReconciliationSummary: StateFlow<String?> = _adminReconciliationSummary.asStateFlow()

    private val _adminAuditReport = MutableStateFlow<FinancialAuditReport?>(null)
    val adminAuditReport: StateFlow<FinancialAuditReport?> = _adminAuditReport.asStateFlow()

    // Tranzak Gateway Sandbox & Server-Verified Checkout states
    private val _activeTranzakSession = MutableStateFlow<TranzakPaymentSession?>(null)
    val activeTranzakSession: StateFlow<TranzakPaymentSession?> = _activeTranzakSession.asStateFlow()

    private val _tranzakSessions = MutableStateFlow<List<TranzakPaymentSession>>(emptyList())
    val tranzakSessions: StateFlow<List<TranzakPaymentSession>> = _tranzakSessions.asStateFlow()

    private val _isTranzakLoading = MutableStateFlow(false)

    // In-app payment page (MonCash / NatCash / card), shown above every screen.
    private val _tranzakPaymentPageUrl = MutableStateFlow<String?>(null)
    val tranzakPaymentPageUrl: StateFlow<String?> = _tranzakPaymentPageUrl.asStateFlow()

    fun openTranzakPaymentPage(url: String) {
        if (url.startsWith("https://")) _tranzakPaymentPageUrl.value = url
    }

    fun closeTranzakPaymentPage() {
        _tranzakPaymentPageUrl.value = null
    }
    val isTranzakLoading: StateFlow<Boolean> = _isTranzakLoading.asStateFlow()

    // Synchronized Financial Dashboard metrics (HTG vs USD strictly separated, only approved/completed)
    val financialDashboard: StateFlow<FinancialDashboardMetrics> = combine(
        userProfile,
        deposits,
        withdrawals,
        transfers
    ) { prof, deps, wdrs, trfs ->
        FinancialDashboardCalculator.compute(
            currentUserId = prof.userId,
            deposits = deps,
            withdrawals = wdrs,
            transfers = trfs
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, FinancialDashboardMetrics())

    fun computeDashboardWithTransactions(extraTxs: List<TransactionItem>): FinancialDashboardMetrics {
        return FinancialDashboardCalculator.compute(
            currentUserId = _userProfile.value.userId,
            deposits = _deposits.value,
            withdrawals = _withdrawals.value,
            transfers = _transfers.value,
            otherApprovedTransactions = extraTxs
        )
    }

    // Total fiat equivalent in USD using only available FX rates (never invented rates)
    val totalFiatEquivalentUsd: StateFlow<Double> = combine(fiatWallets, fxRatesState) { wallets, fx ->
        val avail = fx as? FxRatesState.Available
        wallets.sumOf { w ->
            FinancialCalculator.convertToUsdApprox(
                amount = w.availableBalance,
                currency = w.currency,
                usdToHtgRate = avail?.usdToHtg,
                usdtToUsdRate = avail?.usdtToUsd
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0.0)

    private var currentUid: String? = null
    private var sessionJobs = mutableListOf<Job>()
    private var recipientSearchJob: Job? = null

    init {
        refreshFxRates()
        viewModelScope.launch {
            while (true) {
                delay(120_000)
                refreshFxRates()
            }
        }
    }

    fun clearFeedback() {
        _actionMessage.value = null
        _actionError.value = null
    }

    fun setPendingDeepLinkReferralCode(code: String) {
        if (code.isNotBlank()) {
            _pendingDeepLinkReferralCode.value = code.trim().uppercase()
        }
    }

    fun clearPendingDeepLinkReferralCode() {
        _pendingDeepLinkReferralCode.value = ""
    }

    fun clearLastCompletedTransfer() {
        _lastCompletedTransfer.value = null
    }

    fun selectTransferRecipient(recipient: UserDirectoryEntry) {
        _preselectedTransferRecipient.value = recipient
    }

    fun consumePreselectedTransferRecipient() {
        _preselectedTransferRecipient.value = null
    }

    fun refreshFxRates() {
        viewModelScope.launch {
            fxService.fetchLiveRates()
        }
    }

    fun setPreferredCurrency(currency: OneCurrency) {
        _preferredCurrency.value = currency
    }

    fun refreshWalletsNow() {
        val uid = currentUid ?: return
        viewModelScope.launch {
            val fresh = repository.refreshFiatWallets(uid)
            _fiatWallets.value = fresh
        }
    }

    private fun handleStreamError(error: Throwable) {
        if (error is CancellationException) throw error
        android.util.Log.w("OneFinanceViewModel", "Stream sync warning", error)
        if (currentUid != null) {
            _actionError.value = "Synchronisation temporairement indisponible. Veuillez réessayer."
        }
    }

    fun connectSession(
        uid: String,
        displayName: String,
        email: String,
        emailVerified: Boolean,
        phoneNumber: String = "",
        photoUrl: String = "",
        pendingProfile: PendingOnboardingProfile? = null
    ) {
        signOutCleanup(preserveDeepLink = true)
        currentUid = uid
        if (pendingProfile != null) {
            _preferredCurrency.value = pendingProfile.preferredCurrency
        }
        viewModelScope.launch {
            val resolvedFirstName = pendingProfile?.firstName.orEmpty().trim()
            val resolvedLastName = pendingProfile?.lastName.orEmpty().trim()
            val resolvedDisplayName = pendingProfile?.fullName?.trim()?.takeIf { it.isNotBlank() } ?: displayName
            val resolvedPhone = pendingProfile?.phoneNumber?.trim()?.takeIf { it.isNotBlank() } ?: phoneNumber

            val isNewAccount = repository.ensureOneAccountInitialized(
                uid = uid,
                displayName = resolvedDisplayName,
                email = email,
                emailVerified = emailVerified,
                phoneNumber = resolvedPhone,
                photoUrl = photoUrl,
                firstName = resolvedFirstName,
                lastName = resolvedLastName
            )
            _actionMessage.value = if (isNewAccount) {
                "Compte ONE WALLET créé avec succès !"
            } else if (pendingProfile != null) {
                "Bon retour sur ONE WALLET ! Votre profil existant a été conservé."
            } else {
                "Connexion réussie. Bon retour sur ONE WALLET !"
            }

            sessionJobs += launch {
                repository.observeUserProfile(uid)
                    .catch { handleStreamError(it) }
                    .collect { _userProfile.value = it }
            }
            sessionJobs += launch {
                repository.observeFiatWallets(uid)
                    .catch { handleStreamError(it) }
                    .collect { _fiatWallets.value = it }
            }
            val approvedDepositStatuses = setOf("APPROVED", "COMPLETED", "CONFIRMED")
            sessionJobs += launch {
                repository.observeUserDeposits(uid)
                    .catch { handleStreamError(it) }
                    .collect { list ->
                        val prevApproved = _deposits.value.count { it.status.uppercase() in approvedDepositStatuses }
                        val newApproved = list.count { it.status.uppercase() in approvedDepositStatuses }
                        _deposits.value = list
                        if (newApproved > prevApproved) {
                            _fiatWallets.value = repository.refreshFiatWallets(uid)
                        }
                    }
            }
            sessionJobs += launch {
                repository.observeUserWithdrawals(uid)
                    .catch { handleStreamError(it) }
                    .collect { list ->
                        val inFlight = setOf("PENDING", "RESERVED", "PROCESSING")
                        val prevResolved = _withdrawals.value.count { it.status.uppercase() !in inFlight }
                        val newResolved = list.count { it.status.uppercase() !in inFlight }
                        _withdrawals.value = list
                        if (newResolved != prevResolved) {
                            _fiatWallets.value = repository.refreshFiatWallets(uid)
                        }
                    }
            }
            sessionJobs += launch {
                repository.observeUserTransfers(uid)
                    .catch { handleStreamError(it) }
                    .collect { list ->
                        val prevCount = _transfers.value.size
                        _transfers.value = list
                        if (list.size > prevCount) {
                            _fiatWallets.value = repository.refreshFiatWallets(uid)
                        }
                        val orderedCounterpartyIds = list.mapNotNull { tr ->
                            when {
                                tr.senderId == uid -> tr.recipientId
                                tr.recipientId == uid -> tr.senderId
                                else -> null
                            }?.takeIf { it.isNotBlank() && it != uid }
                        }.distinct().take(8)
                        if (orderedCounterpartyIds.isEmpty()) {
                            _recentBeneficiaries.value = emptyList()
                        } else {
                            val dirMap = repository.fetchDirectoryEntriesByIds(orderedCounterpartyIds)
                            _recentBeneficiaries.value = orderedCounterpartyIds.mapNotNull { cUid ->
                                dirMap[cUid]?.takeIf { it.isEligibleRecipient }
                            }
                        }
                    }
            }
            sessionJobs += launch {
                repository.observeVirtualCardRequest(uid)
                    .catch { handleStreamError(it) }
                    .collect { _cardRequest.value = it }
            }
            sessionJobs += launch {
                repository.observeUserKyc(uid)
                    .catch { handleStreamError(it) }
                    .collect { _kycSubmissions.value = it }
            }
            sessionJobs += launch {
                repository.observeSecurityLogs(uid)
                    .catch { handleStreamError(it) }
                    .collect { _securityLogs.value = it }
            }

            // Provider readiness & Parrainage/Cashback collectors
            sessionJobs += launch {
                repository.observeProviderConfig()
                    .catch { handleStreamError(it) }
                    .collect { _providerConfig.value = it }
            }
            sessionJobs += launch {
                repository.observeReferralConfig()
                    .catch { handleStreamError(it) }
                    .collect { _referralConfig.value = it }
            }
            sessionJobs += launch {
                repository.observeReferralWallet(uid)
                    .catch { handleStreamError(it) }
                    .collect { _referralWallet.value = it }
            }
            sessionJobs += launch {
                repository.observeMyInvitedReferrals(uid)
                    .catch { handleStreamError(it) }
                    .collect { _invitedReferrals.value = it }
            }
            sessionJobs += launch {
                repository.observeMySponsorReferral(uid)
                    .catch { handleStreamError(it) }
                    .collect { _mySponsorReferral.value = it }
            }
            sessionJobs += launch {
                repository.observeReferralTransactions(uid)
                    .catch { handleStreamError(it) }
                    .collect { _referralTransactions.value = it }
            }

            val cleanRef = pendingProfile?.referralCode.orEmpty().trim()
            if (cleanRef.isNotBlank() && !repository.hasReferralSponsor(uid)) {
                val loadedProfile = _userProfile.value.takeIf { it.userId == uid }
                    ?: OneUserProfile(
                        userId = uid,
                        displayName = resolvedDisplayName,
                        email = email,
                        emailVerified = emailVerified
                    )
                repository.applyReferralCode(
                    currentProfile = loadedProfile,
                    rawCodeOrLink = cleanRef,
                    emailVerified = emailVerified
                )
            }

            if (emailVerified && email.equals(AdminConfig.ADMIN_EMAIL, ignoreCase = true)) {
                sessionJobs += launch {
                    repository.observeAllDepositsForAdmin()
                        .catch { handleStreamError(it) }
                        .collect { _adminDeposits.value = it }
                }
                sessionJobs += launch {
                    repository.observeAllWithdrawalsForAdmin()
                        .catch { handleStreamError(it) }
                        .collect { _adminWithdrawals.value = it }
                }
                sessionJobs += launch {
                    repository.observeAllKycForAdmin()
                        .catch { handleStreamError(it) }
                        .collect { _adminKycList.value = it }
                }
                sessionJobs += launch {
                    repository.observeAllReferralsForAdmin()
                        .catch { handleStreamError(it) }
                        .collect { _adminReferrals.value = it }
                }
            }
        }
    }

    fun signOutCleanup(preserveDeepLink: Boolean = false) {
        currentUid = null
        recipientSearchJob?.cancel()
        recipientSearchJob = null
        sessionJobs.forEach { it.cancel() }
        sessionJobs.clear()
        _networkLoadingState.value = NetworkRequestLoadingState()
        _userProfile.value = OneUserProfile()
        _fiatWallets.value = OneCurrency.entries.map { FiatWalletBalance(currency = it) }
        _deposits.value = emptyList()
        _withdrawals.value = emptyList()
        _transfers.value = emptyList()
        _recentBeneficiaries.value = emptyList()
        _preselectedTransferRecipient.value = null
        _lastCompletedTransfer.value = null
        _cardRequest.value = null
        _kycSubmissions.value = emptyList()
        _securityLogs.value = emptyList()
        _referralConfig.value = ReferralConfig()
        _providerConfig.value = ProviderConfig()
        _referralWallet.value = ReferralWallet()
        _invitedReferrals.value = emptyList()
        _mySponsorReferral.value = null
        _referralTransactions.value = emptyList()
        _adminDeposits.value = emptyList()
        _adminWithdrawals.value = emptyList()
        _adminKycList.value = emptyList()
        _adminReferrals.value = emptyList()
        _recipientMatches.value = emptyList()
        _adminReconciliationSummary.value = null
        _adminAuditReport.value = null
        _activeTranzakSession.value = null
        _tranzakSessions.value = emptyList()
        _isTranzakLoading.value = false
        if (!preserveDeepLink) {
            _pendingDeepLinkReferralCode.value = ""
        }
    }

    // B-bis. TRANZAK GATEWAY DEPOSIT (Server-verified only; never confirmed from redirect alone)
    fun initiateTranzakDeposit(
        paymentMethod: String,
        currency: OneCurrency,
        amount: Double,
        onPaymentUrlReady: (String) -> Unit = {}
    ) {
        if (_isTranzakLoading.value || _isBusy.value) return
        if (currentUid == null) return
        if (amount <= 0.0) {
            _actionError.value = "Veuillez saisir un montant valide."
            return
        }
        viewModelScope.launch {
            _isTranzakLoading.value = true
            try {
                val reference = LedgerHashUtils.newReferenceCode("TZK")
                val res = tranzakClient.createCheckout(
                    amount = amount,
                    currency = currency,
                    paymentMethod = paymentMethod,
                    customerName = _userProfile.value.displayName,
                    customerEmail = _userProfile.value.email,
                    reference = reference
                )
                res.onSuccess { session ->
                    _activeTranzakSession.value = session
                    _tranzakSessions.value = listOf(session) +
                        _tranzakSessions.value.filterNot { it.transactionId == session.transactionId }
                    _actionMessage.value = "Session Tranzak ${session.reference} créée (en attente de confirmation serveur)."
                    session.paymentUrl?.let { url ->
                        if (url.startsWith("https://")) {
                            onPaymentUrlReady(url)
                        }
                    }
                }.onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Impossible d'initier le paiement Tranzak."
                }
            } finally {
                _isTranzakLoading.value = false
            }
        }
    }

    fun verifyTranzakDeposit(
        transactionId: String,
        forceProviderVerify: Boolean = true
    ) {
        if (transactionId.isBlank() || _isTranzakLoading.value) return
        viewModelScope.launch {
            _isTranzakLoading.value = true
            try {
                val res = tranzakClient.verifyPaymentOnServer(transactionId, forceProviderVerify)
                res.onSuccess { session ->
                    _activeTranzakSession.value = session
                    _tranzakSessions.value = listOf(session) +
                        _tranzakSessions.value.filterNot { it.transactionId == session.transactionId }
                    when (session.status.lowercase()) {
                        "completed", "successful", "succeeded" -> {
                            _actionMessage.value = "Paiement ${session.reference} confirmé par le serveur !"
                            refreshWalletsNow()
                        }
                        "failed", "declined", "cancelled" -> {
                            _actionError.value = session.failureReason
                                ?: "Paiement Tranzak échoué ou refusé."
                        }
                        else -> {
                            _actionMessage.value = "Paiement ${session.reference} toujours en cours de vérification serveur."
                        }
                    }
                }.onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Impossible de vérifier le paiement sur le serveur."
                }
            } finally {
                _isTranzakLoading.value = false
            }
        }
    }

    /**
     * Silent status check used while the in-app payment page is open: no
     * spinner and no "still pending" message, only the final outcome.
     */
    suspend fun pollTranzakDeposit(transactionId: String, forceProviderVerify: Boolean = false) {
        if (transactionId.isBlank()) return
        val previous = _tranzakSessions.value.firstOrNull { it.transactionId == transactionId }
        tranzakClient.verifyPaymentOnServer(transactionId, forceProviderVerify).onSuccess { session ->
            _activeTranzakSession.value = session
            _tranzakSessions.value = listOf(session) +
                _tranzakSessions.value.filterNot { it.transactionId == session.transactionId }
            val changed = previous?.status != session.status || previous.credited != session.credited
            if (!changed) return@onSuccess
            when (session.status.lowercase()) {
                "completed", "successful", "succeeded" -> {
                    _actionMessage.value = "Paiement ${session.reference} confirmé par le serveur !"
                    refreshWalletsNow()
                }
                "failed", "declined", "cancelled" -> {
                    _actionError.value = session.failureReason ?: "Paiement Tranzak échoué ou refusé."
                }
            }
        }
    }

    fun handleTranzakReturnDeepLink(transactionId: String) {
        if (transactionId.isBlank()) return
        val current = _activeTranzakSession.value
        if (current?.transactionId == transactionId) {
            _activeTranzakSession.value = current.copy(status = "pending")
        }
        verifyTranzakDeposit(transactionId, forceProviderVerify = false)
    }

    fun refreshTranzakSessions() {
        if (currentUid == null) return
        viewModelScope.launch {
            val res = tranzakClient.listServerPayments()
            res.onSuccess { list ->
                _tranzakSessions.value = list
                val currentActiveId = _activeTranzakSession.value?.transactionId
                if (currentActiveId != null) {
                    list.firstOrNull { it.transactionId == currentActiveId }?.let { updated ->
                        _activeTranzakSession.value = updated
                    }
                } else {
                    list.firstOrNull { it.status.equals("pending", ignoreCase = true) }?.let { pending ->
                        _activeTranzakSession.value = pending
                    }
                }
            }
        }
    }

    // B. ONE DEPOSIT — Manual MonCash / NatCash with proof screenshot & admin validation
    fun submitManualDeposit(
        rail: PaymentRail,
        currency: OneCurrency,
        amount: Double,
        transactionNumber: String,
        proofImageData: String,
        note: String,
        onSubmitted: (DepositRecord) -> Unit = {}
    ) {
        if (_isBusy.value) return
        val uid = currentUid ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _networkLoadingState.value = _networkLoadingState.value.copy(isSubmittingDeposit = true)
            try {
                val res = repository.submitManualDeposit(
                    uid = uid,
                    userName = _userProfile.value.displayName,
                    rail = rail,
                    currency = currency,
                    amount = amount,
                    transactionNumber = transactionNumber,
                    proofImageData = proofImageData,
                    note = note
                )
                res.onSuccess { rec ->
                    _actionMessage.value = "Demande ${rec.referenceCode} envoyée. Statut : En attente de validation."
                    onSubmitted(rec)
                }.onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Impossible d'enregistrer la demande de dépôt."
                }
            } finally {
                _networkLoadingState.value = _networkLoadingState.value.copy(isSubmittingDeposit = false)
                _isBusy.value = false
            }
        }
    }

    // C. ONE WITHDRAW (Manual MonCash / NatCash)
    fun submitWithdrawal(
        rail: PaymentRail,
        currency: OneCurrency,
        amount: Double,
        destinationAccount: String,
        pin: String,
        idempotencyKey: String,
        onSubmitted: (WithdrawalRecord) -> Unit = {}
    ) {
        if (_isBusy.value) return
        val uid = currentUid ?: return
        val fx = fxRatesState.value as? FxRatesState.Available
        viewModelScope.launch {
            _isBusy.value = true
            _networkLoadingState.value = _networkLoadingState.value.copy(isSubmittingWithdrawal = true)
            try {
                val res = repository.submitWithdrawalRequest(
                    uid = uid,
                    userProfile = _userProfile.value,
                    rail = rail,
                    currency = currency,
                    amount = amount,
                    destinationAccount = destinationAccount,
                    pin = pin,
                    usdToHtgRate = fx?.usdToHtg,
                    usdtToUsdRate = fx?.usdtToUsd,
                    idempotencyKey = idempotencyKey
                )
                res.onSuccess { rec ->
                    _actionMessage.value = "Retrait ${rec.referenceCode} soumis avec succès."
                    refreshWalletsNow()
                    onSubmitted(rec)
                }.onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Échec du retrait."
                }
            } finally {
                _networkLoadingState.value = _networkLoadingState.value.copy(isSubmittingWithdrawal = false)
                _isBusy.value = false
            }
        }
    }

    // E. ONE CARD (Bientôt disponible)
    fun joinVirtualCardWaitlist(holderName: String) {
        if (_isBusy.value) return
        val uid = currentUid ?: return
        val cleanName = holderName.ifBlank { _userProfile.value.displayName }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.registerVirtualCardWaitlist(uid, cleanName)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Pré-inscription ONE Card enregistrée (Service bientôt disponible)."
            }.onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Impossible d'enregistrer la demande."
            }
        }
    }

    // G. ONE TRANSFER (Search, Active Check, Biometrics / PIN, Idempotent Execution)
    fun searchRecipients(query: String) {
        val uid = currentUid ?: return
        recipientSearchJob?.cancel()
        val trimmed = query.trim()
        val digits = PhoneNumberHelper.normalize(trimmed)
        if (trimmed.length < 3 && digits.length < 4) {
            _recipientMatches.value = emptyList()
            _networkLoadingState.value = _networkLoadingState.value.copy(isSearchingRecipients = false)
            return
        }
        recipientSearchJob = viewModelScope.launch {
            _networkLoadingState.value = _networkLoadingState.value.copy(isSearchingRecipients = true)
            try {
                repository.searchRecipient(trimmed, uid).onSuccess {
                    _recipientMatches.value = it
                }.onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Erreur lors de la recherche du destinataire."
                }
            } finally {
                _networkLoadingState.value = _networkLoadingState.value.copy(isSearchingRecipients = false)
            }
        }
    }

    fun verifyRecipientForTransfer(
        recipientUid: String,
        onVerified: (UserDirectoryEntry) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _networkLoadingState.value = _networkLoadingState.value.copy(isSearchingRecipients = true)
            try {
                repository.verifyRecipientActive(recipientUid)
                    .onSuccess { onVerified(it) }
                    .onFailure { err ->
                        val msg = err.localizedMessage ?: "Ce compte destinataire est introuvable ou inactif."
                        _actionError.value = msg
                        onError(msg)
                    }
            } finally {
                _networkLoadingState.value = _networkLoadingState.value.copy(isSearchingRecipients = false)
            }
        }
    }

    fun verifyQrRecipient(
        rawQrContent: String,
        onVerified: (UserDirectoryEntry, com.example.data.ParsedOneQrPayload) -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = currentUid ?: run {
            onError("Session expirée. Veuillez vous reconnecter.")
            return
        }
        val parsedResult = com.example.data.OneQrPaymentParser.parse(rawQrContent)
        val parsed = parsedResult.getOrElse { err ->
            val msg = err.localizedMessage ?: "QR Code ONE WALLET invalide."
            onError(msg)
            return
        }

        viewModelScope.launch {
            _networkLoadingState.value = _networkLoadingState.value.copy(isSearchingRecipients = true)
            try {
                repository.verifyActiveRecipientByOneId(parsed.oneId, uid)
                    .onSuccess { recipient -> onVerified(recipient, parsed) }
                    .onFailure { err ->
                        val msg = err.localizedMessage ?: "Impossible de vérifier le bénéficiaire ONE WALLET."
                        onError(msg)
                    }
            } finally {
                _networkLoadingState.value = _networkLoadingState.value.copy(isSearchingRecipients = false)
            }
        }
    }

    fun executeTransfer(
        recipient: UserDirectoryEntry,
        currency: OneCurrency,
        amount: Double,
        note: String,
        pin: String,
        biometricVerified: Boolean = false,
        idempotencyKey: String,
        onSuccess: (TransferRecord) -> Unit = {}
    ) {
        if (biometricVerified) {
            _actionError.value = "La confirmation biométrique n'est pas encore vérifiée par le serveur. Utilisez votre PIN."
            return
        }
        if (_isBusy.value) return
        val uid = currentUid ?: return
        val fx = fxRatesState.value as? FxRatesState.Available
        val recentOutgoing = _transfers.value
            .filter { it.senderId == uid }
            .map { it.createdAt }
        viewModelScope.launch {
            _isBusy.value = true
            _networkLoadingState.value = _networkLoadingState.value.copy(isExecutingTransfer = true)
            try {
                val res = repository.executeOneTransfer(
                    senderProfile = _userProfile.value,
                    recipient = recipient,
                    currency = currency,
                    amount = amount,
                    note = note,
                    pin = pin,
                    biometricVerified = biometricVerified,
                    idempotencyKey = idempotencyKey,
                    recentOutgoingTimestamps = recentOutgoing,
                    usdToHtgRate = fx?.usdToHtg,
                    usdtToUsdRate = fx?.usdtToUsd
                )
                res.onSuccess { rec ->
                    _lastCompletedTransfer.value = rec
                    _actionMessage.value = "Transfert ${rec.referenceCode} envoyé à ${rec.recipientName}."
                    refreshWalletsNow()
                    onSuccess(rec)
                }.onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Échec du transfert."
                }
            } finally {
                _networkLoadingState.value = _networkLoadingState.value.copy(isExecutingTransfer = false)
                _isBusy.value = false
            }
        }
    }

    // H. PARRAINAGE & CASHBACK
    fun applyReferralCode(
        rawCodeOrLink: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_isBusy.value) return
        if (currentUid == null) return
        val isVerified = _userProfile.value.emailVerified
        viewModelScope.launch {
            _isBusy.value = true
            _networkLoadingState.value = _networkLoadingState.value.copy(isSubmittingReferral = true)
            try {
                val res = repository.applyReferralCode(
                    currentProfile = _userProfile.value,
                    rawCodeOrLink = rawCodeOrLink,
                    emailVerified = isVerified
                )
                res.onSuccess {
                    _pendingDeepLinkReferralCode.value = ""
                    _actionMessage.value = if (isVerified) {
                        "Parrainage validé et points attribués !"
                    } else {
                        "Code de parrainage enregistré."
                    }
                    onSuccess()
                }.onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Impossible d'appliquer ce code de parrainage."
                }
            } finally {
                _networkLoadingState.value = _networkLoadingState.value.copy(isSubmittingReferral = false)
                _isBusy.value = false
            }
        }
    }

    fun validateMyPendingReferral() {
        if (_isBusy.value) return
        val uid = currentUid ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _networkLoadingState.value = _networkLoadingState.value.copy(isSubmittingReferral = true)
            try {
                repository.validateAndAwardReferral(uid)
                    .onSuccess {
                        _actionMessage.value = "Parrainage validé et points crédités !"
                    }
                    .onFailure { err ->
                        _actionError.value = err.localizedMessage ?: "Impossible de valider ce parrainage."
                    }
            } finally {
                _networkLoadingState.value = _networkLoadingState.value.copy(isSubmittingReferral = false)
                _isBusy.value = false
            }
        }
    }

    fun convertPointsToCashback(
        points: Int,
        onSuccess: (Double) -> Unit = {}
    ) {
        if (_isBusy.value) return
        val uid = currentUid ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _networkLoadingState.value = _networkLoadingState.value.copy(isConvertingCashback = true)
            try {
                val res = repository.convertReferralPointsToCashback(
                    uid = uid,
                    oneId = _userProfile.value.oneId,
                    pointsToConvert = points
                )
                res.onSuccess { creditedUsd ->
                    _actionMessage.value = "+$${"%.2f".format(creditedUsd)} USD crédité dans votre solde principal ONE WALLET !"
                    refreshWalletsNow()
                    onSuccess(creditedUsd)
                }.onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Échec de la conversion en cashback."
                }
            } finally {
                _networkLoadingState.value = _networkLoadingState.value.copy(isConvertingCashback = false)
                _isBusy.value = false
            }
        }
    }

    // PROFILE CONTACT & SECURITY
    fun updateContactAndPhoto(
        phoneNumber: String,
        photoDataUrl: String?,
        displayName: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        if (_isBusy.value) return
        val uid = currentUid ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.updateContactAndPhoto(uid, phoneNumber, photoDataUrl, displayName)
                    .onSuccess {
                        _actionMessage.value = "Informations personnelles enregistrées."
                        onSuccess()
                    }
                    .onFailure { err ->
                        _actionError.value = err.localizedMessage ?: "Impossible de mettre à jour le profil."
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun applyPendingOnboardingProfile(
        displayName: String,
        phoneNumber: String,
        preferredCurrency: OneCurrency,
        referralCode: String
    ) {
        val uid = currentUid ?: return
        _preferredCurrency.value = preferredCurrency
        viewModelScope.launch {
            val cleanName = displayName.trim().takeIf { it.isNotBlank() }
            val cleanPhone = phoneNumber.trim()
            if (cleanName != null || cleanPhone.isNotBlank()) {
                repository.updateContactAndPhoto(
                    uid = uid,
                    phoneNumber = cleanPhone,
                    photoDataUrl = null,
                    displayName = cleanName
                )
            }
            val cleanRef = referralCode.trim()
            if (cleanRef.isNotBlank()) {
                repository.applyReferralCode(
                    currentProfile = _userProfile.value,
                    rawCodeOrLink = cleanRef,
                    emailVerified = _userProfile.value.emailVerified
                )
            }
        }
    }

    fun setupPin(newPin: String, onSuccess: () -> Unit = {}) {
        if (_isBusy.value) return
        val uid = currentUid ?: return
        if (newPin.length !in 4..6 || !newPin.all { it.isDigit() }) {
            _actionError.value = "Le code PIN doit contenir entre 4 et 6 chiffres."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.setupOrUpdatePin(uid, newPin)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Code PIN de sécurité enregistré."
                onSuccess()
            }.onFailure { err ->
                _actionError.value = err.localizedMessage
            }
        }
    }

    fun updateSecurityPref(field: String, value: Boolean) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            repository.updateSecurityPreference(uid, field, value)
        }
    }

    fun updateLimits(singleUsd: Double, dailyUsd: Double) {
        if (_isBusy.value) return
        val uid = currentUid ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateTransactionLimits(uid, singleUsd, dailyUsd)
                .onSuccess { _actionMessage.value = "Limites de sécurité mises à jour." }
                .onFailure { _actionError.value = it.localizedMessage }
            _isBusy.value = false
        }
    }

    fun submitKyc(
        fullName: String,
        documentType: String,
        documentNumber: String,
        country: String,
        documentPhotoUri: String
    ) {
        if (_isBusy.value) return
        val uid = currentUid ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitKyc(uid, fullName, documentType, documentNumber, country, documentPhotoUri)
                .onSuccess { _actionMessage.value = "Dossier KYC envoyé pour vérification." }
                .onFailure { _actionError.value = it.localizedMessage }
            _isBusy.value = false
        }
    }

    // ADMIN RESOLUTIONS
    fun adminResolveDeposit(depositId: String, approve: Boolean, note: String = "") {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminResolveDeposit(depositId, approve, note.ifBlank { if (approve) "Vérifié" else "Preuve invalide" })
                .onSuccess {
                    _actionMessage.value = if (approve) "Dépôt approuvé et crédité." else "Dépôt refusé."
                    refreshWalletsNow()
                }
                .onFailure { _actionError.value = it.localizedMessage }
            _isBusy.value = false
        }
    }

    fun adminRunBalanceReconciliation() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.adminAuditAndReconcileBalances()
                    .onSuccess { summary ->
                        _adminReconciliationSummary.value = summary
                        _actionMessage.value = summary
                        refreshWalletsNow()
                    }
                    .onFailure { err ->
                        _actionError.value = err.localizedMessage ?: "Échec de la réconciliation des soldes."
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun runNonDestructiveFinancialAudit() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.auditFinancialConsistencyReport()
                    .onSuccess { report ->
                        _adminAuditReport.value = report
                        _adminReconciliationSummary.value = report.summaryMessage
                        _actionMessage.value = report.summaryMessage
                    }
                    .onFailure { err ->
                        _actionError.value = err.localizedMessage ?: "Échec de l'audit de cohérence."
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adminResolveWithdrawal(withdrawalId: String, approve: Boolean, note: String = "") {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminResolveWithdrawal(withdrawalId, approve, note.ifBlank { if (approve) "Envoyé" else "Refusé" })
                .onSuccess {
                    _actionMessage.value = if (approve) "Retrait marqué comme envoyé." else "Retrait refusé et recrédité."
                    refreshWalletsNow()
                }
                .onFailure { _actionError.value = it.localizedMessage }
            _isBusy.value = false
        }
    }

    fun adminResolveKyc(submissionId: String, approve: Boolean, note: String = "") {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminResolveKyc(submissionId, approve, note.ifBlank { if (approve) "Document validé" else "Document illisible" })
                .onSuccess { _actionMessage.value = if (approve) "KYC validé." else "KYC refusé." }
                .onFailure { _actionError.value = it.localizedMessage }
            _isBusy.value = false
        }
    }

    fun adminValidateReferral(referralId: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.validateAndAwardReferral(referralId)
                .onSuccess { _actionMessage.value = "Parrainage validé et points crédités." }
                .onFailure { _actionError.value = it.localizedMessage }
            _isBusy.value = false
        }
    }

    fun adminRejectReferral(referralId: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminRejectReferral(referralId)
                .onSuccess { _actionMessage.value = "Parrainage refusé." }
                .onFailure { _actionError.value = it.localizedMessage }
            _isBusy.value = false
        }
    }

    fun adminUpdateReferralConfig(config: ReferralConfig) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminUpdateReferralConfig(config)
                .onSuccess { _actionMessage.value = "Taux parrainage & cashback mis à jour." }
                .onFailure { _actionError.value = it.localizedMessage }
            _isBusy.value = false
        }
    }

    override fun onCleared() {
        signOutCleanup()
        super.onCleared()
    }
}
