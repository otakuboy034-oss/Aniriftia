# AniTrack — patch (বাগ ফিক্স + অ্যানিমেশন)

আগে `anitrack-fx.js` যোগ করুন: `<script type="module">`-এর **আগে**
`<script src="anitrack-fx.js"></script>` (অথবা ফাইলের কোড একটা সাধারণ `<script>`-এ পেস্ট)।
নিচের প্রতিটি অংশ আপনার কোডের সংশ্লিষ্ট অংশ **বদলে** দেবে।

---

## 1. Import (ফাইলের শুরুতে)

```js
import { getAuth, GoogleAuthProvider, signInWithPopup, signInWithRedirect,
  getRedirectResult, signOut, onAuthStateChanged }
  from 'https://www.gstatic.com/firebasejs/10.12.0/firebase-auth.js';
// firestore import-এ যোগ করুন: deleteField, writeBatch, runTransaction
```

## 2. CSS (`</style>`-এর আগে)

```css
.same-route .page{animation:none}
.login-gate>*{animation:fade .6s both}
.login-gate>*:nth-child(2){animation-delay:.1s}
.login-gate>*:nth-child(3){animation-delay:.2s}
@keyframes badgeIn{from{opacity:0;transform:scale(.6)}to{opacity:1;transform:none}}
.rank-badge{animation:badgeIn .5s cubic-bezier(.2,1.4,.4,1) both}
.same-route .rank-badge{animation:none}
@media(prefers-reduced-motion:reduce){.rank-badge{animation:none}.login-gate>*{animation:none}}
```

## 3. Global state (`let catalogLoaded` লাইনের পরে)

```js
let authReady = false, lastLevel = null, renderToken = 0, lastRoute = '';
const safeDecode = s => { try{ return decodeURIComponent(s); }catch(e){ return s; } };
```

## 4. `avatarOf` বদলান (stored XSS বন্ধ)

`photo`, `uid` ইত্যাদি Firestore থেকে আসে এবং ইউজার নিজে লিখতে পারে। এগুলো HTML attribute-এ escape ছাড়া বসছিল।

```js
const avatarOf  = u => esc(u?.avatar || u?.photo || `https://api.dicebear.com/7.x/adventurer/svg?seed=${u?.uid||'default'}`);
const avatarRaw = u => u?.avatar || u?.photo || '';   // ডেটাবেসে লেখার জন্য (escape ছাড়া)
```

**গুরুত্বপূর্ণ:** যেসব জায়গায় `photo:avatarOf(...)` ডেটাবেসে লেখা হয় (`mountFeed`-এর `addDoc(posts)`, কমেন্টের `addDoc`, Follow-এর `setDoc`), সেখানে `photo:avatarRaw(...)` করুন। না হলে escape করা টেক্সট সেভ হয়ে দুইবার escape হবে।

এছাড়া এই জায়গাগুলোতে `esc()` বসান:
- `postCardHTML`: `src="${p.photo||...}"` → `esc(p.photo)`, `${p.imageUrl}` → `${esc(p.imageUrl)}`, `⭐ ${p.score}` → `⭐ ${esc(p.score)}`, `data-uid="${p.uid}"` → `esc(p.uid)`
- কমেন্ট (`c.photo`, `c.uid`), followers লিস্ট (`u.photo`), favorites (`c.image`): সব `esc(...)`
- `viewPublicProfile`: `const isAdminUser = p.role === 'admin';` (নিচে ৫ দেখুন)

## 5. Auth ব্লক (`loginGoogle`, `logout`, `onAuthStateChanged` বদলান)

বাগ: নতুন ইউজারের doc `onAuthStateChanged`-এর পরে তৈরি হতো, তাই প্রথম লগইনে `userData = null` থেকে যেত। ইমেইলও সবার জন্য পাবলিক doc-এ থাকত।

```js
async function loginGoogle(){
  try{ await signInWithPopup(auth, provider); }
  catch(e){
    if(['auth/popup-closed-by-user','auth/cancelled-popup-request'].includes(e.code)) return;
    if(['auth/popup-blocked','auth/operation-not-supported-in-this-environment'].includes(e.code))
      return signInWithRedirect(auth, provider);
    toast('Login failed: '+e.code,'⚠️');
  }
}
getRedirectResult(auth).catch(e=>toast('Login failed: '+e.code,'⚠️'));

