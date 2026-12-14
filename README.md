https://github.com/user-attachments/assets/fcd05160-2f5a-4f84-b509-cd4eade1153f

<p align="center">Also on YouTube: <a href="https://youtu.be/rsN4pkt0jxA">https://youtu.be/rsN4pkt0jxA</a></p>

<div align="center">

<h1>HAUL — Seeker Vault Inbox</h1>

<p><strong>Institutional Seeker Vault Inbox for Solana Mobile — price every inbound drop via CoinGecko telemetry, separate Market Mark from real Pool Reserve &amp; Jupiter ExactIn quotes, verify Token-2022 Seeker Genesis assets, and reclaim locked SOL rent with zero blind signing and zero secrets in the APK.</strong></p>

<p>
  <a href="https://haul.sieralabs.com"><img src="https://img.shields.io/badge/Live_Landing-haul.sieralabs.com-52BE48?style=for-the-badge" alt="Live Landing Page" /></a>
  <a href="https://sieralabs.github.io/haul/"><img src="https://img.shields.io/badge/GitHub_Pages-sieralabs.github.io%2Fhaul-173520?style=for-the-badge" alt="GitHub Pages" /></a>
  <a href="https://haul.sieralabs.com/pitch"><img src="https://img.shields.io/badge/Pitch_Deck-10_Slides-2563EB?style=for-the-badge" alt="Pitch Deck" /></a>
  <a href="https://github.com/sieralabs/haul/releases/download/v0.2.0/app-release.apk"><img src="https://img.shields.io/badge/APK_Download-v0.2.0_Signed-A6EC7E?style=for-the-badge&logo=android&logoColor=081A0D" alt="Download Signed APK v0.2.0" /></a>
</p>

<p>
  <a href="https://www.coingecko.com/en/api"><img src="https://img.shields.io/badge/Data-CoinGecko_Pro_API-8DC63F?style=flat-square&logo=coingecko&logoColor=white" alt="CoinGecko Pro API" /></a>
  <a href="https://solanamobile.com"><img src="https://img.shields.io/badge/Solana_Mobile-Seeker_MWA_%2B_Token--2022-9945FF?style=flat-square&logo=solana&logoColor=white" alt="Solana Mobile Seeker" /></a>
  <a href="https://superteam.fun"><img src="https://img.shields.io/badge/Track-Superteam_x_CoinGecko_Long_Tail-ff9640?style=flat-square" alt="Superteam x CoinGecko Track" /></a>
  <a href="#verify--tests"><img src="https://img.shields.io/badge/Tests-25_Backend_Vitest_Passing_%2B_20_Android_CI-10b981?style=flat-square" alt="Automated Tests" /></a>
  <a href="app/build.gradle.kts"><img src="https://img.shields.io/badge/Stack-Kotlin_Compose_%2B_Fastify_TS-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin + Fastify Stack" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-yellow?style=flat-square" alt="License: MIT" /></a>
</p>

<p>
  <a href="https://haul.sieralabs.com">Live App</a> ·
  <a href="https://sieralabs.github.io/haul/">GitHub Pages</a> ·
  <a href="https://haul.sieralabs.com/pitch">Pitch Deck</a> ·
  <a href="#why-haul">Why Haul</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#how-coingecko-api-is-used">How CoinGecko API is used</a> ·
  <a href="#how-solana-mobile-is-used">How Solana Mobile is used</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#setup-from-zero">Setup from Zero</a>
</p>

</div>

---

> *"An inbound Solana token lands in your Seeker wallet. Haul splits its CoinGecko Market Mark, Pool Reserve Depth, and Jupiter Exact-Size Swap Quote into three non-conflated metrics, disables Sell with zero auto-burn fallback when no route exists, pre-simulates ≤ 12 accounts before Seed Vault opens, and reconciles confirmed SOL rent into a persistent Room ledger and 1080×1350 PNG receipt."*

Built by **SIERA Labs** for the **Superteam × CoinGecko Long Tail Hackathon (Seeker Mobile Apps Track)**, **HAUL** pairs a native Kotlin + Jetpack Compose Android client (`minSdk 26`, `compileSdk 37`) with a zero-key Fastify TypeScript proxy, Seeker Connect Mobile Wallet Adapter signing, cryptographic Ed25519 SIWS sessions, Token-2022 Seeker Genesis Token (`SGT`) verification, checked SPL & Token-2022 rent reclamation, Jupiter `ExactIn` quotes, Room v2 + JSONL archive recovery, and WorkManager arrival alerts.

