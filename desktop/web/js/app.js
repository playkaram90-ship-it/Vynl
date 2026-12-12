// Vinyla for Windows: the showcase screen of the Android app - spinning record, lyrics, clock, Nachtuhr, studio.
import { send, onMessage, isHost } from './bridge.js';
import * as C from './color.js';
import { renderDisc, renderSheen, renderDust, renderSleeve, sceneLayout, drawTonearm, canvas, PRESETS, FEATURED, rng, LABEL_RATIO } from './vinyl.js';
import { renderBackdrop, tone, meshColors, drawMesh } from './backdrops.js';
import * as Ly from './lyrics.js';
import { LyricsView, fontSpec } from './lyricsview.js';
import { styleClock, timeText, dateText, autoClockStyle } from './clock.js';
import * as St from './store.js';
import { initStudio } from './studio.js';
import { initDevices, DEVICES_ICON } from './devices.js';
import { openLyricsShare } from './share.js';

const $ = (s) => document.querySelector(s);
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));

// ---------------------------------------------------------------- state
const S = St.loadSettings();
let own = St.loadDesigns();
const app = {
  S, get own() { return own; }, isHost, host: { version: '', platform: '' }, sessions: [], pinned: null,
  track: null, art: null, artUrl: null, artKey: null, photo: null, assets: {}, lyrics: { kind: 'idle' }, fullscreen: false,
};
window.vinyla = app; // handy for debugging

function hashStr(s) { let h = 0; for (const ch of s || '') h = (Math.imul(h, 31) + ch.charCodeAt(0)) | 0; return Math.abs(h); }

/** Settings as they are drawn right now: own settings + per-song looks (autoLook / clAuto). */
let E = { ...S };
function effective() {
  const e = { ...S };
  const key = app.track ? Ly.keyOf(app.track.title, app.track.artist) : '';
  if (S.autoLook && key) {
    const h = hashStr(key);
    e.design = FEATURED[h % FEATURED.length];
    const bgs = ['COVER_LIGHT', 'BLUR', 'GRADIENT', 'AURORA', 'SPOTLIGHT', 'VELVET', 'SUNSET', 'COVER_DARK', 'NEON', 'STARS', 'MESH'];
    if (S.bg !== 'PHOTO') e.bg = bgs[(h >>> 5) % bgs.length];
  }
  if (S.clAuto && key) Object.assign(e, autoClockStyle(key));
  E = e;
  dirty();
  queueMicrotask(applyLive); // after start-up, when the background elements are known
}

app.set = (k, v) => { app.setMany({ [k]: v }); };
app.setMany = (o) => {
  Object.assign(S, o);
  St.saveSettings(S);
  if ('pc.awake' in o) send('awake', { on: !!S['pc.awake'] });
  if ('pc.topmost' in o) send('topmost', { on: !!S['pc.topmost'] });
  if ('pc.bar' in o || 'pc.barX' in o || 'pc.barScale' in o) applyBarMode();
  effective();
  app.studio?.refresh();
  app.onSettings?.(); // "Stil live mitschicken" to another device
};
app.design = () => St.findDesign(own, E.design);
app.saveDesign = (d) => {
  const i = own.findIndex((x) => x.id === d.id);
  if (i >= 0) own[i] = d; else own.push(d);
  St.saveDesigns(own); loadAssets(d); dirty();
};
app.deleteDesign = (id) => {
  own = own.filter((d) => d.id !== id); St.saveDesigns(own);
  if (S.design === id) app.set('design', 'preset_auto'); else dirty();
};

const toastEl = $('#toast');
let toastT = 0;
app.toast = (msg, ms = 2600) => {
  toastEl.textContent = msg; toastEl.classList.add('show');
  clearTimeout(toastT); toastT = setTimeout(() => toastEl.classList.remove('show'), ms);
};

// own pictures (on records / background)
async function loadAssets(d) {
  for (const key of ['image', 'drawing']) {
    const name = d?.[key];
    if (!name || app.assets[name]) continue;
    const data = await St.getAsset(name);
    const img = await St.loadImage(data);
    if (img) { app.assets[name] = img; dirty(); }
  }
}
app.loadAssets = loadAssets;
async function loadPhoto() {
  const data = await St.getAsset('bg_photo');
  app.photo = await St.loadImage(data);
  dirty();
}
app.setPhoto = async (dataUrl) => {
  if (dataUrl) await St.putAsset('bg_photo', dataUrl); else await St.delAsset('bg_photo');
  await loadPhoto();
};

// ---------------------------------------------------------------- moving backgrounds (video / GIF / Farbfluss)
const bgLive = $('#bglive'), bgVideo = $('#bgvideo'), bgGif = $('#bggif'), bgMesh = $('#bgmesh'), bgShade = $('#bgshade');
let videoUrl = null, videoIsGif = false, meshT = 0, meshCols = null, meshKey = '', liveWant = null, slowTimer = 0;
async function loadVideo() {
  const b = await St.getAsset('bg_video');
  if (videoUrl) URL.revokeObjectURL(videoUrl);
  videoUrl = b instanceof Blob ? URL.createObjectURL(b) : null;
  videoIsGif = !!videoUrl && b.type === 'image/gif';
  applyLive();
}
app.hasVideo = () => !!videoUrl;
app.videoIsGif = () => videoIsGif;
app.videoDuration = () => (isFinite(bgVideo.duration) ? bgVideo.duration * 1000 : 0);
/** Keeps the picked video / GIF in the app's own storage (stays on this PC). */
app.setVideo = async (file) => {
  if (file) await St.putAsset('bg_video', file); else await St.delAsset('bg_video');
  S['pc.vStart'] = 0; S['pc.vEnd'] = 0; St.saveSettings(S);
  await loadVideo();
};
function applyLive() {
  const live = E.bg === 'VIDEO' || E.bg === 'MESH';
  const vid = E.bg === 'VIDEO' && !!videoUrl;
  bgLive.style.display = live ? '' : 'none';
  bgVideo.style.display = vid && !videoIsGif ? '' : 'none';
  bgGif.style.display = vid && videoIsGif ? '' : 'none';
  bgMesh.style.display = live && !vid ? '' : 'none';
  if (vid && !videoIsGif && bgVideo.getAttribute('src') !== videoUrl) bgVideo.src = videoUrl;
  if (vid && videoIsGif && bgGif.getAttribute('src') !== videoUrl) bgGif.src = videoUrl;
  if (!vid || videoIsGif) { bgVideo.pause(); liveWant = null; }
  const blur = E.videoBlur > 0.01 ? `blur(${Math.round(E.videoBlur * 28)}px)` : '';
  bgVideo.style.filter = blur; bgGif.style.filter = blur;
  // video: darker + dark edges; Farbfluss: only a little vignette
  const dim = vid ? E.videoDim : 0, vig = (vid ? 1 : 0.7) * E.vignette;
  bgShade.style.background = `radial-gradient(ellipse at center, rgba(0,0,0,0) 55%, rgba(0,0,0,${(0.85 * vig).toFixed(3)}) 100%), rgba(0,0,0,${dim.toFixed(3)})`;
}
// the part of the video that was chosen: start there, jump back at the end
bgVideo.addEventListener('loadedmetadata', () => { bgVideo.currentTime = (S['pc.vStart'] || 0) / 1000; app.studio?.refresh(); });
bgVideo.addEventListener('timeupdate', () => {
  const a = (S['pc.vStart'] || 0) / 1000, b = (S['pc.vEnd'] || 0) / 1000;
  if ((b > a && bgVideo.currentTime >= b) || bgVideo.currentTime < a - 0.3) bgVideo.currentTime = a;
});
/** Called every frame: video follows the music, Farbfluss flows. */
function liveTick(dt, isPlaying) {
  if (bgLive.style.display === 'none') return;
  if (bgVideo.style.display !== 'none') {
    const want = E.videoSync === 'LOOP' || isPlaying;
    if (want !== liveWant) {
      liveWant = want; clearTimeout(slowTimer);
      if (want) { bgVideo.playbackRate = 1; bgVideo.play().catch(() => {}); }
      else if (!bgVideo.paused) { bgVideo.playbackRate = 0.2; slowTimer = setTimeout(() => { if (!liveWant) bgVideo.pause(); }, 700); }
    }
  }
  if (bgMesh.style.display !== 'none') {
    meshT += dt * (isPlaying ? 1 : 0.18);
    const k = app.artKey || '';
    if (k !== meshKey || !meshCols) { meshKey = k; meshCols = meshColors(lead()); }
    // a quarter of the size is enough - the browser smooths it when stretching
    const w = Math.max(2, Math.round(innerWidth / 4)), h = Math.max(2, Math.round(innerHeight / 4));
    if (bgMesh.width !== w || bgMesh.height !== h) { bgMesh.width = w; bgMesh.height = h; }
    drawMesh(bgMesh.getContext('2d'), w, h, meshCols, meshT);
  }
}
app.restartVideo = () => { bgVideo.currentTime = (S['pc.vStart'] || 0) / 1000; };

