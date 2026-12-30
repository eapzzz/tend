import { tick } from 'svelte'
import type { AnimationConfig } from 'svelte/animate'
import type { TransitionConfig } from 'svelte/transition'

// One spring per job, the same numbers as Motion.kt on the phone: [damping ratio, stiffness].
export const SPRINGS = {
  /** Small things under the cursor: buttons, chips, checks. */
  fast: [0.6, 800],
  /** Things that travel: cards, panes, dragged pills. */
  spatial: [0.8, 380],
  /** Whole screens. */
  slow: [0.8, 200],
  /** The gliding mark of what is chosen. */
  glide: [0.65, 500],
  /** Colour and opacity never overshoot. */
  fx: [1, 1600],
  fxslow: [1, 500],
} as const
export type SpringName = keyof typeof SPRINGS

/** Position at [t] seconds of a spring let go at 0 and pulled to 1. */
function at(ratio: number, stiffness: number, t: number): number {
  const w = Math.sqrt(stiffness)
  if (ratio >= 1) return 1 - Math.exp(-w * t) * (1 + w * t)
  const wd = w * Math.sqrt(1 - ratio * ratio)
  return 1 - Math.exp(-ratio * w * t) * (Math.cos(wd * t) + ((ratio * w) / wd) * Math.sin(wd * t))
}

/** Seconds until the spring stays within 0.2 % of its goal. */
const rest = (ratio: number, stiffness: number) => (ratio >= 1 ? 9.2 : 6.2 / ratio) / Math.sqrt(stiffness)

export const reduced = () => document.documentElement.dataset.motion === 'less'

/** For Svelte transitions and WAAPI: how long, and the curve as a function of 0..1. */
export function spring(name: SpringName) {
  const [r, k] = SPRINGS[name]
  const s = rest(r, k)
  return { duration: reduced() ? 1 : s * 1000, easing: (t: number) => (t >= 1 ? 1 : at(r, k, t * s)) }
}

const linear = (name: SpringName) => {
  const { easing } = spring(name)
  return `linear(${Array.from({ length: 41 }, (_, i) => +easing(i / 40).toFixed(4)).join(',')})`
}
const curves = Object.fromEntries((Object.keys(SPRINGS) as SpringName[]).map((n) => [n, linear(n)])) as Record<SpringName, string>
/** WAAPI options. */
export const timing = (name: SpringName, delay = 0): KeyframeAnimationOptions => ({ duration: spring(name).duration, easing: curves[name], delay: reduced() ? 0 : delay, fill: 'backwards' })

/** `transition: transform var(--fast)` in any stylesheet. */
export function installSprings(less: boolean) {
  const root = document.documentElement
  root.dataset.motion = less ? 'less' : 'full'
  for (const n of Object.keys(SPRINGS) as SpringName[]) { root.style.setProperty(`--${n}`, `${Math.round(spring(n).duration)}ms ${curves[n]}`); root.style.setProperty(`--ease-${n}`, curves[n]) }
}

// Svelte transitions

/** `transition:` never says which way it goes, but what is on its way out has already been made inert. */
export const leaving = (node: Element, direction?: 'in' | 'out' | 'both') => direction === 'out' || (direction === 'both' && (node as HTMLElement).inert)

interface Pop { from?: number; x?: number; y?: number; delay?: number; spring?: SpringName }
/** In: grows and settles. Out: gone quickly, without a bounce. */
export function pop(node: Element, { from = 0.8, x = 0, y = 0, delay = 0, spring: name = 'fast' }: Pop = {}, { direction }: { direction?: 'in' | 'out' | 'both' } = {}): TransitionConfig {
  const out = leaving(node, direction)
  const { duration, easing } = spring(out ? 'fx' : name)
  // Something half see-through (a past task, one just dragged away) stays so instead of flashing in full.
  const full = parseFloat(getComputedStyle(node).opacity) || 1
  return {
    delay: out || reduced() ? 0 : delay, duration, easing,
    css: (t, u) => `transform: translate(${x * u}px, ${y * u}px) scale(${from + (1 - from) * t})` +
      // Once in view its own opacity takes over, which may have changed meanwhile.
      (!out && t * 2.2 >= 1 ? '' : `; opacity: ${full * Math.max(0, out ? Math.min(1, t) : t * 2.2)}`),
  }
}

/** A row making room for itself, or closing the gap it leaves. */
export function fold(node: Element, { delay = 0, axis = 'y' }: { delay?: number; axis?: 'x' | 'y' } = {}): TransitionConfig {
  const s = getComputedStyle(node)
  const [size, a, b] = axis === 'y' ? (['height', 'Top', 'Bottom'] as const) : (['width', 'Left', 'Right'] as const)
  const px = (v: string) => parseFloat(v) || 0
  const len = px(s[size]), pa = px(s[`padding${a}`]), pb = px(s[`padding${b}`]), ma = px(s[`margin${a}`]), mb = px(s[`margin${b}`])
  const low = (v: string) => v.toLowerCase()
  const { duration, easing } = spring('spatial')
  // The space its list keeps between rows comes and goes with the row, not in one step at the end.
  const gap = node.parentElement ? px(getComputedStyle(node.parentElement)[axis === 'y' ? 'rowGap' : 'columnGap']) : 0
  return {
    delay: reduced() ? 0 : delay, duration, easing,
    css: (t) => {
      const k = Math.max(0, t)
      return `overflow: hidden; opacity: ${Math.min(1, k * 1.6)}; ${size}: ${len * k}px; min-${size}: 0; padding-${low(a)}: ${pa * k}px; padding-${low(b)}: ${pb * k}px; margin-${low(a)}: ${ma * k}px; margin-${low(b)}: ${mb * k - gap * Math.max(0, 1 - k)}px`
    },
  }
}

