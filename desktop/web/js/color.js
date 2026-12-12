// Colour helpers - the same rules as the Android app (ColorUtil / LyricsStyle), so a song gets the same colours.

export const rgb = (r, g, b) => ({ r, g, b });
export const css = (c, a = 1) => `rgba(${c.r | 0},${c.g | 0},${c.b | 0},${a})`;
export const hex = (c) => '#' + [c.r, c.g, c.b].map((v) => (v | 0).toString(16).padStart(2, '0')).join('');

/** Android colour int (signed ARGB) -> {r,g,b,a}. */
export function fromInt(n) {
  const u = n >>> 0;
  return { r: (u >> 16) & 255, g: (u >> 8) & 255, b: u & 255, a: ((u >>> 24) & 255) / 255 };
}
export function toInt(c, a = 1) {
  return ((Math.round(a * 255) << 24) | ((c.r & 255) << 16) | ((c.g & 255) << 8) | (c.b & 255)) | 0;
}
export function fromHex(h) {
  const s = h.replace('#', '');
  return { r: parseInt(s.slice(0, 2), 16), g: parseInt(s.slice(2, 4), 16), b: parseInt(s.slice(4, 6), 16) };
}

export function toHsv(c) {
  const r = c.r / 255, g = c.g / 255, b = c.b / 255;
  const max = Math.max(r, g, b), min = Math.min(r, g, b), d = max - min;
  let h = 0;
  if (d > 0) {
    if (max === r) h = ((g - b) / d) % 6;
    else if (max === g) h = (b - r) / d + 2;
    else h = (r - g) / d + 4;
    h *= 60; if (h < 0) h += 360;
  }
  return [h, max === 0 ? 0 : d / max, max];
}
export function fromHsv(h, s, v) {
  h = ((h % 360) + 360) % 360;
  const c = v * s, x = c * (1 - Math.abs(((h / 60) % 2) - 1)), m = v - c;
  let r = 0, g = 0, b = 0;
  if (h < 60) [r, g, b] = [c, x, 0]; else if (h < 120) [r, g, b] = [x, c, 0]; else if (h < 180) [r, g, b] = [0, c, x];
  else if (h < 240) [r, g, b] = [0, x, c]; else if (h < 300) [r, g, b] = [x, 0, c]; else [r, g, b] = [c, 0, x];
  return { r: Math.round((r + m) * 255), g: Math.round((g + m) * 255), b: Math.round((b + m) * 255) };
}
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
export const saturation = (c) => toHsv(c)[1];
export const luminance = (c) => (0.2126 * c.r + 0.7152 * c.g + 0.0722 * c.b) / 255;
export const isLight = (c) => luminance(c) > 0.6;
export const mix = (a, b, t) => ({ r: a.r + (b.r - a.r) * t, g: a.g + (b.g - a.g) * t, b: a.b + (b.b - a.b) * t });
export const WHITE = { r: 255, g: 255, b: 255 };
export const BLACK = { r: 0, g: 0, b: 0 };

export function darkTint(c, value = 0.28) {
  const [h, s] = toHsv(c);
  return fromHsv(h, Math.min(s * 0.8, 0.75), value);
}
export function pastel(c) {
  const [h, s] = toHsv(c);
  return fromHsv(h, Math.min(s * 0.38, 0.32), 0.9);
}
export function shiftHue(c, deg) {
  const [h, s, v] = toHsv(c);
  return fromHsv(h + deg, s, v);
}
export function bloom(c, minV) {
  const [h, s, v] = toHsv(c);
  return fromHsv(h, clamp(s, 0.25, 0.75), Math.max(v, minV));
}
export function lift(c) {
  const [h, s, v] = toHsv(c);
  return fromHsv(h, clamp(s, 0.5, 0.9), Math.max(v, 0.85));
}

const work = document.createElement('canvas');
const wctx = work.getContext('2d', { willReadFrequently: true });
function pixels(img, n) {
  work.width = n; work.height = n;
  wctx.clearRect(0, 0, n, n);
  wctx.drawImage(img, 0, 0, n, n);
  return wctx.getImageData(0, 0, n, n).data;
}

