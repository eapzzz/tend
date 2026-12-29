<script lang="ts">
  import { clock } from '../../lib/clock.svelte'
  import { hhmm, minutesOf } from '../../lib/dates'
  import type { Task } from '../../lib/model'
  import Chip from '../Chip.svelte'
  import TimeWheel from '../TimeWheel.svelte'

  let { task: t, onchange }: { task: Partial<Task>; onchange: (change: Partial<Task>) => void } = $props()
  const len = $derived(t.durationMin ?? 0)
  const lengths = $derived([...new Set([0, 5, 15, 30, 45, 60, 90, 120, ...(len ? [len] : [])])].sort((a, b) => a - b))
  const name = (m: number) => (m === 0 ? 'Chwila' : m < 60 ? `${m} min` : m % 60 === 0 ? `${m / 60} godz.` : m % 30 === 0 ? `${m / 60}`.replace('.', ',') + ' godz.' : `${Math.floor(m / 60)} godz. ${m % 60} min`)
  const start = $derived(t.plannedTime ? minutesOf(t.plannedTime) : Math.min(1425, Math.ceil((clock.minute + 1) / 15) * 15))
  // Opening the clock is already a choice of the next quarter; leaving it takes one press.
  // svelte-ignore state_referenced_locally
  if (!t.plannedTime) onchange({ plannedTime: hhmm(start) })
</script>

<div class="time">
  <TimeWheel value={start} {len} onchange={(m) => onchange({ plannedTime: hhmm(m) })} />
  <div class="chips">
    {#each lengths as m (m)}<Chip label={name(m)} on={len === m} check small onclick={() => onchange({ durationMin: m || undefined })} />{/each}
  </div>
  <p class="t-small">{len ? `Od ${hhmm(start)} do ${hhmm(start + len)}.` : 'Chwila to punkt w czasie, bez długości: telefon, leki, wyjście z domu.'}</p>
  <Chip label="Bez godziny" icon="close" small onclick={() => onchange({ plannedTime: undefined })} />
</div>

<style>
  .time { width: 316px; padding: 4px; display: flex; flex-direction: column; gap: 12px; align-items: flex-start; }
  .time > :global(.wheel) { width: 100%; }
  .chips { display: flex; flex-wrap: wrap; gap: 6px; }
  p { min-height: 2.7em; }
</style>