// ---------------------------------------------------------------- media from Windows
let posBase = 0, posAt = performance.now(), playing = false, trackKey = '', lastMedia = 0;
const pos = () => {
  const t = app.track;
  if (!t) return 0;
  const p = posBase + (playing ? performance.now() - posAt : 0);
  return t.durationMs > 0 ? Math.min(p, t.durationMs) : p;
};
app.pos = pos;

onMessage((m) => {
  switch (m.type) {
    case 'media': onMedia(m); break;
    case 'art': if (app.track && m.key === app.track.artKey) setArt(m.key, m.data); else pendingArt.set(m.key, m.data); break;
    case 'host': app.host = m; if (m.fullscreen != null) app.fullscreen = m.fullscreen; app.studio?.refresh(); break;
    case 'fullscreen': app.fullscreen = !!m.on; app.studio?.refresh(); updateBar(); break;
    case 'saved': app.toast('Gespeichert ✓'); break;
    case 'error': app.toast(m.message || 'Etwas ging schief'); break;
  }
});
const pendingArt = new Map();

function onMedia(m) {
  lastMedia = performance.now();
  app.sessions = m.sessions || []; app.pinned = m.pinned ?? null;
  const t = m.track;
  if (!t || !t.title) {
    if (app.track) { app.track = null; trackKey = ''; setArt(null, null); app.lyrics = { kind: 'idle' }; lyv.setState(app.lyrics); effective(); }
    playing = false; updateBar(); app.studio?.refreshSources?.();
    return;
  }
  const key = t.source + '|' + t.title + '|' + t.artist;
  const changed = key !== trackKey;
  const est = pos();
  app.track = t;
  const wasPlaying = playing;
  playing = !!t.playing;
  if (!t.hasTimeline) {
    // the player gives no time: count ourselves from the song start
    if (changed) { posBase = 0; posAt = performance.now(); }
    else if (wasPlaying !== playing) { posBase = est; posAt = performance.now(); }
  } else if (changed || wasPlaying !== playing || Math.abs(t.positionMs - est) > 700) {
    posBase = t.positionMs; posAt = performance.now();
  } else {
    posBase = est + (t.positionMs - est) * 0.25; posAt = performance.now();
  }
  if (changed) {
    trackKey = key;
    if (E.videoSync === 'SONG') app.restartVideo();
    if (!t.artKey) setArt(null, null);
    else if (pendingArt.has(t.artKey)) { setArt(t.artKey, pendingArt.get(t.artKey)); pendingArt.clear(); }
    loadLyrics();
    effective();
    if (!t.hasTimeline && t.durationMs <= 0) app.toast('Dieser Player sagt nicht, wo das Lied gerade ist – die Lyrics laufen ungefähr mit.', 5000);
  }
  if (t.artKey && t.artKey !== wantArt && pendingArt.has(t.artKey)) { setArt(t.artKey, pendingArt.get(t.artKey)); pendingArt.clear(); }
  updateBar();
  app.studio?.refreshSources?.();
}

let wantArt = null;
async function setArt(key, data) {
  wantArt = key;
  if (!data) { app.art = null; app.artKey = null; app.artUrl = null; dirty(); return; }
  const img = await St.loadImage(data);
  if (wantArt !== key) return;
  app.art = img; app.artKey = key; app.artUrl = data; dirty(); app.studio?.refreshSources?.();
}

// ---------------------------------------------------------------- lyrics
let lyToken = 0, retryT = 0;
async function loadLyrics() {
  const t = app.track; if (!t) return;
  const my = ++lyToken;
  clearTimeout(retryT);
  app.lyrics = { kind: 'loading' }; lyv.setState(app.lyrics);
  const st = await Ly.load(t.title, t.artist, t.album, t.durationMs);
  if (my !== lyToken) return;
  app.lyrics = st; lyv.setState(st); app.studio?.refresh();
  if (st.kind === 'offline') retryT = setTimeout(loadLyrics, 20000);
}
app.reloadLyrics = () => { const t = app.track; if (!t) return; Ly.forget(t.title, t.artist); loadLyrics(); };
app.shiftLyrics = (ms) => {
  const t = app.track; if (!t) return;
  const st = Ly.shift(t.title, t.artist, ms);
  if (st) { app.lyrics = st; lyv.setState(st); app.toast(`Lyrics ${st.offset > 0 ? 'später' : st.offset < 0 ? 'früher' : 'normal'}: ${(st.offset / 1000).toFixed(1).replace('.', ',')} s`); }
};
const lyRoot = $('#lyrics');
const lyv = new LyricsView(lyRoot, () => openSearch());

// manual search
const dlg = $('#search');
function openSearch() {
  const t = app.track; if (!t) return;
  dlg.classList.add('show');
  const q = dlg.querySelector('input');
  q.value = Ly.suggestQuery(t.title, t.artist);
  q.focus(); q.select();
  runSearch();
}
app.openSearch = openSearch;
// lyrics as a picture: pick lines, style it, save or copy (start = line to begin with, -1 = none)
app.shareLyrics = (start = -1) => {
  const st = app.lyrics, t = app.track;
  const lines = st.kind === 'synced' ? st.lines.map((l) => l.text) : st.kind === 'plain' ? st.lines : [];
  if (start < 0 && st.kind === 'synced') {
    // begin with the line that is sung right now
    const p = pos(); st.lines.forEach((l, i) => { if (l.t <= p + 250) start = i; });
  }
  const th = computeTheme();
  const [title, artist] = t ? Ly.clean(t.title, t.artist) : ['', ''];
  openLyricsShare({ lines, start, title, artist, art: app.art, colors: { a: C.css(th.a), b: C.css(th.b) }, font: E.lyFont, ar: E.arFont, toast: app.toast });
};
async function runSearch() {
  const t = app.track, res = dlg.querySelector('.res'), q = dlg.querySelector('input').value.trim();
  if (!t || !q) return;
  res.innerHTML = '<div style="opacity:.6;padding:10px">Suche …</div>';
  let list = [];
  try { list = await Ly.search(q, t.title, t.artist, t.durationMs); } catch { /* offline */ }
  res.innerHTML = '';
  if (!list.length) { res.innerHTML = '<div style="opacity:.6;padding:10px">Nichts gefunden. Versuch es nur mit dem Songtitel.</div>'; return; }
  for (const o of list.slice(0, 30)) {
    const r = document.createElement('div'); r.className = 'r';
    const d = o.duration ? `${Math.floor(o.duration / 60)}:${String(Math.round(o.duration % 60)).padStart(2, '0')}` : '';
    r.innerHTML = `<b></b><small></small>`;
    r.firstChild.textContent = o.trackName;
    if (o.syncedLyrics) r.firstChild.insertAdjacentHTML('beforeend', '<span class="badge g">mitlaufend</span>');
    if (o.fits) r.firstChild.insertAdjacentHTML('beforeend', '<span class="badge">passt</span>');
    r.lastChild.textContent = [o.artistName, o.albumName, d].filter(Boolean).join(' · ');
    r.onclick = () => { app.lyrics = Ly.choose(t.title, t.artist, o); lyv.setState(app.lyrics); dlg.classList.remove('show'); lyToken++; app.toast('Lyrics übernommen ✓'); };
    res.appendChild(r);
  }
}
dlg.querySelector('form').onsubmit = (e) => { e.preventDefault(); runSearch(); };
dlg.querySelector('.cancel').onclick = () => dlg.classList.remove('show');
dlg.onclick = (e) => { if (e.target === dlg) dlg.classList.remove('show'); };

