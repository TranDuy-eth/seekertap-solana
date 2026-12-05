# SeekerTap — Solana Mobile Long-Tail POS, Token X-Ray & Live Alert Companion

[![Android CI + Emulator MWA E2E](https://github.com/TranDuy-eth/seekertap-solana/actions/workflows/android-build-and-demo.yml/badge.svg)](https://github.com/TranDuy-eth/seekertap-solana/actions/workflows/android-build-and-demo.yml)
![Platform](https://img.shields.io/badge/Android-Kotlin%20%2B%20Jetpack%20Compose-14F195?style=flat-square)
![Solana Mobile](https://img.shields.io/badge/Solana%20Mobile-Seeker%20Connect%200.2.0-9945FF?style=flat-square)
![CoinGecko API](https://img.shields.io/badge/Data-Powered%20by%20CoinGecko%20API-8DC63F?style=flat-square)

**SeekerTap** turns a **Solana Seeker** phone into a hardware-signed mobile **Solana Pay Point-of-Sale**, an instant **QR/NFC Long-Tail Token Safety X-Ray**, a background **WorkManager Push Alert** engine, and an **Android Home-Screen Widget** powered live by **CoinGecko Analyst/Pro & Onchain DEX APIs**.

| Resource | Link |
| :--- | :--- |
| **Installable Android APK (Signed Release)** | [seekertap-v1.0.0.apk](https://github.com/TranDuy-eth/seekertap-solana/releases/download/v1.0.0/seekertap-v1.0.0.apk) |
| **Demo Video (1:40 Narrated Emulator MWA Flow)** | [Watch on X (@FPTUmuonnam)](https://x.com/FPTUmuonnam/status/2129233157287452906) · [Download MP4](https://github.com/TranDuy-eth/seekertap-solana/releases/download/v1.0.0/seekertap-demo.mp4) |
| **60-Second Judge Testing Guide** | [JUDGES.md](JUDGES.md) |
| **Live CoinGecko Backend Proxy** | [https://seekertap-solana.vercel.app/api/health](https://seekertap-solana.vercel.app/api/health) |
| **Android Digital Asset Links** | [https://seekertap-solana.vercel.app/.well-known/assetlinks.json](https://seekertap-solana.vercel.app/.well-known/assetlinks.json) |
| **Solana dApp Store Manifest** | [dapp-store/config.yaml](dapp-store/config.yaml) |

---

## Native Android Screenshots (Captured on API 34 Emulator + Solana Mobile Fake Wallet)

| 1. Live CoinGecko POS Terminal | 2. MWA Wallet Authorization | 3. Verified Signed Receipt |
| :---: | :---: | :---: |
| ![POS Terminal](docs/screenshots/01-pos-live-quote.png) | ![MWA Authorize](docs/screenshots/02-mwa-authorize.png) | ![Signed Receipt](docs/screenshots/04-pos-signed-receipt.png) |

| 4. Long-Tail Token Safety X-Ray | 5. Push Alert Deep Link | 6. Seeker Hub & Home Widget |
| :---: | :---: | :---: |
| ![Token X-Ray](docs/screenshots/05-token-xray-safety.png) | ![Push Notification](docs/screenshots/06-push-alert-notification.png) | ![Seeker Hub](docs/screenshots/07-seeker-hub-wallet.png) |

---

## Why Mobile-First (Impossible in a Desktop Browser Tab)

1. **Zero-Friction Pocket POS + Seed Vault / MWA:** Merchants enter a fiat bill (`USD`, `VND`, `EUR`, `SGD`, `BRL`), SeekerTap prices any SPL token (`BONK`, `JUP`, `PYTH`, `SOL`, `USDC`, or scanned long-tail mints) via CoinGecko Onchain DEX API + multi-currency FX, generates a Solana Pay QR / NFC NDEF payload, and settles cleanly via **Seeker Connect (Mobile Wallet Adapter)** with haptic confirmation.
2. **Instant Camera QR / NFC Token Safety X-Ray:** Before accepting or swapping an unfamiliar long-tail SPL token on the go, scan its QR code or tap a trending pool to inspect CoinGecko's top-pool liquidity, GT Score, top-10 holder concentration, 24h OHLCV sparkline, and on-chain Solana Mint/Freeze authority flags.
3. **Background Push Alerts -> 1-Tap Checkout:** A periodic `WorkManager` worker monitors token price & liquidity guardrails in the background and dispatches native Android notifications (`seekertap://alert?mint=...`) that deep-link directly into **Tap & Pay**.
4. **Always-On Home-Screen Glance (`AppWidgetProvider`):** Live CoinGecko prices and POS rates sync automatically to the Android launcher widget (`SeekerTapWidgetProvider`).

---

## How CoinGecko API is Used

All CoinGecko requests flow strictly through our **Next.js Vercel Proxy** (`https://seekertap-solana.vercel.app`) — **zero API keys are compiled into the Android APK or committed to Git** (enforced by CI artifact scanning).

| App Feature | Proxy Route | CoinGecko Analyst/Pro & Onchain Endpoints |
| :--- | :--- | :--- |
| Multi-fiat POS Quote (`USD/VND/EUR/SGD/BRL`) | `/api/pos/quote` | `/simple/price` + `/onchain/networks/solana/tokens/{address}?include=top_pools` |
| Long-Tail Discovery Pulse | `/api/market/pulse` | `/simple/price` + `/onchain/networks/solana/trending_pools` |
| Token Safety X-Ray & 24h Sparkline | `/api/token/inspect` | `/onchain/networks/solana/tokens/{address}?include=top_pools`, `/tokens/{address}/info`, `/pools/{pool}/ohlcv/hour` |
| Seeker Hub Wallet Valuation | `/api/wallet/overview` | `/simple/price` + Solana Mainnet/Devnet RPC balances & SPL accounts |

Clickable **`Powered by CoinGecko API`** attribution links (`https://www.coingecko.com`) appear across every tab, token card, and home-screen widget.

---

## How Solana Mobile is Used

- **Official Template Foundation:** Bootstrapped directly from `npx solana-mobile@latest create` (`gh:solana-mobile/templates/mobile/kotlin-compose-minimal`) — 100% native Kotlin + Jetpack Compose (`minSdk 26`, `targetSdk 37`).
- **Seeker Connect (`com.solanamobile:seeker-connect:0.2.0`):**
  - `MwaSeekerLink` + `SharedPreferencesAuthorizationCache` + `SeekerConnectButton` + `SeekerConnectDialogs` on `solana:devnet`.
  - Real `connect()`, `signTransactions()` (builds Legacy SPL Memo checkout attestations with live Devnet `getLatestBlockhash` and broadcasts signed wire transactions), and `signMessages()` (off-chain POS receipts).
- **Digital Asset Links Verification:** `/.well-known/assetlinks.json` binds package `com.seekertap.solana` (`SHA-256: 3C:19:DE:E0:4B:8C:8F:F3:89:5A:E8:B2:81:0B:36:6D:AE:76:14:26:4F:3F:05:E6:6B:A2:96:70:0A:F4:61:11`) to `https://seekertap-solana.vercel.app`.
- **Hardware & OS Integrations:** NDEF NFC intent filter (`solana:`), ZXing QR scanner/encoder, haptic feedback (`LongPress`), Android `AppWidgetProvider`, and Seeker Genesis Token (`SGT`) / `SKR` holder status detection.

---

## Project Structure

```text
seekertap-solana/
├── app/src/main/java/com/seekertap/solana/
│   ├── MainActivity.kt             # AMOLED Jetpack Compose 4-tab UI, Canvas sparkline, Seeker Connect UI
│   ├── MainViewModel.kt            # SeekerConnect MWA connect/signTransactions/signMessages + deep links
│   ├── SolanaTxBuilder.kt          # Solana Base58, compact-u16, Legacy SPL Memo tx builder, Solana Pay parser
│   ├── SeekerTapRepository.kt      # Backend proxy client + Solana Devnet JSON-RPC
│   ├── AlertNotifications.kt       # WorkManager background liquidity/price watcher + notification deep links
│   ├── SeekerTapWidgetProvider.kt  # Android Home-Screen AppWidgetProvider
│   └── QrUtils.kt                  # ZXing QR code bitmap generation & decoding
├── app/src/test/                   # JUnit unit tests (SolanaTxBuilderTest)
├── backend/                        # Next.js 15 CoinGecko Analyst/Pro API proxy + Digital Asset Links
├── dapp-store/config.yaml          # Solana Mobile dApp Store publishing metadata
├── scripts/drive_emulator_demo.py  # UIAutomator + Fake Wallet end-to-end emulator verification script
└── .github/workflows/android-build-and-demo.yml
```

---

## Setup & Reproduction

### 1. Environment Variables (`.env.example`)
See [`.env.example`](.env.example) and [`backend/.env.example`](backend/.env.example). Set `COINGECKO_API_KEY` only on the backend host (never in `local.properties` or Android source):
```env
COINGECKO_API_KEY=your_server_only_coingecko_api_key
COINGECKO_API_TIER=pro
```

### 2. Run Backend Proxy Locally (Optional)
```bash
cd backend
cp .env.example .env.local   # add your COINGECKO_API_KEY locally
npm install
npm run dev
```

### 3. Build & Test Native Android APK
```bash
# Default build points to https://seekertap-solana.vercel.app (or override SEEKERTAP_BACKEND_URL env)
./gradlew testDebugUnitTest assembleRelease
```

---

Data **Powered by CoinGecko API** · Built natively for **Solana Seeker & Mobile Wallet Adapter**.
