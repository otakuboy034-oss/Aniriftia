# Aniriftia — Home আপগ্রেড, সঠিক এপিসোড সংখ্যা, অ্যানিমে না আসার সমাধান

> আগের প্যাচগুলো বসানো থাকতে হবে। এই প্যাচ **`loadCatalog`, `mapAnime`, `viewHome`, `loadWatching`, `updateProgress`**-কে বদলে দেয় (পুরনোগুলো মুছে নতুনটা বসান)।

## কেন সমস্যা হচ্ছিল

**অ্যানিমে আসছিল না:** আগে সব ডেটা শুধু Jikan থেকে আসত, আর Jikan ফ্রি ও প্রায়ই ব্যস্ত থাকে। একটা সারি ব্যর্থ হলে সেটা চুপচাপ বাদ পড়ত, আর সব ব্যর্থ হলে মাত্র ২টি ব্যাকআপ অ্যানিমে থাকত। **এখন AniList প্রধান উৎস** (এক রিকোয়েস্টে চারটা সারি), আর AniList ব্যর্থ হলে Jikan ব্যাকআপ। দুটোই ব্যর্থ হলে "Retry" বাটন সহ বার্তা দেখায়।

**এপিসোড ২৪ এর জায়গায় ১৩:** MAL ও AniList-এ দুই কোরের (cour) অনেক সিরিজ আলাদা এন্ট্রি, যেমন Part 1-এ ১৩ ও Part 2-এ ১১। তখন প্রতিটি এন্ট্রির নিজের সংখ্যাই "সঠিক"। আরেকটা কারণ, চলমান অ্যানিমের মোট সংখ্যা অজানা থাকলে অ্যাপ জোর করে ১২টি বাটন দেখাত। এখন Detail পেজ খোলার সময় তাজা তথ্য আনা হয়: মোট এপিসোড, কতগুলো সম্প্রচারিত হয়েছে (যেমন `13/24`), আর **Prequel/Sequel কার্ড**, যাতে এক ট্যাপে পরের/আগের সিজনে যাওয়া যায়।

---

## ১. CSS (`</style>`-এর আগে)

```css
.hero-slide{position:absolute;inset:0;opacity:0;transition:opacity .9s;pointer-events:none}
.hero-slide.on{opacity:1;pointer-events:auto}
.hero-slide.on .hero-bg img{animation:kb 9s ease-out both}
@keyframes kb{from{transform:scale(1.08)}to{transform:scale(1)}}
.hero-dots{position:absolute;right:20px;bottom:16px;z-index:3;display:flex;gap:8px}
.hero-dots button{width:8px;height:8px;border-radius:999px;background:rgba(255,255,255,.35);transition:.3s}
.hero-dots button.on{width:24px;background:var(--accent)}
.cw-wrap{flex:0 0 auto;width:160px}
.cw-bar{height:4px;border-radius:3px;background:rgba(255,255,255,.1);margin:8px 0;overflow:hidden}
.cw-bar i{display:block;height:100%;background:linear-gradient(90deg,var(--accent),var(--accent-2))}
.cw-next{width:100%}
.sk-row{display:flex;gap:14px;overflow:hidden;margin-bottom:28px}
.sk-card{flex:0 0 160px;aspect-ratio:2/2.9;border-radius:13px;background:linear-gradient(100deg,var(--surface-2) 30%,var(--surface-3) 50%,var(--surface-2) 70%);background-size:200% 100%;animation:shimmer 1.4s infinite}
@keyframes shimmer{to{background-position:-200% 0}}
.ep-btn.locked{opacity:.4;pointer-events:none}
.rel-row{display:flex;gap:10px;overflow-x:auto;margin-top:10px}
.rel-card{flex:0 0 auto;display:flex;gap:8px;align-items:center;padding:6px 12px 6px 6px;border-radius:10px;background:var(--surface-2);border:1px solid var(--border);font-size:12px;font-weight:600}
.rel-card img{width:34px;height:48px;border-radius:6px;object-fit:cover}
.rel-card small{display:block;color:var(--muted);font-size:10.5px;text-transform:uppercase;letter-spacing:.5px}
#genreQuick{margin:0 0 24px}
@media (prefers-reduced-motion:reduce){.hero-slide.on .hero-bg img,.sk-card{animation:none}}
```

## ২. ডেটা-লেয়ার: AniList প্রধান, Jikan ব্যাকআপ (পুরনো `loadCatalog`, `mapAnime`, `HOME_SRC` বদলান)