// ---------------------------------------------------------------- colours of the moment
let theme = null, themeKey = '';
function lead() { return E.bg === 'PHOTO' && app.photo && !E.colorCover ? app.photo : app.art; }
function computeTheme() {
  const key = [E.bg, app.artKey, !!app.photo, E.photoDim, E.colorCover, E.lyColorMode, E.lyColor, E.clColorMode, E.clColor, E.vizColorMode, E.vizColor, E.autoMatch].join('|');
  if (key === themeKey) return theme;
  themeKey = key;
  let onBg = tone(E.bg, app.art, app.photo);
  if (E.bg === 'BLUR' && app.art) onBg = C.mix(average(app.art), C.BLACK, 0.12);
  if (E.bg === 'PHOTO' && app.photo) onBg = C.mix(average(app.photo), C.BLACK, E.photoDim);
  const dark = C.luminance(onBg) < 0.56;
  const text = dark ? C.WHITE : C.fromHex('#161616');
  const pic = E.autoMatch ? lead() : app.art;
  let [a, b] = C.autoLyricsColors(pic, dark);
  if (E.lyColorMode === 'WHITE') { a = text; b = text; }
  else if (E.lyColorMode === 'CUSTOM') { a = C.fromInt(E.lyColor); b = C.shiftHue(a, 35); }
  const [ca, cb] = C.clockColors(E.clColorMode, C.fromInt(E.clColor), pic, text);
  const viz = E.vizColorMode === 'WHITE' ? C.WHITE : E.vizColorMode === 'CUSTOM' ? C.fromInt(E.vizColor) : (C.autoLyricsColors(pic, true)[0]);
  const frame = E.frame === 'COLOR' && E.autoMatch && pic ? C.toInt(C.darkTint(C.palette(pic, 3)[0] || C.fromHex('#2b2b2b'), 0.45)) : E.frameColor;
  theme = { onBg, dark, text, a, b, ca, cb, viz, frame };
  // Liquid Glass: the bar takes a hint of the cover colour, the play button glows in its brightest colour
  const root = document.documentElement.style;
  const dom = app.art ? (C.palette(app.art, 1)[0] || C.fromHex('#8A7F74')) : C.fromHex('#8A7F74');
  root.setProperty('--tint', C.css(dom, 0.14));
  root.setProperty('--glow', C.css(C.brightest(app.art), 1));
  root.setProperty('--glow-soft', C.css(C.brightest(app.art), 0.45));
  return theme;
}

function average(img) {
  const c = canvas(6, 6), x = c.getContext('2d', { willReadFrequently: true });
  x.drawImage(img, 0, 0, 6, 6);
  const d = x.getImageData(0, 0, 6, 6).data; let r = 0, g = 0, b = 0;
  for (let i = 0; i < d.length; i += 4) { r += d[i]; g += d[i + 1]; b += d[i + 2]; }
  return { r: r / 36, g: g / 36, b: b / 36 };
}

// ---------------------------------------------------------------- layout
const bgC = $('#bg'), scC = $('#scene'), sx = scC.getContext('2d');
let W = 0, H = 0, dpr = 1, L = null, needLayout = true;
function dirty() { needLayout = true; }
addEventListener('resize', dirty);

function layout() {
  W = innerWidth; H = innerHeight; dpr = Math.min(2, devicePixelRatio || 1);
  for (const c of [bgC, scC]) { const w = Math.round(W * dpr), h = Math.round(H * dpr); if (c.width !== w || c.height !== h) { c.width = w; c.height = h; } }
  const showLy = !!((E.lyrics && app.track) || !app.track);
  const portrait = H > W * 1.15;
  const UW = app.studio?.isOpen() && W > 980 ? W - 404 : W;
  let scene = { x: 0, y: 0, w: UW, h: H }, ly = null;
  // Untertitel / Poster: the record keeps the whole stage, the lyrics lie over it
  const stage = E.lyOnly ? 'FULL' : (E.lyStage === 'FULL' ? 'SIDE' : E.lyStage);
  lyRoot.dataset.stage = showLy && app.track ? stage : '';
  if (showLy && app.track && stage === 'SUBTITLE') {
    ly = { x: UW * 0.06, y: H * 0.74, w: UW * 0.88, h: H * 0.2 };
  } else if (showLy && app.track && stage === 'POSTER') {
    ly = { x: UW * 0.08, y: H * 0.14, w: UW * 0.84, h: H * 0.7 };
  } else if (showLy && E.lyOnly && app.track) {
    ly = { x: UW * 0.08, y: H * 0.1, w: UW * 0.84, h: H * 0.72 };
    scene = null;
  } else if (showLy && portrait) {
    const lh = H * clamp(E.lyHeight, 0.3, 0.7);
    scene = { x: 0, y: 0, w: UW, h: H - lh };
    ly = { x: UW * 0.07, y: H - lh, w: UW * 0.86, h: lh - Math.min(110, H * 0.1) };
  } else if (showLy) {
    const lw = UW * clamp(E.lyWidth, 0.25, 0.65);
    scene = E.lyLeft ? { x: lw, y: 0, w: UW - lw, h: H } : { x: 0, y: 0, w: UW - lw, h: H };
    ly = E.lyLeft ? { x: UW * 0.04, y: H * 0.12, w: lw - UW * 0.04, h: H * 0.7 } : { x: UW - lw, y: H * 0.12, w: lw - UW * 0.05, h: H * 0.7 };
  }
  let geo = null;
  if (scene) {
    const g = sceneLayout(scene.w, scene.h * 0.94, E.discScale, E.coverScale, E.discOut);
    const z = E.sceneZoom, mx = scene.x + scene.w / 2, my = scene.y + scene.h * 0.47;
    const tx = (x) => mx + (x + scene.x - mx) * z + E.sceneX * W, ty = (y) => my + (y + scene.y + scene.h * 0.0 - my) * z + E.sceneY * H;
    geo = { sleeve: { x: tx(g.sleeve.x), y: ty(g.sleeve.y), w: g.sleeve.w * z, h: g.sleeve.h * z }, cx: tx(g.cx), cy: ty(g.cy), r: g.r * z, vertical: g.vertical, mini: false };
  } else {
    const r = Math.min(W, H) * 0.085;
    geo = { sleeve: null, cx: UW - r * 1.6, cy: H - r * 1.6 - (H > 500 ? 70 : 0), r, vertical: false, mini: true };
  }
  L = { scene, ly, geo, portrait };
  computeTheme();
  renderStatic();
  placeDom();
  needLayout = false;
}

