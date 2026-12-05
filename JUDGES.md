# Judge Quick-Test Guide — SeekerTap

Test **SeekerTap** natively on Android in under 60 seconds — either on a **Solana Seeker** device (Seed Vault) or any Android device/emulator running **Solana Mobile Fake Wallet**.

---

## 1. Install the Signed Release APK

- **SeekerTap APK (`v1.0.0`):** [seekertap-v1.0.0.apk](https://github.com/TranDuy-eth/seekertap-solana/releases/download/v1.0.0/seekertap-v1.0.0.apk)
- **Fake Wallet (only needed if testing on a standard phone/emulator without Seed Vault):** [fakewallet-v1-debug.apk](https://github.com/solana-mobile/mobile-wallet-adapter/releases/download/v2.2.1/fakewallet-v1-debug.apk)

On emulator/ADB:
```bash
adb install -r -g fakewallet-v1-debug.apk
adb install -r -g seekertap-v1.0.0.apk
```

---

## 2. 60-Second Interactive Walkthrough

1. **Tap & Pay (Live CoinGecko FX + Mobile Wallet Adapter)**
   - App opens to the **Tap & Pay** terminal with live multi-fiat conversion (`USD`, `VND`, `EUR`, `SGD`, `BRL`) -> long-tail Solana SPL tokens (`BONK`, `JUP`, `SOL`, `USDC`, `PYTH`) and live CoinGecko DEX liquidity guardrails (`Pool $...` + `0% SEEKER SGT FEE`).
   - Tap **`Seeker Connect`** in the top bar -> approve in **Fake Wallet** / **Seed Vault** (`https://seekertap-solana.vercel.app/.well-known/assetlinks.json` is configured for `com.seekertap.solana` SHA-256 `3C:19:DE:...`).
   - Tap **`Pay & Sign with Seeker Connect`** -> signs a real Solana Pay + SPL Memo transaction via MWA (`solana:devnet`) and displays the green **`Verified Signed Payment Receipt`** card with signature and haptic feedback.

2. **Scan & X-Ray (QR Camera + Safety Score + 24h Sparkline)**
   - Switch to **`Scan & X-Ray`**, browse CoinGecko trending Solana pools or scan/paste any SPL mint / `solana:` URI.
   - View **Token Safety X-Ray** (`SAFE_TO_PAY` / `CAUTION` / `HIGH_RISK`), Solana on-chain **Mint Authority / Freeze Authority** checks, **GT Score**, **Top-10 holder concentration**, and **Canvas 24h OHLCV sparkline**.

3. **Alerts (`WorkManager` Push Notification Deep Link)**
   - Switch to **`Alerts`** -> tap **`Test Push Alert`** -> pull down the Android notification shade -> tap **`Open Tap & Pay`** (`seekertap://alert?mint=...`) to deep-link straight back into checkout.

4. **Seeker Hub & Android Home-Screen Widget**
   - Switch to **`Seeker Hub`** -> view live portfolio valuation, `SGT` / `SKR` tier detection, and tap **`Sync Android Home-Screen Widget`** (then add the **SeekerTap** widget on your Android launcher!).

---

## 3. Security & Attribution Verification

- **Live Proxy Health:** `https://seekertap-solana.vercel.app/api/health`
- **No CoinGecko keys in APK or repo:** `COINGECKO_API_KEY` lives strictly on Vercel; CI scans `dist/seekertap-v1.0.0.apk` on every build.
- **`Powered by CoinGecko API`** attribution is rendered in every screen, alert, and home-screen widget.