```js
/* ---------- AniList ---------- */
const AL_URL = 'https://graphql.anilist.co';
const AL_F = `fragment F on Media{ id idMal title{romaji english native} coverImage{extraLarge large}
  averageScore seasonYear episodes status genres studios(isMain:true){nodes{name}}
  description(asHtml:false) nextAiringEpisode{episode} }`;

async function anilist(query, variables = {}){
  const r = await fetch(AL_URL, {
    method:'POST', headers:{ 'Content-Type':'application/json', Accept:'application/json' },
    body:JSON.stringify({ query, variables })
  });
  if(!r.ok) throw new Error('AniList ' + r.status);
  const j = await r.json();
  if(j.errors) throw new Error(j.errors[0]?.message || 'AniList error');
  return j.data;
}
const stripHtml = s => String(s||'').replace(/<[^>]*>/g,' ').replace(/\s+/g,' ').trim();

function mapAL(m){                                   // MAL আইডি না থাকলে বাদ (বাকি অ্যাপ MAL আইডি ধরে চলে)
  if(!m || !m.idMal) return null;
  const next = m.nextAiringEpisode?.episode;
  return {
    id:m.idMal, mal_id:m.idMal, al_id:m.id,
    title:m.title.english || m.title.romaji, jp:m.title.native || '',
    poster:m.coverImage?.extraLarge || m.coverImage?.large || '',
    score:(m.averageScore||0)/10, year:m.seasonYear || null,
    episodes:m.episodes || 0,
    aired: next ? next - 1 : (m.status==='FINISHED' ? (m.episodes||0) : 0),   // ০ = অজানা
    status:m.status || '',
    studio:m.studios?.nodes?.[0]?.name || '—', genres:m.genres || [],
    synopsis:stripHtml(m.description)
  };
}

/* Jikan-এর mapAnime-তেও status ও aired যোগ করুন (পুরোটা বদলান) */
const JK_STATUS = { 'Finished Airing':'FINISHED', 'Currently Airing':'RELEASING', 'Not yet aired':'NOT_YET_RELEASED' };
const mapAnime = a => ({
  id:a.mal_id, mal_id:a.mal_id, title:a.title_english||a.title, jp:a.title_japanese||'',
  poster:a.images?.jpg?.large_image_url||a.images?.jpg?.image_url||'',
  score:a.score||0, year:a.year||null, episodes:a.episodes||0,
  status:JK_STATUS[a.status] || '', aired:a.status==='Finished Airing' ? (a.episodes||0) : 0,
  studio:a.studios?.[0]?.name||'—', genres:(a.genres||[]).map(g=>g.name), synopsis:a.synopsis||''
});

/* ---------- Home সারি ---------- */
const HOME_Q = `${AL_F} query{
  airing:Page(perPage:30){media(type:ANIME,status:RELEASING,format_in:[TV,MOVIE,ONA],sort:POPULARITY_DESC,isAdult:false){...F}}
  popular:Page(perPage:30){media(type:ANIME,format_in:[TV,MOVIE,ONA],sort:POPULARITY_DESC,isAdult:false){...F}}
  top:Page(perPage:30){media(type:ANIME,format_in:[TV,MOVIE,ONA],sort:SCORE_DESC,isAdult:false){...F}}
  upcoming:Page(perPage:30){media(type:ANIME,status:NOT_YET_RELEASED,sort:POPULARITY_DESC,isAdult:false){...F}}
}`;
const uniq = list => { const s = new Set(); return list.filter(a => a && !s.has(a.id) && s.add(a.id)); };

const JK_HOME = {                                    // ব্যাকআপ উৎস
  airing:'seasons/now?limit=25&sfw=true', popular:'top/anime?filter=bypopularity&limit=25&sfw=true',
  top:'top/anime?limit=25&sfw=true', upcoming:'seasons/upcoming?limit=25&sfw=true'
};
async function jikanHome(){
  for(const [k, path] of Object.entries(JK_HOME)){
    try{
      const r = await jikan('https://api.jikan.moe/v4/' + path);
      if(r.ok){ const { data } = await r.json(); homeRows[k] = uniq((data||[]).map(mapAnime)); }
    }catch(e){}
    await sleep(400);
  }
}

async function loadCatalog(force=false){
  if(!force){
    try{
      const c = JSON.parse(localStorage.getItem('anitrack:home2') || 'null');     // নতুন কী (পুরনো ক্যাশে নতুন ফিল্ড নেই)
      if(c && Date.now() - c.at < 6*3600*1000 && c.rows?.top?.length){
        homeRows = c.rows; rebuildCatalog(); catalogLoaded = true; return catalog;
      }
    }catch(e){}
  }
  homeRows = {};
  try{
    const d = await anilist(HOME_Q);
    for(const k of ['airing','popular','top','upcoming'])
      homeRows[k] = uniq((d[k]?.media || []).map(mapAL)).slice(0, 25);
  }catch(e){ console.warn('AniList failed, trying Jikan:', e.message); }
  if(Object.values(homeRows).filter(l => l?.length).length < 3){ await jikanHome(); }

  rebuildCatalog();
  if(!catalog.length){                                  // দুটোই ব্যর্থ: অফলাইন ব্যাকআপ (Home-এ Retry বাটন আসবে)
    catalog = [
      {id:16498,mal_id:16498,title:'Attack on Titan',jp:'',poster:'https://cdn.myanimelist.net/images/anime/10/47347.jpg',score:9.0,year:2013,episodes:25,aired:25,status:'FINISHED',studio:'Wit',genres:['Action'],synopsis:''},
      {id:1535,mal_id:1535,title:'Death Note',jp:'',poster:'https://cdn.myanimelist.net/images/anime/9/9453.jpg',score:8.6,year:2006,episodes:37,aired:37,status:'FINISHED',studio:'Madhouse',genres:['Thriller'],synopsis:''}
    ];
  }else if(Object.values(homeRows).filter(l => l?.length).length >= 3){
    try{
      const slim = Object.fromEntries(Object.entries(homeRows).map(([k, l]) =>
        [k, l.map(a => ({ ...a, synopsis:(a.synopsis||'').slice(0,400) }))]));
      localStorage.setItem('anitrack:home2', JSON.stringify({ at:Date.now(), rows:slim }));
    }catch(e){}
  }
  catalogLoaded = true;
  return catalog;
}
```

