// Lyrics on screen: all styles of the Android app (Liste, Fokus, Wort-Pop, Farbwelle, Story, Tippen, Karaoke,
// Kino, Fallen, Decode, Collage). Every frame update(position) moves the words; DOM is only rebuilt per line.
import { css, mix, luminance } from './color.js';
import { isRtl } from './lyrics.js';

export const MODES = { LIST: 'Liste', FOCUS: 'Fokus', POP: 'Wort-Pop', WAVE: 'Farbwelle', STORY: 'Story', TYPE: 'Tippen', KARAOKE: 'Karaoke', KINO: 'Kino', FALL: 'Fallen', DECODE: 'Decode', COLLAGE: 'Collage' };
export const MODE_INFO = {
  LIST: 'Alle Zeilen laufen mit, die gesungene leuchtet.',
  FOCUS: 'Eine große Zeile, die Wörter füllen sich beim Singen.',
  POP: 'Jedes Wort springt in seinem Moment auf.',
  WAVE: 'Eine Farbwelle läuft Buchstabe für Buchstabe durch.',
  STORY: 'Wie ein Lyrics-Sticker in einer Insta-Story.',
  TYPE: 'Die Zeile wird live getippt, mit blinkendem Cursor.',
  KARAOKE: 'Die Farbe läuft genau beim Singen durch jedes Wort.',
  KINO: 'Wörter fliegen unscharf aus der Tiefe und landen scharf.',
  FALL: 'Wörter fallen von oben und hüpfen auf die Zeile.',
  DECODE: 'Buchstaben flackern wie ein Code und rasten ein.',
  COLLAGE: 'Jede Zeile knallt wie ein Sticker irgendwo hin.',
};
export const FONTS = {
  CLASSIC: { label: 'Klassisch', latin: "Georgia, 'Times New Roman', serif", lw: 700, arabic: "'Amiri', Georgia, serif", aw: 700, ls: 1, as: 1.08 },
  MODERN: { label: 'Modern', latin: "'Segoe UI', 'Segoe UI Variable', Roboto, Arial, sans-serif", lw: 800, arabic: "'Segoe UI', Tahoma, sans-serif", aw: 700, ls: 1, as: 1.08 },
  POSTER: { label: 'Plakat', latin: "'Anton', Impact, sans-serif", lw: 400, arabic: "'Lalezar', sans-serif", aw: 400, ls: 1.12, as: 1.12 },
  ELEGANT: { label: 'Elegant', latin: "'DM Serif Display', Georgia, serif", lw: 400, arabic: "'Amiri', serif", aw: 700, ls: 1.06, as: 1.1 },
  HAND: { label: 'Handschrift', latin: "'Pacifico', cursive", lw: 400, arabic: "'Aref Ruqaa', serif", aw: 700, ls: 0.95, as: 1.15 },
  MARKER: { label: 'Marker', latin: "'Permanent Marker', cursive", lw: 400, arabic: "'Rakkas', serif", aw: 400, ls: 1, as: 1.08 },
};

// own font for Arabic / Persian lines (AUTO = the partner of the chosen font)
export const AR_FONTS = {
  AUTO: { label: 'Passend' },
  AMIRI: { label: 'Amiri', arabic: "'Amiri', serif", aw: 700, as: 1.1 },
  RUQAA: { label: 'Ruqaa', arabic: "'Aref Ruqaa', serif", aw: 700, as: 1.15 },
  LALEZAR: { label: 'Lalezar', arabic: "'Lalezar', sans-serif", aw: 400, as: 1.12 },
  RAKKAS: { label: 'Rakkas', arabic: "'Rakkas', serif", aw: 400, as: 1.08 },
};
export function fontSpec(font, ar) {
  const f = FONTS[font] || FONTS.CLASSIC, a = AR_FONTS[ar];
  return a && a.arabic ? { ...f, arabic: a.arabic, aw: a.aw, as: a.as } : f;
}

