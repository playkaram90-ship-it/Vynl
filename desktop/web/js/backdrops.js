// Backgrounds behind the record (Android: Backdrops + backdropColor).
import { palette, darkTint, pastel, saturation, css, fromHex, mix, lift, WHITE, toHsv } from './color.js';
import { rng, canvas, drawCenterCrop } from './vinyl.js';

export const BG = {
  COVER_LIGHT: 'Cover hell', COVER_DARK: 'Dunkel', BLUR: 'Cover unscharf', BLACK: 'Schwarz', WHITE: 'Weiß', GRADIENT: 'Verlauf', AURORA: 'Aurora',
  SPOTLIGHT: 'Spotlight', STARS: 'Sternenhimmel', WOOD: 'Holztisch', CONCRETE: 'Beton', LINEN: 'Leinen', MARBLE: 'Marmor', VELVET: 'Samt',
  NEON: 'Neon', SUNSET: 'Sonnenuntergang', RAIN: 'Regenfenster', WINTER: 'Winterfenster', PHOTO: 'Eigenes Bild',
  VIDEO: 'Video / GIF', MESH: 'Farbfluss',
};

/** Four deep colours from the picture for "Farbfluss" - vivid, but dark enough for white text (as on Android). */
export function meshColors(art) {
  const pal = palette(art, 5).slice().sort((a, b) => saturation(b) - saturation(a));
  if (!pal.length) return ['#2a1b3d', '#44318d', '#e98074', '#0b3d63'];
  const at = (i) => pal[i % pal.length];
  return [css(darkTint(at(0), 0.34)), css(darkTint(at(1), 0.5)), css(darkTint(at(2), 0.26)), css(darkTint(at(0), 0.58))];
}
/** One picture of the flowing colours at time t (seconds). */
export function drawMesh(x, w, h, cols, t) {
  x.fillStyle = cols[0]; x.fillRect(0, 0, w, h);
  const m = Math.max(w, h) * 0.62;
  const pts = [[0.8 + 0.13 * Math.cos(t * 0.23), 0.22 + 0.16 * Math.sin(t * 0.35)], [0.25 + 0.15 * Math.cos(t * 0.29), 0.8 + 0.12 * Math.sin(t * 0.21)],
    [0.75 + 0.16 * Math.sin(t * 0.19), 0.76 + 0.13 * Math.cos(t * 0.33)], [0.22 + 0.16 * Math.sin(t * 0.31), 0.25 + 0.13 * Math.cos(t * 0.27)]];
  pts.forEach(([px, py], i) => {
    const cx = px * w, cy = py * h, g = x.createRadialGradient(cx, cy, 0, cx, cy, m);
    const c = cols[(i + 1) % 4];
    g.addColorStop(0, c); g.addColorStop(1, 'rgba(0,0,0,0)');
    x.globalAlpha = 0.85; x.fillStyle = g; x.fillRect(0, 0, w, h); x.globalAlpha = 1;
  });
}

/** Main tone of a background: decides light or dark text on top. */
export function tone(mode, art, photo) {
  const dom = palette(art)[0] || fromHex('#8A8A8A');
  switch (mode) {
    case 'COVER_LIGHT': case 'BLUR': return art ? pastel(dom) : fromHex('#E4E1DC');
    case 'COVER_DARK': return art ? darkTint(dom, 0.2) : fromHex('#1C1A18');
    case 'BLACK': return fromHex('#000000');
    case 'WHITE': return fromHex('#F4F3F1');
    case 'PHOTO': return photo ? photoTone(photo) : fromHex('#222222');
    case 'GRADIENT': return darkTint(dom, 0.3);
    case 'AURORA': return fromHex('#0B0E1A');
    case 'SPOTLIGHT': return darkTint(dom, 0.12);
    case 'STARS': return fromHex('#0A1024');
    case 'WOOD': return fromHex('#5A3A22');
    case 'CONCRETE': return fromHex('#B3B0AB');
    case 'LINEN': return fromHex('#E9E2D6');
    case 'MARBLE': return fromHex('#F1EFEC');
    case 'VELVET': return darkTint(dom, 0.22);
    case 'NEON': return fromHex('#0D0A14');
    case 'SUNSET': return fromHex('#5A2A4A');
    case 'RAIN': return fromHex('#1A2230');
    case 'WINTER': return fromHex('#5D7088');
    case 'VIDEO': case 'MESH': return art ? darkTint(dom, 0.24) : fromHex('#17141E');
  }
  return fromHex('#222222');
}

