# AniTrack — Review সিস্টেম + "Watch on" লিংক

আগের `anitrack-patch.md` (ধাপ ১–১৬) বসানো থাকতে হবে। রিভিউ এখন অ্যানিমের Detail পেজ থেকে লেখা হয়, তাই কমিউনিটির পুরনো রিভিউ-অপশন সরানো হচ্ছে।

**কী পাবেন:** Story / Sound / Art স্লাইডার (০–১০), Overall স্বয়ংক্রিয় গড়, Spoiler ট্যাগ (ঝাপসা টেক্সট, ট্যাপে খোলে), প্রতি ইউজার প্রতি অ্যানিমে একটি রিভিউ (এডিট করা যায়), লাইক = "Helpful", অ্যানিমের গড় রেটিং, আর অফিসিয়াল স্ট্রিমিং প্ল্যাটফর্মের লিংক।

---

## 1. Import

firestore import-এ `where` যোগ করুন।

## 2. CSS (`</style>`-এর আগে)

```css
.rv-rates{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:10px}
.rv-rates span{padding:4px 10px;border-radius:8px;background:var(--surface-2);border:1px solid var(--border);font-size:12px;font-weight:700;color:#cdc9dd}
.rv-rates .rv-overall-chip{background:rgba(251,191,36,.12);color:var(--gold);border-color:transparent}
.spoiler{filter:blur(7px);cursor:pointer;user-select:none;transition:filter .3s}
.rv-form{background:var(--surface);border:1px solid var(--border);border-radius:16px;padding:16px;margin-bottom:16px;max-width:680px}
.rv-slider{display:grid;grid-template-columns:84px 1fr 36px;gap:10px;align-items:center;font-size:13px;font-weight:600;margin-bottom:8px}
.rv-slider input{accent-color:var(--accent)}
.rv-slider b{text-align:right;font-variant-numeric:tabular-nums}
.rv-overall{margin:6px 0 10px;font-size:14px}
.rv-overall b{color:var(--gold);font-size:17px}
.rv-form textarea{width:100%;background:var(--surface-2);border:1px solid var(--border);border-radius:12px;padding:11px 14px;color:var(--text);font-size:14px;min-height:80px;outline:none;margin-bottom:8px;resize:vertical}
.rv-form textarea:focus{border-color:rgba(167,139,250,.55)}
.rv-avg{display:flex;gap:14px;flex-wrap:wrap;margin-bottom:14px;font-size:13px;color:var(--muted)}
.rv-avg b{color:var(--text)}
```

## 3. Utility (`fmt`-এর নিচে)

`esc(0)` খালি স্ট্রিং দেয়, তাই ০ রেটিং ফাঁকা দেখাত। সংখ্যার জন্য আলাদা ফাংশন:

```js
const n1 = v => (+v || 0).toFixed(1).replace(/\.0$/, '');
```

## 4. `viewDetail` — দুটো জায়গা

`status-row`-এর `</div></div>` বন্ধ হওয়ার ঠিক পরে (`info-grid`-এর আগে):

```html
<div class="chips" id="watchLinks" style="margin-top:14px;"></div>
```

`charSection` ডিভের পরে (`</div>` দিয়ে `detail-main` বন্ধ হওয়ার আগে):

```html
<div class="ep-head" style="margin-top:32px;"><h2 style="font-size:17px;font-weight:800;">⭐ Reviews</h2></div>
<div id="reviewSection"><div class="loading-wrap"><div class="spinner"></div></div></div>
```

## 5. `bindCurrentPage`

`if(page==='anime') mountCharacters(params[0]);` বদলান:

```js
if(page==='anime'){
  mountWatchLinks(params[0]);
  mountReviews(params[0]);
  mountCharacters(params[0]);
}
```

## 6. কমিউনিটি কম্পোজার থেকে পুরনো review অপশন সরান

- `viewCommunity`: `<option value="review">⭐ Review</option>` লাইন এবং `<div id="reviewFields" ...>...</div>` ব্লক মুছুন।
- `mountFeed`: `if(typeSel) typeSel.onchange = ...` লাইন মুছুন।
- `mountFeed`-এর `addDoc`-এ `animeId` ও `score` লাইন বদলান: `animeId:null, score:null,`

