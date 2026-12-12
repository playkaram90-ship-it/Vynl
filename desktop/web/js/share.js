// Lyrics as a picture (like on the phone): pick 1-7 lines, choose look, background and font,
// then save the 9:16 picture (1080 x 1920) or copy it to send it to friends.
import { FONTS, AR_FONTS, fontSpec } from './lyricsview.js';
import { isRtl } from './lyrics.js';

const MAX = 7;
const W = 1080, H = 1920;
const h = (tag, cls, text) => { const e = document.createElement(tag); if (cls) e.className = cls; if (text != null) e.textContent = text; return e; };
const LOOKS = { CARD: 'Karte', POSTER: 'Poster' };
const BACKS = { COVER: 'Cover', GRADIENT: 'Verlauf', DARK: 'Dunkel', LIGHT: 'Hell' };

let dlg = null;

/**
 * Opens the editor. lines = synced or plain lyrics as text, start = line to begin with (or -1),
 * colors = { a, b } in CSS, art = cover image (or null).
 */
export function openLyricsShare({ lines, start = -1, title = '', artist = '', art = null, colors, font = 'MODERN', ar = 'AUTO', toast }) {
  const list = lines.map((t) => (t || '').trim()).filter((t, i, a) => t || a[i - 1]);
  if (!list.some(Boolean)) { toast?.('Für dieses Lied gibt es keine Lyrics zum Teilen'); return; }
  const picked = new Set();
  if (start >= 0) for (let i = start; i < list.length && picked.size < 4; i++) if (list[i]) picked.add(i);
  const spec = { look: 'CARD', bg: art ? 'COVER' : 'GRADIENT', font, ar, size: 1, song: true };

  dlg?.remove();
  dlg = h('div', 'dlg show share');
  const card = h('div', 'card');
  card.append(h('h3', '', 'Lyrics teilen'));
  const cols = h('div', 'cols');
  const pick = h('div', 'pick');
  const canvas = h('canvas'); canvas.width = W; canvas.height = H;
  const preview = h('div', 'prev'); preview.append(canvas);
  const ctl = h('div', 'ctl');
  cols.append(pick, preview, ctl);
  const info = h('small', 'count');
  const row = h('div', 'row sp');
  const btns = h('div', 'btns');
  const close = h('button', 'btn cancel', 'Schließen');
  const copy = h('button', 'btn', 'Kopieren');
  const save = h('button', 'btn pri', 'Bild speichern');
  btns.append(copy, save);
  row.append(close, info, btns);
  card.append(h('small', 'sub', 'Klick 1 bis 7 Zeilen an, dann gestalten.'), cols, row);
  dlg.append(card);
  document.body.append(dlg);
  dlg.onclick = (e) => { if (e.target === dlg) done(); };
  close.onclick = () => done();
  function done() { dlg.remove(); dlg = null; }

  // the lines to choose from
  const rows = list.map((t, i) => {
    const r = h('div', 'ln', t || '·');
    r.dir = isRtl(t) ? 'rtl' : 'ltr';
    if (!t) r.classList.add('gap');
    else r.onclick = () => {
      if (picked.has(i)) picked.delete(i);
      else if (picked.size >= MAX) { toast?.(`Höchstens ${MAX} Zeilen`); return; }
      else picked.add(i);
      paint();
    };
    pick.append(r);
    return r;
  });
  if (start >= 0) setTimeout(() => rows[start]?.scrollIntoView({ block: 'center' }), 0);

  // controls
  function chips(label, map, key) {
    const s = h('div', 'sec'); s.append(h('div', 'lab', label));
    const c = h('div', 'chips');
    for (const [v, name] of Object.entries(map)) {
      const b = h('button', 'chip' + (spec[key] === v ? ' on' : ''), name);
      b.onclick = () => { spec[key] = v; c.querySelectorAll('.chip').forEach((x) => x.classList.toggle('on', x === b)); paint(); };
      c.append(b);
    }
    s.append(c); ctl.append(s);
  }
  chips('Look', LOOKS, 'look');
  chips('Hintergrund', art ? BACKS : { GRADIENT: BACKS.GRADIENT, DARK: BACKS.DARK, LIGHT: BACKS.LIGHT }, 'bg');
  chips('Schrift', Object.fromEntries(Object.entries(FONTS).map(([k, v]) => [k, v.label])), 'font');
  if (list.some(isRtl)) chips('Arabisch / Persisch', Object.fromEntries(Object.entries(AR_FONTS).map(([k, v]) => [k, v.label])), 'ar');
  const sz = h('div', 'sec'); sz.append(h('div', 'lab', 'Größe'));
  const rng = h('input'); rng.type = 'range'; rng.min = 0.7; rng.max = 1.35; rng.step = 0.01; rng.value = 1;
  rng.oninput = () => { spec.size = +rng.value; paint(); };
  sz.append(rng); ctl.append(sz);
  const so = h('div', 'toggle on'); so.append(h('div', '', 'Song und Künstler zeigen'), h('div', 'sw'));
  so.onclick = () => { spec.song = !spec.song; so.classList.toggle('on', spec.song); paint(); };
  ctl.append(so);

  function chosen() { return [...picked].sort((a, b) => a - b).map((i) => list[i]); }
  function paint() {
    rows.forEach((r, i) => r.classList.toggle('on', picked.has(i)));
    info.textContent = `${picked.size} von ${MAX} Zeilen`;
    save.disabled = copy.disabled = picked.size === 0;
    const ls = chosen();
    const fonts = render(canvas, { ...spec, lines: ls.length ? ls : ['Zeilen links anklicken …'], title, artist }, art, colors);
    // a font used for the first time is not loaded yet: load it, then draw again
    const missing = fonts.filter((f) => document.fonts && !document.fonts.check(f));
    if (missing.length) Promise.all(missing.map((f) => document.fonts.load(f))).then(() => { if (dlg) paint(); }).catch(() => {});
  }
  const fileName = () => `Vinyla-Lyrics-${(title || 'Song').replace(/[^\p{L}\p{N}]+/gu, '-').slice(0, 40)}.png`;
  save.onclick = () => canvas.toBlob((b) => {
    const a = h('a'); a.href = URL.createObjectURL(b); a.download = fileName(); a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 4000);
    toast?.('Bild gespeichert ✓ (Downloads)');
  }, 'image/png');
  copy.onclick = () => canvas.toBlob(async (b) => {
    try { await navigator.clipboard.write([new ClipboardItem({ 'image/png': b })]); toast?.('Bild kopiert – einfach im Chat einfügen ✓'); }
    catch { toast?.('Kopieren ging nicht – nimm „Bild speichern"'); }
  }, 'image/png');
  // fonts may still be loading: paint again once they are there
  paint();
  document.fonts?.ready.then(paint);
}

