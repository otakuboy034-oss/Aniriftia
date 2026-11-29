# Aniriftia — লিস্ট সাবকালেকশনে সরানো

**সমস্যা:** `users/{uid}.list` একটা ম্যাপ, আর Firestore ডকুমেন্ট সর্বোচ্চ ১ MB। কয়েক হাজার অ্যানিমের পর সেভ ব্যর্থ হতো।

**নতুন গঠন**

| কোথায় | কী থাকে |
|---|---|
| `users/{uid}/list/{animeId}` | প্রতিটি অ্যানিমের এন্ট্রি: `status, progress, genres, title, poster, rating, updatedAt` |
| `users/{uid}` ডকুমেন্ট | ছোট কাউন্টার ও সূচি: `idx` (আইডি → `w/c/p/d`), `statusCnt`, `genreCnt`, `animeCount`, `episodes` |

কার্ডের স্ট্যাটাস ব্যাজ `idx` থেকে আসে (সাথে সাথে, বাড়তি রিড ছাড়া), প্রোফাইলের পরিসংখ্যান কাউন্টার থেকে আসে, আর লিস্ট পেজ ২৪টি করে পেজ ধরে আনে। এন্ট্রি ও কাউন্টার সবসময় একটাই `writeBatch`-এ লেখা হয়, তাই আলাদা হয়ে যায় না। পুরনো ইউজারের `list` প্রথম লগইনে নিজে থেকেই সরে যায়।

> **এই প্যাচ আগের প্যাচগুলোর** `saveEntry`, `setAnimeStatus`, `updateProgress` (`anitrack-patch` ধাপ ১০) এবং profile প্যাচের `genreProfile`, `computeArchetype`, `matchPercent`, `entryGenres`-কে **বদলে দেয়**। পুরনোগুলো মুছে নিচেরগুলো বসান।

---

## 1. Import

firestore import-এ যোগ করুন: `startAfter, FieldPath`

## 2. নতুন ডেটা-লেয়ার (আগের `saveEntry`, `setAnimeStatus`, `updateProgress` মুছে)

