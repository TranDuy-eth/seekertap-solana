package com.seekertap.solana

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TapAndPlay
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seekertap.solana.ui.theme.CardBorder
import com.seekertap.solana.ui.theme.CautionAmber
import com.seekertap.solana.ui.theme.CoinGeckoLime
import com.seekertap.solana.ui.theme.ObsidianBg
import com.seekertap.solana.ui.theme.RiskRed
import com.seekertap.solana.ui.theme.SeekerTapTheme
import com.seekertap.solana.ui.theme.SolanaEmerald
import com.seekertap.solana.ui.theme.SolanaPurple
import com.seekertap.solana.ui.theme.SurfaceCard
import com.seekertap.solana.ui.theme.SurfaceElevated
import com.seekertap.solana.ui.theme.TextPrimary
import com.seekertap.solana.ui.theme.TextSecondary
import com.solanamobile.seekerconnect.compose.SeekerConnectButton
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            SeekerTapTheme {
                val viewModel: MainViewModel = viewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(intent?.data) {
                    viewModel.handleIncomingUri(intent?.data)
                }

                SeekerTapAppShell(
                    activity = this,
                    state = state,
                    viewModel = viewModel,
                )
                SeekerConnectDialogs(viewModel.dialogs)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
private fun SeekerTapAppShell(
    activity: ComponentActivity,
    state: SeekerTapUiState,
    viewModel: MainViewModel,
) {
    val haptic = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current

    val qrCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        if (bitmap != null) {
            val decoded = QrUtils.decodeQrFromBitmap(bitmap)
            if (decoded != null) {
                viewModel.handleScannedQrString(decoded)
            } else {
                viewModel.inspectToken("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263")
            }
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceCard)
                    .padding(top = 36.dp, start = 16.dp, end = 16.dp, bottom = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(SolanaEmerald),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SeekerTap",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = SolanaPurple.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = "SEEKER",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SolanaEmerald,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = "Solana POS · Token X-Ray · Alerts",
                            fontSize = 11.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (state.walletAddress != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.disconnect() },
                            border = BorderStroke(1.dp, SolanaEmerald.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "${state.walletAddress.take(4)}…${state.walletAddress.takeLast(4)}",
                                color = SolanaEmerald,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }

                if (state.walletAddress == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .semantics { contentDescription = "btn_connect_wallet" },
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        SeekerConnectButton(
                            onClick = { viewModel.connect(activity) },
                            enabled = !state.isConnectingOrSigning,
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column {
                // Mandatory CoinGecko attribution visible on every screen
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0C1418))
                        .clickable { uriHandler.openUri("https://www.coingecko.com/en/api") }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Powered by CoinGecko API",
                        fontSize = 11.sp,
                        color = CoinGeckoLime,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                    Text(
                        text = if (state.posQuote?.source?.contains("Pro", ignoreCase = true) == true) "Analyst/Pro API · Devnet" else "Solana Devnet",
                        fontSize = 10.sp,
                        color = TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                    )
                }

                NavigationBar(
                    containerColor = SurfaceCard,
                    tonalElevation = 0.dp,
                ) {
                    val icons = mapOf(
                        SeekerTab.TAP_PAY to Icons.Default.TapAndPlay,
                        SeekerTab.XRAY to Icons.Default.QrCodeScanner,
                        SeekerTab.ALERTS to Icons.Default.NotificationsActive,
                        SeekerTab.SEEKER_HUB to Icons.Default.AccountBalanceWallet,
                    )
                    SeekerTab.entries.forEach { tab ->
                        val selected = state.activeTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = icons[tab] ?: Icons.Default.TapAndPlay,
                                    contentDescription = tab.label,
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ObsidianBg,
                                selectedTextColor = SolanaEmerald,
                                indicatorColor = SolanaEmerald,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.statusMessage?.let { msg ->
                StatusBanner(text = msg, isError = false)
            }
            state.errorMessage?.let { err ->
                StatusBanner(text = err, isError = true)
            }

            when (state.activeTab) {
                SeekerTab.TAP_PAY -> TapAndPayTab(
                    state = state,
                    onSelectFiat = { f -> viewModel.setFiatAndAmount(f, state.fiatAmountText) },
                    onSelectAmount = { a -> viewModel.setFiatAndAmount(state.selectedFiat, a) },
                    onSelectMint = { m -> viewModel.setPayMint(m) },
                    onRefreshQuote = { viewModel.refreshPosQuote() },
                    onPayAndSign = {
                        viewModel.payAndSignWithSeeker(activity) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onSignMessage = {
                        viewModel.signReceiptMessage(activity) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onOpenExplorer = { url -> uriHandler.openUri(url) },
                )

                SeekerTab.XRAY -> ScanXRayTab(
                    state = state,
                    onUpdateMintInput = { viewModel.setInspectMintInput(it) },
                    onInspect = { viewModel.inspectToken(it) },
                    onScanCamera = { qrCameraLauncher.launch(null) },
                    onPayWithToken = { mint ->
                        viewModel.setPayMint(mint)
                        viewModel.selectTab(SeekerTab.TAP_PAY)
                    },
                )

                SeekerTab.ALERTS -> AlertsTab(
                    state = state,
                    onThresholdChange = { viewModel.setCustomAlertThreshold(it) },
                    onAddRule = { sym, mint -> viewModel.addAlertRule(sym, mint) },
                    onSendTestAlert = { viewModel.sendLiveTestAlert() },
                )

                SeekerTab.SEEKER_HUB -> SeekerHubTab(
                    state = state,
                    onRefreshWallet = { viewModel.refreshWalletOverview() },
                    onSyncWidget = { viewModel.syncHomeWidgetManually() },
                )
            }
        }
    }
}

@Composable
private fun StatusBanner(text: String, isError: Boolean) {
    val bg = if (isError) RiskRed.copy(alpha = 0.14f) else SolanaEmerald.copy(alpha = 0.12f)
    val border = if (isError) RiskRed.copy(alpha = 0.5f) else SolanaEmerald.copy(alpha = 0.4f)
    val fg = if (isError) RiskRed else SolanaEmerald
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun TapAndPayTab(
    state: SeekerTapUiState,
    onSelectFiat: (String) -> Unit,
    onSelectAmount: (String) -> Unit,
    onSelectMint: (String) -> Unit,
    onRefreshQuote: () -> Unit,
    onPayAndSign: () -> Unit,
    onSignMessage: () -> Unit,
    onOpenExplorer: (String) -> Unit,
) {
    val fiats = listOf("USD", "VND", "EUR", "SGD")
    val presets = when (state.selectedFiat) {
        "VND" -> listOf("50000", "120000", "350000")
        else -> listOf("4.50", "18.00", "45.00")
    }
    val payTokens = listOf(
        "BONK" to "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
        "SOL" to "So11111111111111111111111111111111111111112",
        "USDC" to "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v",
        "JUP" to "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN",
        "WIF" to "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm",
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, CardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Merchant Tap & Pay Terminal",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Bill in local fiat · Customer settles with any SPL",
                        fontSize = 12.sp,
                        color = TextSecondary,
                    )
                }
                IconButton(onClick = onRefreshQuote) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Quote", tint = SolanaEmerald)
                }
            }

            // Fiat selector
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                fiats.forEach { fiat ->
                    FilterChip(
                        selected = state.selectedFiat == fiat,
                        onClick = { onSelectFiat(fiat) },
                        label = { Text(fiat, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SolanaEmerald,
                            selectedLabelColor = ObsidianBg,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = state.fiatAmountText,
                onValueChange = onSelectAmount,
                label = { Text("Bill Amount (${state.selectedFiat})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { amt ->
                    OutlinedButton(
                        onClick = { onSelectAmount(amt) },
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("$amt ${state.selectedFiat}", fontSize = 11.sp, color = TextPrimary)
                    }
                }
            }

            Text("Customer Pay Token", fontSize = 12.sp, color = TextSecondary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                payTokens.forEach { (sym, mint) ->
                    FilterChip(
                        selected = state.selectedPayMint.equals(mint, ignoreCase = true),
                        onClick = { onSelectMint(mint) },
                        label = { Text(sym, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CoinGeckoLime,
                            selectedLabelColor = ObsidianBg,
                        ),
                    )
                }
            }
        }
    }

    // Live CoinGecko Quote & Solana Pay QR
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, CardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.isQuoteLoading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SolanaEmerald)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Fetching live CoinGecko FX & DEX pool depth…", color = TextSecondary, fontSize = 13.sp)
                }
            }

            val quote = state.posQuote
            if (quote != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${quote.tokenAmount} ${quote.symbol}",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = SolanaEmerald,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text(
                            text = "${quote.fiatAmount} ${quote.fiatCurrency} ($${quote.usdEquivalent} USD)",
                            fontSize = 13.sp,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Rate: $${String.format(Locale.US, "%.6f", quote.tokenPriceUsd)} · Pool $${quote.topPoolLiquidityUsd.toInt()}",
                            fontSize = 11.sp,
                            color = TextSecondary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = SolanaEmerald.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = "NFC BEAM READY",
                                    fontSize = 10.sp,
                                    color = SolanaEmerald,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                            Surface(
                                color = CoinGeckoLime.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = "0% SEEKER SGT FEE",
                                    fontSize = 10.sp,
                                    color = CoinGeckoLime,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    val qrUri = remember(quote) {
                        SolanaTxBuilder.buildSolanaPayUri(
                            recipient = state.merchantAddress,
                            amountTokens = quote.tokenAmount,
                            payMint = quote.payMint,
                            memo = "SeekerTap ${quote.fiatAmount} ${quote.fiatCurrency}",
                        )
                    }
                    val qrBitmap = remember(qrUri) { QrUtils.generateQrBitmap(qrUri, 260) }
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Solana Pay QR Code",
                            modifier = Modifier
                                .size(116.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, CardBorder, RoundedCornerShape(10.dp)),
                        )
                    }
                }
            }

            Button(
                onClick = onPayAndSign,
                enabled = !state.isConnectingOrSigning,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SolanaEmerald,
                    contentColor = ObsidianBg,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .semantics { contentDescription = "btn_pay_sign" },
            ) {
                Text(
                    text = if (state.isConnectingOrSigning) "Waiting for Wallet…" else "Pay & Sign with Seeker Connect",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }

            OutlinedButton(
                onClick = onSignMessage,
                enabled = !state.isConnectingOrSigning,
                border = BorderStroke(1.dp, CardBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Sign Message Attestation via MWA",
                    color = TextPrimary,
                    fontSize = 12.sp,
                )
            }
        }
    }

    // Verified MWA Signed Receipt Card
    state.signedReceipt?.let { receipt ->
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0E231B)),
            border = BorderStroke(1.dp, SolanaEmerald.copy(alpha = 0.65f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SolanaEmerald)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Verified Signed Payment Receipt",
                        fontWeight = FontWeight.Bold,
                        color = SolanaEmerald,
                        fontSize = 15.sp,
                    )
                }
                Text("Type: ${receipt.type}", color = TextPrimary, fontSize = 12.sp)
                Text("Order: ${receipt.summary}", color = TextPrimary, fontSize = 12.sp)
                Text(
                    text = "Signature: ${receipt.signatureBase58}",
                    color = CoinGeckoLime,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                )
                Text(
                    text = "Memo: ${receipt.memo}",
                    color = TextSecondary,
                    fontSize = 11.sp,
                )
                OutlinedButton(
                    onClick = {
                        onOpenExplorer(
                            "https://explorer.solana.com/tx/${receipt.signatureBase58}?cluster=devnet",
                        )
                    },
                    border = BorderStroke(1.dp, SolanaEmerald),
                ) {
                    Text("Inspect on Solana Explorer", color = SolanaEmerald, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ScanXRayTab(
    state: SeekerTapUiState,
    onUpdateMintInput: (String) -> Unit,
    onInspect: (String) -> Unit,
    onScanCamera: () -> Unit,
    onPayWithToken: (String) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, CardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Scan Before You Buy · Token X-Ray",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Camera QR + CoinGecko Onchain security + Solana RPC authorities",
                        fontSize = 12.sp,
                        color = TextSecondary,
                    )
                }
                Button(
                    onClick = onScanCamera,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoinGeckoLime,
                        contentColor = ObsidianBg,
                    ),
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan QR", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            OutlinedTextField(
                value = state.inspectMintInput,
                onValueChange = onUpdateMintInput,
                label = { Text("Paste Solana SPL / Token-2022 Mint") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = { onInspect(state.inspectMintInput) },
                enabled = !state.isInspecting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SolanaEmerald,
                    contentColor = ObsidianBg,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.isInspecting) "Auditing Token…" else "Run Safety X-Ray")
            }

            if (state.trendingPools.isNotEmpty()) {
                Text("Live Trending Long-Tail Pools (CoinGecko)", fontSize = 12.sp, color = CoinGeckoLime)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.trendingPools.take(6).forEach { pool ->
                        FilterChip(
                            selected = pool.baseMint.equals(state.inspectMintInput, ignoreCase = true),
                            onClick = { if (pool.baseMint.isNotBlank()) onInspect(pool.baseMint) },
                            label = {
                                Text(
                                    "${pool.baseSymbol} ($${pool.reserveUsd.toInt() / 1000}k)",
                                    fontSize = 11.sp,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    state.inspectedToken?.let { t ->
        val scoreColor = when {
            t.safetyScore >= 75 -> SolanaEmerald
            t.safetyScore >= 45 -> CautionAmber
            else -> RiskRed
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            border = BorderStroke(1.dp, scoreColor.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "${t.name} (${t.symbol})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "$${String.format(Locale.US, "%.6f", t.priceUsd)} · 24h ${t.change24hPct}%",
                            color = CoinGeckoLime,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                        )
                    }
                    Surface(
                        color = scoreColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "${t.safetyScore}/100",
                                fontWeight = FontWeight.Bold,
                                color = scoreColor,
                                fontSize = 16.sp,
                            )
                            Text(t.verdict, fontSize = 10.sp, color = scoreColor)
                        }
                    }
                }

                // Native Jetpack Compose 24h OHLCV Sparkline
                if (t.sparkline.size >= 2) {
                    SparklineChart(
                        points = t.sparkline,
                        lineColor = scoreColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp),
                    )
                }

                MetricRow("Pool Liquidity (${t.topPoolName})", "$${t.liquidityUsd.toInt()}")
                MetricRow("24h Buys vs Sells", "${t.buys24h} buys / ${t.sells24h} sells")
                MetricRow(
                    "Top-10 Holder Concentration",
                    if (t.top10HolderPct > 0) "${t.top10HolderPct}%" else "Unavailable",
                )
                MetricRow(
                    "Solana Mint Authority",
                    when (t.isImmutableMint) {
                        true -> "Revoked (Safe)"
                        false -> "Active Mint Authority!"
                        null -> "Unverified"
                    },
                )
                MetricRow(
                    "Solana Freeze Authority",
                    when (t.isFreezeDisabled) {
                        true -> "Revoked (Safe)"
                        false -> "Active Freeze Risk!"
                        null -> "Unverified"
                    },
                )
                t.gtScore?.let { gt ->
                    MetricRow("CoinGecko GT Score", "$gt / 100")
                }

                Button(
                    onClick = { onPayWithToken(t.address) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolanaEmerald,
                        contentColor = ObsidianBg,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Use ${t.symbol} in Tap & Pay", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SparklineChart(
    points: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceElevated)
            .padding(8.dp),
    ) {
        val min = points.minOrNull() ?: 0.0
        val max = points.maxOrNull() ?: 1.0
        val range = (max - min).takeIf { it > 0 } ?: 1.0
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)

        val path = Path()
        points.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalizedY = ((value - min) / range).toFloat()
            val y = size.height - (normalizedY * size.height)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )
        drawLine(
            color = CardBorder,
            start = Offset(0f, size.height),
            end = Offset(size.width, size.height),
            strokeWidth = 2f,
        )
    }
}

