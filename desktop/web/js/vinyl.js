// The record, sleeve, frames and tonearm - drawn in code like in the Android app (VinylRenderer).
import { fromInt, css, palette, saturation, luminance, toHsv, fromHsv, darkTint, pastel, bloom, mix, WHITE, BLACK } from './color.js';

export const LABEL_RATIO = 0.36;
export const BIG_LABEL_RATIO = 0.56;

export function rng(seed) {
  let a = (seed | 0) ^ 0x9e3779b9;
  const f = () => {
    a |= 0; a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
  f.int = (a0, b0) => a0 + Math.floor(f() * (b0 - a0));
  return f;
}

export const STYLES = {
  AUTO: ['Auto Marmor', false, false, true], AUTO_SPLATTER: ['Auto Splatter', false, false, true], AUTO_SOLID: ['Auto Uni', false, false, true],
  AUTO_SPLIT: ['Auto Zweifarbig', false, false, true], AUTO_GALAXY: ['Auto Galaxie', false, false, true], AUTO_FLORAL: ['Auto Blumen', false, false, true],
  AUTO_SMOKE: ['Auto Rauchglas', false, false, true], CLASSIC: ['Klassisch', false, false], COLOR: ['Farbig', false, true],
  SPLATTER: ['Splatter', true, true], MARBLE: ['Marmor', true, true], SPLIT: ['Zweifarbig', true, true], GALAXY: ['Galaxie', true, false],
  PICTURE: ['Bild-Vinyl', false, false], FLORAL: ['Blumen', true, false], SMOKE: ['Rauchglas', true, true],
  CLEAR: ['Klarglas', false, true], FROSTED: ['Milchglas', false, true], METAL: ['Metallic', false, false], CD: ['Retro-CD', false, false],
};
export const LABELS = { TEXT: 'Songtitel', COVER: 'Cover', COLOR: 'Farbig', BIG_COVER: 'Cover XL' };

const I = (h) => fromInt(h | 0);
/** Same designs (and ids) as on Android, so looks from the phone/tablet fit. */
export function design(o) {
  return Object.assign({ id: 'd' + Math.random().toString(36).slice(2), name: 'Mein Vinyl', style: 'CLASSIC', base: 0xff151515 | 0, a1: 0xffff4f8b | 0,
    a2: 0xff3fd0ff | 0, opacity: 0.9, label: 'COVER', labelColor: 0xffffb547 | 0, labelText: 0xff1a1a1a | 0, seed: 7, builtIn: false,
    image: '', imageOnLabel: false, imageAlpha: 1, drawing: '', glitter: 0, holo: 0 }, o);
}
const P = (id, name, style, o = {}) => design(Object.assign({ id, name, style, builtIn: true }, o));
export const PRESETS = [
  P('preset_auto', 'Auto Marmor', 'AUTO', { label: 'TEXT', seed: 5 }),
  P('preset_auto_splatter', 'Auto Splatter', 'AUTO_SPLATTER', { label: 'TEXT', seed: 9 }),
  P('preset_auto_solid', 'Auto Uni', 'AUTO_SOLID', { label: 'TEXT' }),
  P('preset_auto_split', 'Auto Zweifarbig', 'AUTO_SPLIT', { label: 'TEXT' }),
  P('preset_auto_galaxy', 'Auto Galaxie', 'AUTO_GALAXY', { label: 'TEXT', seed: 21 }),
  P('preset_auto_floral', 'Auto Blumen', 'AUTO_FLORAL', { label: 'TEXT', seed: 8 }),
  P('preset_auto_lily', 'Auto Lilien', 'AUTO_FLORAL', { label: 'TEXT', seed: 7 }),
  P('preset_auto_smoke', 'Auto Rauchglas', 'AUTO_SMOKE', { label: 'BIG_COVER' }),
  P('preset_clear', 'Klar mit Splatter', 'SPLATTER', { base: 0xffe6e6e6, a1: 0xff111111, a2: 0xffffffff, opacity: 0.5, label: 'TEXT', labelColor: 0xff161616, labelText: 0xfff2f2f2, seed: 3 }),
  P('preset_classic', 'Klassisch Schwarz', 'CLASSIC'),
  P('preset_cherry', 'Kirschrot', 'COLOR', { base: 0xffc8102e, opacity: 0.82 }),
  P('preset_neon', 'Neon Splatter', 'SPLATTER', { base: 0xff111111, a1: 0xffff3d9a, a2: 0xff2ce6ff, opacity: 1, seed: 11 }),
  P('preset_ocean', 'Ozean Marmor', 'MARBLE', { base: 0xff0b3d63, a1: 0xff5fd3e8, a2: 0xfff2f2f2, opacity: 0.95, seed: 4 }),
  P('preset_sunset', 'Sonnenuntergang', 'SPLIT', { base: 0xffff7a2f, a1: 0xff7b2cbf, a2: 0xffffd166, opacity: 0.9 }),
  P('preset_galaxy', 'Galaxie', 'GALAXY', { base: 0xff090a1f, a1: 0xff8e5cff, a2: 0xff29b6f6, seed: 21 }),
  P('preset_picture', 'Bild-Vinyl', 'PICTURE', { label: 'COLOR', labelColor: 0xff111111, labelText: 0xffffffff }),
  P('preset_espresso', 'Espresso', 'COLOR', { base: 0xff5a3216, opacity: 0.88, label: 'TEXT', labelColor: 0xfff1e6d3, labelText: 0xff3b2414 }),
  P('preset_rose', 'Rosé', 'COLOR', { base: 0xffc2566f, opacity: 0.8, label: 'TEXT', labelColor: 0xfff4ede4, labelText: 0xff6b2236 }),
  P('preset_floral', 'Blumen Vintage', 'FLORAL', { base: 0xff121110, a1: 0xfff2e1be, a2: 0xff8e1f33, label: 'TEXT', labelColor: 0xfff1e3c8, labelText: 0xff3a2a1e, seed: 8 }),
  P('preset_lily', 'Lilien', 'FLORAL', { base: 0xff0e0e0f, a1: 0xffe0577f, a2: 0xffe7a08c, label: 'TEXT', labelColor: 0xffe7afc0, labelText: 0xff3a1a24, seed: 7 }),
  P('preset_floral_cream', 'Blumen Creme', 'FLORAL', { base: 0xffe9e1d3, a1: 0xffe58fab, a2: 0xffb8445f, label: 'TEXT', labelColor: 0xff3b2a2e, labelText: 0xfff4e9e2, seed: 10 }),
  P('preset_lily_night', 'Lilien Nachtblau', 'FLORAL', { base: 0xff0d1b2e, a1: 0xff9ccbff, a2: 0xfff4efe6, label: 'TEXT', labelColor: 0xffdce9f7, labelText: 0xff14263d, seed: 9 }),
  P('preset_gold', 'Goldene Schallplatte', 'COLOR', { base: 0xffd4a537, opacity: 1, label: 'COLOR', labelColor: 0xff7a0019, labelText: 0xfff5d67b }),
  // new materials (same as on Android)
  P('preset_clear_glass', 'Klarglas', 'CLEAR', { base: 0xffbfdceb, opacity: 0.28, label: 'TEXT', labelColor: 0xfff4f7fa, labelText: 0xff22303a }),
  P('preset_frosted', 'Milchglas', 'FROSTED', { base: 0xfff1f3f6, opacity: 0.62, label: 'COVER', seed: 12 }),
  P('preset_gold_metal', 'Echtes Gold', 'METAL', { base: 0xffd4a537, label: 'COLOR', labelColor: 0xff161412, labelText: 0xfff0cf78 }),
  P('preset_silver', 'Silber', 'METAL', { base: 0xffc9ced6, label: 'TEXT', labelColor: 0xff1b1d21, labelText: 0xffe6e9ee }),
  P('preset_cd', 'Retro-CD', 'CD', { base: 0xffd9dde3, label: 'COVER' }),
];
for (const d of PRESETS) for (const k of ['base', 'a1', 'a2', 'labelColor', 'labelText']) d[k] |= 0;
export const FEATURED = ['preset_auto_floral', 'preset_auto_lily', 'preset_floral', 'preset_lily', 'preset_floral_cream', 'preset_lily_night',
  'preset_clear_glass', 'preset_gold_metal', 'preset_cd', 'preset_frosted',
  'preset_auto_smoke', 'preset_auto', 'preset_rose', 'preset_espresso', 'preset_auto_galaxy', 'preset_auto_splatter', 'preset_ocean', 'preset_neon', 'preset_sunset'];

const ci = (c) => (c && typeof c === 'object' ? c : I(c));
const col = (c, a = 1) => { const x = ci(c); return css(x, (x.a ?? 1) * a); };

/** Turns the AUTO styles into real colours from the cover (VinylRenderer.resolve). */
export function resolve(d, art) {
  if (!STYLES[d.style]?.[3]) return d;
  const pal = palette(art, 4);
  const toI = (c) => (((255 << 24) | (Math.round(c.r) << 16) | (Math.round(c.g) << 8) | Math.round(c.b)) | 0);
  if (!pal.length) return { ...d, style: 'CLASSIC', base: 0xff151515 | 0, labelColor: 0xff1c1c1c | 0, labelText: 0xfff2f2f2 | 0 };
  const colorful = pal.filter((c) => saturation(c) > 0.28 && luminance(c) > 0.12);
  const label = (c) => ({ ...d, labelColor: toI(darkTint(c, 0.16)), labelText: 0xfff2f2f2 | 0 });
  if (!colorful.length) {
    const dark = luminance(pal[0]) < 0.35;
    const base = dark ? 0xff2a2a2a | 0 : 0xffdcdcdc | 0;
    const l = { ...d, labelColor: 0xff161616 | 0, labelText: 0xfff2f2f2 | 0 };
    switch (d.style) {
      case 'AUTO_SOLID': return { ...l, style: 'COLOR', base, opacity: 0.55 };
      case 'AUTO_SPLIT': return { ...l, style: 'SPLIT', base: 0xff151515 | 0, a1: 0xffe8e8e8 | 0, a2: 0xff888888 | 0, opacity: 0.9 };
      case 'AUTO_GALAXY': return { ...l, style: 'GALAXY', base: 0xff0c0c0e | 0, a1: 0xff9a9a9a | 0, a2: 0xff5a5a5a | 0 };
      case 'AUTO_FLORAL': return { ...d, style: 'FLORAL', base: 0xff121212 | 0, a1: 0xfff2eee6 | 0, a2: 0xff9a9a9a | 0, labelColor: 0xffedebe6 | 0, labelText: 0xff222222 | 0 };
      case 'AUTO_SMOKE': return { ...l, style: 'SMOKE', base: 0xff101010 | 0, opacity: 0.7, a1: 0xffbdbdbd | 0, a2: 0xff5e5e5e | 0 };
      case 'AUTO': return { ...l, style: 'MARBLE', base, a1: 0xffffffff | 0, a2: 0xff555555 | 0, opacity: 0.6 };
      default: return { ...l, style: 'SPLATTER', base, a1: 0xff151515 | 0, a2: 0xffffffff | 0, opacity: 0.5 };
    }
  }
  const main = colorful[0];
  const [h, s, v] = toHsv(main);
  const light = fromHsv(h, s * 0.45, Math.min(1, v + 0.35));
  const second = colorful[1] || pal.find((c) => c !== main) || light;
  const third = colorful[2] || WHITE;
  switch (d.style) {
    case 'AUTO_SPLATTER': return { ...label(main), style: 'SPLATTER', base: toI(main), a1: toI(second), a2: toI(third), opacity: 0.9 };
    case 'AUTO_SOLID': return { ...label(main), style: 'COLOR', base: toI(main), opacity: 0.82 };
    case 'AUTO_SPLIT': return { ...label(main), style: 'SPLIT', base: toI(main), a1: toI(second), a2: toI(light), opacity: 0.9 };
    case 'AUTO_GALAXY': return { ...label(main), style: 'GALAXY', base: toI(darkTint(main, 0.12)), a1: toI(main), a2: toI(second) };
    case 'AUTO_FLORAL': return { ...d, style: 'FLORAL', base: 0xff121110 | 0, a1: toI(bloom(main, 0.82)), a2: toI(bloom(second !== main ? second : light, 0.62)),
      labelColor: toI(pastel(main)), labelText: toI(darkTint(main, 0.22)) };
    case 'AUTO_SMOKE': return { ...d, style: 'SMOKE', base: toI(darkTint(main, 0.14)), opacity: 0.62, a1: toI(bloom(main, 0.78)), a2: toI(bloom(second, 0.6)),
      labelColor: 0xff8e8e93 | 0, labelText: 0xfff2f2f2 | 0 };
    default: return { ...label(main), style: 'MARBLE', base: toI(main), a1: toI(light), a2: toI(second), opacity: 0.88 };
  }
}

export function canvas(w, h) {
  const c = document.createElement('canvas');
  c.width = Math.max(1, Math.round(w)); c.height = Math.max(1, Math.round(h));
  return c;
}
export function drawCenterCrop(ctx, img, x, y, w, h) {
  const sw = img.naturalWidth || img.width, sh = img.naturalHeight || img.height;
  const sc = Math.max(w / sw, h / sh);
  const cw = w / sc, ch = h / sc;
  ctx.drawImage(img, (sw - cw) / 2, (sh - ch) / 2, cw, ch, x, y, w, h);
}
const circle = (ctx, x, y, r) => { ctx.beginPath(); ctx.arc(x, y, Math.max(0, r), 0, Math.PI * 2); };

/** The (unrotated) record. assets: name -> HTMLImageElement for own pictures/drawings. */
export function renderDisc(size, designIn, art, title, artist, assets = {}) {
  const d = resolve(designIn, art);
  const c = canvas(size, size), x = c.getContext('2d');
  const r = size / 2, cx = r, cy = r;
  const labelR = r * (d.label === 'BIG_COVER' ? BIG_LABEL_RATIO : LABEL_RATIO);
  const rnd = rng(d.seed);
  x.save(); circle(x, cx, cy, r); x.clip();
  const alpha = STYLES[d.style]?.[2] ? Math.min(1, Math.max(0.35, d.opacity)) : 1;
  const fillBase = (cc) => { x.fillStyle = col(cc, alpha); circle(x, cx, cy, r); x.fill(); };
  const radial = (stops) => { const g = x.createRadialGradient(cx, cy, 0, cx, cy, r); stops.forEach(([p, cc]) => g.addColorStop(p, cc)); x.fillStyle = g; circle(x, cx, cy, r); x.fill(); };
  switch (d.style) {
    case 'COLOR': fillBase(d.base); radial([[0, 'rgba(0,0,0,0)'], [0.7, 'rgba(0,0,0,0)'], [1, 'rgba(0,0,0,0.2)']]); break;
    case 'SPLATTER': {
      fillBase(d.base);
      for (let i = 0; i < 64; i++) {
        const cc = i % 2 === 0 ? d.a1 : d.a2;
        const ang = i * 2.39996 + rnd() * 0.6, dist = Math.sqrt(0.18 + rnd() * 0.82) * r;
        const px = cx + Math.cos(ang) * dist, py = cy + Math.sin(ang) * dist;
        const br = r * (0.012 + rnd() * rnd() * 0.07);
        x.fillStyle = col(cc, 0.7 + rnd() * 0.3);
        circle(x, px, py, br); x.fill();
        const n = rnd.int(2, 7);
        for (let k = 0; k < n; k++) {
          const a2 = rnd() * Math.PI * 2, d2 = br * (1.2 + rnd() * 2.2);
          circle(x, px + Math.cos(a2) * d2, py + Math.sin(a2) * d2, br * (0.08 + rnd() * 0.25)); x.fill();
        }
      }
      break;
    }
    case 'MARBLE': {
      fillBase(d.base);
      x.lineCap = 'round'; x.filter = `blur(${r * 0.035}px)`;
      for (let i = 0; i < 26; i++) {
        const base = r * (0.2 + rnd() * 0.85), waves = rnd.int(2, 6), amp = r * (0.03 + rnd() * 0.12), ph = rnd() * 6.28;
        const start = rnd() * 360, sweep = 120 + rnd() * 240;
        x.beginPath();
        for (let deg = start, first = true; deg <= start + sweep; deg += 3) {
          const t = deg * Math.PI / 180, rr = base + Math.sin(t * waves + ph) * amp;
          const px = cx + Math.cos(t) * rr, py = cy + Math.sin(t) * rr;
          if (first) { x.moveTo(px, py); first = false; } else x.lineTo(px, py);
        }
        x.lineWidth = r * (0.03 + rnd() * 0.11);
        x.strokeStyle = col(i % 3 === 0 ? d.a2 : d.a1, 0.22 + rnd() * 0.4);
        x.stroke();
      }
      x.filter = 'none';
      break;
    }
    case 'SPLIT': {
      const a0 = 100 * Math.PI / 180;
      x.fillStyle = col(d.base, alpha); x.beginPath(); x.moveTo(cx, cy); x.arc(cx, cy, r, a0, a0 + Math.PI); x.fill();
      x.fillStyle = col(d.a1, alpha); x.beginPath(); x.moveTo(cx, cy); x.arc(cx, cy, r, a0 + Math.PI, a0 + 2 * Math.PI); x.fill();
      x.strokeStyle = col(d.a2, 0.9); x.lineWidth = r * 0.03;
      x.beginPath(); x.moveTo(cx + Math.cos(a0) * r, cy + Math.sin(a0) * r); x.lineTo(cx - Math.cos(a0) * r, cy - Math.sin(a0) * r); x.stroke();
      break;
    }
    case 'GALAXY': {
      fillBase(d.base);
      const g = x.createConicGradient(0, cx, cy);
      [[0, col(d.a1, 0.7)], [0.25, 'rgba(0,0,0,0)'], [0.5, col(d.a2, 0.7)], [0.75, 'rgba(0,0,0,0)'], [1, col(d.a1, 0.7)]].forEach(([p, cc]) => g.addColorStop(p, cc));
      x.fillStyle = g; circle(x, cx, cy, r); x.fill();
      radial([[0.3, col(d.base, 0.9)], [0.65, 'rgba(0,0,0,0)'], [1, col(d.base, 0.6)]]);
      for (let i = 0; i < 140; i++) {
        const ang = rnd() * Math.PI * 2, dist = Math.sqrt(rnd()) * r;
        x.fillStyle = `rgba(255,255,255,${(80 + rnd() * 175) / 255})`;
        circle(x, cx + Math.cos(ang) * dist, cy + Math.sin(ang) * dist, r * (0.002 + rnd() * 0.006)); x.fill();
      }
      break;
    }
    case 'FLORAL': fillBase(d.base); radial([[0, 'rgba(0,0,0,0)'], [0.75, 'rgba(0,0,0,0)'], [1, 'rgba(0,0,0,0.19)']]); break;
    case 'SMOKE': {
      if (art) { x.filter = `blur(${size / 14}px)`; drawCenterCrop(x, art, -size * 0.1, -size * 0.1, size * 1.2, size * 1.2); x.filter = 'none'; }
      x.fillStyle = col(d.base, Math.min(0.95, Math.max(0.35, d.opacity))); circle(x, cx, cy, r); x.fill();
      x.lineCap = 'round';
      for (let it = 0; it < 26; it++) {
        const base = r * (0.3 + rnd() * 0.66), a0 = rnd() * 6.283, len = 18 + rnd.int(0, 22), wob = 2 + rnd() * 3, ph = rnd() * 6;
        x.beginPath();
        for (let k = 0; k <= len; k++) {
          const a = a0 + k * 0.11, rr2 = base + Math.sin(a * wob + ph) * r * (0.05 + 0.05 * (it % 3));
          const px = cx + Math.cos(a) * rr2, py = cy + Math.sin(a) * rr2;
          if (k === 0) x.moveTo(px, py); else x.lineTo(px, py);
        }
        switch (it % 4) {
          case 0: x.lineWidth = r * (0.1 + rnd() * 0.1); x.strokeStyle = col(d.a1, 0.45); x.filter = `blur(${r * 0.07}px)`; break;
          case 1: x.lineWidth = r * (0.08 + rnd() * 0.08); x.strokeStyle = col(d.a2, 0.4); x.filter = `blur(${r * 0.06}px)`; break;
          case 2: x.lineWidth = r * (0.05 + rnd() * 0.06); x.strokeStyle = 'rgba(0,0,0,0.27)'; x.filter = `blur(${r * 0.05}px)`; break;
          default: x.lineWidth = r * (0.008 + rnd() * 0.014); x.strokeStyle = 'rgba(255,255,255,0.33)'; x.filter = `blur(${r * 0.012}px)`;
        }
        x.stroke();
      }
      x.filter = 'none';
      break;
    }
    case 'CLEAR': {
      x.fillStyle = col(d.base, Math.min(0.6, Math.max(0.1, d.opacity))); circle(x, cx, cy, r); x.fill();
      radial([[0, 'rgba(255,255,255,0)'], [0.72, 'rgba(255,255,255,0)'], [0.94, 'rgba(255,255,255,0.19)'], [1, 'rgba(255,255,255,0.4)']]);
      const g = x.createLinearGradient(cx - r, cy - r, cx + r, cy + r);
      [[0, 'rgba(255,255,255,0.25)'], [0.35, 'rgba(255,255,255,0)'], [0.7, 'rgba(255,255,255,0)'], [1, 'rgba(255,255,255,0.13)']].forEach(([p0, cc]) => g.addColorStop(p0, cc));
      x.fillStyle = g; circle(x, cx, cy, r); x.fill();
      break;
    }
    case 'FROSTED': {
      if (art) { x.globalAlpha = 0.35; x.filter = `blur(${size / 10}px)`; drawCenterCrop(x, art, -size * 0.1, -size * 0.1, size * 1.2, size * 1.2); x.filter = 'none'; x.globalAlpha = 1; }
      x.fillStyle = col(d.base, Math.min(0.85, Math.max(0.3, d.opacity))); circle(x, cx, cy, r); x.fill();
      radial([[0, 'rgba(255,255,255,0)'], [0.8, 'rgba(255,255,255,0.06)'], [1, 'rgba(255,255,255,0.33)']]);
      const n = Math.min(9000, Math.floor(size * size / 260)), dot = Math.max(0.6, r / 420);
      for (let i = 0; i < n; i++) {
        const ang = rnd() * Math.PI * 2, rad = r * Math.sqrt(rnd());
        x.fillStyle = rnd() < 0.5 ? 'rgba(255,255,255,0.15)' : 'rgba(0,0,0,0.08)';
        x.fillRect(cx + Math.cos(ang) * rad, cy + Math.sin(ang) * rad, dot * 2, dot * 2);
      }
      break;
    }
    case 'METAL': {
      const b = ci(d.base), mixc = (t, w) => css({ r: b.r + (t - b.r) * w, g: b.g + (t - b.g) * w, b: b.b + (t - b.b) * w }, 1);
      const light = mixc(255, 0.55), dark = mixc(0, 0.45), mid = css(b, 1);
      const g = x.createConicGradient(0, cx, cy);
      [light, mid, dark, mid, light, mid, dark, mid, light].forEach((cc, i) => g.addColorStop(i / 8, cc));
      x.fillStyle = g; circle(x, cx, cy, r); x.fill();
      x.lineWidth = Math.max(0.6, r / 500);
      for (let rr = r * 0.2; rr < r; rr += r / 160) { x.strokeStyle = rnd() < 0.5 ? 'rgba(255,255,255,0.07)' : 'rgba(0,0,0,0.06)'; circle(x, cx, cy, rr); x.stroke(); }
      break;
    }
    case 'CD': {
      const g = x.createConicGradient(0, cx, cy);
      ['#e9ecf0', '#b9bec6', '#f4f6f8', '#aeb4bd', '#e9ecf0'].forEach((cc, i) => g.addColorStop(i / 4, cc));
      x.fillStyle = g; circle(x, cx, cy, r); x.fill();
      const rb = x.createConicGradient(0, cx, cy);
      ['rgba(255,255,255,0)', 'rgba(255,79,200,.8)', 'rgba(63,181,255,.8)', 'rgba(92,255,158,.8)', 'rgba(255,232,79,.8)', 'rgba(255,255,255,0)',
        'rgba(255,79,200,.8)', 'rgba(63,181,255,.8)', 'rgba(92,255,158,.8)', 'rgba(255,232,79,.8)', 'rgba(255,255,255,0)'].forEach((cc, i) => rb.addColorStop(i / 10, cc));
      x.globalCompositeOperation = 'screen'; x.fillStyle = rb; circle(x, cx, cy, r); x.fill(); x.globalCompositeOperation = 'source-over';
      x.fillStyle = 'rgba(217,226,234,0.4)'; circle(x, cx, cy, labelR * 1.22); x.fill();
      x.lineWidth = r * 0.006; x.strokeStyle = 'rgba(255,255,255,0.33)';
      circle(x, cx, cy, labelR * 1.22); x.stroke(); circle(x, cx, cy, r * 0.985); x.stroke();
      break;
    }
    case 'PICTURE':
      if (art) drawCenterCrop(x, art, 0, 0, size, size);
      else { const g = x.createLinearGradient(0, 0, size, size); g.addColorStop(0, col(d.a1)); g.addColorStop(1, col(d.a2)); x.fillStyle = g; circle(x, cx, cy, r); x.fill(); }
      x.fillStyle = 'rgba(0,0,0,0.13)'; circle(x, cx, cy, r); x.fill();
      break;
    default: fillBase(d.base);
  }
  const own = d.image && assets[d.image];
  if (own && !d.imageOnLabel) { x.globalAlpha = Math.min(1, Math.max(0.1, d.imageAlpha)); drawCenterCrop(x, own, 0, 0, size, size); x.globalAlpha = 1; }
  // grooves
  const lightGrooves = d.style === 'PICTURE' || (own && !d.imageOnLabel) || luminance(ci(d.base)) < 0.35;
  const grooveStart = labelR * 1.1, grooveEnd = r * 0.955, step = r / 75;
  const gr = rng(d.seed + 99);
  x.lineWidth = Math.max(1, r / 320);
  for (let rr = d.style === 'CD' ? grooveEnd : grooveStart; rr < grooveEnd; rr += step) { // a CD has no grooves
    const a = (10 + gr.int(0, 22)) / 255;
    x.strokeStyle = lightGrooves ? `rgba(255,255,255,${a})` : `rgba(0,0,0,${a + 6 / 255})`;
    circle(x, cx, cy, rr); x.stroke();
  }
  x.lineWidth = r / 90; x.strokeStyle = lightGrooves ? 'rgba(255,255,255,0.08)' : 'rgba(0,0,0,0.13)';
  const gaps = d.style === 'CD' ? 0 : 3 + gr.int(0, 3);
  for (let i = 0; i < gaps; i++) { circle(x, cx, cy, grooveStart + (grooveEnd - grooveStart) * (i + 1) / (gaps + 1)); x.stroke(); }
  x.lineWidth = r * 0.012; x.strokeStyle = lightGrooves ? 'rgba(255,255,255,0.13)' : 'rgba(0,0,0,0.13)';
  circle(x, cx, cy, labelR * 1.04); x.stroke();
  if (d.holo > 0.01) {
    const g = x.createConicGradient(0, cx, cy);
    ['#FF4FD8', '#4FC3FF', '#7CFFB2', '#FFF36B', '#FF8A4F', '#FF4FD8'].forEach((cc, i) => g.addColorStop(i / 5, cc));
    x.globalCompositeOperation = 'screen'; x.globalAlpha = Math.min(1, d.holo) * 110 / 255;
    x.fillStyle = g; circle(x, cx, cy, r); x.fill();
    x.globalCompositeOperation = 'source-over'; x.globalAlpha = 1;
  }
  if (d.glitter > 0.01) {
    const g2 = rng(d.seed + 7);
    const n = Math.floor(Math.min(1, d.glitter) * 900);
    for (let i = 0; i < n; i++) {
      const ang = g2() * 6.2832, rad = labelR * 1.08 + (r * 0.97 - labelR * 1.08) * Math.sqrt(g2());
      const px = cx + Math.cos(ang) * rad, py = cy + Math.sin(ang) * rad, k = g2();
      const a = (90 + g2.int(0, 165)) / 255;
      const cc = k < 0.55 ? '255,255,255' : k < 0.8 ? '255,224,138' : '191,232,255';
      x.fillStyle = x.strokeStyle = `rgba(${cc},${a})`;
      const sz = r * (0.002 + g2() * 0.006);
      circle(x, px, py, sz); x.fill();
      if (g2() < 0.08) { x.lineWidth = sz * 0.5; x.beginPath(); x.moveTo(px - sz * 3, py); x.lineTo(px + sz * 3, py); x.moveTo(px, py - sz * 3); x.lineTo(px, py + sz * 3); x.stroke(); }
    }
  }
  const drawing = d.drawing && assets[d.drawing];
  if (drawing) x.drawImage(drawing, 0, 0, size, size);
  x.lineWidth = r * 0.02; x.strokeStyle = 'rgba(0,0,0,0.33)'; circle(x, cx, cy, r - x.lineWidth / 2); x.stroke();
  x.restore();
  // label
  const clipLabel = () => { x.save(); circle(x, cx, cy, labelR); x.clip(); };
  if (own && d.imageOnLabel) { clipLabel(); drawCenterCrop(x, own, cx - labelR, cy - labelR, labelR * 2, labelR * 2); x.restore(); }
  else if ((d.label === 'COVER' || d.label === 'BIG_COVER') && art) { clipLabel(); drawCenterCrop(x, art, cx - labelR, cy - labelR, labelR * 2, labelR * 2); x.restore(); }
  else if (d.label === 'TEXT') {
    x.fillStyle = col(d.labelColor); circle(x, cx, cy, labelR); x.fill();
    x.lineWidth = Math.max(1, r / 260); x.strokeStyle = col(d.labelText, 0.25);
    circle(x, cx, cy, labelR * 0.93); x.stroke(); circle(x, cx, cy, labelR * 0.2); x.stroke();
    x.fillStyle = col(d.labelText); x.textAlign = 'center'; x.textBaseline = 'alphabetic';
    let fs = labelR * 0.15;
    x.font = `bold ${fs}px Georgia, 'Times New Roman', serif`;
    const lines = wrap(x, title && title.trim() ? title : 'Vinyla', labelR * 1.45, 2);
    let y = cy - labelR * 0.32 - (lines.length - 1) * fs * 0.6;
    for (const l of lines) { x.fillText(l, cx, y); y += fs * 1.15; }
    if (artist && artist.trim()) {
      x.font = `${labelR * 0.12}px Georgia, serif`; x.fillStyle = col(d.labelText, 0.8);
      x.fillText(ellipsize(x, artist, labelR * 1.45), cx, cy + labelR * 0.45);
    }
    x.font = `${labelR * 0.08}px 'Segoe UI', sans-serif`; x.fillStyle = col(d.labelText, 0.55);
    x.letterSpacing = `${labelR * 0.024}px`;
    x.fillText('SIDE A · 33⅓', cx, cy + labelR * 0.7);
    x.letterSpacing = '0px';
  } else {
    x.fillStyle = col(d.labelColor); circle(x, cx, cy, labelR); x.fill();
    x.lineWidth = Math.max(1, r / 200); x.strokeStyle = col(d.labelText, 0.35); circle(x, cx, cy, labelR * 0.92); x.stroke();
    x.fillStyle = col(d.labelText); x.textAlign = 'center';
    x.font = `bold ${labelR * 0.28}px 'Segoe UI', sans-serif`; x.letterSpacing = `${labelR * 0.04}px`;
    x.fillText('VYNL', cx, cy - labelR * 0.3); x.letterSpacing = '0px';
    if (title) { x.font = `${labelR * 0.14}px 'Segoe UI', sans-serif`; x.fillText(ellipsize(x, title, labelR * 1.4), cx, cy + labelR * 0.5); }
  }
  x.lineWidth = Math.max(1, r / 150); x.strokeStyle = 'rgba(0,0,0,0.27)'; circle(x, cx, cy, labelR); x.stroke();
  if (d.style === 'FLORAL') { x.save(); circle(x, cx, cy, r * 0.985); x.clip(); drawFlowers(x, cx, cy, r, d); x.restore(); }
  x.globalCompositeOperation = 'destination-out'; circle(x, cx, cy, r * 0.025); x.fill(); x.globalCompositeOperation = 'source-over';
  return c;
}

function wrap(x, text, max, maxLines) {
  const words = text.split(' '); const lines = []; let cur = '';
  for (const w of words) {
    const t = cur ? cur + ' ' + w : w;
    if (x.measureText(t).width <= max || !cur) cur = t; else { lines.push(cur); cur = w; }
  }
  if (cur) lines.push(cur);
  if (lines.length > maxLines) { const keep = lines.slice(0, maxLines); keep[maxLines - 1] = ellipsize(x, lines.slice(maxLines - 1).join(' '), max); return keep; }
  return lines.map((l) => ellipsize(x, l, max));
}
export function ellipsize(x, text, max) {
  if (x.measureText(text).width <= max) return text;
  let t = text;
  while (t && x.measureText(t + '…').width > max) t = t.slice(0, -1);
  return t + '…';
}

// ---- flowers (style FLORAL) ----
const lighten = (c, t) => mix(ci(c), WHITE, t);
const shade = (c, t) => mix(ci(c), BLACK, t);
function petal(x, px, py, len, w, rot, inner, outer, pointed, shadow) {
  x.save(); x.translate(px, py); x.rotate(rot * Math.PI / 180);
  x.beginPath(); x.moveTo(0, 0);
  if (pointed) { x.bezierCurveTo(len * 0.25, -w, len * 0.75, -w * 0.8, len, 0); x.bezierCurveTo(len * 0.75, w * 0.8, len * 0.25, w, 0, 0); }
  else { x.bezierCurveTo(len * 0.2, -w * 1.1, len * 1.05, -w * 1.2, len, 0); x.bezierCurveTo(len * 1.05, w * 1.2, len * 0.2, w * 1.1, 0, 0); }
  const g = x.createLinearGradient(0, 0, len, 0); g.addColorStop(0, css(inner)); g.addColorStop(1, css(outer));
  x.shadowColor = 'rgba(0,0,0,0.4)'; x.shadowBlur = shadow * 0.018; x.shadowOffsetX = shadow * 0.004; x.shadowOffsetY = shadow * 0.008;
  x.fillStyle = g; x.fill();
  x.shadowColor = 'transparent';
  x.lineWidth = Math.max(0.6, w * 0.06); x.strokeStyle = css(shade(inner, 0.25), 0.45);
  x.beginPath(); x.moveTo(len * 0.08, 0); x.lineTo(len * 0.85, 0); x.stroke();
  x.restore();
}
function flower(x, px, py, size, color, petals, lily, rot, r) {
  const c0 = ci(color);
  const inner = lily ? mix(c0, I(0xfffff2c0), 0.45) : shade(c0, 0.28);
  const outer = lily ? shade(c0, 0.1) : lighten(c0, 0.18);
  for (let k = 0; k < petals; k++) petal(x, px, py, size, size * (lily ? 0.3 : 0.55), rot + k * 360 / petals, inner, outer, lily, r);
  if (lily) {
    x.lineWidth = size * 0.03;
    for (let k = 0; k < 6; k++) {
      const a = (rot + 20 + k * 55) * Math.PI / 180, ex = px + Math.cos(a) * size * 0.55, ey = py + Math.sin(a) * size * 0.55;
      x.strokeStyle = '#9CB06A'; x.beginPath(); x.moveTo(px, py); x.lineTo(ex, ey); x.stroke();
      x.fillStyle = '#8A3B1E'; x.beginPath(); x.ellipse(ex, ey, size * 0.05, size * 0.025, 0, 0, Math.PI * 2); x.fill();
    }
    x.fillStyle = css(shade(c0, 0.45), 0.6);
    const rr = rng(Math.floor(px * 13 + py));
    for (let i = 0; i < 14; i++) { const a = rr() * 6.283, dd = size * (0.15 + rr() * 0.45); circle(x, px + Math.cos(a) * dd, py + Math.sin(a) * dd, size * 0.018); x.fill(); }
  } else {
    x.fillStyle = '#C99A2E'; circle(x, px, py, size * 0.2); x.fill();
    x.fillStyle = '#7A4E12';
    const rr = rng(Math.floor(px * 7 + py));
    for (let i = 0; i < 9; i++) { const a = rr() * 6.283, dd = size * rr() * 0.17; circle(x, px + Math.cos(a) * dd, py + Math.sin(a) * dd, size * 0.03); x.fill(); }
  }
}
function drawFlowers(x, cx, cy, r, d) {
  const rnd = rng(d.seed * 31 + 7);
  const lily = d.seed % 2 === 1;
  const leaf = mix(I(0xff5f6b4c), ci(d.a1), 0.12), stem = mix(I(0xff6b5a3c), ci(d.a1), 0.2);
  const start = rnd() * 360;
  const rad = (deg) => deg * Math.PI / 180;
  for (let cl = 0; cl < 2; cl++) {
    const center = start + cl * 180 + rnd() * 30, span = lily ? 80 : 130;
    x.lineCap = 'round'; x.strokeStyle = css(stem, 0.9); x.lineWidth = r * 0.006;
    for (let i = 0; i < (lily ? 3 : 7); i++) {
      const a0 = rad(center - span / 2 + rnd() * span), a1 = a0 + (rnd() - 0.5) * 0.8;
      const r0 = r * (0.55 + rnd() * 0.35), r1 = r * (0.5 + rnd() * 0.45);
      x.beginPath(); x.moveTo(cx + Math.cos(a0) * r0, cy + Math.sin(a0) * r0);
      x.quadraticCurveTo(cx + Math.cos((a0 + a1) / 2) * (r0 + r1) * 0.62, cy + Math.sin((a0 + a1) / 2) * (r0 + r1) * 0.62, cx + Math.cos(a1) * r1, cy + Math.sin(a1) * r1);
      x.stroke();
    }
    for (let i = 0; i < (lily ? 7 : 16); i++) {
      const a = rad(center - span / 2 + rnd() * span), dist = r * (0.5 + rnd() * 0.42), len = r * (lily ? 0.12 : 0.08) * (1 + rnd() * 0.8);
      petal(x, cx + Math.cos(a) * dist, cy + Math.sin(a) * dist, len, len * 0.38, rnd() * 360, shade(leaf, 0.25), lighten(leaf, 0.15), true, r);
    }
    for (let i = 0; i < (lily ? 3 : 14); i++) {
      const a = rad(center - span / 2 + rnd() * span), dist = r * (0.48 + rnd() * 0.46);
      const cc = rnd() < 0.6 ? d.a1 : d.a2;
      flower(x, cx + Math.cos(a) * dist, cy + Math.sin(a) * dist, r * (0.03 + rnd() * 0.03), cc, 5, false, rnd() * 72, r);
    }
    const big = lily ? 2 : 6;
    for (let i = 0; i < big; i++) {
      const a = rad(center - span / 2 + span * (i + 0.5) / big + (rnd() - 0.5) * 14);
      const dist = r * (lily ? 0.6 : 0.52) + rnd() * r * 0.3;
      const cc = i % 2 === 0 ? d.a1 : d.a2;
      const sz = r * (lily ? 0.2 + rnd() * 0.07 : 0.09 + rnd() * 0.07);
      flower(x, cx + Math.cos(a) * dist, cy + Math.sin(a) * dist, sz, cc, lily ? 6 : 5, lily, rnd() * 72, r);
    }
  }
}

/** Light reflection over the turning record (does not turn). */
export function renderSheen(size, strength = 0.55) {
  const c = canvas(size, size), x = c.getContext('2d');
  if (strength <= 0.01) return c;
  const r = size / 2;
  const w = (a) => `rgba(255,255,255,${Math.min(1, a * strength)})`;
  x.save();
  x.beginPath(); x.arc(r, r, r, 0, Math.PI * 2); x.arc(r, r, r * LABEL_RATIO, 0, Math.PI * 2, true); x.clip();
  const g = x.createConicGradient(-40 * Math.PI / 180, r, r);
  [[0, 0], [0.035, 0.25], [0.08, 0.95], [0.125, 0.25], [0.18, 0], [0.44, 0], [0.495, 0.18], [0.55, 0.7], [0.605, 0.18], [0.67, 0], [1, 0]].forEach(([p, a]) => g.addColorStop(p, w(a)));
  x.fillStyle = g; x.fillRect(0, 0, size, size);
  x.restore();
  x.globalCompositeOperation = 'destination-in';
  const m = x.createRadialGradient(r, r, 0, r, r, r);
  m.addColorStop(LABEL_RATIO, 'rgba(0,0,0,0.13)'); m.addColorStop(0.55, 'rgba(0,0,0,0.53)'); m.addColorStop(0.85, 'rgba(0,0,0,1)'); m.addColorStop(1, 'rgba(0,0,0,0.87)');
  x.fillStyle = m; x.fillRect(0, 0, size, size);
  x.globalCompositeOperation = 'source-over';
  x.lineWidth = r * 0.006; x.strokeStyle = w(0.35); circle(x, r, r, r * 0.992); x.stroke();
  return c;
}

/** Dust, hairs and scratches - turns with the record. */
export function renderDust(size, amount) {
  const c = canvas(size, size), x = c.getContext('2d');
  if (amount <= 0.01) return c;
  const r = size / 2, rnd = rng(1234);
  x.beginPath(); x.arc(r, r, r * 0.985, 0, Math.PI * 2); x.arc(r, r, r * LABEL_RATIO, 0, Math.PI * 2, true); x.clip();
  const white = (a) => `rgba(235,230,220,${Math.min(1, a)})`;
  for (let i = 0; i < 140 + 900 * amount; i++) {
    const ang = rnd() * 6.2832, dd = r * (LABEL_RATIO + rnd() * (1 - LABEL_RATIO));
    x.fillStyle = white((0.15 + rnd() * 0.55) * amount); circle(x, r + Math.cos(ang) * dd, r + Math.sin(ang) * dd, size / 1400 * (0.6 + rnd() * 1.8)); x.fill();
  }
  x.lineCap = 'round';
  for (let i = 0; i < 2 + 8 * amount; i++) {
    const ang = rnd() * 6.2832, dd = r * (0.45 + rnd() * 0.5);
    let px = r + Math.cos(ang) * dd, py = r + Math.sin(ang) * dd, dir = rnd() * 6.2832;
    x.beginPath(); x.moveTo(px, py);
    for (let k = 0; k < 12; k++) { dir += (rnd() - 0.5) * 0.9; px += Math.cos(dir) * size / 220; py += Math.sin(dir) * size / 220; x.lineTo(px, py); }
    x.lineWidth = size / 1500; x.strokeStyle = white(0.5 * amount); x.stroke();
  }
  for (let i = 0; i < 3 + 10 * amount; i++) {
    const dd = r * (0.42 + rnd() * 0.55), st = rnd() * Math.PI * 2, sw = (10 + rnd() * 70) * Math.PI / 180;
    x.lineWidth = size / 1800 * (1 + rnd()); x.strokeStyle = white((0.25 + rnd() * 0.35) * amount);
    x.beginPath(); x.arc(r, r, dd, st, st + sw); x.stroke();
  }
  return c;
}

/** Where sleeve and record go (VinylRenderer.sceneLayout). */
export function sceneLayout(w, h, discScale = 1, coverScale = 1, discOut = 0.72) {
  const rK = 0.48 * discScale;
  const dd = discOut * (0.5 * coverScale + rK) / 0.98;
  const total = 0.5 * coverScale + dd + rK * 1.3;
  const total0 = 0.5 + discOut + 0.48 * 1.3;
  if (h > w * 1.15) {
    const s0 = Math.min(w / (1.15 * 1.008), h / (total0 + 0.09));
    const s = Math.min(s0, w / (1.15 * Math.max(coverScale, rK * 2.1)), h / (total + 0.09));
    const cxs = w / 2, cs = s * coverScale, top = (h - s * total) / 2, cys = top + cs / 2;
    return { sleeve: { x: cxs - cs / 2, y: cys - cs / 2, w: cs, h: cs }, cx: cxs, cy: cys + s * dd, r: s * rK, vertical: true };
  }
  const s0 = Math.min(w / (total0 + 0.09), h * 0.84 / 0.96);
  const s = Math.min(s0, w / (total + 0.09), h * 0.84 / Math.max(coverScale, rK * 2));
  const cs = s * coverScale, left = (w - s * total) / 2, cxs = left + cs / 2, cy = h / 2;
  return { sleeve: { x: cxs - cs / 2, y: cy - cs / 2, w: cs, h: cs }, cx: cxs + s * dd, cy, r: s * rK, vertical: false };
}

export const FRAMES = { NONE: 'Ohne', WOOD: 'Holz', METAL: 'Metall', GOLD: 'Gold', MOSAIC: 'Mosaik', GALLERY: 'Galerie', COLOR: 'Farbig' };
export function frameWidth(frame) { return frame === 'NONE' ? 0 : frame === 'GALLERY' ? 0.11 : frame === 'MOSAIC' ? 0.08 : 0.06; }

/** Album sleeve with optional frame, drawn at (0,0,size,size). */
export function renderSleeve(size, art, frame = 'NONE', frameColor = 0xff2b2b2b) {
  const pad = Math.round(size * 0.08);
  const c = canvas(size + pad * 2, size + pad * 2), x = c.getContext('2d');
  x.translate(pad, pad);
  const k = frameWidth(frame), fw = size * k / (1 + 2 * k);
  const inner = { x: fw, y: fw, w: size - 2 * fw, h: size - 2 * fw };
  const rad = frame === 'NONE' ? inner.w * 0.012 : 0;
  x.save(); x.filter = `blur(${size * 0.035}px)`; x.fillStyle = frame === 'NONE' ? 'rgba(0,0,0,0.25)' : 'rgba(0,0,0,0.33)';
  x.fillRect(0, size * 0.02, size, size * 1.005); x.restore();
  if (frame !== 'NONE') drawFrame(x, size, inner, fw, frame, frameColor, art);
  x.save(); x.beginPath(); x.roundRect(inner.x, inner.y, inner.w, inner.h, rad); x.clip();
  if (art) drawCenterCrop(x, art, inner.x, inner.y, inner.w, inner.h);
  else { const g = x.createLinearGradient(inner.x, inner.y, inner.x + inner.w, inner.y + inner.h); g.addColorStop(0, '#2A2A2E'); g.addColorStop(1, '#141416'); x.fillStyle = g; x.fillRect(inner.x, inner.y, inner.w, inner.h); }
  x.lineWidth = inner.w * (frame === 'NONE' ? 0.006 : 0.012); x.strokeStyle = frame === 'NONE' ? 'rgba(255,255,255,0.19)' : 'rgba(0,0,0,0.31)';
  x.beginPath(); x.roundRect(inner.x, inner.y, inner.w, inner.h, rad); x.stroke();
  x.restore();
  return { canvas: c, pad };
}

function drawFrame(x, size, inner, fw, frame, color, art) {
  const ring = () => { x.beginPath(); x.rect(0, 0, size, size); x.rect(inner.x + inner.w, inner.y, -inner.w, inner.h); };
  const material = (stops) => { const g = x.createLinearGradient(0, 0, size, size); stops.forEach(([p, cc]) => g.addColorStop(p, cc)); x.fillStyle = g; ring(); x.fill('evenodd'); };
  const mitre = (a) => {
    x.lineWidth = Math.max(1, fw * 0.03); x.strokeStyle = `rgba(0,0,0,${a / 255})`; x.beginPath();
    x.moveTo(0, 0); x.lineTo(inner.x, inner.y); x.moveTo(size, 0); x.lineTo(inner.x + inner.w, inner.y);
    x.moveTo(0, size); x.lineTo(inner.x, inner.y + inner.h); x.moveTo(size, size); x.lineTo(inner.x + inner.w, inner.y + inner.h); x.stroke();
  };
  const bevel = () => {
    const sw = Math.max(1.5, fw * 0.07); x.lineWidth = sw;
    x.strokeStyle = 'rgba(255,255,255,0.33)'; x.strokeRect(sw / 2, sw / 2, size - sw, size - sw);
    x.strokeStyle = 'rgba(0,0,0,0.4)'; x.strokeRect(inner.x - sw / 2, inner.y - sw / 2, inner.w + sw, inner.h + sw);
  };
  switch (frame) {
    case 'WOOD': {
      material([[0, '#8B5A2B'], [0.35, '#6B3F1D'], [0.65, '#9A6634'], [1, '#5A3417']]);
      x.save(); ring(); x.clip('evenodd');
      const rnd = rng(17);
      for (let i = 0; i < 70; i++) {
        x.lineWidth = Math.max(1, fw * (0.02 + rnd() * 0.04)); x.strokeStyle = rnd() < 0.5 ? 'rgba(0,0,0,0.15)' : 'rgba(255,224,176,0.08)';
        const off = rnd() * fw, j = (rnd() - 0.5) * fw * 0.3; x.beginPath();
        switch (i % 4) {
          case 0: x.moveTo(0, off); x.lineTo(size, off + j); break;
          case 1: x.moveTo(0, size - off); x.lineTo(size, size - off + j); break;
          case 2: x.moveTo(off, 0); x.lineTo(off + j, size); break;
          default: x.moveTo(size - off, 0); x.lineTo(size - off + j, size);
        }
        x.stroke();
      }
      x.restore(); mitre(0x55); bevel(); break;
    }
    case 'METAL': material([[0, '#EDEFF2'], [0.3, '#8E949C'], [0.5, '#F8F9FA'], [0.75, '#9AA0A8'], [1, '#6E747C']]); mitre(0x40); bevel(); break;
    case 'GOLD':
      material([[0, '#F7E08A'], [0.3, '#B8862F'], [0.5, '#FFF1B8'], [0.75, '#9C7224'], [1, '#E9C766']]);
      x.lineWidth = fw * 0.12; x.strokeStyle = 'rgba(122,84,24,0.4)'; x.strokeRect(fw * 0.5, fw * 0.5, size - fw, size - fw);
      mitre(0x40); bevel(); break;
    case 'MOSAIC': {
      x.fillStyle = '#2E2C2A'; ring(); x.fill('evenodd');
      let pal = palette(art, 6); if (!pal.length) pal = [I(0xff3f7cac), I(0xffe0a458), I(0xfff4f1e8)];
      const tile = fw / 2, gap = Math.max(1, tile * 0.12), rnd = rng(5);
      for (let y = 0; y < size; y += tile) for (let xx = 0; xx < size; xx += tile) {
        const inside = xx + tile > inner.x && xx < inner.x + inner.w && y + tile > inner.y && y < inner.y + inner.h;
        if (inside) continue;
        const base = pal[Math.floor(rnd() * pal.length)], k2 = Math.floor(rnd() * 3);
        x.fillStyle = css(k2 === 0 ? lighten(base, 0.25) : k2 === 1 ? shade(base, 0.2) : base);
        x.fillRect(xx + gap / 2, y + gap / 2, tile - gap, tile - gap);
        x.fillStyle = 'rgba(255,255,255,0.13)'; x.fillRect(xx + gap / 2, y + gap / 2, tile - gap, tile * 0.25);
      }
      bevel(); break;
    }
    case 'GALLERY': {
      x.fillStyle = '#161616'; ring(); x.fill('evenodd');
      const bw = fw * 0.2;
      x.fillStyle = '#F6F3EC'; x.beginPath(); x.rect(bw, bw, size - 2 * bw, size - 2 * bw); x.rect(inner.x + inner.w, inner.y, -inner.w, inner.h); x.fill('evenodd');
      x.lineWidth = Math.max(1, fw * 0.03); x.strokeStyle = 'rgba(0,0,0,0.2)'; x.strokeRect(inner.x - 1, inner.y - 1, inner.w + 2, inner.h + 2);
      break;
    }
    case 'COLOR': { const c0 = ci(color); material([[0, css(lighten(c0, 0.18))], [0.5, css(c0)], [1, css(shade(c0, 0.25))]]); mitre(0x40); bevel(); break; }
  }
}

// ---- tonearm ----
const ARMS = {
  WHITE: { tube: '#FAFAFA', tubeHi: '#FFFFFF', edge: 'rgba(0,0,0,0.15)', weight: '#FAFAFA', weightHi: '#FFFFFF', bearing: 'rgba(255,255,255,0.7)', bearingRing: 'rgba(0,0,0,0.2)', head: '#FAFAFA', headHi: '#FFFFFF', cap: '#FAFAFA', capHi: '#FFFFFF' },
  CHROME: { tube: '#A9AEB5', tubeHi: '#F4F6F8', edge: 'rgba(0,0,0,0.4)', weight: '#8D939B', weightHi: '#EDEFF2', bearing: '#6E747C', bearingRing: '#C9CDD2', head: '#2B2D31', headHi: '#6B6F76', cap: '#9EA3AA', capHi: '#FFFFFF', round: true },
  WOOD: { tube: '#8A5528', tubeHi: '#C48A52', edge: 'rgba(52,26,6,0.6)', weight: '#B8862F', weightHi: '#F3D27A', bearing: '#5B3518', bearingRing: '#B8862F', head: '#1E1A17', headHi: '#5A4A3E', cap: '#B8862F', capHi: '#F7DE91', grain: 'rgba(52,26,6,0.33)', round: true },
  BLACK_GOLD: { tube: '#17171A', tubeHi: '#5C5C63', edge: 'rgba(0,0,0,0.33)', weight: '#B98F2E', weightHi: '#F5D77E', bearing: '#111113', bearingRing: '#C9A13B', head: '#C9A13B', headHi: '#F7E19A', cap: '#C9A13B', capHi: '#FFF1B8' },
};
export const ARM_NAMES = { WHITE: 'Weiß', CHROME: 'Metall', WOOD: 'Holz', BLACK_GOLD: 'Schwarz-Gold' };
function metal(x, px, py, rad, base, hi) {
  const g = x.createRadialGradient(px - rad * 0.35, py - rad * 0.4, 0, px - rad * 0.35, py - rad * 0.4, rad * 1.4);
  g.addColorStop(0, hi); g.addColorStop(0.55, base); g.addColorStop(1, base);
  x.fillStyle = g; circle(x, px, py, rad); x.fill();
}
/** Tonearm, pivot top right of the record. theta ~ -3 (rest) .. 30 (near the label). */
export function drawTonearm(x, cx, cy, r, theta, style = 'WHITE') {
  const k = ARMS[style] || ARMS.WHITE, white = style === 'WHITE';
  const px = cx + r * 1.08, py = cy - r * 0.9, len = r * 1.55;
  x.save();
  x.fillStyle = 'rgba(0,0,0,0.14)'; circle(x, px + r * 0.02, py + r * 0.035, r * 0.2); x.fill();
  if (white) { x.fillStyle = k.bearing; circle(x, px, py, r * 0.2); x.fill(); } else metal(x, px, py, r * 0.2, k.bearing, k.bearingRing);
  x.lineWidth = r * 0.008; x.strokeStyle = k.edge; circle(x, px, py, r * 0.2); x.stroke();
  x.strokeStyle = k.bearingRing; x.lineWidth = r * (white ? 0.008 : 0.012); circle(x, px, py, r * 0.13); x.stroke();
  x.translate(px, py); x.rotate(theta * Math.PI / 180); x.translate(-px, -py);
  const ex = px, ey = py + len * 0.84, tx = px - len * 0.075, ty = py + len, sx = r * 0.035, sy = r * 0.05;
  const line = (a, b, c2, d2) => { x.beginPath(); x.moveTo(a, b); x.lineTo(c2, d2); x.stroke(); };
  x.lineCap = 'round'; x.strokeStyle = 'rgba(0,0,0,0.16)'; x.lineWidth = r * 0.034;
  line(px + sx, py - r * 0.08 + sy, ex + sx, ey + sy); line(ex + sx, ey + sy, tx + sx, ty + sy);
  if (k.round) {
    const L = px - r * 0.075, T = py - r * 0.34, W = r * 0.15, H = r * 0.2;
    const g = x.createLinearGradient(L, 0, L + W, 0); g.addColorStop(0, k.weight); g.addColorStop(0.3, k.weightHi); g.addColorStop(0.65, k.weight); g.addColorStop(1, '#333');
    x.fillStyle = g; x.beginPath(); x.roundRect(L, T, W, H, r * 0.02); x.fill();
    x.lineWidth = r * 0.005; x.strokeStyle = k.edge; for (let i = 1; i <= 3; i++) line(L, T + H * i / 4, L + W, T + H * i / 4);
    x.beginPath(); x.roundRect(L, T, W, H, r * 0.02); x.stroke();
  } else {
    const L = px - r * 0.055, T = py - r * 0.3, W = r * 0.11, H = r * 0.18;
    const g = x.createLinearGradient(L, 0, L + W, 0); g.addColorStop(0, k.weight); g.addColorStop(0.5, k.weightHi); g.addColorStop(1, k.weight);
    x.fillStyle = g; x.beginPath(); x.roundRect(L, T, W, H, r * 0.03); x.fill();
    x.lineWidth = r * 0.006; x.strokeStyle = k.edge; x.stroke();
  }
  const w = style === 'WOOD' ? 0.03 : 0.022;
  x.strokeStyle = k.edge; x.lineWidth = r * (w + 0.008); line(px, py - r * 0.1, ex, ey); line(ex, ey, tx, ty);
  x.strokeStyle = k.tube; x.lineWidth = r * w; line(px, py - r * 0.1, ex, ey); line(ex, ey, tx, ty);
  if (k.grain) { x.strokeStyle = k.grain; x.lineWidth = r * 0.0035; for (const o of [-0.008, 0.004, 0.009]) line(px + r * o, py - r * 0.06, ex + r * o, ey - r * 0.02); }
  x.strokeStyle = k.tubeHi; x.lineWidth = r * w * 0.3; const ho = -r * w * 0.22; line(px + ho, py - r * 0.08, ex + ho, ey - r * 0.01);
  if (!white) metal(x, ex, ey, r * w * 0.75, k.cap, k.capHi);
  x.save(); x.translate(tx, ty); x.rotate(22 * Math.PI / 180); x.translate(-tx, -ty);
  const hs = { l: tx - r * 0.06, t: ty - r * 0.03, w: r * 0.12, h: r * 0.18 };
  x.fillStyle = 'rgba(0,0,0,0.15)'; x.beginPath(); x.roundRect(hs.l + sx * 0.6, hs.t + sy * 0.6, hs.w, hs.h, r * 0.025); x.fill();
  const g = x.createLinearGradient(hs.l, 0, hs.l + hs.w, 0); g.addColorStop(0, k.head); g.addColorStop(0.35, k.headHi); g.addColorStop(1, k.head);
  x.fillStyle = g; x.beginPath(); x.roundRect(hs.l, hs.t, hs.w, hs.h, r * 0.025); x.fill();
  x.lineWidth = r * 0.006; x.strokeStyle = k.edge; x.stroke();
  x.lineWidth = r * 0.014; x.strokeStyle = style === 'WOOD' || style === 'BLACK_GOLD' ? k.cap : k.tube;
  line(hs.l + hs.w - r * 0.01, hs.t + r * 0.05, hs.l + hs.w + r * 0.07, hs.t + r * 0.02);
  x.fillStyle = white ? '#3A3A3A' : '#E8E8E8'; x.beginPath(); x.roundRect(tx - r * 0.02, hs.t + hs.h - r * 0.035, r * 0.04, r * 0.04, r * 0.008); x.fill();
  x.restore();
  x.setTransform(x.getTransform()); // keep
  x.restore();
  x.save();
  if (white) { x.fillStyle = k.cap; circle(x, px, py, r * 0.07); x.fill(); } else metal(x, px, py, r * 0.075, k.cap, k.capHi);
  x.lineWidth = r * 0.006; x.strokeStyle = k.edge; circle(x, px, py, r * (white ? 0.07 : 0.075)); x.stroke();
  x.restore();
}
