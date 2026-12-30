<script lang="ts">
  import { manualSchool } from '@tend/core'
  import { place } from '../../lib/actions'
  import { clock } from '../../lib/clock.svelte'
  import { dayShort, hhmm } from '../../lib/dates'
  import { drag, spot } from '../../lib/drag.svelte'
  import { durationLabel, look } from '../../lib/look.svelte'
  import { fold, pop, settle } from '../../lib/motion'
  import type { Day } from '../../lib/model'
  import { ui } from '../../lib/ui.svelte'
  import Chip from '../../ui/Chip.svelte'
  import Icon from '../../ui/Icon.svelte'
  import Rolling from '../../ui/Rolling.svelte'
  import TaskRow from '../../ui/TaskRow.svelte'
  import BoundDialog from './BoundDialog.svelte'
  import { rows, slots } from './day'
  import Radar from './Radar.svelte'
  import ReplanCard from './ReplanCard.svelte'
  import SlotRow from './SlotRow.svelte'
  import Tray from './Tray.svelte'

  let { day }: { day: Day } = $props()

  const today = $derived(clock.today)
  const now = $derived(clock.minute)
  const list = $derived(look.on(day).filter((e) => !ui.local.hideDone || !e.value.completedAt))
  const timed = $derived(slots(list, day, today, now))
  const line = $derived(rows(timed, day, today, now))
  /** What is due this day belongs to it even when it waits elsewhere; not when it is late anyway. */
  const due = $derived(look.open.filter(({ value: t }) => !t.seriesId && t.plannedDate !== day && t.deadline && (t.deadline === day || (day === today && t.deadline < day)) && !(t.plannedDate && t.plannedDate < today)))
  const loose = $derived(look.sorted([...list.filter((e) => !e.value.plannedTime), ...due]))
  const missed = $derived(day === today ? timed.filter((s) => !s.done && !s.school && s.phase === 'past' && !manualSchool(s.e.value.title)).map((s) => s.e) : [])
  const spare = $derived(day === today && look.open.some((e) => !e.value.plannedTime && !e.value.seriesId))

  let bound: 'wake' | 'bed' | null = $state(null)
  let box: HTMLElement
  let track: HTMLElement | undefined = $state()
  let aim: { y: number; min: number } | null = $state(null)
  let overLoose = $state(false)
  /** Rows of a day that just opened rise one after another; later arrivals only make room for themselves. */
  let fresh = $state(true)
  $effect(() => { const t = setTimeout(() => (fresh = false), 900); return () => clearTimeout(t) })

  // Today opens at this moment, not at the wake-up.
  $effect(() => {
    if (day !== today) return
    const el = track?.querySelector<HTMLElement>('[data-now]')
    const pane = [track!.parentElement!, box].find((n) => n.scrollHeight > n.clientHeight + 1 && getComputedStyle(n).overflowY === 'auto')
    if (!el || !pane) return
    const y = el.getBoundingClientRect().top - pane.getBoundingClientRect().top
    if (y > pane.clientHeight * 0.55) pane.scrollTop = y - pane.clientHeight * 0.3
  })

  /** The minute under [y] on the line, in quarters over free time and in fives over short stretches. */
  function minuteAt(y: number): { y: number; min: number } | null {
    if (!track) return null
    const all = [...track.querySelectorAll<HTMLElement>('[data-from]')].map((n) => ({ r: n.getBoundingClientRect(), from: +n.dataset.from!, to: +n.dataset.to! })).filter((s) => s.r.height > 0)
    if (!all.length) return { y: 0, min: look.first(day) }
    const s = all.findLast((x) => x.r.top <= y) ?? all[0]
    const span = Math.max(0, s.to - s.from), step = span >= 60 ? 15 : 5
    const raw = s.from + span * Math.min(1, Math.max(0, (y - s.r.top) / s.r.height))
    const min = Math.min(1435, Math.max(s.from, Math.min(s.to, Math.round(raw / step) * step)))
    return { min, y: s.r.top + (span ? ((min - s.from) / span) * s.r.height : 0) - track.getBoundingClientRect().top }
  }
  const drop = spot({
    over: (_, y) => { aim = minuteAt(y); return aim && hhmm(aim.min) },
    leave: () => { aim = null },
    drop: (l, _, y) => { const at = minuteAt(y); aim = null; if (at) place(l, day, at.min) },
  })
  const dropLoose = spot({ over: () => { overLoose = true; return 'Bez godziny' }, leave: () => (overLoose = false), drop: (l) => { overLoose = false; place(l, day, null) } })

  const add = (min: number | null, e: MouseEvent) => ui.add({ plannedDate: day, ...(min !== null && min < 1440 ? { plannedTime: hhmm(min), durationMin: 30 } : {}) }, (e.currentTarget as HTMLElement))
  const gapHeight = (n: { start: number; end: number; now: boolean; hint: boolean }) => {
    const free = n.now ? n.end - now : n.end - n.start
    const whole = n.end - n.start
    if (drag.on && whole >= 15) return Math.min(420, Math.max(44, whole * 1.15))
    return free >= 30 && n.hint ? (n.now && spare ? 100 : 78) : Math.min(22, Math.max(10, free * 0.7))
  }
  const rest = ['Przerwa za tobą.', 'Chwila oddechu za tobą.', 'Odpoczynek zaliczony.']
  const wakeFrom = { ALARM: 'z budzika', MOVED: 'przesunięta na ten dzień', PLAN: 'z planu tygodnia' } as Record<string, string>
