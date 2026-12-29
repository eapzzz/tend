<script lang="ts">
  import { clock } from '../lib/clock.svelte'
  import { addDays, dayNumber, long, monthShort, cap, weekStart } from '../lib/dates'
  import type { Day } from '../lib/model'

  /** Days as a field of small shapes, week by week; a day with something in it grows into its colour. */
  let { counts, weeks = 26, word, onday, shape = 'cookie6' }: {
    counts: Map<Day, number>; weeks?: number
    /** "3 zadania" for the tip. */
    word: (n: number) => string
    onday?: (d: Day) => void; shape?: string
  } = $props()
  const start = $derived(addDays(weekStart(clock.today), -7 * (weeks - 1)))
  const max = $derived(Math.max(1, ...counts.values()))
  const cols = $derived(Array.from({ length: weeks }, (_, w) => {
    const first = addDays(start, w * 7)
    return { w, month: dayNumber(first) <= 7 ? monthShort(first) : '', days: Array.from({ length: 7 }, (_, d) => addDays(first, d)).filter((d) => d <= clock.today) }
  }))
</script>

<div class="heat" style="--n:{weeks}">
  {#each cols as c (c.w)}
    <div class="col" style="--i:{c.w}">
      <span class="t-small m">{c.month}</span>
      {#each c.days as d (d)}
        {const n = $derived(counts.get(d) ?? 0)}
        <button type="button" tabindex="-1" class={['cell', { on: n, today: d === clock.today, press: onday }]} disabled={!onday && !n} aria-label="{cap(long(d))}: {word(n)}" data-tip="{cap(long(d))}{n ? `, ${word(n)}` : ''}" onclick={() => onday?.(d)}>
          <i style="--v:{0.35 + 0.65 * (n / max)};{n ? `clip-path:var(--s-${shape})` : ''}"></i>
        </button>
      {/each}
    </div>
  {/each}
</div>

<style>
  .heat { display: grid; grid-template-columns: repeat(var(--n), minmax(0, 1fr)); container-type: inline-size; }
  .col { min-width: 0; animation: up var(--spatial) calc(var(--i) * 9ms) backwards; }
  @keyframes up { from { transform: translateY(14px); opacity: 0; } }
  .m { display: block; height: 18px; white-space: nowrap; color: var(--text3); }
  .cell { width: 100%; aspect-ratio: 1; display: grid; place-items: center; padding: 0; cursor: default; }
  .press { cursor: pointer; }
  i { width: 78%; height: 78%; border-radius: 34%; background: var(--control); opacity: 0.55; transform: scale(0.72); transition: transform var(--fast), background-color var(--fx), clip-path var(--spatial), border-radius var(--fast), opacity var(--fx); clip-path: var(--s-circle); }
  .on i { background: color-mix(in srgb, var(--c) calc(var(--v) * 100%), var(--c-box)); opacity: 1; transform: scale(1.05); }
  .today i { background: var(--text2); opacity: 1; }
  .today.on i { background: var(--c); }
  .cell:hover i { transform: scale(1.4); opacity: 1; }
  .press:hover:not(.on) i { background: var(--c-box); }
  .press:active i { transform: scale(0.8); }
</style>
