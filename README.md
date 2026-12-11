<div align="center">

<img src="docs/assets/haul-emblem.jpg" alt="Haul Enterprise Vault Emblem" width="112" height="112" style="border-radius: 24px;" />

# HAUL

**The institutional Seeker Vault Inbox for everything that lands in your Solana wallet.**  
*Price every inbound token with CoinGecko telemetry, separate paper mark from real exit liquidity, and **Keep**, **Sell**, or **Burn + Reclaim** locked SOL rent through a simulated, locally wallet-signed Seeker MWA flow.*

<p>
  <a href="https://github.com/sieralabs/haul/releases/download/v0.1.0/haul-v0.4-burnfix.apk"><strong>Download Signed APK</strong></a> &nbsp;·&nbsp;
  <a href="https://haul.sieralabs.com/health"><strong>Live Backend Health</strong></a> &nbsp;·&nbsp;
  <a href="docs/index.html"><strong>Enterprise Landing Page</strong></a> &nbsp;·&nbsp;
  <a href="https://explorer.solana.com/tx/eET5EUwqMMTZLUzbMYofX3CTaKaGLK6A4MrVY6sGrQsDZCRhpfCGG7pCbPSVA9XnuTpn74LdTs7RqEGWmcCEpdh?cluster=devnet"><strong>Verified On-Chain Proof</strong></a>
</p>

