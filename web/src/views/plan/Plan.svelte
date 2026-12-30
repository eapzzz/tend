<script lang="ts">
  import { fade } from 'svelte/transition'
  import { clock } from '../../lib/clock.svelte'
  import { addDays, cap, dayMonth, diffDays, monthName, monthShort, monthStart, dayNumber, weekday, weekStart, yearOf } from '../../lib/dates'
  import { drag } from '../../lib/drag.svelte'
  import { fold, spring } from '../../lib/motion'
  import { ui, type Mode } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import IconButton from '../../ui/IconButton.svelte'
  import Segmented from '../../ui/Segmented.svelte'
  import Head from '../Head.svelte'
  import DayView from './DayView.svelte'
  import MonthView from './MonthView.svelte'
  import WeekStrip from './WeekStrip.svelte'
  import WeekView from './WeekView.svelte'

  const near = $derived(diffDays(clock.today, ui.day))
  const over = $derived.by(() => {
    if (ui.mode === 'month') return String(yearOf(ui.day))
    if (ui.mode === 'week') { const n = diffDays(weekStart(clock.today), weekStart(ui.day)) / 7; return n === 0 ? 'Ten tydzień' : n === 1 ? 'Przyszły tydzień' : n === -1 ? 'Poprzedni tydzień' : String(yearOf(ui.day)) }
    const w = weekday(ui.day)
    return near === 0 ? `Dziś, ${w}` : near === 1 ? `Jutro, ${w}` : near === -1 ? `Wczoraj, ${w}` : cap(w) + (yearOf(ui.day) !== yearOf(clock.today) ? `, ${yearOf(ui.day)}` : '')
  })
  const title = $derived.by(() => {
    if (ui.mode === 'month') return cap(monthName(ui.day))
    if (ui.mode === 'day') return dayMonth(ui.day)
    const a = weekStart(ui.day), b = addDays(a, 6)
    return a.slice(0, 7) === b.slice(0, 7) ? `${dayNumber(a)}–${dayMonth(b)}` : `${dayNumber(a)} ${monthShort(a)} – ${dayNumber(b)} ${monthShort(b)}`
  })
  const here = $derived(ui.mode === 'day' ? near === 0 : ui.mode === 'week' ? weekStart(ui.day) === weekStart(clock.today) : ui.day.slice(0, 7) === clock.today.slice(0, 7))

  const travels = () => 'travel' in document.documentElement.dataset
  function page(_: Element, { dir }: { dir: number }) {
    // While tasks fly between two scales of the plan, the sheet itself stays put.
    if (travels()) return { duration: 0 }
    const { duration, easing } = spring('spatial')
    return { duration, easing, css: (t: number, u: number) => `transform: translateX(${dir * 70 * u}px); opacity: ${Math.min(1, Math.max(0, t * 2.2))}` }
  }
  const away = (n: Element) => (travels() ? { duration: 0 } : fade(n, { duration: 80 }))
  const mode = (m: Mode) => ui.goDay(ui.day, m)
</script>

<div class="plan">
  <section class="mid">
    <header>
      <Head {over} {title} near={near === 0} dir={ui.dir}>
        {#if !here && ui.width <= 480}<IconButton icon="today" label="Wróć do dziś" kind="tonal" onclick={() => ui.goDay(clock.today)} />
        {:else if !here}<Button kind="tonal" size="s" onclick={() => ui.goDay(clock.today)} data-tip="Wróć do dziś" data-key="T">Dziś</Button>{/if}
        <span class="arrows"><IconButton icon="chevron_left" label="Wcześniej" shortcut="←" kind="tonal" onclick={() => ui.step(-1)} /><IconButton icon="chevron_right" label="Później" shortcut="→" kind="tonal" onclick={() => ui.step(1)} /></span>
        <Segmented label="Widok" value={ui.mode} onpick={mode} options={[{ value: 'day', label: 'Dzień', key: 'D' }, { value: 'week', label: 'Tydzień', key: 'W' }, { value: 'month', label: 'Miesiąc', key: 'M' }]} />
      </Head>
      {#if ui.mode === 'day'}<div class="strip" transition:fold><WeekStrip /></div>{/if}
    </header>
    <div class={['sheet', { drag: drag.on }]}>
      {#key `${ui.mode}/${ui.mode === 'day' ? ui.day : ui.mode === 'week' ? weekStart(ui.day) : ui.day.slice(0, 7)}`}
        {const flew = travels()}
        <div class={['page', { flew }]} in:page={{ dir: ui.dir }} out:away>
          {#if ui.mode === 'day'}<DayView day={ui.day} />{:else if ui.mode === 'week'}<WeekView from={weekStart(ui.day)} />{:else}<MonthView month={monthStart(ui.day)} />{/if}
        </div>
      {/key}
    </div>
  </section>
</div>

<style>
  .plan { height: 100%; display: grid; grid-template-columns: minmax(0, 1fr); gap: 12px; }
  .mid { display: flex; flex-direction: column; min-width: 0; min-height: 0; }
  header { padding-bottom: 10px; }
  .strip { margin: 0 14px; }
  .arrows { display: flex; gap: 4px; }
  .sheet { container-type: inline-size; flex: 1; min-height: 0; display: grid; background: var(--pane); border-radius: var(--r-xl); overflow: hidden; position: relative; }
  @media (max-width: 899px) {
    .sheet { border-radius: var(--r-xl) var(--r-xl) 0 0; }
    /* "Dziś" comes and goes between the two, so its place is kept and nothing moves or wraps. */
    .arrows { order: -1; }
    header :global(.seg) { margin-left: auto; }
  }
  @media (max-width: 480px) {
    .arrows { gap: 2px; }
    header :global(.ctl) { gap: 6px; }
    header :global(.seg button) { font-size: 13px; padding: 0 clamp(3px, (100vw - 340px) / 6, 11px); }
  }
  .page { grid-area: 1 / 1; min-width: 0; min-height: 0; }
</style>
