import type { TransitionConfig } from 'svelte/transition'
import { reduced, spring } from './motion'

/** A screen arrives from the side its place in the dock is on. */
export function screen(_: Element, { dir }: { dir: number }): TransitionConfig {
  const { duration, easing } = spring('spatial')
  return { delay: reduced() ? 0 : 30, duration, easing, css: (t, u) => `transform: translateY(${dir * 36 * u}px) scale(${0.985 + 0.015 * t}); opacity: ${Math.min(1, Math.max(0, t * 1.8))}` }
}
/** The one before it fades as it stood, also when the right column came or went and there is another width now. */
export function gone(node: Element): TransitionConfig {
  const { width } = node.getBoundingClientRect()
  return { duration: reduced() ? 1 : 110, css: (t) => `opacity: ${t}; width: ${width}px` }
}
