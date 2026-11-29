# Aniriftia — Profile সিস্টেম

আগের প্যাচগুলো (`anitrack-patch`, `anitrack-review-patch`, `anitrack-catalog-patch`) বসানো থাকতে হবে।

**কী পাবেন:** Archetype (জেনার দেখে ৮ ধরনের ব্যক্তিত্ব), Top জেনার বার, স্ট্যাটাস বার (Completed/Watching/Planning/Dropped), Completion rate, **Top 5 অ্যানিমে** (Detail পেজ থেকে বেছে নেওয়া), আর অন্যের প্রোফাইলে **"% match"** চিপ (জেনারের মিল)।

---

## 1. CSS (`</style>`-এর আগে)

```css
.pf-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:16px;margin-bottom:20px}
.pf-card{padding:18px;border-radius:16px;background:var(--surface);border:1px solid var(--border)}
.pf-card h3{font-size:12px;font-weight:700;color:var(--muted);letter-spacing:.8px;text-transform:uppercase;margin-bottom:12px}
.pf-arch{display:flex;gap:14px;align-items:center;background:linear-gradient(135deg,rgba(167,139,250,.14),rgba(244,114,182,.08));border-color:rgba(167,139,250,.35)}
.pf-emoji{font-size:40px;animation:fxFloat 3.2s ease-in-out infinite}
.pf-arch b{display:block;font-size:17px;margin-bottom:2px}
.pf-arch small{color:var(--muted);font-size:12.5px}
.pf-bar{display:grid;grid-template-columns:96px 1fr 38px;gap:10px;align-items:center;font-size:12.5px;font-weight:600;margin-bottom:8px}
.pf-bar span:last-child{text-align:right;color:var(--muted)}
.pf-track{height:8px;border-radius:6px;background:rgba(255,255,255,.08);overflow:hidden}
.pf-fill{height:100%;width:0;border-radius:6px;background:linear-gradient(90deg,var(--accent),var(--accent-2));transition:width 1s}
.pf-seg{display:flex;height:12px;border-radius:8px;overflow:hidden;gap:2px;background:rgba(255,255,255,.06);margin-bottom:10px}
.pf-seg span{display:block;min-width:4px}
.pf-legend{display:flex;gap:12px;flex-wrap:wrap;font-size:12px;color:var(--muted)}
.pf-legend i{display:inline-block;width:8px;height:8px;border-radius:50%;margin-right:5px}
.pf-mini{display:flex;gap:22px;flex-wrap:wrap}
.pf-mini div{display:flex;flex-direction:column}
.pf-mini b{font-size:20px;font-weight:800}
.pf-mini small{font-size:11px;color:var(--muted);text-transform:uppercase;letter-spacing:.5px;font-weight:600}
.pf-top{display:flex;gap:12px;overflow-x:auto;padding-bottom:4px}
.pf-fav{flex:0 0 96px;text-align:center;font-size:11.5px;font-weight:600;color:#cdc9dd}
.pf-fav img{width:96px;aspect-ratio:2/2.9;object-fit:cover;border-radius:10px;border:1px solid var(--border);margin-bottom:6px;transition:transform .2s}
.pf-fav:hover img{transform:translateY(-4px)}
```

## 2. `animateStats` বদলান (আগের প্যাচের ধাপ ৬-এর ফাংশন)

এখন `root` নেয়, ফলে ট্যাব বদলালে শুধু সেই অংশ অ্যানিমেট হয়, উপরের সংখ্যা আবার ০ থেকে গোনা শুরু করে না।

```js
function animateStats(root=document){
  root.querySelectorAll('.lc-fill,.pf-fill').forEach(el=>AniFX.fill(el, parseFloat(el.style.width)||0));
  root.querySelectorAll('.lc-stats b,.pub-stats b').forEach(el=>{
    const n = +el.textContent.replace(/\D/g,''); el.textContent = '0'; AniFX.countUp(el, n);
  });
}
```

## 3. `saveEntry`-এ জেনার সংরক্ষণ (আগের প্যাচের ধাপ ১০)

`saveEntry`-র প্রথম লাইনে যোগ করুন। এতে লিস্টের প্রতিটি এন্ট্রিতে জেনার থাকে, তাই অন্যের প্রোফাইলের পরিসংখ্যান বের করতে আর Jikan থেকে কিছু আনতে হয় না:

```js
const a = findAnime(animeId); if(entry && a) entry.genres = a.genres || [];
```

পুরনো এন্ট্রিতে জেনার নেই, তাই পরিসংখ্যান আপাতত ক্যাটালগে থাকা অ্যানিমের জেনার দিয়ে চলবে। ইউজার স্ট্যাটাস বা এপিসোড বদলালে ওই এন্ট্রিতে জেনার জমা হয়ে যাবে।

## 4. নতুন ফাংশন (ফাইলের যেকোনো জায়গায়)