function logout(){
  lastLevel = null;
  try{ sessionStorage.removeItem('welcomed'); }catch(e){}
  return signOut(auth);
}

async function ensureUserDoc(u){
  const ref = doc(db,'users',u.uid);
  let snap = await getDoc(ref), isNew = false;
  if(!snap.exists()){
    isNew = true;
    await setDoc(ref,{
      uid:u.uid, name:(u.displayName||'User').slice(0,24),
      photo:u.photoURL||'', avatar:u.photoURL||'',
      role:'user', bio:'', nameSet:false,          // email রাখা হচ্ছে না
      animeCount:0, episodes:0, reviews:0, followers:0, following:0,
      list:{}, createdAt:serverTimestamp()
    });
    snap = await getDoc(ref);
  }
  return { data:snap.data(), isNew };
}

function afterLogin(isNew){
  try{
    if(!sessionStorage.getItem('welcomed')){
      sessionStorage.setItem('welcomed','1');
      AniFX.welcome(userData?.name || currentUser.displayName, {firstTime:isNew});
    }
  }catch(e){}
  if(isNew || userData?.nameSet === false) setTimeout(()=>askName(true), 3000);
  checkRankChange();
}

onAuthStateChanged(auth, async (u)=>{
  currentUser = u; userData = null;
  if(u){
    try{
      const { data, isNew } = await ensureUserDoc(u);
      userData = data; authReady = true;
      await render();
      afterLogin(isNew);
      return;
    }catch(e){ toast('Could not load profile: '+(e.code||e.message),'⚠️'); }
  }
  authReady = true;
  render();
});
```

পুরনো ইউজারের doc থেকে `email` ফিল্ড একবার মুছে দিন (Firebase Console বা script)। অ্যাডমিন ব্যাজ এখন `role === 'admin'` দিয়ে চলে, ওই ফিল্ড Console থেকে বসাতে হবে।

## 6. Rank ও level hook (`prestigeBadge`-এর পরে)

```js
function rankInfo(level){
  const r = getRank(level);
  return { id:r.name, name:r.name, emoji:r.emoji, color:r.color,
           level: r === UNRANKED ? 0 : RANKS.indexOf(r) + 1 };
}
function checkRankChange(){
  if(!currentUser || !userData || typeof userData.animeCount !== 'number') return;
  const lvl = Level.levelFrom(userData.animeCount);
  AniFX.watchRank(currentUser.uid, rankInfo(lvl));
  if(lastLevel !== null && lvl > lastLevel && rankInfo(lvl).id === rankInfo(lastLevel).id)
    AniFX.levelUp(lvl);
  lastLevel = lvl;
}
function animateStats(){
  $$('.lc-fill').forEach(el=>AniFX.fill(el, parseFloat(el.style.width)||0));
  $$('.lc-stats b,.pub-stats b').forEach(el=>{
    const n = +el.textContent.replace(/\D/g,''); el.textContent = '0'; AniFX.countUp(el, n);
  });
}
```

## 7. Jikan ও catalog (`loadCatalog` বদলান + নতুন ফাংশন)

বাগ: ক্যাশ নষ্ট হলে `JSON.parse` অ্যাপ বুটেই ভেঙে দিত। ক্যাটালগে মাত্র ২৫টি অ্যানিমে, তাই লিস্টের বাকিগুলো লুকিয়ে যেত ও Detail পেজে "Not found" আসত। সার্চও শুধু ওই ২৫টিতে চলত।

```js
async function jikan(url, tries=3){
  for(let i=0;i<tries;i++){
    const r = await fetch(url);
    if(r.status !== 429) return r;
    await new Promise(s=>setTimeout(s, 1000*(i+1)));
  }
  throw new Error('Jikan rate limit');
}
const mapAnime = a => ({
  id:a.mal_id, mal_id:a.mal_id, title:a.title_english||a.title, jp:a.title_japanese||'',
  poster:a.images?.jpg?.large_image_url||a.images?.jpg?.image_url||'',
  score:a.score||0, year:a.year||null, episodes:a.episodes||0,
  studio:a.studios?.[0]?.name||'—', genres:(a.genres||[]).map(g=>g.name), synopsis:a.synopsis||''
});