## ৩. সঠিক এপিসোড সংখ্যা

**নতুন ফাংশন:**
```js
const epLabel = a => a.episodes
  ? (a.aired && a.aired < a.episodes ? `${a.aired}/${a.episodes}` : String(a.episodes))
  : (a.aired ? `${a.aired}+` : '?');

function epGridHTML(a, prog){
  if(a.status==='NOT_YET_RELEASED' && !a.episodes) return '<p style="color:var(--muted);font-size:13px">Not aired yet.</p>';
  const total = a.episodes || a.aired || 12;
  const open = a.status==='NOT_YET_RELEASED' ? 0 : (a.aired && a.aired < total ? a.aired : total);
  return Array.from({ length:Math.min(total, 300) }, (_, i) => {
    const n = i + 1, locked = n > open;
    return `<button class="ep-btn ${n<=prog?'watched':''} ${locked?'locked':''}" data-ep="${n}" data-anime="${a.id}" ${locked?'disabled':''}>
      <span>${n}</span><small>${n<=prog?'✓':locked?'Soon':'Play'}</small></button>`;
  }).join('');
}
function bindEpButtons(){
  $$('.ep-btn:not(.locked)').forEach(b => { b.onclick = () => updateProgress(+b.dataset.anime, +b.dataset.ep); });
}

async function refreshDetail(a){                      // AniList থেকে তাজা মোট/সম্প্রচারিত এপিসোড + সিজন সংযোগ
  try{
    const d = await anilist(`${AL_F} query($id:Int){ Media(idMal:$id, type:ANIME){ ...F
      relations{ edges{ relationType node{ idMal type seasonYear title{romaji english} coverImage{medium} } } } } }`, { id:+a.id });
    const fresh = mapAL(d.Media); if(!fresh) return null;
    Object.assign(a, { episodes:fresh.episodes || a.episodes, aired:fresh.aired, status:fresh.status || a.status });
    const KEEP = ['PREQUEL','SEQUEL','PARENT','SIDE_STORY','SPIN_OFF'];
    const rel = (d.Media.relations?.edges || []).filter(e => KEEP.includes(e.relationType) && e.node?.type==='ANIME' && e.node.idMal);
    return { rel };
  }catch(e){ return null; }
}

async function mountDetailExtras(animeId){
  const a = findAnime(animeId); if(!a) return;
  const info = await refreshDetail(a);
  if(!info || !$('#epGrid')) return;                  // ইউজার অন্য পেজে চলে গেছে
  const prog = entryCache.get(String(a.id))?.progress || 0;
  $('#epGrid').innerHTML = epGridHTML(a, prog);
  bindEpButtons();
  const lab = $('#epCount'); if(lab) lab.textContent = epLabel(a);
  const rr = $('#relRow');
  if(rr) rr.innerHTML = info.rel.map(e => `
    <a class="rel-card" href="#/anime/${esc(e.node.idMal)}">
      <img src="${esc(e.node.coverImage?.medium||'')}" alt="" loading="lazy"/>
      <span><small>${esc(e.relationType.replace('_',' ').toLowerCase())}</small>${esc(e.node.title.english || e.node.title.romaji)}</span>
    </a>`).join('');
}
```