// cached pictures
const cache = {};
function cached(name, key, make) {
  if (cache[name]?.key !== key) cache[name] = { key, v: make() };
  return cache[name].v;
}
function renderStatic() {
  // background
  const pk = E.bg === 'PHOTO' && app.photo ? app.photo.src.length + ':' + app.photo.width : '';
  const bk = [E.bg, bgC.width, bgC.height, app.artKey, pk, E.photoBlur, E.photoDim].join('|');
  if (cache.bg?.key !== bk) {
    const photo = E.bg === 'PHOTO' && app.photo ? { img: app.photo, blur: E.photoBlur, dim: E.photoDim, zoom: 1, offX: 0, offY: 0 } : null;
    const c = renderBackdrop(E.bg === 'PHOTO' && !app.photo ? 'COVER_DARK' : E.bg, bgC.width, bgC.height, app.art, photo);
    bgC.getContext('2d').drawImage(c, 0, 0);
    cache.bg = { key: bk };
  }
}
function discFor(r) {
  const size = Math.min(1600, Math.round(r * 2 * dpr));
  const d = app.design(); loadAssets(d);
  const t = app.track;
  const key = [JSON.stringify(d), app.artKey, t?.title, t?.artist, size, !!app.assets[d.image], !!app.assets[d.drawing]].join('|');
  return cached(r === L.geo.r ? 'disc' : 'disc2', key, () => {
    const [title, artist] = t ? Ly.clean(t.title, t.artist) : ['Vinyla', ''];
    return renderDisc(size, d, app.art, title, artist, app.assets);
  });
}

// ---------------------------------------------------------------- DOM pieces (info, clock, empty, lyrics box)
const info = $('#info'), clockEl = $('#clock'), empty = $('#empty');
function placeDom() {
  const th = theme, g = L.geo;
  // lyrics area
  if (L.ly && app.track) {
    Object.assign(lyRoot.style, { left: L.ly.x + 'px', top: L.ly.y + 'px', width: L.ly.w + 'px', height: L.ly.h + 'px', display: '' });
  } else lyRoot.style.display = 'none';
  lyRoot.classList.toggle('light', !th.dark);
  const st = lyRoot.dataset.stage;
  const align = st === 'SUBTITLE' ? 'center' : st === 'POSTER' ? 'start' : E.lyAlign === 'CENTER' ? 'center' : E.lyAlign === 'START' ? 'start' : (E.lyMode === 'LIST' && !E.lyOnly && !L.portrait ? 'start' : 'center');
  lyRoot.dataset.align = align;
  lyRoot.style.textShadow = th.dark ? '0 2px 14px rgba(0,0,0,0.25)' : 'none';

  // song info under the cover
  const t = app.track;
  if (t && E.songInfo !== 'OFF' && g.sleeve && !g.vertical && !['SUBTITLE', 'POSTER'].includes(lyRoot.dataset.stage)) {
    const [title, artist] = Ly.clean(t.title, t.artist);
    info.style.display = '';
    const own = E.songInfo === 'CUSTOM';
    info.className = E.songInfo === 'GRADIENT' || (own && E.songGrad) ? 'grad' : '';
    // own title: own colours, the lyrics font (Arabic titles get its Arabic partner), own size
    const f = own && E.songFont !== 'APP' ? fontSpec(E.songFont, E.arFont) : null;
    for (const [el, txt] of [[info.querySelector('.t'), title], [info.querySelector('.a'), artist]]) {
      const rtl = Ly.isRtl(txt);
      el.style.fontFamily = f ? (rtl ? f.arabic : f.latin) : ''; el.style.fontWeight = f ? (rtl ? f.aw : f.lw) : '';
      el.dir = rtl ? 'rtl' : 'ltr';
    }
    info.querySelector('.t').textContent = title;
    info.querySelector('.a').textContent = artist;
    const w = g.sleeve.w;
    Object.assign(info.style, { left: g.sleeve.x + 'px', top: g.sleeve.y + g.sleeve.h + Math.max(10, w * 0.05) + 'px', width: w + 'px', color: C.css(th.text) });
    info.style.setProperty('--s', clamp(w * 0.065, 13, 26) * (own ? E.songScale : 1) + 'px');
    info.style.setProperty('--ia', C.css(own ? C.fromInt(E.songCA) : th.a)); info.style.setProperty('--ib', C.css(own ? C.fromInt(E.songCB) : th.b));
    if (own && !E.songGrad) info.style.color = C.css(C.fromInt(E.songCA));
  } else info.style.display = 'none';

  // clock
  if (E.clock) {
    clockEl.style.display = '';
    const size = Math.min(W, H) * 0.12 * E.clScale;
    clockEl.style.setProperty('--cs', size + 'px');
    styleClock(clockEl.querySelector('.ct'), E.clFont, E.clFx, th.ca, th.cb, size);
    clockEl.querySelector('.cd').style.color = C.css(th.ca.r != null ? (E.clFx === 'NEON' ? C.mix(th.ca, C.WHITE, 0.4) : th.ca) : th.text);
    clockEl.querySelector('.cd').style.display = E.clDate ? '' : 'none';
    clockEl.querySelector('.cd').style.textShadow = E.clFx === 'SHADOW' || E.clFx === 'NEON' ? '0 2px 10px rgba(0,0,0,0.35)' : 'none';
    tickClock(true);
    const m = Math.min(W, H) * 0.035;
    const r = clockEl.getBoundingClientRect();
    const pos = E.clPos;
    let x = pos.endsWith('LEFT') ? m : pos.endsWith('RIGHT') ? W - r.width - m : (W - r.width) / 2;
    let y = pos.startsWith('TOP') ? m : H - r.height - m - 70;
    x += E.clDX * W; y += E.clDY * H;
    x = clamp(x, 0, Math.max(0, W - r.width)); y = clamp(y, 0, Math.max(0, H - r.height));
    clockEl.style.left = x + 'px'; clockEl.style.top = y + 'px';
    clockEl.style.textAlign = pos.endsWith('RIGHT') ? 'right' : pos === 'TOP_CENTER' ? 'center' : 'left';
  } else clockEl.style.display = 'none';

  // nothing playing
  if (!t) {
    empty.classList.add('show');
    const box = L.ly || { x: 0, y: 0, w: W, h: H };
    const w = Math.min(540, box.w * 0.96);
    Object.assign(empty.style, { left: box.x + (box.w - w) / 2 + 'px', top: Math.max(16, box.y + box.h / 2 - empty.offsetHeight / 2) + 'px', width: w + 'px' });
  } else empty.classList.remove('show');
}

let lastClockText = '';
function tickClock(force) {
  if (!E.clock && !nightOn) return;
  const d = new Date(), tt = timeText(d, E.cl24, E.clSec);
  const txt = tt.main + tt.suffix + (E.clDate ? dateText(d) : '');
  if (!force && txt === lastClockText) return;
  lastClockText = txt;
  const ct = clockEl.querySelector('.ct');
  ct.innerHTML = '';
  ct.append(tt.main);
  if (tt.suffix) { const s = document.createElement('span'); s.className = 'cs'; s.textContent = tt.suffix.trim(); ct.append(s); }
  clockEl.querySelector('.cd').textContent = dateText(d);
  if (nightOn) fillNight(d);
}