## 7. নতুন ফাংশন (ফাইলের যেকোনো জায়গায়)

```js
/* ---------- Watch on (অফিসিয়াল প্ল্যাটফর্ম) ---------- */
async function mountWatchLinks(animeId){
  const box = $('#watchLinks'); if(!box) return;
  try{
    const r = await jikan(`https://api.jikan.moe/v4/anime/${animeId}/streaming`);
    const { data } = await r.json();
    const links = (data||[]).filter(s=>/^https?:\/\//.test(s.url));
    box.innerHTML = links.map(s=>
      `<a class="btn btn-ghost btn-sm" href="${esc(s.url)}" target="_blank" rel="noopener noreferrer">▶ ${esc(s.name)}</a>`
    ).join('') || '<span style="color:var(--muted);font-size:12.5px">No official streaming links found</span>';
  }catch(e){ box.innerHTML = ''; }
}

/* ---------- Reviews ---------- */
const RV_LABEL = { story:'📖 Story', sound:'🎵 Sound', art:'🎨 Art' };

function reviewFormHTML(mine){
  const r = mine?.ratings || { story:7, sound:7, art:7 };
  const slider = k => `<label class="rv-slider"><span>${RV_LABEL[k]}</span>
    <input type="range" min="0" max="10" step="0.5" value="${n1(r[k])}" data-rk="${k}"/><b>${n1(r[k])}</b></label>`;
  return `<div class="rv-form">
    ${['story','sound','art'].map(slider).join('')}
    <div class="rv-overall">Overall <b id="rvOverall">–</b> / 10</div>
    <textarea id="rvText" maxlength="2000" placeholder="Write your review (at least 10 characters)...">${esc(mine?.text||'')}</textarea>
    <label class="admin-check"><input type="checkbox" id="rvSpoiler" ${mine?.spoiler?'checked':''}/> Contains spoilers</label>
    <button class="btn btn-primary btn-sm" id="rvPost">${mine?'Update review':'Post review'}</button>
  </div>`;
}

function bindReviewForm(a, mine){
  const vals = () => ['story','sound','art'].map(k => +$(`[data-rk="${k}"]`).value);
  const upd  = () => { $('#rvOverall').textContent = n1(vals().reduce((s,x)=>s+x,0)/3); };
  $$('[data-rk]').forEach(s=>{ s.oninput = ()=>{ s.nextElementSibling.textContent = n1(s.value); upd(); }; });
  upd();
  $('#rvPost').onclick = async ()=>{
    const [story,sound,art] = vals();
    const text = $('#rvText').value.trim().slice(0,2000);
    if(text.length < 10){ AniFX.shake($('#rvText')); toast('Write at least 10 characters','⚠️'); return; }
    const btn = $('#rvPost'); btn.disabled = true;
    const data = {
      type:'review', animeId:+a.id, animeTitle:a.title, animePoster:a.poster||'',
      ratings:{story,sound,art}, score:+(((story+sound+art)/3).toFixed(1)),
      text, spoiler:$('#rvSpoiler').checked
    };
    const id = `r_${currentUser.uid}_${a.id}`;
    try{
      if(mine) await updateDoc(doc(db,'posts',id), { ...data, editedAt:serverTimestamp() });
      else await setDoc(doc(db,'posts',id), {
        ...data, uid:currentUser.uid,
        name:userData?.name||currentUser.displayName||'User',
        photo:avatarRaw({...currentUser,...userData}), imageUrl:null,
        likes:0, comments:0, createdAt:serverTimestamp()
      });
      AniFX.valid($('#rvText'));
      toast(mine?'Review updated':'Review posted','⭐');
      mountReviews(a.id);
    }catch(e){ toast('Failed: '+(e.code||e.message),'⚠️'); btn.disabled = false; }
  };
}

