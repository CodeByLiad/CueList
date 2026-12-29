# -*- coding: utf-8 -*-
"""CueList — The Road Ahead. The app, as runtime JS."""

JS = r"""
const ROAD=__ROAD__, ITEMS=__ITEMS__, THEMES=__THEMES__, ICON=__ICON__;
const BY={}; ITEMS.forEach(x=>BY[x.t]=x);
const app=document.getElementById('app');
const esc=s=>String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;');
const ic=(n,s=22)=>`<svg class="i" width="${s}" height="${s}" viewBox="0 0 24 24" fill="none"
  stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
  aria-hidden="true">${ICON[n]}</svg>`;
const slug=t=>t.toLowerCase().replace(/[^a-z0-9]+/g,'-').replace(/^-|-$/g,'');
const wide=t=>`<svg class="w" viewBox="0 0 300 170" preserveAspectRatio="xMidYMid slice"
  role="img" aria-label="Artwork for ${esc(t)}"><use href="#w-${slug(t)}"/></svg>`;
const post=t=>`<svg class="p" viewBox="0 0 100 150" preserveAspectRatio="xMidYMid slice"
  role="img" aria-label="Artwork for ${esc(t)}"><use href="#p-${slug(t)}"/></svg>`;

let cur=BY['Severance'], state='dated', filt='All', from='home', name='home';
const STATUS=['Wishlist','Watching','Watched','On hold','Dropped'];
const SERVICES=__SERVICES__;
const mine=()=>ITEMS.filter(x=>filt==='All'||x.status===filt);
const waiting=()=>ITEMS.filter(x=>x.seen>0&&x.seen<x.eps&&
  (x.status==='Watching'||x.status==='On hold')).sort((a,b)=>(a.eps-a.seen)-(b.eps-b.seen));
const ready=()=>['Arcane','Panchayat','Spirited Away','Vinland Saga','The Boys','Severance'].map(t=>BY[t]);

/* ------------------------------------------------------------- fragments */
const bar=(back,right='')=>`<div class="bar"><button data-go="${back}">${ic('back',20)}Back</button>${right}</div>`;
const row=(a,b,small)=>`<div class="row"><span>${a}${small?`<small>${small}</small>`:''}</span>${b||''}</div>`;
const go=(a,to,small)=>`<button class="row" data-go="${to}"><span>${a}${small?`<small>${small}</small>`:''}</span><span class="v" aria-hidden="true">${ic('chevronr',18)}</span></button>`;
const tog=(on,label)=>`<button class="toggle" role="switch" aria-label="${label}" aria-checked="${on?'true':'false'}" data-sw></button>`;
const page=(html,cls='dark')=>`<div class="scr ${cls}"><div class="pad">${html}</div></div>`;
const sheet=(base,html)=>`${screens[base]()}<button class="scrim" data-go="${base}" aria-label="Close"></button><div class="sheet">${html}</div>`;
const dock=()=>`<div class="dock"><button class="pill alt" data-go="list">My list</button>
  <button class="pill alt" data-go="stats">Your year</button>
  <button class="pill" data-go="add">${ic('plus',20)}Add a title</button></div>`;
const headTop=()=>`${__MOVED__?`<button class="moved" data-go="moved">1 moved</button>`:''}
  <button class="me" data-go="settings" aria-label="Settings">${ic('settings',22)}</button>`;

/* ---------------------------------------------------------------- the road */
function roadHtml(){
  let prev=0;
  return ROAD.map((g,i)=>{const w=g.days-prev;prev=g.days;
    return `<div class="gap" style="height:${Math.min(16+w*2.4,152)}px"><i class="line"></i>${w>9?w+' days of nothing':''}</div>
    <div class="stop"><i class="line"></i><i class="dot"></i><span class="when u">${g.when}</span>
    <button class="tile" data-go="title" data-t="${esc(g.t)}" data-i="${i}">${wide(g.t)}
    <span class="cap">${esc(g.t)} <small>${esc(g.due)} \u00b7 ${esc(g.sub)}</small></span></button></div>`
  }).join('');
}
function focusRoad(){
  const r=document.getElementById('road'); if(!r) return;
  const tiles=[...r.querySelectorAll('.tile')]; if(!tiles.length) return;
  const line=r.getBoundingClientRect().top+300;
  const mid=e=>{const b=e.getBoundingClientRect();return Math.abs(b.top+b.height/2-line)};
  const t=r.scrollTop<40?tiles[0]:tiles.reduce((a,b)=>mid(b)<mid(a)?b:a);
  tiles.forEach(x=>x.classList.toggle('now',x===t));
  const g=ROAD[+t.dataset.i];
  app.style.setProperty('--tint',g.tint);
  document.getElementById('n').textContent=g.days;
  document.getElementById('unit').innerHTML=g.days===1?'day<br>to go':'days<br>to go';
  document.getElementById('what').textContent=`until ${g.t}, ${g.due}, ${g.short}`;
}

/* -------------------------------------------------------------- the screens */
const screens={
 home:()=>{
  if(state==='empty') return screens.emptyRoad();
  if(state==='nothing') return screens.waitingRoad();
  return `<header class="head" aria-live="polite"><div class="count u"><b id="n">0</b>
   <span id="unit">days<br>to go</span></div><p id="what"></p>${headTop()}</header>
   <div class="scr road" id="road">${roadHtml()}
   <div class="past"><h2 class="u">Ready to watch</h2><div class="grid3">
   ${ready().map(x=>`<button data-go="title" data-t="${esc(x.t)}" aria-label="${esc(x.t)}">${post(x.t)}</button>`).join('')}
   </div><button class="link" data-go="months">Jump to a month</button></div></div>${dock()}`},

 waitingRoad:()=>{const w=waiting();const g=w[0];
  return `<header class="head"><div class="count u"><b>${g.eps-g.seen}</b>
   <span>episodes<br>left</span></div><p>in ${esc(g.t)}, you stopped after episode ${g.seen}</p>${headTop()}</header>
   <div class="scr road" id="roadnone"><div style="padding:0 16px 0 64px">
   <p style="font-weight:700;font-size:13px;margin-bottom:16px">Nothing you follow has a date right now.</p></div>
   ${w.map(x=>`<div class="gap" style="height:16px"><i class="line"></i></div>
   <div class="stop"><i class="line"></i><i class="dot"></i>
   <span class="when u">${x.eps-x.seen}<br>left</span>
   <button class="tile now" data-go="title" data-t="${esc(x.t)}">${wide(x.t)}
   <span class="cap">${esc(x.t)} <small>Episode ${x.seen} of ${x.eps} \u00b7 ${esc(x.note)}</small></span></button></div>`).join('')}
   <div class="past"><h2 class="u">Ready to watch</h2><div class="grid3">
   ${ready().map(x=>`<button data-go="title" data-t="${esc(x.t)}" aria-label="${esc(x.t)}">${post(x.t)}</button>`).join('')}
   </div></div></div>${dock()}`},

 emptyRoad:()=>`<header class="head"><div class="count u"><b>0</b>
   <span>titles<br>ahead</span></div><p>Nothing on your list yet</p>${headTop()}</header>
   <div class="scr road empty" style="padding:192px 24px 256px">
   <h1 class="t">Add a film, a series or an anime</h1>
   <p class="sub" style="color:#fff">Anything with a date takes its place on the road, and the
   countdown above takes the nearest one. Anything without just waits in your list.</p>
   <button class="big" data-go="add">${ic('plus',20)}Add your first title</button>
   <button class="big ghost" data-go="import">Bring a list you already keep</button>
   </div>${dock()}`,

 months:()=>sheet('home',`<h2 class="s u">Jump to a month</h2>
   ${[['January 2027','4 dates'],['February 2027','Nothing'],['March 2027','1 date'],
      ['April 2027','1 date'],['May 2027','Nothing']].map(m=>
   `<button class="row" data-go="home"><span>${m[0]}</span><span class="v">${m[1]}</span></button>`).join('')}`),

 moved:()=>sheet('home',`<h2 class="s u">Dates that moved</h2>
   <button class="res" data-go="title" data-t="Dune: Part Two">${post('Dune: Part Two')}
   <div>Dune: Part Two<small>Was 12 December \u00b7 now 29 January</small></div></button>
   <p class="sub">CueList keeps the old date so you can see what changed.</p>
   <button class="big" data-go="home">Got it</button>`),

 title:()=>{const g=cur;const stop=ROAD.find(r=>r.t===g.t);
  return `<div class="scr dark"><div class="art">${wide(g.t)}
   <button data-go="${from}" style="left:16px">${ic('back',18)}Back</button>
   <button data-go="status" style="right:16px">${esc(g.status)}</button></div>
   <div class="pad over" style="padding-top:0"><h1 class="t">${esc(g.t)}</h1>
   <p class="sub">${esc(g.kind)} \u00b7 ${esc(g.note)}</p>
   ${stop?`<p style="margin-top:24px"><span class="num">${stop.days}</span>
     <b>days until ${esc(stop.due.toLowerCase())}</b></p>
     <button class="big" data-bell>Remind me the day before</button>`:''}
   ${g.kind==='Film'
     ?`<p class="sec">Seen it?</p><button class="big ${g.seen?'':'ghost'}" data-film>
        ${g.seen?'Watched':'Mark as watched'}</button>`
     :`<p class="sec">Season 2 \u00b7 <span id="seen">${g.seen}</span> of ${g.eps} watched</p>
       <div class="eps">${Array.from({length:g.eps},(_,i)=>
         `<button aria-pressed="${i<g.seen}" ${i===g.seen?'data-next':''} data-ep="${i+1}"
          aria-label="Episode ${i+1}">${i+1}</button>`).join('')}</div>`}
   <p class="sec">Your rating</p><div class="stars">${[1,2,3,4,5].map(n=>
     `<button data-rate="${n}" aria-pressed="${n<=g.rate}" aria-label="Rate ${n} of 5">
      ${ic('star',26)}</button>`).join('')}</div>
   <p class="sec">Where you watch it</p><div class="box">
   ${go(g.where||'Not set yet','where','Typed in by you, nothing is fetched')}</div>
   </div></div>`},

 status:()=>sheet('title',`<h2 class="s u">Status of ${esc(cur.t)}</h2>
   ${STATUS.map(x=>`<button class="row" data-st="${x}"><span>${x}</span>
   <span class="v">${cur.status===x?ic('check',20):''}</span></button>`).join('')}`),

 where:()=>page(`${bar('title')}<h1 class="t">Where you watch it</h1>
   <p class="sub">${esc(cur.t)}. Turn on every place you can see it.</p><div class="box">
   ${SERVICES.map(s=>row(s,tog(cur.where===s,s))).join('')}</div>
   <button class="big" data-go="title">Done</button>`),

 list:()=>`<div class="scr dark"><div class="pad">
   ${bar('home',`<button data-go="add">${ic('plus',18)}Add</button>`)}
   <h1 class="t">My list</h1><p class="sub">${ITEMS.length} titles, nothing shared with anyone</p>
   <div class="scroller">${['All',...STATUS].map(x=>
     `<button data-filter="${x}" aria-pressed="${x===filt}">${x} ${x==='All'?ITEMS.length:ITEMS.filter(i=>i.status===x).length}</button>`).join('')}</div>
   ${mine().length?`<div class="lib">${mine().map(x=>
     `<button data-go="title" data-t="${esc(x.t)}">${post(x.t)}<b>${esc(x.t)}</b>
      <small>${x.kind==='Film'?x.kind:x.seen+'/'+x.eps}</small></button>`).join('')}</div>`
    :`<p class="sub" style="text-align:center;margin-top:64px">Nothing marked ${filt} yet.</p>`}
   </div></div>`,

 add:()=>page(`${bar('home')}<h1 class="t">Add a title</h1>
   <label class="l" for="q">Film, series or anime</label>
   <input class="field" id="q" type="search" placeholder="Start with two letters">
   <p class="err" id="qerr" hidden>Type at least two letters to search.</p>
   <p class="sec" id="addhead">Dated soon</p><div id="list">${results('')}</div>
   <button class="big ghost" data-go="byhand">Add one by hand</button>`),

 byhand:()=>page(`${bar('add')}<h1 class="t">Add it by hand</h1>
   <label class="l" for="nm">Name</label><input class="field" id="nm" placeholder="What is it called">
   <label class="l">Kind</label><div class="chips">${['Film','Series','Anime','Cartoon']
     .map((k,i)=>`<button data-chip aria-pressed="${i===1}">${k}</button>`).join('')}</div>
   <label class="l" for="dt">Date, if you know one</label>
   <input class="field" id="dt" placeholder="29 January 2027">
   <button class="big" data-go="list">Add to my list</button>`),

 import:()=>page(`${bar('home')}<h1 class="t">Bring a list you keep</h1>
   <p class="sub">Read on this phone. Nothing is uploaded.</p><div class="box">
   ${go('Trakt','import','A CSV export from your account')}
   ${go('Letterboxd','import','watched.csv and watchlist.csv')}
   ${go('A plain CSV','import','One title per line')}</div>
   <button class="big ghost" data-go="home">Not now</button>`),

 stats:()=>page(`${bar('home')}<h1 class="t">Your year</h1>
   <p class="sub">Counted from what you marked. Nothing is estimated.</p>
   <div class="tiles">${[[48,'episodes watched'],[3,'films watched'],
     [ITEMS.filter(x=>x.status==='Wishlist').length,'on your wishlist'],
     ['31 h','roughly, in front of them']].map(t=>
     `<div><span class="num">${t[0]}</span>${t[1]}</div>`).join('')}</div>
   <p class="sec">Month by month</p><div class="box">
   ${[['October',18],['November',24],['December',30],['January',9]].map(m=>
     row(m[0],`<span class="v tnum">${m[1]} episodes</span>`)).join('')}</div>
   <p class="sec">Where you watched them</p><div class="box">
   ${[['Netflix',21],['Apple TV+',14],['Crunchyroll',19],['Prime Video',8]].map(s=>
     row(s[0],`<span class="v tnum">${s[1]}</span>`)).join('')}</div>`),

 settings:()=>page(`${bar('home')}<h1 class="t">Settings</h1>
   <p class="sec">Account</p><div class="box">
   ${go('Profile','settings','A name and a picture, kept on this phone')}
   ${go('Sync','settings','Off \u2014 nothing leaves this phone')}</div>
   <p class="sec">Look and feel</p><div class="box">
   ${go('Appearance','appearance','<span id="nowtheme">Graphite</span>, <span id="nowmode">Dark</span>')}
   ${row('Tint the app with what is next',tog(1,'Tint the app with what is next'),'The road paints the whole screen in the colour of the title it is on')}
   ${row('Show artwork',tog(1,'Show artwork'),'Artwork in every list, not just names')}</div>
   <p class="sec">Watching</p><div class="box">
   ${row('Airing reminders',tog(1,'Airing reminders'),'The day before, at 8:00 PM')}
   ${row('Keep spoilers covered',tog(0,'Keep spoilers covered'),'Hide episode titles until watched')}</div>
   <p class="sec">Your data</p><div class="box">
   ${go('Export','settings','CSV or JSON, written by you')}
   ${go('Import','import','From Trakt, Letterboxd or a CSV')}
   ${go('Erase everything','settings','Deletes every title and every mark')}</div>
   <p class="sec">About</p><div class="box">
   ${go('Privacy','settings','What CueList stores, reads and sends')}
   ${go('About CueList','settings','Version, licence and source')}</div>
   <p class="sub" style="margin-top:32px">CueList 0.1.0 \u00b7 by Jinatra \u00b7 GPL-3.0</p>`),

 appearance:()=>page(`${bar('settings')}<h1 class="t">Appearance</h1>
   <p class="sec">Accent</p>
   <p class="sub" style="margin:0 0 8px">Colours the buttons, the chips and what is chosen.
   The road keeps each title's own colour.</p>
   <div class="swatchgrid">${THEMES.map(t=>
     `<button class="swatch" data-pick="${t[0]}" aria-pressed="false" title="${t[1]}">
      <span class="d"><i style="background:var(--sw-${t[0]})"></i></span>
      <span>${t[1]}</span></button>`).join('')}</div>
   <p class="sec">Mode</p><div class="seg">
   <button data-mode-pick="light" aria-pressed="false">${ic('sun',18)}Light</button>
   <button data-mode-pick="dark" aria-pressed="false">${ic('moon',18)}Dark</button></div>
   <div class="box">${row('Follow the phone',tog(0,'Follow the phone'),
     'Switch with the system light and dark setting')}</div>
   <p class="sec">Preview</p>
   <button class="res" data-go="title" data-t="Severance">${post('Severance')}
   <div>Severance<small>Episode 8 of 10</small></div>
   <span class="add">Watched</span></button>`),
};

function results(v){
  const q=v.trim().toLowerCase();
  const l=ITEMS.filter(x=>!q||x.t.toLowerCase().includes(q));
  const h=document.getElementById('addhead');
  if(h) h.textContent = !q ? 'Dated soon' : (l.length===1?'1 match':l.length+' matches');
  if(!l.length) return `<p class="sub">Nothing matches. Add it by hand below.</p>`;
  return l.slice(0,5).map(x=>`<button class="res" data-go="title" data-t="${esc(x.t)}">
    ${post(x.t)}<div>${esc(x.t)}<small>${esc(x.kind)} \u00b7 ${esc(x.note)}</small></div>
    <span class="add">${x.status==='Wishlist'?'On your list':'Add'}</span></button>`).join('');
}

/* --------------------------------------------------------------- the shell */
function show(k){
  if(!screens[k]) k='home';
  if(k!=='title'&&k!=='status'&&k!=='where') from=(k==='list'?'list':'home');
  name=k;
  const t=(k==='home'&&state==='dated')?ROAD[0].tint
        :(k==='home')?(waiting()[0]?ROAD[0].tint:ROAD[0].tint)
        :(cur&&ROAD.find(r=>r.t===cur.t)||{tint:ROAD[0].tint}).tint;
  app.style.setProperty('--tint',t);
  app.innerHTML=screens[k]();
  const r=document.getElementById('road');
  if(r){r.addEventListener('scroll',()=>requestAnimationFrame(focusRoad),{passive:true});focusRoad();}
  const q=document.getElementById('q');
  if(q) q.oninput=e=>{
    const v=e.target.value, err=document.getElementById('qerr');
    err.hidden = v.trim().length!==1;
    if(v.trim().length===1) return;
    document.getElementById('list').innerHTML=results(v);
  };
  document.querySelectorAll('.menu .nav').forEach(b=>
    b.setAttribute('aria-current', String(b.dataset.show===k)));
  sync();
}
function sync(){
  const th=document.documentElement.dataset.theme, md=document.documentElement.dataset.mode;
  document.querySelectorAll('[data-pick]').forEach(b=>
    b.setAttribute('aria-pressed',String(b.dataset.pick===th)));
  document.querySelectorAll('[data-mode-pick]').forEach(b=>
    b.setAttribute('aria-pressed',String(b.dataset.modePick===md)));
  const n=THEMES.find(t=>t[0]===th);
  const a=document.getElementById('nowtheme'); if(a) a.textContent=n?n[1]:th;
  const c=document.getElementById('nowmode'); if(c) c.textContent=md==='light'?'Light':'Dark';
}

document.addEventListener('click',e=>{
  const b=e.target.closest('button'); if(!b) return; const d=b.dataset;
  if(d.pick){document.documentElement.dataset.theme=d.pick;sync();return}
  if(d.modePick){document.documentElement.dataset.mode=d.modePick;sync();return}
  if(d.statePick){state=d.statePick;
    document.querySelectorAll('[data-state-pick]').forEach(x=>
      x.setAttribute('aria-pressed',String(x.dataset.statePick===state)));
    show('home');return}
  if(d.show){document.body.classList.remove('all-view');show(d.show);return}
  if(d.all!==undefined){gallery();return}
  if(d.sw!==undefined){b.setAttribute('aria-checked',b.getAttribute('aria-checked')!=='true');return}
  if(d.chip!==undefined){b.parentNode.querySelectorAll('[data-chip]').forEach(x=>
    x.setAttribute('aria-pressed',String(x===b)));return}
  if(d.filter){filt=d.filter;show('list');return}
  if(d.st){cur.status=d.st;show('title');return}
  if(d.t&&d.go){cur=BY[d.t]||cur;from=name==='list'?'list':'home';show(d.go);return}
  if(d.ep!==undefined){const n=+d.ep;cur.seen=(n===cur.seen)?n-1:n;show('title');return}
  if(d.film!==undefined){cur.seen=cur.seen?0:1;show('title');return}
  if(d.rate){cur.rate=+d.rate;show('title');return}
  if(d.bell!==undefined){b.textContent='Reminder on, the day before';return}
  if(d.go){show(d.go);return}
});

function gallery(){
  const g=document.getElementById('gallery');
  const list=[['home','The road'],['title','Title and episodes'],['list','My list'],
    ['add','Add a title'],['stats','Your year'],['settings','Settings'],
    ['appearance','Appearance'],['months','Jump to a month']];
  g.innerHTML=`<header><button class="pill" data-show="home">Back to one screen</button></header>`
   +list.map(([k,n])=>`<figure><div class="frame"><div class="phone" data-k="${k}"></div></div>
     <figcaption>${n}</figcaption></figure>`).join('');
  g.querySelectorAll('.phone').forEach(ph=>{
    const k=ph.dataset.k;
    const t=(k==='home')?ROAD[0].tint:(ROAD.find(r=>r.t===cur.t)||ROAD[0]).tint;
    ph.style.setProperty('--tint',t);
    ph.innerHTML=screens[k]();
    const n=ph.querySelector('#n'); if(n){n.textContent=ROAD[0].days;
      ph.querySelector('#what').textContent=`until ${ROAD[0].t}, ${ROAD[0].due}, ${ROAD[0].short}`;
      ph.querySelector('.tile')?.classList.add('now');}
  });
  document.body.classList.add('all-view'); scrollTo(0,0);
}

document.documentElement.dataset.theme='graphite';
document.documentElement.dataset.mode='dark';
show('home');
"""
