// Settings (same names as in the Android app, so looks can travel between phone, tablet and PC),
// own records, own pictures (IndexedDB) and looks with the VINYLA1 share code.
import { PRESETS, design as mkDesign } from './vinyl.js';

export const SCHEMA = {
  rpm: ['f', 33.333], tonearm: ['b', true], design: ['s', 'preset_auto'], bg: ['s', 'COVER_LIGHT'], showTitle: ['b', false], lyrics: ['b', true],
  armStyle: ['s', 'WHITE'], lyColorMode: ['s', 'AUTO'], lyColor: ['i', 0xffff5a8a | 0], lyFont: ['s', 'CLASSIC'], lyAlign: ['s', 'AUTO'], sheen: ['f', 0.55],
  lyMode: ['s', 'FOCUS'], lyOnly: ['b', false], discScale: ['f', 1], coverScale: ['f', 1], coverTilt: ['f', 0], discOnTop: ['b', false], discOut: ['f', 0.72],
  sceneX: ['f', 0], sceneY: ['f', 0], sceneZoom: ['f', 1], frame: ['s', 'NONE'], frameColor: ['i', 0xff2b2b2b | 0], lyScale: ['f', 1], lyWidth: ['f', 0.44],
  lyHeight: ['f', 0.5], colorCover: ['b', false], lyFill: ['s', 'CLEAN'], lyLeft: ['b', false], clock: ['b', false], clFont: ['s', 'THIN'], clFx: ['s', 'SHADOW'],
  clColorMode: ['s', 'WHITE'], clColor: ['i', 0xffff4fd8 | 0], clPos: ['s', 'TOP_LEFT'], clScale: ['f', 1], cl24: ['b', true], clSec: ['b', false], clDate: ['b', true],
  clAuto: ['b', false], clDX: ['f', 0], clDY: ['f', 0], viz: ['s', 'OFF'], vizStr: ['f', 0.7], vizColorMode: ['s', 'AUTO'], vizColor: ['i', 0xff22e6ff | 0],
  dust: ['f', 0], autoLook: ['b', false], songInfo: ['s', 'GRADIENT'], glassFx: ['s', 'OFF'], photoBlur: ['f', 0.25], photoDim: ['f', 0.15], autoMatch: ['b', true],
  standAuto: ['b', false],
  // moving background: how the video follows the music, darker, softer, darker edges
  videoSync: ['s', 'MUSIC'], videoDim: ['f', 0.25], videoBlur: ['f', 0], vignette: ['f', 0.35],
  // lyrics: depth of field, font for Arabic / Persian, where they stand (SIDE, FULL = lyOnly, SUBTITLE, POSTER)
  lyDepth: ['b', true], arFont: ['s', 'AUTO'], lyStage: ['s', 'SIDE'],
  // own song title (songInfo CUSTOM): colour or gradient, font, size
  songCA: ['i', 0xffffc2d6 | 0], songCB: ['i', 0xff9d8cff | 0], songGrad: ['b', true], songFont: ['s', 'APP'], songScale: ['f', 1],
  // only on the PC
  'pc.awake': ['b', true], 'pc.idleClock': ['i', 0], 'pc.startFull': ['b', false], 'pc.topmost': ['b', false], 'pc.hint': ['b', true],
  // the control bar: AUTO = hides when the mouse rests, PILL = stays faintly, FREE = stays and can be dragged anywhere
  'pc.bar': ['s', 'AUTO'], 'pc.barScale': ['f', 1], 'pc.barX': ['f', 0.5], 'pc.barY': ['f', 0.88],
  // part of the own video that plays (ms, end 0 = to the end)
  'pc.vStart': ['i', 0], 'pc.vEnd': ['i', 0],
};
const DEVICE = new Set(['orient', 'npNotif', 'lyWidgetBg', 'showcaseStart', 'animWidgets', 'hidden', 'looks', 'surpriseBg', 'standAuto']);
const isDevice = (k) => DEVICE.has(k) || k.startsWith('slot') || k.startsWith('pc.');