</script>

<div class={['day scroll', { enter: fresh }]} bind:this={box} {@attach drop}>
  <div class="cols">
    <div class="loosebox scroll">
    <section class={['loose', { over: overLoose, wanted: drag.on }]} {@attach dropLoose}>
      {#if day === today}<ReplanCard {missed} />{/if}
      <h2 class="t-section">Bez godziny <span class="n"><Rolling n={loose.filter((e) => !e.value.completedAt).length} /></span></h2>
      {#if loose.length}
        <div class="group">
          {#each loose as e (e.id)}<div class="folds" animate:settle transition:fold><TaskRow {e} date={e.value.plannedDate !== day} slim /></div>{/each}
        </div>
      {:else}
        <button class="tap none t-meta" onclick={(e) => add(null, e)}><Icon name="add" size={20} />{drag.on ? 'Upuść tutaj, jeśli bez godziny' : 'Coś na ten dzień, kiedykolwiek'}</button>
      {/if}
      {#if day === today}<Radar />{/if}
    </section>
    <Tray />
    </div>

    <div class="linebox scroll"><section class="line" bind:this={track} aria-label="Oś dnia">
      {#if !timed.length && !look.bounds(day)}
        <div class="blank t-meta"><Icon name={day < today ? 'bedtime' : 'auto_awesome'} size={20} />{day < today ? 'Ten dzień jest już za tobą.' : loose.length ? 'Nic o konkretnej godzinie.' : 'Pusty dzień. Co chcesz w nim zrobić?'}</div>
        {#if day >= today}<div class="blank"><Chip icon="add" label="Dodaj o konkretnej godzinie" onclick={(e) => add(look.first(day), e)} /></div>{/if}
      {/if}
      {#each line as { n, above, below, showStart, showEnd }, i (n.key)}
        <div class="row folds {n.type}" data-from={n.start} data-to={n.end} data-now={n.type === 'gap' && n.now || n.type === 'slot' && n.s.phase === 'running' || undefined} style="--i:{Math.min(i, 16)}" animate:settle transition:fold>
          {#if n.type !== 'gap'}
            {#if above}<span class={['ln up', { dashed: above.dashed }]} style="--l:{above.color}"></span>{/if}
            {#if below}<span class={['ln dn', { dashed: below.dashed }]} style="--l:{below.color}"></span>{/if}
          {/if}
          {#if n.type === 'slot'}
            <SlotRow s={n.s} {day} now={day === today ? now : null} {showStart} {showEnd} />
          {:else if n.type === 'gap'}
            {const free = $derived(n.now ? n.end - now : n.end - n.start)}
            {const at = $derived(n.now ? Math.min(0.7, Math.max(0.3, (now - n.start) / (n.end - n.start))) : 0)}
            {const from = $derived(n.now ? Math.ceil((now + 1) / 5) * 5 : n.start)}
            <div class="gap" style="height:{gapHeight(n)}px">
              {#if n.now}
                <span class="ln" style="--l:var(--primary);top:0;height:{at * 100}%"></span>
                <span class="ln dashed" style="--l:{below!.color};top:{at * 100}%;bottom:0"></span>
                <span class="dot" style="top:{at * 100}%"></span>
                {#if free >= 30}<b class="nowt t-hour num" style="top:{at * 100}%">{hhmm(now)}</b>{/if}
              {:else}<span class={['ln', { dashed: below!.dashed }]} style="--l:{below!.color};top:0;bottom:0"></span>{/if}
              {#if free >= 30 && n.hint && !drag.on}
                <button class="tap fill" onclick={(e) => add(from, e)} aria-label="Dodaj zadanie o {hhmm(from)}">
                  {#if below!.dashed}<span class="t-meta"><b>{durationLabel(free)}</b> wolnego</span><span class="plus t-chip"><Icon name="add" size={18} weight={700} />Dodaj</span>
                  {:else}<span class="t-meta was">{rest[Math.floor(n.start / 15) % 3]}</span>{/if}
                </button>
                {#if n.now && spare && free >= 15}<span class="what"><Chip icon="wand_stars" label="Co teraz?" small onclick={() => (ui.whatNow = true)} /></span>{/if}
              {/if}
            </div>
          {:else}
            {const wake = $derived(n.type === 'wake')}
            {const gone = $derived(day < today || (day === today && n.start <= now))}
            <button class={['tap edge', { wake }]} onclick={() => (bound = n.type === 'wake' ? 'wake' : 'bed')}>
              <span class="t-hour num">{hhmm(n.start)}</span>
              <span class="sun"><i class={{ turning: !gone }} style="clip-path:var(--s-{wake ? 'sunny' : 'cookie6'})"></i><Icon name={wake ? 'wb_twilight' : 'bedtime'} size={25} fill /></span>
              <span class="lbl"><span class={['t-title', { gone }]}>{wake ? 'Pobudka' : 'Dobranoc'}</span>
                <span class="t-meta num">{#if n.type === 'wake'}{wakeFrom[n.from]}{:else}{const sleep = $derived(durationLabel(n.nextWake + 1440 - n.start))}{n.moved ? `przesunięta, ${sleep} snu` : `${sleep} snu do pobudki o ${hhmm(n.nextWake)}`}{/if}</span></span>
            </button>
          {/if}
        </div>
      {/each}
      {#if aim && drag.on}<span class="aim" style="top:{aim.y}px" transition:pop={{ from: 0.8 }}><b class="num t-chip">{hhmm(aim.min)}</b></span>{/if}
      {#if !look.bounds(day) && timed.length && day >= today}<div class="blank"><Chip icon="add" label={day === today ? 'Coś jeszcze dziś?' : 'Coś jeszcze tego dnia?'} onclick={(e) => add(Math.min(1410, timed.at(-1)!.end), e)} /></div>{/if}
    </section></div>
  </div>
</div>
{#if bound}<BoundDialog wake={bound === 'wake'} {day} title={`${bound === 'wake' ? 'Pobudka' : 'Dobranoc'}, ${dayShort(day)}`} onclose={() => (bound = null)} />{/if}

<style>
  .day { height: 100%; --gl: 56px; --pw: 52px; }
  .cols { display: flex; flex-direction: column; gap: 14px; padding: 20px 16px 120px; min-height: 100%; }
  .loosebox, .linebox { overflow: visible; }
  .loosebox { display: flex; flex-direction: column; gap: 18px; }
  .loose { border-radius: 26px; transition: background-color var(--fx), box-shadow var(--fx); }
  .loose.wanted { box-shadow: 0 0 0 2px var(--outline-variant); }
  .loose.over { background: var(--primary-container); box-shadow: 0 0 0 6px var(--primary-container); }
  h2 { padding: 4px 12px 10px; color: var(--primary); }
  .n { color: var(--text3); margin-left: 4px; }
  .none { display: flex; align-items: center; gap: 10px; width: 100%; min-height: 48px; padding: 0 16px; border-radius: 24px; color: var(--text3); box-shadow: inset 0 0 0 1.5px var(--outline-variant); }
  .line { position: relative; flex: 1; padding-top: 6px; }
  @container (min-width: 860px) {
    .day { overflow: hidden; scrollbar-gutter: auto; }
    .cols { display: grid; grid-template-columns: minmax(0, 1fr) minmax(280px, 340px); gap: 8px; padding: 0; height: 100%; }
    .linebox, .loosebox { overflow: auto; }
    .linebox { order: 0; padding: 26px 8px 60px 26px; }
    .loosebox { order: 1; padding: 24px 18px 60px 10px; }
    .loosebox > :global(*) { flex: none; }
  }

  .row { position: relative; }
  .enter .row { animation: rise var(--spatial) backwards; animation-delay: calc(var(--i) * 22ms); }
  @keyframes rise { from { transform: translateY(26px); opacity: 0; } }
  .ln { position: absolute; left: calc(var(--gl) + var(--pw) / 2 - 1.5px); width: 3px; background: var(--l); border-radius: 2px; transition: background-color var(--fxslow); }
  .up { top: 0; height: 50%; }
  .dn { top: 50%; bottom: 0; }
  .dashed { background: repeating-linear-gradient(var(--l) 0 6px, transparent 6px 12px); background-size: 100% 24px; animation: flow 1.8s linear infinite; }
  @keyframes flow { to { background-position-y: 24px; } }

  .gap { position: relative; transition: height var(--spatial); }
  .fill { position: absolute; inset: 14px 14px 14px calc(var(--gl) + var(--pw) + 4px); display: flex; align-items: center; gap: 12px; padding: 0 14px; border-radius: 18px; }
  .fill .t-meta { color: var(--text3); }
  .fill b { color: var(--primary); font-weight: 750; }
  .fill .was { opacity: 0.7; }
  .plus { display: inline-flex; align-items: center; gap: 4px; color: var(--primary); opacity: 0; transform: translateX(-10px); transition: opacity var(--fx), transform var(--fast); }
  .fill:hover .plus, .fill:focus-visible .plus { opacity: 1; transform: none; }
  .what { position: absolute; right: 20px; top: 50%; transform: translateY(-50%); }
  @container (max-width: 480px) { .plus { display: none; } .what { right: 6px; } .fill:has(+ .what) { padding-right: 128px; } }
  .dot { position: absolute; left: calc(var(--gl) + var(--pw) / 2 - 6px); width: 12px; height: 12px; margin-top: -6px; border-radius: 50%; background: var(--primary); }
  .dot::after { content: ''; position: absolute; inset: 0; border-radius: 50%; background: var(--primary); animation: halo 1.7s ease-out infinite; }
  @keyframes halo { from { opacity: 0.45; } to { transform: scale(3.2); opacity: 0; } }
  .nowt { position: absolute; left: 6px; margin-top: -8px; color: var(--primary); font-weight: 900; }

  .edge { display: grid; grid-template-columns: var(--gl) var(--pw) 1fr; align-items: center; width: 100%; height: 66px; border-radius: 28px; }
  .edge::before { left: 48px; }
  .edge > .t-hour { padding-left: 6px; color: var(--text3); }
  .sun { position: relative; width: 52px; height: 52px; display: grid; place-items: center; color: var(--on-secondary-container); transition: transform var(--fast); }
  .edge:hover .sun { transform: scale(1.1); }
  .sun i { position: absolute; inset: 0; background: var(--secondary-container); }
  .wake .sun { color: var(--on-tertiary-container); }
  .wake .sun i { background: var(--tertiary-container); }
  .turning { animation: turn 40s linear infinite; }
  @keyframes turn { to { transform: rotate(1turn); } }
  .sun :global(.icon) { position: relative; }
  .lbl { padding-left: 18px; display: flex; flex-direction: column; }
  .lbl .t-meta { color: var(--text3); }
  .gone { color: var(--text2); }
  .blank { display: flex; align-items: center; gap: 10px; padding: 8px 0 8px calc(var(--gl) + 10px); color: var(--text3); }

  .aim { position: absolute; left: 0; right: 14px; height: 3px; margin-top: -1.5px; border-radius: 2px; background: var(--primary); pointer-events: none; z-index: 3; transition: top var(--fast); }
  .aim b { position: absolute; left: 0; top: -12px; height: 27px; padding: 0 9px; display: grid; place-items: center; border-radius: 9px; background: var(--primary); color: var(--on-primary); }
</style>
