# -*- coding: utf-8 -*-
"""CueList — The Road Ahead. Stylesheet."""

CSS = """
*{box-sizing:border-box;margin:0;padding:0}
:root{
  --s1:8px; --s2:16px; --s3:24px; --s4:32px; --s5:48px; --s6:64px; --s7:80px; --s8:96px;
  --tint:#123A63;
}
html[data-mode="dark"]{--bg0:#050507;--bg1:#0B0B0F;--bg2:#17171F;--fg:#F5F5F7;
  --dim:#B4B4BE;--hair:rgba(255,255,255,.12);--rim:#26262E}
html[data-mode="light"]{--bg0:#EFEEE9;--bg1:#FFFFFF;--bg2:#F2F1EC;--fg:#121216;
  --dim:#5B5B64;--hair:rgba(0,0,0,.12);--rim:#D7D5CC}
body{background:var(--bg0);color:var(--fg);
  font:15px/1.5 Onest,-apple-system,"Segoe UI",system-ui,sans-serif}
button,input,textarea{font:inherit;color:inherit;border:0;background:none;text-align:inherit}
button{cursor:pointer}
:focus-visible{outline:3px solid var(--fg);outline-offset:2px}
.u{font-family:Unbounded,Onest,sans-serif}
.tnum{font-variant-numeric:tabular-nums}
.i{flex:none}

/* ------------------------------------------------------------- the page */
.wrap{display:flex;gap:var(--s4);justify-content:center;align-items:flex-start;
  padding:var(--s3)}
.menu{width:264px;flex:none;position:sticky;top:var(--s3);
  max-height:calc(100dvh - var(--s5));overflow:auto;scrollbar-width:none}
.menu h1{font:800 20px/1.2 Unbounded,sans-serif;letter-spacing:-.02em;margin-bottom:var(--s1)}
.menu .lede{color:var(--dim);font-size:13px;line-height:1.5;margin-bottom:var(--s3)}
.menu p.g{color:var(--dim);font:700 12px Onest;margin:var(--s3) 0 var(--s1)}
.menu button.nav{display:block;width:100%;min-height:var(--s5);padding:var(--s1) var(--s2);
  border-radius:999px;font-weight:600;color:var(--dim)}
.menu button.nav[aria-current="true"]{background:var(--fg);color:var(--bg0);font-weight:700}
.sws{display:flex;flex-wrap:wrap;gap:var(--s1)}
.sw{width:var(--s5);height:var(--s5);border-radius:999px;display:grid;place-items:center}
.sw i{width:28px;height:28px;border-radius:999px;display:block;border:1px solid var(--hair)}
.sw[aria-pressed="true"] i{outline:2px solid var(--fg);outline-offset:3px}
.seg{display:flex;gap:4px;padding:4px;border-radius:var(--s2);background:var(--bg2);
  margin-top:var(--s1)}
.seg button{flex:1;min-height:var(--s5);border-radius:var(--s2);font-weight:650;
  color:var(--dim);display:flex;align-items:center;justify-content:center;gap:var(--s1)}
.seg button[aria-pressed="true"]{background:var(--bg0);color:var(--fg)}

/* ------------------------------------------------------------ the phone */
.phone{width:390px;height:816px;flex:none;position:sticky;top:var(--s3);
  border-radius:var(--s5);overflow:hidden;background:var(--tint);
  transition:background .6s;color:#fff;border:1px solid var(--rim)}
.scr{position:absolute;inset:0;overflow-y:auto;scrollbar-width:none}
.scr::-webkit-scrollbar{display:none}
.phone{position:relative}
.dark{background:var(--bg1);color:var(--fg)}
.pad{padding:var(--s3) var(--s3) var(--s7)}

/* ---------------------------------------------------------- the road head */
.head{position:absolute;top:0;left:0;right:0;padding:var(--s3) var(--s3) var(--s2);
  background:var(--tint);transition:background .6s;z-index:3}
.count{display:flex;align-items:flex-end;gap:var(--s1)}
.count b{font:800 84px/.9 Unbounded,sans-serif;letter-spacing:-.04em;
  font-variant-numeric:tabular-nums}
.count span{font-weight:700;font-size:18px;line-height:1.15;padding-bottom:var(--s1)}
.head p{font-weight:500;margin-top:var(--s1);white-space:nowrap;overflow:hidden;
  text-overflow:ellipsis}
.me{position:absolute;top:var(--s3);right:var(--s3);width:var(--s5);height:var(--s5);
  border-radius:999px;background:color-mix(in srgb,var(--tint) 76%,#fff);display:grid;
  place-items:center}
.moved{position:absolute;top:var(--s3);right:var(--s7);height:var(--s5);
  border-radius:999px;background:#fff;color:#08080A;font-weight:700;padding:0 var(--s2);
  font-size:13px;display:flex;align-items:center}

/* --------------------------------------------------------------- the road */
.road{padding:192px 0 256px}
.stop{position:relative;padding:0 var(--s2) 0 var(--s6)}
.line{position:absolute;left:32px;top:0;bottom:0;width:2px;
  background:color-mix(in srgb,var(--tint) 55%,#fff)}
/* The date and its dot sit in the break between two segments: the line stops because
   something happens, and this is the something. */
.dot{position:absolute;left:25px;top:50%;margin-top:4px;width:16px;height:16px;
  border-radius:999px;background:#fff}
.when{position:absolute;left:0;width:var(--s6);top:50%;transform:translateY(-100%);
  margin-top:-4px;text-align:center;font:500 11px/1.25 Unbounded,sans-serif}
.tile{display:block;width:100%;height:216px;border-radius:var(--s3);overflow:hidden;
  position:relative;transform-origin:left center;
  outline:1px solid color-mix(in srgb,var(--tint) 62%,#fff);outline-offset:-1px;
  transition:transform .45s cubic-bezier(.2,.7,.3,1),opacity .45s}
.tile:not(.now){transform:scale(.93);opacity:.6}
.tile .w{position:absolute;inset:0;width:100%;height:100%}
.tile .cap{position:absolute;left:0;right:0;bottom:0;padding:var(--s6) var(--s2) var(--s2);
  background:linear-gradient(rgba(0,0,0,0),rgba(0,0,0,.88));color:#fff;
  font:800 18px/1.2 Unbounded,sans-serif}
.tile .cap small{display:block;font:500 13px Onest,sans-serif;margin-top:4px;opacity:.9}
.gap{position:relative}
.gap .wait{position:absolute;left:var(--s6);top:50%;transform:translateY(-50%);
  font-weight:700;font-size:13px;color:color-mix(in srgb,var(--tint) 25%,#fff)}
/* The band's name sits at the page margin with no line through it: entering a band is a
   change of subject, and a line running straight across it would say the opposite. */
.mark{margin:var(--s4) var(--s2) var(--s2) var(--s3);
  font:800 28px/1.18 Unbounded,sans-serif;letter-spacing:-.01em;color:#fff}
.dot.future{background:none;border:3px solid #fff;box-sizing:border-box}
.past{margin-top:var(--s5);padding:0 var(--s2) 0 var(--s6)}
.past h2{font:800 20px/1.2 Unbounded,sans-serif;margin-bottom:var(--s2)}
.grid3{display:grid;grid-template-columns:repeat(3,1fr);gap:var(--s1)}
.grid3 button{aspect-ratio:2/3;border-radius:var(--s2);overflow:hidden;display:block}
.grid3 .p{width:100%;height:100%;display:block}
.link{display:block;width:100%;min-height:var(--s5);margin-top:var(--s2);
  font-weight:700;text-align:center}

/* ---------------------------------------------------------------- the dock */
.dock{position:absolute;z-index:4;bottom:var(--s3);left:0;right:0;display:flex;
  justify-content:center;gap:var(--s1)}
.pill{min-height:56px;flex:none;display:inline-flex;align-items:center;gap:var(--s1);
  white-space:nowrap;font-size:15px;
  border-radius:999px;padding:var(--s2) var(--s3);font-weight:700;
  background:var(--acc);color:var(--acc-on)}
.pill.alt{background:color-mix(in srgb,var(--tint) 72%,#fff);color:#fff}
.dark .pill.alt{background:var(--bg2);color:var(--fg)}
.pill.add{width:56px;padding:0;justify-content:center}

/* ------------------------------------------------------------ plain screens */
h1.t{font:800 28px/1.18 Unbounded,sans-serif;letter-spacing:-.01em}
h2.s{font:800 20px/1.2 Unbounded,sans-serif;margin-bottom:var(--s2)}
p.sec{font:500 13px Unbounded,sans-serif;color:var(--dim);margin:var(--s4) 0 var(--s1)}
.tinted p.sec,.tinted .sub{color:#fff}
.sub{color:var(--dim);margin-top:var(--s1)}
.bar{display:flex;justify-content:space-between;align-items:center;margin-bottom:var(--s3)}
.bar button{min-height:var(--s5);display:inline-flex;align-items:center;gap:var(--s1);
  background:var(--bg2);border-radius:999px;padding:var(--s1) var(--s2);font-weight:700}
.tinted .bar button{background:color-mix(in srgb,var(--tint) 72%,#fff);color:#fff}
.big{display:flex;align-items:center;justify-content:center;gap:var(--s1);width:100%;
  min-height:56px;border-radius:999px;padding:var(--s2);font-weight:700;
  margin-top:var(--s2);background:var(--acc);color:var(--acc-on)}
.big.ghost{background:var(--bg2);color:var(--fg)}
.tinted .big.ghost{background:color-mix(in srgb,var(--tint) 72%,#fff);color:#fff}
.row{display:flex;justify-content:space-between;align-items:center;gap:var(--s2);
  width:100%;min-height:var(--s6);padding:var(--s2) 0;border-bottom:1px solid var(--hair);
  text-align:left}
.row:last-child{border-bottom:0}
.row small{display:block;color:var(--dim);font-weight:400}
.row .v{color:var(--dim);text-align:right;flex:none}
.box{background:var(--bg2);border-radius:var(--s3);padding:0 var(--s2);margin-top:var(--s2)}
.tinted .box{background:color-mix(in srgb,var(--tint) 80%,#fff)}
.tinted .row small,.tinted .row .v{color:#fff}
.toggle{width:52px;height:var(--s5);flex:none;position:relative;background:none}
.toggle::before{content:"";position:absolute;top:9px;left:0;width:52px;height:30px;
  border-radius:999px;background:var(--bg0);border:1px solid var(--hair);box-sizing:border-box}
.toggle::after{content:"";position:absolute;top:13px;left:4px;width:22px;height:22px;
  border-radius:999px;background:var(--dim);transition:transform .15s}
.toggle[aria-checked="true"]::before{background:var(--acc);border-color:var(--acc)}
.toggle[aria-checked="true"]::after{transform:translateX(22px);background:var(--acc-on)}
.chips{display:flex;flex-wrap:wrap;gap:var(--s1);margin-top:var(--s2)}
.chips button{min-height:var(--s5);border-radius:999px;padding:var(--s1) var(--s2);
  background:var(--bg2);font-weight:700;font-size:13px;color:var(--dim)}
.chips button[aria-pressed="true"]{background:var(--acc);color:var(--acc-on)}
.scroller{display:flex;gap:var(--s1);overflow-x:auto;scrollbar-width:none;
  margin:var(--s2) 0}
.scroller::-webkit-scrollbar{display:none}
.scroller button{flex:none;min-height:var(--s5);border-radius:999px;
  padding:var(--s1) var(--s2);background:var(--bg2);font-weight:700;font-size:13px;
  color:var(--dim)}
.scroller button[aria-pressed="true"]{background:var(--acc);color:var(--acc-on)}
.lib{display:grid;grid-template-columns:repeat(3,1fr);gap:var(--s2) var(--s1);
  margin-top:var(--s2)}
.lib button{text-align:left;min-width:0}
.lib .p{width:100%;height:auto;aspect-ratio:2/3;border-radius:var(--s2);display:block}
.lib b{display:block;font-size:13px;margin-top:4px;overflow:hidden;
  text-overflow:ellipsis;white-space:nowrap}
.lib small{display:block;color:var(--dim);font-size:12px}
.res{display:flex;gap:var(--s2);align-items:center;width:100%;min-height:var(--s6);
  padding:var(--s1) 0;text-align:left}
.res .p{width:58px;height:84px;border-radius:var(--s2);flex:none;display:block}
.res div{flex:1;min-width:0;font-weight:700}
.res small{display:block;font-weight:400;color:var(--dim)}
.res .add{min-height:var(--s5);background:var(--acc);color:var(--acc-on);
  border-radius:999px;padding:var(--s1) var(--s2);font-weight:700;font-size:13px;flex:none}
.art{height:330px;position:relative}
.art .w{width:100%;height:100%;display:block}
.art::after{content:"";position:absolute;inset:40% 0 0;
  background:linear-gradient(rgba(0,0,0,0),var(--bg1))}
.art button{position:absolute;top:var(--s2);z-index:2;min-height:var(--s5);
  background:rgba(0,0,0,.6);color:#fff;border-radius:999px;padding:var(--s1) var(--s2);
  font-weight:700;display:inline-flex;align-items:center;gap:4px}
.over{margin-top:-40px;position:relative}
.num{font:800 30px/1 Unbounded,sans-serif;font-variant-numeric:tabular-nums}
.eps{display:grid;grid-template-columns:repeat(5,1fr);gap:var(--s1);margin-top:var(--s2)}
.eps button{aspect-ratio:1;border-radius:var(--s2);background:var(--bg2);
  display:grid;place-items:center;font-weight:700;color:var(--dim);
  font-variant-numeric:tabular-nums;border:2px solid transparent}
.eps button[aria-pressed="true"]{background:var(--acc);color:var(--acc-on)}
.eps button[data-next]{border-color:var(--acc);color:var(--fg)}
.stars{display:flex;gap:4px}
.stars button{width:var(--s5);height:var(--s5);display:grid;place-items:center;
  color:var(--dim)}
.stars button[aria-pressed="true"]{color:var(--acc)}
.stars button[aria-pressed="true"] svg{fill:currentColor}
.tiles{display:grid;grid-template-columns:1fr 1fr;gap:var(--s1);margin-top:var(--s2)}
.tiles div{background:var(--bg2);border-radius:var(--s3);padding:var(--s2);
  font-weight:700;font-size:13px;color:var(--dim)}
.tiles .num{display:block;margin-bottom:4px;color:var(--fg)}
.field{display:block;width:100%;min-height:56px;background:var(--bg2);
  border-radius:var(--s2);padding:var(--s2);margin-top:var(--s1);color:var(--fg)}
label.l{display:block;font-weight:700;margin-top:var(--s3)}
.err{color:#FF7A6B;font-weight:600;font-size:13px;margin-top:var(--s1)}
html[data-mode="light"] .err{color:#B3261E}
.scrim{position:absolute;inset:0;background:rgba(0,0,0,.6);z-index:6;width:100%}
.sheet{position:absolute;left:0;right:0;bottom:0;z-index:7;background:var(--bg2);
  border-radius:var(--s4) var(--s4) 0 0;padding:var(--s3) var(--s3) var(--s3);
  max-height:88%;overflow:auto;color:var(--fg)}
.swatchgrid{display:grid;grid-template-columns:repeat(3,1fr);gap:var(--s2) var(--s1);
  margin-top:var(--s2)}
.swatch{display:flex;flex-direction:column;align-items:center;gap:4px}
.swatch .d{width:var(--s5);height:var(--s5);border-radius:999px;display:grid;
  place-items:center;border:2px solid transparent}
.swatch .d i{width:36px;height:36px;border-radius:999px;display:block;
  border:1px solid var(--hair)}
.swatch[aria-pressed="true"] .d{border-color:var(--fg)}
.swatch span{font-size:12px;font-weight:600;color:var(--dim)}
.swatch[aria-pressed="true"] span{color:var(--fg);font-weight:700}
.empty h1.t{margin-top:var(--s2)}

/* ------------------------------------------------------------- the gallery */
.gallery{display:none;flex-wrap:wrap;gap:var(--s4);justify-content:center;
  padding:var(--s3)}
.gallery figure{width:293px}
.gallery .frame{width:293px;height:612px;overflow:hidden;border-radius:var(--s4)}
.gallery .phone{position:relative;top:0;transform:scale(.75);transform-origin:0 0}
.gallery figcaption{margin-top:var(--s1);font-weight:700;text-align:center}
.gallery header{width:100%;text-align:center;margin-bottom:var(--s1)}
.all-view .wrap{display:none}
.all-view .gallery{display:flex}
@media(prefers-reduced-motion:reduce){*{transition:none!important}}
"""
