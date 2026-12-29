<script lang="ts">
  import { untrack } from 'svelte'
  import { Follow, frames, reduced } from '../lib/motion'
  /** The straight sister of WavyRing: the done part ripples, the rest is a plain line with a dot at its end. */
  let { part, stroke = 8, amp = 4, length = 44, live = true, dot = true }: { part: number; stroke?: number; amp?: number; length?: number; live?: boolean; dot?: boolean } = $props()
  let w = $state(0)
  let wave: SVGPathElement | undefined = $state()
  let rest: SVGPathElement | undefined = $state()
  const h = $derived(stroke + amp * 2)
  const p = new Follow(untrack(() => (reduced() ? part : 0)), 0.9, 60)

  function draw(phase: number) {
    const v = Math.min(1, Math.max(0, p.value)), a = stroke / 2, end = a + (w - stroke) * v, y = stroke / 2 + amp
    const high = amp * Math.min(1, v * 12, (1 - v) * 14 + 0.35)
    let d = `M${a} ${y}`
    // The wave starts and ends on the axis.
    for (let x = a; x < end; x += 3) d += `L${x.toFixed(1)} ${(y + high * Math.min(1, (x - a) / 14, (end - x) / 14) * Math.sin((x / length) * Math.PI * 2 - phase)).toFixed(2)}`
    wave?.setAttribute('d', v > 0.002 ? `${d}L${end.toFixed(1)} ${y}` : '')
    const from = v > 0.002 ? end + stroke * 1.8 : a
    rest?.setAttribute('d', from < w - a ? `M${from.toFixed(1)} ${y}L${w - a} ${y}` : '')
  }
  // Kept across a moving [part], or the ripple would jump back with every step.
  let t = 0
  $effect(() => {
    p.goal = part
    if (!wave || !w) return
    if (reduced()) { p.value = part; draw(0); return }
    const ripple = live
    return frames((dt) => {
      p.step(dt); t += dt
      if (Math.abs(p.value - p.goal) < 0.001 && Math.abs(p.velocity) < 0.01 && !ripple) { p.value = p.goal; draw(0); return false }
      draw(t * 2.6)
    })
  })
</script>

<div class="line" bind:clientWidth={w} style="height:{h}px">
  <svg width={w} height={h} fill="none" stroke-width={stroke} stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path class="rest" bind:this={rest} /><path class="wave" bind:this={wave} />{#if dot && part < 0.97}<circle cx={w - stroke / 2} cy={h / 2} r={Math.max(1.5, stroke / 5)} />{/if}</svg>
</div>

<style>
  .line { position: relative; width: 100%; min-width: 0; overflow: hidden; }
  svg { position: absolute; inset: 0; }
  .wave { stroke: var(--c); }
  .rest { stroke: color-mix(in srgb, var(--c) 24%, transparent); }
  circle { fill: var(--c); }
</style>
