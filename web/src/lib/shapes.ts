// Material's expressive shapes as 120-point polygons. Every shape has the same points at the same
// angles, so `transition: clip-path` turns any of them into any other.

const N = 120

function polygon(radius: (a: number) => number, turn = 0): string {
  const pts = Array.from({ length: N }, (_, i) => { const a = (i / N) * 2 * Math.PI; return [a, radius(a + turn)] as const })
  const max = Math.max(...pts.map(([, r]) => r))
  return `polygon(${pts.map(([a, r]) => `${(50 + (50 * r * Math.sin(a)) / max).toFixed(2)}% ${(50 - (50 * r * Math.cos(a)) / max).toFixed(2)}%`).join(',')})`
}

/** A wavy circle: [n] bumps, [depth] deep. */
const cookie = (n: number, depth: number, turn = 0) => polygon((a) => 1 + depth * Math.cos(n * a), turn)
/** A polygon with [n] sides whose corners are rounded by a power mean instead of arcs. */
const soft = (n: number, power: number, turn = 0) =>
  polygon((a) => { let s = 0; for (let i = 0; i < n; i++) { const c = Math.cos(a - (i * 2 * Math.PI) / n); if (c > 0) s += c ** power } return s ** (-1 / power) }, turn)

/** [n] round petals: circles of radius [size] set [far] from the middle. */
const petals = (n: number, far: number, size: number, turn = 0) =>
  polygon((a) => { let r = 0; for (let i = 0; i < n; i++) { const b = a - (i * 2 * Math.PI) / n, h = size * size - (far * Math.sin(b)) ** 2; if (h >= 0) r = Math.max(r, far * Math.cos(b) + Math.sqrt(h)) } return r }, turn)

export const shapes = {
  circle: cookie(1, 0),
  cookie4: cookie(4, 0.13, Math.PI / 4),
  cookie6: cookie(6, 0.075),
  cookie7: cookie(7, 0.065),
  cookie9: cookie(9, 0.055),
  cookie12: cookie(12, 0.045),
  sunny: cookie(8, 0.1),
  clover: petals(4, 0.52, 0.5, Math.PI / 4),
  flower: petals(5, 0.6, 0.47),
  clover8: petals(8, 0.76, 0.33),
  burst: polygon((a) => 1 + 0.16 * (1 - 2 * Math.abs(((a * 12) / (2 * Math.PI) + 1000) % 1 - 0.5) * 2)),
  square: soft(4, 9),
  gem: soft(6, 16),
  pentagon: soft(5, 14, Math.PI / 5),
  triangle: soft(3, 8, Math.PI / 3),
  diamond: soft(4, 12, Math.PI / 4),
} as const
export type ShapeName = keyof typeof shapes

/** `clip-path: var(--s-cookie7)` anywhere. */
export function installShapes() {
  for (const [n, p] of Object.entries(shapes)) document.documentElement.style.setProperty(`--s-${n}`, p)
}

/** The same shape for the same id, so an item is recognised by it. */
export function shapeOf(id: string): ShapeName {
  const some: ShapeName[] = ['cookie9', 'clover', 'cookie7', 'flower', 'cookie4', 'sunny', 'clover8', 'gem', 'cookie6', 'pentagon']
  let h = 0
  for (const c of id) h = (h * 31 + c.charCodeAt(0)) | 0
  return some[Math.abs(h) % some.length]
}