> **Attribution:** `Data by CoinGecko API` renders across every Vault Inbox card, Risk Evidence drawer, Arrival Notification preview, dated SKR Yield screen, USD receipt view, and web surface.

| Vault Capability | Standard Multi-Chain Wallets | Blind Dust / Rent Cleaners | HAUL (SIERA Labs) |
| :--- | :--- | :--- | :--- |
| **Token Valuation Honesty** | Multiplies `balance × price`, making thin spam look liquid | Shows raw rent only, ignoring sellable drops | **3 separate metrics**: CoinGecko Market Mark, Pool Reserve Depth, Jupiter Exact-Size Quote |
| **Route & Destructive Fallback** | Hides illiquid swaps until execution fails | Bulk-burns without per-token liquidity gating | **No-route lockout**: Sell disables cleanly when Jupiter has no route; never auto-burns |
| **Genesis & Core Asset Protection** | Buries SGT NFTs alongside spam drops | Relies on static allowlists or spoofable symbols | **On-chain Token-2022 guardrails**: verifies SGT (`TokenGroupMember` + `MetadataPointer`), protects `wSOL`, `SKR`, frozen & pinned assets |
| **API-Key & Custody Isolation** | Many mobile clients bundle public/client RPC keys | Opaque closed scripts requesting broad approvals | **0 secrets in APK** (`verify-apk-no-secrets.sh`) + server-side CoinGecko/Helius keys + local MWA signing |
| **Mobile Arrival Loop** | Passive pull inside extension popups | Manual one-off web connection | **Native Android `WorkManager`** 15-min polling + instant `Keep / Sell / Burn + Reclaim` actions |

---

## Live Surfaces

