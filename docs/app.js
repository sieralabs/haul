(() => {
  'use strict';

  document.documentElement.classList.add('js');

  // 1. Mobile Navigation Drawer
  const mobileToggle = document.getElementById('mobileToggle');
  const navLinks = document.getElementById('navLinks');
  if (mobileToggle && navLinks) {
    mobileToggle.addEventListener('click', () => {
      const open = navLinks.classList.toggle('open');
      mobileToggle.setAttribute('aria-expanded', String(open));
    });
    navLinks.querySelectorAll('a').forEach((link) => {
      link.addEventListener('click', () => {
        navLinks.classList.remove('open');
        mobileToggle.setAttribute('aria-expanded', 'false');
      });
    });
  }

  // 2. Interactive Seeker Phone Preview Tabs
  const tabs = document.querySelectorAll('.device-tab');
  const panels = document.querySelectorAll('.phone-panel');
  tabs.forEach((tab) => {
    tab.addEventListener('click', () => {
      const target = tab.dataset.panel;
      tabs.forEach((btn) => {
        const isActive = btn === tab;
        btn.classList.toggle('active', isActive);
        btn.setAttribute('aria-selected', String(isActive));
      });
      panels.forEach((panel) => {
        panel.classList.toggle('active', panel.id === `panel-${target}`);
      });
    });
  });

  // 3. Real Solana SPL Rent Reclaim Calculator
  // Standard SPL token account (165 bytes) rent-exempt reserve = 2,039,280 lamports (0.00203928 SOL)
  // Haul bounds burn/close batches to 12 accounts per transaction; base fee = 5,000 lamports/tx.
  const RENT_LAMPORTS_PER_ACCOUNT = 2039280;
  const BASE_FEE_LAMPORTS_PER_BATCH = 5000;
  const MAX_ACCOUNTS_PER_BATCH = 12;
  const LAMPORTS_PER_SOL = 1_000_000_000;

  const slider = document.getElementById('accountSlider');
  const accountCountEl = document.getElementById('accountCount');
  const netSolOut = document.getElementById('netSolOut');
  const grossSolOut = document.getElementById('grossSolOut');
  const feeSolOut = document.getElementById('feeSolOut');
  const batchCountOut = document.getElementById('batchCountOut');
  const presetChips = document.querySelectorAll('.preset-chip');

  function formatSol(lamports) {
    return (lamports / LAMPORTS_PER_SOL).toFixed(6);
  }

  function updateCalculator(rawCount) {
    const accounts = Math.max(1, Math.min(250, Number(rawCount) || 1));
    const batches = Math.ceil(accounts / MAX_ACCOUNTS_PER_BATCH);
    const grossLamports = accounts * RENT_LAMPORTS_PER_ACCOUNT;
    const feeLamports = batches * BASE_FEE_LAMPORTS_PER_BATCH;
    const netLamports = Math.max(0, grossLamports - feeLamports);

    if (accountCountEl) accountCountEl.textContent = String(accounts);
    if (netSolOut) netSolOut.textContent = `+${formatSol(netLamports)} SOL`;
    if (grossSolOut) grossSolOut.textContent = `${formatSol(grossLamports)} SOL`;
    if (feeSolOut) feeSolOut.textContent = `${formatSol(feeLamports)} SOL`;
    if (batchCountOut) {
      batchCountOut.textContent = `${batches} ${batches === 1 ? 'batch' : 'batches'} (≤12/tx)`;
    }

    presetChips.forEach((chip) => {
      chip.classList.toggle('active', Number(chip.dataset.accounts) === accounts);
    });
  }

  if (slider) {
    slider.addEventListener('input', (e) => updateCalculator(e.target.value));
    presetChips.forEach((chip) => {
      chip.addEventListener('click', () => {
        const count = Number(chip.dataset.accounts);
        slider.value = String(count);
        updateCalculator(count);
      });
    });
    updateCalculator(slider.value);
  }

  // 4. Copy Zero-Secret Verification Command
  const copyBtn = document.getElementById('copyVerifyBtn');
  const verifyCommand = document.getElementById('verifyCommand');
  if (copyBtn && verifyCommand) {
    copyBtn.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(verifyCommand.textContent.trim());
        const original = copyBtn.textContent;
        copyBtn.textContent = 'Copied ✓';
        setTimeout(() => {
          copyBtn.textContent = original;
        }, 1800);
      } catch {
        copyBtn.textContent = 'Select & Copy';
      }
    });
  }

  // 5. Optional Live Production Backend Health Ping (non-blocking)
  const statusText = document.getElementById('backendStatusText');
  if (statusText && typeof fetch === 'function') {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 3500);
    fetch('https://haul.sieralabs.com/health', { mode: 'cors', signal: controller.signal })
      .then((res) => {
        clearTimeout(timer);
        if (res.ok) {
          statusText.textContent = 'MAINNET PROXY ONLINE';
        }
      })
      .catch(() => {
        clearTimeout(timer);
        // Keep clean default label if CORS or offline preview blocks direct browser ping
      });
  }

  // 6. Smooth Scroll Reveal
  const revealEls = document.querySelectorAll('.reveal');
  if ('IntersectionObserver' in window) {
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add('visible');
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12, rootMargin: '0px 0px -40px 0px' },
    );
    revealEls.forEach((el) => observer.observe(el));
  } else {
    revealEls.forEach((el) => el.classList.add('visible'));
  }
})();
