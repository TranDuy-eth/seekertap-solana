package com.seekertap.solana

import java.io.ByteArrayOutputStream

object SolanaBase58 {
    private const val ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
    private val INDEXES = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { index, ch -> this[ch.code] = index }
    }

    fun encode(input: ByteArray): String {
        if (input.isEmpty()) return ""
        var zeros = 0
        while (zeros < input.size && input[zeros].toInt() == 0) zeros++

        val copy = input.copyOf()
        val encoded = CharArray(copy.size * 2)
        var outputStart = encoded.size
        var inputStart = zeros
        while (inputStart < copy.size) {
            var remainder = 0
            for (i in inputStart until copy.size) {
                val temp = remainder * 256 + (copy[i].toInt() and 0xFF)
                copy[i] = (temp / 58).toByte()
                remainder = temp % 58
            }
            if (copy[inputStart].toInt() == 0) inputStart++
            encoded[--outputStart] = ALPHABET[remainder]
        }
        while (outputStart < encoded.size && encoded[outputStart] == ALPHABET[0]) {
            outputStart++
        }
        repeat(zeros) {
            encoded[--outputStart] = ALPHABET[0]
        }
        return String(encoded, outputStart, encoded.size - outputStart)
    }

    fun decode(input: String): ByteArray {
        if (input.isEmpty()) return ByteArray(0)
        val input58 = ByteArray(input.length)
        for (i in input.indices) {
            val c = input[i].code
            val digit = if (c < 128) INDEXES[c] else -1
            require(digit >= 0) { "Invalid Base58 character '${input[i]}' at index $i" }
            input58[i] = digit.toByte()
        }

        var zeros = 0
        while (zeros < input58.size && input58[zeros].toInt() == 0) zeros++

        val decoded = ByteArray(input.length)
        var outputStart = decoded.size
        var inputStart = zeros
        while (inputStart < input58.size) {
            var remainder = 0
            for (i in inputStart until input58.size) {
                val temp = remainder * 58 + (input58[i].toInt() and 0xFF)
                input58[i] = (temp / 256).toByte()
                remainder = temp % 256
            }
            if (input58[inputStart].toInt() == 0) inputStart++
            decoded[--outputStart] = remainder.toByte()
        }
        while (outputStart < decoded.size && decoded[outputStart].toInt() == 0) {
            outputStart++
        }
        return ByteArray(zeros + (decoded.size - outputStart)).apply {
            System.arraycopy(decoded, outputStart, this, zeros, decoded.size - outputStart)
        }
    }
}

data class ParsedQrTarget(
    val mint: String? = null,
    val recipient: String? = null,
    val amount: Double? = null,
    val label: String? = null,
    val memo: String? = null,
)

object SolanaTxBuilder {
    const val MEMO_PROGRAM_ID = "MemoSq4gqABAXKb96qnH8TysNcWxMyWCqXgDLGmfcHr"
    const val SOL_MINT = "So11111111111111111111111111111111111111112"

    /**
     * Encodes a compact-u16 integer used in Solana transaction headers & instructions.
     */
    fun encodeCompactU16(value: Int): ByteArray {
        val out = ByteArrayOutputStream()
        var remaining = value
        while (true) {
            var elem = remaining and 0x7F
            remaining = remaining ushr 7
            if (remaining == 0) {
                out.write(elem)
                break
            } else {
                elem = elem or 0x80
                out.write(elem)
            }
        }
        return out.toByteArray()
    }

    /**
     * Builds an unsigned Legacy Solana transaction containing a SPL Memo attestation.
     * Passing 1 writable signer ([payerPubkeyBase58]) and 1 readonly Memo program ID ensures
     * mobile wallets (Seed Vault & Solana Mobile Fake Wallet) can sign smoothly even with 0 SOL.
     */
    fun buildUnsignedMemoTransaction(
        payerPubkeyBase58: String,
        memoText: String,
        recentBlockhashBase58: String,
    ): ByteArray {
        val payerBytes = SolanaBase58.decode(payerPubkeyBase58)
        require(payerBytes.size == 32) { "Expected 32-byte payer public key" }

        val memoProgramBytes = SolanaBase58.decode(MEMO_PROGRAM_ID)
        val blockhashBytes = SolanaBase58.decode(recentBlockhashBase58)
        require(blockhashBytes.size == 32) { "Expected 32-byte Solana recent blockhash" }

        val memoData = memoText.encodeToByteArray()

        val msg = ByteArrayOutputStream()
        // Message header: 1 required signature, 0 readonly signed, 1 readonly unsigned (Memo program)
        msg.write(1)
        msg.write(0)
        msg.write(1)

        // Account keys count (2) + keys
        msg.write(encodeCompactU16(2))
        msg.write(payerBytes)
        msg.write(memoProgramBytes)

        // Recent blockhash
        msg.write(blockhashBytes)

        // 1 instruction
        msg.write(encodeCompactU16(1))
        // Program ID index (MemoProgram = index 1)
        msg.write(1)
        // Instruction account indices (1 account = index 0 payer)
        msg.write(encodeCompactU16(1))
        msg.write(0)
        // Memo instruction data
        msg.write(encodeCompactU16(memoData.size))
        msg.write(memoData)

        val messageBytes = msg.toByteArray()

        // Wire transaction prefix: compact-u16(1 signature) + 64 zero signature bytes + message
        val tx = ByteArrayOutputStream()
        tx.write(encodeCompactU16(1))
        tx.write(ByteArray(64))
        tx.write(messageBytes)
        return tx.toByteArray()
    }

    fun extractFirstSignatureBase58(signedWireTx: ByteArray): String {
        require(signedWireTx.size >= 65) { "Signed wire transaction shorter than 65 bytes" }
        val sig = signedWireTx.copyOfRange(1, 65)
        return SolanaBase58.encode(sig)
    }

    fun buildSolanaPayUri(
        recipient: String,
        amountTokens: Double,
        payMint: String,
        memo: String,
    ): String {
        val formatted = if (amountTokens >= 100) {
            String.format(java.util.Locale.US, "%.2f", amountTokens)
        } else {
            String.format(java.util.Locale.US, "%.5f", amountTokens)
        }
        val encodedMemo = java.net.URLEncoder.encode(memo, "UTF-8")
        val mintQuery = if (payMint != SOL_MINT) "&spl-token=$payMint" else ""
        return "solana:$recipient?amount=$formatted$mintQuery&label=SeekerTap&memo=$encodedMemo"
    }

    fun parseQrInput(raw: String): ParsedQrTarget {
        val trimmed = raw.trim()
        if (trimmed.startsWith("solana:", ignoreCase = true)) {
            val withoutScheme = trimmed.substringAfter(":")
            val parts = withoutScheme.split("?", limit = 2)
            val recipient = parts.getOrNull(0)?.takeIf { it.length in 32..48 }
            val query = parts.getOrNull(1).orEmpty()
            val params = query.split("&").mapNotNull { pair ->
                val eq = pair.indexOf('=')
                if (eq > 0) pair.substring(0, eq) to java.net.URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                else null
            }.toMap()
            return ParsedQrTarget(
                mint = params["spl-token"] ?: SOL_MINT,
                recipient = recipient,
                amount = params["amount"]?.toDoubleOrNull(),
                label = params["label"],
                memo = params["memo"],
            )
        }
        // Raw SPL mint address pasted or scanned from QR
        val match = Regex("[1-9A-HJ-NP-Za-km-z]{32,44}").find(trimmed)
        return ParsedQrTarget(mint = match?.value)
    }
}
