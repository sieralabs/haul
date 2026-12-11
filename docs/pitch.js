(() => {
  'use strict';

  const APK_URL = 'https://github.com/sieralabs/haul/releases/download/v0.2.0/app-release.apk';
  const HEALTH_URL = 'https://haul.sieralabs.com/health';

  const SLIDES = [
    {
      id: 'cover',
      number: '01',
      navLabel: 'Cover',
      layout: 'cover',
      kicker: 'SIERA LABS · SUPERTEAM × COINGECKO SEEKER MOBILE TRACK',
      title: 'Reclaim Every Lamport. <span class="accent">Zero Blind Signing.</span>',
      subtitle:
        'The institutional Seeker Vault Inbox for Solana Mobile—pricing inbound tokens with CoinGecko telemetry while keeping private keys in Seed Vault and API keys on the server.',
      badges: ['Seeker MWA + Seed Vault', 'CoinGecko Pro Proxy', '0% Platform Fee at Launch'],
      ctas: [
        { label: 'Download Signed APK →', href: APK_URL, primary: true, external: true },
        { label: 'Rent Estimator', href: 'index.html#calculator' },
        { label: 'Zero-Trust Proxy', href: 'index.html#architecture' }
      ],
      proofTag: 'NON-CUSTODIAL SECURITY SPEC',
      proofPill: 'Kotlin + Fastify',
      proofHeroVal: '0 Secrets',
      proofHeroDesc: 'Private keys stay in Seed Vault; CoinGecko & Helius keys stay on server',
      kpis: [
        { val: '0.002039 SOL', label: 'Rent per SPL ATA' },
        { val: '≤ 12 / tx', label: 'Pre-simulated batch' },
        { val: '+749,475 lamports', label: 'Verified Devnet proof' }
      ],
      note: 'Open with the Seeker consumer pain: unsolicited airdrops lock SOL rent and clutter wallets with unpriced spam. Haul separates real liquidity from paper marks.'
    },
    {
      id: 'problem',
      number: '02',
      navLabel: 'Problem',
      layout: 'cards-3',
      kicker: '02 · THE SEEKER WALLET NOISE PROBLEM',
      title: 'Spam drops lock <span class="accent">SOL rent</span> and fake paper value.',
      subtitle:
        'Active Solana Seeker wallets accumulate dozens of unsolicited SPL and Token-2022 accounts while genuine SGT drops get buried.',
      cards: [
        {
          kicker: 'PAIN 01 · TRAPPED RENT',
          title: '~0.00203928 SOL Locked Per Account',
          body: 'Every unsolicited token account locks 2,039,280 lamports in rent exemption until burned and closed cleanly.',
          code: '165-byte SPL / Token-2022 ATA',
          tone: 'amber'
        },
        {
          kicker: 'PAIN 02 · FAKE PAPER MARK',
          title: 'Illiquid Honeypots Inflate Balances',
          body: 'Generic wallets show spot balance × price without exit depth, hiding dead routes or trapping users in blind burns.',
          code: 'Spot mark ≠ Jupiter exit',
          tone: 'crimson'
        },
        {
          kicker: 'PAIN 03 · BURIED DROPS',
          title: 'Legitimate Genesis Tokens Lost in Spam',
          body: 'Verified Seeker Genesis Token (SGT) rewards mix into junk drops while users fear signing destructive bulk cleanups.',
          code: 'Zero pre-sign balance proof',
          tone: 'sky'
        }
      ],
      callout: {
        label: 'CORE PRINCIPLE',
        text: 'Haul separates Market Mark, Pool Reserve Depth, and Jupiter Exact-Size Quote on every card—never fabricating exit value.'
      },
      note: 'Contrast Haul with generic cleaners: Haul never auto-selects Burn when a Jupiter route is missing.'
    },
    {
      id: 'honesty',
      number: '03',
      navLabel: '3-Number Rule',
      layout: 'cards-3',
      kicker: '03 · STRICT 3-NUMBER VALUATION',
      title: 'Keep, Sell, or Burn + Reclaim with <span class="accent">exact route checks.</span>',
      subtitle:
        'Three independent metrics guide every inbox card before a single Seed Vault prompt is ever constructed.',
      cards: [
        {
          kicker: 'METRIC 01 · COINGECKO',
          title: 'Market Mark ($14.82)',
          body: 'Live CoinGecko Pro token_price valuation across up to 100 Solana mints per batched proxy request.',
          code: 'GET /onchain/simple/networks/solana/token_price',
          tone: 'emerald'
        },
        {
          kicker: 'METRIC 02 · LIQUIDITY',
          title: 'Pool Reserve Depth ($412.6K)',
          body: 'Surfaces real DEX pool reserves and GeckoTerminal Score alongside Mint, Freeze, and top-holder concentration pills.',
          code: 'Pools & GT Score telemetry',
          tone: 'sky'
        },
        {
          kicker: 'METRIC 03 · JUPITER QUOTE',
          title: 'Exact-Size Swap Quote (0.0981 SOL)',
          body: 'Requests swapMode=ExactIn strictly for that account’s balance. No route disables Sell cleanly—no auto-burn fallback.',
          code: 'swapMode=ExactIn · ATA-scoped',
          tone: 'emerald'
        }
      ],
      callout: {
        label: 'PRE-SIGN REVIEW',
        text: 'Every batch displays SPL vs Token-2022 badges, network fee, expected net SOL returned, and untouched retained holdings.'
      },
      note: 'Judges can inspect these three numbers directly in the phone screenshots and live Watch Mode.'
    },
    {
      id: 'safety',
      number: '04',
      navLabel: 'Safety Proof',
      layout: 'grid-2x2',
      kicker: '04 · PROTECTED ASSETS & ON-CHAIN PROOF',
      title: 'Hard-coded guardrails verified on <span class="accent">Solana Devnet.</span>',
      subtitle:
        'Protected assets are blocked in both Kotlin domain rules (HaulSafetyRules) and the Fastify transaction builder.',
      cards: [
        {
          kicker: 'GUARD 01 · EXCLUSION LIST',
          title: 'wSOL, SKR, SGT, NFTs & Pinned Protected',
          body: 'High-value holdings, Seeker Genesis Tokens, frozen accounts, and user-pinned assets are hard-blocked from bulk burn.',
          code: 'HaulSafetyRules (Android + Server)',
          tone: 'emerald'
        },
        {
          kicker: 'GUARD 02 · BATCH & BURN ORDER',
          title: '≤ 12 Accounts/Tx + burnChecked First',
          body: 'Verifies close authority and token program server-side, running full transaction simulation prior to wallet signing.',
          code: 'burnChecked → closeAccount',
          tone: 'sky'
        },
        {
          kicker: 'PROOF 03 · DEVNET RECEIPT',
          title: 'Confirmed +749,475 Lamports Reclaimed',
          body: 'Real MWA-signed, server-submitted cleanup transaction reconciled directly from post-tx on-chain balance delta.',
          code: 'tx: eET5EUwq…GmcCEpdh (5,000 fee)',
          tone: 'emerald'
        },
        {
          kicker: 'LEDGER 04 · ROOM V2 & PNG',
          title: 'Offline History + 1080×1350 Receipt PNG',
          body: 'Room v2 MIGRATION_1_2 tracks All-Time Reclaimed SOL offline and renders shareable 1080×1350 summary receipts.',
          code: 'Room v2 + WorkManager 15m',
          tone: 'amber'
        }
      ],
      bounds: [
        { label: 'Devnet Cleanup Proof', value: 'eET5EU…CEpdh Confirmed', tone: 'emerald' },
        { label: 'Net Reclaimed', value: '+749,475 lamports (5k fee)', tone: 'emerald' },
        { label: 'APK Secret Audit', value: '0 bundled keys (CI + gitleaks)', tone: 'sky' }
      ],
      note: 'Point directly to the clickable Devnet Solana Explorer link on the landing page and README.'
    },
    {
      id: 'coingecko',
      number: '05',
      navLabel: 'CoinGecko API',
      layout: 'grid-2x2',
      kicker: '05 · HOW COINGECKO PRO API IS USED',
      title: 'Six CoinGecko endpoints—<span class="accent">isolated on the server.</span>',
      subtitle:
        'Fastify holds x-cg-pro-api-key in server environment variables with TTL caching and a daily call budget cap.',
      cards: [
        {
          kicker: 'ENDPOINT 01 · WALLET & PRICE',
          title: 'Balances & 100-Mint Batch Pricing',
          body: 'Enriches wallet inventory via /onchain/wallets/{address}/balances and batches up to 100 mints in token_price.',
          code: 'backend/src/clients/coingecko.ts',
          tone: 'emerald'
        },
        {
          kicker: 'ENDPOINT 02 · METADATA & GT SCORE',
          title: '50-Mint Multi & Pool Evidence',
          body: 'Pulls token logos, Mint/Freeze authority flags, honeypot checks, GT Score meter, and top-holder concentration.',
          code: 'GET /onchain/networks/solana/tokens/multi/{csv}',
          tone: 'sky'
        },
        {
          kicker: 'ENDPOINT 03 · SOL & SKR SPOT',
          title: 'Live Spot USD References',
          body: 'Fetches real-time SOL and SKR USD conversion rates (explicitly labeled Mainnet Reference when testing Devnet).',
          code: 'GET /simple/price',
          tone: 'emerald'
        },
        {
          kicker: 'ENDPOINT 04 · DATED SKR YIELD',
          title: 'Historical Epoch Attribution',
          body: 'Values each historical SKR staking epoch at its exact epoch date—never multiplying past yield by today’s price.',
          code: 'backend/src/services/skrAttribution.ts',
          tone: 'amber'
        }
      ],
      bounds: [
        { label: 'Daily Budget Guard', value: '1,500 calls/day server cap', tone: 'emerald' },
        { label: 'Attribution Rule', value: 'Data by CoinGecko API on all screens', tone: 'sky' },
        { label: 'Device Exposure', value: 'Zero API keys in APK', tone: 'emerald' }
      ],
      note: 'Emphasize dated SKR attribution and zero API keys in the Android APK—both are verifiable in scripts/verify-apk-no-secrets.sh.'
    },
    {
      id: 'solana',
      number: '06',
      navLabel: 'Seeker & MWA',
      layout: 'grid-2x2',
      kicker: '06 · HOW SOLANA MOBILE & SEEKER ARE USED',
      title: 'Built natively on <span class="accent">kotlin-compose-minimal</span> + MWA.',
      subtitle:
        'Combines Seed Vault signing, cryptographic SGT Token-2022 validation, Jupiter ExactIn routing, and background alerts.',
      cards: [
        {
          kicker: 'LAYER 01 · SEEKER CONNECT',
          title: 'Mobile Wallet Adapter + SIWS',
          body: 'Local connect and transaction signing with Seed Vault, Phantom, or Solflare; SIWS sessions guard mutations.',
          code: 'POST /v1/siws/nonce → /verify',
          tone: 'emerald'
        },
        {
          kicker: 'LAYER 02 · SGT VERIFICATION',
          title: 'Token-2022 Genesis Hardware Lane',
          body: 'Validates Token-2022 group & member extensions via @solana-mobile/skr-genesis-token instead of trusting token names.',
          code: 'genesis.ts · SGT VERIFIED',
          tone: 'sky'
        },
        {
          kicker: 'LAYER 03 · SKR STAKING',
          title: 'Liquid/Staked Balances & Cooldown',
          body: 'Reads live on-chain SKR staked balances, 48-hour unstake cooldown windows, and epoch share-price deltas.',
          code: 'skr.ts · skrAttribution.ts',
          tone: 'emerald'
        },
        {
          kicker: 'LAYER 04 · WORKMANAGER',
          title: '15-Min Arrival Deep Links',
          body: 'Durable background polling detects inbound wallet drops and surfaces Keep / Sell / Burn deep-link actions.',
          code: 'WorkManager 15m reconciliation',
          tone: 'amber'
        }
      ],
      bounds: [
        { label: 'Target Runtime', value: 'Android 8.0+ (compileSdk 37, minSdk 26)', tone: 'sky' },
        { label: 'Wallet Compatibility', value: 'Seed Vault, Phantom, Solflare, Backpack', tone: 'emerald' },
        { label: 'Swap Safety', value: 'ExactIn + non-ATA sources disabled', tone: 'emerald' }
      ],
      note: 'Highlight Seeker-specific hardware support: Token-2022 SGT verification isolates authentic Genesis rewards from airdrop clutter.'
    },
    {
      id: 'proxy-watch',
      number: '07',
      navLabel: 'Proxy & Watch',
      layout: 'api-terminal',
      kicker: '07 · ZERO-KEY BACKEND & WATCH MODE',
      title: 'Live Fastify proxy (<span class="accent">haul.sieralabs.com</span>) + read-only audit.',
      subtitle:
        'Reviewers can test Watch Mode on any Solana address or ping the live production backend without needing a Seeker phone.',
      steps: [
        {
          kicker: 'SURFACE 01 · WATCH MODE',
          title: 'Paste Any Address (Signing Locked)',
          body: 'Inspect reclaimable rent, 3-number valuations, and GT risk pills read-only plus 1-Tap Mainnet Demo Wallet.',
          code: 'Signing strictly disabled'
        },
        {
          kicker: 'SURFACE 02 · ARRIVAL PREVIEW',
          title: '1-Tap Notification Simulator',
          body: 'Trigger a live Android arrival notification directly in Watch Mode with Keep / Sell / Burn deep links.',
          code: 'Preview Arrival Notification'
        },
        {
          kicker: 'SURFACE 03 · FASTIFY PROXY',
          title: 'Zero-Key Typed OkHttp Client',
          body: 'Android client talks exclusively to Fastify (:3013); CoinGecko & Helius secrets stay strictly server-side.',
          code: 'GET /health · port 3013'
        }
      ],
      curlCmd: 'curl -sS "https://haul.sieralabs.com/health"',
      sampleJson: `{
  "ok": true,
  "service": "haul-backend",
  "network": "solana",
  "coingeckoBudget": {
    "day": "2026-12-11",
    "calls": 23,
    "budget": 1500
  }
}`,
      note: 'Show the real live JSON output from haul.sieralabs.com/health—proving the Fastify proxy and daily CoinGecko budget tracker are live.'
    },
    {
      id: 'business',
      number: '08',
      navLabel: 'Economics',
      layout: 'grid-2x2',
      kicker: '08 · ALIGNED COMMERCIAL ARCHITECTURE',
      title: '0% hackathon fee—four <span class="accent">net-positive</span> revenue pillars.',
      subtitle:
        'Users keep 100% of reclaimed SOL at launch while four sustainable monetization rails scale with Solana Mobile adoption.',
      cards: [
        {
          kicker: 'PILLAR 01 · RENT SHARE',
          title: 'Success-Based Rent Reclaim',
          body: 'Zero upfront cost. A 3–5% post-launch micro-fee applies only when trapped SOL rent is successfully reclaimed.',
          code: 'Launch: 0% · Post-Launch: 3–5%',
          tone: 'emerald'
        },
        {
          kicker: 'PILLAR 02 · JUPITER FEE',
          title: 'Swap Referral (platformFeeBps)',
          body: 'Captures a transparent 20–50 bps referral fee (0 bps at launch) disclosed upfront on Pre-Sign Review.',
          code: 'Official Jupiter platformFeeBps',
          tone: 'sky'
        },
        {
          kicker: 'PILLAR 03 · GENESIS B2B',
          title: 'Verified Genesis Drops Lane',
          body: 'Protocols route legitimate SGT holder launches straight into the Verified Genesis Lane with instant Seeker alerts.',
          code: 'SGT distribution channel',
          tone: 'amber'
        },
        {
          kicker: 'PILLAR 04 · HAUL PRO & SKR',
          title: 'SKR Staker Utility & Tax Exports',
          body: 'Multi-wallet 24/7 webhook monitoring and dated USD SKR yield exports unlocked via subscription or SKR staking.',
          code: 'Organic CAC via 1080×1350 PNGs',
          tone: 'emerald'
        }
      ],
      bounds: [
        { label: 'Hackathon Fee', value: '0% across reclaim & swaps', tone: 'emerald' },
        { label: 'User Guarantee', value: 'Always finishes net positive SOL', tone: 'emerald' },
        { label: 'Viral Loop', value: '1080×1350 Reclaim Receipt PNGs', tone: 'sky' }
      ],
      note: 'Emphasize user-aligned unit economics: users never pay out of pocket; fees only come out of recovered SOL or realized Jupiter exits.'
    },
    {
      id: 'verification',
      number: '09',
      navLabel: 'Verification',
      layout: 'table-proof',
      kicker: '09 · VERIFICATION & SECURITY BENCHMARKS',
      title: 'Auditable client + backend <span class="accent">without bundled secrets.</span>',
      subtitle:
        'Verified across Android Unit, Robolectric, Backend Vitest, and CI APK secret scanning.',
      rows: [
        { metric: 'Private Keys on Backend', val: '0 (non-custodial)', scope: 'Signing executes in Seeker Seed Vault / MWA' },
        { metric: 'Bundled API Keys in APK', val: '0 (CI-scanned)', scope: 'scripts/verify-apk-no-secrets.sh + gitleaks' },
        { metric: 'Valuation Separation', val: '3 distinct metrics', scope: 'Market Mark, Pool Depth & Exact Jupiter Quote' },
        { metric: 'Batch & Safety Exclusions', val: '≤ 12 accounts/tx', scope: 'Blocks wSOL, SKR, SGT, NFTs, Frozen & Pinned' }
      ],
      bounds: [
        { label: 'Automated Tests', value: 'Android Unit + Robolectric + Backend Vitest', tone: 'emerald' },
        { label: 'Signed Release', value: 'app-release.apk (v0.2.0) on GitHub Releases', tone: 'sky' },
        { label: 'On-Chain Proof', value: 'Devnet tx reconciled +749,475 lamports', tone: 'emerald' }
      ],
      note: 'Reviewers can run scripts/verify-apk-no-secrets.sh directly on the downloaded release APK to verify zero embedded secrets.'
    },
    {
      id: 'cta',
      number: '10',
      navLabel: 'Install & CTA',
      layout: 'roadmap',
      kicker: '10 · INSTALL SEEKER APK OR AUDIT LIVE',
      title: 'Shipped today—install <span class="accent">Haul</span> on Seeker or Android.',
      subtitle:
        'Zero-secret signed APK, live Fastify proxy, interactive rent calculator, and open-source MIT repository ready now.',
      shipped: [
        {
          kicker: 'LIVE NOW',
          title: 'Signed Android APK + Watch Mode',
          body: 'Download v0.2.0 APK for Solana Seeker / Android 8.0+, test 1-Tap Mainnet Demo Wallet, or scan with verify-apk-no-secrets.sh.',
          tone: 'emerald'
        },
        {
          kicker: 'LIVE NOW',
          title: 'Production Proxy & Landing Hub',
          body: 'Fastify backend live at haul.sieralabs.com/health alongside interactive SPL rent calculator and Pitch Deck.',
          tone: 'emerald'
        }
      ],
      nextUp: [
        {
          kicker: 'NEXT PHASE',
          title: 'Solana Mobile dApp Store Submission',
          body: 'Public Seeker dApp Store listing with Verified Genesis Partner drops and automated arrival webhooks.',
          tone: 'sky'
        },
        {
          kicker: 'NEXT PHASE',
          title: 'SKR Staker Pro Tier & Tax Exports',
          body: 'One-click historical USD SKR epoch exports and multi-wallet alert routing.',
          tone: 'sky'
        }
      ],
      actions: [
        { label: 'Download Signed APK →', href: APK_URL, primary: true, external: true },
        { label: 'Open SPL Rent Calculator', href: 'index.html#calculator' },
        { label: 'Check /health Telemetry ↗', href: HEALTH_URL, external: true },
        { label: 'Audit GitHub Repo ↗', href: 'https://github.com/sieralabs/haul', external: true }
      ],
      note: 'Close cleanly with direct APK download, live backend /health check, and GitHub source audit.'
    }
  ];

  let activeIndex = 0;
  let viewMode = 'stage';
  let showNotes = false;
  let copiedCurl = false;

  const root = document.getElementById('hp-pitch-root');
  if (!root) return;

  function esc(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function renderBody(slide) {
    if (slide.layout === 'cover') {
      return `
        <div class="hp-cover-grid">
          <div class="hp-cover-copy">
            <div class="hp-pill-row">${slide.badges.map((b) => `<span class="hp-meta-pill">${esc(b)}</span>`).join('')}</div>
            <div class="hp-action-row">${slide.ctas
              .map((c) =>
                c.external
                  ? `<a href="${esc(c.href)}" target="_blank" rel="noopener noreferrer" class="btn ${c.primary ? 'btn-primary' : 'btn-secondary'} btn-sm">${esc(c.label)}</a>`
                  : `<a href="${esc(c.href)}" class="btn ${c.primary ? 'btn-primary' : 'btn-secondary'} btn-sm">${esc(c.label)}</a>`
              )
              .join('')}</div>
          </div>
          <aside class="hp-proof-panel" aria-label="Haul security overview">
            <div class="hp-proof-top">
              <span class="hp-proof-tag">${esc(slide.proofTag)}</span>
              <span class="hp-proof-pill">${esc(slide.proofPill)}</span>
            </div>
            <div class="hp-proof-hero">
              <strong>${esc(slide.proofHeroVal)}</strong>
              <span>${esc(slide.proofHeroDesc)}</span>
            </div>
            <div class="hp-kpis">${slide.kpis
              .map((k) => `<div class="hp-kpi-box"><b>${esc(k.val)}</b><span>${esc(k.label)}</span></div>`)
              .join('')}</div>
          </aside>
        </div>
      `;
    }

    if (slide.layout === 'cards-3') {
      return `
        <div class="hp-stack">
          <div class="hp-cards-3">${slide.cards
            .map(
              (c) => `
              <article class="hp-card tone-${c.tone || 'emerald'}">
                <span class="hp-card-kicker">${esc(c.kicker)}</span>
                <h3>${esc(c.title)}</h3>
                <p>${esc(c.body)}</p>
                ${c.code ? `<code>${esc(c.code)}</code>` : ''}
              </article>`
            )
            .join('')}</div>
          ${slide.callout ? `<div class="hp-callout"><strong>${esc(slide.callout.label)}</strong><span>${esc(slide.callout.text)}</span></div>` : ''}
        </div>
      `;
    }

    if (slide.layout === 'grid-2x2') {
      return `
        <div class="hp-stack">
          <div class="hp-grid-2x2">${slide.cards
            .map(
              (c) => `
              <article class="hp-card tone-${c.tone || 'emerald'}">
                <span class="hp-card-kicker">${esc(c.kicker)}</span>
                <h3>${esc(c.title)}</h3>
                <p>${esc(c.body)}</p>
                ${c.code ? `<code>${esc(c.code)}</code>` : ''}
              </article>`
            )
            .join('')}</div>
          <div class="hp-bounds-row">${slide.bounds
            .map((b) => `<div class="hp-bound-pill tone-${b.tone || 'emerald'}"><span>${esc(b.label)}</span><strong>${esc(b.value)}</strong></div>`)
            .join('')}</div>
        </div>
      `;
    }

    if (slide.layout === 'api-terminal') {
      return `
        <div class="hp-api-grid">
          <div class="hp-api-steps">${slide.steps
            .map(
              (s) => `
              <article class="hp-step-card">
                <span class="hp-card-kicker">${esc(s.kicker)}</span>
                <h3>${esc(s.title)}</h3>
                <p>${esc(s.body)}</p>
                <code>${esc(s.code)}</code>
              </article>`
            )
            .join('')}</div>
          <div class="hp-terminal">
            <div class="hp-term-top">
              <span class="hp-term-title">GET /health · production Fastify proxy</span>
              <button type="button" class="hp-copy-btn" data-action="copy-curl">${copiedCurl ? 'Copied ✓' : 'Copy curl'}</button>
            </div>
            <pre class="hp-term-cmd"><code>$ ${esc(slide.curlCmd)}</code></pre>
            <pre class="hp-term-json"><code>${esc(slide.sampleJson)}</code></pre>
          </div>
        </div>
      `;
    }

    if (slide.layout === 'table-proof') {
      return `
        <div class="hp-stack">
          <div class="hp-table-wrap">
            <table class="hp-table">
              <thead>
                <tr>
                  <th>Security &amp; Verification Metric</th>
                  <th>Verified Value</th>
                  <th>Enforcement Scope</th>
                </tr>
              </thead>
              <tbody>${slide.rows
                .map(
                  (r) => `
                  <tr>
                    <td><strong>${esc(r.metric)}</strong></td>
                    <td class="hp-win">${esc(r.val)}</td>
                    <td>${esc(r.scope)}</td>
                  </tr>`
                )
                .join('')}</tbody>
            </table>
          </div>
          <div class="hp-bounds-row">${slide.bounds
            .map((b) => `<div class="hp-bound-pill tone-${b.tone || 'emerald'}"><span>${esc(b.label)}</span><strong>${esc(b.value)}</strong></div>`)
            .join('')}</div>
        </div>
      `;
    }

    // roadmap
    return `
      <div class="hp-stack">
        <div class="hp-roadmap-cols">
          <div>
            <span class="hp-card-kicker">DEPLOYED TODAY</span>
            <div class="hp-roadmap-cards">${slide.shipped
              .map(
                (i) => `
                <article class="hp-card tone-${i.tone}">
                  <span class="hp-card-kicker">${esc(i.kicker)}</span>
                  <h3>${esc(i.title)}</h3>
                  <p>${esc(i.body)}</p>
                </article>`
              )
              .join('')}</div>
          </div>
          <div>
            <span class="hp-card-kicker">NEXT DISTRIBUTION</span>
            <div class="hp-roadmap-cards">${slide.nextUp
              .map(
                (i) => `
                <article class="hp-card tone-${i.tone}">
                  <span class="hp-card-kicker">${esc(i.kicker)}</span>
                  <h3>${esc(i.title)}</h3>
                  <p>${esc(i.body)}</p>
                </article>`
              )
              .join('')}</div>
          </div>
        </div>
        <div class="hp-action-row">${slide.actions
          .map((a) =>
            a.external
              ? `<a href="${esc(a.href)}" target="_blank" rel="noopener noreferrer" class="btn ${a.primary ? 'btn-primary' : 'btn-secondary'} btn-sm">${esc(a.label)}</a>`
              : `<a href="${esc(a.href)}" class="btn ${a.primary ? 'btn-primary' : 'btn-secondary'} btn-sm">${esc(a.label)}</a>`
          )
          .join('')}</div>
      </div>
    `;
  }

  function render() {
    const total = SLIDES.length;
    const active = SLIDES[activeIndex];
    const pct = Math.round(((activeIndex + 1) / total) * 100);

    const slidesHtml = SLIDES.map((slide, idx) => {
      const isAct = idx === activeIndex;
      const heading = idx === 0 ? `<h1 class="hp-heading">${slide.title}</h1>` : `<h2 class="hp-heading">${slide.title}</h2>`;
      const edgeArrows =
        viewMode === 'stage'
          ? `
          <button type="button" class="hp-edge-arrow is-prev no-print" data-action="prev" aria-label="Previous slide" ${idx === 0 ? 'disabled' : ''}>‹</button>
          <button type="button" class="hp-edge-arrow is-next no-print" data-action="next" aria-label="Next slide" ${idx === total - 1 ? 'disabled' : ''}>›</button>`
          : '';
      const inlineNav =
        viewMode === 'stage'
          ? `
          <div class="hp-inline-nav no-print">
            <button type="button" class="hp-inline-btn" data-action="prev" ${idx === 0 ? 'disabled' : ''}>← Prev</button>
            <div class="hp-inline-progress" aria-hidden="true"><div class="hp-inline-progress-fill" style="width:${pct}%"></div></div>
            <span class="hp-inline-count">${slide.number}/${String(total).padStart(2, '0')}</span>
            <button type="button" class="hp-inline-btn is-next" data-action="next" ${idx === total - 1 ? 'disabled' : ''}>Next Slide →</button>
          </div>`
          : '';

      return `
        <section id="${esc(slide.id)}" class="hp-slide-frame ${isAct ? 'is-stage-active' : ''}" aria-label="Slide ${slide.number}">
          ${edgeArrows}
          <header class="hp-slide-head">
            <div class="hp-title-group">
              <p class="hp-slide-kicker">${slide.kicker}</p>
              ${heading}
              <p class="hp-subtitle">${slide.subtitle}</p>
            </div>
            <div class="hp-counter-badge">
              <span>SLIDE</span>
              <strong>${slide.number} / ${String(total).padStart(2, '0')}</strong>
            </div>
          </header>
          <div class="hp-slide-body">${renderBody(slide)}</div>
          <footer class="hp-slide-foot">
            <span class="hp-foot-meta">HAUL · SIERA Labs · Superteam × CoinGecko Seeker Mobile</span>
            ${inlineNav}
          </footer>
        </section>
      `;
    }).join('');

    const pillsHtml =
      viewMode === 'stage'
        ? `<nav class="hp-slide-pills no-print" aria-label="Pitch deck slide index">${SLIDES.map(
            (s, i) => `
            <button type="button" class="hp-slide-pill ${i === activeIndex ? 'is-active' : ''}" data-slide-idx="${i}" ${i === activeIndex ? 'aria-current="step"' : ''}>
              <span>${s.number}</span>
              <strong>${esc(s.navLabel)}</strong>
            </button>`
          ).join('')}</nav>`
        : '';

    const notesHtml =
      viewMode === 'stage' && showNotes
        ? `<aside class="hp-notes-drawer no-print" aria-label="Speaker notes">
            <span class="hp-card-kicker">SPEAKER NOTES · SLIDE ${active.number}</span>
            <p>${esc(active.note)}</p>
          </aside>`
        : '';

    root.innerHTML = `
      <div class="hp-toolbar no-print">
        <div class="hp-left">
          <p class="hp-kicker"><span class="hp-dot"></span>PITCH DECK · 10 SLIDES</p>
          <span class="hp-spec-pill">SEEKER VAULT INBOX · 100/100 SPEC</span>
        </div>
        <div class="hp-actions">
          <div class="hp-mode-group" role="group" aria-label="Deck view mode">
            <button type="button" class="hp-mode-btn ${viewMode === 'stage' ? 'is-active' : ''}" data-mode="stage">Stage (${active.number}/10)</button>
            <button type="button" class="hp-mode-btn ${viewMode === 'all' ? 'is-active' : ''}" data-mode="all">All 10 Slides</button>
          </div>
          <button type="button" class="hp-tool-btn ${showNotes ? 'is-active' : ''}" data-action="toggle-notes" aria-pressed="${showNotes}">${showNotes ? 'Hide Notes' : 'Speaker Notes'}</button>
          <button type="button" class="hp-print-btn" data-action="print">Print / Save PDF</button>
        </div>
      </div>
      ${pillsHtml}
      <div class="${viewMode === 'all' ? 'hp-all-slides' : 'hp-stage-list'}">${slidesHtml}</div>
      ${notesHtml}
    `;
  }

  function goTo(idx) {
    activeIndex = Math.max(0, Math.min(SLIDES.length - 1, idx));
    const slide = SLIDES[activeIndex];
    if (slide && window.history && window.history.replaceState) {
      window.history.replaceState(null, '', '#' + slide.id);
    }
    render();
  }

  function syncHash() {
    const hash = window.location.hash.replace(/^#/, '');
    if (!hash) return;
    const idx = SLIDES.findIndex((s) => s.id === hash || s.number === hash);
    if (idx >= 0) activeIndex = idx;
  }

  root.addEventListener('click', (e) => {
    const btn = e.target.closest('button');
    if (!btn) return;
    const action = btn.dataset.action;
    if (btn.dataset.slideIdx !== undefined) {
      goTo(Number(btn.dataset.slideIdx));
      return;
    }
    if (btn.dataset.mode) {
      viewMode = btn.dataset.mode;
      render();
      return;
    }
    if (action === 'prev') goTo(activeIndex - 1);
    else if (action === 'next') goTo(activeIndex + 1);
    else if (action === 'toggle-notes') {
      showNotes = !showNotes;
      render();
    } else if (action === 'print') {
      window.print();
    } else if (action === 'copy-curl') {
      const apiSlide = SLIDES.find((s) => s.layout === 'api-terminal');
      if (apiSlide && navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(apiSlide.curlCmd).then(() => {
          copiedCurl = true;
          render();
          setTimeout(() => {
            copiedCurl = false;
            render();
          }, 1800);
        }).catch(() => {});
      }
    }
  });

  window.addEventListener('keydown', (e) => {
    const tag = document.activeElement && document.activeElement.tagName;
    if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;
    if (e.metaKey || e.ctrlKey || e.altKey) return;
    if ((e.key === 'ArrowRight' || e.key === 'PageDown') && viewMode === 'stage') {
      e.preventDefault();
      goTo(activeIndex + 1);
    } else if ((e.key === 'ArrowLeft' || e.key === 'PageUp') && viewMode === 'stage') {
      e.preventDefault();
      goTo(activeIndex - 1);
    } else if (e.key === 'Home') {
      e.preventDefault();
      goTo(0);
    } else if (e.key === 'End') {
      e.preventDefault();
      goTo(SLIDES.length - 1);
    } else if (e.key.toLowerCase() === 'g') {
      e.preventDefault();
      viewMode = viewMode === 'stage' ? 'all' : 'stage';
      render();
    } else if (e.key.toLowerCase() === 'n') {
      e.preventDefault();
      showNotes = !showNotes;
      render();
    }
  });

  window.addEventListener('hashchange', () => {
    syncHash();
    render();
  });

  syncHash();
  render();
})();
