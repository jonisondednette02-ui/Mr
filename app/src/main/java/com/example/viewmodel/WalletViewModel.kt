package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlchemyNetworkStatus
import com.example.data.CryptoMarketService
import com.example.data.FirestoreWalletRepository
import com.example.data.MarketApiState
import com.example.model.AdminConfig
import com.example.model.AppScreen
import com.example.model.CryptoAsset
import com.example.model.NetworkInfo
import com.example.model.TransactionItem
import com.example.model.WalletNotification
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

data class SendUiState(
    val selectedAssetSymbol: String = "BTC",
    val recipient: String = "",
    val recipientAddressShort: String = "",
    val amountInput: String = "",
    val note: String = "",
    val gasFeeUsd: Double = 2.45,
    val gasSpeed: String = "Normal",
    val network: String = "Bitcoin Mainnet",
    val isSending: Boolean = false,
    val showSuccessDialog: Boolean = false,
    val lastSentTx: TransactionItem? = null
)

class WalletViewModel(
    private val repository: FirestoreWalletRepository
) : ViewModel() {

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _assets = MutableStateFlow<List<CryptoAsset>>(emptyList())
    val assets: StateFlow<List<CryptoAsset>> = _assets.asStateFlow()

    private val _transactions = MutableStateFlow<List<TransactionItem>>(emptyList())
    val transactions: StateFlow<List<TransactionItem>> = _transactions.asStateFlow()

    val networks: List<NetworkInfo> = repository.networks
    private val _selectedNetwork = MutableStateFlow(networks.first())
    val selectedNetwork: StateFlow<NetworkInfo> = _selectedNetwork.asStateFlow()

    val marketService = CryptoMarketService()
    val marketApiState: StateFlow<MarketApiState> = marketService.marketState

    private val _tradingPairs = MutableStateFlow(repository.tradingPairs)

    private val _alchemyStatus = MutableStateFlow(AlchemyNetworkStatus())
    val alchemyStatus: StateFlow<AlchemyNetworkStatus> = _alchemyStatus.asStateFlow()

    val totalBalanceUsd: StateFlow<Double> = assets.combine(selectedNetwork) { assetList, network ->
        if (assetList.isEmpty()) {
            0.0
        } else if (network.id == "multi") {
            assetList.sumOf { it.balanceUsd }
        } else {
            val filtered = assetList.filter {
                it.network.contains(network.name, ignoreCase = true) || it.symbol == network.symbol
            }
            if (filtered.isEmpty()) assetList.sumOf { it.balanceUsd } else filtered.sumOf { it.balanceUsd }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0.0)

    val portfolioChange24hText: StateFlow<String> = assets.combine(totalBalanceUsd) { assetList, totalUsd ->
        if (totalUsd <= 0.0 || assetList.isEmpty()) {
            "+$0.00 (0.00%) 24h"
        } else {
            val totalProfitUsd = assetList.sumOf { asset ->
                val assetTotal = asset.balance * asset.currentPriceUsd
                assetTotal * (asset.change24hPercent / 100.0)
            }
            val weightedPercent = if (totalUsd > 0) (totalProfitUsd / totalUsd) * 100.0 else 0.0
            val sign = if (totalProfitUsd >= 0) "+" else "-"
            val absUsd = abs(totalProfitUsd)
            val absPercent = abs(weightedPercent)
            String.format("%s$%.2f (%s%.2f%%) 24h", sign, absUsd, sign, absPercent)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, "+$0.00 (0.00%) 24h")

    private val _sendState = MutableStateFlow(SendUiState())
    val sendState: StateFlow<SendUiState> = _sendState.asStateFlow()

    private val _userNotification = MutableStateFlow<String?>(null)
    val userNotification: StateFlow<String?> = _userNotification.asStateFlow()

    private val _activityFilter = MutableStateFlow("All")
    val activityFilter: StateFlow<String> = _activityFilter.asStateFlow()

    private val _notifications = MutableStateFlow<List<WalletNotification>>(emptyList())
    val notifications: StateFlow<List<WalletNotification>> = _notifications.asStateFlow()

    val unreadNotificationsCount: StateFlow<Int> = _notifications.map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _allUsersAdmin = MutableStateFlow<List<Map<String, Any>>>(emptyList())
    val allUsersAdmin: StateFlow<List<Map<String, Any>>> = _allUsersAdmin.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private var currentUid: String? = null
    private var assetsJob: Job? = null
    private var transactionsJob: Job? = null
    private var notificationsJob: Job? = null
    private var adminUsersJob: Job? = null

    init {
        refreshMarketData()
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                refreshMarketData()
            }
        }
        refreshAlchemyWeb3()
    }

    fun refreshMarketData() {
        viewModelScope.launch {
            val result = marketService.fetchRealMarketData()
            result.onSuccess { pairs ->
                _tradingPairs.value = pairs
                val currentAssets = _assets.value
                if (currentAssets.isNotEmpty()) {
                    _assets.value = currentAssets.map { asset ->
                        val matchingPair = pairs.find { it.baseAsset.equals(asset.symbol, ignoreCase = true) }
                        if (matchingPair != null) {
                            asset.copy(
                                currentPriceUsd = matchingPair.price,
                                change24hPercent = matchingPair.change24h,
                                sparkline = matchingPair.sparkline
                            )
                        } else asset
                    }
                }
            }
        }
    }

    private fun handleStreamError(error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        android.util.Log.w("WalletViewModel", "Stream sync warning", error)
        if (currentUid != null) {
            _userNotification.value = "Synchronisation temporairement indisponible. Veuillez réessayer."
        }
    }

    fun observeAdminData() {
        adminUsersJob?.cancel()
        adminUsersJob = viewModelScope.launch {
            repository.observeAllUsers()
                .catch { handleStreamError(it) }
                .collect { _allUsersAdmin.value = it }
        }
    }

    fun signOutCleanup() {
        currentUid = null
        listOf(assetsJob, transactionsJob, notificationsJob, adminUsersJob).forEach { it?.cancel() }
        _assets.value = emptyList()
        _transactions.value = emptyList()
        _notifications.value = emptyList()
        _allUsersAdmin.value = emptyList()
        _isAdmin.value = false
    }

    fun connectUserSession(
        uid: String,
        displayName: String,
        email: String = "",
        emailVerified: Boolean = false
    ) {
        currentUid = uid
        viewModelScope.launch {
            repository.initializeUserIfNeeded(uid, displayName, email)
            val isAdminUser = emailVerified && email.equals(AdminConfig.ADMIN_EMAIL, ignoreCase = true)
            _isAdmin.value = isAdminUser
            assetsJob?.cancel()
            transactionsJob?.cancel()
            notificationsJob?.cancel()
            if (isAdminUser) {
                observeAdminData()
            }

            assetsJob = launch {
                repository.observeAssets(uid)
                    .catch { handleStreamError(it) }
                    .collect { list ->
                        val currentPairs = _tradingPairs.value
                        _assets.value = if (currentPairs.isNotEmpty()) {
                            list.map { asset ->
                                val mp = currentPairs.find { it.baseAsset.equals(asset.symbol, ignoreCase = true) }
                                if (mp != null) asset.copy(currentPriceUsd = mp.price, change24hPercent = mp.change24h, sparkline = mp.sparkline) else asset
                            }
                        } else list
                    }
            }

            transactionsJob = launch {
                repository.observeTransactions(uid)
                    .catch { handleStreamError(it) }
                    .collect { list ->
                        _transactions.value = list
                    }
            }

            notificationsJob = launch {
                repository.observeUserNotifications(uid)
                    .catch { handleStreamError(it) }
                    .collect { notifs ->
                        _notifications.value = notifs
                    }
            }
        }
    }

    private fun refreshAlchemyWeb3() {
        viewModelScope.launch {
            val status = repository.alchemyClient.getNetworkStatus()
            _alchemyStatus.value = status
            if (status.isConnected) {
                val computedFeeUsd = Math.round((status.gasPriceGwei * 0.08) * 100.0) / 100.0
                _sendState.update { it.copy(gasFeeUsd = computedFeeUsd.coerceIn(1.5, 9.0)) }
            }
        }
    }

    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun selectNetwork(network: NetworkInfo) {
        _selectedNetwork.value = network
        _userNotification.value = "Réseau sélectionné : ${network.name}"
    }

    fun clearNotification() {
        _userNotification.value = null
    }

    fun setActivityFilter(filter: String) {
        _activityFilter.value = filter
    }

    fun updateSendAsset(symbol: String) {
        val asset = assets.value.find { it.symbol.equals(symbol, ignoreCase = true) }
        _sendState.update {
            it.copy(
                selectedAssetSymbol = symbol,
                network = asset?.network ?: it.network
            )
        }
    }

    fun updateSendRecipient(recipient: String) {
        val addressShort = if (recipient.startsWith("0x") && recipient.length > 10) {
            recipient.take(6) + "..." + recipient.takeLast(4)
        } else if (recipient.contains(".eth") || recipient.contains(".sol")) {
            "0x" + recipient.hashCode().toString(16).take(4).uppercase() + "..."
        } else {
            "ONE"
        }
        _sendState.update { it.copy(recipient = recipient, recipientAddressShort = addressShort) }
    }

    fun updateSendAmount(amount: String) {
        _sendState.update { it.copy(amountInput = amount) }
    }

    fun updateSendNote(note: String) {
        _sendState.update { it.copy(note = note) }
    }

    fun updateSendGasSpeed(speed: String) {
        val baseFee = _alchemyStatus.value.gasPriceGwei * 0.08
        val fee = when (speed) {
            "Fast" -> baseFee * 1.5
            "Instant" -> baseFee * 2.0
            else -> baseFee
        }
        _sendState.update {
            it.copy(
                gasSpeed = speed,
                gasFeeUsd = Math.round(fee * 100.0) / 100.0
            )
        }
    }

    fun executeSend() {
        val state = _sendState.value
        if (state.isSending) return
        val amount = state.amountInput.toDoubleOrNull() ?: 0.0
        if (!amount.isFinite() || amount <= 0.0) {
            _userNotification.value = "Veuillez saisir un montant valide"
            return
        }
        if (state.recipient.isBlank()) {
            _userNotification.value = "Veuillez renseigner une adresse ou un destinataire"
            return
        }

        val asset = assets.value.find { it.symbol.equals(state.selectedAssetSymbol, ignoreCase = true) }
        if (asset == null || asset.balance < amount) {
            _userNotification.value = "Solde ${state.selectedAssetSymbol} insuffisant"
            return
        }

        val uid = currentUid ?: run {
            _userNotification.value = "Connectez-vous pour envoyer des cryptos"
            return
        }

        viewModelScope.launch {
            _sendState.update { it.copy(isSending = true) }
            val success = repository.sendCrypto(
                uid = uid,
                assetSymbol = state.selectedAssetSymbol,
                recipient = state.recipient,
                amount = amount,
                note = state.note,
                network = state.network,
                feeUsd = state.gasFeeUsd
            )
            if (success) {
                val latestTx = _transactions.value.firstOrNull()
                _sendState.update {
                    it.copy(
                        isSending = false,
                        showSuccessDialog = true,
                        lastSentTx = latestTx
                    )
                }
            } else {
                _sendState.update { it.copy(isSending = false) }
                _userNotification.value = "Échec de l'envoi"
            }
        }
    }

    fun dismissSendSuccess() {
        _sendState.update { it.copy(showSuccessDialog = false) }
        _currentScreen.value = AppScreen.HOME
    }

    fun markNotificationRead(id: String) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            repository.markNotificationAsRead(uid, id)
        }
    }

    fun markAllNotificationsRead() {
        val uid = currentUid ?: return
        viewModelScope.launch {
            repository.markAllNotificationsAsRead(uid)
            _userNotification.value = "Toutes les notifications marquées comme lues"
        }
    }

    fun deleteNotification(id: String) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            repository.deleteNotification(uid, id)
        }
    }

    fun clearReadNotifications() {
        val uid = currentUid ?: return
        viewModelScope.launch {
            repository.deleteReadNotifications(uid)
            _userNotification.value = "Notifications lues supprimées"
        }
    }

    override fun onCleared() {
        signOutCleanup()
        super.onCleared()
    }
}