**`viewDetail`-এ চারটা বদল:**
1. `meta-row`-এর `${a.episodes||'?'} ep` → `${epLabel(a)} ep`
2. `info-grid`-এর Episodes-এর মান `${a.episodes||'?'}` → `<span id="epCount">${epLabel(a)}</span>`
3. `<div class="ep-grid" id="epGrid">${Array.from(...)...}</div>`-এর ভেতরটা বদলে: `<div class="ep-grid" id="epGrid">${epGridHTML(a, prog)}</div>`
4. `chips` ডিভের (জেনার) ঠিক নিচে: `<div class="rel-row" id="relRow"></div>`

**`cardHTML`:** `${a.episodes||'?'} ep` → `${epLabel(a)} ep`

**`bindCurrentPage`:** `if(page==='anime'){...}` ব্লকে যোগ করুন `mountDetailExtras(params[0]);` (আর `mountWatchLinks`-এর জন্য আলাদা রিকোয়েস্ট থাকলে সেটা রেখে দিন)।

**`updateProgress`-এর শুরুতে (আগের `findAnime` লাইনের পরে):**
```js
if(a.status==='NOT_YET_RELEASED' || (a.aired && ep > a.aired)){ toast('That episode has not aired yet','⚠️'); return; }
```

## ৪. Home পেজ (পুরনো `viewHome` ও `loadWatching` বদলান)