const LS = 'vinyla.settings';
export function loadSettings() {
  const s = {};
  for (const [k, [, v]] of Object.entries(SCHEMA)) s[k] = v;
  try { Object.assign(s, JSON.parse(localStorage.getItem(LS) || '{}')); } catch { /* fresh */ }
  return s;
}
export function saveSettings(s) { localStorage.setItem(LS, JSON.stringify(s)); }
export function defaultsOf(keys) { const o = {}; keys.forEach((k) => { o[k] = SCHEMA[k][1]; }); return o; }

// ---- own records ----
export const LIVE_ID = 'custom_live';
export function loadDesigns() {
  try { return JSON.parse(localStorage.getItem('vinyla.designs') || '[]').map((d) => mkDesign(d)); } catch { return []; }
}
export function saveDesigns(list) { localStorage.setItem('vinyla.designs', JSON.stringify(list.filter((d) => !d.builtIn))); }
export function allDesigns(own) { return [...PRESETS, ...own]; }
export function findDesign(own, id) { return own.find((d) => d.id === id) || PRESETS.find((d) => d.id === id) || PRESETS[0]; }

// ---- own pictures (background photo, pictures and drawings on records) ----
let dbp = null;
function db() {
  dbp ||= new Promise((res, rej) => {
    const r = indexedDB.open('vinyla', 1);
    r.onupgradeneeded = () => r.result.createObjectStore('assets');
    r.onsuccess = () => res(r.result); r.onerror = () => rej(r.error);
  });
  return dbp;
}
export async function putAsset(name, dataUrl) {
  const d = await db();
  return new Promise((res, rej) => { const t = d.transaction('assets', 'readwrite'); t.objectStore('assets').put(dataUrl, name); t.oncomplete = () => res(); t.onerror = () => rej(t.error); });
}
export async function getAsset(name) {
  const d = await db();
  return new Promise((res) => { const t = d.transaction('assets').objectStore('assets').get(name); t.onsuccess = () => res(t.result || null); t.onerror = () => res(null); });
}
export async function delAsset(name) {
  const d = await db();
  return new Promise((res) => { const t = d.transaction('assets', 'readwrite'); t.objectStore('assets').delete(name); t.oncomplete = () => res(); });
}
export function loadImage(src) {
  return new Promise((res) => { if (!src) return res(null); const i = new Image(); i.onload = () => res(i); i.onerror = () => res(null); i.src = src; });
}

// ---- looks ----
export function loadLooks() { try { return JSON.parse(localStorage.getItem('vinyla.looks') || '[]'); } catch { return []; } }
export function saveLooks(l) { localStorage.setItem('vinyla.looks', JSON.stringify(l)); }

/** The current style as a look (Android format: settings as {key:{t,v}}). */
export function snapshot(settings, current, name) {
  const s = {};
  for (const [k, [t]] of Object.entries(SCHEMA)) {
    if (isDevice(k)) continue;
    s[k] = { t, v: settings[k] };
  }
  let design = null;
  if (!current.builtIn) {
    design = current.id === LIVE_ID ? { ...current, id: 'look_' + crypto.randomUUID(), name } : { ...current };
    s.design = { t: 's', v: design.id };
  }
  return { id: crypto.randomUUID(), name: (name || '').trim() || 'Mein Look', at: Date.now(), settings: s, design: design && strip(design) };
}
const strip = (d) => { const o = { ...d }; delete o.builtIn; return o; };

/** Settings of a look, ready to merge over the current ones (unknown keys and device things are left out). */
export function lookSettings(look) {
  const out = {};
  for (const [k, e] of Object.entries(look.settings || {})) {
    if (isDevice(k) || !SCHEMA[k] || !e || !('v' in e)) continue;
    let v = e.v;
    const t = SCHEMA[k][0];
    if (t === 'f') v = +v; else if (t === 'i') v = (+v) | 0; else if (t === 'b') v = !!v; else v = String(v);
    if (t !== 's' && Number.isNaN(v)) continue;
    out[k] = v;
  }
  return out;
}