// ---------------------------------------------------------------- drawing the picture

function wrap(x, text, maxW) {
  const words = text.split(/\s+/).filter(Boolean), out = [];
  let line = '';
  for (const w of words) {
    const t = line ? line + ' ' + w : w;
    if (line && x.measureText(t).width > maxW) { out.push(line); line = w; } else line = t;
  }
  if (line) out.push(line);
  return out;
}

function luminance(css) {
  const c = document.createElement('canvas').getContext('2d');
  c.fillStyle = css; const v = c.fillStyle; // #rrggbb
  const n = parseInt(v.slice(1), 16);
  return ((n >> 16 & 255) * 0.299 + (n >> 8 & 255) * 0.587 + (n & 255) * 0.114) / 255;
}

function drawCover(x, art, rx, ry, rw, rh, blur) {
  const s = Math.max(rw / art.width, rh / art.height);
  const w = art.width * s, hh = art.height * s;
  x.save();
  x.beginPath(); x.rect(rx, ry, rw, rh); x.clip();
  if (blur) x.filter = `blur(${blur}px)`;
  x.drawImage(art, rx + (rw - w) / 2 - blur, ry + (rh - hh) / 2 - blur, w + blur * 2, hh + blur * 2);
  x.restore();
}

function backdrop(x, spec, art, colors) {
  if (spec.bg === 'COVER' && art) {
    drawCover(x, art, 0, 0, W, H, 70);
    x.fillStyle = 'rgba(0,0,0,0.38)'; x.fillRect(0, 0, W, H);
    return false;
  }
  if (spec.bg === 'LIGHT') { x.fillStyle = '#f5f1ea'; x.fillRect(0, 0, W, H); return true; }
  if (spec.bg === 'DARK') { x.fillStyle = '#121216'; x.fillRect(0, 0, W, H); return false; }
  const g = x.createLinearGradient(0, 0, W, H);
  g.addColorStop(0, colors.a); g.addColorStop(1, colors.b);
  x.fillStyle = g; x.fillRect(0, 0, W, H);
  x.fillStyle = 'rgba(0,0,0,0.22)'; x.fillRect(0, 0, W, H);
  return false;
}

function roundRect(x, rx, ry, rw, rh, r) {
  x.beginPath(); x.moveTo(rx + r, ry); x.arcTo(rx + rw, ry, rx + rw, ry + rh, r); x.arcTo(rx + rw, ry + rh, rx, ry + rh, r);
  x.arcTo(rx, ry + rh, rx, ry, r); x.arcTo(rx, ry, rx + rw, ry, r); x.closePath();
}

/** Lines laid out in a box: shrinks the font until everything fits. */
function layoutLines(x, lines, spec, maxW, maxH, base) {
  const f = fontSpec(spec.font, spec.ar);
  for (let size = base * spec.size; size > 26; size *= 0.94) {
    const blocks = lines.map((t) => {
      const rtl = isRtl(t);
      const px = size * (rtl ? f.as : f.ls);
      x.font = `${rtl ? f.aw : f.lw} ${px}px ${rtl ? f.arabic : f.latin}`;
      const font = `${rtl ? f.aw : f.lw} ${px}px ${rtl ? f.arabic : f.latin}`;
      return { rtl, px, font, rows: wrap(x, t, maxW), lh: px * (rtl ? 1.45 : 1.2) };
    });
    const total = blocks.reduce((s, b) => s + b.rows.length * b.lh, 0) + (blocks.length - 1) * size * 0.35;
    if (total <= maxH) return { blocks, total, gap: size * 0.35 };
  }
  return layoutLines(x, lines.slice(0, 3), { ...spec, size: 0.6 }, maxW, maxH, 60);
}

