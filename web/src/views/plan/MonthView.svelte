<script lang="ts">
  import { flip } from 'svelte/animate'
  import { isDone, place } from '../../lib/actions'
  import { clock } from '../../lib/clock.svelte'
  import { addDays, dayNumber, daysTwo, long, monthShort, short, weekStart } from '../../lib/dates'
  import { drag, spot } from '../../lib/drag.svelte'
  import { isSchool, look } from '../../lib/look.svelte'
  import type { Day, Entry, Task } from '../../lib/model'
  import { flipOpts, pop } from '../../lib/motion'
  import { hue } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import IconButton from '../../ui/IconButton.svelte'
  import Strike from '../../ui/Strike.svelte'
  import Tray from './Tray.svelte'

  let { month }: { month: Day } = $props()
  const from = $derived(weekStart(month))
  const days = $derived(Array.from({ length: addDays(from, 35).slice(0, 7) === month.slice(0, 7) ? 42 : 35 }, (_, i) => addDays(from, i)))
  let hot = $state('')
  let height = $state(140)
  const room = $derived(Math.max(1, Math.floor((height - 44) / 25)))
  const go = (d: Day) => ui.goDay(d, 'day')
  const list = (d: Day) => look.on(d).filter((e) => !isSchool(e.id)).sort((a, b) => (a.value.plannedTime ?? '').localeCompare(b.value.plannedTime ?? ''))
  function click(ev: MouseEvent, e: Entry<Task>) {
    ev.stopPropagation()
    if (ev.ctrlKey || ev.metaKey || ui.picked.size) ui.pick(e.id)
    else ui.show(ui.open === e.id ? null : e.id)
  }
</script>

