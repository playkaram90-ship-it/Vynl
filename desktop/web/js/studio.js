// The studio (side panel): records, background, lyrics, clock, light, layout, speed, looks, connection.
import * as C from './color.js';
import { PRESETS, FEATURED, STYLES, LABELS, FRAMES, ARM_NAMES, renderDisc, design as mkDesign, resolve } from './vinyl.js';
import { BG, renderBackdrop } from './backdrops.js';
import { MODES, MODE_INFO, FONTS, AR_FONTS } from './lyricsview.js';
import { CLOCK_FONTS, CLOCK_FX, CLOCK_POS, CLOCK_COLORS } from './clock.js';
import * as St from './store.js';
import * as Ly from './lyrics.js';
import { send } from './bridge.js';
import { VIBES, vibeOf, LIVING } from './vibes.js';

const TABS = [
  ['records', 'Platten'], ['bg', 'Hintergrund'], ['lyrics', 'Lyrics'], ['clock', 'Uhr'], ['light', 'Licht'],
  ['layout', 'Layout'], ['speed', 'Tempo'], ['looks', 'Looks'], ['pc', 'Verbindung'],
];

const h = (tag, cls, text) => { const e = document.createElement(tag); if (cls) e.className = cls; if (text != null) e.textContent = text; return e; };

