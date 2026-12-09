# Haul

**The Seeker inbox for everything that lands in your wallet.**

Haul prices inbound Solana tokens with CoinGecko data, separates market mark / liquidity reserve / exact quoted proceeds, and helps a Seeker owner **Keep**, **Sell**, or **Burn + Reclaim** token-account rent through a wallet-signed native Android flow.

- Native Kotlin + Jetpack Compose Android app built from the official `kotlin-compose-minimal` Solana Mobile template
- Mobile Wallet Adapter through Seeker Connect; the backend never holds a private key
- TypeScript backend proxy keeps CoinGecko and Helius keys server-side
- SQLite ledgers for deduplicated inbound events, inventory snapshots, pins, SIWS nonces, and receipts
- Verified Seeker Genesis Token lane using Token-2022 group/member extensions
- SKR liquid/staking panel backed by onchain accounts
- Watch-any-address mode for read-only judging and support

> Data by CoinGecko API wherever market data appears.

## Repository layout

```text
android/       Native Kotlin Android app
backend/       TypeScript Fastify backend proxy and ledgers
deploy/        Dockerfile, systemd unit example, Traefik route example
scripts/       APK secret-scan verification
.github/       CI and release workflows
```

## Backend setup

Requirements: Node.js 22+ and npm.

```bash
cp backend/.env.example backend/.env
# Fill backend/.env locally; never commit it.
npm ci --workspace backend --include-workspace-root=false
npm --workspace backend run dev
```

The service listens on `PORT` (normally `3013`). Health check:

```bash
curl http://127.0.0.1:3013/health
```

Build and test:

```bash
npm --workspace backend run build
npm --workspace backend test
```

Important variables are listed in `backend/.env.example`. Real keys belong only in server-side `.env` files.

## Android setup

Requirements: Android SDK, JDK 17+, and the SDK platform matching `compileSdk` in `android/app/build.gradle.kts`.

```bash
cd android
./gradlew assembleDebug testDebugUnitTest
```

Debug builds use `http://10.0.2.2:3013` so an emulator can reach a backend on the host. Release builds use `https://haul.sieralabs.com`.

Release signing is environment-driven and never committed:

```bash
export HAUL_RELEASE_STORE_FILE=/absolute/path/release-keystore.jks
export HAUL_RELEASE_STORE_PASSWORD=...
export HAUL_RELEASE_KEY_ALIAS=...
export HAUL_RELEASE_KEY_PASSWORD=...
./gradlew assembleRelease
```

Verify that no backend key was packaged:

```bash
scripts/verify-apk-no-secrets.sh android/app/build/outputs/apk/release/app-release.apk
```

## Architecture

```text
Android (Kotlin/Compose)
  ├─ Seeker Connect / MWA: connect, authorize, sign, sign-and-send locally
  ├─ Room: last inventory snapshot for offline viewing
  ├─ WorkManager: durable 15-minute reconciliation and arrival notifications
  └─ typed backend calls only; no direct CoinGecko/Helius key access

Backend (Fastify/TypeScript)
  ├─ CoinGecko Pro proxy with batching, TTL cache, and a daily call budget
  ├─ Helius RPC/DAS/enhanced-history/webhook ingestion
  ├─ raw SPL Token + Token-2022 inventory parser using actual account lamports
  ├─ burn-checked-then-close transaction builder with simulation
  ├─ Jupiter exact-size quote/swap preparation; no route means no Sell/Burn selection
  ├─ SIWS nonce verification and SGT ownership verification
  └─ SQLite ledgers for events, snapshots, pins, receipts, webhooks, and nonces
```

## How CoinGecko API is used

The backend, not the APK, calls CoinGecko Pro with `x-cg-pro-api-key` from server-side environment variables. Haul uses:

- `/onchain/wallets/{address}/balances` for wallet-level priced balance context
- `/onchain/simple/networks/solana/token_price/{addresses}` in batches of up to 100 mints
- `/onchain/networks/solana/tokens/multi/{addresses}` in batches of up to 50 mints
- token info, pool/reserve, and holder endpoints for GT Score, authority, honeypot, liquidity, and concentration evidence
- `/simple/price` for SOL/SKR spot conversion
- historical endpoints for dated-value work as reward ledgers become available

CoinGecko responses are cached by freshness need and constrained by a server-side daily budget. The Android UI displays **Data by CoinGecko API** wherever market data is shown.

## How Solana Mobile is used

- The app started from `npx solana-mobile@latest create` using the official Kotlin Compose Minimal template.
- Seeker Connect, built on Mobile Wallet Adapter, handles connect/authorize/sign flows.
- Transactions are prepared server-side without private keys, simulated, then signed locally by the wallet on the device.
- Genesis verification uses the official `@solana-mobile/skr-genesis-token` checker, validating Token-2022 group membership and metadata pointers rather than trusting metadata names.

## Safety model

- API keys never ship in the APK and are never committed.
- Market mark, reserve, and exact quoted proceeds are separate fields and separate UI values.
- Wrapped SOL, SKR, SGT, NFT-like holdings, frozen accounts, and pinned holdings are excluded from bulk burn.
- Close authority and token program are verified server-side before transaction construction.
- Nonzero balances require explicit approval and use checked burn before close.
- Batches are bounded and simulated before signing.
- Missing Jupiter routes leave a token unselected; no fallback burn is substituted.
- Receipts reconcile confirmed post-transaction balances rather than inventing returned SOL.

## Current limitations

- SKR per-epoch historical reward attribution is not fabricated; the panel exposes current yield and explicitly marks dated attribution incomplete until a reliable dated reward ledger is implemented.
- Share receipts currently share text plus an Explorer link; image-card sharing is planned.
- Helius webhook ingestion is implemented server-side but public webhook registration is environment-specific.
- Production release signing requires CI secrets or local signing environment variables.

## Demo and QA status

Local verification completed so far:

- Backend typecheck, unit tests, and production build pass.
- Backend live smoke tests returned real mainnet inventory, prices, Genesis verification, and SKR data for a public Seeker-owned wallet.
- Android debug APK compiles and unit tests pass.

Emulator/device QA results will be recorded in the pull request after full connect/sign verification.

## License

MIT. See [LICENSE](LICENSE).