function photoTone(img) {
  const c = canvas(8, 8), x = c.getContext('2d', { willReadFrequently: true });
  x.drawImage(img, 0, 0, 8, 8);
  const d = x.getImageData(0, 0, 8, 8).data;
  let r = 0, g = 0, b = 0;
  for (let i = 0; i < d.length; i += 4) { r += d[i]; g += d[i + 1]; b += d[i + 2]; }
  return { r: r / 64, g: g / 64, b: b / 64 };
}

const vignette = (x, w, h, a) => {
  const g = x.createRadialGradient(w / 2, h / 2, Math.min(w, h) * 0.3, w / 2, h / 2, Math.max(w, h) * 0.75);
  g.addColorStop(0, 'rgba(0,0,0,0)'); g.addColorStop(1, `rgba(0,0,0,${a / 255})`);
  x.fillStyle = g; x.fillRect(0, 0, w, h);
};
const noise = (x, w, h, dens, dark, light) => {
  const r = rng(77), n = Math.floor(w * h / 60 * dens);
  for (let i = 0; i < n; i++) { x.fillStyle = r() < 0.5 ? dark : light; x.fillRect(r() * w, r() * h, 1.2, 1.2); }
};

/**
 * Paints the background into a canvas of w x h (CSS pixels * dpr).
 * photo: own picture {img, blur, dim, zoom, offX, offY}.
 */