```js
/* ---------- Archetype, genre profile, match ---------- */
const ARCH = [
  { name:'The Storyweaver',   emoji:'📖', desc:'Plot and mystery pull you in.',        g:['Drama','Mystery','Suspense'] },
  { name:'The Action Seeker', emoji:'⚔️', desc:'Non-stop adrenaline is your vibe.',    g:['Action','Adventure'] },
  { name:'The Dreamer',       emoji:'🌌', desc:'Fantasy worlds and big ideas.',        g:['Fantasy','Sci-Fi'] },
  { name:'The Romantic',      emoji:'💕', desc:'Slow burns and heart flutters.',       g:['Romance','Slice of Life'] },
  { name:'The Comedian',      emoji:'😂', desc:'Laughter is your medicine.',           g:['Comedy'] },
  { name:'The Thrill Chaser', emoji:'👻', desc:'You like it dark and tense.',          g:['Horror','Supernatural','Suspense'] }
];
const entryGenres = (id, e) => e?.genres?.length ? e.genres : (findAnime(id)?.genres || []);

function genreProfile(list){
  const cnt = {}; let total = 0;
  for(const [id, e] of Object.entries(list||{})){
    if(e.status !== 'completed') continue;
    for(const g of entryGenres(id, e)){ cnt[g] = (cnt[g]||0) + 1; total++; }
  }
  const pct = {};
  for(const g in cnt) pct[g] = cnt[g] / total * 100;
  return { cnt, pct, total };
}

function computeArchetype(list){
  const done = Object.values(list||{}).filter(e=>e.status==='completed').length;
  if(done < 3) return { name:'The Newcomer', emoji:'🌱', desc:'Complete 3 anime to reveal your archetype.' };
  const { pct } = genreProfile(list);
  let best = null, bestScore = 0;
  for(const a of ARCH){
    const s = a.g.reduce((x, g) => x + (pct[g]||0), 0);
    if(s > bestScore){ bestScore = s; best = a; }
  }
  if(best && bestScore >= 30) return best;
  return Object.keys(pct).length >= 8
    ? { name:'The Explorer', emoji:'🧭', desc:'You wander every genre.' }
    : { name:'The Eclectic', emoji:'🎭', desc:'A unique mix of tastes.' };
}

function matchPercent(listA, listB){
  const x = genreProfile(listA).pct, y = genreProfile(listB).pct;
  let dot = 0, mx = 0, my = 0;
  new Set([...Object.keys(x), ...Object.keys(y)]).forEach(k=>{
    const u = x[k]||0, v = y[k]||0; dot += u*v; mx += u*u; my += v*v;
  });
  return mx && my ? Math.round(dot / Math.sqrt(mx*my) * 100) : 0;
}

/* ---------- Top 5 anime ---------- */
const isFavAnime = id => (userData?.favAnime||[]).some(f => String(f.id) === String(id));
async function toggleFavAnime(a){
  const cur = userData?.favAnime || [];
  let next;
  if(isFavAnime(a.id)) next = cur.filter(f => String(f.id) !== String(a.id));
  else{
    if(cur.length >= 5) return toast('Top 5 is full. Remove one first.','⚠️');
    next = [...cur, { id:+a.id, title:a.title, poster:a.poster||'' }];
  }
  try{
    await updateUserData({ favAnime:next });
    const b = $('#favAnimeBtn');
    if(b) b.textContent = isFavAnime(a.id) ? '★ In Top 5' : '☆ Add to Top 5';
    toast(isFavAnime(a.id) ? 'Added to Top 5' : 'Removed from Top 5', '⭐');
  }catch(e){ toast('Failed: '+(e.code||e.message), '⚠️'); }
}

/* ---------- Stats tab (public profile + my profile) ---------- */
function statsTabHTML(p, opts={}){
  const list = p.list || {}, ents = Object.values(list);
  const lvl = Level.levelFrom(p.animeCount||0), prog = Level.progress(p.animeCount||0), rank = getRank(lvl);
  const arch = computeArchetype(list), gp = genreProfile(list);
  const cnt = s => ents.filter(e => e.status === s).length;
  const done = cnt('completed'), drop = cnt('dropped');
  const seg = [['completed','Completed','#6ee7b7'],['watching','Watching','#a78bfa'],
               ['planning','Planning','#60a5fa'],['dropped','Dropped','#ff8095']];
  const topG = Object.entries(gp.pct).sort((a,b)=>b[1]-a[1]).slice(0,6);
  const maxP = topG[0]?.[1] || 1;
  const favs = p.favAnime || [];
  return `
    ${opts.noLevel ? '' : `
    <div class="level-card"><div class="lc-top"><div class="lc-main">
      <div class="lc-name">Level ${lvl} <span class="lc-tier">${rankLabel(rank)}</span> ${prestigeBadge(prog.prestige)}</div>
      <div class="lc-bar"><div class="lc-fill" style="width:${prog.percent}%"></div></div>
      <div class="lc-hint">${hintText(prog)}</div>
    </div></div></div>`}
    <div class="pf-grid">
      <div class="pf-card pf-arch">
        <span class="pf-emoji">${arch.emoji}</span>
        <div><b>${arch.name}</b><small>${arch.desc}</small></div>
      </div>
      <div class="pf-card"><h3>Overview</h3><div class="pf-mini">
        <div><b>${done+drop ? Math.round(done/(done+drop)*100) : 0}%</b><small>Completion rate</small></div>
        <div><b>${fmt(p.episodes||0)}</b><small>Episodes</small></div>
        <div><b>${Object.keys(gp.pct).length}</b><small>Genres</small></div>
      </div></div>
      <div class="pf-card"><h3>Status</h3>
        <div class="pf-seg">${seg.map(([k,,c])=>cnt(k)?`<span style="flex:${cnt(k)};background:${c}"></span>`:'').join('')}</div>
        <div class="pf-legend">${seg.map(([k,l,c])=>`<span><i style="background:${c}"></i>${l} ${cnt(k)}</span>`).join('')}</div>
      </div>
      <div class="pf-card"><h3>Top genres</h3>
        ${topG.map(([g,v])=>`
          <div class="pf-bar"><span>${esc(g)}</span>
            <div class="pf-track"><div class="pf-fill" style="width:${(v/maxP*100).toFixed(1)}%"></div></div>
            <span>${Math.round(v)}%</span></div>`).join('')
          || '<p style="color:var(--muted);font-size:13px">Complete some anime to see genres.</p>'}
      </div>
    </div>
    <div class="pf-card" style="margin-bottom:20px"><h3>⭐ Top 5 anime</h3>
      ${favs.length
        ? `<div class="pf-top">${favs.map(a=>`<a class="pf-fav" href="#/anime/${esc(a.id)}"><img src="${esc(a.poster)}" alt="" loading="lazy"/><span>${esc(a.title)}</span></a>`).join('')}</div>`
        : '<p style="color:var(--muted);font-size:13px">No favorites yet. Open an anime and tap “Add to Top 5”.</p>'}
    </div>`;
}
```

