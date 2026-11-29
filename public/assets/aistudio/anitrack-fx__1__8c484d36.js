/* Aniriftia FX — load with <script src="anitrack-fx.js"></script> before the module script.
   API: window.AniFX = { welcome, rankChange, watchRank, levelUp, loginScene, shake, valid, countUp, fill } */
(() => {
  'use strict';
  const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const wait = ms => new Promise(r => setTimeout(r, reduce ? Math.min(ms, 60) : ms));
  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const safeColor = c => (/^#[0-9a-f]{3,8}$/i.test(c || '') ? c : '#a78bfa');

  /* ---------------- CSS ---------------- */
  const css = `
  .header{-webkit-backdrop-filter:blur(18px)}
  .card-status.on_hold{background:rgba(251,191,36,.9);color:#0b0b12}
  .rank-badge{position:relative;overflow:hidden}
  .rank-badge::after{content:'';position:absolute;inset:0;background:linear-gradient(110deg,transparent 35%,rgba(255,255,255,.35) 50%,transparent 65%);transform:translateX(-120%)}
  .rank-badge:hover::after{transform:translateX(120%);transition:transform .8s}
  :focus-visible{outline:2px solid var(--accent);outline-offset:2px}
  @supports not (background:color-mix(in srgb,red,blue)){.rank-badge{background:var(--surface-2);border-color:var(--rank-color)}}
  .fx-lvl{position:fixed;left:50%;bottom:calc(24px + env(safe-area-inset-bottom,0px));z-index:1002;padding:10px 20px;border-radius:999px;font-weight:800;color:#0b0b12;background:linear-gradient(135deg,var(--accent),var(--accent-2));box-shadow:0 12px 30px -10px rgba(167,139,250,.9);pointer-events:none;animation:fxLvl 2.2s both}

  .fx-layer{position:fixed;inset:0;z-index:1000;display:grid;place-items:center;background:rgba(7,7,12,.92);-webkit-backdrop-filter:blur(14px);backdrop-filter:blur(14px);opacity:0;transition:opacity .35s;cursor:pointer}
  .fx-layer.in{opacity:1}
  .fx-stage{text-align:center;padding:24px;max-width:92vw}
  .fx-sub{font-size:14px;font-weight:600;color:var(--muted);margin-bottom:10px;animation:fxUp .6s .25s both}
  .fx-name{font-size:clamp(26px,7vw,44px);font-weight:800;letter-spacing:-1px;min-height:1.2em;overflow-wrap:anywhere}
  .fx-name::after{content:'';display:inline-block;width:3px;height:.9em;margin-left:4px;vertical-align:-.1em;background:var(--accent);animation:fxBlink .8s steps(1) infinite}
  .fx-mark{position:relative;width:72px;height:72px;margin:0 auto 20px;border-radius:22px;display:grid;place-items:center;color:#0b0b12;background:linear-gradient(135deg,var(--accent),var(--accent-2));animation:fxPop .7s cubic-bezier(.2,1.4,.4,1) both}
  .fx-mark svg{width:32px;height:32px}
  .fx-mark::before{content:'';position:absolute;inset:0;border-radius:inherit;border:2px solid var(--accent);animation:fxRing 1.4s .3s ease-out both}
  .fx-swap{display:grid;place-items:center;margin-top:6px}
  .fx-swap>*{grid-area:1/1}
  .fx-old{animation:fxOut .7s .5s ease-in forwards}
  .fx-new{opacity:0;animation:fxIn .8s 1.1s cubic-bezier(.2,1.5,.4,1) forwards}
  .fx-glow{width:220px;height:220px;border-radius:50%;opacity:0;background:radial-gradient(circle,var(--rank-color),transparent 65%);animation:fxGlow 1.4s 1.1s ease-out forwards}
  .fx-confetti{position:fixed;inset:0;z-index:1001;pointer-events:none}

  /* mascot logo (falls back to the play icon if mascot.webp is missing) */
  .fx-mascot{background:none!important;box-shadow:none!important}
  .fx-mascot::before{display:none}
  .fx-mascot svg{display:none}
  .fx-mascot img{display:block;height:100%;width:auto;max-width:none;filter:drop-shadow(0 8px 22px rgba(167,139,250,.55));animation:fxFloat 3.2s ease-in-out infinite}
  .fx-mark.fx-mascot{width:112px;height:112px}
  .logo-mark.fx-mascot{width:38px;height:38px}
  .logo-mark.fx-mascot img{animation:none;filter:drop-shadow(0 3px 8px rgba(167,139,250,.5))}
  .logo:hover .logo-mark.fx-mascot img{animation:fxWiggle .6s}

  /* login scene */
  .login-gate.lg-hero{position:fixed;inset:0;z-index:60;min-height:0;padding:0;gap:0;overflow:hidden;justify-content:flex-end;background:#07070c}
  .lg-hero>*{animation:none}
  .lg-par{position:absolute;inset:0;transform:translate(var(--tx,0px),var(--ty,0px));transition:transform .5s ease-out;animation:lgReveal 1.5s .1s cubic-bezier(.2,.7,.2,1) both}
  .lg-par::after{content:'';position:absolute;inset:0;pointer-events:none;mix-blend-mode:overlay;background:linear-gradient(105deg,transparent 40%,rgba(255,255,255,.7) 50%,transparent 60%);transform:translateX(-100%);animation:lgSweep 6s 2.4s infinite}
  .lg-blur{display:none;position:absolute;inset:-10%;width:120%;height:120%;object-fit:cover;filter:blur(60px) saturate(1.3) brightness(.45)}
  .lg-bg{position:absolute;inset:-4%;width:108%;height:108%;object-fit:cover;object-position:50% 38%;opacity:0;transform:scale(1.12);transition:opacity 1s,transform 2.4s cubic-bezier(.2,.7,.2,1)}
  .lg-bg.ready{opacity:1;transform:scale(1.04);animation:lgDrift 22s ease-in-out 2.4s infinite alternate}
  .lg-shade{position:absolute;inset:0;background:linear-gradient(to top,rgba(7,7,12,.97) 0%,rgba(7,7,12,.8) 28%,rgba(7,7,12,0) 60%)}
  #lgSparks{position:absolute;inset:0;width:100%;height:100%;pointer-events:none}
  .lg-content{position:relative;z-index:2;width:min(460px,100%);margin:0 auto;padding:0 24px calc(36px + env(safe-area-inset-bottom,0px));display:flex;flex-direction:column;align-items:center;text-align:center;gap:14px}
  .lg-content>*{animation:fade .7s both}
  .lg-content>.fx-mark{animation:fxPop .7s cubic-bezier(.2,1.4,.4,1) both;margin:0}
  .lg-content>:nth-child(2){animation-delay:.15s}.lg-content>:nth-child(3){animation-delay:.3s}
  .lg-content>:nth-child(5){animation-delay:.6s}
  .lg-btn{width:100%;max-width:340px;height:54px;font-size:15.5px;animation:fade .7s .45s both,lgGlow 2.6s 1.4s ease-in-out infinite}
  .lg-btn::after{content:'';position:absolute;inset:0;pointer-events:none;background:linear-gradient(110deg,transparent 35%,rgba(255,255,255,.45) 50%,transparent 65%);transform:translateX(-120%);animation:lgShine 3.4s 2s infinite}
  .lg-note{font-size:12px;color:var(--muted)}
  @media(min-width:900px){
    .login-gate.lg-hero{justify-content:center}
    .lg-blur{display:block}
    .lg-par{inset:auto;right:max(6vw,32px);top:50%;height:min(90vh,960px);aspect-ratio:941/1672;border-radius:15%/8.6%;overflow:hidden;
      box-shadow:0 40px 120px -30px rgba(167,139,250,.6),0 0 0 1px rgba(255,255,255,.12);
      transform:translateY(-50%) perspective(1100px) rotateY(var(--ry,0deg)) rotateX(var(--rx,0deg))}
    .lg-bg{inset:0;width:100%;height:100%}
    .lg-shade{display:none}
    .lg-content{margin:0 0 0 max(6vw,40px);align-items:flex-start;text-align:left;padding-bottom:0}
  }

  /* button ripple + scroll reveal */
  .btn{position:relative;overflow:hidden}
  .fx-rip{position:absolute;border-radius:50%;background:rgba(255,255,255,.35);transform:scale(0);animation:fxRip .6s ease-out;pointer-events:none}
  [data-rv]:not(.in){opacity:0}
  [data-rv].in{animation:rvIn .55s cubic-bezier(.2,.7,.2,1) backwards}
  .same-route [data-rv]:not(.in){opacity:1}
  .same-route [data-rv].in{animation:none}

  .fx-shake{animation:fxShake .45s}
  .fx-ok{animation:fxOk .9s}
  input[aria-invalid="true"]{border-color:var(--danger)!important}

  @keyframes fxUp{from{opacity:0;transform:translateY(10px)}to{opacity:1;transform:none}}
  @keyframes fxPop{from{opacity:0;transform:scale(.4) rotate(-12deg)}to{opacity:1;transform:none}}
  @keyframes fxRing{from{opacity:.8;transform:scale(1)}to{opacity:0;transform:scale(2.2)}}
  @keyframes fxBlink{50%{opacity:0}}
  @keyframes fxOut{to{opacity:0;transform:scale(.6) translateY(8px);filter:blur(4px)}}
  @keyframes fxIn{from{opacity:0;transform:scale(.3)}to{opacity:1;transform:scale(1.25)}}
  @keyframes fxGlow{0%{opacity:0;transform:scale(.3)}40%{opacity:.7}100%{opacity:0;transform:scale(1.6)}}
  @keyframes fxShake{20%,60%{transform:translateX(-7px)}40%,80%{transform:translateX(7px)}}
  @keyframes fxOk{0%{box-shadow:0 0 0 0 rgba(110,231,183,.7)}100%{box-shadow:0 0 0 12px rgba(110,231,183,0)}}
  @keyframes fxLvl{0%{opacity:0;transform:translate(-50%,30px)}15%{opacity:1;transform:translate(-50%,0)}85%{opacity:1;transform:translate(-50%,0)}100%{opacity:0;transform:translate(-50%,-10px)}}
  @keyframes fxFloat{0%,100%{transform:translateY(0)}50%{transform:translateY(-8px)}}
  @keyframes fxWiggle{25%{transform:rotate(-8deg) scale(1.08)}60%{transform:rotate(6deg) scale(1.08)}}
  @keyframes fxRip{to{transform:scale(1);opacity:0}}
  @keyframes rvIn{from{opacity:0;transform:translateY(16px)}}
  @keyframes lgReveal{from{clip-path:circle(0% at 50% 65%)}to{clip-path:circle(150% at 50% 65%)}}
  @keyframes lgSweep{0%,60%{transform:translateX(-100%)}100%{transform:translateX(100%)}}
  @keyframes lgDrift{to{transform:scale(1.1) translateY(-1.5%)}}
  @keyframes lgGlow{0%,100%{box-shadow:0 10px 28px -12px rgba(167,139,250,.9)}50%{box-shadow:0 12px 44px -8px rgba(244,114,182,.95)}}
  @keyframes lgShine{0%,55%{transform:translateX(-120%)}100%{transform:translateX(120%)}}

  @media (prefers-reduced-motion:reduce){
    .fx-layer *,.fx-layer,.fx-shake,.fx-ok,.fx-lvl{animation-duration:.01ms!important;animation-delay:0s!important;transition-duration:.01ms!important}
    .fx-new{opacity:1}.fx-old{display:none}
    .fx-mascot img,.lg-bg,.lg-bg.ready,.lg-btn,.lg-btn::after,.lg-par,.lg-par::after{animation:none!important}
    .lg-bg{transition:opacity .3s}
  }`;
  const style = document.createElement('style');
  style.textContent = css;
  document.head.appendChild(style);

  /* ---------------- helpers ---------------- */
  function layer(html, ms) {
    const el = document.createElement('div');
    el.className = 'fx-layer';
    el.setAttribute('role', 'status');
    el.innerHTML = `<div class="fx-stage">${html}</div>`;
    document.body.appendChild(el);
    requestAnimationFrame(() => el.classList.add('in'));
    const close = () => { el.classList.remove('in'); setTimeout(() => el.remove(), 350); };
    el.addEventListener('click', close);
    if (ms) setTimeout(close, ms);
    return { el, close };
  }

  function confetti(color) {
    const c = document.createElement('canvas');
    c.className = 'fx-confetti';
    c.width = innerWidth; c.height = innerHeight;
    document.body.appendChild(c);
    const g = c.getContext('2d');
    const cols = [color, '#a78bfa', '#f472b6', '#fbbf24'];
    const ps = Array.from({ length: 80 }, () => ({
      x: c.width / 2, y: c.height / 2,
      vx: (Math.random() - .5) * 14, vy: Math.random() * -13 - 2,
      s: 4 + Math.random() * 5, r: Math.random() * 6, c: cols[(Math.random() * cols.length) | 0]
    }));
    let t = 0;
    (function tick() {
      g.clearRect(0, 0, c.width, c.height);
      for (const p of ps) {
        p.vy += .35; p.x += p.vx; p.y += p.vy; p.r += .2;
        g.save(); g.translate(p.x, p.y); g.rotate(p.r);
        g.fillStyle = p.c; g.fillRect(-p.s / 2, -p.s / 2, p.s, p.s * .6);
        g.restore();
      }
      if (++t < 110) requestAnimationFrame(tick); else c.remove();
    })();
  }

  /* ---------------- public API ---------------- */

  // After login / sign-up success: AniFX.welcome(name, {firstTime})
  async function welcome(name, opts = {}) {
    const { el } = layer(
      `<div class="fx-mark fx-mascot"><img src="mascot.webp" alt="" onerror="this.parentNode.classList.remove('fx-mascot');this.remove()"/><svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M8 5v14l11-7z"/></svg></div>
       <p class="fx-sub">${opts.firstTime ? 'Welcome to ' + (window.APP_NAME || 'Aniriftia') : 'Welcome back'}</p>
       <h2 class="fx-name"></h2>`, reduce ? 1200 : 2800);
    const out = el.querySelector('.fx-name');
    await wait(500);
    for (const ch of String(name || '').slice(0, 24)) { out.textContent += ch; await wait(45); }
  }

  // Rank change celebration. from / to = { id, name, emoji, color, level }
  function rankChange(from, to) {
    if (!to) return;
    const badge = r => `<span class="rank-badge" style="--rank-color:${safeColor(r.color)};--sz:46px;--fs:15px">
      <span class="rank-emoji">${esc(r.emoji || '🏅')}</span><span class="rank-text">${esc(r.name)}</span></span>`;
    const up = !from || (to.level ?? 0) >= (from.level ?? 0);
    layer(
      `<p class="fx-sub">${up ? 'Rank up' : 'Rank changed'}</p>
       <div class="fx-swap" style="--rank-color:${safeColor(to.color)}">
         <div class="fx-glow"></div>
         <div class="fx-old">${from ? badge(from) : ''}</div>
         <div class="fx-new">${badge(to)}</div>
       </div>`, 4200);
    if (up && !reduce) setTimeout(() => confetti(safeColor(to.color)), 1100);
  }

  // Call whenever the rank is recomputed. Fires only when it differs from the last seen rank.
  function watchRank(uid, rank) {
    if (!uid || !rank || typeof rank.level !== 'number') return;
    const key = 'anitrack:rank:' + uid;
    let prev = null;
    try { prev = JSON.parse(localStorage.getItem(key) || 'null'); } catch (e) { /* storage unavailable */ }
    try {
      localStorage.setItem(key, JSON.stringify({ id: rank.id, name: rank.name, emoji: rank.emoji, color: rank.color, level: rank.level }));
    } catch (e) { /* ignore */ }
    if (prev && prev.id !== rank.id) rankChange(prev, rank);
  }

  function levelUp(level) {
    const t = document.createElement('div');
    t.className = 'fx-lvl';
    t.setAttribute('role', 'status');
    t.textContent = 'Level ' + level;
    document.body.appendChild(t);
    setTimeout(() => t.remove(), 2300);
  }

  function shake(el) { el.classList.remove('fx-shake'); void el.offsetWidth; el.classList.add('fx-shake'); el.setAttribute('aria-invalid', 'true'); }
  function valid(el) { el.removeAttribute('aria-invalid'); el.classList.remove('fx-ok'); void el.offsetWidth; el.classList.add('fx-ok'); }

  function countUp(el, to, ms = 900) {
    const from = +String(el.textContent).replace(/\D/g, '') || 0;
    if (reduce || from === to) { el.textContent = to.toLocaleString(); return; }
    const t0 = performance.now();
    (function f(t) {
      const k = Math.min(1, (t - t0) / ms);
      el.textContent = Math.round(from + (to - from) * (1 - Math.pow(1 - k, 3))).toLocaleString();
      if (k < 1) requestAnimationFrame(f);
    })(t0);
  }
  function fill(el, pct) {
    el.style.width = '0';
    requestAnimationFrame(() => requestAnimationFrame(() => { el.style.width = Math.max(0, Math.min(100, pct)) + '%'; }));
  }

  // Login screen: parallax/tilt + falling feathers and rising sparks. Call right after the gate HTML is in the DOM.
  function loginScene() {
    const root = document.querySelector('.lg-hero');
    if (!root) return;
    const par = root.querySelector('.lg-par');
    const onMove = e => {
      const x = e.clientX / innerWidth - .5, y = e.clientY / innerHeight - .5;
      par.style.setProperty('--tx', (-x * 16).toFixed(1) + 'px'); par.style.setProperty('--ty', (-y * 12).toFixed(1) + 'px');
      par.style.setProperty('--ry', (x * 8).toFixed(2) + 'deg'); par.style.setProperty('--rx', (-y * 6).toFixed(2) + 'deg');
    };
    if (!reduce && matchMedia('(hover:hover)').matches) addEventListener('pointermove', onMove, { passive: true });

    const cv = root.querySelector('#lgSparks');
    const g = cv && cv.getContext('2d');
    let W = 0, H = 0;
    const dpr = Math.min(devicePixelRatio || 1, 2);
    const size = () => {
      if (!cv) return;
      W = cv.clientWidth; H = cv.clientHeight;
      cv.width = W * dpr; cv.height = H * dpr; g.setTransform(dpr, 0, 0, dpr, 0, 0);
    };
    size(); addEventListener('resize', size);
    const cols = ['#67e8f9', '#f472b6', '#fbbf24', '#a78bfa'];
    const mk = init => {
      const f = Math.random() < .4;                      // feather (falls) or spark (rises)
      return f
        ? { f, x: Math.random() * W, y: init ? Math.random() * H : -20, r: 3 + Math.random() * 3,
            vy: .5 + Math.random() * .9, t: Math.random() * 6, rot: Math.random() * 6, vr: (Math.random() - .5) * .03, a: .85 }
        : { f, x: Math.random() * W, y: init ? Math.random() * H : H + 10, r: 1 + Math.random() * 2.2,
            vx: .25 + Math.random() * .5, vy: -(.5 + Math.random() * 1.1), a: .3 + Math.random() * .6,
            c: cols[(Math.random() * cols.length) | 0] };
    };
    const ps = cv && !reduce ? Array.from({ length: W < 600 ? 28 : 46 }, () => mk(true)) : [];
    (function tick() {
      if (!root.isConnected) {                            // gate was replaced after login: clean up
        removeEventListener('pointermove', onMove); removeEventListener('resize', size); return;
      }
      if (g && ps.length && !document.hidden) {
        g.clearRect(0, 0, W, H);
        for (const p of ps) {
          if (p.f) { p.t += .02; p.x += Math.sin(p.t) * .7; p.y += p.vy; p.rot += p.vr + Math.cos(p.t) * .01; }
          else { p.x += p.vx; p.y += p.vy; }
          if (p.y < -30 || p.y > H + 30 || p.x > W + 20) Object.assign(p, mk(false));
          g.globalAlpha = p.a;
          if (p.f) {
            g.globalCompositeOperation = 'source-over'; g.shadowBlur = 0;
            g.save(); g.translate(p.x, p.y); g.rotate(p.rot);
            g.beginPath(); g.ellipse(0, 0, p.r * 2.6, p.r * .9, 0, 0, 6.283);
            g.fillStyle = '#f4f0ff'; g.fill(); g.strokeStyle = 'rgba(90,70,170,.45)'; g.lineWidth = 1; g.stroke();
            g.beginPath(); g.moveTo(-p.r * 2.6, 0); g.lineTo(p.r * 2.6, 0); g.stroke();
            g.restore();
          } else {
            g.globalCompositeOperation = 'lighter';
            g.fillStyle = p.c; g.shadowColor = p.c; g.shadowBlur = 8;
            g.beginPath(); g.arc(p.x, p.y, p.r, 0, 6.283); g.fill();
          }
        }
      }
      requestAnimationFrame(tick);
    })();
  }

  // Global motion kit: button ripple + reveal-on-scroll (automatic, no per-page code)
  function initMotion() {
    document.addEventListener('pointerdown', e => {
      const b = e.target.closest && e.target.closest('.btn');
      if (!b || b.disabled || reduce) return;
      const r = b.getBoundingClientRect(), s = Math.max(r.width, r.height) * 2;
      const el = document.createElement('span');
      el.className = 'fx-rip';
      el.style.cssText = `width:${s}px;height:${s}px;left:${e.clientX - r.left - s / 2}px;top:${e.clientY - r.top - s / 2}px`;
      b.appendChild(el); setTimeout(() => el.remove(), 650);
    });

    const root = document.getElementById('root');
    if (!root || reduce || !('IntersectionObserver' in window)) return;
    const RV = '.card,.post-card,.admin-card,.user-card,.level-card,.char-card,.row-head,.composer,.rv-form';
    const io = new IntersectionObserver(entries => {
      let i = 0;
      entries.forEach(en => {
        if (!en.isIntersecting) return;
        en.target.style.animationDelay = Math.min(i++, 8) * 45 + 'ms';
        en.target.classList.add('in'); io.unobserve(en.target);
      });
    }, { rootMargin: '0px 0px -6% 0px' });
    const scan = n => {
      if (n.nodeType !== 1) return;
      (n.matches(RV) ? [n] : []).concat([...n.querySelectorAll(RV)]).forEach(el => {
        if (el.dataset.rv) return; el.dataset.rv = '1'; io.observe(el);
      });
    };
    new MutationObserver(ms => ms.forEach(m => m.addedNodes.forEach(scan))).observe(root, { childList: true, subtree: true });
    scan(root);
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', initMotion);
  else initMotion();

  window.AniFX = { welcome, rankChange, watchRank, levelUp, loginScene, shake, valid, countUp, fill };
})();
