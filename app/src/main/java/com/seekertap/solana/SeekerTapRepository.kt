package com.seekertap.solana

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class PosQuoteModel(
    val fiatCurrency: String,
    val fiatAmount: Double,
    val fiatPerUsd: Double,
    val usdEquivalent: Double,
    val payMint: String,
    val symbol: String,
    val name: String,
    val tokenPriceUsd: Double,
    val tokenAmount: Double,
    val topPoolName: String,
    val topPoolLiquidityUsd: Double,
    val liquidityWarning: Boolean,
    val seekerSgtFeePct: Int,
    val source: String,
)

data class CoreTokenPulse(
    val symbol: String,
    val name: String,
    val mint: String,
    val priceUsd: Double,
    val change24hPct: Double,
)

data class TrendingPoolPulse(
    val poolAddress: String,
    val name: String,
    val baseMint: String,
    val baseSymbol: String,
    val priceUsd: Double,
    val change24hPct: Double,
    val reserveUsd: Double,
    val dex: String,
)

data class TokenInspectModel(
    val address: String,
    val symbol: String,
    val name: String,
    val priceUsd: Double,
    val change24hPct: Double,
    val volume24hUsd: Double,
    val liquidityUsd: Double,
    val fdvUsd: Double,
    val topPoolName: String,
    val buys24h: Int,
    val sells24h: Int,
    val holdersCount: Int,
    val top10HolderPct: Double,
    val gtScore: Double?,
    val safetyScore: Int,
    val verdict: String,
    val isImmutableMint: Boolean?,
    val isFreezeDisabled: Boolean?,
    val sparkline: List<Double>,
    val source: String,
)

data class WalletHoldingModel(
    val mint: String,
    val symbol: String,
    val name: String,
    val uiAmount: Double,
    val priceUsd: Double,
    val valueUsd: Double,
)

data class WalletOverviewModel(
    val address: String,
    val devnetSol: Double,
    val mainnetSol: Double,
    val solPriceUsd: Double,
    val totalPortfolioUsd: Double,
    val hasSeekerGenesisToken: Boolean,
    val hasSkr: Boolean,
    val tierLabel: String,
    val holdings: List<WalletHoldingModel>,
    val source: String,
)

object SeekerTapRepository {
    private val backendBase: String
        get() = BuildConfig.SEEKERTAP_BACKEND_URL.trimEnd('/')

    private const val SOLANA_DEVNET_RPC = "https://api.devnet.solana.com"
    private const val FALLBACK_BLOCKHASH = "11111111111111111111111111111111"

    private fun httpGetJson(urlStr: String): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9000
            readTimeout = 9000
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val body = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun httpPostJson(urlStr: String, payload: JSONObject): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 9000
            readTimeout = 9000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val body = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fetchPosQuote(
        fiat: String,
        amount: Double,
        payMint: String,
    ): Result<PosQuoteModel> = withContext(Dispatchers.IO) {
        runCatching {
            val url =
                "$backendBase/api/pos/quote?fiat=${URLEncoder.encode(fiat, "UTF-8")}&amount=$amount&payMint=${URLEncoder.encode(payMint, "UTF-8")}"
            val json = httpGetJson(url)
            require(json.optBoolean("ok", false)) {
                json.optString("error", "Quote unavailable")
            }
            val q = json.getJSONObject("quote")
            PosQuoteModel(
                fiatCurrency = q.optString("fiatCurrency", fiat),
                fiatAmount = q.optDouble("fiatAmount", amount),
                fiatPerUsd = q.optDouble("fiatPerUsd", 1.0),
                usdEquivalent = q.optDouble("usdEquivalent", amount),
                payMint = q.optString("payMint", payMint),
                symbol = q.optString("symbol", "SPL"),
                name = q.optString("name", "Solana Token"),
                tokenPriceUsd = q.optDouble("tokenPriceUsd", 0.0),
                tokenAmount = q.optDouble("tokenAmount", 0.0),
                topPoolName = q.optString("topPoolName", "Solana Pool"),
                topPoolLiquidityUsd = q.optDouble("topPoolLiquidityUsd", 0.0),
                liquidityWarning = q.optBoolean("liquidityWarning", false),
                seekerSgtFeePct = q.optInt("seekerSgtFeePct", 0),
                source = json.optString("source", "CoinGecko API"),
            )
        }
    }