<div class="wrap">
  <div class="month">
    <div class="names t-small">{#each daysTwo as d (d)}<span>{d}</span>{/each}</div>
    <div class="cells" style="grid-template-rows:repeat({days.length / 7}, minmax(0, 1fr))">
      {#each days as d, i (d)}
        {const all = $derived(list(d))}
        {const shown = $derived(all.length > room ? all.slice(0, room - 1) : all)}
        <!-- svelte-ignore a11y_click_events_have_key_events -->
        <div class={['cell', { today: d === clock.today, past: d < clock.today, other: d.slice(0, 7) !== month.slice(0, 7), hot: hot === d }]} bind:clientHeight={null, (h) => { if (i === 0) height = h! }} role="presentation" style="--d:{(i % 7) + Math.floor(i / 7)}" onclick={() => go(d)}
          {@attach spot({ over: () => { hot = d; return `Na ${short(d, clock.today)}` }, leave: () => { if (hot === d) hot = '' }, drop: (l) => { hot = ''; place(l, d) } })}>
          <div class="top">
            <button class="no num" aria-label={long(d)} onclick={(e) => { e.stopPropagation(); go(d) }}><i></i><b>{dayNumber(d)}</b></button>
            {#if dayNumber(d) === 1}<span class="t-small">{monthShort(d)}</span>{/if}
            <span class="plus" role="presentation" onclick={(e) => e.stopPropagation()}><IconButton icon="add" label="Dodaj" size={28} onclick={(e) => ui.add({ plannedDate: d }, (e.currentTarget as HTMLElement))} /></span>
          </div>
          {#each shown as e (e.id)}
            <button class={['tap chip', { done: isDone(e), timed: e.value.plannedTime, open: ui.open === e.id, picked: ui.picked.has(e.id), away: drag.has(e.id), fresh: ui.fresh.has(e.id) }]} data-task={e.id} data-land={e.id} style={hue(look.hue(e.value))} onclick={(ev) => click(ev, e)} onpointerdown={(p) => { p.stopPropagation(); drag.press(p, e) }} animate:flip={flipOpts()} transition:pop={{ from: 0.6 }}>
              {#if e.value.plannedTime}<i></i><span class="num tm">{e.value.plannedTime}</span>{/if}<span class="cut"><Strike text={e.value.title} done={isDone(e)} /></span>
            </button>
          {/each}
          {#if all.length > shown.length}<span class="t-small more">{ui.narrow ? '+' : 'jeszcze '}{all.length - shown.length}</span>{/if}
        </div>
      {/each}
    </div>
  </div>
  <aside class="rail scroll"><Tray /></aside>
</div>

<style>
  .wrap { height: 100%; container-type: inline-size; position: relative; }
  .month { height: 100%; display: flex; flex-direction: column; padding: 12px; min-width: 0; }
  .rail { display: none; }
  @container (min-width: 1040px) { .month { position: absolute; inset: 0 292px 0 0; padding-right: 8px; } .rail { display: block; position: absolute; right: 0; top: 0; bottom: 0; width: 292px; padding: 16px 16px 40px 8px; } }
  .names { display: grid; grid-template-columns: repeat(7, 1fr); text-align: center; font-weight: 700; padding: 2px 0 8px; }
  .cells { flex: 1; min-height: 0; display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 3px; }
  .cell { display: flex; flex-direction: column; gap: 2px; padding: 5px; border-radius: 8px; background: var(--card); min-width: 0; min-height: 0; overflow: hidden; cursor: pointer; transition: border-radius var(--fast), background-color var(--fx), box-shadow var(--fx); animation: cell var(--spatial) backwards; animation-delay: calc(var(--d) * 16ms); }
  @keyframes cell { from { transform: scale(0.86); opacity: 0; } }
  /* Tasks are on their way here from another scale: cells hold still and let them in. */
  :global(.flew) .cell { animation: none; }
  :global([data-travel]) .cell { overflow: visible; }
  .cell:first-child { border-top-left-radius: 22px; } .cell:nth-child(7) { border-top-right-radius: 22px; } .cell:nth-last-child(7) { border-bottom-left-radius: 22px; } .cell:last-child { border-bottom-right-radius: 22px; }
  .cell:hover { border-radius: 20px; background: var(--raised); }
  .other { background: color-mix(in srgb, var(--card) 45%, transparent); }
  .other .no { opacity: 0.5; }
  .today { background: color-mix(in srgb, var(--primary) 11%, var(--card)); }
  .hot, .hot:hover { background: var(--primary-container); border-radius: 26px; box-shadow: inset 0 0 0 2px var(--primary); }
  .top { display: flex; align-items: center; gap: 5px; height: 30px; flex: none; }
  .no { position: relative; width: 30px; height: 30px; display: grid; place-items: center; font-size: 15px; }
  .no b { position: relative; font-weight: 800; --opsz: 32; --rond: 100; }
  .no > * { grid-area: 1 / 1; }
  .no i { width: 30px; height: 30px; background: var(--primary); clip-path: var(--s-cookie9); transform: scale(0); transition: transform var(--fast); }
  .today .no i { transform: none; }
  .today .no b { color: var(--on-primary); }
  .past .no b { color: var(--text3); }
  .plus { margin-left: auto; opacity: 0; transform: scale(0.5); transition: opacity var(--fx), transform var(--fast); }
  .cell:hover .plus, .cell:focus-within .plus { opacity: 1; transform: none; }
  .chip { display: flex; align-items: center; gap: 5px; height: 23px; flex: none; padding: 0 8px; border-radius: 8px; background: var(--c-box); color: var(--c-onbox); font-size: 12px; font-weight: 700; min-width: 0; transition: border-radius var(--fast), background-color var(--fx); }
  .chip:hover { border-radius: 12px; }
  .timed { background: none; color: var(--text); padding: 0 5px; }
  .timed i { width: 7px; height: 7px; border-radius: 50%; background: var(--c); flex: none; }
  .tm { color: var(--text2); font-size: 11.5px; }
  .done { opacity: 0.5; }
  .open, .picked { box-shadow: 0 0 0 2px var(--secondary); }
  .away { opacity: 0.25; }
  .fresh { animation: f var(--fast); }
  @keyframes f { from { transform: scale(1.25); } }
  .more { padding: 0 7px; color: var(--text3); font-weight: 650; }
  /* The dock floats over the bottom. */
  @media (max-width: 899px) { .month { padding-bottom: 104px; } }
  @container (max-width: 640px) { .tm { display: none; } .chip { padding: 0 4px; gap: 4px; } .top .t-small, .plus { display: none; } .month { padding: 10px 6px 104px; } .cell { padding: 3px; } }
</style>
