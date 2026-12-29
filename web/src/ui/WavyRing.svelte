<script lang="ts">
  import { untrack, type Snippet } from 'svelte'
  import { Follow, frames, reduced } from '../lib/motion'

  /** Material's wavy progress: the part that is done ripples and flows, the rest lies still. */
  let { part, size = 160, stroke = 8, waves = 14, amp = 4, live = true, children }: { part: number; size?: number; stroke?: number; waves?: number; amp?: number; live?: boolean; children?: Snippet } = $props()
  let wave: SVGPathElement | undefined = $state()
  let rest: SVGPathElement | undefined = $state()
  // The ring fills from nothing when it appears, and glides when its value jumps.
  const p = new Follow(untrack(() => (reduced() ? part : 0)), 0.9, 70)
  interface Shape { r: number; c: number; stroke: number; waves: number; amp: number; ripple: boolean }

  function draw(phase: number, { r, c, stroke, waves, amp, ripple }: Shape) {
    const point = (a: number, rr: number) => `${(c + rr * Math.sin(a)).toFixed(2)} ${(c - rr * Math.cos(a)).toFixed(2)}`
    const v = Math.min(1, Math.max(0, p.value)), turn = Math.PI * 2, end = v * turn
    const gap = v > 0.004 ? (stroke * 1.75) / r : 0
    const n = Math.max(2, Math.ceil(v * waves * 12))
    // Waves are low at both ends of a short arc and near a full turn, so the ring closes cleanly.
    const h = ripple ? amp * Math.min(1, v * 8, (1 - v) * 14 + 0.25) : 0
    let d = ''
    for (let i = 0; i <= n; i++) { const a = (end * i) / n; d += `${i ? 'L' : 'M'}${point(a, r + h * Math.sin(waves * a - phase))}` }
    wave?.setAttribute('d', v > 0.002 ? d : '')
    const from = end + gap, to = turn - gap
    rest?.setAttribute('d', to - from > 0.02 ? (v > 0.004 ? `M${point(from, r)}A${r} ${r} 0 ${to - from > Math.PI ? 1 : 0} 1 ${point(to, r)}` : `M${point(0, r)}A${r} ${r} 0 1 1 ${point(Math.PI, r)}A${r} ${r} 0 1 1 ${point(0, r)}`) : '')
  }

  // Kept across a moving [part], or the ripple would jump back with every step.
  let t = 0, skip = 0
  $effect(() => {
    p.goal = part
    if (!wave || !rest) return
    // Read once: the last frames run while the parent is already going away.
    const shape = { r: size / 2 - stroke / 2 - amp, c: size / 2, stroke, waves, amp, ripple: live }
    if (reduced()) { p.value = part; draw(0, shape); return }
    return frames((dt) => {
      p.step(dt); t += dt
      // Half of the frames are enough for a slow ripple.
      if (p.resting || Math.abs(p.value - p.goal) < 0.001) { if (!shape.ripple) { p.value = p.goal; draw(0, shape); return false } if (++skip % 2) return }
      draw(t * 2.2, shape)
    })
  })
</script>

<div class="ring" style="width:{size}px;height:{size}px">
  <svg viewBox="0 0 {size} {size}" fill="none" stroke-width={stroke} stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
    <path class="rest" bind:this={rest} /><path class="wave" bind:this={wave} />
  </svg>
  <span class="in">{@render children?.()}</span>
</div>

<style>
  .ring { position: relative; display: grid; place-items: center; flex: none; }
  .ring > * { grid-area: 1 / 1; }
  svg { width: 100%; height: 100%; overflow: visible; }
  .wave { stroke: var(--c); }
  .rest { stroke: color-mix(in srgb, var(--c) 24%, transparent); }
  .in { display: grid; }
</style>
