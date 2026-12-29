import type { TransitionConfig } from 'svelte/transition'
import { reduced, spring } from './motion'

/** A screen arrives from the side its place in the dock is on. */
export function screen(_: Element, { dir }: { dir: number }): TransitionConfig {
  const { duration, easing } = spring('spatial')
  return { delay: reduced() ? 0 : 60, duration, easing, css: (t, u) => `transform: translateY(${dir * 36 * u}px) scale(${0.985 + 0.015 * t}); opacity: ${Math.min(1, Math.max(0, t * 1.6))}` }
}
