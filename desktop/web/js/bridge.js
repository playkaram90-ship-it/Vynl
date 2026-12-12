// Connection to the Windows window (Program.cs / MediaBridge.cs). Without it (opened in a normal browser,
// e.g. for testing) a demo song plays, so everything can be tried out.
const host = window.chrome?.webview;
export const isHost = !!host;
const listeners = new Set();
export function onMessage(f) { listeners.add(f); }
const emit = (m) => listeners.forEach((f) => f(m));

export function send(cmd, extra = {}) {
  const m = { cmd, ...extra };
  if (host) host.postMessage(m); else mock.command(m);
}

if (host) {
  host.addEventListener('message', (e) => { let d = e.data; if (typeof d === 'string') { try { d = JSON.parse(d); } catch { return; } } emit(d); });
}

// ---- demo mode ----
const params = new URLSearchParams(location.search);
function demoArt(hue1, hue2) {
  const c = document.createElement('canvas'); c.width = c.height = 400;
  const x = c.getContext('2d');
  const g = x.createLinearGradient(0, 0, 400, 400);
  g.addColorStop(0, `hsl(${hue1},70%,45%)`); g.addColorStop(1, `hsl(${hue2},75%,25%)`);
  x.fillStyle = g; x.fillRect(0, 0, 400, 400);
  for (let i = 0; i < 26; i++) {
    x.fillStyle = `hsla(${(i % 2 ? hue1 : hue2) + i * 7},80%,${45 + (i % 4) * 10}%,0.55)`;
    x.beginPath(); x.arc((i * 97) % 400, (i * 151) % 400, 20 + (i * 13) % 70, 0, Math.PI * 2); x.fill();
  }
  x.fillStyle = 'rgba(255,255,255,0.9)'; x.font = 'bold 46px Georgia'; x.fillText('DEMO', 24, 370);
  return c.toDataURL('image/jpeg', 0.9);
}
const SONGS = [
  { title: 'Get Lucky', artist: 'Daft Punk', album: 'Random Access Memories', durationMs: 248000, h: [280, 330] },
  { title: 'Blinding Lights', artist: 'The Weeknd', album: 'After Hours', durationMs: 200000, h: [350, 20] },
  { title: 'Tamally Maak', artist: 'Amr Diab', album: '', durationMs: 290000, h: [200, 240] },
];
const DEMO_DEVICES = [
  { name: 'Vinyla – Saras Handy', label: 'Saras Handy', kind: 'phone', id: 'p1' },
  { name: 'Vinyla – Galaxy Tab S9', label: 'Galaxy Tab S9', kind: 'tablet', id: 't1' },
  { name: 'Vinyla – Wohnzimmer', label: 'Wohnzimmer', kind: 'tv', id: 'v1' },
];
if (params.has('greet')) setTimeout(() => emit({ type: 'link.greet', name: 'Saras Handy', kind: 'phone' }), +params.get('greet') || 1500);
const mock = {
  i: +(params.get('song') || 0) % SONGS.length,
  pos: +(params.get('pos') || 52000),
  at: performance.now(),
  playing: params.get('paused') == null,
  sentArt: null,
  now() { return this.pos + (this.playing ? performance.now() - this.at : 0); },
  push() {
    if (params.has('none')) { emit({ type: 'media', sessions: [], pinned: null, track: null }); return; }
    const s = SONGS[this.i], key = 'demo|' + s.title;
    const pos = Math.min(this.now(), s.durationMs);
    if (pos >= s.durationMs && this.playing) { this.next(); return; }
    emit({ type: 'media', sessions: [{ id: 'demo', name: 'Demo', playing: this.playing, title: s.title }], pinned: null,
      track: { source: 'demo', sourceName: 'Demo', title: s.title, artist: s.artist, album: s.album, durationMs: s.durationMs, positionMs: pos, playing: this.playing,
        canSeek: true, canNext: true, canPrev: true, artKey: key, hasTimeline: true } });
    if (this.sentArt !== key) { this.sentArt = key; emit({ type: 'art', key, data: demoArt(...s.h) }); }
  },
  chosen: params.get('device') || null,
  linkPlaying: true,
  linkState() {
    if (!this.chosen) return;
    emit({ type: 'link.state', state: { ok: true, playing: this.linkPlaying, title: 'Blinding Lights', artist: 'The Weeknd', app: 'Spotify', pos: 83000, dur: 200000, artKey: 'x', kind: 'phone', name: this.chosen },
      art: demoArt(350, 20) });
  },
  next() { this.i = (this.i + 1) % SONGS.length; this.pos = 0; this.at = performance.now(); this.push(); },
  command(m) {
    const fix = () => { this.pos = this.now(); this.at = performance.now(); };
    switch (m.cmd) {
      case 'ready': emit({ type: 'host', platform: 'browser', version: 'demo' }); this.push(); setInterval(() => this.push(), 1000); break;
      case 'toggle': fix(); this.playing = !this.playing; break;
      case 'play': fix(); this.playing = true; break;
      case 'pause': fix(); this.playing = false; break;
      case 'next': this.next(); break;
      case 'prev': this.i = (this.i + SONGS.length - 1) % SONGS.length; this.pos = 0; this.at = performance.now(); break;
      case 'seek': this.pos = m.ms; this.at = performance.now(); break;
      case 'fullscreen': if (document.fullscreenElement) document.exitFullscreen(); else document.documentElement.requestFullscreen?.().catch(() => {}); break;
      case 'saveText': { const a = document.createElement('a'); a.href = URL.createObjectURL(new Blob([m.text])); a.download = m.name; a.click(); break; }
      case 'open': window.open(m.url, '_blank'); break;
      // "Geräte": a few made-up devices, so the window can be tried in the browser
      case 'link.open': emit({ type: 'link.devices', me: { name: 'DEMO-PC', kind: 'pc' }, chosen: this.chosen, follow: false, list: DEMO_DEVICES }); if (this.chosen) this.linkState(); break;
      case 'link.choose': this.chosen = m.name; emit({ type: 'link.devices', me: { name: 'DEMO-PC', kind: 'pc' }, chosen: m.name, follow: false, list: DEMO_DEVICES }); this.linkState(); break;
      case 'link.send': emit({ type: 'link.sent', ok: true, what: m.msg?.type }); if (m.msg?.type === 'cmd' && m.msg.c === 'playPause') this.linkPlaying = !this.linkPlaying; this.linkState(); break;
    }
    if (m.cmd !== 'ready') setTimeout(() => this.push(), 50);
  },
};