const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const backOut = (t) => { const x = t - 1; return 1 + 2.4 * x * x * x + 1.4 * x * x; };
function bounceOut(t) {
  const n = 7.5625, d = 2.75;
  if (t < 1 / d) return n * t * t;
  if (t < 2 / d) { const x = t - 1.5 / d; return n * x * x + 0.75; }
  if (t < 2.5 / d) { const x = t - 2.25 / d; return n * x * x + 0.9375; }
  const x = t - 2.625 / d; return n * x * x + 0.984375;
}
const wordIn = (p, from, to, share = 0.6, lead = 0.02) => clamp((p - from + lead) / ((to - from) * share + lead), 0, 1);
function spans(words) {
  const w = words.map((s) => s.length + 1), total = Math.max(1, w.reduce((a, b) => a + b, 0));
  let acc = 0;
  return w.map((x) => { const f = acc / total; acc += x; return [f, acc / total]; });
}
const lineProgress = (pos, start, end) => clamp((pos - start) / Math.max(1, (end - start) * 0.92), 0, 1);
const GLYPHS = 'ABCDEFGHJKLMNPQRSTUVWXYZ0123456789#%&*+=?!<>/\\@$';
const h = (tag, cls, text) => { const e = document.createElement(tag); if (cls) e.className = cls; if (text != null) e.textContent = text; return e; };

export class LyricsView {
  constructor(root, onSearch) {
    this.root = root;
    this.onSearch = onSearch;
    this.state = { kind: 'idle' };
    this.mode = 'LIST';
    this.idx = -2;
    this.cur = null;       // current line element + its per-frame updater
    this.look = null;
    root.classList.add('lyrics');
  }

  setState(st) { this.state = st || { kind: 'idle' }; this.idx = -2; this.rebuild(); }
  setLook(look, mode, sizePx, fill) {
    const key = JSON.stringify([look.a, look.b, look.base, look.font, look.ar, look.depth, mode, Math.round(sizePx), fill, look.align]);
    if (key === this.lookKey) return;
    this.lookKey = key; this.look = look; this.mode = mode; this.size = sizePx; this.fill = fill;
    this.idx = -2; this.rebuild();
  }

  fontFor(text) {
    const f = fontSpec(this.look.font, this.look.ar), rtl = isRtl(text);
    return { family: rtl ? f.arabic : f.latin, weight: rtl ? f.aw : f.lw, scale: rtl ? f.as : f.ls, rtl };
  }
  styleText(el, text, k = 1) {
    const f = this.fontFor(text);
    el.style.fontFamily = f.family; el.style.fontWeight = f.weight; el.style.fontSize = (this.size * k * f.scale) + 'px';
    el.dir = f.rtl ? 'rtl' : 'ltr';
    return f;
  }

  rebuild() {
    const r = this.root;
    r.innerHTML = '';
    r.dataset.mode = this.mode;
    this.cur = null; this.listEls = null; this.collage = null;
    if (!this.look) return;
    const st = this.state;
    r.style.setProperty('--base', css(this.look.base));
    r.style.setProperty('--dim', css(this.look.base, 0.38));
    r.style.setProperty('--a', css(this.look.a));
    r.style.setProperty('--b', css(this.look.b));
    if (st.kind === 'loading') return this.msg('Lyrics werden gesucht …');
    if (st.kind === 'none') return this.msg('Keine Lyrics gefunden', true);
    if (st.kind === 'offline') return this.msg('Keine Internetverbindung – Lyrics kommen, sobald du online bist', true);
    if (st.kind === 'instrumental') return this.msg('♪  Instrumental  ♪');
    if (st.kind === 'idle') return;
    if (st.kind === 'plain') {
      const box = h('div', 'plain');
      st.lines.forEach((l) => { const e = h('div', 'pl', l || ' '); this.styleText(e, l, 0.62); box.appendChild(e); });
      r.appendChild(box); this.plainBox = box;
      return;
    }
    if (this.mode === 'LIST') {
      const box = h('div', 'list');
      this.listEls = st.lines.map((l) => {
        const e = h('div', 'll');
        const t = l.text || '♪';
        const fs = this.styleText(e, t, 0.62);
        // Arabic letters reach far up and down: a bit more room between wrapped lines
        if (fs.rtl) e.style.lineHeight = '1.4';
        const dim = h('span', 'dimtxt', t), fill = h('span', 'filltxt', t);
        e.append(dim, fill);
        box.appendChild(e);
        return e;
      });
      r.appendChild(box); this.listBox = box;
      return;
    }
    if (this.mode === 'COLLAGE') { this.collage = h('div', 'collage'); r.appendChild(this.collage); this.stickers = new Map(); return; }
    this.stage = h('div', 'stage'); this.next = h('div', 'next');
    r.append(this.stage, this.next);
  }