async function loadCatalog(force=false){
  if(!force){
    try{
      const cached = JSON.parse(localStorage.getItem('anitrack:catalog')||'null');
      const at = +(localStorage.getItem('anitrack:catalogAt')||0);
      if(Array.isArray(cached) && cached.length && Date.now()-at < 6*60*60*1000){
        catalog = cached; catalogLoaded = true; return catalog;
      }
    }catch(e){ /* নষ্ট ক্যাশ: নেটওয়ার্ক থেকে আনুন */ }
  }
  try{
    const r = await jikan('https://api.jikan.moe/v4/top/anime?limit=25');
    if(!r.ok) throw new Error('Jikan down');
    const { data } = await r.json();
    catalog = data.map(mapAnime); catalogLoaded = true;
    try{
      localStorage.setItem('anitrack:catalog', JSON.stringify(catalog));
      localStorage.setItem('anitrack:catalogAt', String(Date.now()));
    }catch(e){}
  }catch(e){
    if(!catalog.length){
      catalog = [
        {id:16498,mal_id:16498,title:'Attack on Titan',jp:'',poster:'https://cdn.myanimelist.net/images/anime/10/47347.jpg',score:9.0,year:2013,episodes:25,studio:'Wit',genres:['Action'],synopsis:''},
        {id:1535,mal_id:1535,title:'Death Note',jp:'',poster:'https://cdn.myanimelist.net/images/anime/9/9453.jpg',score:8.6,year:2006,episodes:37,studio:'Madhouse',genres:['Thriller'],synopsis:''}
      ];
      catalogLoaded = true;
    }
  }
  return catalog;
}

