package com.seekertap.solana

import android.app.Application
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.solanamobile.seekerconnect.DappIdentity
import com.solanamobile.seekerconnect.SeekerConnect
import com.solanamobile.seekerconnect.SeekerConnectConfig
import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.android.MwaSeekerLink
import com.solanamobile.seekerconnect.android.SharedPreferencesAuthorizationCache
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SeekerTab(val label: String) {
    TAP_PAY("Tap & Pay"),
    XRAY("Scan & X-Ray"),
    ALERTS("Alerts"),
    SEEKER_HUB("Seeker Hub"),
}

data class SignedReceiptModel(
    val type: String,
    val signatureBase58: String,
    val summary: String,
    val memo: String,
    val broadcastAttempted: Boolean,
    val rpcSignature: String?,
)

data class SeekerTapUiState(
    val activeTab: SeekerTab = SeekerTab.TAP_PAY,
    val walletAddress: String? = null,
    val isConnectingOrSigning: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    // POS Tab
    val selectedFiat: String = "USD",
    val fiatAmountText: String = "4.50",
    val selectedPayMint: String = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", // BONK
    val merchantAddress: String = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU",
    val posQuote: PosQuoteModel? = null,
    val isQuoteLoading: Boolean = false,
    val signedReceipt: SignedReceiptModel? = null,
    // X-Ray Tab
    val coreTokens: List<CoreTokenPulse> = emptyList(),
    val trendingPools: List<TrendingPoolPulse> = emptyList(),
    val inspectMintInput: String = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
    val inspectedToken: TokenInspectModel? = null,
    val isInspecting: Boolean = false,
    // Alerts Tab
    val alertRules: List<PriceAlertRule> = listOf(
        PriceAlertRule(
            id = "bonk-liq",
            symbol = "BONK",
            mint = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
            condition = "Pool Liquidity Guardrail",
            thresholdValue = 25000.0,
        ),
        PriceAlertRule(
            id = "jup-spike",
            symbol = "JUP",
            mint = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN",
            condition = "24h Volume Breakout",
            thresholdValue = 1000000.0,
        ),
    ),
    val customAlertThresholdText: String = "25000",
    // Seeker Hub Tab
    val walletOverview: WalletOverviewModel? = null,
    val isWalletLoading: Boolean = false,
    val widgetSyncMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val dialogs = SeekerConnectDialogState()

    private val seekerConnect = SeekerConnect(
        SeekerConnectConfig(
            identity = DappIdentity(
                "SeekerTap",
                "https://seekertap-solana.vercel.app",
                "favicon.ico",
            ),
            chain = "solana:devnet",
        ),
        MwaSeekerLink(application),
        SharedPreferencesAuthorizationCache(application),
        dialogs,
    )

    private val _uiState = MutableStateFlow(SeekerTapUiState())
    val uiState: StateFlow<SeekerTapUiState> = _uiState.asStateFlow()

    init {
        AlertNotifications.ensureChannel(application)
        AlertNotifications.scheduleBackgroundWatcher(application)

        seekerConnect.authorization
            .onEach { auth ->
                val addr = auth?.accounts?.firstOrNull()?.address
                _uiState.update { it.copy(walletAddress = addr) }
                if (addr != null) {
                    refreshWalletOverview(addr)
                }
            }
            .launchIn(viewModelScope)

        viewModelScope.launch {
            seekerConnect.restore()
            refreshPosQuote()
            refreshMarketPulse()
            inspectToken(_uiState.value.inspectMintInput)
            refreshWalletOverview("Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU")
        }
    }

    fun selectTab(tab: SeekerTab) {
        _uiState.update { it.copy(activeTab = tab, errorMessage = null) }
    }

    fun setFiatAndAmount(fiat: String, amountText: String) {
        _uiState.update { it.copy(selectedFiat = fiat, fiatAmountText = amountText) }
        refreshPosQuote()
    }

    fun setPayMint(mint: String) {
        _uiState.update { it.copy(selectedPayMint = mint) }
        refreshPosQuote()
    }

    fun setInspectMintInput(mint: String) {
        _uiState.update { it.copy(inspectMintInput = mint) }
    }

    fun setCustomAlertThreshold(value: String) {
        _uiState.update { it.copy(customAlertThresholdText = value) }
    }

    fun handleIncomingUri(uri: Uri?) {
        if (uri == null) return
        val raw = uri.toString()
        if (uri.scheme == "seekertap" && uri.host == "alert") {
            val mint = uri.getQueryParameter("mint")
            if (!mint.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        activeTab = SeekerTab.TAP_PAY,
                        selectedPayMint = mint,
                        statusMessage = "Opened from live price alert deep link.",
                    )
                }
                refreshPosQuote()
            }
            return
        }
        if (uri.scheme == "solana") {
            val parsed = SolanaTxBuilder.parseQrInput(raw)
            _uiState.update { s ->
                s.copy(
                    activeTab = SeekerTab.TAP_PAY,
                    selectedPayMint = parsed.mint ?: s.selectedPayMint,
                    merchantAddress = parsed.recipient ?: s.merchantAddress,
                    statusMessage = "Loaded Solana Pay checkout via deep link / NFC.",
                )
            }
            refreshPosQuote()
        }
    }

    fun handleScannedQrString(raw: String) {
        val parsed = SolanaTxBuilder.parseQrInput(raw)
        val targetMint = parsed.mint
        if (targetMint.isNullOrBlank()) {
            _uiState.update {
                it.copy(errorMessage = "QR code did not contain a valid Solana address or URI.")
            }
            return
        }
        _uiState.update {
            it.copy(
                inspectMintInput = targetMint,
                activeTab = SeekerTab.XRAY,
                statusMessage = "Decoded Solana QR: ${targetMint.take(6)}…${targetMint.takeLast(4)}",
                errorMessage = null,
            )
        }
        inspectToken(targetMint)
    }

    fun refreshPosQuote() {
        val amount = _uiState.value.fiatAmountText.toDoubleOrNull()?.takeIf { it > 0 } ?: 4.50
        val fiat = _uiState.value.selectedFiat
        val mint = _uiState.value.selectedPayMint
        viewModelScope.launch {
            _uiState.update { it.copy(isQuoteLoading = true, errorMessage = null) }
            SeekerTapRepository.fetchPosQuote(fiat, amount, mint)
                .onSuccess { quote ->
                    _uiState.update { it.copy(posQuote = quote, isQuoteLoading = false) }
                    syncHomeWidgetFromQuote(quote)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isQuoteLoading = false,
                            errorMessage = err.message ?: "Unable to fetch CoinGecko quote",
                        )
                    }
                }
        }
    }

    fun refreshMarketPulse() {
        viewModelScope.launch {
            SeekerTapRepository.fetchMarketPulse()
                .onSuccess { (core, pools) ->
                    _uiState.update { it.copy(coreTokens = core, trendingPools = pools) }
                }
        }
    }

    fun inspectToken(mint: String = _uiState.value.inspectMintInput) {
        val cleanMint = mint.trim()
        if (cleanMint.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isInspecting = true, inspectMintInput = cleanMint, errorMessage = null) }
            SeekerTapRepository.inspectToken(cleanMint)
                .onSuccess { data ->
                    _uiState.update { it.copy(inspectedToken = data, isInspecting = false) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isInspecting = false,
                            errorMessage = err.message ?: "Inspection failed",
                        )
                    }
                }
        }
    }

    fun refreshWalletOverview(addressOverride: String? = null) {
        val target = addressOverride ?: _uiState.value.walletAddress
        ?: "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"
        viewModelScope.launch {
            _uiState.update { it.copy(isWalletLoading = true) }
            SeekerTapRepository.fetchWalletOverview(target)
                .onSuccess { overview ->
                    _uiState.update { it.copy(walletOverview = overview, isWalletLoading = false) }
                }
                .onFailure {
                    _uiState.update { it.copy(isWalletLoading = false) }
                }
        }
    }

    fun connect(host: ComponentActivity) = host.lifecycleScope.launch {
        performWalletOp("Connecting Seeker / Mobile Wallet Adapter...") {
            val auth = seekerConnect.connect(host)
            val addr = auth.accounts.firstOrNull()?.address
            "Connected to ${addr?.take(4)}…${addr?.takeLast(4)}"
        }
    }

    fun disconnect() = viewModelScope.launch {
        seekerConnect.disconnect()
        _uiState.update {
            it.copy(
                walletAddress = null,
                signedReceipt = null,
                statusMessage = "Wallet disconnected.",
            )
        }
    }

    fun payAndSignWithSeeker(host: ComponentActivity, onSuccessHaptic: () -> Unit = {}) =
        host.lifecycleScope.launch {
            performWalletOp("Requesting MWA / Seeker transaction signature...") {
                val addr = _uiState.value.walletAddress
                    ?: seekerConnect.connect(host).accounts.firstOrNull()?.address
                    ?: throw IllegalStateException("No Solana account authorized")

                val quote = _uiState.value.posQuote
                val memo = if (quote != null) {
                    "SeekerTap POS | ${quote.fiatAmount} ${quote.fiatCurrency} -> ${quote.tokenAmount} ${quote.symbol} | CoinGecko"
                } else {
                    "SeekerTap POS | 4.50 USD -> BONK | CoinGecko"
                }

                val blockhash = SeekerTapRepository.fetchDevnetRecentBlockhash()
                val unsignedTx = SolanaTxBuilder.buildUnsignedMemoTransaction(
                    payerPubkeyBase58 = addr,
                    memoText = memo,
                    recentBlockhashBase58 = blockhash,
                )

                val signedList = seekerConnect.signTransactions(host, listOf(unsignedTx))
                val signedTx = signedList.first()
                val sigBase58 = SolanaTxBuilder.extractFirstSignatureBase58(signedTx)
                val rpcSig = SeekerTapRepository.broadcastSignedDevnetTx(signedTx)

                onSuccessHaptic()
                _uiState.update {
                    it.copy(
                        signedReceipt = SignedReceiptModel(
                            type = "MWA Signed Solana Transaction",
                            signatureBase58 = sigBase58,
                            summary = if (quote != null) {
                                "${quote.fiatAmount} ${quote.fiatCurrency} (${quote.tokenAmount} ${quote.symbol})"
                            } else {
                                "4.50 USD Attestation"
                            },
                            memo = memo,
                            broadcastAttempted = true,
                            rpcSignature = rpcSig,
                        ),
                    )
                }
                "Signed via MWA! Sig: ${sigBase58.take(8)}…${sigBase58.takeLast(6)}"
            }
        }

    fun signReceiptMessage(host: ComponentActivity, onSuccessHaptic: () -> Unit = {}) =
        host.lifecycleScope.launch {
            performWalletOp("Requesting MWA message signature...") {
                val addr = _uiState.value.walletAddress
                    ?: seekerConnect.connect(host).accounts.firstOrNull()?.address
                    ?: throw IllegalStateException("No Solana account authorized")

                val quote = _uiState.value.posQuote
                val msgText =
                    "SeekerTap Receipt | ${quote?.fiatAmount ?: 4.50} ${quote?.fiatCurrency ?: "USD"} -> ${quote?.symbol ?: "BONK"} | CoinGecko"
                val sigBytes = seekerConnect
                    .signMessages(host, listOf(addr), listOf(msgText.encodeToByteArray()))
                    .single()
                val sigBase58 = SolanaBase58.encode(sigBytes)

                onSuccessHaptic()
                _uiState.update {
                    it.copy(
                        signedReceipt = SignedReceiptModel(
                            type = "MWA Signed Message Attestation",
                            signatureBase58 = sigBase58,
                            summary = msgText,
                            memo = msgText,
                            broadcastAttempted = false,
                            rpcSignature = null,
                        ),
                    )
                }
                "Message signed: ${sigBase58.take(8)}…${sigBase58.takeLast(6)}"
            }
        }

    fun addAlertRule(symbol: String, mint: String) {
        val threshold = _uiState.value.customAlertThresholdText.toDoubleOrNull() ?: 25000.0
        val app = getApplication<Application>()
        app.getSharedPreferences("seekertap_alerts", Application.MODE_PRIVATE)
            .edit()
            .putString("watched_mint", mint)
            .putFloat("min_liquidity_usd", threshold.toFloat())
            .apply()

        val newRule = PriceAlertRule(
            id = "rule-${System.currentTimeMillis()}",
            symbol = symbol,
            mint = mint,
            condition = "Liquidity / Price Watch",
            thresholdValue = threshold,
        )
        _uiState.update {
            it.copy(
                alertRules = listOf(newRule) + it.alertRules,
                statusMessage = "Scheduled WorkManager background watch for $symbol.",
            )
        }
    }

    fun sendLiveTestAlert() {
        val quote = _uiState.value.posQuote
        val sym = quote?.symbol ?: "BONK"
        val mint = quote?.payMint ?: _uiState.value.selectedPayMint
        val title = "SeekerTap Alert: $sym Ready for Checkout"
        val body = if (quote != null) {
            "1 ${quote.symbol} = $${String.format(java.util.Locale.US, "%.6f", quote.tokenPriceUsd)} · Pool $${quote.topPoolLiquidityUsd.toInt()} · Tap to open POS"
        } else {
            "CoinGecko live price & liquidity alert · Tap to open POS checkout"
        }

        AlertNotifications.sendPushAlert(
            context = getApplication(),
            title = title,
            body = body,
            mint = mint,
        )
        _uiState.update {
            it.copy(statusMessage = "Dispatched Android push notification for $sym with 1-tap POS deep link.")
        }
    }

    fun syncHomeWidgetManually() {
        val quote = _uiState.value.posQuote
        val text = if (quote != null) {
            "${quote.symbol}: $${String.format(java.util.Locale.US, "%.6f", quote.tokenPriceUsd)}"
        } else {
            "SOL & Long-Tail Market Pulse"
        }
        val sub = if (quote != null) {
            "${quote.fiatAmount} ${quote.fiatCurrency} = ${quote.tokenAmount} ${quote.symbol} · Powered by CoinGecko API"
        } else {
            "Powered by CoinGecko API · Tap to pay"
        }

        SeekerTapWidgetProvider.saveSnapshotAndRefresh(
            context = getApplication(),
            headline = text,
            subtext = sub,
        )
        _uiState.update {
            it.copy(widgetSyncMessage = "Home-screen Android widget synced with live CoinGecko data.")
        }
    }

    private fun syncHomeWidgetFromQuote(quote: PosQuoteModel) {
        SeekerTapWidgetProvider.saveSnapshotAndRefresh(
            context = getApplication(),
            headline = "${quote.symbol}: $${String.format(java.util.Locale.US, "%.6f", quote.tokenPriceUsd)}",
            subtext = "${quote.fiatAmount} ${quote.fiatCurrency} = ${quote.tokenAmount} ${quote.symbol} · CoinGecko API",
        )
    }

    private suspend fun performWalletOp(
        loadingStatus: String,
        block: suspend () -> String?,
    ) {
        _uiState.update {
            it.copy(isConnectingOrSigning = true, statusMessage = loadingStatus, errorMessage = null)
        }
        try {
            val resultMsg = block()
            _uiState.update { it.copy(statusMessage = resultMsg) }
        } catch (e: SeekerConnectException) {
            _uiState.update { it.copy(errorMessage = "Wallet error: ${e.code}") }
        } catch (e: Exception) {
            _uiState.update { it.copy(errorMessage = e.message ?: "Wallet action failed") }
        } finally {
            _uiState.update { it.copy(isConnectingOrSigning = false) }
        }
    }
}