```js
const entryCache = new Map();                       // animeId -> এন্ট্রি | null
const CODE = { watching:'w', completed:'c', planning:'p', dropped:'d' };
const statusOf = id => ({ w:'watching', c:'completed', p:'planning', d:'dropped' })[userData?.idx?.[id]];
const entryCard = (id, e) => findAnime(id) || {
  id:+id, mal_id:+id, title:e.title || ('Anime #' + id), poster:e.poster || '',
  score:0, year:null, episodes:0, genres:e.genres || []
};

async function loadEntry(id){
  const k = String(id);
  if(entryCache.has(k)) return entryCache.get(k);
  const s = await getDoc(doc(db,'users',currentUser.uid,'list',k));
  const e = s.exists() ? s.data() : null;
  entryCache.set(k, e);
  return e;
}

async function saveEntry(animeId, next){            // next = null হলে মুছে ফেলে
  const k = String(animeId), a = findAnime(animeId);
  const userRef = doc(db,'users',currentUser.uid), entRef = doc(db,'users',currentUser.uid,'list',k);
  const prev = (await getDoc(entRef)).data() || null;     // সবসময় সার্ভার থেকে, যাতে দুই ডিভাইসে হিসাব না মেলে এমন না হয়
  if(next){
    next.genres = a?.genres || prev?.genres || [];
    next.title  = a?.title  || prev?.title  || '';
    next.poster = a?.poster || prev?.poster || '';
  }
  const dS = {}, dG = {};                                 // স্ট্যাটাস ও জেনারের পরিবর্তন (জমা করে, যাতে একই ফিল্ড দুবার না যায়)
  if(prev){
    dS[prev.status] = (dS[prev.status]||0) - 1;
    if(prev.status==='completed') (prev.genres||[]).forEach(g=>{ dG[g] = (dG[g]||0) - 1; });
  }
  if(next){
    dS[next.status] = (dS[next.status]||0) + 1;
    if(next.status==='completed') (next.genres||[]).forEach(g=>{ dG[g] = (dG[g]||0) + 1; });
  }
  const dCompleted = (next?.status==='completed' ? 1:0) - (prev?.status==='completed' ? 1:0);
  const dEp = (next?.progress||0) - (prev?.progress||0);

  const up = [];                                          // [ফিল্ড, মান, ফিল্ড, মান, ...]
  for(const [s,v] of Object.entries(dS)) if(v) up.push('statusCnt.'+s, increment(v));
  for(const [g,v] of Object.entries(dG)) if(v) up.push(new FieldPath('genreCnt', g), increment(v));
  if(dCompleted) up.push('animeCount', increment(dCompleted));
  if(dEp) up.push('episodes', increment(dEp));
  up.push('idx.' + k, next ? CODE[next.status] : deleteField());

  const batch = writeBatch(db);
  if(next) batch.set(entRef, { ...next, updatedAt:serverTimestamp() }); else batch.delete(entRef);
  batch.update(userRef, ...up);
  await batch.commit();

  entryCache.set(k, next ? { ...next } : null);           // লোকাল কপি আপডেট
  const u = { ...userData, idx:{ ...(userData.idx||{}) }, statusCnt:{ ...(userData.statusCnt||{}) }, genreCnt:{ ...(userData.genreCnt||{}) } };
  if(next) u.idx[k] = CODE[next.status]; else delete u.idx[k];
  for(const [s,v] of Object.entries(dS)) u.statusCnt[s] = (u.statusCnt[s]||0) + v;
  for(const [g,v] of Object.entries(dG)) u.genreCnt[g]  = (u.genreCnt[g]||0) + v;
  u.animeCount = (u.animeCount||0) + dCompleted; u.episodes = (u.episodes||0) + dEp;
  userData = u;
  checkRankChange();
}

async function setAnimeStatus(animeId, status){
  const a = findAnime(animeId); if(!a || !currentUser) return;
  try{
    if(status==='none') await saveEntry(animeId, null);
    else{
      const e = { progress:0, ...((await loadEntry(animeId)) || {}), status };
      if(status==='completed' && a.episodes>0) e.progress = a.episodes;
      await saveEntry(animeId, e);
    }
    toast('Updated','✅'); render();
  }catch(err){ toast('Save failed: '+(err.code||err.message),'⚠️'); }
}

async function updateProgress(animeId, ep){
  const a = findAnime(animeId); if(!a || !currentUser) return;
  const e = { status:'watching', progress:0, ...((await loadEntry(animeId)) || {}) };
  e.progress = Math.max(0, ep === e.progress ? ep-1 : ep);    // শেষ এপিসোডে আবার চাপলে undo
  if(a.episodes>0 && e.progress>=a.episodes) e.status = 'completed';
  else if(e.status==='completed' || e.status==='planning' || !e.status) e.status = 'watching';
  try{
    await saveEntry(animeId, e);
    toast(e.progress < ep ? `Episode ${ep} unmarked` : `Episode ${ep} watched`, '✅');
    render();
  }catch(err){ toast('Save failed: '+(err.code||err.message),'⚠️'); }
}
```

## 3. পুরনো ইউজারদের স্বয়ংক্রিয় মাইগ্রেশন

