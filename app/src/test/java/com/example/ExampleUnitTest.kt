package com.example

import com.example.data.AlchemyWeb3Client
import com.example.data.FinancialCalculator
import com.example.data.FxRatesState
import com.example.data.LedgerHashUtils
import com.example.data.ManualDepositValidator
import com.example.data.PasswordSecurityHelper
import com.example.data.PinSecurityHelper
import com.example.data.ReceiptUtils
import com.example.model.AppScreen
import com.example.model.DepositRecord
import com.example.model.OneCurrency
import com.example.model.PaymentRail
import com.example.model.TransactionItem
import com.example.model.TransactionType
import com.example.model.VirtualCardRequestRecord
import com.example.model.WalletNotification
import com.example.viewmodel.NetworkRequestLoadingState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun `pin security helper salts hashes and verifies correctly`() {
    val salt1 = PinSecurityHelper.generateSalt()
    val salt2 = PinSecurityHelper.generateSalt()
    assertNotEquals(salt1, salt2)

    val hash = PinSecurityHelper.hashPin("4829", salt1)
    assertTrue(PinSecurityHelper.verifyPin("4829", hash, salt1))
    assertFalse(PinSecurityHelper.verifyPin("1234", hash, salt1))
    assertFalse(PinSecurityHelper.verifyPin("4829", hash, salt2))
  }

  @Test
  fun `password security helper salts hashes and verifies passwords correctly`() {
    val salt1 = PasswordSecurityHelper.generateSalt()
    val salt2 = PasswordSecurityHelper.generateSalt()
    assertNotEquals(salt1, salt2)

    val hash = PasswordSecurityHelper.hashPassword("OneWallet#2026", salt1)
    assertTrue(PasswordSecurityHelper.verifyPassword("OneWallet#2026", hash, salt1))
    assertFalse(PasswordSecurityHelper.verifyPassword("WrongPass123", hash, salt1))
    assertFalse(PasswordSecurityHelper.verifyPassword("OneWallet#2026", hash, salt2))
  }

  @Test
  fun `financial calculator fees and deterministic identifiers`() {
    assertEquals(1.50, FinancialCalculator.calculateDepositFee(100.0, PaymentRail.MONCASH), 0.001)
    assertEquals(1.50, FinancialCalculator.calculateDepositFee(100.0, PaymentRail.NATCASH), 0.001)
    assertEquals(2.00, FinancialCalculator.calculateWithdrawFee(100.0, PaymentRail.NATCASH), 0.001)
    assertEquals(0.50, FinancialCalculator.calculateTransferFee(100.0), 0.001)

    val uid = "user_uid_abc123"
    val oneId = FinancialCalculator.deriveOneId(uid)
    val evmAddr = FinancialCalculator.deriveEvmAddress(uid)

    assertTrue(oneId.startsWith("ONE-"))
    assertTrue(evmAddr.startsWith("0x") && evmAddr.length == 42)
    assertEquals(oneId, FinancialCalculator.deriveOneId(uid))
    assertEquals(evmAddr, FinancialCalculator.deriveEvmAddress(uid))

    assertNull(FinancialCalculator.validateLimit(50.0, 100.0))
    assertNotNull(FinancialCalculator.validateLimit(150.0, 100.0))
  }

  @Test
  fun `fx rates conversion math across usd htg and usdt`() {
    val fx = FxRatesState.Available(
      usdToHtg = 132.0,
      usdtToUsd = 1.0,
      source = "OpenER-API & CoinGecko Live"
    )
    assertEquals(1.0, fx.getRate(OneCurrency.USD, OneCurrency.USD)!!, 0.0001)
    assertEquals(132.0, fx.getRate(OneCurrency.USD, OneCurrency.HTG)!!, 0.0001)
    assertEquals(1.0 / 132.0, fx.getRate(OneCurrency.HTG, OneCurrency.USD)!!, 0.0001)
    assertEquals(132.0, fx.getRate(OneCurrency.USDT, OneCurrency.HTG)!!, 0.0001)
  }

  @Test
  fun `ledger hash utils and receipt formatting`() {
    val ts = 1_760_000_000_000L
    val hash1 = LedgerHashUtils.computeEntryHash("DEP-1234", "USER_1", "ONE_USD", 50.0, "USD", ts)
    val hash2 = LedgerHashUtils.computeEntryHash("DEP-1234", "USER_1", "ONE_USD", 50.0, "USD", ts)
    assertEquals(64, hash1.length)
    assertEquals(hash1, hash2)

    val tx = TransactionItem(
      id = "tx_1",
      type = TransactionType.DEPOSIT,
      title = "Dépôt MonCash",
      subtitle = "Réf DEP-1234",
      amountCrypto = "+50.00 USD",
      amountUsd = 50.0,
      timestamp = ts,
      status = "CONFIRMED",
      txHash = "DEP-1234",
      network = "MonCash",
      feeUsd = 0.75,
      isPositive = true,
      currency = "USD",
      nativeAmount = 50.0,
      referenceCode = "DEP-1234"
    )
    val receipt = ReceiptUtils.formatTransactionReceipt(tx, "Jean Marc", "ONE-1234ABCD")
    assertTrue(receipt.contains("ONE WALLET"))
    assertTrue(receipt.contains("Développé par JS DEV"))
    assertTrue(receipt.contains("DEP-1234"))
    assertTrue(receipt.contains("Jean Marc"))
    assertTrue(receipt.contains("Confirmée"))

    val approvedReceipt = ReceiptUtils.formatTransactionReceipt(tx.copy(status = "APPROVED"), "Jean Marc", "ONE-1234ABCD")
    assertTrue(approvedReceipt.contains("Approuvé"))

    val rejectedReceipt = ReceiptUtils.formatTransactionReceipt(tx.copy(status = "REJECTED"), "Jean Marc", "ONE-1234ABCD")
    assertTrue(rejectedReceipt.contains("Refusé"))
  }

  @Test
  fun `alchemy client handles unconfigured key cleanly without hardcoded secrets`() = runBlocking {
    val client = AlchemyWeb3Client("")
    assertNotNull(client)
    val status = client.getNetworkStatus()
    assertNotNull(status)
    assertFalse(status.isConnected)
    assertTrue(status.gasPriceGwei > 0.0)
  }

  @Test
  fun `app navigation retains core screens and one card coming soon without deprecated routes`() {
    val activeScreenNames = AppScreen.entries.map { it.name }.toSet()
    val requiredCoreScreens = setOf(
      "HOME", "GIFT_CARDS", "WALLET", "ACTIVITY", "PROFILE",
      "DEPOSIT", "WITHDRAW", "TRANSFER", "QR_PAY", "VIRTUAL_CARD"
    )
    val removedScreens = setOf("SERVICES", "EXCHANGE", "AFFILIATE", "MERCHANT_PAY", "MARKETS", "SWAP", "P2P_MARKETPLACE")

    assertTrue(activeScreenNames.containsAll(requiredCoreScreens))
    assertTrue(activeScreenNames.contains("REFERRAL_CASHBACK"))
    assertTrue(activeScreenNames.contains("CRYPTO_WALLET"))
    removedScreens.forEach { removed ->
      assertFalse("$removed must be permanently removed", activeScreenNames.contains(removed))
    }
    assertEquals(16, AppScreen.entries.size)
  }

  @Test
  fun `wallet notification and one virtual card models hold expected defaults`() {
    val notif = WalletNotification(
      id = "notif_1",
      userId = "user_1",
      title = "Dépôt approuvé",
      body = "Votre dépôt MonCash est crédité.",
      type = "DEPOSIT_CONFIRMED",
      isRead = false
    )
    assertEquals("DEPOSIT_CONFIRMED", notif.type)
    assertFalse(notif.isRead)

    val cardReq = VirtualCardRequestRecord(
      id = "card_1",
      userId = "user_1",
      holderName = "JEAN MARC"
    )
    assertEquals("VISA_VIRTUAL", cardReq.cardType)
    assertEquals("COMING_SOON", cardReq.providerStatus)
    assertEquals("WAITLISTED", cardReq.status)
    assertFalse(cardReq.isFrozen)
  }

  @Test
  fun `manual deposit rails MonCash 3736 5699 and NatCash 4124 4387 validate inputs and prevent duplicates`() {
    // Verify official ONE WALLET manual deposit accounts
    assertEquals("3736 5699", PaymentRail.MONCASH.depositAccountNumber)
    assertEquals("ONE WALLET", PaymentRail.MONCASH.depositBeneficiary)
    assertEquals("4124 4387", PaymentRail.NATCASH.depositAccountNumber)
    assertEquals("ONE WALLET", PaymentRail.NATCASH.depositBeneficiary)

    // Verify no Tranzak rail remains
    assertFalse(PaymentRail.entries.any { it.name.contains("TRANZAK", ignoreCase = true) })

    val validProof = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD"

    // Valid MonCash deposit
    val moncashValid = ManualDepositValidator.validate(
      rail = PaymentRail.MONCASH,
      currency = OneCurrency.HTG,
      amount = 1500.0,
      rawTransactionNumber = " mc-8942 01 ",
      proofImageData = validProof
    )
    assertTrue(moncashValid.isSuccess)
    assertEquals("MC894201", moncashValid.getOrThrow())

    // Valid NatCash deposit
    val natcashValid = ManualDepositValidator.validate(
      rail = PaymentRail.NATCASH,
      currency = OneCurrency.HTG,
      amount = 250.0,
      rawTransactionNumber = "NC 445566",
      proofImageData = validProof
    )
    assertTrue(natcashValid.isSuccess)
    assertEquals("NC445566", natcashValid.getOrThrow())

    // Duplicate lock keys normalize case, spaces, and hyphens identically
    val keyA = ManualDepositValidator.buildDuplicateLockKey(
      PaymentRail.MONCASH,
      ManualDepositValidator.normalizeTransactionNumber("mc-8942 01")
    )
    val keyB = ManualDepositValidator.buildDuplicateLockKey(
      PaymentRail.MONCASH,
      ManualDepositValidator.normalizeTransactionNumber("MC894201")
    )
    assertEquals(keyA, keyB)
    assertEquals("MONCASH_MC894201", keyA)

    // Same tx number on different rail is keyed distinctly
    val keyNat = ManualDepositValidator.buildDuplicateLockKey(
      PaymentRail.NATCASH,
      ManualDepositValidator.normalizeTransactionNumber("MC894201")
    )
    assertNotEquals(keyA, keyNat)

    // Missing proof screenshot is rejected
    val missingProof = ManualDepositValidator.validate(
      rail = PaymentRail.MONCASH,
      currency = OneCurrency.HTG,
      amount = 1500.0,
      rawTransactionNumber = "MC894201",
      proofImageData = ""
    )
    assertTrue(missingProof.isFailure)

    // Short / invalid tx number is rejected
    val shortTx = ManualDepositValidator.validate(
      rail = PaymentRail.MONCASH,
      currency = OneCurrency.HTG,
      amount = 1500.0,
      rawTransactionNumber = "12",
      proofImageData = validProof
    )
    assertTrue(shortTx.isFailure)

    // NatCash minimum 20 HTG enforced
    val belowMinNatCash = ManualDepositValidator.validate(
      rail = PaymentRail.NATCASH,
      currency = OneCurrency.HTG,
      amount = 15.0,
      rawTransactionNumber = "NC445566",
      proofImageData = validProof
    )
    assertTrue(belowMinNatCash.isFailure)

    // Disallowed rail or currency (USDT) rejected for manual deposit
    assertTrue(
      ManualDepositValidator.validate(
        rail = PaymentRail.BANK_TRANSFER,
        currency = OneCurrency.USD,
        amount = 100.0,
        rawTransactionNumber = "BNK1234",
        proofImageData = validProof
      ).isFailure
    )
    assertTrue(
      ManualDepositValidator.validate(
        rail = PaymentRail.MONCASH,
        currency = OneCurrency.USDT,
        amount = 100.0,
        rawTransactionNumber = "MC998877",
        proofImageData = validProof
      ).isFailure
    )

    // Default deposit record status must strictly be PENDING_VERIFICATION (no auto-credit)
    val defaultDeposit = DepositRecord()
    assertEquals("PENDING_VERIFICATION", defaultDeposit.status)
    assertEquals("ONE WALLET", defaultDeposit.beneficiaryName)
  }

  @Test
  fun `network request loading state tracks deposit withdrawal transfer and referral operations`() {
    val idle = NetworkRequestLoadingState()
    assertFalse(idle.isAnyDepositRequestActive)
    assertFalse(idle.isAnyTransferRequestActive)
    assertFalse(idle.isAnyReferralRequestActive)
    assertFalse(idle.isSubmittingWithdrawal)

    val submittingDeposit = idle.copy(isSubmittingDeposit = true)
    assertTrue(submittingDeposit.isAnyDepositRequestActive)
    assertFalse(submittingDeposit.isAnyTransferRequestActive)

    val submittingWithdrawal = idle.copy(isSubmittingWithdrawal = true)
    assertTrue(submittingWithdrawal.isSubmittingWithdrawal)

    val searchingRecipients = idle.copy(isSearchingRecipients = true)
    assertFalse(searchingRecipients.isAnyDepositRequestActive)
    assertTrue(searchingRecipients.isAnyTransferRequestActive)

    val executingTransfer = idle.copy(isExecutingTransfer = true)
    assertFalse(executingTransfer.isAnyDepositRequestActive)
    assertTrue(executingTransfer.isAnyTransferRequestActive)

    val submittingRef = idle.copy(isSubmittingReferral = true)
    assertTrue(submittingRef.isAnyReferralRequestActive)
    val convertingCb = idle.copy(isConvertingCashback = true)
    assertTrue(convertingCb.isAnyReferralRequestActive)
  }

  @Test
  fun `transfer validation phone matching pin brute force guard and receipt formatting work end to end`() {
    assertEquals("50937365699", com.example.data.PhoneNumberHelper.normalize("+509 3736-5699"))
    assertTrue(com.example.data.PhoneNumberHelper.isValidPhone("+509 3736 5699"))
    assertFalse(com.example.data.PhoneNumberHelper.isValidPhone("123"))
    assertTrue(com.example.data.PhoneNumberHelper.matches("50937365699", "3736-5699"))

    // PIN brute-force guard: 3 failures triggers 5-min lock
    val now = 1_760_000_000_000L
    val fail1 = com.example.data.PinBruteForceGuard.nextFailureState(0, now)
    assertFalse(fail1.triggeredLockout)
    assertEquals(2, fail1.remainingAttempts)

    val fail2 = com.example.data.PinBruteForceGuard.nextFailureState(fail1.newFailureCount, now)
    assertFalse(fail2.triggeredLockout)
    assertEquals(1, fail2.remainingAttempts)

    val fail3 = com.example.data.PinBruteForceGuard.nextFailureState(fail2.newFailureCount, now)
    assertTrue(fail3.triggeredLockout)
    assertTrue(com.example.data.PinBruteForceGuard.isLocked(fail3.lockedUntilMs, now + 1000L))
    assertFalse(com.example.data.PinBruteForceGuard.isLocked(fail3.lockedUntilMs, fail3.lockedUntilMs + 1L))

    val recipient = com.example.model.UserDirectoryEntry(
      userId = "uid_bob",
      oneId = "ONE-BOB123",
      displayName = "Bob Laurent",
      phoneNumber = "+509 4124 4387",
      phoneNormalized = "50941244387",
      accountStatus = "ACTIVE",
      isActive = true
    )
    assertEquals(99.50, com.example.data.TransferValidator.maxSendableAmount(100.0), 0.01)

    assertTrue(
      com.example.data.TransferValidator.validatePreFlight(
        senderUid = "uid_alice",
        recipient = recipient,
        amount = 50.0,
        availableBalance = 100.0,
        note = "Remboursement",
        singleLimitUsd = 500.0,
        approxUsd = 50.0
      ).isSuccess
    )
    // Insufficient balance when fee 0.50 pushes total to 100.50 > 100.00
    assertTrue(
      com.example.data.TransferValidator.validatePreFlight(
        senderUid = "uid_alice",
        recipient = recipient,
        amount = 100.0,
        availableBalance = 100.0,
        note = "",
        singleLimitUsd = 500.0,
        approxUsd = 100.0
      ).isFailure
    )
    // Self-transfer and suspended recipient blocked
    assertTrue(
      com.example.data.TransferValidator.validatePreFlight(
        senderUid = "uid_bob",
        recipient = recipient,
        amount = 10.0,
        availableBalance = 100.0,
        note = "",
        singleLimitUsd = 500.0,
        approxUsd = 10.0
      ).isFailure
    )
    assertTrue(
      com.example.data.TransferValidator.validatePreFlight(
        senderUid = "uid_alice",
        recipient = recipient.copy(accountStatus = "SUSPENDED", isActive = false),
        amount = 10.0,
        availableBalance = 100.0,
        note = "",
        singleLimitUsd = 500.0,
        approxUsd = 10.0
      ).isFailure
    )
    assertNotNull(
      com.example.data.TransferValidator.isUnusualActivity(
        approxUsd = 300.0,
        singleLimitUsd = 500.0,
        recentOutgoingTimestamps = emptyList(),
        nowMs = now
      )
    )

    val transfer = com.example.model.TransferRecord(
      id = "trf_1",
      referenceCode = "TRF-AB12CD34",
      senderId = "uid_alice",
      senderName = "Alice Jean",
      senderOneId = "ONE-ALICE1",
      recipientId = "uid_bob",
      recipientName = "Bob Laurent",
      recipientOneId = "ONE-BOB123",
      currency = OneCurrency.USD,
      amount = 50.0,
      feeAmount = 0.25,
      totalDebited = 50.25,
      note = "Loyer",
      authMethod = "BIOMETRIC",
      status = "COMPLETED",
      createdAt = now
    )
    val receipt = ReceiptUtils.formatTransferReceipt(transfer, isIncoming = false)
    assertTrue(receipt.contains("ONE WALLET — REÇU TRANSFERT"))
    assertTrue(receipt.contains("TRF-AB12CD34"))
    assertTrue(receipt.contains("Bob Laurent"))
    assertTrue(receipt.contains("Biométrie sécurisée"))
  }

  @Test
  fun `referral code extraction self-referral block and cashback conversion math work accurately`() {
    val code = com.example.data.ReferralCodeHelper.deriveReferralCode("uid_sponsor_1")
    assertTrue(code.startsWith("ONE"))
    assertTrue(com.example.data.ReferralCodeHelper.isValidCodeFormat(code))

    val link = com.example.data.ReferralCodeHelper.buildPersonalLink(code)
    assertTrue(link.endsWith("?ref=$code"))
    assertEquals(code, com.example.data.ReferralCodeHelper.extractReferralCode(link))
    assertEquals(code, com.example.data.ReferralCodeHelper.extractReferralCode("onewallet://invite?ref=${code.lowercase()}&utm=share"))

    val sponsor = com.example.model.UserDirectoryEntry(
      userId = "uid_sponsor_1",
      oneId = "ONE-SPON1",
      displayName = "Parrain Pro",
      referralCode = code,
      accountStatus = "ACTIVE",
      isActive = true
    )

    assertTrue(
      com.example.data.ReferralCashbackValidator.validateApplyReferral(
        currentUid = "uid_friend_2",
        rawCodeInput = link,
        sponsor = sponsor,
        alreadyHasReferrer = false
      ).isSuccess
    )
    // Self-referral blocked
    assertTrue(
      com.example.data.ReferralCashbackValidator.validateApplyReferral(
        currentUid = "uid_sponsor_1",
        rawCodeInput = code,
        sponsor = sponsor,
        alreadyHasReferrer = false
      ).isFailure
    )
    // Already referred blocked
    assertTrue(
      com.example.data.ReferralCashbackValidator.validateApplyReferral(
        currentUid = "uid_friend_2",
        rawCodeInput = code,
        sponsor = sponsor,
        alreadyHasReferrer = true
      ).isFailure
    )

    val cfg = com.example.model.ReferralConfig(
      pointsPerReferral = 500,
      refereeWelcomePoints = 100,
      pointsPerUsd = 100,
      minConvertPoints = 100,
      maxConvertPoints = 100_000,
      isEnabled = true
    )
    assertEquals(5.0, com.example.data.ReferralCashbackValidator.pointsToUsd(500, cfg.pointsPerUsd), 0.001)
    assertEquals(5.0, com.example.data.ReferralCashbackValidator.validateConversion(500, 600, cfg).getOrThrow(), 0.001)
    assertTrue(com.example.data.ReferralCashbackValidator.validateConversion(50, 600, cfg).isFailure)
    assertTrue(com.example.data.ReferralCashbackValidator.validateConversion(700, 600, cfg).isFailure)
    assertTrue(com.example.data.ReferralCashbackValidator.validateConversion(100, 600, cfg.copy(isEnabled = false)).isFailure)
  }

  @Test
  fun `startup promo session controller shows once per launch stays dismissed in session and resets on relaunch`() {
    val firstLaunch = com.example.ui.components.StartupPromoSessionController()
    // Hidden while splash screen is running
    assertFalse(firstLaunch.shouldShowPromo(isSplashVisible = true))
    // Automatically shown once splash finishes
    assertTrue(firstLaunch.shouldShowPromo(isSplashVisible = false))

    // User clicks X or "Continuer vers ONE WALLET" -> dismissed for entire current session
    firstLaunch.dismissForCurrentSession()
    assertTrue(firstLaunch.isDismissedInSession)
    assertFalse(firstLaunch.shouldShowPromo(isSplashVisible = false))

    // Simulated next app launch -> new controller shows promo again after splash
    val nextLaunch = com.example.ui.components.StartupPromoSessionController()
    assertFalse(nextLaunch.isDismissedInSession)
    assertTrue(nextLaunch.shouldShowPromo(isSplashVisible = false))
  }

  @Test
  fun `startup promo layout spec adapts 1-1 flyer proportions safely across all Android screen sizes`() {
    // 1. Compact phone portrait (360 x 640 dp)
    val smallPhone = com.example.ui.components.StartupPromoLayoutSpec.calculate(360f, 640f)
    assertFalse(smallPhone.useLandscapeSplit)
    assertTrue(smallPhone.flyerSideDp in 280f..340f)

    // 2. Standard modern phone portrait (412 x 915 dp)
    val standardPhone = com.example.ui.components.StartupPromoLayoutSpec.calculate(412f, 915f)
    assertFalse(standardPhone.useLandscapeSplit)
    assertEquals(380f, standardPhone.flyerSideDp, 0.5f)

    // 3. Phone landscape / short split-screen (800 x 360 dp) -> switches to split layout without crushing flyer
    val landscapePhone = com.example.ui.components.StartupPromoLayoutSpec.calculate(800f, 360f)
    assertTrue(landscapePhone.useLandscapeSplit)
    assertTrue(landscapePhone.flyerSideDp >= 300f)

    // 4. Foldable / Tablet Expanded (1024 x 900 dp) -> caps cleanly with generous margins
    val tablet = com.example.ui.components.StartupPromoLayoutSpec.calculate(1024f, 900f)
    assertFalse(tablet.useLandscapeSplit)
    assertEquals(540f, tablet.flyerSideDp, 0.5f)
  }

  @Test
  fun `onboarding dynamic headlines contain all 4 required fintech messages at 4 second interval`() {
    assertEquals(4_000L, com.example.ui.auth.ONBOARDING_MESSAGE_INTERVAL_MS)
    val messages = com.example.ui.auth.ONBOARDING_PROMO_MESSAGES
    assertEquals(4, messages.size)

    assertEquals("Your Money. Your Freedom.", messages[0].title)
    assertEquals("Gérez votre argent simplement, partout et à tout moment.", messages[0].description)

    assertEquals("Money Made Simple.", messages[1].title)
    assertEquals("Votre portefeuille numérique, pensé pour vous.", messages[1].description)

    assertEquals("Send Money. Stay Connected.", messages[2].title)
    assertEquals("Envoyez et recevez de l'argent facilement.", messages[2].description)

    assertEquals("Your Money, Protected.", messages[3].title)
    assertEquals("Vos opérations méritent une protection optimale.", messages[3].description)
  }

  @Test
  fun `provider config defaults disable ONE Card`() {
    val cfg = com.example.model.ProviderConfig()
    assertFalse(cfg.oneCardEnabled)
    assertEquals("", cfg.providerName)
  }

  @Test
  fun `wallet breakdown helper aggregates pending deposits locked withdrawals and filters active crypto`() {
    val wallets = listOf(
      com.example.model.FiatWalletBalance(currency = OneCurrency.USD, availableBalance = 120.0, lockedBalance = 10.0),
      com.example.model.FiatWalletBalance(currency = OneCurrency.HTG, availableBalance = 5000.0, lockedBalance = 0.0),
      com.example.model.FiatWalletBalance(currency = OneCurrency.USDT, availableBalance = 45.5, lockedBalance = 0.0)
    )
    val deposits = listOf(
      DepositRecord(id = "d1", currency = OneCurrency.HTG, amount = 1000.0, netAmount = 985.0, status = "PENDING_VERIFICATION"),
      DepositRecord(id = "d2", currency = OneCurrency.HTG, amount = 500.0, netAmount = 492.5, status = "APPROVED"),
      DepositRecord(id = "d3", currency = OneCurrency.USD, amount = 50.0, netAmount = 49.25, status = "PENDING_VERIFICATION")
    )
    val withdrawals = listOf(
      com.example.model.WithdrawalRecord(id = "w1", currency = OneCurrency.USD, amount = 10.0, status = "PENDING")
    )

    val summaries = com.example.data.WalletBreakdownHelper.buildSummaries(wallets, deposits, withdrawals)
    assertEquals(3, summaries.size)

    val usdSummary = summaries.first { it.currency == OneCurrency.USD }
    assertEquals(120.0, usdSummary.availableBalance, 0.001)
    assertEquals(10.0, usdSummary.lockedBalance, 0.001)
    assertEquals(49.25, usdSummary.pendingDepositAmount, 0.001)
    assertEquals(59.25, usdSummary.totalPendingOrLocked, 0.001)

    val htgSummary = summaries.first { it.currency == OneCurrency.HTG }
    assertEquals(5000.0, htgSummary.availableBalance, 0.001)
    assertEquals(985.0, htgSummary.pendingDepositAmount, 0.001)

    val usdtSummary = summaries.first { it.currency == OneCurrency.USDT }
    assertEquals(45.5, usdtSummary.availableBalance, 0.001)
    assertEquals(0.0, usdtSummary.totalPendingOrLocked, 0.001)

    val zeroAndActiveCrypto = listOf(
      com.example.model.CryptoAsset(
        id = "btc",
        symbol = "BTC",
        name = "Bitcoin",
        balance = 0.0,
        currentPriceUsd = 95_000.0,
        change24hPercent = 1.2,
        sparkline = emptyList(),
        network = "Bitcoin",
        colorHex = 0xFFF7931A
      ),
      com.example.model.CryptoAsset(
        id = "eth",
        symbol = "ETH",
        name = "Ethereum",
        balance = 0.25,
        currentPriceUsd = 3_200.0,
        change24hPercent = -0.5,
        sparkline = emptyList(),
        network = "ERC20",
        colorHex = 0xFF627EEA
      )
    )
    val filtered = com.example.data.WalletBreakdownHelper.filterActiveCryptoAssets(zeroAndActiveCrypto)
    assertEquals(1, filtered.size)
    assertEquals("ETH", filtered.first().symbol)
  }

  @Test
  fun `one receive helper builds QR pay URI and share message accurately`() {
    val uriNoAmount = com.example.data.OneReceiveHelper.buildPayUri("one-a1b2c3d4", OneCurrency.HTG)
    assertEquals("onewallet://pay?oneId=ONE-A1B2C3D4&currency=HTG", uriNoAmount)

    val uriWithAmount = com.example.data.OneReceiveHelper.buildPayUri("ONE-A1B2C3D4", OneCurrency.USD, 25.5)
    assertEquals("onewallet://pay?oneId=ONE-A1B2C3D4&currency=USD&amount=25.50", uriWithAmount)

    val shareMsg = com.example.data.OneReceiveHelper.buildShareReceiveMessage(
      displayName = "Jean Marc",
      oneId = "ONE-A1B2C3D4",
      currency = OneCurrency.USDT,
      amount = 15.0
    )
    assertTrue(shareMsg.contains("ONE-A1B2C3D4"))
    assertTrue(shareMsg.contains("15.00 USDT"))
    assertTrue(shareMsg.contains("Jean Marc"))
  }

  @Test
  fun `wallet notification unread count tracks read flag accurately`() {
    val items = listOf(
      WalletNotification(id = "n1", title = "A", isRead = false),
      WalletNotification(id = "n2", title = "B", isRead = true),
      WalletNotification(id = "n3", title = "C", isRead = false)
    )
    assertEquals(2, items.count { !it.isRead })
  }

  @Test
  fun `one qr payment parser accepts valid ONE WALLET QR codes and rejects external or malformed payloads`() {
    val uriWithAmount = com.example.data.OneQrPaymentParser.parse("onewallet://pay?oneId=one-a1b2c3d4&currency=USD&amount=42.50")
    assertTrue(uriWithAmount.isSuccess)
    val parsed1 = uriWithAmount.getOrThrow()
    assertEquals("ONE-A1B2C3D4", parsed1.oneId)
    assertEquals(OneCurrency.USD, parsed1.currency)
    assertEquals(42.50, parsed1.amount!!, 0.001)

    val uriNoAmount = com.example.data.OneQrPaymentParser.parse("onewallet://pay?oneId=ONE-9988AA&currency=HTG")
    assertTrue(uriNoAmount.isSuccess)
    assertEquals("ONE-9988AA", uriNoAmount.getOrThrow().oneId)
    assertEquals(OneCurrency.HTG, uriNoAmount.getOrThrow().currency)
    assertNull(uriNoAmount.getOrThrow().amount)

    val directOneId = com.example.data.OneQrPaymentParser.parse("one-f1e2d3c4")
    assertTrue(directOneId.isSuccess)
    assertEquals("ONE-F1E2D3C4", directOneId.getOrThrow().oneId)
    assertNull(directOneId.getOrThrow().currency)

    // Invalid QR payloads must all be strictly rejected
    assertTrue(com.example.data.OneQrPaymentParser.parse("").isFailure)
    assertTrue(com.example.data.OneQrPaymentParser.parse("https://malicious.example.com/pay?oneId=ONE-1234ABCD").isFailure)
    assertTrue(com.example.data.OneQrPaymentParser.parse("bitcoin:1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNa").isFailure)
    assertTrue(com.example.data.OneQrPaymentParser.parse("onewallet://pay?oneId=INVALID&currency=USD").isFailure)
    assertTrue(com.example.data.OneQrPaymentParser.parse("onewallet://pay?oneId=ONE-A1B2C3D4&currency=EUR&amount=10").isFailure)
    assertTrue(com.example.data.OneQrPaymentParser.parse("onewallet://pay?oneId=ONE-A1B2C3D4&currency=USD&amount=-20").isFailure)
  }

  @Test
  fun `active fiat rails contain strictly MonCash and NatCash without USDT rail`() {
    val activeRails = PaymentRail.ACTIVE_FIAT_RAILS
    assertEquals(listOf(PaymentRail.MONCASH, PaymentRail.NATCASH), activeRails)
    assertFalse(PaymentRail.entries.any { it.name.contains("USDT", ignoreCase = true) })
    assertEquals(listOf(OneCurrency.HTG, OneCurrency.USD), PaymentRail.MONCASH.supportedCurrencies)
    assertEquals(listOf(OneCurrency.HTG, OneCurrency.USD), PaymentRail.NATCASH.supportedCurrencies)
  }

  @Test
  fun `withdrawal input validator enforces MonCash and NatCash rules, 20 HTG minimum, phone digits, and balance`() {
    // Valid MonCash withdrawal in HTG
    val validMc = com.example.data.WithdrawalInputValidator.validate(
      rail = PaymentRail.MONCASH,
      currency = OneCurrency.HTG,
      amount = 1000.0,
      availableBalance = 2500.0,
      rawDestinationPhone = "+509 3736 5699"
    )
    assertTrue(validMc.isSuccess)
    assertEquals("+509 3736 5699", validMc.getOrThrow())
    assertEquals(20.0, FinancialCalculator.calculateWithdrawFee(1000.0, PaymentRail.MONCASH), 0.001)

    // Valid NatCash withdrawal in USD
    val validNcUsd = com.example.data.WithdrawalInputValidator.validate(
      rail = PaymentRail.NATCASH,
      currency = OneCurrency.USD,
      amount = 50.0,
      availableBalance = 100.0,
      rawDestinationPhone = "41244387"
    )
    assertTrue(validNcUsd.isSuccess)
    assertEquals(1.0, FinancialCalculator.calculateWithdrawFee(50.0, PaymentRail.NATCASH), 0.001)

    // Disallowed rail (BANK_TRANSFER) and disallowed currency (USDT) rejected
    assertTrue(
      com.example.data.WithdrawalInputValidator.validate(
        rail = PaymentRail.BANK_TRANSFER,
        currency = OneCurrency.USD,
        amount = 50.0,
        availableBalance = 100.0,
        rawDestinationPhone = "37365699"
      ).isFailure
    )
    assertTrue(
      com.example.data.WithdrawalInputValidator.validate(
        rail = PaymentRail.MONCASH,
        currency = OneCurrency.USDT,
        amount = 20.0,
        availableBalance = 100.0,
        rawDestinationPhone = "37365699"
      ).isFailure
    )

    // NatCash minimum 20 HTG enforced
    assertTrue(
      com.example.data.WithdrawalInputValidator.validate(
        rail = PaymentRail.NATCASH,
        currency = OneCurrency.HTG,
        amount = 19.0,
        availableBalance = 100.0,
        rawDestinationPhone = "41244387"
      ).isFailure
    )

    // Insufficient balance rejected
    assertTrue(
      com.example.data.WithdrawalInputValidator.validate(
        rail = PaymentRail.MONCASH,
        currency = OneCurrency.HTG,
        amount = 500.0,
        availableBalance = 400.0,
        rawDestinationPhone = "37365699"
      ).isFailure
    )

    // Short / invalid beneficiary phone (< 8 digits) rejected
    assertTrue(
      com.example.data.WithdrawalInputValidator.validate(
        rail = PaymentRail.MONCASH,
        currency = OneCurrency.HTG,
        amount = 100.0,
        availableBalance = 500.0,
        rawDestinationPhone = "12345"
      ).isFailure
    )
  }

  @Test
  fun `historical USDT deposit and withdrawal records preserve read-only display label cleanly`() {
    val histDep = DepositRecord(
      id = "dep_old_1",
      currency = OneCurrency.USDT,
      rawMethod = "USDT",
      amount = 25.0,
      netAmount = 25.0,
      status = "APPROVED"
    )
    assertTrue(histDep.isHistoricalUsdt)
    assertEquals("USDT (Historique)", histDep.displayMethodName)

    val moncashDep = DepositRecord(
      id = "dep_mc_1",
      method = PaymentRail.MONCASH,
      currency = OneCurrency.HTG,
      rawMethod = "MONCASH"
    )
    assertFalse(moncashDep.isHistoricalUsdt)
    assertEquals("MonCash", moncashDep.displayMethodName)

    val histWdr = com.example.model.WithdrawalRecord(
      id = "wdr_old_1",
      currency = OneCurrency.USDT,
      rawMethod = "USDT",
      amount = 15.0
    )
    assertTrue(histWdr.isHistoricalUsdt)
    assertEquals("USDT (Historique)", histWdr.displayMethodName)
  }

  @Test
  fun `wallet breakdown helper tracks confirmed deposits and confirmed withdrawals across currencies`() {
    val wallets = listOf(
      com.example.model.FiatWalletBalance(currency = OneCurrency.USD, availableBalance = 120.0, lockedBalance = 15.0),
      com.example.model.FiatWalletBalance(currency = OneCurrency.USDT, availableBalance = 40.0, lockedBalance = 0.0)
    )
    val deposits = listOf(
      DepositRecord(id = "d1", currency = OneCurrency.USD, amount = 100.0, netAmount = 98.5, status = "APPROVED"),
      DepositRecord(id = "d2", currency = OneCurrency.USD, amount = 50.0, netAmount = 49.25, status = "PENDING_VERIFICATION"),
      DepositRecord(id = "d3", currency = OneCurrency.USDT, amount = 40.0, netAmount = 40.0, status = "CONFIRMED")
    )
    val withdrawals = listOf(
      com.example.model.WithdrawalRecord(id = "w1", currency = OneCurrency.USD, amount = 20.0, status = "COMPLETED"),
      com.example.model.WithdrawalRecord(id = "w2", currency = OneCurrency.USD, amount = 15.0, status = "PENDING")
    )

    val summaries = com.example.data.WalletBreakdownHelper.buildSummaries(wallets, deposits, withdrawals)
    val usd = summaries.first { it.currency == OneCurrency.USD }
    assertEquals(120.0, usd.availableBalance, 0.001)
    assertEquals(15.0, usd.lockedBalance, 0.001)
    assertEquals(49.25, usd.pendingDepositAmount, 0.001)
    assertEquals(98.5, usd.confirmedDepositsTotal, 0.001)
    assertEquals(20.0, usd.confirmedWithdrawalsTotal, 0.001)

    val usdt = summaries.first { it.currency == OneCurrency.USDT }
    assertEquals(40.0, usdt.availableBalance, 0.001)
    assertEquals(40.0, usdt.confirmedDepositsTotal, 0.001)
    assertEquals(0.0, usdt.confirmedWithdrawalsTotal, 0.001)
  }

  @Test
  fun `financial dashboard calculator strictly separates HTG and USD and excludes pending or rejected ops`() {
    val uid = "user_1"
    val deposits = listOf(
      DepositRecord(id = "d_htg_ok", userId = uid, currency = OneCurrency.HTG, amount = 1000.0, feeAmount = 15.0, netAmount = 985.0, status = "APPROVED"),
      DepositRecord(id = "d_htg_wait", userId = uid, currency = OneCurrency.HTG, amount = 500.0, feeAmount = 7.5, netAmount = 492.5, status = "PENDING_VERIFICATION"),
      DepositRecord(id = "d_usd_ok", userId = uid, currency = OneCurrency.USD, amount = 100.0, feeAmount = 1.5, netAmount = 98.5, status = "CONFIRMED"),
      DepositRecord(id = "d_usd_rej", userId = uid, currency = OneCurrency.USD, amount = 200.0, feeAmount = 3.0, netAmount = 197.0, status = "REJECTED")
    )
    val withdrawals = listOf(
      com.example.model.WithdrawalRecord(id = "w_htg_ok", userId = uid, currency = OneCurrency.HTG, amount = 300.0, feeAmount = 6.0, netPayout = 294.0, status = "COMPLETED"),
      com.example.model.WithdrawalRecord(id = "w_htg_res", userId = uid, currency = OneCurrency.HTG, amount = 400.0, feeAmount = 8.0, netPayout = 392.0, status = "RESERVED"),
      com.example.model.WithdrawalRecord(id = "w_htg_fail", userId = uid, currency = OneCurrency.HTG, amount = 150.0, feeAmount = 3.0, netPayout = 147.0, status = "FAILED")
    )
    val transfers = listOf(
      com.example.model.TransferRecord(id = "t_in_htg", senderId = "other", recipientId = uid, currency = OneCurrency.HTG, amount = 250.0, feeAmount = 1.25, totalDebited = 251.25, status = "COMPLETED"),
      com.example.model.TransferRecord(id = "t_out_usd", senderId = uid, recipientId = "other", currency = OneCurrency.USD, amount = 20.0, feeAmount = 0.10, totalDebited = 20.10, status = "COMPLETED")
    )

    val metrics = com.example.data.FinancialDashboardCalculator.compute(
      currentUserId = uid,
      deposits = deposits,
      withdrawals = withdrawals,
      transfers = transfers
    )

    // HTG strictly isolated (only d_htg_ok, w_htg_ok, t_in_htg)
    assertEquals(985.0, metrics.htg.totalApprovedDeposits, 0.001)
    assertEquals(300.0, metrics.htg.totalApprovedWithdrawals, 0.001)
    assertEquals(250.0, metrics.htg.totalIncomingTransfers, 0.001)
    assertEquals(0.0, metrics.htg.totalOutgoingTransfers, 0.001)
    assertEquals(3, metrics.htg.approvedTransactionsCount)
    assertEquals(21.0, metrics.htg.totalFeesCollected, 0.001)
    assertEquals(1535.0, metrics.htg.totalVolume, 0.001)

    // USD strictly isolated (only d_usd_ok, t_out_usd)
    assertEquals(98.5, metrics.usd.totalApprovedDeposits, 0.001)
    assertEquals(0.0, metrics.usd.totalApprovedWithdrawals, 0.001)
    assertEquals(0.0, metrics.usd.totalIncomingTransfers, 0.001)
    assertEquals(20.10, metrics.usd.totalOutgoingTransfers, 0.001)
    assertEquals(2, metrics.usd.approvedTransactionsCount)
    assertEquals(1.60, metrics.usd.totalFeesCollected, 0.001)
    assertEquals(118.60, metrics.usd.totalVolume, 0.001)

    assertEquals(5, metrics.totalApprovedCount)
    assertEquals(2, metrics.pendingExcludedCount)
    assertEquals(2, metrics.rejectedExcludedCount)

    val txList = listOf(
      com.example.model.TransactionItem(id = "1", type = com.example.model.TransactionType.DEPOSIT, title = "Dep", subtitle = "", amountCrypto = "1000 HTG", amountUsd = 7.5, timestamp = 1L, status = "APPROVED", currency = "HTG"),
      com.example.model.TransactionItem(id = "2", type = com.example.model.TransactionType.WITHDRAWAL, title = "Wdr", subtitle = "", amountCrypto = "50 USD", amountUsd = 50.0, timestamp = 2L, status = "PENDING", currency = "USD"),
      com.example.model.TransactionItem(id = "3", type = com.example.model.TransactionType.WITHDRAWAL, title = "WdrFail", subtitle = "", amountCrypto = "100 HTG", amountUsd = 1.0, timestamp = 3L, status = "FAILED", currency = "HTG")
    )
    assertEquals(3, com.example.data.FinancialDashboardCalculator.filterTransactions(txList, "Toutes").size)
    assertEquals(1, com.example.data.FinancialDashboardCalculator.filterTransactions(txList, "Approuvées").size)
    assertEquals(1, com.example.data.FinancialDashboardCalculator.filterTransactions(txList, "En attente").size)
    assertEquals(1, com.example.data.FinancialDashboardCalculator.filterTransactions(txList, "Refusées").size)
    assertEquals(2, com.example.data.FinancialDashboardCalculator.filterTransactions(txList, "HTG").size)
    assertEquals(1, com.example.data.FinancialDashboardCalculator.filterTransactions(txList, "USD").size)
  }

  @Test
  fun `withdrawal receipt formatter includes all audit fields cleanly`() {
    val wdr = com.example.model.WithdrawalRecord(
      id = "wdr_abc",
      referenceCode = "WDR-MAN123",
      userId = "u1",
      userName = "Alice",
      method = PaymentRail.NATCASH,
      currency = OneCurrency.HTG,
      amount = 1000.0,
      feeAmount = 20.0,
      netPayout = 980.0,
      destinationAccount = "50941244387",
      status = "COMPLETED",
      provider = "MANUAL",
      beneficiaryName = "Alice Jean",
      note = "Loyer"
    )
    val receipt = com.example.data.ReceiptUtils.formatWithdrawalReceipt(wdr, "Alice", "ONE-1122")
    assertTrue(receipt.contains("WDR-MAN123"))
    assertTrue(receipt.contains("MANUAL"))
    assertTrue(receipt.contains("Alice Jean"))
    assertTrue(receipt.contains("1000.00 HTG"))
    assertTrue(receipt.contains("980.00 HTG"))
  }

  @Test
  fun `wallet breakdown includes APPROVED and COMPLETED deposits in original currency and excludes PENDING or FAILED`() {
    val wallets = listOf(
      com.example.model.FiatWalletBalance(currency = OneCurrency.HTG, availableBalance = 985.0),
      com.example.model.FiatWalletBalance(currency = OneCurrency.USD, availableBalance = 150.0)
    )
    val deposits = listOf(
      DepositRecord(id = "d1", currency = OneCurrency.HTG, amount = 1000.0, feeAmount = 15.0, netAmount = 985.0, status = "APPROVED", credited = true),
      DepositRecord(id = "d2", currency = OneCurrency.USD, amount = 150.0, feeAmount = 0.0, netAmount = 0.0, status = "COMPLETED", credited = true),
      DepositRecord(id = "d3", currency = OneCurrency.HTG, amount = 500.0, feeAmount = 7.5, netAmount = 492.5, status = "PENDING_VERIFICATION", credited = false),
      DepositRecord(id = "d4", currency = OneCurrency.USD, amount = 300.0, feeAmount = 0.0, netAmount = 300.0, status = "FAILED", credited = false)
    )
    val summaries = com.example.data.WalletBreakdownHelper.buildSummaries(wallets, deposits, emptyList())
    val htg = summaries.first { it.currency == OneCurrency.HTG }
    val usd = summaries.first { it.currency == OneCurrency.USD }
    assertEquals(985.0, htg.confirmedDepositsTotal, 0.001)
    assertEquals(492.5, htg.pendingDepositAmount, 0.001)
    assertEquals(150.0, usd.confirmedDepositsTotal, 0.001)
    assertEquals(0.0, usd.pendingDepositAmount, 0.001)
  }

  @Test
  fun `auth form validator enforces firstName, lastName, email, international phone, referral and terms`() {
    val haiti = com.example.ui.auth.SUPPORTED_DIAL_CODES.first { it.iso == "HT" }
    val usa = com.example.ui.auth.SUPPORTED_DIAL_CODES.first { it.iso == "US" }

    // Valid complete sign-up payload
    val valid = com.example.ui.auth.AuthFormValidator.validateSignUpForm(
      firstName = "  Jean-Marc ",
      lastName = " Pierre ",
      email = " jean.marc@gmail.com ",
      dialCode = haiti,
      phoneLocal = "3736 5699",
      referralCode = "ONE8X2K",
      acceptedTerms = true
    )
    assertTrue(valid.isValid)
    assertNull(valid.firstNameError)
    assertNull(valid.lastNameError)
    assertNull(valid.emailError)
    assertNull(valid.phoneError)
    assertNull(valid.referralError)
    assertNull(valid.termsError)
    assertEquals("Jean-Marc Pierre", valid.fullName)
    assertEquals("jean.marc@gmail.com", valid.cleanEmail)
    assertEquals("+50937365699", valid.formattedPhone)
    assertEquals("ONE8X2K", valid.cleanReferralCode)

    // Avoid duplicating dial code if user pasted full number with country prefix
    assertEquals(
      "+50937365699",
      com.example.ui.auth.AuthFormValidator.formatInternationalPhone(haiti, "509 3736-5699")
    )
    assertEquals(
      "+13055551234",
      com.example.ui.auth.AuthFormValidator.formatInternationalPhone(usa, "(305) 555-1234")
    )

    // Invalid inputs must produce targeted field errors
    val invalid = com.example.ui.auth.AuthFormValidator.validateSignUpForm(
      firstName = "A",
      lastName = "",
      email = "invalid-email@",
      dialCode = haiti,
      phoneLocal = "1234",
      referralCode = "X",
      acceptedTerms = false
    )
    assertFalse(invalid.isValid)
    assertNotNull(invalid.firstNameError)
    assertNotNull(invalid.lastNameError)
    assertNotNull(invalid.emailError)
    assertNotNull(invalid.phoneError)
    assertNotNull(invalid.referralError)
    assertNotNull(invalid.termsError)

    // Optional email hint in sign-in mode allows blank, rejects malformed
    assertNull(com.example.ui.auth.AuthFormValidator.validateSignInEmailHint(""))
    assertNotNull(com.example.ui.auth.AuthFormValidator.validateSignInEmailHint("bad-format"))
    assertNull(com.example.ui.auth.AuthFormValidator.validateSignInEmailHint("user@onewallet.app"))

    // Name splitting helper for direct Google Sign-In
    assertEquals("Jean" to "Marc Pierre", com.example.ui.auth.AuthFormValidator.deriveFirstAndLastName("Jean Marc Pierre"))
    assertEquals("Alice" to "", com.example.ui.auth.AuthFormValidator.deriveFirstAndLastName("Alice"))
    assertEquals("" to "", com.example.ui.auth.AuthFormValidator.deriveFirstAndLastName("   "))
  }

  @Test
  fun `email password sign-up validates password strength and confirmation`() {
    val v = com.example.ui.auth.AuthFormValidator
    val haiti = com.example.ui.auth.SUPPORTED_DIAL_CODES.first { it.iso == "HT" }
    fun signUp(password: String, confirmation: String) = v.validateSignUpForm(
      firstName = "Jean", lastName = "Pierre", email = "jean@example.com",
      dialCode = haiti, phoneLocal = "3736 5699", referralCode = "", acceptedTerms = true,
      password = password, passwordConfirmation = confirmation
    )

    assertTrue(signUp("motdepasse1", "motdepasse1").isValid)
    assertNotNull(signUp("court1", "court1").passwordError)            // < 8 characters
    assertNotNull(signUp("seulementdeslettres", "seulementdeslettres").passwordError)
    assertNotNull(signUp("12345678", "12345678").passwordError)        // no letter
    assertNotNull(signUp("a".repeat(72) + "1", "a".repeat(72) + "1").passwordError) // > 72 bytes
    val mismatch = signUp("motdepasse1", "motdepasse2")
    assertNull(mismatch.passwordError)
    assertNotNull(mismatch.passwordConfirmationError)
    assertFalse(mismatch.isValid)

    // Sign-in requires both e-mail and password
    assertEquals(null to null, v.validateSignInForm("user@onewallet.app", "x"))
    assertNotNull(v.validateSignInForm("", "x").first)
    assertNotNull(v.validateSignInForm("user@onewallet.app", "").second)
  }

  @Test
  fun `sign-up metadata is rebuilt into the onboarding profile only when present`() {
    assertNull(com.example.ui.auth.pendingProfileFromSignupMetadata(emptyMap(), "a@b.co"))
    val profile = com.example.ui.auth.pendingProfileFromSignupMetadata(
      mapOf(
        "first_name" to "Jean", "last_name" to "Pierre", "full_name" to "Jean Pierre",
        "phone_number" to "+50937365699", "referral_code" to "ONE8X2K", "preferred_currency" to "USD"
      ),
      "jean@example.com"
    )!!
    assertEquals("Jean Pierre", profile.fullName)
    assertEquals("+50937365699", profile.phoneNumber)
    assertEquals("ONE8X2K", profile.referralCode)
    assertEquals(com.example.model.OneCurrency.USD, profile.preferredCurrency)
    assertEquals("jean@example.com", profile.email)
  }

  @Test
  fun `financial dashboard multi filter combines type currency status and date range accurately`() {
    val nowMs = 1_750_000_000_000L
    val dayMs = 24L * 60L * 60L * 1000L
    val items = listOf(
      com.example.model.TransactionItem(
        id = "tx1",
        type = com.example.model.TransactionType.DEPOSIT,
        title = "Dep HTG",
        subtitle = "",
        amountCrypto = "1000 HTG",
        amountUsd = 7.5,
        timestamp = nowMs - 1_000L,
        status = "APPROVED",
        currency = "HTG"
      ),
      com.example.model.TransactionItem(
        id = "tx2",
        type = com.example.model.TransactionType.DEPOSIT,
        title = "Dep USD pending",
        subtitle = "",
        amountCrypto = "50 USD",
        amountUsd = 50.0,
        timestamp = nowMs - 3L * dayMs,
        status = "PENDING",
        currency = "USD"
      ),
      com.example.model.TransactionItem(
        id = "tx3",
        type = com.example.model.TransactionType.WITHDRAWAL,
        title = "Wdr HTG old",
        subtitle = "",
        amountCrypto = "500 HTG",
        amountUsd = 3.7,
        timestamp = nowMs - 15L * dayMs,
        status = "COMPLETED",
        currency = "HTG"
      ),
      com.example.model.TransactionItem(
        id = "tx4",
        type = com.example.model.TransactionType.TRANSFER_SENT,
        title = "Trf USD very old",
        subtitle = "",
        amountCrypto = "20 USD",
        amountUsd = 20.0,
        timestamp = nowMs - 45L * dayMs,
        status = "REJECTED",
        currency = "USD"
      )
    )

    assertEquals(4, com.example.data.FinancialDashboardCalculator.filterTransactionsMulti(items, nowMs = nowMs).size)

    val combinedHtgDeposits = com.example.data.FinancialDashboardCalculator.filterTransactionsMulti(
      transactions = items,
      typeFilter = "Dépôts",
      currencyFilter = "HTG",
      statusFilter = "Approuvées",
      dateRange = com.example.data.FinancialDashboardCalculator.ActivityDateRange.TODAY,
      nowMs = nowMs
    )
    assertEquals(listOf("tx1"), combinedHtgDeposits.map { it.id })

    val last7Days = com.example.data.FinancialDashboardCalculator.filterTransactionsMulti(
      transactions = items,
      dateRange = com.example.data.FinancialDashboardCalculator.ActivityDateRange.LAST_7_DAYS,
      nowMs = nowMs
    )
    assertEquals(listOf("tx1", "tx2"), last7Days.map { it.id })

    val last30DaysHtg = com.example.data.FinancialDashboardCalculator.filterTransactionsMulti(
      transactions = items,
      currencyFilter = "HTG",
      dateRange = com.example.data.FinancialDashboardCalculator.ActivityDateRange.LAST_30_DAYS,
      nowMs = nowMs
    )
    assertEquals(listOf("tx1", "tx3"), last30DaysHtg.map { it.id })
  }

  @Test
  fun `app language enum resolves fr ht en codes and falls back cleanly to French`() {
    assertEquals(com.example.data.OneAppLanguage.FR, com.example.data.OneAppLanguage.fromCode("fr"))
    assertEquals(com.example.data.OneAppLanguage.HT, com.example.data.OneAppLanguage.fromCode("HT"))
    assertEquals(com.example.data.OneAppLanguage.EN, com.example.data.OneAppLanguage.fromCode("en"))
    assertEquals(com.example.data.OneAppLanguage.FR, com.example.data.OneAppLanguage.fromCode(null))
    assertEquals(com.example.data.OneAppLanguage.FR, com.example.data.OneAppLanguage.fromCode("es"))
  }

  @Test
  fun `tranzak http error mapper formats 404, 401, 403, 400, 5xx and network exceptions clearly`() {
    val html404 = com.example.data.TranzakHttpErrorMapper.mapHttpError(404, "<html>Not Found</html>")
    assertTrue(html404.contains("HTTP 404"))
    assertTrue(html404.contains("Fonction Tranzak Supabase"))

    val txMissing404 = com.example.data.TranzakHttpErrorMapper.mapHttpError(404, """{"error":"Payment not found"}""")
    assertTrue(txMissing404.contains("Transaction Tranzak introuvable"))

    val auth401 = com.example.data.TranzakHttpErrorMapper.mapHttpError(401, """{"error":"Invalid or expired Supabase access token."}""")
    assertTrue(auth401.contains("HTTP 401"))

    val forbidden403 = com.example.data.TranzakHttpErrorMapper.mapHttpError(403, """{"error":"Invalid webhook signature"}""")
    assertTrue(forbidden403.contains("HTTP 403"))
    assertTrue(forbidden403.contains("Invalid webhook signature"))

    val bad400 = com.example.data.TranzakHttpErrorMapper.mapHttpError(400, """{"error":"Invalid payment amount."}""")
    assertTrue(bad400.contains("HTTP 400"))
    assertTrue(bad400.contains("Invalid payment amount."))

    val gateway502 = com.example.data.TranzakHttpErrorMapper.mapHttpError(502, "")
    assertTrue(gateway502.contains("HTTP 502"))

    val timeoutMsg = com.example.data.TranzakHttpErrorMapper.mapNetworkException(java.net.SocketTimeoutException("timed out")).message.orEmpty()
    assertTrue(timeoutMsg.contains("Délai d'attente dépassé"))

    val offlineMsg = com.example.data.TranzakHttpErrorMapper.mapNetworkException(java.net.UnknownHostException("cloudfunctions.net")).message.orEmpty()
    assertTrue(offlineMsg.contains("Connexion réseau impossible"))
  }

  @Test
  fun transactionHistory_keepsOnlyDepositsWithdrawalsAndP2pTransfers() {
    assertEquals(
      setOf(TransactionType.DEPOSIT, TransactionType.WITHDRAWAL, TransactionType.TRANSFER_SENT, TransactionType.TRANSFER_RECEIVED),
      com.example.model.HISTORY_TRANSACTION_TYPES
    )
    fun tx(id: String, type: TransactionType) =
      TransactionItem(id = id, type = type, title = id, subtitle = "", amountCrypto = "", amountUsd = 1.0, timestamp = 0L)
    val all = listOf(
      tx("dep", TransactionType.DEPOSIT),
      tx("out", TransactionType.TRANSFER_SENT),
      tx("in", TransactionType.TRANSFER_RECEIVED),
      tx("crypto", TransactionType.SEND)
    )
    val p2p = com.example.data.FinancialDashboardCalculator.filterTransactionsMulti(all, typeFilter = "Transferts")
    assertEquals(listOf("out", "in"), p2p.map { it.id })
  }

  @Test
  fun transactionHistory_dayHeaders() {
    val now = java.util.Calendar.getInstance().apply { set(2026, 11, 8, 15, 0, 0) }.timeInMillis
    val hour = 60L * 60L * 1000L
    assertEquals("Aujourd'hui", com.example.ui.screens.historyDayLabel(now - 2 * hour, now))
    assertEquals("Hier", com.example.ui.screens.historyDayLabel(now - 20 * hour, now))
    assertEquals("Samedi 5 décembre 2026", com.example.ui.screens.historyDayLabel(now - 72 * hour, now))
  }
}