[![CI](https://github.com/sieralabs/haul/actions/workflows/ci.yml/badge.svg)](https://github.com/sieralabs/haul/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/sieralabs/haul?include_prereleases&color=14F195)](https://github.com/sieralabs/haul/releases)
[![Solana Seeker](https://img.shields.io/badge/Solana%20Mobile-Seeker%20MWA-14F195?style=flat&logo=solana&logoColor=090C12)](https://solanamobile.com)
[![CoinGecko Pro API](https://img.shields.io/badge/Market%20Data-CoinGecko%20Pro%20API-8DC63F?style=flat)](https://www.coingecko.com/en/api)
[![Kotlin Compose](https://img.shields.io/badge/Android-Kotlin%20%2B%20Compose-7F52FF?style=flat&logo=kotlin&logoColor=white)](app/build.gradle.kts)
[![License: MIT](https://img.shields.io/badge/License-MIT-F5B942.svg)](LICENSE)

[Why Haul](#why-haul) · [Live Surfaces](#live-surfaces) · [Screenshots](#screenshots) · [How CoinGecko API is used](#how-coingecko-api-is-used) · [How Solana Mobile is used](#how-solana-mobile-is-used) · [Business Model](#business-model--ecosystem-growth) · [Architecture](#architecture) · [Setup from Zero](#setup-from-zero)

</div>

---

> *"An inbound Solana token landed in your Seeker wallet. Haul shows its CoinGecko Market Mark ($14.82), Pool Reserve Depth ($412.6K), and exact Jupiter Swap Quote (0.0981 SOL) as three separate metrics—locks out Sell with zero auto-burn fallback when no route exists, simulates exact rent & fees before opening Seed Vault, and reconciles confirmed SOL reclaimed into a 1080×1350 shareable receipt."*

Built by **SIERA Labs** for the **Superteam × CoinGecko Long Tail Hackathon (Seeker Mobile Apps Track)**, Haul pairs a native Kotlin + Jetpack Compose Android client with a zero-key TypeScript proxy, Mobile Wallet Adapter / Seeker Connect signing, cryptographic SIWS + Token-2022 Seeker Genesis Token (SGT) verification, SPL & Token-2022 checked burn-and-close rent reclamation, Jupiter exact-size swap quoting, Room offline ledgers, and WorkManager arrival notifications.

> **Attribution:** `Data by CoinGecko API` appears across every screen, evidence drawer, notification preview, SKR dated yield view, and USD receipt surface.

---

## Verification & Safety Benchmarks

| Benchmark & Security Metric | Live Verified Value | Scope & Source |
| :--- | :--- | :--- |
| **Private Keys on Backend** | `0` (strictly non-custodial) | All signing executes locally in Seeker Seed Vault / MWA (`SeekerConnect`) |
| **Known API-Key Patterns in APK** | `0` (CI-enforced pattern scan) | Automated scan via `scripts/verify-apk-no-secrets.sh` + `gitleaks` history audit; server-side architecture keeps credentials out of the app bundle |
| **Valuation Separation** | `3` distinct fields & UI metrics | Market Mark, Pool Reserve Depth, and Jupiter Exact-Size Quote are never conflated |
| **Cleanup Batch Bound** | `≤ 12` accounts/tx, pre-simulated | Server verifies program (`SPL` / `Token-2022`), close authority & simulation before signing |
| **Protected Asset Guardrails** | `wSOL`, `SKR`, `SGT`, NFTs, Frozen, Pinned | Hard-blocked from bulk burn in both Android domain rules (`HaulSafetyRules`) and server builder |
| **Verified On-Chain Proof** | `+749,475 lamports` net (`5,000` fee) | Confirmed Devnet cleanup [`eET5EU…CEpdh`](https://explorer.solana.com/tx/eET5EUwqMMTZLUzbMYofX3CTaKaGLK6A4MrVY6sGrQsDZCRhpfCGG7pCbPSVA9XnuTpn74LdTs7RqEGWmcCEpdh?cluster=devnet) reconciled from post-tx balance |
| **Local Offline & History DB** | Room v2 (`MIGRATION_1_2`) | Offline inventory cache + permanent All-Time Reclaimed SOL receipt ledger |
| **Automated Test Suites** | Android Unit + Robolectric + Backend Vitest | Covers safety exclusions, no-route gating, filter/sort, rent math & 1080×1350 PNG rendering |

---

## Live Surfaces

| Surface | URL / Artifact | Purpose |
| :--- | :--- | :--- |
| **Signed Android APK** | [`haul-v0.4-burnfix.apk`](https://github.com/sieralabs/haul/releases/download/v0.1.0/haul-v0.4-burnfix.apk) | Direct install for Solana Seeker & Android 8.0+ (API 26+) |
| **Production Backend Proxy** | [`haul.sieralabs.com/health`](https://haul.sieralabs.com/health) | Live Fastify proxy holding CoinGecko Pro & Helius keys server-side |
| **Enterprise Landing Page** | [`docs/index.html`](docs/index.html) | GitHub Pages-ready download hub with interactive Seeker preview & SPL rent calculator |
| **GitHub Releases** | [`sieralabs/haul/releases`](https://github.com/sieralabs/haul/releases) | Versioned APK binaries, checksums, and release notes |
| **Confirmed Explorer Proof** | [`Solana Explorer (Devnet)`](https://explorer.solana.com/tx/eET5EUwqMMTZLUzbMYofX3CTaKaGLK6A4MrVY6sGrQsDZCRhpfCGG7pCbPSVA9XnuTpn74LdTs7RqEGWmcCEpdh?cluster=devnet) | Real MWA-signed, server-submitted, post-tx reconciled rent-reclaim transaction |

---

## Why Haul

- **The Solana Seeker Wallet Noise Problem:** Active Solana wallets accumulate dozens of unsolicited airdrops, honeypot tokens, and zero-balance SPL / Token-2022 accounts—each locking `~0.00203928 SOL` in rent exemption while burying legitimate Seeker Genesis drops under spam.
- **Strict 3-Number Honesty (Zero Fake Paper Value):** Generic wallets display inflated spot valuations (`balance × price`) that trick users into believing illiquid scam tokens are worth dollars—or push blind bulk-burning without checking exit liquidity. Haul always separates **Market Mark**, **Pool Reserve Depth**, and **Jupiter Exact-Size Swap Quote**. When no Jupiter route exists, Sell is disabled and Haul **never** auto-selects Burn.
- **Zero Blind Signing & Judge-Proof Inspection:** Every cleanup batch is simulated before opening Seeker Seed Vault, displaying exact SPL vs. Token-2022 program badges, quoted network fees, expected net SOL returned, and untouched retained holdings. First-time reviewers can also paste any address into **Read-Only Watch Mode** or trigger a live **Preview Arrival Notification** with direct `Keep / Sell / Burn + Reclaim` deep links.

---

## Screenshots

| Seeker Vault Inbox & Instant Filters | Expanded 3-Number & Risk Evidence |
| :---: | :---: |
| <img src="docs/screenshots/inbox.png" alt="Haul Seeker Vault Inbox" width="265" /><br />**1. Seeker Vault Inbox** — Live reclaimable SOL rent (`0.028647 SOL`), Watch-Mode / Mainnet vault card, instant filter & sort pills (`All`, `Empty Rent`, `Sellable`, `Rent ↓`), and token cards with strict 3-number separation. | <img src="docs/screenshots/evidence.png" alt="Haul Onchain Risk and Liquidity Evidence" width="265" /><br />**2. 3-Number Separation & Risk Evidence** — Market Mark (`$5.99`), Pool Reserve (`$290.00M`), and Jupiter Exact Quote (`$6.00`) separated cleanly alongside GT Score (`79/100`), SPL/Mint/Freeze pills, exact rent, `Data by CoinGecko API`, and `Keep / Sell / Burn + Reclaim`. |
| **Verified Seeker Genesis Hardware Lane** | **Watch Mode & Live Arrival Alerts** |
| <img src="docs/screenshots/genesis.png" alt="Haul Verified Seeker Genesis Lane" width="265" /><br />**3. Verified Seeker Genesis Lane** — Cryptographic Token-2022 SGT group & member verification (`Seeker Genesis #20`, `SGT VERIFIED`, `Burn Protected`) isolated from wallet spam with custom hardware medallion art. | <img src="docs/screenshots/watch.png" alt="Haul Watch Any Address and Arrival Notifications" width="265" /><br />**4. Watch Any Address & Arrival Alerts** — Zero-friction Read-Only Inspector (`Signing Disabled`), 1-tap Mainnet Demo Wallet for instant judging, and live Android `Preview Arrival Notification` trigger with deep-link actions. |

---

## How CoinGecko API is used

The **Fastify backend proxy**—never the Android APK—calls CoinGecko Pro using `x-cg-pro-api-key` from server-side environment variables, paired with TTL caching and a strict daily call budget:

| Pipeline Stage | CoinGecko Pro Endpoint | Purpose & Module |
| :--- | :--- | :--- |
| **1. Wallet Balance Context** | `GET /onchain/wallets/{address}/balances` | Wallet-level priced balance enrichment (`backend/src/clients/coingecko.ts`) |
| **2. Batched Token Pricing** | `GET /onchain/simple/networks/solana/token_price/{addresses}` | Up to 100 Solana mints per batched request for Market Mark valuation |
| **3. Batched Risk & Metadata** | `GET /onchain/networks/solana/tokens/multi/{addresses}` | Up to 50 mints/call for token metadata, logos, and pool references |
| **4. Liquidity & Risk Evidence** | Token info, pool reserve, and top-holder endpoints | Powers GT Score meter, Mint/Freeze authority pills, honeypot flag, pool reserve depth, and top-holder concentration |
| **5. Spot SOL & SKR Conversion** | `GET /simple/price` | Live SOL and SKR spot USD references (clearly labeled `Mainnet Reference` on Devnet) |
| **6. Dated Historical SKR Attribution** | Historical dated price endpoints | Values per-epoch SKR yield rows at historical epoch dates—never multiplying past rewards by today's price (`backend/src/services/skrAttribution.ts`) |

---

## How Solana Mobile is used

Haul is built natively from the official Solana Mobile `kotlin-compose-minimal` architecture and integrates four production Solana Mobile / on-chain layers:

- **Mobile Wallet Adapter via Seeker Connect (`MainViewModel.kt`, `HaulNavHost.kt`):**
  - Local connect, authorize, Sign-In With Solana (SIWS), and transaction signing against **Seed Vault Wallet (Seeker)**, Phantom, Solflare, or Backpack.
  - Wallet-scoped SIWS sessions (`POST /v1/siws/nonce` → `POST /v1/siws/verify`) protect mutations such as pinning holdings, webhook subscriptions, transaction preparation, and receipt recording.
- **SPL Token & Token-2022 Checked Burn + Close (`backend/src/services/actions.ts`, `solana.ts`):**
  - Parses raw SPL and Token-2022 accounts using actual on-chain lamports.
  - Verifies close authority and token program server-side, excludes `wSOL`, `SKR`, `SGT`, NFTs, frozen, and pinned holdings, requires explicit approval for nonzero balances (`burnChecked` before `closeAccount`), bounds batches to 12 accounts, and runs full pre-sign simulation.
- **Jupiter Exact-Size Swap Routing (`backend/src/clients/jupiter.ts`):**
  - Requests exact-in quotes strictly matching the selected token account's exact balance (`swapMode=ExactIn`) and disables non-ATA sources so Jupiter can never spend an unintended account.
  - Missing routes disable `Sell` without ever substituting a fallback burn.
- **Verified Seeker Genesis Token (SGT) & SKR On-Chain Panel (`genesis.ts`, `skr.ts`, `skrAttribution.ts`):**
  - Uses `@solana-mobile/skr-genesis-token` to cryptographically validate Token-2022 group/member extensions and metadata pointers rather than trusting spoofable token names.
  - Reads live on-chain SKR liquid/staked balances, 48-hour unstake cooldown windows, and epoch share-price yield deltas.

---

## Business Model & Ecosystem Growth

During the hackathon & launch period, Haul operates at **0% platform fee** so users and judges receive 100% of reclaimed SOL rent and swap proceeds without paywalls. Four aligned monetization pillars are designed directly into the protocol architecture:

| Commercial Pillar | Mechanism | Launch vs. Post-Launch Economics |
| :--- | :--- | :--- |
| **1. Success-Based Rent Reclaim** | Micro-fee applied only when trapped SOL rent is successfully reclaimed—users always finish net positive | `0%` at Launch · `3%–5%` of reclaimed rent post-launch |
| **2. Jupiter Swap Referral Fee** | Transparent `platformFeeBps` disclosed on Pre-Sign Review when users convert liquid drops via Jupiter Sell | `0 bps` at Launch · `20–50 bps` configurable server-side |
| **3. B2B Verified Genesis Drops** | Issuer partnerships to route legitimate Seeker SGT airdrops into the Verified Genesis Lane with instant arrival alerts | Ecosystem distribution channel for Solana Mobile launches |
| **4. Haul Pro & SKR Staker Utility** | Multi-wallet 24/7 webhook monitoring, bulk automation, and dated USD SKR tax/yield exports | Subscription or unlocked free for SKR stakers + organic zero-CAC growth via 1080×1350 PNG Receipts |

---

## Architecture

```text
haul/
├── app/                              # Native Kotlin + Jetpack Compose Android app (compileSdk 37, minSdk 26)
│   └── src/main/java/com/sieralabs/haul/
│       ├── MainActivity.kt           # Edge-to-edge host, SeekerConnectDialogs & HaulLaunchSplashOverlay
│       ├── MainViewModel.kt          # MWA / SIWS sessions, inventory, Jupiter sell, burn/close & receipt recovery
│       ├── domain/                   # HaulSafetyRules: asset exclusions, filter/sort & all-time ledger math
│       ├── data/
│       │   ├── api/                  # Typed OkHttp + kotlinx.serialization client (zero API keys)
│       │   ├── db/HaulCache.kt       # Room v2 (inventory snapshots + persistent receipt_history table)
│       │   └── PendingRecoveryStore  # Durable DataStore recovery for submitted signatures
│       ├── ui/
│       │   ├── components/           # Obsidian-titanium UI kit & HaulLaunchSplashOverlay
│       │   ├── screens/              # Inbox, Genesis, SKR Yield (interactive chart), Watch, Review & Receipt
│       │   ├── share/ReceiptShare.kt # 1080×1350 PNG cleanup receipt renderer + FileProvider ShareSheet
│       │   └── theme/                # Bundled Space Grotesk, Plus Jakarta Sans & tabular JetBrains Mono
│       └── work/                     # WorkManager 15-min reconciliation & live ArrivalNotificationHelper
├── backend/                          # TypeScript Fastify zero-key proxy & SQLite ledgers
│   └── src/
│       ├── clients/                  # CoinGecko Pro (batched + TTL + daily budget), Helius & Jupiter clients
│       ├── services/                 # Raw SPL/Token-2022 inventory, burn-close builder, SIWS, SGT & SKR yield
│       ├── routes/                   # /v1/inventory, /v1/actions, /v1/receipts, /v1/siws, /v1/webhooks
│       └── db/database.ts            # SQLite ledgers (events, snapshots, pins, sessions, receipts, nonces)
├── docs/                             # Ultra-tier enterprise landing page (GitHub Pages ready) + screenshots
├── deploy/                           # Dockerfile, systemd unit & Traefik route config
├── scripts/verify-apk-no-secrets.sh  # Automated APK binary scan for known API-key markers and URL embeds
└── .github/workflows/                # CI (Backend TypeScript, Android APK + tests, Gitleaks) & Release APK
```

---

## Setup from Zero

### 1. Backend Proxy (Node.js 22+ / 24+)

```bash
cp .env.example backend/.env
# Fill backend/.env locally with COINGECKO_API_KEY and HELIUS_API_KEY; never commit it.

npm install --workspace backend --include-workspace-root=false
npm --workspace backend run dev
```

Verify health on default port `3013`:

```bash
curl -sS http://127.0.0.1:3013/health
```

### 2. Native Android App (JDK 21 + Android SDK 37)

```bash
# Debug builds use AGP's auto-generated local debug keystore and the emulator backend at http://10.0.2.2:3013.
# Start the local backend first, then build the debug APK and run unit + Robolectric safety & PNG rendering tests.
./gradlew assembleDebug testDebugUnitTest

# Verify known backend credential markers were not packaged into the APK
bash scripts/verify-apk-no-secrets.sh app/build/outputs/apk/debug/app-debug.apk
```

Release signing is environment-driven and never committed:

```bash
export HAUL_RELEASE_STORE_FILE=/absolute/path/release-keystore.jks
export HAUL_RELEASE_STORE_PASSWORD=...
export HAUL_RELEASE_KEY_ALIAS=...
export HAUL_RELEASE_KEY_PASSWORD=...
./gradlew assembleRelease
bash scripts/verify-apk-no-secrets.sh app/build/outputs/apk/release/app-release.apk
```

#### Receipt-History Rollback Procedure

Receipt history is evidence, so a rollback must preserve app data. Do not uninstall Haul or clear its storage during a downgrade. For compatible same-signed debug builds, install the older APK in place with `adb install -r -d`, then reinstall the current APK in place with `adb install -r`; the current app reimports the on-device JSONL receipt archive if the older Room build discarded its v2 database. If Android blocks an in-place downgrade, there is no supported rollback path after uninstalling or clearing data. The Robolectric rollback test covers archive preservation and restoration after database loss.

#### Android/Backend Compatibility Contract

Deploy the backend from this PR before distributing the Android build. The app requires the backend's explicit receipt detail-provenance field. An older backend omits that field even on authenticated full-detail responses, so the app conservatively treats those responses as incomplete and keeps reconciliation retrying instead of persisting uncertain receipt details as final evidence.

### 3. Enterprise Download Landing Page (`/docs`)

Open `docs/index.html` directly in any browser, or enable **GitHub Pages** (`Settings → Pages → Branch: main → Folder: /docs`) for instant static deployment.

---

## Verify & Tests

Run both the Android JVM/Robolectric suite and the Backend TypeScript verification suite:

```bash
# Android unit + Robolectric tests (safety exclusions, no-route gating, filter/sort, 1080x1350 PNG receipt)
./gradlew testDebugUnitTest

# Backend typecheck, Vitest suite & TypeScript build
npm --workspace backend run typecheck
npm --workspace backend test
npm --workspace backend run build

# APK credential-pattern audit
./gradlew assembleDebug
bash scripts/verify-apk-no-secrets.sh app/build/outputs/apk/debug/app-debug.apk
```

### End-to-End On-Chain Verification Proof

Verified on Android 35 with Seeker Connect / Mobile Wallet Adapter:

1. Connected wallet via MWA and verified Sign-In-With-Solana (`SIWS`) session on backend.
2. Prepared and simulated a real Devnet empty SPL token account close: gross rent `754,475` lamports, network fee `5,000` lamports, expected net `749,475` lamports.
3. Signed locally via MWA; backend submitted the signed transaction and reconciled confirmed chain balances: `+749,475` lamports net, `5,000` fee, `1` account closed.
4. Verified Solana Explorer signature: [`eET5EUwqMMTZLUzbMYofX3CTaKaGLK6A4MrVY6sGrQsDZCRhpfCGG7pCbPSVA9XnuTpn74LdTs7RqEGWmcCEpdh`](https://explorer.solana.com/tx/eET5EUwqMMTZLUzbMYofX3CTaKaGLK6A4MrVY6sGrQsDZCRhpfCGG7pCbPSVA9XnuTpn74LdTs7RqEGWmcCEpdh?cluster=devnet).

---

## Security & Honesty Boundaries

- **Non-Custodial Local Signing Only:** Private keys never leave the user's wallet (Seed Vault / Phantom / Solflare). The backend simulates unsigned cleanup transactions before signing, prepares Jupiter swap transactions for wallet review, and submits only user-signed payloads.
- **Server-Side Credentials:** CoinGecko Pro and Helius credentials live exclusively on the server proxy. CI scans debug/release APKs for known credential markers and URL embeds.
- **No Fabricated Yield or Paper Value:** SKR per-epoch rows are explicitly flagged when stake-history pagination is truncated; Haul never fabricates custodial reward ledgers or multiplies past rewards by spot prices.
- **No Silent Destructive Fallbacks:** Missing Jupiter routes disable `Sell` without ever selecting `Burn`. Nonzero token balances always require explicit pre-sign approval and use `burnChecked` before `closeAccount`.

---

## License

MIT. See [LICENSE](LICENSE).