    suspend fun fetchMarketPulse(): Result<Pair<List<CoreTokenPulse>, List<TrendingPoolPulse>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json = httpGetJson("$backendBase/api/market/pulse?vs=usd,vnd,eur,sgd")
                require(json.optBoolean("ok", false)) {
                    json.optString("error", "Market pulse unavailable")
                }
                val coreArr = json.optJSONArray("coreTokens") ?: JSONArray()
                val core = (0 until coreArr.length()).map { i ->
                    val o = coreArr.getJSONObject(i)
                    CoreTokenPulse(
                        symbol = o.optString("symbol"),
                        name = o.optString("name"),
                        mint = o.optString("mint"),
                        priceUsd = o.optDouble("priceUsd", 0.0),
                        change24hPct = o.optDouble("change24hPct", 0.0),
                    )
                }
                val poolsArr = json.optJSONArray("trendingPools") ?: JSONArray()
                val pools = (0 until poolsArr.length()).map { i ->
                    val o = poolsArr.getJSONObject(i)
                    TrendingPoolPulse(
                        poolAddress = o.optString("poolAddress"),
                        name = o.optString("name"),
                        baseMint = o.optString("baseMint"),
                        baseSymbol = o.optString("baseSymbol"),
                        priceUsd = o.optDouble("priceUsd", 0.0),
                        change24hPct = o.optDouble("change24hPct", 0.0),
                        reserveUsd = o.optDouble("reserveUsd", 0.0),
                        dex = o.optString("dex"),
                    )
                }
                core to pools
            }
        }

    suspend fun inspectToken(address: String): Result<TokenInspectModel> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "$backendBase/api/token/inspect?address=${URLEncoder.encode(address, "UTF-8")}"
                val json = httpGetJson(url)
                require(json.optBoolean("ok", false)) {
                    json.optString("error", "Token inspection failed")
                }
                val t = json.getJSONObject("token")
                val auth = t.optJSONObject("authorityAudit")
                val sparkArr = t.optJSONArray("sparkline") ?: JSONArray()
                val spark = (0 until sparkArr.length()).mapNotNull { idx ->
                    sparkArr.optDouble(idx).takeIf { !it.isNaN() && it > 0 }
                }
                TokenInspectModel(
                    address = t.optString("address", address),
                    symbol = t.optString("symbol", "SPL"),
                    name = t.optString("name", "Solana Token"),
                    priceUsd = t.optDouble("priceUsd", 0.0),
                    change24hPct = t.optDouble("change24hPct", 0.0),
                    volume24hUsd = t.optDouble("volume24hUsd", 0.0),
                    liquidityUsd = t.optDouble("liquidityUsd", 0.0),
                    fdvUsd = t.optDouble("fdvUsd", 0.0),
                    topPoolName = t.optString("topPoolName", "Solana DEX Pool"),
                    buys24h = t.optInt("buys24h", 0),
                    sells24h = t.optInt("sells24h", 0),
                    holdersCount = t.optInt("holdersCount", 0),
                    top10HolderPct = t.optDouble("top10HolderPct", 0.0),
                    gtScore = if (t.isNull("gtScore")) null else t.optDouble("gtScore"),
                    safetyScore = t.optInt("safetyScore", 50),
                    verdict = t.optString("verdict", "CAUTION"),
                    isImmutableMint = auth?.optBoolean("isImmutableMint"),
                    isFreezeDisabled = auth?.optBoolean("isFreezeDisabled"),
                    sparkline = spark,
                    source = json.optString("source", "CoinGecko API"),
                )
            }
        }

    suspend fun fetchWalletOverview(address: String): Result<WalletOverviewModel> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "$backendBase/api/wallet/overview?address=${URLEncoder.encode(address, "UTF-8")}"
                val json = httpGetJson(url)
                require(json.optBoolean("ok", false)) {
                    json.optString("error", "Wallet fetch failed")
                }
                val w = json.getJSONObject("wallet")
                val perks = w.optJSONObject("seekerPerks")
                val hArr = w.optJSONArray("holdings") ?: JSONArray()
                val holdings = (0 until hArr.length()).map { i ->
                    val o = hArr.getJSONObject(i)
                    WalletHoldingModel(
                        mint = o.optString("mint"),
                        symbol = o.optString("symbol"),
                        name = o.optString("name"),
                        uiAmount = o.optDouble("uiAmount", 0.0),
                        priceUsd = o.optDouble("priceUsd", 0.0),
                        valueUsd = o.optDouble("valueUsd", 0.0),
                    )
                }
                WalletOverviewModel(
                    address = w.optString("address", address),
                    devnetSol = w.optDouble("devnetSol", 0.0),
                    mainnetSol = w.optDouble("mainnetSol", 0.0),
                    solPriceUsd = w.optDouble("solPriceUsd", 0.0),
                    totalPortfolioUsd = w.optDouble("totalPortfolioUsd", 0.0),
                    hasSeekerGenesisToken = perks?.optBoolean("hasSeekerGenesisToken", false) ?: false,
                    hasSkr = perks?.optBoolean("hasSkr", false) ?: false,
                    tierLabel = perks?.optString("tierLabel", "Seeker Preview Mode · 0% Fee")
                        ?: "Seeker Preview Mode",
                    holdings = holdings,
                    source = json.optString("source", "CoinGecko API"),
                )
            }
        }

    suspend fun fetchDevnetRecentBlockhash(): String = withContext(Dispatchers.IO) {
        try {
            val req = JSONObject()
                .put("jsonrpc", "2.0")
                .put("id", 1)
                .put("method", "getLatestBlockhash")
                .put("params", JSONArray().put(JSONObject().put("commitment", "confirmed")))
            val res = httpPostJson(SOLANA_DEVNET_RPC, req)
            res.optJSONObject("result")
                ?.optJSONObject("value")
                ?.optString("blockhash")
                ?.takeIf { it.length in 32..48 }
                ?: FALLBACK_BLOCKHASH
        } catch (_: Exception) {
            FALLBACK_BLOCKHASH
        }
    }

    suspend fun broadcastSignedDevnetTx(signedWireTx: ByteArray): String? =
        withContext(Dispatchers.IO) {
            try {
                val base64Tx = android.util.Base64.encodeToString(
                    signedWireTx,
                    android.util.Base64.NO_WRAP,
                )
                val req = JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", 1)
                    .put("method", "sendTransaction")
                    .put(
                        "params",
                        JSONArray()
                            .put(base64Tx)
                            .put(JSONObject().put("encoding", "base64").put("skipPreflight", true)),
                    )
                val res = httpPostJson(SOLANA_DEVNET_RPC, req)
                res.optString("result").takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
        }
}