async function mountReviews(animeId){
  const a = findAnime(animeId), sec = $('#reviewSection');
  if(!a || !sec) return;
  let revs = [];
  try{
    const snap = await getDocs(query(collection(db,'posts'), where('animeId','==',+a.id), limit(30)));
    revs = snap.docs.map(d=>({ ...d.data(), id:d.id }))          // id সবার শেষে (spoof ঠেকাতে)
      .filter(p=>p.type==='review' && p.ratings)
      .sort((x,y)=>(y.createdAt?.seconds||0)-(x.createdAt?.seconds||0));
  }catch(e){ sec.innerHTML = '<div class="empty"><p>Failed to load reviews</p></div>'; return; }

  const mine = revs.find(p=>p.uid===currentUser.uid);
  const n = revs.length;
  const mean = k => n ? n1(revs.reduce((s,p)=>s+(+p.ratings[k]||0),0)/n) : '–';
  const overall = n ? n1(revs.reduce((s,p)=>s+(+p.score||0),0)/n) : '–';
  sec.innerHTML = `
    <div class="rv-avg">
      <span>⭐ <b>${overall}</b> (${n} review${n===1?'':'s'})</span>
      <span>📖 <b>${mean('story')}</b></span><span>🎵 <b>${mean('sound')}</b></span><span>🎨 <b>${mean('art')}</b></span>
    </div>
    ${reviewFormHTML(mine)}
    <div class="feed-list" style="margin:0;max-width:680px">
      ${revs.map(p=>postCardHTML(p,{hideAnime:true})).join('') || '<p style="color:var(--muted);font-size:13px">No reviews yet. Be the first!</p>'}
    </div>`;
  bindReviewForm(a, mine);
  bindFeedActions();
}
```

## 8. `postCardHTML` পুরোটা বদলান

যোগ হয়েছে: রেটিং চিপ, Spoiler, `hideAnime` অপশন, `esc()` সর্বত্র (`p.id`, `p.uid`, `imageUrl`, `poster`), আর অ্যানিমে ক্যাটালগে না থাকলেও রিভিউ-কার্ডে `animeTitle` ও `animePoster` দেখানো।

```js
function postCardHTML(p, opts={}){
  const isOwner = currentUser?.uid === p.uid;
  const isAdmin = currentUser?.email === ADMIN_EMAIL;
  const canMod = isOwner || isAdmin;
  const anime = p.animeId
    ? (findAnime(p.animeId) || { id:p.animeId, title:p.animeTitle||'Anime', poster:p.animePoster||'' })
    : null;
  const time = p.createdAt?.toDate?.() || new Date();
  const rt = p.ratings;
  const avatar = esc(p.photo || `https://api.dicebear.com/7.x/adventurer/svg?seed=${p.uid}`);
  const pid = esc(p.id);
  return `
    <article class="post-card" data-id="${pid}">
      <header class="post-head">
        <img class="avatar-sm" src="${avatar}" alt=""/>
        <div class="post-meta">
          <div class="post-user" data-uid="${esc(p.uid)}">${esc(p.name||'User')}</div>
          <div class="post-when">${timeAgo(time)}${p.editedAt?' · edited':''}</div>
        </div>
        ${canMod?`<button class="post-del" data-del="${pid}">🗑️</button>`:''}
      </header>
      ${rt?`<div class="rv-rates"><span class="rv-overall-chip">⭐ ${n1(p.score)}</span>
        <span>📖 ${n1(rt.story)}</span><span>🎵 ${n1(rt.sound)}</span><span>🎨 ${n1(rt.art)}</span></div>`:''}
      ${p.text?`<p class="post-body${p.spoiler?' spoiler':''}"${p.spoiler?' title="Spoiler: tap to reveal"':''}>${esc(p.text).replace(/\n/g,'<br>')}</p>`:''}
      ${p.imageUrl?`<div class="post-image"><img src="${esc(p.imageUrl)}" alt="" loading="lazy"/></div>`:''}
      ${anime && !opts.hideAnime?`<div class="post-review" data-goto-anime="${esc(anime.id)}">
        ${!rt && p.score?`<div class="post-review-score">⭐ ${n1(p.score)}</div>`:''}
        <img src="${esc(anime.poster)}" alt="" class="post-review-poster"/>
        <div>
          <div class="post-review-title">${esc(anime.title)}</div>
          <div class="post-review-sub">${esc(anime.year||'')} · ${esc(anime.episodes||'?')} ep</div>
        </div>
      </div>`:''}
      <footer class="post-foot">
        <button class="post-action" data-like="${pid}">${rt?'👍 Helpful':'❤️'} <span>${p.likes||0}</span></button>
        <button class="post-action" data-comment="${pid}">💬 <span>${p.comments||0}</span></button>
      </footer>
      <div class="post-comments" data-comments-for="${pid}" hidden>
        <div class="comments-list"></div>
        <div class="comment-input" style="display:flex;gap:8px;margin-top:8px;">
          <input type="text" placeholder="Comment..." maxlength="500" style="flex:1;height:36px;background:var(--surface-2);border:1px solid var(--border);border-radius:10px;padding:0 12px;color:var(--text);outline:none;"/>
          <button class="btn btn-primary btn-sm" data-send="${pid}">Send</button>
        </div>
      </div>
    </article>
  `;
}
```

## 9. `bindFeedActions` — দুটো ছোট যোগ

শুরুতে:

```js
$$('.spoiler').forEach(el=>{ el.onclick = ()=>el.classList.remove('spoiler'); });
```

`[data-del]` ব্লকে `deleteDoc` এর পরে (অ্যানিমে পেজে কার্ড সরাতে):

```js
b.closest('.post-card')?.remove();
```

## 10. আগের প্যাচের একটা সংশোধন (ধাপ ১৩)

`mountFeed`-এর snapshot-এ `const p = { id:ch.doc.id, ...ch.doc.data() };` বদলান:

```js
const p = { ...ch.doc.data(), id:ch.doc.id };
```

কারণ: ডকুমেন্টে কেউ নিজে `id` নামে ফিল্ড লিখলে সেটা আসল id-কে ঢেকে দিত। অ্যাডমিন "Delete" চাপলে ভুল পোস্টের id যেত।

## 11. Firestore Rules — `posts` ব্লক বদলান (ধাপ ১৪-এর `posts` অংশ)

```js
function okRating(r){ return r is number && r >= 0 && r <= 10; }
function okReview(d){
  return d.type != 'review' || (
    d.ratings.keys().hasOnly(['story','sound','art'])
    && okRating(d.ratings.story) && okRating(d.ratings.sound) && okRating(d.ratings.art)
    && d.spoiler is bool && d.text.size() <= 2000);
}
match /posts/{p} {
  allow read: if signedIn();
  allow create: if signedIn() && request.resource.data.uid == request.auth.uid
    && request.resource.data.likes == 0 && request.resource.data.comments == 0
    && request.resource.data.get('text','').size() <= 2000
    && okReview(request.resource.data)
    && (request.resource.data.type != 'review'
        || p == 'r_' + request.auth.uid + '_' + string(request.resource.data.animeId));
  allow update: if signedIn() && (
      request.resource.data.diff(resource.data).affectedKeys().hasOnly(['likes','comments'])
      || (resource.data.uid == request.auth.uid && resource.data.type == 'review'
          && request.resource.data.diff(resource.data).affectedKeys()
               .hasOnly(['text','ratings','spoiler','score','editedAt'])
          && okReview(request.resource.data)));
  allow delete: if signedIn() && (resource.data.uid == request.auth.uid || isAdmin());
  match /likes/{u}    { allow read: if signedIn(); allow write: if request.auth.uid == u; }
  match /comments/{c} {
    allow read: if signedIn();
    allow create: if signedIn() && request.resource.data.uid == request.auth.uid;
    allow delete: if isAdmin();
  }
}
```

`p == 'r_' + uid + '_' + animeId` শর্তের কারণে একজন ইউজার একই অ্যানিমের জন্য দ্বিতীয় রিভিউ বানাতে পারবে না। `where('animeId','==',...)` একক-ফিল্ড কুয়েরি, তাই আলাদা composite index লাগবে না।

---

**টেস্ট:** একটা অ্যানিমের পেজে রিভিউ দিন → Spoiler টিক দিয়ে আবার দিন (Update হবে) → অন্য অ্যাকাউন্ট থেকে 👍 Helpful দিন → Community ফিডে রিভিউ-কার্ডে রেটিং চিপ দেখুন।