@Composable
private fun AlertsTab(
    state: SeekerTapUiState,
    onThresholdChange: (String) -> Unit,
    onAddRule: (String, String) -> Unit,
    onSendTestAlert: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, CardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Background Push Watchers (WorkManager)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                text = "Monitors CoinGecko price & DEX liquidity every 15 minutes and triggers 1-tap Tap & Pay notifications.",
                fontSize = 12.sp,
                color = TextSecondary,
            )

            OutlinedTextField(
                value = state.customAlertThresholdText,
                onValueChange = onThresholdChange,
                label = { Text("Min Safe Liquidity Alert Threshold (USD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onAddRule(
                            state.posQuote?.symbol ?: "BONK",
                            state.selectedPayMint,
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolanaEmerald,
                        contentColor = ObsidianBg,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Save Watcher", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Button(
                    onClick = onSendTestAlert,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoinGeckoLime,
                        contentColor = ObsidianBg,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "btn_test_alert" },
                ) {
                    Text("Test Push Alert", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }

    state.alertRules.forEach { rule ->
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            border = BorderStroke(1.dp, CardBorder),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("${rule.symbol} · ${rule.condition}", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Threshold: $${rule.thresholdValue.toInt()} · Mint ${rule.mint.take(6)}…",
                        color = TextSecondary,
                        fontSize = 11.sp,
                    )
                }
                Surface(
                    color = SolanaEmerald.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = "ACTIVE",
                        color = SolanaEmerald,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SeekerHubTab(
    state: SeekerTapUiState,
    onRefreshWallet: () -> Unit,
    onSyncWidget: () -> Unit,
) {
    val overview = state.walletOverview
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, CardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Seeker Portfolio & Hardware Perks",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = overview?.tierLabel ?: "Connect Seeker Wallet to verify SGT / SKR",
                        fontSize = 12.sp,
                        color = CoinGeckoLime,
                    )
                }
                IconButton(onClick = onRefreshWallet) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Wallet", tint = SolanaEmerald)
                }
            }

            if (overview != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    SolanaEmerald.copy(alpha = 0.14f),
                                    SolanaPurple.copy(alpha = 0.16f),
                                ),
                            ),
                        )
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("CoinGecko Live Valuation", fontSize = 11.sp, color = TextSecondary)
                        Text(
                            text = "$${String.format(Locale.US, "%.2f", overview.totalPortfolioUsd)} USD",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Devnet: ${overview.devnetSol} SOL", fontSize = 11.sp, color = SolanaEmerald)
                        Text("Mainnet: ${overview.mainnetSol} SOL", fontSize = 11.sp, color = TextSecondary)
                    }
                }

                MetricRow(
                    "Seeker Genesis Token (SGT)",
                    if (overview.hasSeekerGenesisToken) "Verified Holder" else "Preview Mode Active (0% Fee)",
                )
                MetricRow(
                    "SKR Reward Eligibility",
                    if (overview.hasSkr) "Active SKR Tier" else "Ready on Seeker Mainnet",
                )
            }

            Button(
                onClick = onSyncWidget,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SolanaEmerald,
                    contentColor = ObsidianBg,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "btn_sync_widget" },
            ) {
                Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sync Android Home-Screen Widget", fontWeight = FontWeight.Bold)
            }

            state.widgetSyncMessage?.let { msg ->
                Text(msg, color = SolanaEmerald, fontSize = 12.sp)
            }
        }
    }

    if (overview != null && overview.holdings.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            border = BorderStroke(1.dp, CardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mainnet SPL Holdings", color = TextPrimary, fontWeight = FontWeight.Bold)
                overview.holdings.take(8).forEach { h ->
                    MetricRow(
                        "${h.symbol} (${String.format(Locale.US, "%.2f", h.uiAmount)})",
                        "$${String.format(Locale.US, "%.2f", h.valueUsd)}",
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.weight(1f))
        Text(
            value,
            fontSize = 12.sp,
            color = TextPrimary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
