// The clock on the scene and the big Nachtuhr (same fonts and effects as on Android).
import { css, mix, WHITE } from './color.js';

export const CLOCK_FONTS = {
  MODERN: { label: 'Modern', family: "'Segoe UI Variable Display', 'Segoe UI', Roboto, Arial, sans-serif", weight: 600, k: 1 },
  THIN: { label: 'Dünn', family: "'Segoe UI Variable Display', 'Segoe UI', 'Helvetica Neue', Arial, sans-serif", weight: 200, k: 1.05 },
  CLASSIC: { label: 'Klassisch', family: "Georgia, 'Times New Roman', serif", weight: 400, k: 1 },
  ELEGANT: { label: 'Elegant', family: "'DM Serif Display', Georgia, serif", weight: 400, k: 1.05 },
  POSTER: { label: 'Plakat', family: "'Anton', Impact, sans-serif", weight: 400, k: 1.08 },
  HAND: { label: 'Handschrift', family: "'Pacifico', cursive", weight: 400, k: 0.9 },
  MARKER: { label: 'Marker', family: "'Permanent Marker', cursive", weight: 400, k: 0.95 },
  DIGITAL: { label: 'Digital', family: "'Cascadia Mono', Consolas, 'Courier New', monospace", weight: 300, k: 0.95 },
};
export const CLOCK_FX = { PLAIN: 'Schlicht', SHADOW: 'Schatten', NEON: 'Neon', REFLECT: 'Spiegelung', OUTLINE: 'Umriss', GRADIENT: 'Verlauf' };
export const CLOCK_POS = { TOP_LEFT: 'Oben links', TOP_CENTER: 'Oben Mitte', TOP_RIGHT: 'Oben rechts', BOTTOM_LEFT: 'Unten links', BOTTOM_RIGHT: 'Unten rechts' };
export const CLOCK_COLORS = { AUTO: 'Passend', DARK: 'Dunkel', WHITE: 'Schlicht', CUSTOM: 'Eigene' };

const DAYS = ['Sonntag', 'Montag', 'Dienstag', 'Mittwoch', 'Donnerstag', 'Freitag', 'Samstag'];
const MONTHS = ['Januar', 'Februar', 'März', 'April', 'Mai', 'Juni', 'Juli', 'August', 'September', 'Oktober', 'November', 'Dezember'];
const p2 = (n) => String(n).padStart(2, '0');

export function timeText(d, h24, sec) {
  let h = d.getHours(), suffix = '';
  if (!h24) { suffix = h < 12 ? ' AM' : ' PM'; h = h % 12 || 12; }
  return { main: (h24 ? p2(h) : String(h)) + ':' + p2(d.getMinutes()) + (sec ? ':' + p2(d.getSeconds()) : ''), suffix };
}
export const dateText = (d) => `${DAYS[d.getDay()]}, ${d.getDate()}. ${MONTHS[d.getMonth()]}`;

/** Styles a time element: font, effect and colours [a, b]. */
export function styleClock(el, font, fx, a, b, sizePx) {
  const f = CLOCK_FONTS[font] || CLOCK_FONTS.THIN;
  const s = el.style;
  s.fontFamily = f.family; s.fontWeight = f.weight; s.fontSize = sizePx * f.k + 'px';
  s.letterSpacing = font === 'DIGITAL' ? '0.06em' : font === 'THIN' ? '0.01em' : '0';
  s.color = css(a); s.textShadow = 'none'; s.webkitTextStroke = '0'; s.background = 'none'; s.webkitBackgroundClip = ''; s.backgroundClip = '';
  s.webkitBoxReflect = 'unset';
  switch (fx) {
    case 'SHADOW': s.textShadow = `0 ${sizePx * 0.04}px ${sizePx * 0.16}px rgba(0,0,0,0.38)`; break;
    case 'NEON': s.color = css(mix(a, WHITE, 0.55)); s.textShadow = `0 0 ${sizePx * 0.05}px ${css(a)}, 0 0 ${sizePx * 0.16}px ${css(a, 0.9)}, 0 0 ${sizePx * 0.4}px ${css(b, 0.7)}`; break;
    case 'REFLECT': s.webkitBoxReflect = 'below -0.18em linear-gradient(transparent 52%, rgba(255,255,255,0.32))'; break;
    case 'OUTLINE': s.color = 'transparent'; s.webkitTextStroke = `${Math.max(1.2, sizePx * 0.022)}px ${css(a)}`; break;
    case 'GRADIENT':
      s.background = `linear-gradient(100deg, ${css(a)}, ${css(b)})`; s.webkitBackgroundClip = 'text'; s.backgroundClip = 'text'; s.color = 'transparent';
      break;
  }
}

/** A clock style that fits a song (clAuto): always the same one for the same song. */
export function autoClockStyle(key) {
  let hsh = 0; for (const ch of key) hsh = (Math.imul(hsh, 31) + ch.charCodeAt(0)) | 0;
  hsh = Math.abs(hsh);
  const fonts = ['THIN', 'ELEGANT', 'POSTER', 'HAND', 'MODERN', 'MARKER', 'CLASSIC', 'DIGITAL'];
  const fx = ['GRADIENT', 'NEON', 'SHADOW', 'REFLECT', 'OUTLINE', 'GRADIENT'];
  return { clFont: fonts[hsh % fonts.length], clFx: fx[(hsh >>> 4) % fx.length], clColorMode: 'AUTO' };
}
