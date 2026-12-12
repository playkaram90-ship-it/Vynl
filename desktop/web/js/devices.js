// "Geräte": every Vinyla in the Wi-Fi (phone, tablet, TV, other PCs). Click = connect (it glows), then a small
// remote for it: cover (drag it sideways = next / back), pause, seek, send the style once or live, and
// "Musik überall" - the other device's song shows (and is controlled) here. The Windows part is DeviceLink.cs.
import * as St from './store.js';
import { send, onMessage } from './bridge.js';

const h = (tag, cls, text) => { const e = document.createElement(tag); if (cls) e.className = cls; if (text != null) e.textContent = text; return e; };
const KIND = {
  phone: { label: 'Handy', color: '#0A84FF', icon: 'M7 2h10a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2zm0 3v13h10V5zm4 14.5h2v1h-2z' },
  tablet: { label: 'Tablet', color: '#5E5CE6', icon: 'M5 2h14a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2zm0 3v13h14V5zm6 14.5h2v1h-2z' },
  tv: { label: 'Fernseher', color: '#BF5AF2', icon: 'M3 5h18a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1h-6v2h2v1H7v-1h2v-2H3a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1zm1 2v9h16V7z' },
  pc: { label: 'PC', color: '#40C8E0', icon: 'M4 5h16a1 1 0 0 1 1 1v10H3V6a1 1 0 0 1 1-1zm1 2v7h14V7zM1 17h22v1.5a1.5 1.5 0 0 1-1.5 1.5h-19A1.5 1.5 0 0 1 1 18.5z' },
};
const ico = (d, size = 20) => `<svg viewBox="0 0 24 24" width="${size}" height="${size}"><path fill="currentColor" d="${d}"/></svg>`;
const P = {
  prev: 'M6 6h2v12H6zm3.5 6 8.5 6V6z', next: 'M16 6h2v12h-2zM6 18l8.5-6L6 6z', play: 'M8 5v14l11-7z', pause: 'M6 5h4v14H6zm8 0h4v14h-4z',
  back: 'M12.5 3a9 9 0 1 1-8.5 12h2.1a7 7 0 1 0 1.9-7.4L11 10.5H3.5V3l2.9 2.9A9 9 0 0 1 12.5 3z',
  fwd: 'M11.5 3a9 9 0 1 0 8.5 12h-2.1a7 7 0 1 1-1.9-7.4L13 10.5h7.5V3l-2.9 2.9A9 9 0 0 0 11.5 3z',
  check: 'M12 2a10 10 0 1 1 0 20 10 10 0 0 1 0-20zm-1.2 13.6 6.4-6.4-1.4-1.4-5 5-2.4-2.4-1.4 1.4z',
  wifi: 'M12 18.5a1.75 1.75 0 1 1 0 3.5 1.75 1.75 0 0 1 0-3.5zM12 13c2 0 3.8.8 5.1 2.1l-1.5 1.5A5.1 5.1 0 0 0 12 15.1a5.1 5.1 0 0 0-3.6 1.5l-1.5-1.5A7.2 7.2 0 0 1 12 13zm0-4.5c3.2 0 6.1 1.3 8.2 3.4l-1.5 1.5A9.5 9.5 0 0 0 12 10.6a9.5 9.5 0 0 0-6.7 2.8l-1.5-1.5A11.6 11.6 0 0 1 12 8.5zM12 4c4.4 0 8.4 1.8 11.3 4.7l-1.5 1.5A14 14 0 0 0 12 6.1a14 14 0 0 0-9.8 4.1L.7 8.7A16.1 16.1 0 0 1 12 4z',
};
export const DEVICES_ICON = P.wifi;

