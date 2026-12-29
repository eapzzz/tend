<script lang="ts">
  import { clock } from '../../lib/clock.svelte'
  import { plural } from '../../lib/look.svelte'

  /** A day as a clock face with 24 hours: the longer the ray, the more was finished at that hour. */
  let { hours }: { hours: number[] } = $props()
  const S = 300, IN = 74, OUT = 124
  const max = $derived(Math.max(1, ...hours))
  const best = $derived(hours.indexOf(Math.max(...hours)))
  let over: number | null = $state(null)
  const at = $derived(over ?? best)
  const xy = (h: number, r: number) => { const a = ((h + 0.5) / 24) * Math.PI * 2; return [S / 2 + r * Math.sin(a), S / 2 - r * Math.cos(a)] as const }
  const label = (h: number) => { const a = (h / 24) * Math.PI * 2; return [S / 2 + 140 * Math.sin(a), S / 2 - 140 * Math.cos(a) + 4] as const }
  const word = (n: number) => `${n} ${plural(n, 'rzecz', 'rzeczy', 'rzeczy')}`
</script>

<!-- svelte-ignore a11y_no_static_element_interactions -->
<svg viewBox="0 0 {S} {S}" onpointerleave={() => (over = null)} role="img" aria-label="Najwięcej kończysz o {best}:00">
  <circle class="face" cx={S / 2} cy={S / 2} r="60" />
  {#each hours as n, h (h)}
    {const [x1, y1] = $derived(xy(h, IN))}
    {const [x2, y2] = $derived(xy(h, IN + 1 + (OUT - IN) * (n / max)))}
    {const [x3, y3] = $derived(xy(h, OUT))}
    <line class="slot" {x1} {y1} x2={x3} y2={y3} />
    {#if n}<line class={['ray', { on: h === at }]} style="--i:{h}" pathLength="1" {x1} {y1} {x2} {y2} />{/if}
    <line class="hit" {x1} {y1} x2={x3} y2={y3} onpointerenter={() => (over = h)} />
  {/each}
  {#each [0, 6, 12, 18] as h (h)}{const [x, y] = label(h)}<text class="h" {x} {y}>{h}</text>{/each}
  {const [nx, ny] = $derived(xy(clock.minute / 60 - 0.5, 66))}
  <circle class="now" cx={nx} cy={ny} r="4" />
  <text class="big" x={S / 2} y={S / 2 + 4}>{at}:00</text>
  <text class="sub" x={S / 2} y={S / 2 + 24}>{word(hours[at])}</text>
</svg>

<style>
  svg { width: 100%; max-width: 330px; display: block; margin: auto; overflow: visible; }
  .face { fill: color-mix(in srgb, var(--c) 14%, transparent); }
  line { stroke-width: 11; stroke-linecap: round; }
  .slot { stroke: color-mix(in srgb, var(--c) 10%, transparent); }
  .ray { stroke: color-mix(in srgb, var(--c) 55%, var(--c-box)); stroke-dasharray: 1; animation: grow var(--slow) calc(var(--i) * 26ms) backwards; transition: stroke var(--fx), stroke-width var(--fast); }
  @keyframes grow { from { stroke-dashoffset: 1; opacity: 0; } }
  .ray.on { stroke: var(--c); stroke-width: 14; }
  .hit { stroke: transparent; stroke-width: 18; }
  .now { fill: var(--c); }
  text { text-anchor: middle; fill: currentColor; --opsz: 32; --rond: 100; }
  .h { font-size: 12px; font-weight: 700; opacity: 0.65; }
  .big { font-size: 30px; font-weight: 900; }
  .sub { font-size: 12.5px; font-weight: 650; opacity: 0.8; }
</style>