```js
const GENRE_AL = new Set(['Action','Adventure','Comedy','Drama','Fantasy','Horror','Mystery','Romance','Sci-Fi','Slice of Life','Sports','Supernatural']);
let heroTimer = null;

async function loadWatching(){
  try{
    const s = await getDocs(query(collection(db,'users',currentUser.uid,'list'), where('status','==','watching'), limit(12)));
    const docs = s.docs.sort((x,y)=>(y.data().updatedAt?.seconds||0)-(x.data().updatedAt?.seconds||0));
    await ensureAnime(docs.filter(d=>!findAnime(d.id)).map(d=>d.id));
    watchingList = docs.map(d => ({ ...entryCard(d.id, d.data()), _p:d.data().progress || 0 }));
  }catch(e){ watchingList = []; }
}

const homeSkeleton = () => `<div class="sk-row">${'<div class="sk-card"></div>'.repeat(8)}</div>`;

function viewHome(){
  const R = homeRows;
  if(!R.top?.length){
    return `<div class="page"><div class="page-pad">${homeSkeleton()}
      <div class="empty"><h3>Couldn’t load anime</h3>
        <p>The anime service may be busy. Check your connection and try again.</p>
        <button class="btn btn-primary" id="homeRetry">Retry</button></div></div></div>`;
  }
  const pick = (list, tag) => (list||[]).slice(0,3).map(a => ({ a, tag }));
  const seen = new Set();
  const slides = [...pick(R.top,'⭐ Top rated'), ...pick(R.airing,'📡 Airing now'), ...pick(R.popular,'🔥 Popular')]
    .filter(s => !seen.has(s.a.id) && seen.add(s.a.id)).slice(0,6);
  const rows = [['Airing Now',R.airing],['Most Popular',R.popular],['Top Rated',R.top],['Coming Soon',R.upcoming]]
    .filter(([,l]) => l?.length);
  const lvl = Level.levelFrom(userData?.animeCount||0), prog = Level.progress(userData?.animeCount||0), rank = getRank(lvl);

  return `
  <div class="page">
    <section class="hero" id="hero">
      <div id="heroSlides">
        ${slides.map((s,i)=>`
        <div class="hero-slide ${i===0?'on':''}">
          <div class="hero-bg"><img src="${esc(s.a.poster)}" alt=""/></div>
          <div class="hero-inner">
            <div class="hero-tag">${s.tag}</div>
            <h1 class="hero-title">${esc(s.a.title)}</h1>
            <div class="meta-row">
              <span class="score">${icon.star}${(s.a.score||0).toFixed(1)}</span>
              <span class="dot"></span><span>${esc(s.a.year||'—')}</span>
              <span class="dot"></span><span>${epLabel(s.a)} episodes</span>
            </div>
            <p class="hero-desc">${esc(s.a.synopsis||'')}</p>
            <div class="hero-actions">
              <a href="#/anime/${esc(s.a.id)}" class="btn btn-primary">${icon.play} View Details</a>
              <a href="#/browse" class="btn btn-ghost">Browse All</a>
            </div>
          </div>
        </div>`).join('')}
      </div>
      <div class="hero-dots">${slides.map((_,i)=>`<button class="${i===0?'on':''}" data-slide="${i}" aria-label="Slide ${i+1}"></button>`).join('')}</div>
    </section>

    <div class="page-pad" style="padding-top:0">
      <div class="level-card">
        <div class="lc-top">
          <div class="lc-avatar"><img src="${avatarOf({...currentUser,...userData})}" alt=""/><span class="lc-badge">${lvl||1}</span></div>
          <div class="lc-main">
            <div class="lc-name">${esc(userData?.name||currentUser?.displayName||'Otaku')} <span class="lc-tier">${rankLabel(rank)}</span> ${prestigeBadge(prog.prestige)}</div>
            <div class="lc-stats">
              <div><b>${fmt(userData?.animeCount||0)}</b><small>Completed</small></div>
              <div><b>${fmt(userData?.episodes||0)}</b><small>Episodes</small></div>
              <div><b>${fmt(userData?.followers||0)}</b><small>Followers</small></div>
            </div>
            <div class="lc-bar"><div class="lc-fill" style="width:${prog.percent}%"></div></div>
            <div class="lc-hint">${hintText(prog)}</div>
          </div>
        </div>
      </div>
      <div class="chips" id="genreQuick">
        ${GENRES.slice(1).map(([n,id])=>`<button class="chip" data-gid="${id}">${n}</button>`).join('')}
      </div>
    </div>

    ${watchingList.length ? `
    <div class="row">
      <div class="row-head"><h2 class="row-title">Continue Watching</h2></div>
      <div class="row-scroll">
        ${watchingList.map(a=>{
          const p = a._p||0, next = p+1, tot = a.episodes||0;
          const done = tot && p >= tot, wait = a.aired && next > a.aired;
          return `<div class="cw-wrap">${cardHTML(a,{showStatus:false})}
            <div class="cw-bar"><i style="width:${tot?Math.min(100,p/tot*100):0}%"></i></div>
            <button class="btn btn-ghost btn-sm cw-next" data-next="${esc(a.id)}" data-ep="${next}" ${done||wait?'disabled':''}>
              ${done?'Finished':wait?'Up to date ✓':'▶ Ep '+next}</button></div>`;
        }).join('')}
      </div>
    </div>` : ''}

    <div class="row" id="recRow" hidden>
      <div class="row-head"><h2 class="row-title">Because you like <span></span></h2></div>
      <div class="row-scroll"></div>
    </div>

    ${rows.map(([title, list]) => `
    <div class="row">
      <div class="row-head"><h2 class="row-title">${title}</h2></div>
      <div class="row-scroll">${list.map(a=>cardHTML(a)).join('')}</div>
    </div>`).join('')}
  </div>`;
}

function mountHome(){
  const retry = $('#homeRetry');
  if(retry) retry.onclick = async () => { retry.disabled = true; await loadCatalog(true); render(); };
  $$('#genreQuick .chip').forEach(c => { c.onclick = () => { browse.genre = +c.dataset.gid; go('#/browse'); }; });
  $$('[data-next]').forEach(b => { b.onclick = e => { e.stopPropagation(); updateProgress(+b.dataset.next, +b.dataset.ep); }; });
  mountHero(); mountRecs();
}

function mountHero(){
  clearInterval(heroTimer);
  const wrap = $('#heroSlides'); if(!wrap) return;
  const slides = [...wrap.children], dots = $$('.hero-dots button');
  if(slides.length < 2) return;
  let i = 0, paused = false;
  const show = n => {
    i = (n + slides.length) % slides.length;
    slides.forEach((s,k)=>s.classList.toggle('on', k===i));
    dots.forEach((d,k)=>d.classList.toggle('on', k===i));
  };
  dots.forEach(d => { d.onclick = () => show(+d.dataset.slide); });
  const hero = $('#hero');
  hero.onmouseenter = () => { paused = true; };  hero.onmouseleave = () => { paused = false; };
  let x0 = null;
  hero.ontouchstart = e => { x0 = e.touches[0].clientX; paused = true; };
  hero.ontouchend = e => {
    if(x0 !== null){ const dx = e.changedTouches[0].clientX - x0; if(Math.abs(dx) > 40) show(i + (dx < 0 ? 1 : -1)); }
    x0 = null; paused = false;
  };
  if(matchMedia('(prefers-reduced-motion: reduce)').matches) return;     // অটো-প্লে নয়
  heroTimer = setInterval(() => {
    if(!$('#heroSlides')){ clearInterval(heroTimer); return; }           // পেজ বদলে গেছে
    if(!paused && !document.hidden) show(i + 1);
  }, 6500);
}

async function mountRecs(){                                               // "আপনার প্রিয় জেনার" সারি
  const row = $('#recRow'); if(!row) return;
  const top = Object.entries(userData?.genreCnt || {})
    .filter(([g,v]) => v > 0 && GENRE_AL.has(g)).sort((a,b) => b[1]-a[1])[0];
  if(!top || (userData?.animeCount||0) < 3) return;
  try{
    const d = await anilist(`${AL_F} query($g:String){ Page(perPage:30){ media(type:ANIME, genre:$g, sort:SCORE_DESC,
      isAdult:false, format_in:[TV,MOVIE,ONA], popularity_greater:20000){ ...F } } }`, { g:top[0] });
    if(!row.isConnected) return;
    const items = uniq(d.Page.media.map(mapAL)).filter(a => !userData.idx?.[a.id]).slice(0, 20);
    if(!items.length) return;
    items.forEach(a => { if(!findAnime(a.id)) catalog.push(a); });
    row.querySelector('.row-title span').textContent = top[0];
    row.querySelector('.row-scroll').innerHTML = items.map(a => cardHTML(a)).join('');
    row.hidden = false; bindCards();
  }catch(e){ /* সুপারিশ না এলে সারিটা লুকানোই থাকে */ }
}
```

