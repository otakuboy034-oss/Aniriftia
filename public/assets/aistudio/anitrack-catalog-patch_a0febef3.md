# Aniriftia — অ্যানিমে সংখ্যা বাড়ানো

**কারণ:** `loadCatalog` শুধু `top/anime?limit=25` আনত, তাই Home, Browse ও জেনার ফিল্টার সব ২৫টির ভেতরেই ঘুরত।

**সমাধান:** Home-এ ৪টি সারি (Airing Now, Most Popular, Top Rated, Coming Soon, প্রায় ১০০টি), আর Browse এখন Jikan থেকে সরাসরি পেজ ধরে আনে (জেনার ও সার্চসহ, "Load more" বাটনে অসীম পর্যন্ত)।

> আগের `anitrack-patch.md`-এর **ধাপ ৭-এর `loadCatalog`** এবং **ধাপ ৯ (Browse)** এই ফাইলের কোড দিয়ে বদলে যাচ্ছে। ধাপ ৮-এর `render()` থেকে এই লাইনটা মুছুন:
> `if(page==='browse' && params[0]) await searchJikan(safeDecode(params[0]));`
> (`searchJikan` ফাংশনটা না মুছলেও চলবে, শুধু আর ডাকা হবে না।)

---

## 1. `loadCatalog` বদলান (ধাপ ৭-এর পুরনোটার জায়গায়)

```js
const sleep = ms => new Promise(r => setTimeout(r, ms));
let homeRows = {};
const HOME_SRC = {
  airing:   'seasons/now?limit=25&sfw=true',
  popular:  'top/anime?filter=bypopularity&limit=25&sfw=true',
  top:      'top/anime?limit=25&sfw=true',
  upcoming: 'seasons/upcoming?limit=25&sfw=true'
};
function rebuildCatalog(){
  const m = new Map();
  Object.values(homeRows).flat().forEach(a => m.set(a.id, a));
  catalog = [...m.values()];
}

async function loadCatalog(force=false){
  if(!force){
    try{
      const c = JSON.parse(localStorage.getItem('anitrack:home') || 'null');
      if(c && Date.now() - c.at < 6*3600*1000 && c.rows?.top?.length){
        homeRows = c.rows; rebuildCatalog(); catalogLoaded = true; return catalog;
      }
    }catch(e){ /* নষ্ট ক্যাশ: নেটওয়ার্ক থেকে আনুন */ }
  }
  for(const [k, path] of Object.entries(HOME_SRC)){      // Jikan-এর রেট লিমিট মানতে একটা একটা করে
    try{
      const r = await jikan('https://api.jikan.moe/v4/' + path);
      if(r.ok){
        const { data } = await r.json(), seen = new Set();
        homeRows[k] = (data||[]).filter(a => !seen.has(a.mal_id) && seen.add(a.mal_id)).map(mapAnime);
      }
    }catch(e){}
    await sleep(400);
  }
  rebuildCatalog();
  if(!catalog.length){                                    // সব ফেল করলে অফলাইন ব্যাকআপ
    catalog = [
      {id:16498,mal_id:16498,title:'Attack on Titan',jp:'',poster:'https://cdn.myanimelist.net/images/anime/10/47347.jpg',score:9.0,year:2013,episodes:25,studio:'Wit',genres:['Action'],synopsis:''},
      {id:1535,mal_id:1535,title:'Death Note',jp:'',poster:'https://cdn.myanimelist.net/images/anime/9/9453.jpg',score:8.6,year:2006,episodes:37,studio:'Madhouse',genres:['Thriller'],synopsis:''}
    ];
    homeRows = { top: catalog };
  }
  catalogLoaded = true;
  if(Object.keys(homeRows).length >= 3){                  // আংশিক ফলাফল ক্যাশ করা হয় না
    try{
      const slim = Object.fromEntries(Object.entries(homeRows).map(([k, l]) =>
        [k, l.map(a => ({ ...a, synopsis:(a.synopsis||'').slice(0,400) }))]));
      localStorage.setItem('anitrack:home', JSON.stringify({ at:Date.now(), rows:slim }));
    }catch(e){}
  }
  return catalog;
}
```

পুরনো `anitrack:catalog` কী আর ব্যবহার হবে না। ওটা মুছতে না চাইলেও সমস্যা নেই।

## 2. `neededIds` (ধাপ ৭) — Home-এর "Continue Watching"-এর জন্য এক লাইন যোগ

```js
if(page==='home') return Object.entries(userData?.list||{}).filter(([,e])=>e.status==='watching').map(([id])=>id).slice(0,10);
```

## 3. `viewHome` — সারিগুলো বদলান

শুরুর দিকে এই দুটো লাইন:
```js
const trending = catalog.slice(0,10);
const top = [...catalog].sort((a,b)=>(b.score||0)-(a.score||0)).slice(0,10);
```
বদলে লিখুন:
```js
const rows = [['Airing Now',homeRows.airing],['Most Popular',homeRows.popular],
              ['Top Rated',homeRows.top],['Coming Soon',homeRows.upcoming]].filter(([,l])=>l?.length);
```

`const featured = catalog[0];` বদলে লিখুন (প্রতিদিন আলাদা অ্যানিমে হিরোতে আসবে):
```js
const featured = (homeRows.top || catalog)[new Date().getDate() % 10] || catalog[0];
```