```js
async function migrateList(){
  const old = userData?.list;
  if(!old || userData.migrated) return;
  if(!catalogLoaded) await loadCatalog();                  // title/poster পেতে
  const uid = currentUser.uid, ids = Object.keys(old);
  const idx = {}, statusCnt = {}, genreCnt = {}; let animeCount = 0, episodes = 0;
  for(let i = 0; i < ids.length; i += 400){                // ব্যাচে সর্বোচ্চ ৫০০টি লেখা যায়
    const b = writeBatch(db);
    ids.slice(i, i + 400).forEach(id=>{
      const e = old[id], a = findAnime(id), genres = e.genres || a?.genres || [];
      idx[id] = CODE[e.status] || 'p';
      statusCnt[e.status] = (statusCnt[e.status]||0) + 1;
      episodes += e.progress || 0;
      if(e.status==='completed'){ animeCount++; genres.forEach(g=>{ genreCnt[g] = (genreCnt[g]||0) + 1; }); }
      b.set(doc(db,'users',uid,'list',id), {
        status:e.status, progress:e.progress||0, genres,
        title:a?.title||'', poster:a?.poster||'',
        ...(e.rating ? { rating:e.rating } : {}),
        updatedAt:e.updatedAt || serverTimestamp()
      });
    });
    await b.commit();
  }
  // সব এন্ট্রি লেখা হলেই শুধু পুরনো list মোছা হয়
  await updateDoc(doc(db,'users',uid), { idx, statusCnt, genreCnt, animeCount, episodes, migrated:true, list:deleteField() });
}
```

`onAuthStateChanged`-এ `userData = data;` লাইনের ঠিক পরে (`authReady = true;`-এর আগে) বসান:

```js
if(data.list && !data.migrated){
  toast('Upgrading your list…','⏳');
  try{ await migrateList(); userData = (await getDoc(doc(db,'users',u.uid))).data(); }
  catch(e){ console.error(e); toast('Upgrade failed. It will retry next time.','⚠️'); }
}
```

আর `ensureUserDoc`-এ নতুন ইউজারের ডকুমেন্টে `list:{}` মুছে বসান: `idx:{}, statusCnt:{}, genreCnt:{}, migrated:true,`

মাইগ্রেশন নিরাপদ: এন্ট্রি লেখা (`set`) বারবার চালালেও একই ফল দেয়, আর `list` মুছে যায় সবার শেষে। মাঝপথে নেট গেলে পরের লগইনে আবার চলে। পুরনো এন্ট্রিতে জেনার না থাকলে ওই অ্যানিমের জেনার-কাউন্ট বাদ পড়ে, তবে সেই ইউজার আবার স্ট্যাটাস বদলালে এন্ট্রি ঠিক হয়ে যায়।

## 4. যেসব পুরনো জায়গা `userData.list` পড়ত (সব বদলান)

**`cardHTML`:** `const entry = userData?.list?.[a.id]; const status = entry?.status;` →
```js
const status = statusOf(a.id);
```

**`viewDetail`:** `const entry = userData?.list?.[a.id];` →
```js
const entry = entryCache.get(String(a.id));
```

**`neededIds` (আগের ধাপ ৭):** এখন শুধু:
```js
function neededIds(page, params){ return page==='anime' ? [params[0]] : []; }
```

**`render()`-এর `try` ব্লকে `ensureAnime` লাইনের পরে যোগ করুন:**
```js
if(page==='anime') await loadEntry(params[0]);
if(page==='home')  await loadWatching();
```

**`viewHome`:** `const continueWatching = Object.entries(...)...` পুরো লাইনের জায়গায়:
```js
const continueWatching = watchingList;
```

**`viewPublicProfile`:** `const banner = ...` লাইনটা বদলান:
```js
const banner = p.favAnime?.[0]?.poster || '';
```
এবং `style="background-image:url('${banner}')"` এ `${esc(banner)}` লিখুন।

**নতুন (Home-এর "Continue Watching"-এর জন্য):**
```js
let watchingList = [];
async function loadWatching(){
  try{
    const s = await getDocs(query(collection(db,'users',currentUser.uid,'list'), where('status','==','watching'), limit(12)));
    watchingList = s.docs
      .sort((x,y)=>(y.data().updatedAt?.seconds||0)-(x.data().updatedAt?.seconds||0))
      .map(d=>entryCard(d.id, d.data()));
  }catch(e){ watchingList = []; }
}
```

## 5. লিস্ট গ্রিড (My List, আমার প্রোফাইল ও অন্যের প্রোফাইলের List ট্যাব এক ফাংশনে)

