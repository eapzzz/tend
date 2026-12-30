<script lang="ts">
  import { clock } from '../../lib/clock.svelte'
  import { hhmm, minutesOf } from '../../lib/dates'
  import { durationLabel, look } from '../../lib/look.svelte'
  import type { Task } from '../../lib/model'
  import Chip from '../Chip.svelte'
  import Icon from '../Icon.svelte'
  import IconButton from '../IconButton.svelte'
  import TimeWheel from '../TimeWheel.svelte'

  /** [follows] marks an hour nobody chose by hand: it moves along when the day changes. */
  let { task: t, id, onchange }: { task: Partial<Task>; id?: string; onchange: (change: Partial<Task>, follows?: boolean) => void } = $props()
  const day = $derived(t.plannedDate ?? clock.today)
  const len = $derived(t.durationMin ?? 0)
  const lengths = [0, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240]
  const name = (m: number) => (m === 0 ? 'Chwila' : m < 60 ? `${m} min` : `${`${m / 60}`.replace('.', ',')} godz.`)
  const start = $derived(t.plannedTime ? minutesOf(t.plannedTime) : look.first(day))
  // Opening the clock is already a choice of the first good hour; leaving it takes one press.
  // svelte-ignore state_referenced_locally
  if (!t.plannedTime) onchange({ plannedTime: hhmm(start) }, true)

  const first = $derived(look.first(day))
  const awake = $derived(day === clock.today && clock.minute >= (look.bounds(day)?.wakeMin ?? 0))
  const free = $derived(look.free(day, len || 30, id))
  const quick: { label: string; icon: string; at: number | null; follows?: boolean }[] = $derived([
    { ...(awake ? { label: 'Zaraz', icon: 'schedule' } : { label: 'Po pobudce', icon: 'wb_twilight' }), at: first, follows: true },
    { label: 'Wolna luka', icon: 'event_available', at: free },
    { label: 'Po południu', icon: 'wb_sunny', at: 15 * 60 },
    { label: 'Wieczorem', icon: 'bedtime', at: 19 * 60 },
  ])
  /** Five minutes at a time, to the nearest five first. */
  const stretch = (by: number) => { const m = by > 0 ? Math.floor(len / 5) * 5 + 5 : Math.ceil(len / 5) * 5 - 5; onchange({ durationMin: Math.max(0, Math.min(1440 - start, m)) || undefined }) }
</script>

<div class="time">
  <div class="quick">
    {#each quick as q (q.label)}
      {const off = $derived(q.at === null || q.at < first)}
      <button type="button" class={['tap', { on: !off && q.at === start }]} disabled={off} onclick={() => onchange({ plannedTime: hhmm(q.at!) }, q.follows)}>
        <Icon name={q.icon} size={20} fill={!off && q.at === start} /><b class="num">{q.at === null ? 'brak' : hhmm(q.at)}</b><span>{q.label}</span>
      </button>
    {/each}
  </div>
  <TimeWheel value={start} {len} onchange={(m) => onchange({ plannedTime: hhmm(m) })} />
  <div class="step">
    <IconButton icon="remove" label="Krócej o 5 min" kind="tonal" disabled={!len} onclick={() => stretch(-1)} />
    <span aria-live="polite"><b class="t-row num">{len ? durationLabel(len) : 'Chwila'}</b><span class="t-small num">{len ? `do ${hhmm(start + len)}` : 'punkt w czasie, bez długości'}</span></span>
    <IconButton icon="add" label="Dłużej o 5 min" kind="tonal" onclick={() => stretch(1)} />
  </div>
  <div class="lens">
    {#each lengths as m (m)}<button type="button" class={['tap t-chip', { on: len === m }]} aria-pressed={len === m} onclick={() => onchange({ durationMin: m || undefined })}>{name(m)}</button>{/each}
  </div>
  <Chip label="Bez godziny" icon="close" small onclick={() => onchange({ plannedTime: undefined })} />
</div>

<style>
  .time { width: 340px; max-width: 100%; padding: 4px; display: flex; flex-direction: column; gap: 12px; align-items: flex-start; }
  .time > :global(.wheel) { width: 100%; }
  /* Cells keep their size whatever is chosen, so nothing under the pointer moves. */
  .quick, .lens { width: 100%; display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 6px; }
  .quick button, .lens button { border-radius: 12px; background: var(--control); transition: border-radius var(--fast), background-color var(--fx), color var(--fx), transform var(--fast), opacity var(--fx); }
  .quick button { display: grid; justify-items: center; gap: 1px; padding: 9px 2px 8px; font-size: 12px; }
  .quick span { color: var(--text2); }
  .quick b { font-size: 15px; font-weight: 750; }
  .lens button { height: 38px; padding: 0; text-align: center; }
  .quick button:active, .lens button:active { transform: scale(0.96); }
  .quick button:disabled { opacity: 0.4; }
  .quick .on { border-radius: 22px; background: var(--secondary-container); color: var(--on-secondary-container); }
  .quick .on span { color: inherit; }
  .lens .on { border-radius: 19px; background: var(--primary); color: var(--on-primary); }
  .step { width: 100%; display: flex; align-items: center; justify-content: space-between; }
  .step > span { text-align: center; }
  .step b, .step .t-small { display: block; }
</style>
