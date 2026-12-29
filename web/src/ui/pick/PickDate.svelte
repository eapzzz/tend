<script lang="ts">
  import { clock } from '../../lib/clock.svelte'
  import { addDays, dayShort, weekdayOf } from '../../lib/dates'
  import type { Day } from '../../lib/model'
  import Calendar from '../Calendar.svelte'
  import Icon from '../Icon.svelte'

  /** Quick choices first, that is what you pick most of the time; then the month. */
  let { value, none, onpick }: { value: Day | undefined; none: string; onpick: (d: Day | undefined) => void } = $props()
  const today = $derived(clock.today)
  const wd = $derived(weekdayOf(today))
  const quick = $derived([
    { label: 'Dziś', icon: 'today', d: today },
    { label: 'Jutro', icon: 'event_upcoming', d: addDays(today, 1) },
    { label: 'Weekend', icon: 'coffee', d: addDays(today, wd <= 6 ? 6 - wd : 0) },
    { label: 'Poniedziałek', icon: 'calendar_today', d: addDays(today, 8 - wd) },
  ])
</script>

<div class="quick">
  {#each quick as q (q.label)}
    <button type="button" class={['tap', { on: q.d === value }]} onclick={() => onpick(q.d)}><Icon name={q.icon} size={20} fill={q.d === value} /><span class="t-chip">{q.label}</span><span class="t-small">{dayShort(q.d)}</span></button>
  {/each}
</div>
<Calendar {value} {onpick} busy />
{#if value}<button type="button" class="tap none t-chip" onclick={() => onpick(undefined)}><Icon name="close" size={18} />{none}</button>{/if}

<style>
  .quick { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; padding: 4px 4px 10px; }
  .quick button { display: grid; grid-template-columns: auto 1fr; column-gap: 10px; align-items: center; padding: 8px 12px; border-radius: 14px; background: var(--card); transition: border-radius var(--fast), background-color var(--fx); }
  .quick button :global(.icon) { grid-row: span 2; color: var(--primary); }
  .quick button:hover { border-radius: 22px; }
  .quick .on { background: var(--primary-container); color: var(--on-primary-container); border-radius: 22px; }
  .on .t-small { color: inherit; opacity: 0.8; }
  .none { display: flex; align-items: center; justify-content: center; gap: 8px; width: 100%; height: 42px; margin-top: 6px; border-radius: 21px; color: var(--text2); }
</style>