export function initDevices(app) {
  const S = app.S;
  let dlg = null;
  let list = [], chosen = null, follow = false, me = { name: 'PC', kind: 'pc' };
  let state = null, art = null, stateAt = 0;
  let live = localStorage.getItem('vinyla.linkLive') === '1';
  let sentNote = '', glowName = null;
  let lastPics = null;

  onMessage((m) => {
    switch (m.type) {
      case 'link.devices': list = m.list || []; chosen = m.chosen ?? null; follow = !!m.follow; me = m.me || me; render(); break;
      case 'link.state': state = m.state; art = m.art || null; stateAt = performance.now(); render(); break;
      case 'link.sent': if (m.what === 'look') { sentNote = m.ok ? '✓ gesendet' : 'nicht erreicht'; render(); } break;
      case 'link.look': applyCode(m); break;
      case 'link.greet': greet(m.name, m.kind); break;
      case 'link.cmd': if (m.c === 'lyrics') app.set('lyrics', !S.lyrics); break;
    }
  });

  async function applyCode(m) {
    const ok = await app.applyLookCode?.(m.code);
    if (ok && m.toast) app.toast(`Stil von ${m.from || 'einem Gerät'} übernommen ✓`);
  }

  // ---------- a device connected: soft light along the edges + a pill ----------
  function greet(name, kind) {
    const k = KIND[kind] || KIND.phone;
    document.querySelector('.link-glow')?.remove();
    const g = h('div', 'link-glow'); g.style.setProperty('--gc', k.color);
    const pill = h('div', 'pill'); pill.innerHTML = `<span style="color:${k.color}">${ico(k.icon, 18)}</span>`;
    pill.append(h('span', '', `${name} ist verbunden`));
    g.append(pill); document.body.append(g);
    setTimeout(() => g.remove(), 3200);
  }

  // ---------- style: once or live ----------
  async function sendStyle(toast) {
    const look = St.snapshot(S, app.design(), 'Vom PC');
    const d = look.design ? `${look.design.id}|${look.design.image}|${look.design.drawing}` : null;
    const pics = d != null && d !== lastPics;
    const code = await St.encodeLook(look, pics);
    lastPics = d;
    send('link.send', { msg: { type: 'look', code, pics, toast } });
  }
  let liveTimer = 0;
  app.onSettings = () => {
    if (!live || !chosen) return;
    clearTimeout(liveTimer); liveTimer = setTimeout(() => sendStyle(false), 800);
  };
  const cmd = (c, by = 0) => send('link.send', { msg: { type: 'cmd', c, by } });

  // ---------- the window ----------
  function open() {
    if (dlg) return;
    dlg = h('div', 'dlg show devices');
    dlg.onclick = (e) => { if (e.target === dlg) close(); };
    document.body.append(dlg);
    send('link.open');
    render();
  }
  function close() { dlg?.remove(); dlg = null; send('link.close'); }

  const target = () => list.find((d) => d.name === chosen) || list.find((d) => d.kind === 'tv') || null;
  const fmt = (ms) => { const s = Math.max(0, Math.floor(ms / 1000)); return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`; };
  const posNow = () => {
    if (!state) return 0;
    const p = (state.pos || 0) + (state.playing ? performance.now() - stateAt : 0);
    return state.dur > 0 ? Math.min(p, state.dur) : p;
  };

  function row(icon, color, title, sub, trail, onClick, cls = '') {
    const r = h('button', 'dv-row ' + cls);
    const b = h('span', 'badge'); b.style.background = `linear-gradient(${color}, ${color}cc)`; b.innerHTML = ico(icon, 19);
    const t = h('span', 'tx'); t.append(h('b', '', title)); if (sub) t.append(h('small', '', sub));
    r.append(b, t);
    if (trail) r.append(trail);
    if (onClick) r.onclick = onClick; else r.tabIndex = -1;
    return r;
  }
  function toggle(on, onChange) {
    const s = h('span', 'sw' + (on ? ' on' : ''));
    s.onclick = (e) => { e.stopPropagation(); onChange(!on); };
    return s;
  }
  function group(head, foot, ...rows) {
    const g = h('div', 'dv-group');
    if (head) g.append(h('div', 'gh', head));
    const c = h('div', 'gc'); rows.filter(Boolean).forEach((r) => c.append(r)); g.append(c);
    if (foot) g.append(h('div', 'gf', foot));
    return g;
  }

  function render() {
    if (!dlg) return;
    const keep = document.activeElement?.dataset?.f;
    const t = target();
    const card = h('div', 'card dv');
    const head = h('div', 'dv-head');
    const hi = h('span', 'hic' + (list.length ? '' : ' radar')); hi.innerHTML = ico(P.wifi, 20);
    const ht = h('div'); ht.append(h('h3', '', 'Geräte'), h('small', '', 'Handy, Tablet, Fernseher und PC im selben WLAN'));
    const x = h('button', 'x', '✕'); x.title = 'Schließen (Esc)'; x.onclick = close;
    head.append(hi, ht, x);
    card.append(head);

    const cols = h('div', 'dv-cols');
    const left = h('div', 'dv-col'), right = h('div', 'dv-col');
    // list
    const rows = list.map((d) => {
      const k = KIND[d.kind] || KIND.tv;
      const on = t && d.name === t.name;
      const sub = k.label + (on && state?.title ? `  ${state.playing ? '▶' : '❚❚'} ${state.title}` : '');
      const r = row(k.icon, k.color, d.label, sub, on ? h('span', 'ok') : null, () => { glowName = d.name; send('link.choose', { name: d.name }); chosen = d.name; state = null; art = null; render(); });
      if (on) r.querySelector('.ok').innerHTML = ico(P.check, 24);
      r.dataset.f = 'd:' + d.name;
      if (glowName === d.name) { r.classList.add('glow'); r.style.setProperty('--gc', k.color); setTimeout(() => { glowName = null; }, 50); }
      return r;
    });
    if (!rows.length) {
      const s = h('div', 'dv-search'); s.append(h('span', 'spin'), h('span', '', 'Suche Vinyla im WLAN … Andere Geräte an, Vinyla dort einmal geöffnet und alle im selben WLAN?'));
      rows.push(s);
    }
    left.append(group('Im WLAN gefunden', `Dieser PC: ${me.name}. Windows fragt beim ersten Mal, ob Vinyla ins Heimnetz darf – bitte „Zulassen“.`, ...rows));

    if (t) {
      const k = KIND[t.kind] || KIND.tv;
      // remote
      const rc = h('div', 'dv-remote');
      const top = h('div', 'rtop');
      const cover = h('div', 'cover');
      cover.style.background = `linear-gradient(135deg, ${k.color}, #1c1c1e)`;
      if (art) { const img = h('img'); img.src = art; cover.append(img); } else cover.innerHTML = `<span>${ico(k.icon, 34)}</span>`;
      const meta = h('div', 'meta');
      meta.append(h('b', '', state?.title || 'Dort läuft gerade nichts'), h('span', '', [state?.artist, state?.app].filter(Boolean).join(' · ') || k.label), h('small', '', '← Cover zur Seite ziehen = nächster Song →'));
      top.append(cover, meta);
      swipe(top, cover);
      const prog = h('div', 'prog'); const fill = h('div', 'fill'); prog.append(fill);
      const times = h('div', 'times'); const t0 = h('span'), t1 = h('span'); times.append(t0, t1);
      const tick = () => {
        const p = posNow(), d = state?.dur || 0;
        fill.style.width = (d > 0 ? (p / d) * 100 : 0) + '%';
        t0.textContent = fmt(p); t1.textContent = d > 0 ? '-' + fmt(d - p) : '';
      };
      tick(); rc._tick = tick;
      prog.onclick = (e) => { if (!state?.dur) return; const r = prog.getBoundingClientRect(); send('link.send', { msg: { type: 'cmd', c: 'seekTo', ms: Math.round(((e.clientX - r.left) / r.width) * state.dur) } }); };
      const keys = h('div', 'keys');
      const key = (d, tip, fn, big, f) => { const b = h('button', 'rk' + (big ? ' big' : '')); b.innerHTML = ico(d, big ? 30 : 22); b.title = tip; b.onclick = fn; b.dataset.f = f; keys.append(b); };
      key(P.back, '10 s zurück', () => cmd('seek', -10000), false, 'k:b');
      key(P.prev, 'Zurück', () => cmd('previous'), false, 'k:p');
      key(state?.playing ? P.pause : P.play, 'Play / Pause', () => { cmd('playPause'); if (state) { state.pos = posNow(); stateAt = performance.now(); state.playing = !state.playing; render(); } }, true, 'k:t');
      key(P.next, 'Weiter', () => cmd('next'), false, 'k:n');
      key(P.fwd, '10 s vor', () => cmd('seek', 10000), false, 'k:f');
      rc.append(top, prog, times, keys);
      right.append(group(`Fernbedienung · ${t.label}`, null, rc));

      const sendRow = row('M2 21 23 12 2 3v7l15 2-15 2z', '#FF375F', 'Meinen Stil jetzt senden', null, sentNote ? h('span', 'val', sentNote) : null, () => { sentNote = '…'; render(); sendStyle(true); });
      sendRow.dataset.f = 's:send';
      const liveRow = row('M12 3a9 9 0 0 0 0 18c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61-.38-.99 0-.83.67-1.5 1.5-1.5H16a5 5 0 0 0 5-5c0-4.42-4.03-8-9-8zm-5.5 9a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3zm3-4a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3zm5 0a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3zm3 4a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3z', '#FF9F0A',
        'Stil live mitschicken', null, toggle(live, (v) => setLive(v)), () => setLive(!live));
      liveRow.dataset.f = 's:live';
      right.append(group('Stil', `Live: Was du hier im Studio änderst, ändert sich sofort auch auf „${t.label}“.`, sendRow, liveRow));
      const fRow = row('M12 4V1L8 5l4 4V6a6 6 0 0 1 6 6c0 1-.25 2-.7 2.8l1.46 1.46A8 8 0 0 0 12 4zm0 14a6 6 0 0 1-6-6c0-1 .25-2 .7-2.8L5.24 7.74A8 8 0 0 0 12 20v3l4-4-4-4z', '#34C759',
        `Song von „${t.label}“ hier zeigen`, null, toggle(follow, (v) => setFollow(v)), () => setFollow(!follow));
      fRow.dataset.f = 's:follow';
      right.append(group('Musik überall', `Zeigt hier denselben Song wie auf „${t.label}“ – Pause, Weiter und Spulen steuern dann dort.`, fRow));
      if (t.kind === 'tv') right.append(group('Fernseher', null,
        row('M12 5c5 0 9 4.5 10 7-1 2.5-5 7-10 7S3 14.5 2 12c1-2.5 5-7 10-7zm0 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8z', '#BF5AF2', 'Vinyla am TV zeigen', 'Auch über YouTube', null, () => cmd('show')),
        row('M2 4.3 3.3 3 21 20.7 19.7 22l-3.3-3.3A11 11 0 0 1 12 19c-5 0-9-4.5-10-7a13 13 0 0 1 3.7-4.9zM12 5c5 0 9 4.5 10 7a12.6 12.6 0 0 1-2.6 3.8L16 12.4A4 4 0 0 0 11.6 8L9.4 5.6A10 10 0 0 1 12 5z', '#8E8E93', 'Ausblenden', null, null, () => cmd('hide'))));
    }
    cols.append(left, right);
    card.append(cols);
    dlg.replaceChildren(card);
    if (keep) dlg.querySelector(`[data-f="${CSS.escape(keep)}"]`)?.focus();
  }

  function setLive(v) { live = v; localStorage.setItem('vinyla.linkLive', v ? '1' : '0'); if (v) sendStyle(true); render(); }
  function setFollow(v) { follow = v; send('link.follow', { on: v }); render(); }

  // drag the song sideways: left = next, right = back (like swiping on the phone)
  function swipe(area, cover) {
    let x0 = null, dx = 0;
    area.addEventListener('pointerdown', (e) => { x0 = e.clientX; dx = 0; area.setPointerCapture(e.pointerId); cover.style.transition = 'none'; });
    area.addEventListener('pointermove', (e) => {
      if (x0 == null) return;
      dx = Math.max(-160, Math.min(160, e.clientX - x0));
      cover.style.transform = `translateX(${dx * 0.6}px) rotate(${dx / 30}deg)`;
    });
    const end = () => {
      if (x0 == null) return;
      x0 = null;
      if (Math.abs(dx) > 70) cmd(dx < 0 ? 'next' : 'previous');
      cover.style.transition = 'transform .45s cubic-bezier(.2,1.4,.4,1)'; cover.style.transform = '';
    };
    area.addEventListener('pointerup', end); area.addEventListener('pointercancel', end);
  }

  // progress keeps moving while it plays
  setInterval(() => { if (dlg) dlg.querySelector('.dv-remote')?._tick?.(); }, 500);

  addEventListener('keydown', (e) => {
    if (!dlg) return;
    if (e.key === 'Escape') { close(); e.preventDefault(); e.stopImmediatePropagation(); }
  }, true);

  return { open, close, isOpen: () => !!dlg, toggle: () => (dlg ? close() : open()) };
}
