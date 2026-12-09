// Lyrics from LRCLIB (free, open) - same search rules as the Android app (LyricsRepo + Names).

const NOISE = ['official', 'video', 'music video', 'audio', 'lyric', 'lyrics', 'visualizer', 'visualiser', 'hd', '4k', 'hq', 'remaster', 'remastered',
  'live', 'version', 'edit', 'mix', 'explicit', 'clean', 'clip', 'mv', 'performance', 'فيديو', 'كليب', 'حصري', 'اوديو', 'أوديو', 'رسمي', 'الرسمي', 'كلمات', 'بالكلمات', 'لايف'];
const BRACKET = /\s*[(\[【「]([^)\]】」]*)[)\]】」]/g;
const FEAT = /\s+(feat\.?|ft\.?|featuring|prod\.?)\s.*$/i;
const ARTIST_NOISE = /(\s*-\s*topic$)|(vevo$)|(\s+official$)|(\s+music$)|(\s+tv$)/i;

const norm = (s) => s.toLowerCase().normalize('NFD').replace(/\p{Mn}+/gu, '').replace(/[^\p{L}\p{N} ]/gu, ' ').replace(/\s+/g, ' ').trim();
export function similarity(a, b) {
  const x = norm(a || ''), y = norm(b || '');
  if (!x || !y) return 0;
  if (x === y) return 1;
  if (x.includes(y) || y.includes(x)) return 0.85;
  const wa = new Set(x.split(' ')), wb = new Set(y.split(' '));
  let n = 0; wa.forEach((w) => { if (wb.has(w)) n++; });
  return n / Math.max(wa.size, wb.size);
}

/** "Artist - Song (Official Video)" by "ArtistVEVO" -> ["Song", "Artist"]. */
export function clean(rawTitle, rawArtist) {
  let title = (rawTitle || '').trim();
  let artist = (rawArtist || '').trim().replace(ARTIST_NOISE, '').trim();
  title = title.replace(BRACKET, (m, inner) => {
    const i = inner.toLowerCase();
    return NOISE.some((n) => i.includes(n)) || i.startsWith('feat') || i.startsWith('ft') ? '' : m;
  }).trim();
  title = title.split(' | ')[0].split(' || ')[0].trim();
  const parts = title.split(/ - | – | — /).map((s) => s.trim()).filter(Boolean);
  if (parts.length >= 2) {
    const first = parts[0];
    if (!artist || similarity(first, artist) > 0.5 || first.toLowerCase().includes(artist.toLowerCase()) || artist.toLowerCase().includes(first.toLowerCase())) {
      if (!artist) artist = first;
      title = parts.slice(1).join(' - ');
    } else if (NOISE.some((n) => parts[parts.length - 1].toLowerCase().includes(n))) title = parts.slice(0, -1).join(' - ');
  }
  title = title.replace(FEAT, '').trim().replace(/^[-–| ]+|[-–| ]+$/g, '');
  artist = artist.replace(FEAT, '').split(/,| & | x | و /)[0].trim();
  return [title || (rawTitle || '').trim(), artist];
}

export function titleVariants(title) {
  const out = new Set([title]);
  const halves = title.split(/ \/ | ／ |\//).map((s) => s.trim()).filter((s) => s.length > 1);
  if (halves.length > 1) halves.forEach((h) => out.add(h));
  out.add(title.replace(BRACKET, '').trim());
  out.add(title.split(' - ')[0].trim());
  return [...out].filter((s) => s.trim()).slice(0, 4);
}

const API = 'https://lrclib.net/api';
const hasLyrics = (o) => o && (o.instrumental || (o.syncedLyrics && o.syncedLyrics.trim()) || (o.plainLyrics && o.plainLyrics.trim()));
async function get(url) {
  const r = await fetch(url, { headers: { 'Lrclib-Client': 'Vinyla Desktop 1.0' } });
  if (r.status === 404) return null;
  if (!r.ok) throw new Error('http ' + r.status);
  return r.json();
}
const enc = encodeURIComponent;

function score(o, title, artist, dur) {
  let sc = similarity(o.trackName, title) * 2 + similarity(o.artistName, artist);
  if (o.syncedLyrics && o.syncedLyrics.trim()) sc += 0.6;
  if (dur > 0) { const diff = Math.abs((o.duration || 0) * 1000 - dur) / 1000; sc += diff < 3 ? 1 : diff < 8 ? 0.5 : diff < 20 ? 0 : -1; }
  return sc;
}

async function find(rawTitle, rawArtist, album, dur) {
  const [title, artist] = clean(rawTitle, rawArtist);
  const titles = titleVariants(title);
  const artists = [...new Set([artist, (rawArtist || '').trim()].filter(Boolean))];
  for (const t of titles) for (const a of artists) {
    let q = `track_name=${enc(t)}&artist_name=${enc(a)}`;
    if (album) q += `&album_name=${enc(album)}`;
    if (dur > 0) q += `&duration=${Math.round(dur / 1000)}`;
    const o = await get(`${API}/get?${q}`).catch((e) => { if (e instanceof TypeError) throw e; return null; });
    if (hasLyrics(o)) return o;
  }
  const cand = new Map();
  const add = async (url) => { const arr = await get(url).catch(() => null); (arr || []).forEach((o) => { if (!cand.has(o.id)) cand.set(o.id, o); }); };
  const good = (o, t) => hasLyrics(o) && similarity(o.trackName, t) > 0.6 && (dur <= 0 || Math.abs((o.duration || 0) * 1000 - dur) < 6000);
  const done = () => [...cand.values()].some((o) => titles.some((t) => good(o, t)));
  for (const t of titles) {
    if (artist) await add(`${API}/search?track_name=${enc(t)}&artist_name=${enc(artist)}`);
    if (done()) break;
    await add(`${API}/search?q=${enc((artist + ' ' + t).trim())}`);
    if (done()) break;
    await add(`${API}/search?track_name=${enc(t)}`);
    if (done()) break;
  }
  const best = (o) => Math.max(...titles.map((t) => score(o, t, artist, dur)));
  const list = [...cand.values()].filter(hasLyrics).sort((a, b) => best(b) - best(a));
  return list[0] && best(list[0]) > 0.9 ? list[0] : null;
}

const TAG = /\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]/g;
export function parseLrc(lrc) {
  const out = [];
  for (const raw of (lrc || '').split(/\r?\n/)) {
    const tags = [...raw.matchAll(TAG)];
    if (!tags.length) continue;
    const last = tags[tags.length - 1];
    const text = raw.slice(last.index + last[0].length).trim();
    for (const m of tags) {
      const f = m[3] || '';
      const ms = f.length === 0 ? 0 : f.length === 1 ? +f * 100 : f.length === 2 ? +f * 10 : +f.slice(0, 3);
      out.push({ t: +m[1] * 60000 + +m[2] * 1000 + ms, text });
    }
  }
  return out.sort((a, b) => a.t - b.t);
}

