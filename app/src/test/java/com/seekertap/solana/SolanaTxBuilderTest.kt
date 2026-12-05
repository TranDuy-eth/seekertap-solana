package com.seekertap.solana

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SolanaTxBuilderTest {

    @Test
    fun base58_roundtripMatchesKnownSolanaSystemProgram() {
        val encoded = SolanaBase58.encode(ByteArray(32))
        assertEquals("11111111111111111111111111111111", encoded)
        assertArrayEquals(ByteArray(32), SolanaBase58.decode(encoded))
    }

    @Test
    fun buildUnsignedMemoTransaction_encodesValidHeaderAccountsAndSignatureSlot() {
        val payer = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"
        val blockhash = "11111111111111111111111111111111"
        val memo = "SeekerTap POS | 4.50 USD -> BONK | CoinGecko"

        val txBytes = SolanaTxBuilder.buildUnsignedMemoTransaction(
            payerPubkeyBase58 = payer,
            memoText = memo,
            recentBlockhashBase58 = blockhash,
        )

        // 1 byte sig count (0x01) + 64 zero sig bytes + 3 header bytes + 1 account count + 64 key bytes
        // + 32 blockhash + instruction bytes
        assertTrue(txBytes.size > 165)
        assertEquals(1, txBytes[0].toInt())
        // Signature slot starts zeroed before MWA wallet signs
        for (i in 1..64) {
            assertEquals(0, txBytes[i].toInt())
        }
        // Header: 1 req sig, 0 readonly signed, 1 readonly unsigned (Memo program)
        assertEquals(1, txBytes[65].toInt())
        assertEquals(0, txBytes[66].toInt())
        assertEquals(1, txBytes[67].toInt())
    }

    @Test
    fun parseQrInput_extractsSolanaPayAndRawMintTargets() {
        val payUri =
            "solana:Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU?amount=4.50&spl-token=DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263&label=SeekerTap"
        val parsedUri = SolanaTxBuilder.parseQrInput(payUri)
        assertEquals("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", parsedUri.mint)
        assertEquals(4.50, parsedUri.amount ?: 0.0, 0.001)

        val rawScan = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"
        val parsedRaw = SolanaTxBuilder.parseQrInput(rawScan)
        assertEquals(rawScan, parsedRaw.mint)
    }
}
