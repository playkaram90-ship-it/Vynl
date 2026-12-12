// The four moods (same names and values as the Android app, app/.../data/Vibes.kt): one click puts on
// record, background, lyrics, clock, music light and title together.
export const VIBES = [
  { id: 'LIQUID_NIGHT', label: 'Liquid Night', sub: 'Galaxie-Platte, Farbfluss, Haarlinie', colors: ['#1B1F5E', '#6A3DE8', '#00D1FF'], set: {
    design: 'preset_galaxy', bg: 'MESH', lyrics: true, lyMode: 'LIST', lyFont: 'MODERN', lyColorMode: 'AUTO', lyDepth: true, viz: 'HAIRLINE', vizStr: 0.8,
    vizColorMode: 'AUTO', armStyle: 'CHROME', sheen: 0.7, dust: 0, frame: 'NONE', clock: true, clFont: 'THIN', clFx: 'NEON', clColorMode: 'AUTO',
    songInfo: 'GRADIENT', glassFx: 'OFF' } },
  { id: 'WARM_VINYL', label: 'Warm Vinyl', sub: 'Holztisch, Espresso-Platte, Staub', colors: ['#3B2416', '#A8652F', '#F2C38B'], set: {
    design: 'preset_espresso', bg: 'WOOD', lyrics: true, lyMode: 'FOCUS', lyFont: 'ELEGANT', lyColorMode: 'AUTO', viz: 'GLOW', vizStr: 0.5,
    vizColorMode: 'AUTO', armStyle: 'WOOD', sheen: 0.45, dust: 0.35, frame: 'WOOD', clock: true, clFont: 'CLASSIC', clFx: 'SHADOW', clColorMode: 'AUTO',
    songInfo: 'PLAIN', glassFx: 'OFF' } },
  { id: 'ARABIC', label: 'Kalligrafie', sub: 'Gold, Samt, arabische Schrift', colors: ['#2A0F2E', '#7A2E4F', '#E9C46A'], set: {
    design: 'preset_gold_metal', bg: 'VELVET', lyrics: true, lyMode: 'FOCUS', lyFont: 'ELEGANT', arFont: 'RUQAA', lyColorMode: 'CUSTOM', lyColor: 0xffe9c46a | 0,
    viz: 'WAVE', vizStr: 0.55, vizColorMode: 'CUSTOM', vizColor: 0xffe9c46a | 0, armStyle: 'BLACK_GOLD', sheen: 0.6, dust: 0.1, frame: 'GOLD',
    clock: true, clFont: 'ELEGANT', clFx: 'GRADIENT', clColorMode: 'CUSTOM', clColor: 0xffe9c46a | 0,
    songInfo: 'CUSTOM', songFont: 'ELEGANT', songGrad: true, songCA: 0xffffe29a | 0, songCB: 0xffd4a24c | 0, glassFx: 'OFF' } },
  { id: 'MINIMAL_GLASS', label: 'Minimal Glass', sub: 'Klare Platte, unscharf, ruhig', colors: ['#20262E', '#8FA3B8', '#F4F7FA'], set: {
    design: 'preset_clear_glass', bg: 'BLUR', lyrics: true, lyMode: 'LIST', lyFont: 'MODERN', lyColorMode: 'WHITE', lyDepth: true, viz: 'HAIRLINE', vizStr: 0.6,
    vizColorMode: 'WHITE', armStyle: 'WHITE', sheen: 0.4, dust: 0, frame: 'NONE', clock: false, songInfo: 'PLAIN', glassFx: 'OFF' } },
];
export const vibeOf = (S) => VIBES.find((v) => Object.entries(v.set).every(([k, x]) => S[k] === x)) || null;

/** For the sofa: big record, big lyrics, big clock top right. */
export const LIVING = { discOnTop: false, discOut: 0.7, discScale: 1.12, coverScale: 0.92, coverTilt: 0, lyWidth: 0.5, lyScale: 1.3, sceneX: 0, sceneY: 0, sceneZoom: 1,
  clock: true, clPos: 'TOP_RIGHT', clScale: 1.25, clDX: 0, clDY: 0 };