// ---------------------------------------------------------------- the scene, every frame
let angle = 0, spin = 0, armTheta = -3, armVel = 0, lastT = performance.now(), fps = 60;
const particles = [];
function frame(now) {
  requestAnimationFrame(frame);
  const dt = Math.min(0.1, (now - lastT) / 1000); lastT = now;
  fps = fps * 0.95 + (1 / Math.max(dt, 0.001)) * 0.05;
  if (needLayout) layout();
  const g = L.geo, th = theme;
  const isPlaying = playing && !!app.track;
  liveTick(dt, isPlaying);
  // motor: quick at first, then settles - stop: the platter coasts out evenly in about a second (like on Android)
  spin = isPlaying ? spin + (1 - spin) * Math.min(1, dt * 4) : Math.max(0, spin - dt / 1.05);
  angle = (angle + E.rpm * 6 * spin * dt) % 360;
  const t = app.track, p = pos(), dur = t?.durationMs || 0;
  const prog = dur > 0 ? clamp(p / dur, 0, 1) : 0;
  const armTarget = isPlaying || (t && spin > 0.2) ? 13 + 17 * prog : -3;
  // the arm swings in and settles with a small bounce (damped spring)
  for (let i = 0, h = dt / 2; i < 2; i++) { armVel += (45 * (armTarget - armTheta) - 8 * armVel) * h; armTheta += armVel * h; }

  const x = sx;
  x.setTransform(dpr, 0, 0, dpr, 0, 0);
  x.clearRect(0, 0, W, H);
  const r = g.r;
  const beat = isPlaying ? simBeat(now / 1000) : 0;
  if (E.viz !== 'OFF' && !g.mini) drawViz(x, g.cx, g.cy, r, beat, now / 1000, th.viz, E.vizStr);

  const drawDisc = () => {
    const disc = discFor(r);
    const sh = cached('shadow', [Math.round(r), dpr].join(), () => {
      const s = canvas(r * 2.6 * dpr, r * 2.6 * dpr), c = s.getContext('2d');
      c.filter = `blur(${r * 0.06 * dpr}px)`; c.fillStyle = 'rgba(0,0,0,0.42)';
      c.beginPath(); c.arc(s.width / 2, s.height / 2 + r * 0.03 * dpr, r * dpr * 0.99, 0, Math.PI * 2); c.fill(); return s;
    });
    x.drawImage(sh, g.cx - r * 1.3, g.cy - r * 1.3, r * 2.6, r * 2.6);
    x.save(); x.translate(g.cx, g.cy); x.rotate(angle * Math.PI / 180);
    x.drawImage(disc, -r, -r, r * 2, r * 2);
    if (E.dust > 0.01) x.drawImage(cached('dust', [Math.round(r), E.dust, dpr].join(), () => renderDust(Math.round(r * 2 * dpr), E.dust)), -r, -r, r * 2, r * 2);
    x.restore();
    if (E.sheen > 0.01) x.drawImage(cached('sheen', [Math.round(r), E.sheen, dpr].join(), () => renderSheen(Math.round(r * 2 * dpr), E.sheen)), g.cx - r, g.cy - r, r * 2, r * 2);
  };
  const drawSleeve = () => {
    if (!g.sleeve) return;
    const s = g.sleeve;
    const sl = cached('sleeve', [Math.round(s.w), dpr, app.artKey, E.frame, th.frame].join('|'), () => renderSleeve(Math.round(s.w * dpr), app.art, E.frame, th.frame));
    const pad = sl.pad / dpr;
    x.save(); x.translate(s.x + s.w / 2, s.y + s.h / 2); x.rotate(E.coverTilt * Math.PI / 180);
    x.drawImage(sl.canvas, -s.w / 2 - pad, -s.h / 2 - pad, s.w + pad * 2, s.h + pad * 2);
    x.restore();
  };
  if (E.discOnTop) { drawSleeve(); drawDisc(); } else { drawDisc(); drawSleeve(); }
  if (E.tonearm && !g.mini) drawTonearm(x, g.cx, g.cy, r, armTheta, E.armStyle);
  if (E.glassFx !== 'OFF') drawGlass(x, dt, E.glassFx);

  // lyrics
  if (L.ly && app.track) {
    const base = th.text;
    const stg = lyRoot.dataset.stage;
    // subtitles and poster: one line with the karaoke fill, sized for the stage
    const size = (stg === 'SUBTITLE' ? clamp(Math.min(W * 0.03, H * 0.055), 20, 52)
      : stg === 'POSTER' ? clamp(Math.min(W * 0.06, H * 0.11), 30, 120)
      : E.lyOnly ? clamp(Math.min(W * 0.052, H * 0.1), 26, 96) : clamp(Math.min(L.ly.w * 0.075, H * 0.075), 20, 70)) * E.lyScale;
    const mode = stg === 'SUBTITLE' || stg === 'POSTER' ? 'KARAOKE' : E.lyMode;
    lyv.setLook({ a: th.a, b: th.b, base, font: E.lyFont, ar: E.arFont, depth: !!E.lyDepth, align: lyRoot.dataset.align }, mode, size, E.lyFill);
    lyv.update(p, dur, now);
  }
  // control bar progress
  if (!document.body.classList.contains('hide-ui')) barTick(p, dur);
  tickClock(false);
  if (nightOn) nightTick(now, dt);
  idleCheck(now);
}

function simBeat(t) {
  const b = 118 / 60, ph = (t * b) % 1;
  return Math.pow(1 - ph, 3) * (0.75 + 0.25 * Math.sin(t * 0.7)) + 0.12 * Math.sin(t * 3.1);
}
function drawViz(x, cx, cy, r, beat, t, col, str) {
  x.save();
  if (E.viz === 'GLOW') {
    const R = r * (1.02 + 0.1 * str * beat);
    const g = x.createRadialGradient(cx, cy, r * 0.9, cx, cy, R * 1.35);
    g.addColorStop(0, C.css(col, 0)); g.addColorStop(0.18, C.css(col, 0.55 * str * (0.5 + beat * 0.6))); g.addColorStop(1, C.css(col, 0));
    x.fillStyle = g; x.beginPath(); x.arc(cx, cy, R * 1.35, 0, Math.PI * 2); x.fill();
  } else if (E.viz === 'BARS') {
    const n = 72; x.strokeStyle = C.css(col, 0.85); x.lineCap = 'round'; x.lineWidth = Math.max(2, r * 0.022);
    x.shadowColor = C.css(col, 0.8); x.shadowBlur = r * 0.05;
    for (let i = 0; i < n; i++) {
      const a = i / n * Math.PI * 2, wob = 0.5 + 0.5 * Math.sin(i * 1.7 + t * 3.2) * Math.sin(i * 0.37 - t * 1.3);
      const len = r * (0.04 + str * 0.18 * wob * (0.35 + beat));
      const r0 = r * 1.05;
      x.beginPath(); x.moveTo(cx + Math.cos(a) * r0, cy + Math.sin(a) * r0); x.lineTo(cx + Math.cos(a) * (r0 + len), cy + Math.sin(a) * (r0 + len)); x.stroke();
    }
  } else if (E.viz === 'HAIRLINE') {
    // one fine line around the record, breathing gently with the music
    x.lineWidth = Math.max(1, r * 0.0045); x.strokeStyle = C.css(col, 0.6 + 0.35 * beat * str);
    x.beginPath();
    for (let i = 0; i <= 220; i++) {
      const a = i / 220 * Math.PI * 2 - Math.PI / 2 + t / 9;
      const rr = r * (1.045 + 0.035 * str * (0.3 + 0.7 * beat) * (0.5 + 0.5 * Math.sin(a * 3 + t * 1.7)));
      const px = cx + Math.cos(a) * rr, py = cy + Math.sin(a) * rr;
      if (i) x.lineTo(px, py); else x.moveTo(px, py);
    }
    x.closePath(); x.stroke();
    x.lineWidth *= 0.7; x.strokeStyle = C.css(col, 0.16); x.beginPath(); x.arc(cx, cy, r * 1.075, 0, Math.PI * 2); x.stroke();
  } else if (E.viz === 'WAVE') {
    x.strokeStyle = C.css(col, 0.8); x.lineWidth = Math.max(2, r * 0.014); x.shadowColor = C.css(col); x.shadowBlur = r * 0.06;
    for (let k = 0; k < 2; k++) {
      x.beginPath();
      for (let i = 0; i <= 180; i++) {
        const a = i / 180 * Math.PI * 2;
        const rr = r * (1.06 + k * 0.05) + r * str * 0.06 * (0.4 + beat) * Math.sin(a * (6 + k * 3) + t * (2 + k)) ;
        const px = cx + Math.cos(a) * rr, py = cy + Math.sin(a) * rr;
        if (i) x.lineTo(px, py); else x.moveTo(px, py);
      }
      x.globalAlpha = k ? 0.5 : 1; x.stroke();
    }
  }
  x.restore();
}
function drawGlass(x, dt, kind) {
  const want = kind === 'RAIN' ? 70 : 110;
  while (particles.length < want) particles.push(newDrop(kind, true));
  if (particles.length > want) particles.length = want;
  x.save();
  for (let i = 0; i < particles.length; i++) {
    const d = particles[i];
    if (d.kind !== kind) { particles[i] = newDrop(kind, true); continue; }
    if (kind === 'RAIN') {
      if (d.wait > 0) d.wait -= dt; else d.y += d.v * dt * H;
      const rr = d.s * Math.min(W, H) * 0.006;
      x.fillStyle = 'rgba(255,255,255,0.10)'; x.strokeStyle = 'rgba(255,255,255,0.32)'; x.lineWidth = 1;
      x.beginPath(); x.ellipse(d.x * W, d.y * H, rr, rr * 1.25, 0, 0, Math.PI * 2); x.fill(); x.stroke();
      if (d.wait <= 0) { x.strokeStyle = 'rgba(255,255,255,0.08)'; x.lineWidth = rr * 0.8; x.beginPath(); x.moveTo(d.x * W, d.y * H - rr); x.lineTo(d.x * W, d.y * H - rr - d.trail * H); x.stroke(); d.trail = Math.min(0.12, d.trail + d.v * dt * 0.5); }
      if (d.y > 1.05) particles[i] = newDrop(kind, false);
    } else {
      d.y += d.v * dt; d.x += Math.sin(d.y * 9 + d.s * 10) * dt * 0.02;
      x.fillStyle = `rgba(255,255,255,${0.55 + d.s * 0.35})`;
      x.beginPath(); x.arc(d.x * W, d.y * H, 1 + d.s * 2.6, 0, Math.PI * 2); x.fill();
      if (d.y > 1.02) particles[i] = newDrop(kind, false);
    }
  }
  x.restore();
}
function newDrop(kind, anywhere) {
  const s = Math.random();
  return kind === 'RAIN'
    ? { kind, x: Math.random(), y: anywhere ? Math.random() : -0.05, s: 0.6 + s * 1.4, v: s < 0.35 ? 0.05 + Math.random() * 0.25 : 0, wait: Math.random() * 6, trail: 0 }
    : { kind, x: Math.random(), y: anywhere ? Math.random() : -0.02, s, v: 0.03 + s * 0.06 };
}

