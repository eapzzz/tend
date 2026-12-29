<script lang="ts">
  import { daysTwo, weekdayOf } from '../../lib/dates'
  import { clock } from '../../lib/clock.svelte'
  import type { Repeat, Task } from '../../lib/model'
  import { repeatLabel } from '../../lib/words'
  import IconButton from '../IconButton.svelte'
  import MenuItem from '../MenuItem.svelte'
  import Rolling from '../Rolling.svelte'
  import Switch from '../Switch.svelte'
  import { fold } from '../../lib/motion'

  let { task: t, rule, onchange }: { task: Partial<Task>; rule: Repeat | undefined; onchange: (change: Partial<Task>) => void } = $props()
  const start = $derived(weekdayOf(t.plannedDate ?? clock.today))
  const set = (r: Repeat) => onchange({ repeat: r, plannedDate: t.plannedDate ?? clock.today })
  const freqs = [['DAILY', 'Codziennie'], ['WEEKLY', 'Co tydzień'], ['MONTHLY', 'Co miesiąc']] as const
  function toggle(wd: number) {
    const now = rule!.weekdays ?? [start]
    const next = now.includes(wd) ? now.filter((x) => x !== wd) : [...now, wd]
    // The day of the task alone needs no list, and then the rule follows when the task moves.
    if (next.length) set({ ...rule!, weekdays: next.length === 1 && next[0] === start ? undefined : next.sort((a, b) => a - b) })
  }
</script>

<div class="rep">
  <MenuItem icon="trip_origin" label="Raz" on={!rule} onclick={() => onchange({ repeat: undefined })} />
  {#each freqs as [f, label] (f)}<MenuItem icon="repeat" {label} on={rule?.freq === f} onclick={() => set({ freq: f })} />{/each}
  {#if rule}
    <div class="more" transition:fold>
      {#if rule.freq === 'WEEKLY' && !rule.afterDone}
        <div class="days">{#each daysTwo as d, i (d)}<button type="button" class={['tap t-chip', { on: (rule.weekdays ?? [start]).includes(i + 1) }]} aria-pressed={(rule.weekdays ?? [start]).includes(i + 1)} onclick={() => toggle(i + 1)}>{d}</button>{/each}</div>
      {/if}
      <div class="r"><span class="t-row">Co ile</span>
        <IconButton icon="remove" label="Krótszy odstęp" kind="tonal" size={34} disabled={(rule.every ?? 1) <= 1} onclick={() => set({ ...rule, every: (rule.every ?? 1) - 1 })} />
        <b class="t-title"><Rolling n={rule.every ?? 1} /></b>
        <IconButton icon="add" label="Dłuższy odstęp" kind="tonal" size={34} onclick={() => set({ ...rule, every: Math.min(30, (rule.every ?? 1) + 1) })} /></div>
      <div class="r"><span class="t-row">Licz od zrobienia</span><Switch label="Licz od zrobienia" on={!!rule.afterDone} onchange={(v) => set({ ...rule, afterDone: v || undefined })} /></div>
      <p class="t-small">{repeatLabel(rule, t.plannedDate ?? clock.today)}</p>
    </div>
  {/if}
</div>

<style>
  .rep { width: 300px; }
  .more { padding: 8px 6px 4px; display: flex; flex-direction: column; gap: 12px; }
  .r { display: flex; align-items: center; gap: 10px; padding-left: 8px; }
  .r span:first-child { flex: 1; }
  .r b { width: 24px; text-align: center; }
  .days { display: grid; grid-template-columns: repeat(7, 1fr); gap: 4px; }
  .days button { height: 40px; border-radius: 11px; background: var(--card); text-align: center; color: var(--text2); transition: border-radius var(--fast), background-color var(--fx), color var(--fx); }
  .days .on { background: var(--primary); color: var(--on-primary); border-radius: 20px; }
  p { padding: 0 8px 4px; }
</style>