export function summary(look) {
  const parts = [];
  const m = look.settings?.lyMode?.v;
  const names = { LIST: 'Liste', FOCUS: 'Fokus', POP: 'Wort-Pop', WAVE: 'Farbwelle', STORY: 'Story', TYPE: 'Tippen', KARAOKE: 'Karaoke', KINO: 'Kino', FALL: 'Fallen', DECODE: 'Decode', COLLAGE: 'Collage' };
  if (names[m]) parts.push(names[m]);
  if (look.settings?.clock?.v) parts.push('Uhr');
  if (look.settings?.viz?.v && look.settings.viz.v !== 'OFF') parts.push('Effekte');
  if (look.design) parts.push('eigene Platte');
  return parts.join(' · ') || 'Look';
}

const PREFIX = 'VINYLA1:';
async function gzip(text) {
  const s = new Blob([new TextEncoder().encode(text)]).stream().pipeThrough(new CompressionStream('gzip'));
  return new Uint8Array(await new Response(s).arrayBuffer());
}
async function gunzip(bytes) {
  const s = new Blob([bytes]).stream().pipeThrough(new DecompressionStream('gzip'));
  return new TextDecoder().decode(await new Response(s).arrayBuffer());
}
function b64(bytes, url) {
  let bin = ''; for (let i = 0; i < bytes.length; i += 0x8000) bin += String.fromCharCode.apply(null, bytes.subarray(i, i + 0x8000));
  const s = btoa(bin);
  return url ? s.replace(/\+/g, '-').replace(/\//g, '_') : s;
}
function unb64(s) {
  const t = s.replace(/-/g, '+').replace(/_/g, '/');
  const bin = atob(t + '==='.slice((t.length + 3) % 4));
  const out = new Uint8Array(bin.length); for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

/** Share code (works both ways with the Android app). Pictures on the record come along (made small). */
export async function encodeLook(look, withPictures = true) {
  const o = JSON.parse(JSON.stringify(look));
  if (withPictures && look.design) {
    const pics = {};
    for (const key of ['image', 'drawing']) {
      const name = look.design[key];
      if (!name) continue;
      const data = await getAsset(name);
      if (data) pics[key] = await small(data, key === 'drawing');
    }
    if (Object.keys(pics).length) o.pics = pics;
  }
  return PREFIX + b64(await gzip(JSON.stringify(o)), true);
}
async function small(dataUrl, keepAlpha) {
  const img = await loadImage(dataUrl);
  if (!img) return dataUrl.split(',')[1];
  const f = Math.min(1, 720 / Math.max(img.width, img.height));
  const c = document.createElement('canvas'); c.width = Math.max(1, img.width * f); c.height = Math.max(1, img.height * f);
  c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
  return c.toDataURL(keepAlpha ? 'image/webp' : 'image/jpeg', 0.82).split(',')[1];
}

/** Finds a code anywhere in a text (chat message ...). Pictures are stored as own assets. Null if none. */
export async function decodeLook(text) {
  const m = /VINYLA1:([A-Za-z0-9_\-=+/]+)/.exec(text || '');
  if (!m) return null;
  try {
    const o = JSON.parse(await gunzip(unb64(m[1])));
    if (o.pics && o.design) {
      for (const key of ['image', 'drawing']) {
        const b = o.pics[key];
        if (!b) continue;
        const mime = b.startsWith('/9j') ? 'image/jpeg' : b.startsWith('iVBOR') ? 'image/png' : 'image/webp';
        const name = crypto.randomUUID() + (key === 'drawing' ? '.png' : '.jpg');
        await putAsset(name, `data:${mime};base64,${b}`);
        o.design[key] = name;
      }
    }
    delete o.pics;
    return { ...o, id: crypto.randomUUID(), at: Date.now(), name: o.name || 'Look', settings: o.settings || {} };
  } catch (e) {
    console.warn('look code', e);
    return null;
  }
}