// ---------------------------------------------------------------- control bar
const bar = $('#bar');
const ICON = {
  prev: 'M6 6h2v12H6zm3.5 6 8.5 6V6z', next: 'M16 6h2v12h-2zM6 18l8.5-6L6 6z', play: 'M8 5v14l11-7z', pause: 'M6 5h4v14H6zm8 0h4v14h-4z',
  lyrics: 'M4 6h16v2H4zm0 5h10v2H4zm0 5h13v2H4z', moon: 'M12.3 2.1A10 10 0 1 0 21.9 11.7 7.5 7.5 0 0 1 12.3 2.1z',
  studio: 'M12 3a9 9 0 0 0 0 18c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61-.38-.99 0-.83.67-1.5 1.5-1.5H16a5 5 0 0 0 5-5c0-4.42-4.03-8-9-8zm-5.5 9a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3zm3-4a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3zm5 0a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3zm3 4a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3z',
  full: 'M5 5h5v2H7v3H5zm9 0h5v5h-2V7h-3zM5 14h2v3h3v2H5zm12 0h2v5h-5v-2h3z', exit: 'M8 5h2v5H5V8h3zm6 0h2v3h3v2h-5zM5 14h5v5H8v-3H5zm9 0h5v2h-3v3h-2z',
  devices: DEVICES_ICON,
  shuffle: 'M14.8 4H20v5.2l-1.9-1.9-12.7 12.7-1.4-1.4L16.7 5.9zm-10.2.2 5.2 5.2-1.4 1.4-5.2-5.2zm9.6 9 1.4-1.4 2.6 2.6L20 14.8V20h-5.2l1.6-1.6z',
};
const svg = (n) => `<svg viewBox="0 0 24 24"><path d="${ICON[n]}"/></svg>`;
bar.innerHTML = `
  <div class="meta"><div class="src"></div><div class="prog"><div class="track"><div class="fill"></div></div></div><div class="times"><span class="t0"></span><span class="t1"></span></div></div>
  <button class="ib tip" data-k="prev" data-tip="Zurück">${svg('prev')}</button>
  <button class="ib big tip" data-k="toggle" data-tip="Play / Pause (Leertaste)">${svg('play')}</button>
  <button class="ib tip" data-k="next" data-tip="Weiter">${svg('next')}</button>
  <div class="sep"></div>
  <button class="ib tip" data-k="lyrics" data-tip="Lyrics (L)">${svg('lyrics')}</button>
  <button class="ib tip" data-k="surprise" data-tip="Überrasch mich (U)">${svg('shuffle')}</button>
  <button class="ib tip" data-k="studio" data-tip="Studio (S)">${svg('studio')}</button>
  <button class="ib tip" data-k="devices" data-tip="Geräte im WLAN (G)">${svg('devices')}</button>
  <button class="ib tip" data-k="night" data-tip="Nachtuhr (N)">${svg('moon')}</button>
  <button class="ib tip" data-k="full" data-tip="Vollbild (F)">${svg('full')}</button>`;
