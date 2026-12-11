(() => {
  'use strict';

  if (typeof window === 'undefined' || !window.THREE) return;

  const prefersReduced =
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  let canvas = document.getElementById('haul-webgl-bg');
  if (!canvas) {
    canvas = document.createElement('canvas');
    canvas.id = 'haul-webgl-bg';
    canvas.setAttribute('aria-hidden', 'true');
    document.body.prepend(canvas);
  }

  let renderer;
  try {
    renderer = new window.THREE.WebGLRenderer({
      canvas,
      alpha: true,
      antialias: true,
      powerPreference: 'high-performance',
    });
  } catch {
    return;
  }

  const THREE = window.THREE;
  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  renderer.setPixelRatio(dpr);
  renderer.setSize(window.innerWidth, window.innerHeight);

  const scene = new THREE.Scene();
  scene.fog = new THREE.FogExp2(0x070b12, 0.032);

  const camera = new THREE.PerspectiveCamera(
    52,
    window.innerWidth / Math.max(window.innerHeight, 1),
    0.1,
    120,
  );
  camera.position.set(0, 1.4, 15);

  // Soft circular glow texture for points
  function createNodeTexture() {
    const c = document.createElement('canvas');
    c.width = 64;
    c.height = 64;
    const ctx = c.getContext('2d');
    const grad = ctx.createRadialGradient(32, 32, 0, 32, 32, 32);
    grad.addColorStop(0, 'rgba(255, 255, 255, 1)');
    grad.addColorStop(0.28, 'rgba(147, 197, 253, 0.72)');
    grad.addColorStop(0.65, 'rgba(59, 130, 246, 0.18)');
    grad.addColorStop(1, 'rgba(59, 130, 246, 0)');
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, 64, 64);
    const tex = new THREE.CanvasTexture(c);
    return tex;
  }

  // 1. Subtle architectural banking wave terrain
  const waveGeo = new THREE.PlaneGeometry(58, 34, 48, 28);
  waveGeo.rotateX(-Math.PI * 0.43);
  const wavePos = waveGeo.attributes.position;
  const baseY = new Float32Array(wavePos.count);
  for (let i = 0; i < wavePos.count; i++) {
    baseY[i] = wavePos.getY(i);
  }
  const waveMat = new THREE.MeshBasicMaterial({
    color: 0x3b82f6,
    wireframe: true,
    transparent: true,
    opacity: 0.13,
  });
  const waveMesh = new THREE.Mesh(waveGeo, waveMat);
  waveMesh.position.set(0, -4.8, -6);
  scene.add(waveMesh);

  // 2. Dual vault gyro rings behind the hero showcase
  const ringGroup = new THREE.Group();
  ringGroup.position.set(0, 0.5, -5.5);

  const ringOuter = new THREE.Mesh(
    new THREE.TorusGeometry(6.2, 0.025, 12, 120),
    new THREE.MeshBasicMaterial({
      color: 0x60a5fa,
      transparent: true,
      opacity: 0.22,
    }),
  );
  ringOuter.rotation.x = Math.PI * 0.38;
  ringOuter.rotation.y = Math.PI * 0.12;
  ringGroup.add(ringOuter);

  const ringInner = new THREE.Mesh(
    new THREE.TorusGeometry(4.4, 0.018, 10, 96),
    new THREE.MeshBasicMaterial({
      color: 0x94a3b8,
      transparent: true,
      opacity: 0.16,
    }),
  );
  ringInner.rotation.x = -Math.PI * 0.3;
  ringInner.rotation.z = Math.PI * 0.22;
  ringGroup.add(ringInner);
  scene.add(ringGroup);

  // 3. Multi-depth parallax particle field
  const PARTICLE_COUNT = 260;
  const pGeo = new THREE.BufferGeometry();
  const pPositions = new Float32Array(PARTICLE_COUNT * 3);
  const pColors = new Float32Array(PARTICLE_COUNT * 3);
  const cSapphire = new THREE.Color(0x3b82f6);
  const cIce = new THREE.Color(0x93c5fd);
  const cPlatinum = new THREE.Color(0xe2e8f0);

  for (let i = 0; i < PARTICLE_COUNT; i++) {
    const i3 = i * 3;
    pPositions[i3] = (Math.random() - 0.5) * 44;
    pPositions[i3 + 1] = (Math.random() - 0.5) * 26;
    pPositions[i3 + 2] = (Math.random() - 0.5) * 26 - 3;
    const tone = i % 5 === 0 ? cPlatinum : i % 2 === 0 ? cIce : cSapphire;
    pColors[i3] = tone.r;
    pColors[i3 + 1] = tone.g;
    pColors[i3 + 2] = tone.b;
  }
  pGeo.setAttribute('position', new THREE.BufferAttribute(pPositions, 3));
  pGeo.setAttribute('color', new THREE.BufferAttribute(pColors, 3));

  const pMat = new THREE.PointsMaterial({
    size: 0.26,
    map: createNodeTexture(),
    vertexColors: true,
    transparent: true,
    opacity: 0.72,
    depthWrite: false,
    blending: THREE.AdditiveBlending,
  });
  const particles = new THREE.Points(pGeo, pMat);
  scene.add(particles);

  let targetX = 0;
  let targetY = 0;
  let curX = 0;
  let curY = 0;
  let targetScroll = window.scrollY || 0;
  let curScroll = targetScroll;

  window.addEventListener(
    'pointermove',
    (e) => {
      targetX = (e.clientX / Math.max(window.innerWidth, 1) - 0.5) * 2;
      targetY = (e.clientY / Math.max(window.innerHeight, 1) - 0.5) * 2;
    },
    { passive: true },
  );

  window.addEventListener(
    'scroll',
    () => {
      targetScroll = window.scrollY || 0;
    },
    { passive: true },
  );

  window.addEventListener('resize', () => {
    const w = window.innerWidth;
    const h = Math.max(window.innerHeight, 1);
    camera.aspect = w / h;
    camera.updateProjectionMatrix();
    renderer.setSize(w, h);
  });

  const clock = new THREE.Clock();

  function renderFrame(elapsed) {
    curX += (targetX - curX) * 0.045;
    curY += (targetY - curY) * 0.045;
    curScroll += (targetScroll - curScroll) * 0.06;

    const maxDoc = Math.max(
      document.documentElement.scrollHeight - window.innerHeight,
      1,
    );
    const scrollProgress = Math.min(Math.max(curScroll / maxDoc, 0), 1);

    // Subtle ocean-like algorithmic wave across horizon mesh
    for (let i = 0; i < wavePos.count; i++) {
      const x = wavePos.getX(i);
      const z = wavePos.getZ(i);
      const ripple =
        Math.sin(x * 0.24 + elapsed * 0.55) * 0.36 +
        Math.cos(z * 0.32 + elapsed * 0.42) * 0.28;
      wavePos.setY(i, baseY[i] + ripple);
    }
    wavePos.needsUpdate = true;

    // Gentle parallax motion
    camera.position.x = curX * 1.15;
    camera.position.y = 1.4 - curY * 0.65 - scrollProgress * 1.4;
    camera.position.z = 15 - scrollProgress * 3.8;
    camera.lookAt(0, -scrollProgress * 1.2, -4);

    ringGroup.rotation.y = elapsed * 0.08 + curX * 0.25;
    ringGroup.rotation.x = curY * 0.16 + scrollProgress * 0.45;
    ringOuter.rotation.z = elapsed * 0.05;
    ringInner.rotation.y = -elapsed * 0.07;

    particles.rotation.y = elapsed * 0.022 + curX * 0.08;
    particles.rotation.x = curY * 0.05 + scrollProgress * 0.18;

    renderer.render(scene, camera);
  }

  if (prefersReduced) {
    renderFrame(0);
    return;
  }

  let rafId = 0;
  function animate() {
    rafId = window.requestAnimationFrame(animate);
    renderFrame(clock.getElapsedTime());
  }
  animate();

  document.addEventListener('visibilitychange', () => {
    if (document.hidden && rafId) {
      window.cancelAnimationFrame(rafId);
      rafId = 0;
    } else if (!document.hidden && !rafId) {
      clock.getDelta();
      animate();
    }
  });
})();