/** A whole screen opening as a circle out of [x], [y], and closing back into it. */
export function reveal(node: Element, { x, y }: { x: number; y: number }, { direction }: { direction?: 'in' | 'out' | 'both' } = {}): TransitionConfig {
  const far = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y)) + 20
  const out = leaving(node, direction)
  return { duration: reduced() ? 1 : out ? 340 : 620, easing: (t) => (out ? t * t : 1 - (1 - t) ** 3.2), css: (t) => `clip-path: circle(${far * t}px at ${x}px ${y}px)` }
}

/**
 * `animate:` for rows that also `fold`. A row that comes or goes already moves its neighbours by its
 * height, so this one looks where a row stands only after the folds have begun: with `animate:flip`
 * the neighbours moved twice and jumped over each other. The rows need the class `folds`.
 */
export const settle = ((node: Element, { from }: { from: DOMRect }) => () => {
  const to = node.getBoundingClientRect()
  const x = from.left - to.left, y = from.top - to.top
  if (Math.abs(x) + Math.abs(y) < 0.5) return { duration: 0 }
  return { ...spring('spatial'), css: (_: number, u: number) => `transform: translate(${x * u}px, ${y * u}px)` }
}) as unknown as (node: Element, rects: { from: DOMRect; to: DOMRect }) => AnimationConfig

/** For a grid or wrapping chips: when a whole row comes or goes, what stands below glides instead of jumping. */
export function glide(node: HTMLElement) {
  node.style.alignContent = 'start'
  let height = node.offsetHeight, width = node.offsetWidth, run: Animation | undefined
  const look = () => {
    if (run) return
    const from = height, resized = width !== node.offsetWidth
    height = node.offsetHeight; width = node.offsetWidth
    if (resized || Math.abs(from - height) < 1) return
    run = node.animate([{ height: `${from}px` }, { height: `${height}px` }], timing('spatial'))
    // Another card may have come or gone meanwhile.
    run.onfinish = () => { run = undefined; look() }
  }
  const ro = new ResizeObserver(look)
  ro.observe(node)
  return () => { ro.disconnect(); run?.cancel() }
}

/** Options for `animate:flip`. */
export const flipOpts = () => { const { duration, easing } = spring('spatial'); return { duration: () => duration, easing } }

/**
 * A spring steered from code, for what follows the cursor. It keeps its speed when the goal moves,
 * so a caught and thrown thing never jumps.
 */
export class Follow {
  value: number
  velocity = 0
  goal: number
  constructor(start: number, public ratio = 0.8, public stiffness = 600) { this.value = this.goal = start }
  step(dt: number) {
    // Fixed small steps: stable however long the frame took.
    for (let left = Math.min(dt, 0.064); left > 0; left -= 0.004) {
      const h = Math.min(left, 0.004)
      this.velocity += (-this.stiffness * (this.value - this.goal) - 2 * this.ratio * Math.sqrt(this.stiffness) * this.velocity) * h
      this.value += this.velocity * h
    }
  }
  get resting() { return Math.abs(this.value - this.goal) < 0.1 && Math.abs(this.velocity) < 2 }
}

/** Calls [work] every frame with the seconds since the last one, until it answers false. */
export function frames(work: (dt: number) => boolean | void): () => void {
  let last = performance.now(), id = requestAnimationFrame(function run(now) {
    const go = work((now - last) / 1000)
    last = now
    if (go !== false) id = requestAnimationFrame(run)
  })
  return () => cancelAnimationFrame(id)
}

/** The whole page turning into its new look (View Transitions), or just the change. */
export function morph(change: () => void, kind: string) {
  if (!document.startViewTransition || reduced() || document.hidden) return change()
  document.documentElement.dataset.morph = kind
  const vt = document.startViewTransition(change)
  vt.ready.catch(() => {})
  vt.finished.catch(() => {}).finally(() => { delete document.documentElement.dataset.morph })
}

/**
 * Between day, week and month every task travels from its old place to the new one. The real elements
 * move, not pictures of them: with dozens of tasks View Transitions took 40 ms a frame.
 */
export async function travel(change: () => void) {
  if (reduced()) return change()
  const seen = (r: DOMRect) => r.width && r.bottom > 0 && r.top < innerHeight
  const all = () => document.querySelectorAll<HTMLElement>('main [data-land]')
  const was = new Map<string, DOMRect>()
  for (const n of all()) { const r = n.getBoundingClientRect(); if (seen(r) && !was.has(n.dataset.land!)) was.set(n.dataset.land!, r) }
  const root = document.documentElement
  root.dataset.travel = ''
  change()
  await tick()
  const moves: [HTMLElement, DOMRect, DOMRect][] = []
  for (const n of all()) {
    const a = was.get(n.dataset.land!), b = n.getBoundingClientRect()
    if (!a || !seen(b)) continue
    was.delete(n.dataset.land!)
    if (Math.abs(a.left - b.left) + Math.abs(a.top - b.top) > 2) moves.push([n, a, b])
  }
  const still = { zIndex: 6, transformOrigin: '0 50%' }
  const flights = moves.map(([n, a, b]) => n.animate([
    { ...still, opacity: 1, transform: `translate(${a.left - b.left}px, ${a.top + a.height / 2 - b.top - b.height / 2}px) scale(${Math.max(0.6, Math.min(1.5, a.height / b.height))})` },
    { ...still, transform: 'none' },
  ], timing('spatial')).finished)
  Promise.allSettled(flights).then(() => { delete root.dataset.travel })
}