**`bindCurrentPage`-এ যোগ করুন:** `if(page==='home') mountHome();`

**`render()` থেকে** (ধাপ ৮-এর আগের প্যাচে) `if(page==='home') await loadWatching();` লাইনটা থাকলে রেখে দিন, আর পুরনো `viewHome`-এ থাকা `trending`, `top`, `rows`, `featured` ভেরিয়েবলগুলো এখন নতুন ফাংশনের ভেতরে, বাইরে আর কিছু বদলাতে হবে না।

---

## ৫. বসানোর পর

1. ব্রাউজারে পুরনো ক্যাশ মুছুন: Console-এ `localStorage.removeItem('anitrack:home')` (নতুন কী `anitrack:home2` আলাদা, তাই পুরনোটা পড়ে থাকলেও সমস্যা নেই)।
2. Home খুলুন। উপরে ৬টি স্লাইড অটো ঘুরবে (সোয়াইপও চলে), তারপর আপনার লেভেল কার্ড, জেনার চিপ, Continue Watching (প্রতিটিতে "▶ Ep N" বাটন) আর সারিগুলো।
3. একটা চলমান অ্যানিমে খুলুন → এপিসোড সংখ্যা `আজ পর্যন্ত/মোট` দেখাবে (যেমন `13/24`), আর সম্প্রচার না হওয়া এপিসোড "Soon" লেখা ধূসর বাটন হবে।
4. দুই কোরের কোনো সিরিজ খুলুন → নিচে Prequel/Sequel কার্ড দেখা যাবে।
5. ইন্টারনেট বন্ধ রেখে নতুন ট্যাবে (ক্যাশ ছাড়া) Home খুলুন → "Retry" বার্তা আসবে।

**সীমাবদ্ধতা:**
- AniList-এ যেসব এন্ট্রির MAL আইডি নেই সেগুলো বাদ যায় (কারণ আপনার অ্যাপ MAL আইডি ধরে চলে)।
- একই সিরিজের দুই কোর মিলিয়ে একটা সংখ্যা (২৪) দেখাতে চাইলে সিজন-মার্জের আলাদা নিয়ম লাগবে, কারণ তখন রেটিং ও Completed গণনা কীভাবে হবে সেটা ঠিক করতে হবে।
- ৩০০টির বেশি এপিসোডের সিরিজে (যেমন One Piece) গ্রিড প্রথম ৩০০টি দেখায়।