/** {kind:'synced', lines} | {kind:'plain', lines} | {kind:'instrumental'} | {kind:'none'} */
export function parse(o) {
  if (!o) return { kind: 'none' };
  if (o.instrumental) return { kind: 'instrumental' };
  const off = o.vynlOffset || 0;
  const lines = parseLrc(o.syncedLyrics);
  if (lines.length) return { kind: 'synced', lines: lines.map((l) => ({ t: Math.max(0, l.t + off), text: l.text })), offset: off };
  const plain = (o.plainLyrics || '').split(/\r?\n/).map((s) => s.trim());
  return plain.some(Boolean) ? { kind: 'plain', lines: plain } : { kind: 'none' };
}

const CACHE = 'vinyla.lyrics.';
export const keyOf = (title, artist) => `${(artist || '').toLowerCase()}|${(title || '').toLowerCase()}`;
function cached(key) { try { const s = localStorage.getItem(CACHE + key); return s ? JSON.parse(s) : undefined; } catch { return undefined; } }
function store(key, o) {
  try { localStorage.setItem(CACHE + key, JSON.stringify(o)); }
  catch { // full: throw away the oldest half
    const keys = Object.keys(localStorage).filter((k) => k.startsWith(CACHE));
    keys.slice(0, Math.ceil(keys.length / 2)).forEach((k) => localStorage.removeItem(k));
    try { localStorage.setItem(CACHE + key, JSON.stringify(o)); } catch { /* ignore */ }
  }
}

/** Loads lyrics for a song: cache first, then LRCLIB. Returns parsed state; {kind:'offline'} without internet. */
export async function load(title, artist, album, dur) {
  const key = keyOf(title, artist);
  const c = cached(key);
  if (c !== undefined) return c ? parse(c) : { kind: 'none' };
  try {
    const o = await find(title, artist, album, dur);
    store(key, o ? slim(o) : null);
    return parse(o);
  } catch (e) {
    return { kind: 'offline' };
  }
}
const slim = (o) => ({ id: o.id, trackName: o.trackName, artistName: o.artistName, duration: o.duration, instrumental: o.instrumental, syncedLyrics: o.syncedLyrics, plainLyrics: o.plainLyrics, vynlOffset: o.vynlOffset || 0 });

/** Moves the lines of a song (+ = later) and remembers it. */
export function shift(title, artist, delta) {
  const key = keyOf(title, artist), c = cached(key);
  if (!c) return null;
  c.vynlOffset = (c.vynlOffset || 0) + delta;
  store(key, c);
  return parse(c);
}
export function choose(title, artist, o) { store(keyOf(title, artist), slim({ ...o, vynlOffset: 0 })); return parse(o); }
export function forget(title, artist) { localStorage.removeItem(CACHE + keyOf(title, artist)); }

/** Manual search: list of results (best fitting first). */
export async function search(query, title, artist, dur) {
  const found = new Map();
  const add = async (url) => { const arr = await get(url).catch(() => null); (arr || []).forEach((o) => { if (!found.has(o.id)) found.set(o.id, o); }); };
  await add(`${API}/search?q=${enc(query)}`);
  const [t] = clean(title, artist);
  return [...found.values()].filter(hasLyrics).map((o) => ({ ...o, fits: dur > 0 && Math.abs((o.duration || 0) * 1000 - dur) < 4000 }))
    .sort((a, b) => (b.fits - a.fits) || (!!b.syncedLyrics - !!a.syncedLyrics) || (similarity(b.trackName, t) - similarity(a.trackName, t)));
}
export function suggestQuery(title, artist) { const [t, a] = clean(title, artist); return `${a} ${t}`.trim(); }

const RTL = /[֐-ࣿיִ-﷿ﹰ-﻿]/;
export const isRtl = (s) => RTL.test(s || '');
