// Checks a design that a player sends. Only known settings with allowed values are kept, and the result is always
// complete, so what is stored can be handed to every other player as it is. Texts are free: only what would break a
// line of text is taken out, and the lengths are the same as in the mod (NameStyle.java).

const MAX_NAME = 32
const MAX_AFFIX = 24
const MAX_COLORS = 6

const bool = (fallback) => (v) => (typeof v === 'boolean' ? v : fallback)
const color = (fallback) => (v) => (Number.isInteger(v) && v >= 0 && v <= 0xffffff ? v : fallback)
const number = (min, max, fallback) => (v) =>
  typeof v === 'number' && Number.isFinite(v) ? Math.min(max, Math.max(min, v)) : fallback
const oneOf = (...names) => (v) => (names.includes(v) ? v : names[0])
const colors = (...fallback) => (v) => {
  const list = Array.isArray(v) ? v.filter((c) => Number.isInteger(c) && c >= 0 && c <= 0xffffff).slice(0, MAX_COLORS) : []
  return list.length >= 2 ? list : fallback
}
const text = (max) => (v) =>
  typeof v === 'string' ? [...v].filter((c) => !/[§\p{Cc}\p{Cf}\p{Cs}\p{Zl}\p{Zp}]/u.test(c)).slice(0, max).join('') : ''

const shape = (fields) => (v) => {
  const from = v !== null && typeof v === 'object' && !Array.isArray(v) ? v : {}
  return Object.fromEntries(Object.entries(fields).map(([key, check]) => [key, check(from[key])]))
}

const affix = shape({
  text: text(MAX_AFFIX),
  bracket: oneOf('NONE', 'SQUARE', 'ROUND', 'CURLY', 'ANGLE', 'GUILLEMET', 'CORNER'),
  matchName: bool(true),
  color: color(0xffd24a),
  bold: bool(false),
  space: bool(true),
})

export const cleanStyle = shape({
  nickname: text(MAX_NAME),
  letters: oneOf('NORMAL', 'UPPER', 'LOWER', 'SMALL_CAPS', 'WIDE', 'SPACED'),
  prefix: affix,
  suffix: affix,
  bold: bool(false),
  italic: bool(false),
  underline: bool(false),
  strikethrough: bool(false),
  obfuscated: bool(false),
  typeface: oneOf('DEFAULT', 'THIN', 'ENCHANTED', 'ILLAGER'),
  shadow: oneOf('NORMAL', 'NONE', 'COLORED'),
  shadowColor: color(0x3a1d6e),
  outline: bool(false),
  outlineColor: color(0x14161c),
  outlineSize: oneOf('NORMAL', 'THIN', 'THICK', 'HEAVY'),
  line: oneOf('NONE', 'SOLID', 'DASHED', 'DOTTED', 'WAVY', 'RAILS'),
  lineMatchesName: bool(true),
  lineColor: color(0xffffff),
  paint: oneOf('SOLID', 'GRADIENT', 'RAINBOW'),
  colors: colors(0xffffff, 0x7fd1ff),
  rainbowSpread: number(0.2, 3, 1),
  rainbowSaturation: number(0.1, 1, 0.65),
  backdrop: oneOf('NONE', 'BOX', 'ROUNDED', 'GLOW', 'FADE'),
  backdropPaint: oneOf('SOLID', 'GRADIENT', 'RAINBOW', 'NAME'),
  backdropColors: colors(0x2b2f77, 0x7a2e8e),
  backdropOpacity: number(0.05, 1, 0.75),
  backdropFlow: bool(false),
  border: bool(false),
  borderMatchesName: bool(true),
  borderColor: color(0xffffff),
  anim: oneOf('NONE', 'FLOW', 'BREATHE', 'SHIMMER', 'TWINKLE', 'GLITCH'),
  animSpeed: number(0.1, 3, 1),
  motion: oneOf('NONE', 'WAVE', 'BOUNCE', 'SHAKE'),
  motionSize: number(0.25, 2, 1),
  sparkles: bool(false),
  sparkleColor: color(0xfff6c8),
})