আর HTML-এর `Trending Now` ও `Top Rated` দুটো `<div class="row">` ব্লক মুছে সেখানে বসান:
```js
${rows.map(([title, list]) => `
  <div class="row">
    <div class="row-head"><h2 class="row-title">${title}</h2></div>
    <div class="row-scroll">${list.map(a=>cardHTML(a)).join('')}</div>
  </div>`).join('')}
```

## 4. Browse — `browseState` ও `viewBrowse` পুরোটা বদলান

```js
const GENRES = [['All',0],['Action',1],['Adventure',2],['Comedy',4],['Drama',8],['Fantasy',10],
  ['Horror',14],['Mystery',7],['Romance',22],['Sci-Fi',24],['Slice of Life',36],
  ['Sports',30],['Supernatural',37],['Suspense',41]];
const browse = { q:'', genre:0, page:1, more:false, busy:false, seq:0, seen:new Set() };

function viewBrowse(){
  return `
    <div class="page"><div class="page-pad">
      <h1 class="section-title">Browse <span class="count" id="browseCount"></span></h1>
      <div class="chips" id="genreChips" style="margin-bottom:20px;">
        ${GENRES.map(([n,id])=>`<button class="chip" data-gid="${id}">${n}</button>`).join('')}
      </div>
      <div class="grid" id="browseGrid"></div>
      <div style="text-align:center;margin-top:24px;"><button class="btn btn-ghost" id="browseMore" hidden>Load more</button></div>
    </div></div>`;
}

function mountBrowse(q){
  browse.q = q || '';
  const sync = () => $$('#genreChips .chip').forEach(c => c.classList.toggle('on', +c.dataset.gid === browse.genre));
  sync();
  $$('#genreChips .chip').forEach(c => { c.onclick = () => { browse.genre = +c.dataset.gid; sync(); fetchBrowse(true); }; });
  $('#browseMore').onclick = () => fetchBrowse(false);
  fetchBrowse(true);
}

async function fetchBrowse(reset){
  const grid = $('#browseGrid'), more = $('#browseMore');
  if(!grid) return;
  if(reset){
    browse.seq++; browse.page = 1; browse.seen = new Set(); browse.more = false;
    grid.innerHTML = '<div class="loading-wrap" style="grid-column:1/-1"><div class="spinner"></div></div>';
    more.hidden = true;
  } else if(browse.busy || !browse.more) return;

  const seq = browse.seq; browse.busy = true; more.disabled = true;
  const p = new URLSearchParams({ page:browse.page, limit:24, sfw:'true' });
  if(browse.q) p.set('q', browse.q); else { p.set('order_by','members'); p.set('sort','desc'); }
  if(browse.genre) p.set('genres', browse.genre);
  try{
    const r = await jikan('https://api.jikan.moe/v4/anime?' + p);
    if(!r.ok) throw new Error('Jikan ' + r.status);
    const { data, pagination } = await r.json();
    if(seq !== browse.seq) return;                       // নতুন সার্চ/জেনার এসে গেছে
    const items = (data||[]).map(mapAnime).filter(a => !browse.seen.has(a.id));
    items.forEach(a => { browse.seen.add(a.id); if(!findAnime(a.id)) catalog.push(a); });
    if(reset) grid.innerHTML = '';
    grid.insertAdjacentHTML('beforeend', items.map(a => cardHTML(a)).join(''));
    if(!browse.seen.size) grid.innerHTML = '<div class="empty" style="grid-column:1/-1"><h3>Nothing found</h3></div>';
    browse.more = !!pagination?.has_next_page; browse.page++;
    bindCards();
    $('#browseCount').textContent = browse.seen.size;
  }catch(e){
    if(seq === browse.seq){
      if(reset) grid.innerHTML = '<div class="empty" style="grid-column:1/-1"><h3>Could not load</h3><p>Check your connection and try again</p></div>';
      toast('Load failed', '⚠️');
    }
  }finally{
    if(seq === browse.seq){ browse.busy = false; more.disabled = false; more.hidden = !browse.more; }
  }
}
```

## 5. `render()` ও `bindCurrentPage`

`render()`-এর `switch`-এ browse লাইন:
```js
case 'browse': content = viewBrowse(); break;
```

`bindCurrentPage`-এ যোগ করুন:
```js
if(page==='browse') mountBrowse(params[0] ? safeDecode(params[0]) : '');
```

(পুরনো `let browseState = {...}` লাইন এবং `.chip[data-genre]` হ্যান্ডলার ব্লক মুছে ফেলুন।)

---

**টেস্ট:** Home-এ চারটা সারি দেখা যাবে → Browse-এ "Load more" চাপলে আরও ২৪টি আসবে → জেনার চিপ চাপলে সেই জেনারের জনপ্রিয় অ্যানিমে আসবে → উপরের সার্চে লিখে Enter দিলে নামে খুঁজবে।

**সীমাবদ্ধতা:** Jikan একটা ফ্রি পাবলিক API, প্রতি সেকেন্ডে আনুমানিক ৩টি রিকোয়েস্ট নেয়। প্রথমবার Home লোড হতে কয়েক সেকেন্ড লাগতে পারে (৪টি সারি একটা একটা করে আসে)। এরপর ৬ ঘণ্টা ক্যাশ থেকে সাথে সাথে খোলে। ব্যবহারকারী অনেক হলে ভবিষ্যতে এই ডেটা নিজের Firestore বা Cloud Function-এ ক্যাশ করা ভালো।