  msg(text, search) {
    const m = h('div', 'msg');
    m.appendChild(h('div', '', text));
    if (search && this.onSearch) { const b = h('button', 'pill small', 'Lyrics selbst suchen'); b.onclick = (e) => { e.stopPropagation(); this.onSearch(); }; m.appendChild(b); }
    this.root.appendChild(m);
  }

  update(pos, dur, now) {
    const st = this.state;
    if (st.kind === 'plain' && this.plainBox) {
      const p = dur > 0 ? clamp(pos / dur, 0, 1) : 0;
      const max = this.plainBox.scrollHeight - this.root.clientHeight;
      this.plainBox.style.transform = `translateY(${-Math.max(0, max) * p}px)`;
      return;
    }
    if (st.kind !== 'synced') return;
    const lines = st.lines;
    let idx = -1;
    for (let i = 0; i < lines.length; i++) { if (lines[i].t <= pos + 250) idx = i; else break; }
    const start = idx >= 0 ? lines[idx].t : 0, end = lines[idx + 1]?.t ?? start + 4000;
    if (this.listEls) return this.updateList(idx, pos, start, end);
    if (this.collage) return this.updateCollage(idx, pos, now);
    if (idx !== this.idx) { this.showLine(idx); this.idx = idx; }
    if (this.cur?.update) this.cur.update(lineProgress(pos, start, end), pos, start, end, now);
  }

  updateList(idx, pos, start, end) {
    const els = this.listEls;
    if (idx !== this.idx) {
      els.forEach((e, i) => e.classList.toggle('on', i === idx));
      els.forEach((e, i) => e.classList.toggle('past', i < idx));
      // depth of field: the further from the sung line, the softer
      const depth = this.look.depth;
      els.forEach((e, i) => { const d = Math.abs(i - idx); e.style.filter = !depth || i === idx ? '' : `blur(${d === 1 ? 1 : d === 2 ? 1.8 : 2.6}px)`; });
      this.idx = idx;
    }
    const e = els[Math.max(0, idx)];
    if (e) {
      const p = idx < 0 ? 0 : lineProgress(pos, start, end);
      const fill = e.lastChild;
      const rtl = e.dir === 'rtl';
      fill.style.clipPath = rtl ? `inset(0 0 0 ${(1 - p) * 100}%)` : `inset(0 ${(1 - p) * 100}% 0 0)`;
      const target = this.root.clientHeight * 0.42 - (e.offsetTop + e.offsetHeight / 2);
      this.listY = this.listY == null ? target : this.listY + (target - this.listY) * 0.12;
      this.listBox.style.transform = `translateY(${this.listY}px)`;
    }
  }

  showLine(idx) {
    const lines = this.state.lines, mode = this.mode;
    // old line leaves in the style's own way
    if (this.cur?.el) {
      const old = this.cur.el;
      old.classList.add('out', 'out-' + mode);
      setTimeout(() => old.remove(), 800);
    }
    const el = h('div', 'line in in-' + mode);
    this.stage.appendChild(el);
    const next = lines[idx + 1]?.text;
    this.next.textContent = '';
    if (next && next.trim()) { const n = h('div', 'nextin', next); this.styleText(n, next, 0.5); this.next.appendChild(n); }
    if (idx < 0) { el.textContent = '♪'; el.style.fontSize = this.size + 'px'; el.style.color = 'var(--dim)'; this.cur = { el }; return; }
    const text = lines[idx].text.trim() || '♪ ♪ ♪';
    const f = this.styleText(el, text);
    const words = text.split(/\s+/).filter(Boolean), sp = spans(words);
    const tint = (wi) => css(mix(this.look.a, this.look.b, words.length > 1 ? wi / (words.length - 1) : 0));
    const builders = {
      FOCUS: () => this.wordLine(el, words, sp, tint),
      POP: () => this.popLine(el, words, sp, tint),
      WAVE: () => (f.rtl ? this.wordLine(el, words, sp, tint) : this.waveLine(el, words, sp)),
      STORY: () => this.storyLine(el, words, sp, idx),
      TYPE: () => this.typeLine(el, text),
      KARAOKE: () => this.karaokeLine(el, words, sp, tint, f.rtl),
      KINO: () => this.kinoLine(el, words, sp, tint),
      FALL: () => this.fallLine(el, words, sp, tint, idx),
      DECODE: () => this.decodeLine(el, words, sp, tint, f.rtl),
    };
    this.cur = { el, update: (builders[mode] || builders.FOCUS)() };
  }