/** Up to n distinct prominent colours of the image, most prominent first (Android ColorUtil.palette). */
export function palette(img, n = 3) {
  if (!img) return [];
  const cache = (img.__pal ||= {});
  if (cache[n]) return cache[n];
  const d = pixels(img, 24);
  const counts = new Array(27).fill(0), sums = Array.from({ length: 27 }, () => [0, 0, 0]);
  for (let i = 0; i < d.length; i += 4) {
    const px = { r: d[i], g: d[i + 1], b: d[i + 2] };
    const [h, s, v] = toHsv(px);
    const b = s < 0.18 || v < 0.12 ? 24 + (v < 0.35 ? 0 : v < 0.75 ? 1 : 2) : (Math.floor(h / 30) % 12) * 2 + (v < 0.55 ? 0 : 1);
    counts[b]++; sums[b][0] += px.r; sums[b][1] += px.g; sums[b][2] += px.b;
  }
  const out = counts.map((c, i) => i).filter((i) => counts[i] > 8).sort((a, b) => counts[b] - counts[a]).slice(0, n)
    .map((i) => ({ r: sums[i][0] / counts[i], g: sums[i][1] / counts[i], b: sums[i][2] / counts[i] }));
  cache[n] = out;
  return out;
}

function fit(c, darkBg) {
  const [h, s, v] = toHsv(c);
  return darkBg ? fromHsv(h, clamp(s, 0.4, 0.8), Math.max(v, 0.95)) : fromHsv(h, Math.max(s, 0.65), clamp(v, 0.35, 0.6));
}
function hueDistance(a, b) {
  const d = Math.abs(toHsv(a)[0] - toHsv(b)[0]);
  return Math.min(d, 360 - d);
}

/** The most luminous colour of the picture (for glows), like ColorUtil.brightest on Android. */
export function brightest(img) {
  const fallback = fromHex('#FFE2B8');
  if (!img) return fallback;
  const d = pixels(img, 20);
  let best = null, score = -1;
  for (let i = 0; i < d.length; i += 4) {
    const px = { r: d[i], g: d[i + 1], b: d[i + 2] };
    const [, s, v] = toHsv(px);
    if (v < 0.35 || s < 0.22) continue;
    const sc = v * 0.6 + s * 0.4;
    if (sc > score) { score = sc; best = px; }
  }
  if (!best) return fallback;
  const [h, s, v] = toHsv(best);
  return fromHsv(h, Math.min(s, 0.85), Math.max(v, 0.92));
}

/** Two colours for the sung part, picked from the picture. Grey pictures get silver / graphite. */
export function autoLyricsColors(img, darkBg) {
  const vivid = palette(img, 6).filter((c) => saturation(c) > 0.25).sort((a, b) => saturation(b) - saturation(a));
  if (!vivid.length) return darkBg ? [WHITE, fromHex('#B9C6D6')] : [fromHex('#111111'), fromHex('#55606E')];
  const a = fit(vivid[0], darkBg);
  const second = vivid.slice(1).find((c) => hueDistance(c, vivid[0]) > 25);
  return [a, fit(second || shiftHue(vivid[0], 40), darkBg)];
}

/** Colour pair for the clock (Android clockColors). */
export function clockColors(mode, custom, img, onBg) {
  if (mode === 'WHITE') return [onBg, onBg];
  if (mode === 'CUSTOM') return [custom, shiftHue(custom, 35)];
  const pal = palette(img, 6);
  if (mode === 'DARK') {
    const c = pal.sort((a, b) => luminance(a) - luminance(b))[0] || fromHex('#2A2A2A');
    return [darkTint(c, 0.3), darkTint(shiftHue(c, 30), 0.42)];
  }
  const [a, b] = autoLyricsColors(img, luminance(onBg) > 0.5);
  return [a, b];
}