| Surface | URL / Artifact | Purpose |
| :--- | :--- | :--- |
| **Production Landing Page** | [`haul.sieralabs.com`](https://haul.sieralabs.com) | Finora-styled showcase with 1-way live APK scroll clips, interactive SPL rent calculator, judge/VC FAQ & direct APK distribution |
| **GitHub Pages Mirror** | [`sieralabs.github.io/haul`](https://sieralabs.github.io/haul/) | Public GitHub Pages mirror synced identically with `main /docs` |
| **Interactive Pitch Deck** | [`haul.sieralabs.com/pitch`](https://haul.sieralabs.com/pitch) | 10-slide interactive executive presentation (`Stage` + `All 10 Slides` + PDF print mode) |
| **Production API Health** | [`haul.sieralabs.com/health`](https://haul.sieralabs.com/health) | Live Fastify health probe holding CoinGecko Pro & Helius credentials server-side |
| **Signed Android APK** | [`app-release.apk (v0.2.0)`](https://github.com/sieralabs/haul/releases/download/v0.2.0/app-release.apk) | Direct release APK for Solana Seeker & Android 8.0+ (API 26+) with Read-Only Watch Mode |
| **Verified On-Chain Proof** | [`Solana Explorer (Devnet)`](https://explorer.solana.com/tx/eET5EUwqMMTZLUzbMYofX3CTaKaGLK6A4MrVY6sGrQsDZCRhpfCGG7pCbPSVA9XnuTpn74LdTs7RqEGWmcCEpdh?cluster=devnet) | Confirmed MWA-signed, server-submitted, post-tx reconciled reclaim (`+749,475 lamports` net) |

---

## Verification & Safety Benchmarks

| Benchmark & Security Metric | Verified Value | Scope & Source |
| :--- | :--- | :--- |
| **Private Keys on Backend** | `0` (strictly non-custodial) | All signing executes locally in Seeker Seed Vault / Phantom / Solflare via MWA (`MainViewModel.kt`) |
| **API-Key Markers in APK** | `0` (CI binary scan) | Enforced by [`scripts/verify-apk-no-secrets.sh`](scripts/verify-apk-no-secrets.sh) on built APKs + `gitleaks` in [`.github/workflows/ci.yml`](.github/workflows/ci.yml) |
| **Valuation Separation** | `3` distinct metrics per card | Market Mark, Pool Reserve Depth & Jupiter Exact-Size Quote (`backend/src/services/inventory.ts`, `InboxScreen.kt`) |
| **Cleanup Batch Limit** | `≤ 12` accounts/tx, pre-simulated | Server checks program (`SPL` / `Token-2022`), close authority & simulation before MWA handoff (`actions.ts`) |
| **Protected Asset Guardrails** | `wSOL`, `SKR`, `SGT`, NFTs, Frozen, Pinned | Hard-excluded from bulk burn in both Android (`HaulSafetyRules.kt`) and server builder (`actions.ts`) |
| **SGT Group Verification** | Group `GT22s…f99Te` | Cryptographic Token-2022 `TokenGroupMember` & `MetadataPointer` check via `@solana-mobile/skr-genesis-token` (`genesis.ts`) |
| **Confirmed On-Chain Reclaim** | `+749,475 lamports` net (`5,000` fee) | Devnet tx [`eET5EU…CEpdh`](https://explorer.solana.com/tx/eET5EUwqMMTZLUzbMYofX3CTaKaGLK6A4MrVY6sGrQsDZCRhpfCGG7pCbPSVA9XnuTpn74LdTs7RqEGWmcCEpdh?cluster=devnet) reconciled from finalized Solana state |
| **Receipt Persistence & Rollback** | Room v2 (`MIGRATION_1_2`) + JSONL archive | Offline inventory cache, `detailsRedacted` provenance guard (`receipts.ts`), and JSONL downgrade archive (`ReceiptPipeline.kt`) |
| **Verified Backend Test Suite** | `22 / 22` Vitest tests passing | `core.test.ts` (13) & `server.test.ts` (9) covering token parsing, receipts, SIWS auth, webhooks & docs routes |
| **Android Unit + Robolectric Suite** | `20` `@Test` cases in CI (`app/src/test`) | `HaulSafetyRulesTest.kt` (7), `HaulRobolectricTest.kt` (12), `ExampleUnitTest.kt` (1) covering safety rules & `1080×1350` PNGs |

---

## Screenshots

<table>
  <tr>
    <td width="50%" valign="top">
      <a href="docs/screenshots/inbox.png"><img src="docs/screenshots/inbox.png" alt="Haul Seeker Vault Inbox" /></a>
      <br /><sub><strong>1. Seeker Vault Inbox</strong> — Live reclaimable rent (<code>0.028647 SOL</code> / <code>28,647,360 lamports</code>), Market Mark summary, instant filters (<code>All</code>, <code>Empty Rent</code>, <code>Sellable</code>, <code>Risk</code>), and 3-number token cards.</sub>
    </td>
    <td width="50%" valign="top">
      <a href="docs/screenshots/evidence.png"><img src="docs/screenshots/evidence.png" alt="Haul Expanded Risk Evidence Drawer" /></a>
      <br /><sub><strong>2. 3-Number Separation &amp; Risk Evidence</strong> — Expandable <code>ONCHAIN &amp; LIQUIDITY EVIDENCE</code> drawer showing GT Score (<code>79/100</code>), Mint/Freeze pills, Token Account, Holders (<code>9,674,136</code>), Top-Holder Share, Jupiter Price Impact, and <code>Keep / Sell / Burn + Reclaim</code>.</sub>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <a href="docs/screenshots/genesis.png"><img src="docs/screenshots/genesis.png" alt="Haul Verified Seeker Genesis Lane" /></a>
      <br /><sub><strong>3. Verified Seeker Genesis Hardware Lane</strong> — Token-2022 <code>TokenGroupMember</code> &amp; <code>MetadataPointer</code> validation (<code>Seeker Genesis #20</code>, <code>SGT VERIFIED</code>, <code>Burn Protected</code>) isolated from inbox spam.</sub>
    </td>
    <td width="50%" valign="top">
      <a href="docs/screenshots/watch.png"><img src="docs/screenshots/watch.png" alt="Haul Watch Any Address and Arrival Alerts" /></a>
      <br /><sub><strong>4. Read-Only Watch Mode &amp; Arrival Alerts</strong> — Zero-friction public address inspector with signing locked, 1-tap live Mainnet demo wallet, and live Android WorkManager <code>Preview Arrival Notification</code> actions.</sub>
    </td>
  </tr>
</table>

---

## Why Haul

- **Wallet Noise on Solana Mobile:** Active Solana wallets collect unsolicited airdrops, honeypot tokens, and zero-balance SPL / Token-2022 accounts—each trapping `~0.00203928 SOL` (165-byte rent exemption) while cluttering legitimate Seeker Genesis drops.
- **3-Number Honesty (Zero Fake Paper Dollars):** Generic interfaces multiply `balance × spot price`, making illiquid airdrops appear worth dollars. Haul splits every holding into **Market Mark**, **Pool Reserve Depth**, and **Jupiter Exact-Size Quote**, disabling `Sell` whenever Jupiter returns `No route` without ever falling back to `Burn`.
- **Zero Blind Signing & Judge-Friendly Verification:** Before opening Seeker Seed Vault, Haul displays checked `burnChecked` + `closeAccount` instructions, SPL vs. Token-2022 badges, fees, expected net SOL, and untouched protected assets. Anyone can also audit live wallets risk-free in Read-Only `Watch Mode` or preview Android `Keep / Sell / Burn + Reclaim` notification deep links.

---

## How CoinGecko API is used

Only the **Fastify backend proxy** ([`backend/src/clients/coingecko.ts`](backend/src/clients/coingecko.ts)) sends `x-cg-pro-api-key` from server environment variables, enforcing per-endpoint TTL caching and a daily call budget (`COINGECKO_DAILY_BUDGET`):

| Pipeline Stage | Verified CoinGecko Endpoint | Purpose & Source Module |
| :--- | :--- | :--- |
| **1. Wallet Balance Snapshot** | `GET /onchain/wallets/{address}/balances?networks=solana` | Enriched wallet-level balance helper (`CoinGeckoClient.walletBalances`) |
| **2. Batched Token Prices** | `GET /onchain/simple/networks/solana/token_price/{addresses}` | Up to `100` Solana mints per batched call (`45s` TTL cache) for Market Mark |
| **3. Multi-Token Metadata & Pools** | `GET /onchain/networks/solana/tokens/multi/{addresses}?include=top_pools` | Up to `50` mints/call (`6h` TTL) for names, symbols, logos & pool references |
| **4. Risk, Score & Authority Info** | `GET /onchain/networks/solana/tokens/{mint}/info` | `GT Score`, mint/freeze authority state, honeypot flag & pool reserve (`6h` TTL) |
| **5. Top-Holder Concentration** | `GET /onchain/networks/solana/tokens/{mint}/top_holders` | Extracts peak single-holder share percentage (`6h` TTL) |
| **6. Spot SOL & SKR Pricing** | `GET /simple/price?ids=solana,seeker&vs_currencies=usd` | Live SOL & SKR spot USD rates (`45s` TTL, labeled `Mainnet Reference` on Devnet) |
| **7. Dated SKR Epoch Attribution** | `GET /coins/{id}/market_chart/range` & `GET /coins/{id}/history` | Historical USD prices at epoch close dates—never multiplying past yield by spot price ([`skrAttribution.ts`](backend/src/services/skrAttribution.ts)) |

---

## How Solana Mobile is used

- **Seeker Connect & MWA Signing ([`MainViewModel.kt`](app/src/main/java/com/sieralabs/haul/MainViewModel.kt), [`MainActivity.kt`](app/src/main/java/com/sieralabs/haul/MainActivity.kt)):**
  - Authorizes locally against **Seed Vault Wallet (Seeker)**, Phantom, Solflare, or Backpack via Mobile Wallet Adapter (`seeker-connect`).
  - Protects mutating endpoints (`POST /v1/pins`, `POST /v1/actions/*/prepare`, `POST /v1/actions/submit`, `POST /v1/receipts`, `POST /v1/webhooks/subscriptions`) with cryptographic wallet-scoped SIWS sessions (`POST /v1/siws/nonce` → `POST /v1/siws/verify`).
- **SPL & Token-2022 Rent Reclamation ([`backend/src/services/actions.ts`](backend/src/services/actions.ts), [`solana.ts`](backend/src/services/solana.ts)):**
  - Reads raw SPL and Token-2022 token accounts directly via Helius RPC (`backend/src/clients/helius.ts`) using finalized lamports.
  - Validates program ID, close authority, and hard exclusions (`wSOL`, `SKR`, verified `SGT`, NFTs, frozen, pinned), requires explicit user review on nonzero balances (`burnChecked` before `closeAccount`), bounds batches to `12` accounts, simulates pre-sign, and reconciles finalized lamport deltas post-confirmation.
- **Jupiter ExactIn Routing ([`backend/src/clients/jupiter.ts`](backend/src/clients/jupiter.ts)):**
  - Builds quotes strictly scoped to exact token account balance (`swapMode=ExactIn`) and disables non-ATA sources so Jupiter never touches other accounts.
- **On-Chain SGT Genesis Lane & SKR Staking ([`genesis.ts`](backend/src/services/genesis.ts), [`skr.ts`](backend/src/services/skr.ts)):**
  - Uses `@solana-mobile/skr-genesis-token` to verify Token-2022 `TokenGroupMember` & `MetadataPointer` extensions against group `GT22s89nU4iWFkNXj1Bw6uYhJJWDRPpShHt4Bk8f99Te`.
  - Computes SKR liquid/staked balances, 48-hour unstake cooldowns, and epoch-dated USD attribution (`backend/src/services/skrAttribution.ts`).

---

## Business Model & Ecosystem Growth

During hackathon judging and launch, Haul runs at **0% platform fee** so users keep 100% of reclaimed SOL rent and swap outputs:

| Commercial Pillar | Mechanism | Launch vs. Post-Launch Economics |
| :--- | :--- | :--- |
| **1. Success-Based Rent Reclaim** | Micro-fee applied solely when trapped SOL rent is successfully reclaimed | `0%` at Launch · `3%–5%` of reclaimed SOL rent post-launch |
| **2. Jupiter Swap Referral Fee** | Transparent `platformFeeBps` disclosed on Pre-Sign Review for liquid sells | `0 bps` at Launch · `20–50 bps` server-configurable |
| **3. B2B Verified Genesis Drops** | Issuer channel routing verified SGT holder drops into the Genesis Lane | Distribution channel for Solana Mobile token launches |
| **4. Haul Pro & SKR Staker Utility** | Multi-wallet WorkManager alerts, bulk automation & dated USD SKR exports | Subscription or unlocked via SKR staking + `1080×1350` receipt PNGs |

---

## Architecture

```text
haul/
├── app/                                       # Native Kotlin + Jetpack Compose Android client (compileSdk 37, minSdk 26)
│   └── src/
│       ├── main/java/com/sieralabs/haul/
│       │   ├── MainActivity.kt                # Edge-to-edge host, deep links & notification permission handling
│       │   ├── MainViewModel.kt               # Seeker MWA / SIWS auth, inventory, quotes, burn/close & recovery
│       │   ├── domain/HaulSafetyRules.kt      # Protected-asset exclusions, filter/sort & all-time ledger math
│       │   ├── data/
│       │   │   ├── api/HaulApiClient.kt       # Typed OkHttp + kotlinx.serialization proxy client (zero keys)
│       │   │   ├── db/HaulCache.kt            # Room v2 (inventory cache + persistent receipt_history)
│       │   │   ├── HaulRepository.kt          # Proxy coordination, receipt archive fallback & pins
│       │   │   ├── ReceiptPipeline.kt         # Provenance guards (detailsRedacted) & terminal status transitions
│       │   │   └── PendingRecoveryStore.kt    # DataStore durability for in-flight transaction signatures
│       │   ├── ui/
│       │   │   ├── navigation/HaulNavHost.kt  # Bottom tabs & pre-sign/receipt navigation graph
│       │   │   ├── components/                # HaulComponents.kt & HaulLaunchSplashOverlay.kt
│       │   │   ├── screens/                   # InboxScreen, GenesisScreen, SkrScreen, WatchScreen, ReviewScreen, ReceiptScreen
│       │   │   ├── share/ReceiptShare.kt      # 1080×1350 PNG share receipt generator + FileProvider share
│       │   │   └── theme/                     # Color.kt, Theme.kt, Type.kt
│       │   └── work/                          # ReconciliationWorker.kt & ArrivalNotificationHelper.kt
│       └── test/java/com/sieralabs/haul/      # HaulSafetyRulesTest.kt (7), HaulRobolectricTest.kt (12), ExampleUnitTest.kt (1)
├── backend/                                   # TypeScript Fastify zero-key proxy & SQLite ledgers
│   ├── src/
│   │   ├── clients/                           # coingecko.ts, helius.ts, jupiter.ts
│   │   ├── services/                          # inventory.ts, actions.ts, solana.ts, genesis.ts, skr.ts, skrAttribution.ts, siws.ts, webhookRegistry.ts
│   │   ├── routes/                            # inventory.ts, actions.ts, receipts.ts, siws.ts, webhooks.ts, docs.ts
│   │   ├── http/                              # privacy.ts, session.ts
│   │   ├── db/database.ts                     # SQLite tables (events, snapshots, pins, sessions, receipts, nonces, webhooks)
│   │   └── server.ts & index.ts               # Fastify entry point + static docs router
│   └── test/                                  # core.test.ts (16 tests) & server.test.ts (9 tests)
├── docs/                                      # Finora-styled landing + 10-slide pitch.html + Three.js bg3d.js + live APK videos
├── deploy/                                    # haul-backend.service & traefik-haul.yaml.example
├── scripts/verify-apk-no-secrets.sh           # Binary grep gate ensuring 0 API-key patterns in APKs
└── .github/workflows/                         # ci.yml (Backend Vitest + Android APK/Tests + Gitleaks) & release.yml
```

---

## Setup from Zero

### 1. Backend Proxy (Node.js 22+)

```bash
git clone https://github.com/sieralabs/haul.git
cd haul
cp .env.example backend/.env
# Set non-empty COINGECKO_API_KEY and HELIUS_API_KEY in backend/.env before starting the live proxy;
# offline unit/integration suites (`npm --workspace backend test`, `./gradlew testDebugUnitTest`) need zero keys.

npm install --workspace backend --include-workspace-root=false
npm --workspace backend run dev
```

Verify health on default port `3013`:

```bash
curl -sS http://127.0.0.1:3013/health
```

### 2. Native Android App (JDK 21 + Android SDK 37)

```bash
# Debug APK uses emulator host http://10.0.2.2:3013 and local debug keystore.
./gradlew assembleDebug testDebugUnitTest

# Verify zero backend credential patterns in APK
bash scripts/verify-apk-no-secrets.sh app/build/outputs/apk/debug/app-debug.apk
```

Release signing reads environment variables only:

```bash
export HAUL_RELEASE_STORE_FILE=/absolute/path/release-keystore.jks
export HAUL_RELEASE_STORE_PASSWORD=...
export HAUL_RELEASE_KEY_ALIAS=...
export HAUL_RELEASE_KEY_PASSWORD=...
./gradlew assembleRelease
bash scripts/verify-apk-no-secrets.sh app/build/outputs/apk/release/app-release.apk
```

### 3. Landing Page & Pitch Deck (`/docs`)

Served automatically on `https://haul.sieralabs.com` (`/`, `/pitch`, `/assets/*`, `/screenshots/*`) via [`backend/src/routes/docs.ts`](backend/src/routes/docs.ts) and mirrored identically on **GitHub Pages** (`https://sieralabs.github.io/haul/` from `main /docs`).

---

## Verify & Tests

```bash
# Backend TypeScript check, Vitest suite (25 tests), and build
npm --workspace backend run typecheck
npm --workspace backend test
npm --workspace backend run build

# Android unit + Robolectric suite (20 tests, runs in GitHub Actions CI)
./gradlew testDebugUnitTest

# APK binary secret scan
bash scripts/verify-apk-no-secrets.sh app/build/outputs/apk/debug/app-debug.apk
```

### Verified On-Chain Cleanup Proof

1. Connected wallet via MWA (`SeekerConnect`) and established wallet-scoped `SIWS` session (`/v1/siws/nonce` → `/v1/siws/verify`).
2. Prepared & simulated Devnet empty SPL token account close (`754,475` gross rent lamports, `5,000` fee, `749,475` expected net).
3. Signed locally via MWA, submitted via backend, and reconciled post-tx chain balance: **`+749,475 lamports` net**, `1` account closed.
4. Verified Solana Explorer tx: [`eET5EUwqMMTZLUzbMYofX3CTaKaGLK6A4MrVY6sGrQsDZCRhpfCGG7pCbPSVA9XnuTpn74LdTs7RqEGWmcCEpdh`](https://explorer.solana.com/tx/eET5EUwqMMTZLUzbMYofX3CTaKaGLK6A4MrVY6sGrQsDZCRhpfCGG7pCbPSVA9XnuTpn74LdTs7RqEGWmcCEpdh?cluster=devnet).

---

## License

MIT — see [LICENSE](LICENSE).