async function ensureAnime(ids){            // ক্যাটালগে না থাকা অ্যানিমে আইডি ধরে আনে
  const missing = [...new Set(ids)].filter(id=>id && !findAnime(id)).slice(0,12);
  for(const id of missing){
    try{
      const r = await jikan(`https://api.jikan.moe/v4/anime/${id}`);
      if(r.ok){ const { data } = await r.json(); catalog.push(mapAnime(data)); }
    }catch(e){}
  }
}
async function searchJikan(q){
  try{
    const r = await jikan(`https://api.jikan.moe/v4/anime?q=${encodeURIComponent(q)}&limit=20&sfw=true`);
    if(!r.ok) return;
    const { data } = await r.json();
    data.map(mapAnime).forEach(a=>{ if(!findAnime(a.id)) catalog.push(a); });
  }catch(e){}
}
function neededIds(page, params){
  if(page==='anime') return [params[0]];
  if(page==='list')  return Object.keys(userData?.list||{});
  if(page==='profile') return Object.keys(userData?.list||{}).slice(0,12);
  return [];
}
```

`mountCharacters`-এর `fetch('https://api.jikan.moe/...')` লাইনও `jikan('https://api.jikan.moe/...')` করুন (429 সামলাতে)।

## 8. `render()` বদলান

বাগ: লগইনে প্রতিবার ঘুরে আসা ইউজারও এক ঝলক Login gate দেখত। একসাথে চলা `render()` একে অপরকে ওভাররাইট করত। কমিউনিটি থেকে বেরোলেও Firestore listener চালু থাকত। প্রতিবার পেজের fade ও badge animation আবার চলত।

```js
async function render(){
  const { page, params } = parseHash();
  const token = ++renderToken;
  const root = $('#root');
  if(!authReady){
    root.innerHTML = '<div class="loading-wrap" style="min-height:100vh"><div class="spinner"></div></div>';
    return;
  }
  const header = buildHeader(page);
  if(!currentUser){ root.innerHTML = header + viewLoginGate(); bindHeader(); return; }
  if(page !== 'community' && feedUnsub){ feedUnsub(); feedUnsub = null; }
  if(!catalogLoaded) await loadCatalog();

  let content = '';
  try{
    if(page==='browse' && params[0]) await searchJikan(safeDecode(params[0]));
    await ensureAnime(neededIds(page, params));
    /* আপনার আগের switch(page){...} ব্লকটা হুবহু এখানে রাখুন
       (শুধু 'browse' লাইন: content = viewBrowse(params[0]?safeDecode(params[0]):''); ) */
  }catch(e){
    console.error(e);
    content = `<div class="page"><div class="page-pad"><div class="empty"><h3>Error</h3><p>${esc(e.message)}</p></div></div></div>`;
  }
  if(token !== renderToken) return;          // নতুন render এসে গেছে

  const same = location.hash === lastRoute; lastRoute = location.hash;
  root.classList.toggle('same-route', same);
  root.innerHTML = header + content;
  bindHeader(); bindCurrentPage(page, params); onScrollHeader();
  if(!same) animateStats();
}
```

## 9. Browse সার্চ বাগ

বাগ: `viewBrowse`-এ `if(q) browseState.q = q;` — URL-encoded টেক্সট বসত এবং ফিল্টার আর কখনো মুছত না। প্রথম লাইন বদলান:

```js
browseState.q = q || '';     // (q এখন render() থেকে decode হয়ে আসে)
```

## 10. লিস্ট ও প্রগ্রেস (`setAnimeStatus`, `updateProgress`, `recalcAndSave` বদলান)

বাগ: (ক) `episodes = 0` হলে `progress >= 0` সত্য, ফলে সাথে সাথে Completed। (খ) `{...list}` shallow copy হওয়ায় সেভ ব্যর্থ হলেও লোকাল ডেটা বদলে যেত। (গ) পুরো `list` overwrite করায় দুই ডিভাইসে ডেটা হারাত। (ঘ) একবার দেখা এপিসোড আর কমানো যেত না।

```js
async function saveEntry(animeId, entry){            // entry = null হলে মুছে ফেলে
  const list = { ...(userData?.list||{}) };
  if(entry) list[animeId] = entry; else delete list[animeId];
  const vals = Object.values(list);
  const animeCount = vals.filter(e=>e.status==='completed').length;
  const episodes   = vals.reduce((s,e)=>s+(e.progress||0),0);
  await updateDoc(doc(db,'users',currentUser.uid), {
    [`list.${animeId}`]: entry ? { ...entry, updatedAt:serverTimestamp() } : deleteField(),
    animeCount, episodes
  });
  userData = { ...userData, list, animeCount, episodes };
  checkRankChange();
}

async function setAnimeStatus(animeId, status){
  const a = findAnime(animeId); if(!a || !currentUser) return;
  try{
    if(status==='none') await saveEntry(animeId, null);
    else{
      const e = { progress:0, ...(userData?.list?.[animeId]||{}), status };
      if(status==='completed' && a.episodes>0) e.progress = a.episodes;
      await saveEntry(animeId, e);
    }
    toast('Updated','✅'); render();
  }catch(err){ toast('Save failed: '+(err.code||err.message),'⚠️'); }
}

