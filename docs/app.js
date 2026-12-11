(() => {
  'use strict';

  document.documentElement.classList.add('js');

  const prefersReduced =
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches;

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

  // 2. Navbar Scroll State & Adaptive Light/Dark Section Contrast + Progress Hairline
  const navbar = document.querySelector('.navbar');
  const heroSection = document.querySelector('.hero');
  const scrollProgressEl = document.getElementById('scrollProgress');
  function updateNavChrome() {
    const y = window.scrollY || 0;
    if (navbar) {
      navbar.classList.toggle('scrolled', y > 18);
      if (heroSection) {
        const heroBottom = heroSection.offsetTop + heroSection.offsetHeight;
        navbar.classList.toggle('on-light', y > heroBottom - 90);
      } else {
        navbar.classList.remove('on-light');
      }
    }
    if (scrollProgressEl) {
      const maxDoc = Math.max(
        document.documentElement.scrollHeight - window.innerHeight,
        1,
      );
      const pct = Math.min(100, Math.max(0, (y / maxDoc) * 100));
      scrollProgressEl.style.width = `${pct.toFixed(2)}%`;
    }
  }
  window.addEventListener('scroll', updateNavChrome, { passive: true });
  updateNavChrome();

  // 3. Interactive Seeker Phone Preview Tabs (with live video play/pause sync)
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
        const active = panel.id === `panel-${target}`;
        panel.classList.toggle('active', active);
        const vid = panel.querySelector('video');
        if (vid) {
          if (active) {
            try { vid.currentTime = 0; } catch {}
            const p = vid.play();
            if (p && typeof p.catch === 'function') p.catch(() => {});
          } else {
            vid.pause();
          }
        }
      });
    });
  });

  // 4. Real Solana SPL Rent Reclaim Calculator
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

  // 5. Copy Zero-Secret Verification Command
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

  // 6. Optional Live Production Backend Health Ping (non-blocking)
  const statusText = document.getElementById('backendStatusText');
  if (statusText && typeof fetch === 'function') {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 3500);
    fetch('https://haul.sieralabs.com/health', { mode: 'cors', signal: controller.signal })
      .then((res) => {
        clearTimeout(timer);
        if (res.ok) {
          statusText.textContent = 'MAINNET LIVE';
        }
      })
      .catch(() => {
        clearTimeout(timer);
      });
  }

  // 7. Smooth Scroll Reveal & Stagger (resilient to fast jumps & deep anchors)
  const revealEls = Array.from(document.querySelectorAll('.reveal'));
  function revealVisibleInViewport() {
    const thresholdY = Math.max(window.innerHeight, 1) * 0.98;
    for (const el of revealEls) {
      if (!el.classList.contains('visible') && el.getBoundingClientRect().top <= thresholdY) {
        el.classList.add('visible');
      }
    }
  }
  if (!prefersReduced && 'IntersectionObserver' in window) {
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add('visible');
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.01, rootMargin: '120px 0px 120px 0px' },
    );
    revealEls.forEach((el) => observer.observe(el));
    window.addEventListener('scroll', revealVisibleInViewport, { passive: true });
    revealVisibleInViewport();
  } else {
    revealEls.forEach((el) => el.classList.add('visible'));
  }

  // 8. Smooth GPU-Accelerated Scroll + Pointer Parallax (Desktop >= 1020px)
  const parallaxEls = Array.from(document.querySelectorAll('[data-parallax]'));
  if (!prefersReduced && parallaxEls.length > 0) {
    let mouseX = 0;
    let mouseY = 0;
    let curMX = 0;
    let curMY = 0;

    window.addEventListener(
      'pointermove',
      (e) => {
        mouseX = (e.clientX / Math.max(window.innerWidth, 1) - 0.5) * 2;
        mouseY = (e.clientY / Math.max(window.innerHeight, 1) - 0.5) * 2;
      },
      { passive: true },
    );

    const tickParallax = () => {
      curMX += (mouseX - curMX) * 0.06;
      curMY += (mouseY - curMY) * 0.06;

      const isDesktop = window.innerWidth >= 1020;
      const vh = Math.max(window.innerHeight, 1);

      for (const el of parallaxEls) {
        if (!isDesktop) {
          el.style.transform = '';
          continue;
        }
        const speed = Number(el.dataset.parallax || 0);
        const tilt = Number(el.dataset.parallaxTilt || 0);
        const rect = el.getBoundingClientRect();
        const centerOffset = rect.top + rect.height * 0.5 - vh * 0.5;
        const clampedOffset = Math.max(-vh, Math.min(vh, centerOffset));
        const shiftY = clampedOffset * speed;
        const shiftX = curMX * tilt * 14;
        const shiftPointerY = curMY * tilt * 10;
        el.style.transform = `translate3d(${shiftX.toFixed(2)}px, ${(shiftY + shiftPointerY).toFixed(2)}px, 0)`;
      }
      window.requestAnimationFrame(tickParallax);
    };
    window.requestAnimationFrame(tickParallax);
  }
  // 9. Interactive FAQ Accordion
  const faqItems = document.querySelectorAll('.faq-item');
  faqItems.forEach((item) => {
    const trigger = item.querySelector('.faq-trigger');
    if (!trigger) return;
    trigger.addEventListener('click', () => {
      const willOpen = !item.classList.contains('open');
      faqItems.forEach((other) => {
        other.classList.remove('open');
        const otherBtn = other.querySelector('.faq-trigger');
        if (otherBtn) otherBtn.setAttribute('aria-expanded', 'false');
      });
      item.classList.toggle('open', willOpen);
      trigger.setAttribute('aria-expanded', String(willOpen));
    });
  });
})();
