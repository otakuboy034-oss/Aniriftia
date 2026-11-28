/* AniTrack FX — paste inside <script> just before </body>, or load as a separate file.
   Public API: window.AniFX = { welcome, rankChange, watchRank, shake, valid, countUp, fill } */
(() => {
  'use strict';
  const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const wait = ms => new Promise(r => setTimeout(r, reduce ? Math.min(ms, 60) : ms));
  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const safeColor = c => (/^#[0-9a-f]{3,8}$/i.test(c || '') ? c : '#a78bfa');

  /* ---------- CSS (animations + small fixes for the existing stylesheet) ---------- */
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
  @media (prefers-reduced-motion:reduce){
    .fx-layer *,.fx-layer,.fx-shake,.fx-ok,.fx-lvl{animation-duration:.01ms!important;animation-delay:0s!important;transition-duration:.01ms!important}
    .fx-new{opacity:1}.fx-old{display:none}
  }`;
  const style = document.createElement('style');
  style.textContent = css;
  document.head.appendChild(style);

  /* ---------- helpers ---------- */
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

  /* ---------- public API ---------- */

  // After login / sign-up success.  AniFX.welcome(userData.name, {firstTime:true})
  async function welcome(name, opts = {}) {
    const { el } = layer(
      `<div class="fx-mark"><svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M8 5v14l11-7z"/></svg></div>
       <p class="fx-sub">${opts.firstTime ? 'Welcome to AniTrack' : 'Welcome back'}</p>
       <h2 class="fx-name"></h2>`, reduce ? 1200 : 2800);
    const out = el.querySelector('.fx-name');
    await wait(500);
    for (const ch of String(name || '').slice(0, 24)) { out.textContent += ch; await wait(45); }
  }

  // Rank change celebration.  from / to = { id, name, emoji, color, level }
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

  // Call whenever the user's rank is (re)computed. Fires only when it differs from the last seen rank.
  // First run for a user just records the rank (no animation).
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

  // Username / form feedback
  function shake(el) { el.classList.remove('fx-shake'); void el.offsetWidth; el.classList.add('fx-shake'); el.setAttribute('aria-invalid', 'true'); }
  function valid(el) { el.removeAttribute('aria-invalid'); el.classList.remove('fx-ok'); void el.offsetWidth; el.classList.add('fx-ok'); }

  // XP / level numbers and bars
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

  // Small toast for a level gain inside the same rank
  function levelUp(level) {
    const t = document.createElement('div');
    t.className = 'fx-lvl';
    t.setAttribute('role', 'status');
    t.textContent = 'Level ' + level;
    document.body.appendChild(t);
    setTimeout(() => t.remove(), 2300);
  }

  window.AniFX = { welcome, rankChange, watchRank, levelUp, shake, valid, countUp, fill };
})();