```js
async function mountListGrid(grid, moreBtn, uid, status='all', pageSize=24){
  if(!grid) return;
  let last = null, first = true;
  const load = async () => {
    moreBtn.disabled = true;
    try{
      const cons = [ ...(status==='all' ? [] : [where('status','==',status)]),
                     ...(last ? [startAfter(last)] : []), limit(pageSize) ];
      const snap = await getDocs(query(collection(db,'users',uid,'list'), ...cons));
      if(snap.docs.length) last = snap.docs[snap.docs.length-1];
      const rows = snap.docs.map(d=>({ id:d.id, e:d.data() }));
      await ensureAnime(rows.filter(r=>!r.e.title && !findAnime(r.id)).map(r=>r.id));
      if(first){ grid.innerHTML = ''; }
      if(first && !rows.length)
        grid.innerHTML = '<div class="empty" style="grid-column:1/-1"><h3>Empty</h3><p>Browse and add anime to your list</p><a href="#/browse" class="btn btn-primary">Browse</a></div>';
      grid.insertAdjacentHTML('beforeend',
        rows.map(r=>cardHTML(entryCard(r.id, r.e), { showStatus: uid===currentUser.uid })).join(''));
      if(uid===currentUser.uid){                           // পুরনো খালি title ধীরে ধীরে ভরে নেওয়া
        rows.filter(r=>!r.e.title && findAnime(r.id)).forEach(r=>{
          const a = findAnime(r.id);
          updateDoc(doc(db,'users',uid,'list',r.id), { title:a.title, poster:a.poster||'' }).catch(()=>{});
        });
      }
      first = false;
      moreBtn.hidden = snap.docs.length < pageSize;
      bindCards();
    }catch(e){ toast('Could not load list: '+(e.code||e.message),'⚠️'); }
    finally{ moreBtn.disabled = false; }
  };
  moreBtn.onclick = load;
  grid.innerHTML = '<div class="loading-wrap" style="grid-column:1/-1"><div class="spinner"></div></div>';
  load();
}
```

**`viewMyList` পুরোটা বদলান:**
```js
function viewMyList(tab){
  const c = userData?.statusCnt || {};
  const n = s => Math.max(0, c[s]||0);
  const counts = { all:n('watching')+n('completed')+n('planning')+n('dropped'),
                   watching:n('watching'), completed:n('completed'), planning:n('planning'), dropped:n('dropped') };
  return `
    <div class="page"><div class="page-pad">
      <h1 class="section-title">My List</h1>
      <div class="tabs">
        ${['all','watching','completed','planning','dropped'].map(t=>
          `<div class="tab ${tab===t?'on':''}" onclick="location.hash='#/list/${t}'">${t[0].toUpperCase()+t.slice(1)} (${counts[t]})</div>`).join('')}
      </div>
      <div class="grid" id="listGrid"></div>
      <div style="text-align:center;margin-top:24px;"><button class="btn btn-ghost" id="listMore" hidden>Load more</button></div>
    </div></div>`;
}
```

**`bindCurrentPage`-এ যোগ করুন:**
```js
if(page==='list') mountListGrid($('#listGrid'), $('#listMore'), currentUser.uid, params[0]||'all');
```

**`viewProfile` (আমার প্রোফাইল):** "My List" অংশের `<div class="grid">...slice(0,12)...</div>` বদলে:
```html
<div class="grid" id="myGrid"></div>
<div style="text-align:center;margin-top:20px;"><button class="btn btn-ghost" id="myMore" hidden>Load more</button></div>
```
এবং `bindMyProfile`-এর শেষে: `mountListGrid($('#myGrid'), $('#myMore'), currentUser.uid, 'all', 12);`

**অন্যের প্রোফাইলের List ট্যাব:** `bindPublicProfile`-এ `else if(kind==='list'){...}` ব্লক বদলান:
```js
} else if(kind==='list'){
  box.innerHTML = '<div class="grid" id="pubGrid"></div><div style="text-align:center;margin-top:20px;"><button class="btn btn-ghost" id="pubMore" hidden>Load more</button></div>';
  mountListGrid($('#pubGrid'), $('#pubMore'), uid, 'all');
}
```