function drawLines(x, lay, left, top, maxW, color, center) {
  let y = top;
  for (const b of lay.blocks) {
    x.font = b.font; x.fillStyle = color;
    x.direction = b.rtl ? 'rtl' : 'ltr';
    x.textAlign = center ? 'center' : b.rtl ? 'right' : 'left';
    const tx = center ? left + maxW / 2 : b.rtl ? left + maxW : left;
    for (const r of b.rows) { y += b.lh; x.fillText(r, tx, y - b.lh * 0.25); }
    y += lay.gap;
  }
  x.direction = 'ltr';
}

function mark(x, color, cx, y) {
  x.font = '700 26px "Segoe UI", Arial, sans-serif'; x.fillStyle = color; x.textAlign = 'left';
  x.beginPath(); x.arc(cx + 9, y - 9, 9, 0, Math.PI * 2); x.fill();
  x.letterSpacing = '6px'; x.fillText('VINYLA', cx + 30, y); x.letterSpacing = '0px';
}

export function render(canvas, spec, art, colors) {
  const x = canvas.getContext('2d');
  x.clearRect(0, 0, W, H);
  x.textBaseline = 'alphabetic';
  const light = backdrop(x, spec, art, colors);
  if (spec.look === 'POSTER') {
    const ink = light ? '#141418' : '#ffffff';
    const pad = 100, maxW = W - pad * 2;
    const lay = layoutLines(x, spec.lines, spec, maxW, H * 0.5, 96);
    const top = (H - lay.total) / 2 - 40;
    const g = x.createLinearGradient(pad, 0, pad + 160, 0); g.addColorStop(0, colors.a); g.addColorStop(1, colors.b);
    x.font = '700 260px Georgia, serif'; x.fillStyle = g; x.textAlign = 'left';
    x.fillText('“', pad - 10, top + 40);
    drawLines(x, lay, pad, top + 40, maxW, ink, false);
    if (spec.song && spec.title) {
      const y = top + 40 + lay.total + 90;
      x.fillStyle = colors.a; x.fillRect(pad, y - 12, 60, 4);
      x.font = '600 30px "Segoe UI", Arial, sans-serif'; x.fillStyle = light ? 'rgba(20,20,24,0.75)' : 'rgba(255,255,255,0.8)';
      x.letterSpacing = '5px'; x.textAlign = 'left';
      x.fillText(`${spec.title}${spec.artist ? '  ·  ' + spec.artist : ''}`.toUpperCase().slice(0, 48), pad + 84, y);
      x.letterSpacing = '0px';
    }
    mark(x, light ? 'rgba(20,20,24,0.55)' : 'rgba(255,255,255,0.6)', pad, H - 110);
    return lay.blocks.map((b) => b.font);
  }
  // CARD: a rounded card in the middle with the cover, the song and the lines
  const cw = 860, cx = (W - cw) / 2, pad = 64, maxW = cw - pad * 2;
  const cardLight = spec.bg === 'LIGHT';
  const headH = spec.song ? 150 : 0;
  const lay = layoutLines(x, spec.lines, spec, maxW, H * 0.55, 64);
  const ch = pad + headH + lay.total + 120 + pad;
  const cy = (H - ch) / 2;
  x.save();
  x.shadowColor = 'rgba(0,0,0,0.35)'; x.shadowBlur = 60; x.shadowOffsetY = 20;
  roundRect(x, cx, cy, cw, ch, 48);
  let fill = cardLight ? '#ffffff' : spec.bg === 'DARK' ? '#1f1f26' : colors.a;
  if (spec.bg === 'COVER') fill = 'rgba(20,20,26,0.55)';
  x.fillStyle = fill; x.fill();
  x.restore();
  const ink = cardLight || (spec.bg === 'GRADIENT' && luminance(colors.a) > 0.62) ? '#141418' : '#ffffff';
  let y = cy + pad;
  if (spec.song) {
    if (art) { x.save(); roundRect(x, cx + pad, y, 110, 110, 18); x.clip(); drawCover(x, art, cx + pad, y, 110, 110, 0); x.restore(); }
    const tx = cx + pad + (art ? 140 : 0);
    x.textAlign = 'left'; x.fillStyle = ink;
    x.font = '700 38px "Segoe UI", Arial, sans-serif'; x.fillText((spec.title || '').slice(0, 30), tx, y + 50);
    x.globalAlpha = 0.7; x.font = '500 32px "Segoe UI", Arial, sans-serif'; x.fillText((spec.artist || '').slice(0, 34), tx, y + 94); x.globalAlpha = 1;
    y += headH;
  }
  drawLines(x, lay, cx + pad, y, maxW, ink, false);
  mark(x, ink === '#ffffff' ? 'rgba(255,255,255,0.6)' : 'rgba(20,20,24,0.5)', cx + pad, cy + ch - pad);
  return lay.blocks.map((b) => b.font);
}
