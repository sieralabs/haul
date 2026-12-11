(() => {
  'use strict';

  if (typeof window === 'undefined' || !window.THREE) return;

  const prefersReduced =
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  const heroSection = document.querySelector('.hero');
  let canvas = document.getElementById('haul-webgl-bg');
  if (!canvas) {
    canvas = document.createElement('canvas');
    canvas.id = 'haul-webgl-bg';
    canvas.setAttribute('aria-hidden', 'true');
    if (heroSection) {
      heroSection.prepend(canvas);
      canvas.classList.add('in-hero');
    } else {
      document.body.prepend(canvas);
    }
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
  const getSize = () => {
    if (heroSection) {
      return {
        w: Math.max(heroSection.clientWidth, 1),
        h: Math.max(heroSection.clientHeight, 1),
      };
    }
    return {
      w: Math.max(window.innerWidth, 1),
      h: Math.max(window.innerHeight, 1),
    };
  };

  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  const initSize = getSize();
  renderer.setPixelRatio(dpr);
  renderer.setSize(initSize.w, initSize.h, false);

  const scene = new THREE.Scene();
  scene.fog = new THREE.FogExp2(0x0b1a10, 0.028);

  const camera = new THREE.PerspectiveCamera(50, initSize.w / initSize.h, 0.1, 120);
  camera.position.set(0, 1.3, 15);

  function createNodeTexture() {
    const c = document.createElement('canvas');
    c.width = 64;
    c.height = 64;
    const ctx = c.getContext('2d');
    const grad = ctx.createRadialGradient(32, 32, 0, 32, 32, 32);
    grad.addColorStop(0, 'rgba(255, 255, 255, 1)');
    grad.addColorStop(0.3, 'rgba(166, 236, 126, 0.72)');
    grad.addColorStop(0.68, 'rgba(78, 190, 70, 0.16)');
    grad.addColorStop(1, 'rgba(78, 190, 70, 0)');
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, 64, 64);
    return new THREE.CanvasTexture(c);
  }

  // 1. Calm architectural wireframe wave in forest-sage
  const waveGeo = new THREE.PlaneGeometry(58, 34, 46, 26);
  waveGeo.rotateX(-Math.PI * 0.43);
  const wavePos = waveGeo.attributes.position;
  const baseY = new Float32Array(wavePos.count);
  for (let i = 0; i < wavePos.count; i++) {
    baseY[i] = wavePos.getY(i);
  }
  const waveMat = new THREE.MeshBasicMaterial({
    color: 0x52be48,
    wireframe: true,
    transparent: true,
    opacity: 0.12,
  });
  const waveMesh = new THREE.Mesh(waveGeo, waveMat);
  waveMesh.position.set(0, -4.8, -6);
  scene.add(waveMesh);

  // 2. Dual orbital vault rings behind centered phone
  const ringGroup = new THREE.Group();
  ringGroup.position.set(0, 0.4, -5.5);

  const ringOuter = new THREE.Mesh(
    new THREE.TorusGeometry(6.2, 0.024, 12, 120),
    new THREE.MeshBasicMaterial({
      color: 0x8ae065,
      transparent: true,
      opacity: 0.2,
    }),
  );
  ringOuter.rotation.x = Math.PI * 0.38;
  ringOuter.rotation.y = Math.PI * 0.12;
  ringGroup.add(ringOuter);

  const ringInner = new THREE.Mesh(
    new THREE.TorusGeometry(4.3, 0.016, 10, 96),
    new THREE.MeshBasicMaterial({
      color: 0xd9f99d,
      transparent: true,
      opacity: 0.14,
    }),
  );
  ringInner.rotation.x = -Math.PI * 0.3;
  ringInner.rotation.z = Math.PI * 0.22;
  ringGroup.add(ringInner);
  scene.add(ringGroup);

  // 3. Soft sage + ivory depth particles
  const PARTICLE_COUNT = 220;
  const pGeo = new THREE.BufferGeometry();
  const pPositions = new Float32Array(PARTICLE_COUNT * 3);
  const pColors = new Float32Array(PARTICLE_COUNT * 3);
  const cSage = new THREE.Color(0x52be48);
  const cPistachio = new THREE.Color(0xa6ec7e);
  const cIvory = new THREE.Color(0xf1f5f9);

  for (let i = 0; i < PARTICLE_COUNT; i++) {
    const i3 = i * 3;
    pPositions[i3] = (Math.random() - 0.5) * 44;
    pPositions[i3 + 1] = (Math.random() - 0.5) * 26;
    pPositions[i3 + 2] = (Math.random() - 0.5) * 24 - 3;
    const tone = i % 5 === 0 ? cIvory : i % 2 === 0 ? cPistachio : cSage;
    pColors[i3] = tone.r;
    pColors[i3 + 1] = tone.g;
    pColors[i3 + 2] = tone.b;
  }
  pGeo.setAttribute('position', new THREE.BufferAttribute(pPositions, 3));
  pGeo.setAttribute('color', new THREE.BufferAttribute(pColors, 3));

  const pMat = new THREE.PointsMaterial({
    size: 0.25,
    map: createNodeTexture(),
    vertexColors: true,
    transparent: true,
    opacity: 0.65,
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
    const sz = getSize();
    camera.aspect = sz.w / sz.h;
    camera.updateProjectionMatrix();
    renderer.setSize(sz.w, sz.h, false);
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

    for (let i = 0; i < wavePos.count; i++) {
      const x = wavePos.getX(i);
      const z = wavePos.getZ(i);
      const ripple =
        Math.sin(x * 0.24 + elapsed * 0.55) * 0.34 +
        Math.cos(z * 0.32 + elapsed * 0.42) * 0.26;
      wavePos.setY(i, baseY[i] + ripple);
    }
    wavePos.needsUpdate = true;

    camera.position.x = curX * 1.1;
    camera.position.y = 1.3 - curY * 0.6 - scrollProgress * 1.2;
    camera.position.z = 15 - scrollProgress * 2.8;
    camera.lookAt(0, -scrollProgress * 0.9, -4);

    ringGroup.rotation.y = elapsed * 0.07 + curX * 0.24;
    ringGroup.rotation.x = curY * 0.14 + scrollProgress * 0.4;
    ringOuter.rotation.z = elapsed * 0.045;
    ringInner.rotation.y = -elapsed * 0.065;

    particles.rotation.y = elapsed * 0.02 + curX * 0.07;
    particles.rotation.x = curY * 0.045 + scrollProgress * 0.16;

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