  // ---- the styles ----

  wordLine(el, words, sp, tint) {
    const clean = this.fill !== 'SOFT';
    const ws = words.map((w, i) => {
      const s = h('span', 'w');
      if (clean) { s.append(h('span', 'wd', w)); const f = h('span', 'wf', w); f.style.color = css(this.look.a); f.style.textShadow = `0 0 12px ${css(this.look.a, 0.3)}`; s.append(f); }
      else { s.textContent = w; s.style.color = tint(i); s.style.textShadow = `0 0 26px ${tint(i).replace(/[\d.]+\)$/, '0.55)')}`; }
      el.appendChild(s); return s;
    });
    return (p) => ws.forEach((s, i) => {
      const [from, to] = sp[i];
      const w = clamp((p - from + 0.05) / (to - from + 0.05), 0, 1), e = 1 - Math.pow(1 - w, 3);
      s.style.transform = `translateY(${(1 - e) * 14}px) scale(${0.92 + 0.08 * e})`;
      if (clean) s.lastChild.style.opacity = e; else s.style.opacity = 0.22 + 0.78 * e;
    });
  }

  popLine(el, words, sp, tint) {
    const ws = words.map((w, i) => { const s = h('span', 'w', w); s.style.color = tint(i); s.style.textShadow = `0 0 22px ${tint(i).replace(/[\d.]+\)$/, '0.45)')}`; el.appendChild(s); return s; });
    return (p) => ws.forEach((s, i) => {
      const [from, to] = sp[i];
      const e = clamp((p - from + 0.02) / ((to - from) * 0.6 + 0.02), 0, 1);
      const sc = e <= 0 ? 0 : backOut(e), tilt = i % 2 === 0 ? -14 : 11;
      s.style.transform = `translateY(${(1 - e) * 18}px) rotate(${(1 - e) * tilt}deg) scale(${sc})`;
      s.style.opacity = clamp(e * 2.5, 0, 1);
    });
  }

  waveLine(el, words, sp) {
    const letters = Math.max(1, words.reduce((a, w) => a + w.length, 0));
    const c3 = { ...this.look.b };
    const cs = [];
    let li = 0;
    words.forEach((w, wi) => {
      const ws = h('span', 'w');
      [...w].forEach((ch, ci) => {
        const u = li++ / letters;
        const col = u < 0.5 ? mix(this.look.a, this.look.b, u * 2) : mix(this.look.b, c3, (u - 0.5) * 2);
        const s = h('span', 'ch'); s.append(h('span', 'wd', ch)); const f = h('span', 'wf', ch);
        f.style.color = css(col); f.style.textShadow = `0 0 18px ${css(col, 0.5)}`; s.append(f);
        const [from, to] = sp[wi];
        cs.push([s, f, from + (to - from) * ci / w.length, from + (to - from) * (ci + 1) / w.length]);
        ws.appendChild(s);
      });
      el.appendChild(ws);
    });
    return (p) => cs.forEach(([s, f, cf, ct]) => {
      f.style.opacity = clamp((p - cf) / Math.max(0.004, ct - cf), 0, 1);
      const hop = clamp((p - cf) / Math.max(0.01, (ct - cf) * 3), 0, 1), k = Math.sin(hop * Math.PI);
      s.style.transform = `translateY(${-k * 12}px) scale(${1 + 0.12 * k})`;
    });
  }