async function updateProgress(animeId, ep){
  const a = findAnime(animeId); if(!a || !currentUser) return;
  const e = { status:'watching', progress:0, ...(userData?.list?.[animeId]||{}) };
  e.progress = Math.max(0, ep === e.progress ? ep-1 : ep);   // শেষ এপিসোডে আবার চাপলে undo
  if(a.episodes>0 && e.progress>=a.episodes) e.status = 'completed';
  else if(e.status==='completed' || e.status==='planning' || !e.status) e.status = 'watching';
  try{
    await saveEntry(animeId, e);
    toast(e.progress < ep ? `Episode ${ep} unmarked` : `Episode ${ep} watched`, '✅');
    render();
  }catch(err){ toast('Save failed: '+(err.code||err.message),'⚠️'); }
}
```

## 11. নাম (username) — `prompt()` বাদ, অ্যানিমেটেড মডাল

`bindMyProfile`-এ `en.onclick = async ()=>{...prompt...}` পুরোটা বদলে লিখুন: `if(en) en.onclick = ()=>askName(false);`

```js
function askName(first=false){
  const ov = document.createElement('div');
  ov.className = 'fx-layer'; ov.style.cursor = 'default';
  ov.innerHTML = `<div class="fx-stage" style="width:min(380px,92vw)">
    <h2 style="font-size:22px;font-weight:800;margin-bottom:6px">${first?'Choose your name':'Change name'}</h2>
    <p class="fx-sub" style="animation:none">2–24 characters · letters, numbers, space _ . -</p>
    <input class="admin-input" id="nameIn" maxlength="24" autocomplete="off" style="text-align:center;font-size:16px;margin:12px 0"/>
    <div style="display:flex;gap:8px;justify-content:center">
      <button class="btn btn-primary btn-sm" id="nameOk">Save</button>
      ${first?'':'<button class="btn btn-ghost btn-sm" id="nameNo">Cancel</button>'}
    </div></div>`;
  document.body.appendChild(ov);
  requestAnimationFrame(()=>ov.classList.add('in'));
  const inp = ov.querySelector('#nameIn');
  inp.value = userData?.name || ''; inp.focus(); inp.select();
  const close = ()=>{ ov.classList.remove('in'); setTimeout(()=>ov.remove(),350); };
  const save = async ()=>{
    const n = inp.value.trim().replace(/\s+/g,' ');
    if(!/^[\p{L}\p{N} _.\-]{2,24}$/u.test(n)){ AniFX.shake(inp); return; }
    AniFX.valid(inp);
    try{ await updateUserData({ name:n, nameSet:true }); }
    catch(e){ AniFX.shake(inp); toast('Save failed','⚠️'); return; }
    setTimeout(close,500); render(); toast('Name updated','✏️');
  };
  ov.querySelector('#nameOk').onclick = save;
  inp.onkeydown = e=>{ if(e.key==='Enter') save(); };
  const no = ov.querySelector('#nameNo'); if(no) no.onclick = close;
}
```

## 12. Follow ও Like (অ্যাটমিক — `writeBatch`)

`bindPublicProfile`-এর `fb.onclick`-এর ভেতরের `if(following){...}else{...}` বদলান:

```js
const batch = writeBatch(db);
const meRef = doc(db,'users',currentUser.uid), themRef = doc(db,'users',uid);
if(following){
  batch.delete(doc(db,'users',uid,'followers',currentUser.uid));
  batch.delete(doc(db,'users',currentUser.uid,'following',uid));
  batch.update(themRef,{followers:increment(-1)});
  batch.update(meRef,{following:increment(-1)});
}else{
  batch.set(doc(db,'users',uid,'followers',currentUser.uid),{
    uid:currentUser.uid, name:userData?.name||currentUser.displayName,
    photo:avatarRaw({...currentUser,...userData}), at:serverTimestamp() });
  batch.set(doc(db,'users',currentUser.uid,'following',uid),{uid,at:serverTimestamp()});
  batch.update(themRef,{followers:increment(1)});
  batch.update(meRef,{following:increment(1)});
}
await batch.commit();
```

`bindFeedActions`-এ `$$('[data-like]')` ব্লক বদলান:

```js
$$('[data-like]').forEach(b=>{
  b.onclick = async ()=>{
    if(b.disabled) return; b.disabled = true;
    try{
      const id = b.dataset.like, likeRef = doc(db,'posts',id,'likes',currentUser.uid);
      const had = (await getDoc(likeRef)).exists(), batch = writeBatch(db);
      if(had){ batch.delete(likeRef); batch.update(doc(db,'posts',id),{likes:increment(-1)}); }
      else{ batch.set(likeRef,{uid:currentUser.uid,at:serverTimestamp()}); batch.update(doc(db,'posts',id),{likes:increment(1)}); }
      await batch.commit();
    }catch(e){ toast('Failed: '+(e.code||e.message),'⚠️'); }
    finally{ b.disabled = false; }
  };
});
```

## 13. Feed `onSnapshot` (`mountFeed`-এর শেষ অংশ বদলান)

বাগ: যেকোনো লাইক বা পোস্টে পুরো ফিড আবার আঁকা হতো, তাই খোলা কমেন্ট বক্স ও অর্ধেক লেখা কমেন্ট মুছে যেত।

```js
if(feedUnsub) feedUnsub();
feedUnsub = onSnapshot(
  query(collection(db,'posts'), orderBy('createdAt','desc'), limit(30)),
  snap=>{
    const list = $('#feedList'); if(!list) return;
    list.querySelectorAll('.loading-wrap,.empty').forEach(x=>x.remove());
    snap.docChanges().forEach(ch=>{
      const p = { ...ch.doc.data(), id:ch.doc.id };   // id সবার শেষে, নইলে ডকের নিজের 'id' ফিল্ড ঢেকে দেয়
      const el = list.querySelector(`.post-card[data-id="${p.id}"]`);
      if(ch.type==='removed'){ el?.remove(); return; }
      if(el){                                   // শুধু কাউন্টার আপডেট
        el.querySelector('[data-like] span').textContent = p.likes||0;
        el.querySelector('[data-comment] span').textContent = p.comments||0;
        return;
      }
      const t = document.createElement('div'); t.innerHTML = postCardHTML(p);
      list.insertBefore(t.firstElementChild, list.children[ch.newIndex] || null);
    });
    if(!list.querySelector('.post-card'))
      list.innerHTML = '<div class="empty"><h3>No posts yet</h3><p>Be the first to post!</p></div>';
    bindFeedActions();
  }
);
```

কমেন্ট লোডের `getDocs(collection(db,'posts',ID,'comments'))` দুই জায়গায় `getDocs(query(collection(...), orderBy('createdAt')))` করুন (ক্রম ঠিক রাখতে)।

## 14. Firestore Rules (ক্লায়েন্টের চেক সিকিউরিটি নয়, এগুলো আসল সুরক্ষা)

```js
function signedIn(){ return request.auth != null; }
function isAdmin(){
  return signedIn() && request.auth.token.email == 'lawlie147@gmail.com'
      && request.auth.token.email_verified == true;
}
match /users/{uid} {
  allow read: if signedIn();
  allow create: if request.auth.uid == uid && request.resource.data.role == 'user';
  allow update: if (request.auth.uid == uid
      && !request.resource.data.diff(resource.data).affectedKeys().hasAny(['role','uid','followers']))
    || (request.auth.uid != uid
      && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['followers'])
      && math.abs(request.resource.data.followers - resource.data.followers) == 1);
  // followers / following / favorites সাবকালেকশন আগের নিয়মে রাখুন
}
match /config/{d}  { allow read: if signedIn(); allow write: if isAdmin(); }
match /notices/{d} { allow read: if signedIn(); allow write: if isAdmin(); }
match /posts/{p} {
  allow read: if signedIn();
  allow create: if signedIn() && request.resource.data.uid == request.auth.uid
    && request.resource.data.likes == 0 && request.resource.data.comments == 0
    && request.resource.data.get('text','').size() <= 2000;
  allow update: if signedIn()
    && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['likes','comments']);
  allow delete: if signedIn() && (resource.data.uid == request.auth.uid || isAdmin());
  match /likes/{u}    { allow read: if signedIn(); allow write: if request.auth.uid == u; }
  match /comments/{c} {
    allow read: if signedIn();
    allow create: if signedIn() && request.resource.data.uid == request.auth.uid;
    allow delete: if isAdmin();
  }
}
```

## 15. Unique username (ধাপ ১১-এর সাথে)

প্রতিটি নাম `usernames/{নাম}` ডকুমেন্টে রিজার্ভ হয় (ছোট হাতের অক্ষর, space → `_`)। Transaction থাকায় দুজন একসাথে একই নাম নিতে পারে না। পুরনো ইউজারদের নাম প্রথমবার বদলানোর সময় রিজার্ভ হবে, তার আগে নয়।

নতুন ফাংশন যোগ করুন:

```js
async function claimUsername(n){
  const key = n.toLowerCase().replace(/\s+/g,'_');
  const me = currentUser.uid, userRef = doc(db,'users',me);
  await runTransaction(db, async tx=>{
    const nref = doc(db,'usernames',key);
    const nsnap = await tx.get(nref), usnap = await tx.get(userRef);
    if(nsnap.exists() && nsnap.data().uid !== me) throw new Error('taken');
    const old = usnap.data()?.usernameKey;
    if(old && old !== key) tx.delete(doc(db,'usernames',old));
    if(!nsnap.exists()) tx.set(nref,{uid:me});
    tx.update(userRef,{ name:n, usernameKey:key, nameSet:true });
  });
  userData = { ...userData, name:n, usernameKey:key, nameSet:true };
}
```

`askName`-এর `save` ফাংশনে দুটো জায়গা বদলান:

```js
// ১) যাচাই: কমপক্ষে একটা অক্ষর বা সংখ্যা থাকতে হবে ("..", "__" আটকাতে)
if(!/^[\p{L}\p{N} _.\-]{2,24}$/u.test(n) || !/[\p{L}\p{N}]/u.test(n)){ AniFX.shake(inp); return; }