## 6. Profile প্যাচের পরিসংখ্যান-ফাংশন (কাউন্টার থেকে)

পুরনো `entryGenres`, `genreProfile`, `computeArchetype`, `matchPercent` মুছে এগুলো বসান। এখন এগুলো পুরো ইউজার-ডকুমেন্ট (`p`) নেয়, লিস্ট নয়:

```js
function genreProfile(p){
  const cnt = {}, pct = {};
  let total = 0;
  for(const [g,v] of Object.entries(p?.genreCnt || {})) if(v > 0){ cnt[g] = v; total += v; }
  for(const g in cnt) pct[g] = cnt[g] / total * 100;
  return { cnt, pct, total };
}
function computeArchetype(p){
  if((p?.animeCount||0) < 3) return { name:'The Newcomer', emoji:'🌱', desc:'Complete 3 anime to reveal your archetype.' };
  const { pct } = genreProfile(p);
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
function matchPercent(pa, pb){
  const x = genreProfile(pa).pct, y = genreProfile(pb).pct;
  let dot = 0, mx = 0, my = 0;
  new Set([...Object.keys(x), ...Object.keys(y)]).forEach(k=>{
    const u = x[k]||0, v = y[k]||0; dot += u*v; mx += u*u; my += v*v;
  });
  return mx && my ? Math.round(dot / Math.sqrt(mx*my) * 100) : 0;
}
```

`statsTabHTML`-এ তিনটা লাইন বদলান:
- `const list = p.list || {}, ents = Object.values(list);` → মুছে ফেলুন
- `const arch = computeArchetype(list), gp = genreProfile(list);` → `const arch = computeArchetype(p), gp = genreProfile(p);`
- `const cnt = s => ents.filter(e => e.status === s).length;` → `const cnt = s => Math.max(0, p.statusCnt?.[s] || 0);`

`viewPublicProfile`-এর match চিপে: `matchPercent(userData?.list, p.list)` → `matchPercent(userData, p)`

## 7. Firestore Rules (যোগ করুন)

```js
match /users/{uid}/list/{aid} {
  allow read: if signedIn();
  allow create, update: if request.auth.uid == uid
    && request.resource.data.status in ['watching','completed','planning','dropped']
    && request.resource.data.progress is number && request.resource.data.progress >= 0;
  allow delete: if request.auth.uid == uid;
}
```

কোনো নতুন composite index লাগবে না (সব কুয়েরি একক-ফিল্ডের `where` বা ডকুমেন্ট আইডির ক্রমে)।

---

**টেস্ট (এই ক্রমে):**
1. পুরনো লিস্টওয়ালা অ্যাকাউন্টে লগইন করুন → "Upgrading your list…" টোস্ট আসবে। Firebase Console-এ দেখুন `users/{uid}/list/...`-এ এন্ট্রি তৈরি হয়েছে এবং ইউজার-ডকুমেন্ট থেকে `list` ফিল্ড মুছে গেছে।
2. My List-এর ট্যাবের সংখ্যা আগের সাথে মিলছে কি না দেখুন।
3. একটা অ্যানিমে Completed করুন → `animeCount` ১ বাড়বে, `genreCnt`-এ জেনার বাড়বে, আর rank বদলের শর্ত পূরণ হলে rank-up animation চলবে।
4. "Remove" দিন → কাউন্টার কমবে, `idx` থেকে আইডি মুছবে।
5. দ্বিতীয় অ্যাকাউন্ট দিয়ে প্রথমটির List ট্যাব খুলুন।

**সীমাবদ্ধতা:** কাউন্টারগুলো ক্লায়েন্ট থেকে লেখা হয়, তাই কেউ ইচ্ছে করলে নিজের `animeCount` বাড়াতে পারে। এটা আটকাতে সার্ভারে Cloud Function লাগবে, ওটা Firebase-এর ফি-সহ Blaze প্ল্যান চায়।