  storyLine(el, words, sp, lineIndex) {
    el.classList.add('story');
    el.style.transform = `rotate(${lineIndex % 2 === 0 ? -2.5 : 2}deg)`;
    el.style.fontSize = (parseFloat(el.style.fontSize) * 0.82) + 'px';
    const ws = words.map((w, i) => {
      const box = i % 3 === 1 ? this.look.b : this.look.a;
      const s = h('span', 'w box', w);
      s.style.background = css(box); s.style.color = luminance(box) > 0.55 ? '#141414' : '#fff';
      el.appendChild(s); return s;
    });
    return (p) => ws.forEach((s, i) => {
      const [from, to] = sp[i];
      const e = clamp((p - from + 0.03) / ((to - from) * 0.5 + 0.03), 0, 1);
      const sc = e <= 0 ? 0.001 : 0.55 + 0.45 * backOut(e), wob = (((i * 37 + lineIndex * 11) % 7) - 3) * 0.9;
      s.style.transform = `translateY(${(1 - e) * 26}px) rotate(${wob * (1 - e * 0.6)}deg) scale(${sc})`;
      s.style.opacity = clamp(e * 3, 0, 1);
      s.style.boxShadow = `0 ${6 * e}px ${14 * e}px rgba(0,0,0,${0.3 * e})`;
    });
  }

  typeLine(el, text) {
    el.classList.add('type');
    el.style.fontSize = (parseFloat(el.style.fontSize) * 0.9) + 'px';
    const shown = h('span', 'typed'), rest = h('span', 'rest'), caret = h('span', 'caret');
    shown.style.color = css(this.look.a); shown.style.textShadow = `0 0 16px ${css(this.look.a, 0.35)}`;
    caret.style.background = css(this.look.b);
    el.append(shown, caret, rest);
    let lastN = -1;
    return (p, pos, start, end, now) => {
      const q = clamp((pos - start) / Math.max(1, (end - start) * 0.75), 0, 1);
      const n = Math.floor(q * text.length);
      if (n !== lastN) { shown.textContent = text.slice(0, n); rest.textContent = text.slice(n); lastN = n; }
      caret.style.opacity = n < text.length || Math.floor(now / 480) % 2 === 0 ? 1 : 0;
    };
  }

  karaokeLine(el, words, sp, tint, rtl) {
    const ws = words.map((w, i) => {
      const s = h('span', 'w'); s.append(h('span', 'wd k', w));
      const f = h('span', 'wf', w); f.style.color = tint(i); f.style.textShadow = `0 0 18px ${tint(i).replace(/[\d.]+\)$/, '0.5)')}`; f.style.opacity = 1;
      s.append(f); el.appendChild(s); return s;
    });
    return (p) => ws.forEach((s, i) => {
      const [from, to] = sp[i];
      const e = clamp((p - from) / Math.max(0.01, to - from), 0, 1), active = e > 0 && e < 1 ? 1 : 0;
      s.style.transform = `translateY(${-5 * active}px) scale(${1 + 0.05 * active})`;
      s.lastChild.style.clipPath = rtl ? `inset(0 0 0 ${(1 - e) * 100}%)` : `inset(0 ${(1 - e) * 100}% 0 0)`;
    });
  }

  kinoLine(el, words, sp, tint) {
    const ws = words.map((w, i) => { const s = h('span', 'w', w); s.style.color = tint(i); s.style.textShadow = `0 0 24px ${tint(i).replace(/[\d.]+\)$/, '0.5)')}`; s.style.letterSpacing = '0.04em'; el.appendChild(s); return s; });
    return (p) => ws.forEach((s, i) => {
      const [from, to] = sp[i];
      const e = wordIn(p, from, to, 0.7), k = (1 - e) * (1 - e);
      s.style.transform = `translateY(${-k * 30}px) scale(${1 + 2.2 * k})`;
      s.style.opacity = e;
      s.style.filter = k > 0.01 ? `blur(${18 * k}px)` : 'none';
    });
  }

  fallLine(el, words, sp, tint, lineIndex) {
    const ws = words.map((w, i) => { const s = h('span', 'w', w); s.style.color = tint(i); s.style.textShadow = '0 6px 10px rgba(0,0,0,0.35)'; el.appendChild(s); return s; });
    const drop = Math.max(160, this.root.clientHeight * 0.35);
    return (p) => ws.forEach((s, i) => {
      const [from, to] = sp[i];
      const e = wordIn(p, from, to, 0.9, 0.04), land = bounceOut(e), tilt = ((i + lineIndex) * 53) % 9 - 4;
      s.style.transform = `translateY(${-(1 - land) * drop}px) rotate(${tilt * (0.4 + 0.6 * (1 - e))}deg)`;
      s.style.opacity = e <= 0 ? 0 : 1;
    });
  }