// ২) সেভ:
try{ await claimUsername(n); }
catch(e){
  AniFX.shake(inp);
  toast(e.message === 'taken' ? 'That name is taken' : 'Save failed', '⚠️');
  return;
}
```

Rules যোগ করুন:

```js
match /usernames/{n} {
  allow read: if signedIn();
  allow create: if signedIn() && request.resource.data.uid == request.auth.uid
                && request.resource.data.keys().hasOnly(['uid']);
  allow update: if false;
  allow delete: if signedIn() && resource.data.uid == request.auth.uid;
}
```

## 16. Public profile-এর List ট্যাব

বাগ: ক্যাটালগে না থাকা অ্যানিমে লুকিয়ে যেত, আর কার্ডে প্রোফাইলের মালিকের বদলে আপনার নিজের স্ট্যাটাস দেখাত। `bindPublicProfile`-এ `else if(kind==='list'){...}` ব্লক পুরোটা বদলান:

```js
} else if(kind==='list'){
  const snap = await getDoc(doc(db,'users',uid));
  const ids = Object.keys(snap.data()?.list||{});
  await ensureAnime(ids.slice(0,12));
  const entries = ids.slice(0,12).map(id=>findAnime(id)).filter(Boolean);
  box.innerHTML = entries.length
    ? `<div class="grid">${entries.map(a=>cardHTML(a,{showStatus:false})).join('')}</div>`
      + (ids.length>12 ? `<p style="color:var(--muted);font-size:12.5px;margin-top:12px">Showing 12 of ${ids.length}</p>` : '')
    : '<div class="empty"><h3>List is empty</h3></div>';
  bindCards();
}
```

প্রথম ১২টি দেখানোর কারণ: Jikan প্রতি সেকেন্ডে আনুমানিক ৩টি রিকোয়েস্ট নেয়, তাই বেশি আনলে ট্যাব ধীরে খুলবে।

---

**সীমাবদ্ধতা:** `animeCount` ক্লায়েন্ট থেকে লেখা হয়, তাই কেউ চাইলে নিজের সংখ্যা বাড়াতে পারে। পুরোপুরি ঠেকাতে Cloud Function লাগবে। Rules দিয়ে শুধু `role`, `followers` ও অন্যের ডেটা সুরক্ষিত হলো।