export function renderBackdrop(mode, w, h, art, photo) {
  const c = canvas(w, h), x = c.getContext('2d');
  let pal = palette(art, 5);
  if (!pal.length) pal = [fromHex('#6C5CE7'), fromHex('#00B894'), fromHex('#E17055')];
  const vivid = [...pal].sort((a, b) => saturation(b) - saturation(a));
  const rnd = rng(Math.round(pal[0].r * 7 + pal[0].g * 13 + pal[0].b));
  const fill = (s) => { x.fillStyle = s; x.fillRect(0, 0, w, h); };
  const lin = (x0, y0, x1, y1, stops) => { const g = x.createLinearGradient(x0, y0, x1, y1); stops.forEach(([p, cc]) => g.addColorStop(p, cc)); return g; };
  const rad = (cx, cy, r, stops) => { const g = x.createRadialGradient(cx, cy, 0, cx, cy, r); stops.forEach(([p, cc]) => g.addColorStop(p, cc)); return g; };
  switch (mode) {
    case 'COVER_LIGHT': case 'COVER_DARK': case 'BLACK': case 'WHITE': case 'VIDEO':
      fill(css(tone(mode, art)));
      break;
    case 'MESH': drawMesh(x, w, h, meshColors(art), 0); break;
    case 'BLUR':
      fill(css(tone(mode, art)));
      if (art) {
        x.filter = `blur(${Math.max(w, h) / 22}px) saturate(1.2)`;
        drawCenterCrop(x, art, -w * 0.1, -h * 0.1, w * 1.2, h * 1.2);
        x.filter = 'none';
        fill('rgba(0,0,0,0.12)');
      }
      break;
    case 'PHOTO':
      fill('#1a1a1a');
      if (photo?.img) {
        const z = photo.zoom || 1;
        const bw = w * z, bh = h * z;
        const ox = (w - bw) / 2 - (photo.offX || 0) * w / 2, oy = (h - bh) / 2 - (photo.offY || 0) * h / 2;
        const bl = (photo.blur || 0) * Math.max(w, h) / 40;
        if (bl > 0.5) x.filter = `blur(${bl}px)`;
        drawCenterCrop(x, photo.img, ox - bl * 2, oy - bl * 2, bw + bl * 4, bh + bl * 4);
        x.filter = 'none';
        if (photo.dim > 0) fill(`rgba(0,0,0,${photo.dim})`);
      }
      break;
    case 'GRADIENT':
      fill(lin(0, 0, w, h, [[0, css(darkTint(vivid[0], 0.42))], [1, css(darkTint(vivid[1] || vivid[0], 0.18))]]));
      fill(rad(w * 0.25, h * 0.2, Math.max(w, h) * 0.7, [[0, 'rgba(255,255,255,0.2)'], [1, 'rgba(255,255,255,0)']]));
      vignette(x, w, h, 0x66);
      break;
    case 'AURORA':
      fill('#0B0E1A');
      for (let i = 0; i < 6; i++) {
        const cc = vivid[i % vivid.length], cx = w * (0.1 + rnd() * 0.8), cy = h * (0.1 + rnd() * 0.8), r = Math.max(w, h) * (0.3 + rnd() * 0.3);
        x.fillStyle = rad(cx, cy, r, [[0, css(lift(cc), 0.55)], [1, css(cc, 0)]]); x.beginPath(); x.arc(cx, cy, r, 0, Math.PI * 2); x.fill();
      }
      x.lineCap = 'round'; x.filter = `blur(${h * 0.05}px)`;
      for (let i = 0; i < 3; i++) {
        x.lineWidth = h * (0.05 + 0.04 * i); x.strokeStyle = css(lift(vivid[i % vivid.length]), 0.35);
        const y0 = h * (0.25 + 0.2 * i), amp = h * 0.12, ph = rnd() * 6;
        x.beginPath(); x.moveTo(-w * 0.1, y0);
        for (let xx = -w * 0.1; xx < w * 1.1; xx += w / 40) x.lineTo(xx, y0 + Math.sin(xx / w * 6 + ph) * amp);
        x.stroke();
      }
      x.filter = 'none'; vignette(x, w, h, 0x88);
      break;
    case 'SPOTLIGHT':
      fill(css(darkTint(vivid[0], 0.08)));
      fill(rad(w * 0.5, -h * 0.1, h * 1.1, [[0, css(pastel(vivid[0]), 0.45)], [1, 'rgba(0,0,0,0)']]));
      x.save(); x.translate(w / 2, h * 0.9); x.scale(1, 0.25);
      x.fillStyle = rad(0, 0, w * 0.45, [[0, css(pastel(vivid[0]), 0.35)], [1, 'rgba(0,0,0,0)']]); x.beginPath(); x.arc(0, 0, w * 0.45, 0, Math.PI * 2); x.fill();
      x.restore(); vignette(x, w, h, 0xaa);
      break;
    case 'STARS': {
      fill(lin(0, 0, 0, h, [[0, '#141B3A'], [1, '#04060E']]));
      fill(rad(w * 0.7, h * 0.35, w * 0.5, [[0, css(vivid[0], 0.22)], [1, 'rgba(0,0,0,0)']]));
      const sr = rng(42), n = Math.min(1500, Math.max(150, w * h / 900));
      for (let i = 0; i < n; i++) {
        const big = sr() < 0.04, px = sr() * w, py = sr() * h;
        x.fillStyle = sr() < 0.2 ? `rgba(207,224,255,${0.3 + sr() * 0.7})` : `rgba(255,255,255,${0.3 + sr() * 0.7})`;
        x.beginPath(); x.arc(px, py, big ? 1.6 + sr() * 1.4 : 0.4 + sr() * 0.8, 0, Math.PI * 2); x.fill();
        if (big) { x.fillStyle = rad(px, py, 9, [[0, 'rgba(255,255,255,0.33)'], [1, 'rgba(255,255,255,0)']]); x.beginPath(); x.arc(px, py, 9, 0, Math.PI * 2); x.fill(); }
      }
      break;
    }
    case 'WOOD': {
      const planks = 6, ph = h / planks, sr = rng(9);
      const bases = ['#6B4428', '#5E3B22', '#73492B', '#654025'];
      for (let i = 0; i < planks; i++) {
        const b = fromHex(bases[i % 4]);
        x.fillStyle = lin(0, i * ph, 0, (i + 1) * ph, [[0, css(mix(b, WHITE, 0.06))], [1, css(b)]]); x.fillRect(0, i * ph, w, ph);
        for (let k = 0; k < 28; k++) {
          x.lineWidth = 0.6 + sr() * 1.6; x.strokeStyle = sr() < 0.5 ? 'rgba(0,0,0,0.13)' : 'rgba(255,217,168,0.08)';
          const y0 = i * ph + sr() * ph, amp = ph * 0.04, fr = 2 + sr() * 4, phs = sr() * 6;
          x.beginPath(); x.moveTo(0, y0);
          for (let xx = 0; xx <= w; xx += w / 60) x.lineTo(xx, y0 + Math.sin(xx / w * fr + phs) * amp);
          x.stroke();
        }
        if (sr() < 0.6) {
          x.lineWidth = 1.2; x.strokeStyle = 'rgba(0,0,0,0.19)';
          const kx = sr() * w, ky = i * ph + ph * (0.3 + sr() * 0.4);
          for (let k = 1; k <= 4; k++) { x.beginPath(); x.ellipse(kx, ky, k * 6, k * 2.5, 0, 0, Math.PI * 2); x.stroke(); }
        }
        x.fillStyle = 'rgba(0,0,0,0.4)'; x.fillRect(0, (i + 1) * ph - 1.5, w, 2);
      }
      vignette(x, w, h, 0x77);
      break;
    }
    case 'CONCRETE': {
      fill('#B3B0AB'); noise(x, w, h, 0.9, 'rgba(0,0,0,0.13)', 'rgba(255,255,255,0.13)');
      const sr = rng(3); x.filter = `blur(${w * 0.06}px)`;
      for (let i = 0; i < 14; i++) { x.fillStyle = sr() < 0.5 ? 'rgba(0,0,0,0.08)' : 'rgba(255,255,255,0.09)'; x.beginPath(); x.arc(sr() * w, sr() * h, w * (0.05 + sr() * 0.12), 0, Math.PI * 2); x.fill(); }
      x.filter = 'none'; vignette(x, w, h, 0x44);
      break;
    }
    case 'LINEN': {
      fill('#E9E2D6'); const sr = rng(5); x.lineWidth = 1;
      for (let y = 0; y < h; y += 2) { x.strokeStyle = sr() < 0.5 ? `rgba(140,122,94,${0.05 + sr() * 0.08})` : `rgba(255,255,255,${0.05 + sr() * 0.08})`; x.beginPath(); x.moveTo(0, y); x.lineTo(w, y); x.stroke(); }
      for (let xx = 0; xx < w; xx += 2) { x.strokeStyle = sr() < 0.5 ? `rgba(140,122,94,${0.04 + sr() * 0.07})` : `rgba(255,255,255,${0.04 + sr() * 0.07})`; x.beginPath(); x.moveTo(xx, 0); x.lineTo(xx, h); x.stroke(); }
      vignette(x, w, h, 0x30);
      break;
    }
    case 'MARBLE': {
      fill('#F2F0EC'); const sr = rng(12); x.lineCap = 'round';
      for (let i = 0; i < 9; i++) {
        let xx = sr() * w, y = -h * 0.05; const dir = sr() < 0.5 ? 1 : -1;
        x.beginPath(); x.moveTo(xx, y);
        while (y < h * 1.05) { xx += (sr() - 0.5 + 0.35 * dir) * w * 0.06; y += h * 0.04; x.lineTo(xx, y); }
        const thick = i % 3 === 0;
        x.lineWidth = thick ? Math.min(w, h) * 0.012 : 1.2; x.strokeStyle = thick ? 'rgba(112,112,112,0.15)' : 'rgba(128,128,128,0.25)';
        x.filter = `blur(${thick ? 6 : 1.2}px)`; x.stroke();
      }
      x.filter = 'none'; x.lineWidth = 1.4; x.strokeStyle = 'rgba(201,164,92,0.4)';
      let gx = w * 0.2, gy = 0; x.beginPath(); x.moveTo(gx, gy);
      while (gy < h) { gx += (sr() - 0.3) * w * 0.05; gy += h * 0.05; x.lineTo(gx, gy); }
      x.stroke(); vignette(x, w, h, 0x22);
      break;
    }
    case 'VELVET': {
      const base = darkTint(vivid[0], 0.26), lo = darkTint(vivid[0], 0.1), hi = mix(base, lift(base), 0.35);
      const g = x.createLinearGradient(0, 0, w, h * 0.15);
      for (let i = 0; i < 48; i++) { const t = i / 47; const f = (Math.sin(t * 23) * 0.5 + Math.sin(t * 9 + 1.3) * 0.35 + Math.sin(t * 51) * 0.15 + 1) / 2; g.addColorStop(t, css(mix(lo, hi, Math.max(0, Math.min(1, f))))); }
      fill(g);
      fill(lin(0, 0, 0, h, [[0, 'rgba(255,255,255,0.19)'], [0.45, 'rgba(255,255,255,0)'], [1, 'rgba(0,0,0,0.25)']]));
      noise(x, w, h, 0.5, 'rgba(0,0,0,0.07)', 'rgba(255,255,255,0.05)'); vignette(x, w, h, 0x99);
      break;
    }
    case 'NEON': {
      fill('#0D0A14');
      const bh = h / 14, bw = bh * 2.6; x.lineWidth = Math.max(1, bh * 0.08); x.strokeStyle = '#050308';
      for (let row = 0, y = 0; y < h; y += bh, row++) {
        x.beginPath(); x.moveTo(0, y); x.lineTo(w, y); x.stroke();
        for (let xx = row % 2 === 0 ? 0 : bw / 2; xx < w; xx += bw) { x.beginPath(); x.moveTo(xx, y); x.lineTo(xx, y + bh); x.stroke(); }
      }
      const a = lift(vivid[0]);
      let b2 = lift(vivid[1] || fromHex('#00E5FF'));
      if (Math.abs(toHsv(b2)[0] - toHsv(a)[0]) < 40) b2 = fromHex('#22E6FF');
      const tw = Math.min(w, h) * 0.012;
      const tube = (path, cc, wd) => {
        x.lineCap = 'round'; x.lineJoin = 'round';
        x.filter = `blur(${wd * 6}px)`; x.lineWidth = wd * 5; x.strokeStyle = css(cc, 0.45); path(); x.stroke();
        x.filter = `blur(${wd * 1.6}px)`; x.lineWidth = wd * 2; x.strokeStyle = css(cc, 0.9); path(); x.stroke();
        x.filter = 'none'; x.lineWidth = wd * 0.7; x.strokeStyle = css(mix(cc, WHITE, 0.7)); path(); x.stroke();
      };
      tube(() => { x.beginPath(); x.arc(w * 0.8, h * 0.3, Math.min(w, h) * 0.16, 0, Math.PI * 2); }, a, tw);
      tube(() => { x.beginPath(); x.moveTo(w * 0.06, h * 0.84); for (let xx = w * 0.06; xx < w * 0.5; xx += w / 80) x.lineTo(xx, h * 0.84 + Math.sin(xx / w * 40) * h * 0.025); }, b2, tw);
      tube(() => { x.beginPath(); x.moveTo(w * 0.7, h * 0.9); x.lineTo(w * 0.92, h * 0.9); }, b2, tw * 0.8);
      fill(rad(w * 0.8, h * 0.3, Math.min(w, h) * 0.5, [[0, css(a, 0.22)], [1, 'rgba(0,0,0,0)']]));
      vignette(x, w, h, 0x99);
      break;
    }
    case 'SUNSET': {
      const tint = vivid[0], top = mix(fromHex('#2B1F5C'), darkTint(tint, 0.3), 0.3), mid = mix(fromHex('#E0457B'), lift(tint), 0.25), horizon = h * 0.64;
      x.fillStyle = lin(0, 0, 0, horizon, [[0, css(top)], [0.65, css(mid)], [1, '#FFA64D']]); x.fillRect(0, 0, w, horizon);
      const sr0 = Math.min(w, h) * 0.12;
      x.fillStyle = rad(w / 2, horizon, sr0 * 4, [[0, 'rgba(255,210,122,0.53)'], [1, 'rgba(255,210,122,0)']]); x.beginPath(); x.arc(w / 2, horizon, sr0 * 4, 0, Math.PI * 2); x.fill();
      x.fillStyle = lin(0, horizon - sr0, 0, horizon, [[0, '#FFF1B8'], [1, '#FF9C4A']]); x.beginPath(); x.arc(w / 2, horizon, sr0, 0, Math.PI * 2); x.fill();
      x.fillStyle = lin(0, horizon, 0, h, [[0, css(mix(mid, fromHex('#3A1D4A'), 0.5))], [1, '#1C1030']]); x.fillRect(0, horizon, w, h - horizon);
      const sr = rng(21);
      for (let i = 0; i < 70; i++) {
        const t = sr(), yy = horizon + (h - horizon) * t * t, spread = sr0 * (0.6 + (yy - horizon) / (h - horizon) * 2.5);
        const xx = w / 2 + (sr() - 0.5) * 2 * spread, lw = sr0 * (0.1 + sr() * 0.5);
        x.fillStyle = `rgba(255,217,160,${0.25 + sr() * 0.4})`; x.fillRect(xx - lw, yy, lw * 2, Math.max(1, h * 0.003));
      }
      x.filter = `blur(${h * 0.03}px)`;
      for (let i = 0; i < 5; i++) { x.fillStyle = css(mix(mid, WHITE, 0.2), 0.25); const cy = h * (0.12 + sr() * 0.35), cx = sr() * w; x.beginPath(); x.ellipse(cx, cy, w * 0.18, h * 0.02, 0, 0, Math.PI * 2); x.fill(); }
      x.filter = 'none'; vignette(x, w, h, 0x55);
      break;
    }
    case 'RAIN': {
      fill(lin(0, 0, 0, h, [[0, '#1E2A3C'], [0.5, '#141B26'], [1, '#0C1016']]));
      const sr = rng(31), lights = [fromHex('#FFC46B'), fromHex('#FF8A5C'), fromHex('#FFE6A8'), lift(vivid[0]), lift(vivid[1] || vivid[0])];
      for (let i = 0; i < 46; i++) {
        const xx = sr() * w, yy = h * (0.35 + sr() * 0.6), r = Math.min(w, h) * (0.02 + sr() * 0.06), cc = lights[Math.floor(sr() * lights.length)];
        x.fillStyle = rad(xx, yy, r, [[0, css(cc, 0.55)], [0.7, css(cc, 0.35)], [1, css(cc, 0)]]); x.beginPath(); x.arc(xx, yy, r, 0, Math.PI * 2); x.fill();
      }
      fill('rgba(176,196,222,0.1)'); beads(x, w, h, rng(8), Math.min(1200, Math.max(150, w * h / 900)));
      vignette(x, w, h, 0x88);
      break;
    }
    case 'WINTER': {
      fill(lin(0, 0, 0, h, [[0, '#3E5574'], [0.6, '#7F95B0'], [1, '#C9D6E4']]));
      const sr = rng(44); x.filter = `blur(${Math.min(w, h) * 0.012}px)`;
      for (let i = 0; i < 16; i++) {
        const xx = sr() * w, base = h * (0.78 + sr() * 0.12), th = h * (0.18 + sr() * 0.25);
        x.fillStyle = `rgba(34,52,74,${0.55 + sr() * 0.3})`; x.beginPath(); x.moveTo(xx, base - th); x.lineTo(xx - th * 0.32, base); x.lineTo(xx + th * 0.32, base); x.closePath(); x.fill();
      }
      for (let i = 0; i < 9; i++) { x.fillStyle = 'rgba(255,201,120,0.5)'; x.beginPath(); x.arc(sr() * w, h * (0.7 + sr() * 0.1), Math.min(w, h) * 0.012, 0, Math.PI * 2); x.fill(); }
      x.filter = 'none';
      x.fillStyle = lin(0, h * 0.86, 0, h, [[0, '#DCE6F0'], [1, '#F4F8FC']]); x.fillRect(0, h * 0.86, w, h * 0.14);
      fill('rgba(230,240,250,0.12)'); vignette(x, w, h, 0x44);
      break;
    }
    default: fill('#222');
  }
  return c;
}

function beads(x, w, h, r, n) {
  for (let i = 0; i < n; i++) {
    const px = r() * w, py = r() * h, s = 1 + r() * r() * 5;
    const g = x.createRadialGradient(px - s * 0.3, py - s * 0.3, 0, px, py, s);
    g.addColorStop(0, 'rgba(255,255,255,0.35)'); g.addColorStop(0.6, 'rgba(255,255,255,0.08)'); g.addColorStop(1, 'rgba(0,0,0,0.12)');
    x.fillStyle = g; x.beginPath(); x.arc(px, py, s, 0, Math.PI * 2); x.fill();
  }
}