  decodeLine(el, words, sp, tint, rtl) {
    el.classList.add('decode');
    const items = [];
    words.forEach((w, wi) => {
      const ws = h('span', 'w'); el.appendChild(ws);
      if (rtl) { const s = h('span', 'dc', w); ws.appendChild(s); items.push({ s, word: true, at: sp[wi][0] + (sp[wi][1] - sp[wi][0]) * 0.3, ch: w, wi, tint: tint(wi) }); return; }
      [...w].forEach((ch, ci) => {
        const s = h('span', 'dc', ch); ws.appendChild(s);
        items.push({ s, at: sp[wi][0] + (sp[wi][1] - sp[wi][0]) * ci / w.length, from: sp[wi][0], ch, ci, wi, tint: tint(wi) });
      });
    });
    return (p, pos, start, end, now) => {
      const tick = Math.floor(now / 70);
      items.forEach((it) => {
        const done = p >= it.at, near = !done && (it.word || p >= it.from - 0.25);
        const sh = it.word ? (done ? 0 : (((tick + it.wi * 3) % 5) - 2) * 2) : 0;
        if (!it.word) it.s.textContent = done || !/[\p{L}\p{N}]/u.test(it.ch) ? it.ch : GLYPHS[(tick * 7 + it.ci * 13 + it.wi * 31) % GLYPHS.length];
        it.s.style.color = done ? it.tint : css(this.look.base, near ? (it.word ? ((tick + it.wi) % 3 === 0 ? 0.15 : 0.3) : 0.75) : 0.2);
        it.s.style.textShadow = done ? `0 0 16px ${it.tint.replace(/[\d.]+\)$/, '0.5)')}` : near ? '3px 0 rgba(255,59,107,0.5), -3px 0 rgba(59,231,255,0.5)' : 'none';
        it.s.style.transform = `translateX(${sh}px)`;
      });
    };
  }

  updateCollage(idx, pos, now) {
    const lines = this.state.lines, W = this.root.clientWidth, H = this.root.clientHeight;
    const spots = [[0.04, 0.06], [0.46, 0.42], [0.08, 0.58], [0.44, 0.04], [0.24, 0.3], [0.48, 0.62], [0.02, 0.34], [0.3, 0]];
    const want = [];
    for (let li = Math.max(0, idx - 3); li <= idx; li++) if (li >= 0 && lines[li].text.trim()) want.push(li);
    for (const [li, s] of this.stickers) if (!want.includes(li)) { s.remove(); this.stickers.delete(li); }
    want.forEach((li) => {
      let s = this.stickers.get(li);
      const age = idx - li;
      if (!s) {
        const text = lines[li].text, seed = Math.imul(li, 2654435761) >>> 0;
        const big = (seed >>> 11) % 3 === 0, boxed = (seed >>> 13) % 2 === 0;
        const bg = (seed >>> 5) % 2 === 0 ? this.look.a : this.look.b;
        s = h('div', 'sticker' + (boxed ? ' boxed' : ''), text);
        this.styleText(s, text, big ? 0.95 : 0.66);
        const spot = spots[(li * 3) % spots.length];
        s.style.left = spot[0] * W + 'px'; s.style.top = spot[1] * H + 'px'; s.style.maxWidth = W * 0.5 + 'px';
        if (boxed) { s.style.background = css(bg); s.style.color = luminance(bg) > 0.55 ? '#141414' : '#fff'; }
        else { s.style.color = css(bg); s.style.textShadow = `0 0 20px ${css(bg, 0.5)}`; }
        s.dataset.tilt = (((seed >>> 3) % 15) - 7);
        s.dataset.born = age === 0 ? now : now - 5000;
        this.collage.appendChild(s); this.stickers.set(li, s);
      }
      const t = clamp((now - +s.dataset.born) / 600, 0, 1);
      // spring: overshoot and settle
      const e = t >= 1 ? 1 : 1 - Math.exp(-6 * t) * Math.cos(9 * t);
      const sc = (2.1 - 1.1 * e) * (age === 0 ? 1 : 0.9), fade = [1, 0.42, 0.26, 0.14][Math.min(3, age)];
      s.style.transform = `rotate(${s.dataset.tilt * (2 - e)}deg) scale(${sc})`;
      s.style.opacity = clamp(t * 2, 0, 1) * fade;
    });
    if (!want.length && !this.collage.firstChild) { const n = h('div', 'msg', '♪'); this.collage.appendChild(n); }
  }
}