const fmt = (ms) => { const s = Math.max(0, Math.floor(ms / 1000)); return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`; };
bar.addEventListener('click', (e) => {
  const b = e.target.closest('[data-k]'); if (!b) return;
  action(b.dataset.k);
});
// how the bar behaves (Studio → Hilfe → Leiste): hides / stays faintly / floats where you drag it
function applyBarMode() {
  const m = S['pc.bar'] || 'AUTO';
  document.body.classList.toggle('bar-pill', m === 'PILL');
  document.body.classList.toggle('bar-free', m === 'FREE');
  // size: zoom the contents (zooming the bar itself would also move its free position)
  const z = String(Math.min(1.3, Math.max(0.6, S['pc.barScale'] || 1)));
  for (const c of bar.children) c.style.zoom = z;
  bar.style.padding = `calc(var(--dock-pad) * ${z})`;
  bar.style.left = m === 'FREE' ? (S['pc.barX'] * 100) + '%' : '';
  bar.style.top = m === 'FREE' ? (S['pc.barY'] * 100) + '%' : '';
}
let bdrag = null;
bar.addEventListener('pointerdown', (e) => {
  if (S['pc.bar'] !== 'FREE' || e.button !== 0 || e.target.closest('button, .prog, input')) return;
  const r = bar.getBoundingClientRect();
  bdrag = { dx: e.clientX - (r.left + r.width / 2), dy: e.clientY - (r.top + r.height / 2), w: r.width, h: r.height };
  bar.setPointerCapture(e.pointerId); bar.classList.add('dragging');
});
bar.addEventListener('pointermove', (e) => {
  if (!bdrag) return;
  const m = 12;
  bar.style.left = clamp(e.clientX - bdrag.dx, bdrag.w / 2 + m, innerWidth - bdrag.w / 2 - m) + 'px';
  bar.style.top = clamp(e.clientY - bdrag.dy, bdrag.h / 2 + m, innerHeight - bdrag.h / 2 - m) + 'px';
});
const endBarDrag = () => {
  if (!bdrag) return;
  const r = bar.getBoundingClientRect(), m = 12;
  let cx = r.left + r.width / 2, cy = r.top + r.height / 2;
  // snaps to the middle / the edges when it is close
  const near = (v, list) => list.reduce((a, b) => (Math.abs(b - v) < Math.abs(a - v) ? b : a));
  const nx = near(cx, [r.width / 2 + m, innerWidth / 2, innerWidth - r.width / 2 - m]);
  const ny = near(cy, [r.height / 2 + m, innerHeight / 2, innerHeight - r.height / 2 - m]);
  if (Math.abs(nx - cx) < innerWidth * 0.12) cx = nx;
  if (Math.abs(ny - cy) < innerHeight * 0.08) cy = ny;
  bdrag = null; bar.classList.remove('dragging');
  app.setMany({ 'pc.barX': cx / innerWidth, 'pc.barY': cy / innerHeight });
};
bar.addEventListener('pointerup', endBarDrag);
bar.addEventListener('pointercancel', endBarDrag);
applyBarMode();
function action(k) {
  switch (k) {
    case 'prev': case 'next': send(k); break;
    case 'toggle': send('toggle'); playing = !playing; posBase = pos(); posAt = performance.now(); updateBar(); break;
    case 'lyrics': app.set('lyrics', !S.lyrics); app.toast(S.lyrics ? 'Lyrics an' : 'Lyrics aus', 1200); break;
    case 'studio': app.studio.toggle(); break;
    case 'devices': app.devices.toggle(); break;
    case 'night': showNight(); break;
    case 'full': send('fullscreen'); break;
    case 'surprise': app.surprise(false); break;
  }
}
const prog = bar.querySelector('.prog');
// elastic scrubber: grows while hovered / held, shows a glass bubble with the time, drag to seek, let go = jump
const bubble = document.createElement('div'); bubble.className = 'bubble'; prog.append(bubble);
let scrub = null; // fraction while dragging
const fracAt = (e) => { const r = prog.getBoundingClientRect(); return clamp((e.clientX - r.left) / r.width, 0, 1); };
function showBubble(f) {
  const t = app.track; if (!t || !(t.durationMs > 0)) return;
  bubble.textContent = fmt(f * t.durationMs); bubble.style.left = (f * 100) + '%';
}
prog.addEventListener('pointermove', (e) => { showBubble(fracAt(e)); if (scrub != null) { scrub = fracAt(e); barTick(scrub * (app.track?.durationMs || 0), app.track?.durationMs || 0); } });
prog.addEventListener('pointerdown', (e) => {
  const t = app.track; if (!t || !t.canSeek || !(t.durationMs > 0)) return;
  prog.setPointerCapture(e.pointerId); prog.classList.add('held'); scrub = fracAt(e); showBubble(scrub);
});
const endScrub = (e) => {
  if (scrub == null) return;
  const t = app.track, ms = clamp(scrub, 0, 1) * (t?.durationMs || 0);
  scrub = null; prog.classList.remove('held');
  if (t) { send('seek', { ms: Math.round(ms) }); posBase = ms; posAt = performance.now(); }
};
prog.addEventListener('pointerup', endScrub);
prog.addEventListener('pointercancel', () => { scrub = null; prog.classList.remove('held'); });
function updateBar() {
  const t = app.track;
  bar.querySelector('[data-k=toggle]').innerHTML = svg(playing ? 'pause' : 'play');
  bar.classList.toggle('playing', !!(playing && t));
  bar.querySelector('[data-k=prev]').disabled = !t?.canPrev;
  bar.querySelector('[data-k=next]').disabled = !t?.canNext;
  bar.querySelector('[data-k=toggle]').disabled = !t;
  bar.querySelector('[data-k=lyrics]').classList.toggle('on', !!S.lyrics);
  bar.querySelector('[data-k=full]').innerHTML = svg(app.fullscreen ? 'exit' : 'full');
  const src = bar.querySelector('.src');
  src.textContent = t ? `${t.sourceName || 'Player'} · ${Ly.clean(t.title, t.artist).join(' – ')}` : 'Kein Lied – starte Musik';
  prog.style.visibility = t && t.durationMs > 0 ? '' : 'hidden';
  bar.querySelector('.times').style.visibility = t && t.durationMs > 0 ? '' : 'hidden';
}
let lastBarSec = -1;
function barTick(p, dur) {
  if (scrub != null && dur > 0) p = scrub * dur;
  bar.querySelector('.fill').style.width = (dur > 0 ? clamp(p / dur, 0, 1) * 100 : 0) + '%';
  const s = Math.floor(p / 1000);
  if (s !== lastBarSec) { lastBarSec = s; bar.querySelector('.t0').textContent = fmt(p); bar.querySelector('.t1').textContent = dur > 0 ? '-' + fmt(dur - p) : ''; }
}

// hide controls + cursor when the mouse rests
let lastInput = performance.now(), uiHidden = false;
function wake() {
  lastInput = performance.now();
  if (uiHidden) { uiHidden = false; document.body.classList.remove('hide-ui', 'idle'); }
}
['mousemove', 'mousedown', 'wheel', 'keydown', 'touchstart'].forEach((ev) => addEventListener(ev, wake, { passive: true }));
function idleCheck(now) {
  const quiet = now - lastInput;
  const busy = app.studio?.isOpen() || dlg.classList.contains('show') || !app.track || bar.matches(':hover');
  if (!uiHidden && !busy && quiet > 3000) { uiHidden = true; document.body.classList.add('hide-ui', 'idle'); }
  const mins = S['pc.idleClock'];
  if (mins > 0 && !nightOn && quiet > mins * 60000 && !app.studio?.isOpen()) showNight(true);
}

// ---------------------------------------------------------------- Nachtuhr
const night = $('#night');
let nightOn = false, nightAt = 0;
const nightDisc = night.querySelector('.song canvas'), ndx = nightDisc.getContext('2d');
function fillNight(d) {
  const tt = timeText(d, E.cl24, E.clSec);
  const nt = night.querySelector('.nt');
  nt.innerHTML = ''; nt.append(tt.main);
  if (tt.suffix) { const s = document.createElement('span'); s.className = 'ns'; s.textContent = tt.suffix.trim(); nt.append(s); }
  night.querySelector('.nd').textContent = dateText(d);
}
function showNight(auto) {
  if (nightOn) return;
  nightOn = true; nightAt = performance.now();
  const d = new Date();
  const th = theme;
  const size = Math.min(W * 0.2, H * 0.3);
  const nt = night.querySelector('.nt');
  const nightTime = d.getHours() >= 22 || d.getHours() < 6;
  let a = th.ca, b = th.cb;
  if (E.clColorMode === 'WHITE' || C.luminance(a) < 0.25) { a = C.fromHex('#F2F2F2'); b = C.fromHex('#BFC6D0'); }
  styleClock(nt, E.clFont, E.clFx === 'OUTLINE' ? 'OUTLINE' : E.clFx === 'NEON' ? 'NEON' : E.clFx === 'GRADIENT' ? 'GRADIENT' : 'PLAIN', a, b, size);
  night.querySelector('.nd').style.color = C.css(C.mix(a, C.WHITE, 0.5));
  night.querySelector('.bg').style.backgroundImage = app.artUrl ? `url("${app.artUrl}")` : 'none';
  night.style.setProperty('--dim', nightTime ? 0.6 : 1);
  night.querySelector('.wrap').style.opacity = nightTime ? 0.62 : 1;
  fillNight(d);
  night.classList.add('show');
  night.querySelector('.close').textContent = 'Klicken oder Taste drücken zum Schließen';
  // the small clock flies into the big one
  const wrap = night.querySelector('.wrap');
  const from = E.clock && !auto ? clockEl.querySelector('.ct').getBoundingClientRect() : null;
  const to = nt.getBoundingClientRect();
  night.animate([{ backgroundColor: 'rgba(0,0,0,0)' }, { backgroundColor: 'rgba(0,0,0,0.95)' }], { duration: 650, easing: 'ease-out' });
  if (from && from.width > 0) {
    const sc = from.height / to.height, dx = from.left + from.width / 2 - (to.left + to.width / 2), dy = from.top + from.height / 2 - (to.top + to.height / 2);
    nt.animate([{ transform: `translate(${dx}px,${dy}px) scale(${sc})` }, { transform: 'none' }], { duration: 800, easing: 'cubic-bezier(.2,.8,.2,1)' });
    for (const el of [night.querySelector('.nd'), night.querySelector('.song')]) el.animate([{ opacity: 0, transform: 'translateY(20px)' }, { opacity: 1, transform: 'none' }], { duration: 700, delay: 350, fill: 'backwards' });
    clockEl.style.visibility = 'hidden';
  } else wrap.animate([{ opacity: 0, transform: 'scale(0.94)' }, { opacity: nightTime ? 0.62 : 1, transform: 'none' }], { duration: 700, easing: 'ease-out' });
  if (document.activeElement) document.activeElement.blur();
}
app.showNight = showNight;
function hideNight() {
  if (!nightOn) return;
  nightOn = false;
  const an = night.animate([{ opacity: 1 }, { opacity: 0 }], { duration: 350 });
  an.onfinish = () => { night.classList.remove('show'); clockEl.style.visibility = ''; };
  wake();
}
night.addEventListener('click', hideNight);
function nightTick(now, dt) {
  if (now - nightAt < 300) return;
  const t = now / 1000;
  night.querySelector('.wrap').style.transform = `translate(${Math.sin(t / 47) * W * 0.03}px, ${Math.cos(t / 61) * H * 0.03}px)`;
  const tr = app.track, song = night.querySelector('.song');
  song.style.display = tr ? '' : 'none';
  if (tr) {
    const [title, artist] = Ly.clean(tr.title, tr.artist);
    if (song.dataset.k !== trackKey) { song.dataset.k = trackKey; song.querySelector('.tt').textContent = title; song.querySelector('.aa').textContent = artist; }
    const s = nightDisc.width = nightDisc.height = Math.round(54 * dpr);
    ndx.save(); ndx.translate(s / 2, s / 2); ndx.rotate(angle * Math.PI / 180); ndx.drawImage(discFor(L.geo.r), -s / 2, -s / 2, s, s); ndx.restore();
  }
}

// ---------------------------------------------------------------- keyboard + mouse
addEventListener('keydown', (e) => {
  if (e.target.closest('input, textarea')) { if (e.key === 'Escape') e.target.blur(); return; }
  if (nightOn) { hideNight(); e.preventDefault(); return; }
  const shareDlg = document.querySelector('.dlg.share');
  if (shareDlg) { if (e.key === 'Escape') { shareDlg.remove(); e.preventDefault(); } return; }
  if (app.devices?.isOpen()) return; // the devices window: Tab / Enter work there, Esc closes it
  const t = app.track;
  switch (e.key) {
    case ' ': action('toggle'); break;
    case 'ArrowRight': case 'ArrowLeft':
      if (t?.canSeek) { const ms = clamp(pos() + (e.key === 'ArrowRight' ? 10000 : -10000), 0, t.durationMs || 1e9); send('seek', { ms: Math.round(ms) }); posBase = ms; posAt = performance.now(); }
      break;
    case 'f': case 'F': case 'F11': action('full'); break;
    case 'l': case 'L': action('lyrics'); break;
    case 'n': case 'N': showNight(); break;
    case 's': case 'S': app.studio.toggle(); break;
    case 'g': case 'G': app.devices.toggle(); break;
    case 'u': case 'U': app.surprise(false); break;
    case 't': case 'T': app.shareLyrics(); break;
    case 'Escape':
      if (dlg.classList.contains('show')) dlg.classList.remove('show');
      else if (app.studio.isOpen()) app.studio.close();
      else if (app.fullscreen) send('fullscreen', { on: false });
      break;
    default: return;
  }
  e.preventDefault();
});

// double-click: on the clock -> Nachtuhr, elsewhere -> full screen
addEventListener('dblclick', (e) => {
  if (e.target.closest('#bar, #studio, .dlg, #night, #empty')) return;
  if (e.target.closest('#clock')) { showNight(); return; }
  action('full');
});
// drag the clock around
let drag = null;
clockEl.addEventListener('pointerdown', (e) => {
  drag = { x: e.clientX, y: e.clientY, dx: S.clDX, dy: S.clDY, moved: false };
  clockEl.setPointerCapture(e.pointerId);
});
clockEl.addEventListener('pointermove', (e) => {
  if (!drag) return;
  const mx = e.clientX - drag.x, my = e.clientY - drag.y;
  if (Math.hypot(mx, my) > 4) { drag.moved = true; clockEl.classList.add('dragging'); }
  if (drag.moved) { S.clDX = drag.dx + mx / W; S.clDY = drag.dy + my / H; effective(); }
});
clockEl.addEventListener('pointerup', () => { if (drag?.moved) St.saveSettings(S); drag = null; clockEl.classList.remove('dragging'); });
// move / zoom the scene while the Layout tab is open
let sdrag = null;
scC.addEventListener('pointerdown', (e) => { if (app.studio?.tab() === 'layout') { sdrag = { x: e.clientX, y: e.clientY, sx: S.sceneX, sy: S.sceneY }; scC.setPointerCapture(e.pointerId); } });
scC.addEventListener('pointermove', (e) => { if (sdrag) { S.sceneX = sdrag.sx + (e.clientX - sdrag.x) / W; S.sceneY = sdrag.sy + (e.clientY - sdrag.y) / H; effective(); } });
scC.addEventListener('pointerup', () => { if (sdrag) { St.saveSettings(S); app.studio?.refresh(); } sdrag = null; });
addEventListener('wheel', (e) => {
  if (app.studio?.tab() !== 'layout' || e.target.closest('#studio')) return;
  app.set('sceneZoom', clamp(S.sceneZoom * (e.deltaY < 0 ? 1.05 : 0.95), 0.5, 1.8));
}, { passive: true });

// ---------------------------------------------------------------- surprise
app.surprise = (keepBg) => {
  const r = Math.random;
  const pick = (a) => a[Math.floor(r() * a.length)];
  const o = {
    design: pick(FEATURED), lyMode: pick(['LIST', 'FOCUS', 'POP', 'WAVE', 'STORY', 'TYPE', 'KARAOKE', 'KINO', 'FALL', 'DECODE', 'COLLAGE']),
    lyFont: pick(['CLASSIC', 'MODERN', 'POSTER', 'ELEGANT', 'HAND', 'MARKER']), sheen: 0.35 + r() * 0.4, coverTilt: pick([0, 0, -4, 3, -2]),
    viz: pick(['OFF', 'OFF', 'GLOW', 'BARS', 'WAVE', 'HAIRLINE']), armStyle: pick(['WHITE', 'CHROME', 'WOOD', 'BLACK_GOLD']), frame: pick(['NONE', 'NONE', 'WOOD', 'GOLD', 'GALLERY', 'COLOR', 'METAL']),
    clFont: pick(['THIN', 'ELEGANT', 'POSTER', 'HAND', 'MODERN', 'DIGITAL']), clFx: pick(['SHADOW', 'NEON', 'GRADIENT', 'REFLECT']), lyColorMode: 'AUTO', autoLook: false,
  };
  if (!keepBg) {
    const bgs = ['COVER_LIGHT', 'BLUR', 'GRADIENT', 'AURORA', 'SPOTLIGHT', 'STARS', 'WOOD', 'CONCRETE', 'LINEN', 'MARBLE', 'VELVET', 'NEON', 'SUNSET', 'RAIN', 'WINTER', 'COVER_DARK'];
    if (app.photo) bgs.push('PHOTO', 'PHOTO');
    o.bg = pick(bgs);
  }
  app.setMany(o);
  app.toast(keepBg ? 'Neuer Look – Hintergrund bleibt ✨' : 'Neuer Look ✨', 1500);
};

// ---------------------------------------------------------------- start
app.studio = initStudio(app);
app.devices = initDevices(app);
app.relayout = dirty;
updateBar();
effective();
loadPhoto();
loadVideo();
own.forEach(loadAssets);
send('ready');
send('awake', { on: !!S['pc.awake'] });
if (S['pc.topmost']) send('topmost', { on: true });
if (S['pc.startFull']) send('fullscreen', { on: true });
document.fonts?.ready.then(() => { lyv.lookKey = ''; dirty(); });
setInterval(() => { if (isHost && performance.now() - lastMedia > 6000) send('ready'); }, 5000);
requestAnimationFrame(frame);