## 5. `viewPublicProfile` — তিনটা বদল

**(ক)** `<div id="pubTabContent">...</div>`-এর ভেতরের পুরনো `level-card` ব্লকটা মুছে বসান:
```js
<div id="pubTabContent">${statsTabHTML(p)}</div>
```

**(খ)** `pub-name-row`-এ `${prestigeBadge(prog.prestige)}`-এর পরে:
```js
${!isMe ? `<span class="chip">🤝 ${matchPercent(userData?.list, p.list)}% match</span>` : ''}
```

**(গ)** `bindPublicProfile`-এ `if(kind==='stats'){ ... }` ব্লক পুরোটা বদলান:
```js
if(kind==='stats'){
  const snap = await getDoc(doc(db,'users',uid));
  box.innerHTML = statsTabHTML(snap.data() || {});
  animateStats(box);
  return;
}
```

## 6. `viewProfile` (আমার প্রোফাইল)

`level-card` ব্লকের ঠিক পরে (বাটনের সারির আগে) যোগ করুন:
```js
${statsTabHTML(userData || {}, { noLevel:true })}
```

## 7. Detail পেজে "Add to Top 5" বাটন

`viewDetail`-এ `watchLinks` ডিভের নিচে:
```html
<button class="btn btn-ghost btn-sm" id="favAnimeBtn" style="margin-top:10px;">${isFavAnime(a.id)?'★ In Top 5':'☆ Add to Top 5'}</button>
```

`bindCurrentPage`-এর `if(page==='anime'){ ... }` ব্লকের ভেতরে যোগ করুন:
```js
const fb = $('#favAnimeBtn'); if(fb) fb.onclick = () => toggleFavAnime(findAnime(params[0]));
```

---

**টেস্ট:** ৩টি অ্যানিমে Completed করুন → প্রোফাইলে Archetype বদলাবে ("Newcomer" থেকে) → জেনার বার ১ সেকেন্ডে ভরে উঠবে → একটা অ্যানিমের পেজে "Add to Top 5" দিন, প্রোফাইলে পোস্টার আসবে → অন্য অ্যাকাউন্টের প্রোফাইলে "% match" দেখুন।

**একটা বড় ঝুঁকি (এখনই না হলেও):** আপনার `list` ইউজারের একটা ডকুমেন্টের ভেতরে থাকে, আর Firestore-এর ডকুমেন্ট সর্বোচ্চ ১ MB। প্রতিটি এন্ট্রি আনুমানিক ১৫০ বাইট ধরলে প্রায় ৬–৭ হাজার অ্যানিমের পর সেভ ব্যর্থ হবে। আপনার rank সিস্টেম ১০,০০০ পর্যন্ত গেছে, তাই বেশি অ্যানিমে জমানো ইউজারের জন্য লিস্ট `users/{uid}/list/{animeId}` সাবকালেকশনে সরাতে হবে। ওই কাজটা আলাদা ধাপে করা ভালো।