export function initStudio(app) {
  const root = document.getElementById('studio');
  const S = app.S;
  let tab = localStorage.getItem('vinyla.tab') || 'records', open = false;
  root.innerHTML = `<header><h2>Studio</h2><button class="btn tip" data-s="1" data-tip="Alles neu">✨ Überrasch mich</button><button class="btn tip" data-s="2" data-tip="Neuer Look, Hintergrund bleibt">Bild bleibt</button><button class="x" title="Schließen (Esc)">✕</button></header><div class="tabs"></div><div class="body"></div>`;
  root.querySelector('.x').onclick = () => close();
  root.querySelector('[data-s="1"]').onclick = () => app.surprise(false);
  root.querySelector('[data-s="2"]').onclick = () => app.surprise(true);
  const tabsEl = root.querySelector('.tabs'), body = root.querySelector('.body');
  for (const [id, label] of TABS) {
    const b = h('button', 'tab', label); b.dataset.t = id;
    b.onclick = () => { tab = id; localStorage.setItem('vinyla.tab', id); render(true); };
    tabsEl.appendChild(b);
  }

  // ---------- small building blocks ----------
  const sec = (label, val) => { const s = h('div', 'sec'); const l = h('div', 'lab'); l.append(h('span', '', label)); if (val != null) l.append(h('span', 'val', val)); s.append(l); body.append(s); return s; };
  const hint = (s, text) => { const p = h('p', 'hint'); p.innerHTML = text; s.append(p); return p; };
  function chips(label, map, key, after) {
    const s = sec(label), c = h('div', 'chips');
    // '_songGrad': a yes/no setting shown as two chips
    const bool = key.startsWith('_'), k = bool ? key.slice(1) : key;
    for (const [v, name] of Object.entries(map)) {
      const val = bool ? v === 'true' : v;
      const b = h('button', 'chip' + (S[k] === val ? ' on' : ''), name);
      b.onclick = () => { app.set(k, val); after?.(val); };
      c.append(b);
    }
    s.append(c); return s;
  }
  function slider(label, key, min, max, step, show = (v) => Math.round(v * 100) + ' %') {
    const s = sec(label, show(S[key]));
    const i = h('input'); i.type = 'range'; i.min = min; i.max = max; i.step = step; i.value = S[key];
    i.oninput = () => { app.set(key, +i.value); s.querySelector('.val').textContent = show(+i.value); };
    s.append(i); return s;
  }
  function toggle(label, key, sub, parent = body) {
    const t = h('div', 'toggle' + (S[key] ? ' on' : ''));
    const l = h('div', '', label); if (sub) l.append(h('small', '', sub));
    t.append(l, h('div', 'sw'));
    t.onclick = () => app.set(key, !S[key]);
    parent.append(t); return t;
  }
  function colorPick(s, key) {
    const i = h('input'); i.type = 'color'; i.value = C.hex(C.fromInt(S[key]));
    i.onchange = () => app.set(key, C.toInt(C.fromHex(i.value)));
    s.querySelector('.chips')?.append(i) || s.append(i);
    return i;
  }
  const button = (parent, text, fn, cls = 'btn') => { const b = h('button', cls, text); b.onclick = fn; parent.append(b); return b; };

  // ---------- tabs ----------
  const tabs = {
    records() {
      const cur = app.design();
      const s = sec('Deine Platte');
      const grid = h('div', 'grid');
      const list = [...FEATURED.map((id) => PRESETS.find((p) => p.id === id)), ...PRESETS.filter((p) => !FEATURED.includes(p.id)), ...app.own];
      const t = app.track, [title, artist] = t ? Ly.clean(t.title, t.artist) : ['Vinyla', ''];
      for (const d of list) {
        const tile = h('div', 'tile' + (d.id === cur.id ? ' on' : ''));
        tile.title = d.name;
        const c = renderDisc(150, d, app.art, title, artist, app.assets);
        tile.append(c, h('span', '', d.name));
        tile.onclick = () => app.set('design', d.id);
        grid.append(tile);
      }
      s.append(grid);
      if (S.autoLook) hint(s, '<b>Jedes Lied eigener Look</b> ist an (Tab Licht) – die Platte wechselt dann mit jedem Song.');
      editor(cur);
    },
    bg() {
      const s = sec('Hintergrund');
      const grid = h('div', 'grid');
      for (const [mode, name] of Object.entries(BG)) {
        const tile = h('div', 'tile' + (S.bg === mode ? ' on' : ''));
        if ((mode === 'PHOTO' && !app.photo) || mode === 'VIDEO') {
          const ph = h('div', ''); ph.style.cssText = 'aspect-ratio:1;border-radius:10px;display:grid;place-items:center;background:rgba(255,255,255,.08);margin-bottom:4px;font-size:26px';
          ph.textContent = mode === 'VIDEO' ? (app.hasVideo() ? '▶️' : '🎞️') : '🖼️';
          tile.append(ph);
        } else {
          const photo = mode === 'PHOTO' ? { img: app.photo, blur: S.photoBlur, dim: S.photoDim, zoom: 1, offX: 0, offY: 0 } : null;
          tile.append(renderBackdrop(mode, 150, 150, app.art, photo));
        }
        tile.append(h('span', '', name));
        tile.onclick = () => { if (mode === 'PHOTO' && !app.photo) pickPhoto(); else if (mode === 'VIDEO' && !app.hasVideo()) pickVideo(); else app.set('bg', mode); };
        grid.append(tile);
      }
      s.append(grid);
      if (S.bg === 'MESH') {
        hint(s, 'Farbfluss: weiche Farben vom Cover fließen langsam ineinander – bei Pause fast still.');
        slider('Dunkle Ränder', 'vignette', 0, 1, 0.01);
      }
      const v = sec('Eigenes Video / GIF');
      const vb = h('div', 'btns'); v.append(vb);
      button(vb, app.hasVideo() ? 'Anderes Video / GIF' : 'Video oder GIF vom PC wählen', pickVideo, 'btn pri');
      if (app.hasVideo()) button(vb, 'Entfernen', async () => { await app.setVideo(null); if (S.bg === 'VIDEO') app.set('bg', 'MESH'); render(); });
      if (S.bg === 'VIDEO' && app.hasVideo()) {
        const dur = app.videoDuration();
        if (!app.videoIsGif() && dur > 2000) {
          const t = (ms) => `${Math.floor(ms / 60000)}:${String(Math.floor(ms / 1000) % 60).padStart(2, '0')}`;
          const end = () => S['pc.vEnd'] > 0 ? S['pc.vEnd'] : dur;
          const a = sec('Anfang', t(S['pc.vStart'])), ai = h('input'); ai.type = 'range'; ai.min = 0; ai.max = dur; ai.step = 100; ai.value = S['pc.vStart'];
          ai.oninput = () => { const x = Math.min(+ai.value, end() - 1000); S['pc.vStart'] = Math.max(0, x); St.saveSettings(S); a.querySelector('.val').textContent = t(S['pc.vStart']); app.restartVideo(); };
          a.append(ai);
          const b = sec('Ende', t(end())), bi = h('input'); bi.type = 'range'; bi.min = 0; bi.max = dur; bi.step = 100; bi.value = end();
          bi.oninput = () => { const x = Math.max(+bi.value, S['pc.vStart'] + 1000); S['pc.vEnd'] = x >= dur - 100 ? 0 : x; St.saveSettings(S); b.querySelector('.val').textContent = t(end()); };
          b.append(bi);
        }
        chips('Mit der Musik', { LOOP: 'Läuft immer', MUSIC: 'Mit der Musik', SONG: 'Neu bei jedem Lied' }, 'videoSync');
        slider('Abdunkeln', 'videoDim', 0, 0.7, 0.01);
        slider('Unschärfe', 'videoBlur', 0, 1, 0.01);
        slider('Dunkle Ränder', 'vignette', 0, 1, 0.01);
      } else if (!app.hasVideo()) hint(v, 'Ein Video (ohne Ton) oder ein GIF läuft endlos hinter der Platte. Es bleibt auf diesem PC.');
      const p = sec('Eigenes Bild');
      const b = h('div', 'btns'); p.append(b);
      button(b, app.photo ? 'Anderes Bild wählen' : 'Bild vom PC wählen', pickPhoto, 'btn pri');
      if (app.photo) button(b, 'Bild entfernen', async () => { await app.setPhoto(null); if (S.bg === 'PHOTO') app.set('bg', 'COVER_LIGHT'); render(); });
      if (S.bg === 'PHOTO') {
        slider('Unschärfe', 'photoBlur', 0, 1, 0.01);
        slider('Abdunkeln', 'photoDim', 0, 0.8, 0.01);
        toggle('Farben vom Cover', 'colorCover', 'Lyrics, Uhr und Licht nehmen die Farben vom Song statt vom Bild');
      }
    },
    lyrics() {
      toggle('Lyrics anzeigen', 'lyrics', 'Taste L');
      // where the lyrics stand (Nur Lyrics keeps working as before)
      const stage = S.lyOnly ? 'FULL' : (S.lyStage === 'FULL' ? 'SIDE' : S.lyStage);
      const sv = sec('Ansicht'), sc = h('div', 'chips');
      for (const [v, name] of Object.entries({ SIDE: 'Mit Platte', FULL: 'Nur Lyrics', SUBTITLE: 'Untertitel', POSTER: 'Poster' })) {
        const b = h('button', 'chip' + (stage === v ? ' on' : ''), name);
        b.onclick = () => app.setMany({ lyStage: v, lyOnly: v === 'FULL' });
        sc.append(b);
      }
      sv.append(sc);
      hint(sv, { SIDE: 'Lyrics neben der Platte.', FULL: 'Lyrics groß über den ganzen Bildschirm, kleine Platte in der Ecke.',
        SUBTITLE: 'Die Platte bleibt groß, die Zeile läuft unten wie ein Kino-Untertitel mit.',
        POSTER: 'Die Platte tritt zurück, die Zeile steht riesig da wie ein Zitat auf einem Plakat.' }[stage]);
      const overlay = stage === 'SUBTITLE' || stage === 'POSTER';
      if (!overlay) { const m = chips('Stil', MODES, 'lyMode'); hint(m, MODE_INFO[S.lyMode] || ''); }
      if (!overlay && S.lyMode === 'LIST') toggle('Tiefenschärfe', 'lyDepth', 'Nur die gesungene Zeile ist scharf, die anderen verschwimmen');
      chips('Schrift', Object.fromEntries(Object.entries(FONTS).map(([k, v]) => [k, v.label])), 'lyFont');
      chips('Arabisch / Persisch', Object.fromEntries(Object.entries(AR_FONTS).map(([k, v]) => [k, v.label])), 'arFont');
      const col = chips('Farben', { AUTO: 'Passend', WHITE: 'Schlicht', CUSTOM: 'Eigene' }, 'lyColorMode');
      if (S.lyColorMode === 'CUSTOM') colorPick(col, 'lyColor');
      chips('Füllung', { CLEAN: 'Klar', SOFT: 'Weich' }, 'lyFill');
      chips('Ausrichtung', { AUTO: 'Auto', START: 'Seite', CENTER: 'Mitte' }, 'lyAlign');
      slider('Schriftgröße', 'lyScale', 0.6, 1.7, 0.01);
      if (stage === 'SIDE') { slider('Breite der Lyrics', 'lyWidth', 0.28, 0.62, 0.01); toggle('Lyrics links', 'lyLeft', 'Platte rechts, Lyrics links'); }
      const t = app.track, st = app.lyrics;
      const s = sec('Dieses Lied', t ? Ly.clean(t.title, t.artist).join(' – ') : '');
      if (!t) { hint(s, 'Gerade läuft nichts.'); return; }
      const kind = { synced: 'Mitlaufende Lyrics ✓', plain: 'Nur Text (läuft nicht mit)', instrumental: 'Instrumental', none: 'Keine Lyrics gefunden', loading: 'Wird gesucht …', offline: 'Offline', idle: '' }[st.kind] || '';
      hint(s, kind);
      const b = h('div', 'btns'); b.style.marginTop = '10px'; s.append(b);
      button(b, '🔎 Lyrics selbst suchen', () => app.openSearch(), 'btn pri');
      button(b, '↻ Neu suchen', () => app.reloadLyrics());
      if (st.kind === 'synced' || st.kind === 'plain') button(b, '🖼 Lyrics als Bild teilen', () => app.shareLyrics(), 'btn');
      if (st.kind === 'synced' || st.kind === 'plain') hint(s, 'Zeilen aussuchen, Schrift und Farben wählen, als Bild speichern oder kopieren (Taste T).');
      if (st.kind === 'synced') {
        const o = sec('Timing', ((st.offset || 0) / 1000).toFixed(1).replace('.', ',') + ' s');
        const ob = h('div', 'btns'); o.append(ob);
        button(ob, '« früher 0,5 s', () => app.shiftLyrics(-500));
        button(ob, 'später 0,5 s »', () => app.shiftLyrics(500));
        hint(o, 'Wenn die Zeilen zu früh oder zu spät kommen. Wird für dieses Lied gemerkt.');
      }
    },
    clock() {
      toggle('Uhr anzeigen', 'clock', 'Mit der Maus verschieben, Doppelklick = Nachtuhr');
      chips('Schrift', Object.fromEntries(Object.entries(CLOCK_FONTS).map(([k, v]) => [k, v.label])), 'clFont');
      chips('Effekt', CLOCK_FX, 'clFx');
      const c = chips('Farbe', CLOCK_COLORS, 'clColorMode');
      if (S.clColorMode === 'CUSTOM') colorPick(c, 'clColor');
      chips('Position', CLOCK_POS, 'clPos', () => app.setMany({ clDX: 0, clDY: 0 }));
      slider('Größe', 'clScale', 0.5, 2.2, 0.01);
      toggle('24 Stunden', 'cl24'); toggle('Sekunden', 'clSec'); toggle('Datum', 'clDate');
      toggle('Passend zum Song', 'clAuto', 'Jedes Lied bekommt seinen eigenen Uhr-Stil');
      const n = sec('Nachtuhr');
      hint(n, 'Große, ruhige Uhr für die Nacht – mit dem laufenden Song. <b>Doppelklick auf die Uhr</b> oder Taste <b>N</b>.');
      const b = h('div', 'btns'); b.style.margin = '10px 0'; n.append(b);
      button(b, '🌙 Jetzt an', () => { close(); app.showNight(); }, 'btn pri');
      const idle = { 0: 'Aus', 5: '5 Min', 10: '10 Min', 30: '30 Min' };
      const c2 = h('div', 'chips');
      for (const [v, name] of Object.entries(idle)) { const x = h('button', 'chip' + (S['pc.idleClock'] === +v ? ' on' : ''), name); x.onclick = () => app.set('pc.idleClock', +v); c2.append(x); }
      n.append(h('div', 'lab', 'Von selbst, wenn die Maus ruht')); n.lastChild.style.cssText = 'font-size:12px;opacity:.6;margin:6px 0'; n.append(c2);
    },
    light() {
      const v = chips('Musik-Licht', { OFF: 'Aus', GLOW: 'Leuchtring', BARS: 'Balken', WAVE: 'Welle', HAIRLINE: 'Haarlinie' }, 'viz');
      hint(v, 'Pulsiert sanft im Takt um die Platte.');
      if (S.viz !== 'OFF') {
        slider('Stärke', 'vizStr', 0.1, 1, 0.01);
        const c = chips('Farbe', { AUTO: 'Passend', WHITE: 'Weiß', CUSTOM: 'Eigene' }, 'vizColorMode');
        if (S.vizColorMode === 'CUSTOM') colorPick(c, 'vizColor');
      }
      slider('Glanz', 'sheen', 0, 1, 0.01);
      slider('Staub & Kratzer', 'dust', 0, 1, 0.01);
      chips('Glas davor', { OFF: 'Aus', RAIN: 'Regen', SNOW: 'Schnee' }, 'glassFx');
      toggle('Tonarm', 'tonearm');
      if (S.tonearm) chips('Tonarm-Stil', ARM_NAMES, 'armStyle');
      toggle('Alles passt sich an', 'autoMatch', 'Lyrics, Licht, Uhr und Rahmen nehmen die Farben vom Bild');
      toggle('Jedes Lied eigener Look', 'autoLook', 'Platte und Hintergrund wechseln mit jedem Song');
    },
    layout() {
      const s = sec('Tipp'); hint(s, 'Solange dieser Tab offen ist: <b>Szene mit der Maus ziehen</b>, <b>Mausrad = zoomen</b>.');
      const q = sec('Schnell'); const qb = h('div', 'btns'); q.append(qb);
      button(qb, '🛋 Wohnzimmer', () => app.setMany(LIVING)); // big record, big lyrics, big clock - for the sofa
      slider('Ganze Szene', 'sceneZoom', 0.5, 1.8, 0.01);
      slider('Plattengröße', 'discScale', 0.6, 1.4, 0.01);
      slider('Covergröße', 'coverScale', 0.5, 1.5, 0.01);
      slider('Platte raus', 'discOut', 0.3, 1, 0.01);
      slider('Cover schräg', 'coverTilt', -15, 15, 0.5, (v) => (+v).toFixed(1).replace('.', ',') + '°');
      toggle('Platte vor dem Cover', 'discOnTop');
      const f = chips('Rahmen ums Cover', FRAMES, 'frame');
      if (S.frame === 'COLOR' && !S.autoMatch) colorPick(f, 'frameColor');
      chips('Songtitel unterm Cover', { OFF: 'Aus', PLAIN: 'Schlicht', GRADIENT: 'Farbverlauf', CUSTOM: 'Eigene' }, 'songInfo');
      if (S.songInfo === 'CUSTOM') {
        // own title look: one colour or a gradient, font, size
        chips('Titel-Farbe', { false: 'Eine Farbe', true: 'Verlauf' }, '_songGrad');
        const c = sec('Farben'); const cc = h('div', 'chips'); c.append(cc);
        colorPick(c, 'songCA'); if (S.songGrad) colorPick(c, 'songCB');
        chips('Titel-Schrift', { APP: 'Standard', ...Object.fromEntries(Object.entries(FONTS).map(([k, v]) => [k, v.label])) }, 'songFont');
        slider('Titel-Größe', 'songScale', 0.7, 1.8, 0.01);
      }
      const r = sec('');
      button(r, 'Layout zurücksetzen', () => app.setMany(St.defaultsOf(['discScale', 'coverScale', 'coverTilt', 'discOnTop', 'discOut', 'sceneX', 'sceneY', 'sceneZoom', 'lyScale', 'lyWidth', 'lyHeight'])), 'btn wide');
    },
    speed() {
      const presets = { 9: 'Sanft', 13: 'Chill', 20: 'Locker', 33.333: '33⅓', 45: '45', 78: '78' };
      const s = sec('Tempo', S.rpm.toFixed(0) + ' U/min'); const c = h('div', 'chips');
      for (const [v, n] of Object.entries(presets)) { const b = h('button', 'chip' + (Math.abs(S.rpm - v) < 0.5 ? ' on' : ''), n); b.onclick = () => app.set('rpm', +v); c.append(b); }
      s.append(c);
      slider('Genau', 'rpm', 5, 90, 0.5, (v) => Math.round(v) + ' U/min');
    },
    looks() {
      // four finished moods, one click each
      const vs = sec('Stimmungen'); const grid = h('div', 'vibes'); vs.append(grid);
      const cur = vibeOf(S);
      for (const v of VIBES) {
        const b = h('button', 'vibe' + (cur === v ? ' on' : ''));
        b.style.background = `linear-gradient(135deg, ${v.colors[0]}, ${v.colors[1]}, ${v.colors[2]}d9)`;
        b.append(h('b', '', v.label), h('small', '', v.sub));
        b.onclick = () => { app.setMany(v.set); app.toast(`Stimmung „${v.label}“ ✓`); };
        grid.append(b);
      }
      const s = sec('Aktuellen Look speichern');
      hint(s, 'Ein Look merkt sich alles: Platte, Hintergrund, Lyrics-Stil, Uhr, Licht und Layout – so viele, wie du willst. Später ▶ = alles mit einem Klick zurück, ⟳ = deine jetzigen Änderungen in den Look speichern. Teilen geht mit einem Code – der funktioniert auch in der Vinyla-App auf Handy und Tablet.');
      const row = h('div', 'row'); row.style.marginTop = '10px';
      const name = h('input'); name.type = 'text'; name.placeholder = 'Name, z. B. Sommerabend';
      row.append(name); s.append(row);
      button(row, 'Speichern', () => {
        const look = St.snapshot(S, app.design(), name.value);
        const l = St.loadLooks(); l.unshift(look); St.saveLooks(l); app.toast('Look gespeichert ✓'); render();
      }, 'btn pri');
      const looks = St.loadLooks();
      const ls = sec('Meine Looks', looks.length ? String(looks.length) : '');
      if (!looks.length) hint(ls, 'Noch keine Looks gespeichert.');
      for (const look of looks) {
        const row2 = h('div', 'look');
        const ln = h('div', 'ln'); ln.append(h('b', '', look.name), h('small', '', St.summary(look)));
        row2.append(ln);
        const mini = (t, tip, fn) => { const b = h('button', 'mini', t); b.title = tip; b.onclick = fn; row2.append(b); };
        mini('▶', 'Anwenden', () => applyLook(look));
        mini('⟳', 'Jetzigen Stand in diesen Look speichern', () => {
          if (!confirm(`Jetzigen Stand in „${look.name}" speichern?`)) return;
          const fresh = { ...St.snapshot(S, app.design(), look.name), id: look.id };
          St.saveLooks(St.loadLooks().map((x) => (x.id === look.id ? fresh : x))); app.toast(`„${look.name}" aktualisiert ✓`); render();
        });
        mini('⧉', 'Code kopieren', async () => { const code = await St.encodeLook(look); await copy(code); app.toast('Code kopiert – schick ihn per WhatsApp & Co. ✓'); });
        mini('⤓', 'Als Datei speichern', async () => send('saveText', { name: look.name.replace(/[\\/:*?"<>|]/g, '_') + '.vinyla', text: await St.encodeLook(look) }));
        mini('✕', 'Löschen', () => { if (confirm(`„${look.name}" löschen?`)) { St.saveLooks(St.loadLooks().filter((x) => x.id !== look.id)); render(); } });
        ls.append(row2);
      }
      const im = sec('Look bekommen');
      hint(im, 'Code einfügen (beginnt mit VINYLA1:) oder eine .vinyla-Datei öffnen.');
      const ta = h('textarea'); ta.placeholder = 'VINYLA1:…'; ta.style.marginTop = '8px'; im.append(ta);
      const b = h('div', 'btns'); b.style.marginTop = '8px'; im.append(b);
      button(b, 'Code übernehmen', () => importText(ta.value), 'btn pri');
      button(b, 'Datei öffnen', () => pickFile('.vinyla,.txt', (f) => f.text().then(importText)));
    },
    pc() {
      const s = sec('Musik kommt von');
      const list = app.sessions || [];
      if (!app.isHost) hint(s, '<b>Demo-Modus</b> – im Browser geöffnet. In der Vinyla.exe kommt hier deine echte Musik.');
      const auto = h('div', 'src-item' + (app.pinned == null ? ' on' : ''));
      auto.append(h('b', '', 'Automatisch'), h('span', 'st', 'nimmt, was gerade spielt'));
      auto.onclick = () => send('pick', { id: null });
      s.append(auto);
      for (const ses of list) {
        const it = h('div', 'src-item' + (app.pinned === ses.id ? ' on' : ''));
        it.append(h('b', '', ses.name), h('span', '', ses.title ? ' ' + ses.title : ''), h('span', 'st', ses.playing ? '▶ spielt' : 'Pause'));
        it.lastChild.previousSibling.style.cssText = 'opacity:.7;font-size:13px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;min-width:0';
        it.onclick = () => send('pick', { id: ses.id });
        s.append(it);
      }
      if (!list.length && app.isHost) hint(s, 'Gerade meldet kein Programm Musik.');
      const hs = sec('So klappt die Verbindung');
      const help = h('div', 'help');
      help.innerHTML = `Vinyla liest, was Windows im <b>Lautstärke-Fenster</b> als „Wird gerade wiedergegeben" zeigt. Kein Login nötig.
        <ol><li><b>Spotify</b>: die Spotify-App für Windows (oder open.spotify.com im Browser)</li>
        <li><b>YouTube / YouTube Music</b>: im Browser – Chrome, Edge, Firefox, Opera oder Brave</li>
        <li>Auch: Apple Music, Amazon Music, Deezer, TIDAL, SoundCloud, VLC, Windows Media Player</li></ol>
        Einfach Musik starten – Platte, Cover und Lyrics kommen von selbst. Laufen mehrere Programme, wähle oben eins aus.<br><br>
        <b>Klappt nicht?</b> Im Browser: Tab nicht stummschalten. In Firefox muss <i>media.hardwaremediakeys.enabled</i> an sein (ist es normal). Lyrics brauchen Internet.`;
      hs.append(help);
      const w = sec('Fenster');
      toggle('Bildschirm bleibt an', 'pc.awake', 'Kein Standby, solange Vinyla offen ist', w);
      toggle('Immer im Vordergrund', 'pc.topmost', 'Fenster liegt über anderen Programmen', w);
      toggle('Mit Vollbild starten', 'pc.startFull', '', w);
      const lb = chips('Leiste unten', { AUTO: 'Blendet sich aus', PILL: 'Bleibt leise da', FREE: 'Frei verschiebbar' }, 'pc.bar');
      hint(lb, S['pc.bar'] === 'FREE' ? 'Leiste an einer freien Stelle (nicht auf einem Knopf) packen und hinziehen – in der Nähe vom Rand oder der Mitte rastet sie ein.'
        : S['pc.bar'] === 'PILL' ? 'Wenn die Maus ruht, wird die Leiste fast durchsichtig statt zu verschwinden.' : 'Wenn die Maus ruht, verschwindet die Leiste – Maus bewegen holt sie zurück.');
      lb.append(slider('Größe der Leiste', 'pc.barScale', 0.6, 1.3, 0.05));
      const k = sec('Tasten');
      const keys = h('div', 'help');
      keys.innerHTML = '<b>Leertaste</b> Play/Pause · <b>← →</b> 10 s spulen · <b>F</b> Vollbild · <b>L</b> Lyrics · <b>S</b> Studio · <b>U</b> Überrasch mich · <b>N</b> Nachtuhr · <b>Esc</b> zurück<br>Doppelklick: auf die Uhr = Nachtuhr, sonst Vollbild';
      k.append(keys);
      const v = sec('Version'); hint(v, `Vinyla für Windows ${app.host?.version || ''}`.trim());
      button(v, 'Vinyla beenden', () => send('quit'));
    },
  };

  // ---------- own record editor ----------
  function editor(cur) {
    const s = sec('Eigene Platte');
    if (cur.builtIn) {
      hint(s, 'Mach aus der gewählten Platte deine eigene: Farben, Muster, Label und eigenes Bild.');
      const b = h('div', 'btns'); b.style.marginTop = '8px'; s.append(b);
      button(b, '✏️ Diese Platte anpassen', () => {
        const base = { ...resolve(cur, app.art) };
        const d = mkDesign({ ...base, id: St.LIVE_ID, name: 'Meine Platte', builtIn: false });
        app.saveDesign(d); app.set('design', d.id);
      }, 'btn pri');
      return;
    }
    const upd = (o) => { app.saveDesign({ ...cur, ...o }); render(); };
    const styles = Object.fromEntries(Object.entries(STYLES).filter(([, v]) => !v[3]).map(([k, v]) => [k, v[0]]));
    const st = h('div', 'chips'); s.append(st);
    for (const [k, n] of Object.entries(styles)) { const b = h('button', 'chip' + (cur.style === k ? ' on' : ''), n); b.onclick = () => upd({ style: k }); st.append(b); }
    const colors = (label, key) => {
      const c = sec(label); const i = h('input'); i.type = 'color'; i.value = C.hex(C.fromInt(cur[key])); i.onchange = () => upd({ [key]: C.toInt(C.fromHex(i.value)) });
      c.firstChild.append(i); i.style.cssText = 'width:30px;height:22px'; return c;
    };
    const row = (label, key, min, max, step) => {
      const c = sec(label, Math.round(cur[key] * 100) + ' %'); const i = h('input'); i.type = 'range'; i.min = min; i.max = max; i.step = step; i.value = cur[key];
      i.onchange = () => upd({ [key]: +i.value }); i.oninput = () => { c.querySelector('.val').textContent = Math.round(i.value * 100) + ' %'; }; c.append(i);
    };
    colors('Grundfarbe', 'base');
    if (STYLES[cur.style]?.[1]) { colors('Akzent 1', 'a1'); colors('Akzent 2', 'a2'); }
    if (STYLES[cur.style]?.[2]) row('Deckkraft', 'opacity', 0.3, 1, 0.01);
    const lab = sec('Label'); const lc = h('div', 'chips'); lab.append(lc);
    for (const [k, n] of Object.entries(LABELS)) { const b = h('button', 'chip' + (cur.label === k ? ' on' : ''), n); b.onclick = () => upd({ label: k }); lc.append(b); }
    if (cur.label === 'TEXT' || cur.label === 'COLOR') { colors('Labelfarbe', 'labelColor'); colors('Schrift auf dem Label', 'labelText'); }
    row('Glitzer', 'glitter', 0, 1, 0.01);
    row('Holo-Schimmer', 'holo', 0, 1, 0.01);
    const pic = sec('Eigenes Bild auf der Platte');
    const pb = h('div', 'btns'); pic.append(pb);
    button(pb, cur.image ? 'Anderes Bild' : 'Bild wählen', () => pickImage(async (data) => {
      const name = crypto.randomUUID() + '.jpg'; await St.putAsset(name, data); upd({ image: name, style: cur.image ? cur.style : 'PICTURE' });
    }));
    if (cur.image) {
      button(pb, 'Bild weg', () => upd({ image: '' }));
      toggle2(pic, 'Bild nur aufs Label', cur.imageOnLabel, (v) => upd({ imageOnLabel: v }));
    }
    const m = sec('');
    const mb = h('div', 'btns'); m.append(mb);
    button(mb, '🎲 Muster neu', () => upd({ seed: Math.floor(Math.random() * 100000) }));
    button(mb, 'Als neue Platte speichern', () => {
      const n = prompt('Name der Platte', cur.id === St.LIVE_ID ? 'Meine Platte' : cur.name);
      if (n == null) return;
      const d = mkDesign({ ...cur, id: 'd_' + crypto.randomUUID(), name: n || 'Meine Platte' });
      app.saveDesign(d); app.set('design', d.id); app.toast('Platte gespeichert ✓');
    }, 'btn pri');
    if (cur.id !== St.LIVE_ID) button(mb, 'Löschen', () => { if (confirm(`„${cur.name}" löschen?`)) app.deleteDesign(cur.id); });
  }
  function toggle2(parent, label, on, fn) {
    const t = h('div', 'toggle' + (on ? ' on' : '')); t.append(h('div', '', label), h('div', 'sw')); t.onclick = () => fn(!on); parent.append(t);
  }

  // ---------- files, clipboard, looks ----------
  function pickFile(accept, fn) {
    const i = document.createElement('input'); i.type = 'file'; i.accept = accept;
    i.onchange = () => { if (i.files[0]) fn(i.files[0]); };
    i.click();
  }
  function pickImage(fn, max = 1600) {
    pickFile('image/*', async (f) => {
      const url = URL.createObjectURL(f), img = await St.loadImage(url);
      if (!img) { app.toast('Das Bild konnte nicht geöffnet werden'); return; }
      const k = Math.min(1, max / Math.max(img.width, img.height));
      const c = document.createElement('canvas'); c.width = Math.round(img.width * k); c.height = Math.round(img.height * k);
      c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
      URL.revokeObjectURL(url);
      fn(c.toDataURL('image/jpeg', 0.9));
    });
  }
  function pickPhoto() { pickImage(async (data) => { await app.setPhoto(data); app.set('bg', 'PHOTO'); render(); }, 2560); }
  function pickVideo() {
    pickFile('video/*,image/gif', async (f) => {
      if (f.size > 300 * 1024 * 1024) { app.toast('Das Video ist zu groß (höchstens 300 MB)'); return; }
      await app.setVideo(f); app.set('bg', 'VIDEO'); render();
    });
  }
  async function copy(text) {
    try { await navigator.clipboard.writeText(text); }
    catch { const ta = document.createElement('textarea'); ta.value = text; document.body.append(ta); ta.select(); document.execCommand('copy'); ta.remove(); }
  }
  async function importText(text) {
    const look = await St.decodeLook(text);
    if (!look) { app.toast('Kein gültiger Look-Code gefunden'); return; }
    const l = St.loadLooks(); l.unshift(look); St.saveLooks(l);
    applyLook(look);
    app.toast(`Look „${look.name}" übernommen ✓`);
    render();
  }
  // a look code from another device in the Wi-Fi (DeviceLink / devices.js): put it on, without saving it as a look
  app.applyLookCode = async (text) => {
    const look = await St.decodeLook(text);
    if (!look) return false;
    applyLook(look);
    return true;
  };
  function applyLook(look) {
    if (look.design) {
      const d = mkDesign({ ...look.design, builtIn: false });
      if (!app.own.some((x) => x.id === d.id)) app.saveDesign(d);
    }
    const s = St.lookSettings(look);
    if (s.design && !PRESETS.some((p) => p.id === s.design) && !app.own.some((d) => d.id === s.design)) delete s.design;
    app.setMany({ ...s, clDX: s.clDX ?? 0, clDY: s.clDY ?? 0 });
    if (look.settings?.lyMode == null) app.toast('Look angewendet');
  }

  // ---------- open / close / refresh ----------
  let scrollKeep = 0;
  function render(resetScroll) {
    scrollKeep = resetScroll ? 0 : body.scrollTop;
    tabsEl.querySelectorAll('.tab').forEach((b) => b.classList.toggle('on', b.dataset.t === tab));
    body.innerHTML = '';
    (tabs[tab] || tabs.records)();
    body.scrollTop = scrollKeep;
  }
  let pending = 0;
  function refresh() {
    if (!open) return;
    // do not rebuild while the user drags a slider / types
    const a = document.activeElement;
    if (a && root.contains(a) && (a.type === 'range' || a.type === 'text' || a.tagName === 'TEXTAREA' || a.type === 'color')) { clearTimeout(pending); pending = setTimeout(refresh, 400); return; }
    clearTimeout(pending); pending = setTimeout(() => render(), 30);
  }
  let lastSrc = '';
  function refreshSources() {
    const k = JSON.stringify([app.sessions, app.pinned, app.artKey]);
    if (k === lastSrc) return; lastSrc = k;
    if (open && (tab === 'pc' || tab === 'records' || tab === 'bg')) refresh();
  }
  function close() { open = false; root.classList.remove('open'); app.relayout?.(); }
  return {
    toggle() { open = !open; root.classList.toggle('open', open); if (open) render(); app.relayout?.(); },
    close, isOpen: () => open, tab: () => (open ? tab : null), refresh, refreshSources,
  };
}
