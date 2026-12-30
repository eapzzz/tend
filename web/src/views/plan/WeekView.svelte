<script lang="ts">
  import { onMount } from 'svelte'
  import { isDone, place, save, toggleDone } from '../../lib/actions'
  import { clock } from '../../lib/clock.svelte'
  import { addDays, dayNumber, daysTwo, hhmm, long, minutesOf, short } from '../../lib/dates'
  import { drag, spot } from '../../lib/drag.svelte'
  import { durationLabel, isSchool, look } from '../../lib/look.svelte'
  import type { Day, Entry, Task } from '../../lib/model'
  import { fold, pop, settle } from '../../lib/motion'
  import { hue } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Icon from '../../ui/Icon.svelte'
  import Strike from '../../ui/Strike.svelte'
  import { slots, type Slot } from './day'
  import Tray from './Tray.svelte'

  let { from }: { from: Day } = $props()

  const H = $derived(ui.local.hour)
  const days = $derived(Array.from({ length: 7 }, (_, i) => addDays(from, i)))
  const today = $derived(clock.today)
  const now = $derived(clock.minute)
  const loose = $derived(days.map((d) => look.on(d).filter((e) => !e.value.plannedTime)))
  const timed = $derived(days.map((d) => lanes(slots(look.on(d), d, today, now))))
  const anyLoose = $derived(loose.some((l) => l.length) || drag.on)

  interface Placed extends Slot { lane: number; of: number }
  /** Tasks at the same time stand side by side. A moment takes the room of 20 minutes. */
  function lanes(list: Slot[]): Placed[] {
    const out: Placed[] = []
    let group: Placed[] = [], ends: number[] = [], reach = -1
    const close = () => { for (const g of group) g.of = ends.length; group = []; ends = [] }
    for (const s of list) {
      if (s.start >= reach) close()
      let lane = ends.findIndex((x) => x <= s.start)
      if (lane < 0) lane = ends.length
      ends[lane] = s.start + Math.max(20, s.len)
      reach = Math.max(reach, ends[lane])
      const p = { ...s, lane, of: 1 }
      group.push(p); out.push(p)
    }
    close()
    return out
  }

  let grid: HTMLElement
  // The week opens where its days start, today's week at this moment.
  onMount(() => {
    const first = Math.min(...timed.flat().map((s) => s.start), look.bounds(from)?.wakeMin ?? 480)
    const at = days.includes(today) ? Math.min(first, now - 90) : first
    grid.scrollTop = Math.max(0, (at / 60) * ui.local.hour - 24)
  })

  /** Blocks of a week that just opened grow one after another; the class goes away before it could replay. */
  let entering = $state(true)
  $effect(() => { const t = setTimeout(() => (entering = false), 1000); return () => clearTimeout(t) })

  let aim: { i: number; min: number; len: number; hue: string } | null = $state(null)
  let hotLoose = $state(-1)
  const snap = (m: number) => Math.max(0, Math.min(1425, Math.round(m / 15) * 15))
  const minuteAt = (col: HTMLElement, y: number) => ((y - col.getBoundingClientRect().top) / H) * 60
  const drop = (i: number) => {
    let col: HTMLElement
    // The ghost's top edge says the hour, not the cursor in the middle of it.
    // Nothing lands before the wake-up, unless it already stood there.
    const at = (y: number) => Math.max(snap(minuteAt(col, y - 24)), Math.min(look.bounds(days[i])?.wakeMin ?? 0, ...drag.list.flatMap((e) => (e.value.plannedTime ? [minutesOf(e.value.plannedTime)] : []))))
    const s = spot({
      over: (_, y) => { const t = drag.list[0]?.value; aim = { i, min: at(y), len: t?.durationMin ?? 30, hue: hue(t && look.hue(t)) }; return `${short(days[i], today)}, ${hhmm(aim.min)}` },
      leave: () => { aim = null },
      drop: (l, _, y) => { const min = at(y); aim = null; place(l, days[i], min) },
    })
    return (n: HTMLElement) => { col = n; return s(n) }
  }
  const dropLoose = (i: number) => spot({ over: () => { hotLoose = i; return `${short(days[i], today)}, bez godziny` }, leave: () => (hotLoose = -1), drop: (l) => { hotLoose = -1; place(l, days[i], null) } })

  // Pulling over empty hours draws a new task; a plain press makes half an hour.
  let fresh: { i: number; a: number; b: number } | null = $state(null)
  function draw(e: PointerEvent, i: number) {
    if (e.button !== 0 || e.target !== e.currentTarget || e.pointerType === 'touch') return
    const col = e.currentTarget as HTMLElement
    const a = Math.floor(minuteAt(col, e.clientY) / 15) * 15
    col.setPointerCapture(e.pointerId)
    fresh = { i, a, b: Math.min(1440, a + 30) }
    const move = (m: PointerEvent) => { const b = snap(minuteAt(col, m.clientY)); fresh = b > a ? { i, a, b: Math.max(a + 15, b) } : { i, a: b, b: a + 15 } }
    const up = () => {
      col.removeEventListener('pointermove', move)
      const f = fresh!
      const r = col.querySelector<HTMLElement>('.new') ?? undefined
      ui.add({ plannedDate: days[i], plannedTime: hhmm(f.a), durationMin: f.b - f.a }, r)
    }
    col.addEventListener('pointermove', move)
    col.addEventListener('lostpointercapture', up, { once: true })
  }
  // The drawn block waits under the form until that closes.
  let opened = false
  $effect(() => { if (ui.quick) opened = true; else if (opened) { opened = false; fresh = null } })

  let pulled: { id: string; len: number } | null = $state(null)
  function stretch(e: PointerEvent, s: Slot) {
    e.stopPropagation(); e.preventDefault()
    const el = e.currentTarget as HTMLElement, y = e.clientY
    el.setPointerCapture(e.pointerId)
    pulled = { id: s.e.id, len: s.len }
    const move = (m: PointerEvent) => { const end = Math.round((s.start + Math.max(20, s.len) + ((m.clientY - y) / H) * 60) / 5) * 5; pulled = { id: s.e.id, len: Math.max(5, Math.min(1440, end) - s.start) } }
    el.addEventListener('pointermove', move)
    el.addEventListener('lostpointercapture', () => {
      el.removeEventListener('pointermove', move)
      const len = pulled?.len
      if (len && len !== s.len) save(s.e, { ...s.e.value, durationMin: len }, `${s.e.value.title}: ${durationLabel(len)}`)
      pulled = null
    }, { once: true })
  }
  function click(ev: MouseEvent, e: Entry<Task>) {
    if (isSchool(e.id)) return ui.goDay(e.value.plannedDate!, 'day')
    if (ev.ctrlKey || ev.metaKey || ui.picked.size) ui.pick(e.id)
    else ui.show(ui.open === e.id ? null : e.id)
  }
  function zoom(e: WheelEvent) {
    if (!e.ctrlKey) return
    e.preventDefault()
    const top = grid.getBoundingClientRect().top, at = (grid.scrollTop + e.clientY - top) / H
    ui.set('hour', Math.max(36, Math.min(140, Math.round(H * (e.deltaY < 0 ? 1.12 : 0.89)))))
    requestAnimationFrame(() => { grid.scrollTop = at * ui.local.hour - (e.clientY - top) })
  }
  const wheelZoom = (n: HTMLElement) => { n.addEventListener('wheel', zoom, { passive: false }); return () => n.removeEventListener('wheel', zoom) }
</script>

<div class="week">
  <div class="board">
    <div class="heads">
      <span></span>
      {#each days as d, i (d)}
        <button class={['tap head', { today: d === today, past: d < today }]} aria-label={long(d)} onclick={() => ui.goDay(d, 'day')} style:--i={i}>
          <span class="t-small">{daysTwo[i]}</span><span class="no num"><i></i><b>{dayNumber(d)}</b></span>
        </button>
      {/each}
    </div>
    {#if anyLoose}
      <div class="looses" transition:fold>
        <span class="t-hour side">Bez godz.</span>
        {#each days as d, i (d)}
          <div class={['cell', { hot: hotLoose === i, wanted: drag.on }]} {@attach dropLoose(i)}>
            {#each loose[i] as e (e.id)}
              <button class={['tap chip folds', { done: isDone(e), open: ui.open === e.id, picked: ui.picked.has(e.id), away: drag.has(e.id) }]} data-task={e.id} data-land={e.id} style={hue(look.hue(e.value))} onclick={(ev) => click(ev, e)} onpointerdown={(p) => drag.press(p, e)} animate:settle transition:fold><Strike text={e.value.title} done={isDone(e)} /></button>
            {/each}
          </div>
        {/each}
      </div>
    {/if}
    <div class={['grid scroll', { entering }]} bind:this={grid} style="--h:{H}px" {@attach wheelZoom}>
      <div class="hours">{#each { length: 23 } as _, i (i)}<span class={['t-hour num', { gone: days.includes(today) && Math.abs(now / 60 - i - 1) * H < 16 }]} style="top:{(i + 1) * H - 8}px">{hhmm((i + 1) * 60)}</span>{/each}
        {#if days.includes(today)}<b class="t-hour num nowt" style="top:{(now / 60) * H - 9}px">{hhmm(now)}</b>{/if}</div>
      {#each days as d, i (d)}
        {const b = $derived(look.bounds(d))}
        <div class={['col', { today: d === today, past: d < today, hot: aim?.i === i }]} role="presentation" onpointerdown={(e) => draw(e, i)} {@attach drop(i)}>
          {#if b}<span class="sleep" style="top:0;height:{(b.wakeMin / 60) * H}px"></span>{#if b.bedMin < 1440}<span class="sleep late" style="top:{(b.bedMin / 60) * H}px;bottom:0"></span>{/if}{/if}
          {#if d === today}<span class="nowline" style="top:{(now / 60) * H}px"></span>{/if}
          {#each timed[i] as s, j (s.e.id)}
            {const t = $derived(s.e.value)}
            {const len = $derived(pulled?.id === s.e.id ? pulled.len : s.len)}
            {const h = $derived(Math.max(20, (Math.max(20, len) / 60) * H - 2))}
            <div
              class={['tap block', { done: isDone(s.e), past: s.phase === 'past', running: s.phase === 'running' && d === today, school: s.school, open: ui.open === s.e.id, picked: ui.picked.has(s.e.id), cursor: ui.cursor === s.e.id, away: drag.has(s.e.id), fresh: ui.fresh.has(s.e.id), small: h < 40, pulling: pulled?.id === s.e.id, clash: s.clash }]}
              style="{hue(look.hue(t))};top:{(s.start / 60) * H}px;height:{h}px;left:calc({(s.lane / s.of) * 100}% + 2px);width:calc({100 / s.of}% - 4px);--i:{i * 2 + j}"
              data-task={s.school ? undefined : s.e.id} data-land={s.e.id} role="button" tabindex="0" data-quiet onclick={(ev) => click(ev, s.e)} onkeydown={(k) => { if (k.key === 'Enter' && k.target === k.currentTarget) ui.show(s.e.id) }} onpointerdown={(p) => { p.stopPropagation(); drag.press(p, s.e) }}
              transition:pop
            >
              <span class="ttl"><Strike text={t.title} done={isDone(s.e)} /></span>
              {#if h >= 40}<span class="tm num">{hhmm(s.start)}{len ? `–${hhmm(s.start + len)}` : ''}</span>{/if}
              {#if h >= 74 && look.icon(t)}<Icon name={look.icon(t)!} size={20} fill class="corner" />{/if}
              {#if !s.school}
                <button class="tick" aria-label="Zrobione: {t.title}" onclick={(ev) => { ev.stopPropagation(); toggleDone(s.e) }} onpointerdown={(p) => p.stopPropagation()}><Icon name="check" size={15} weight={700} /></button>
                <span class="grip" role="presentation" onpointerdown={(p) => stretch(p, s)} onclick={(ev) => ev.stopPropagation()}></span>
              {/if}
            </div>
          {/each}
          {#if fresh?.i === i}<div class="new" style="top:{(fresh.a / 60) * H}px;height:{((fresh.b - fresh.a) / 60) * H - 2}px" transition:pop={{ from: 0.9 }}><b class="num">{hhmm(fresh.a)}–{hhmm(fresh.b)}</b></div>{/if}
          {#if aim?.i === i && drag.on}<div class="new aim" style="{aim.hue};top:{(aim.min / 60) * H}px;height:{(Math.max(20, aim.len) / 60) * H - 2}px" transition:pop={{ from: 0.9 }}><b class="num">{hhmm(aim.min)}</b></div>{/if}
        </div>
      {/each}
    </div>
  </div>
  <aside class="rail scroll"><Tray /></aside>
</div>

<style>
  .week { height: 100%; container-type: inline-size; }
  .board { height: 100%; display: flex; flex-direction: column; min-width: 0; }
  .rail { display: none; }
  @container (min-width: 1040px) { .board { position: absolute; inset: 0 292px 0 0; } .rail { display: block; position: absolute; right: 0; top: 0; bottom: 0; width: 292px; padding: 16px 16px 40px 8px; } }
  .heads, .looses { display: grid; grid-template-columns: 58px repeat(7, minmax(0, 1fr)); padding-right: 10px; flex: none; }
  .grid { display: grid; grid-template-columns: 58px repeat(7, minmax(0, 1fr)); padding-right: 4px; flex: 1; min-height: 0; scrollbar-gutter: stable; position: relative; }
  .heads { padding-top: 12px; }
  .head { display: flex; align-items: center; justify-content: center; gap: 8px; height: 50px; border-radius: 16px; margin: 0 2px; animation: head var(--spatial) backwards; animation-delay: calc(var(--i) * 20ms); }
  @keyframes head { from { transform: translateY(-14px); opacity: 0; } }
  .no { position: relative; display: grid; place-items: center; width: 38px; height: 38px; font-size: 19px; }
  .no b { font-weight: 850; --opsz: 32; --rond: 100; position: relative; }
  .no > * { grid-area: 1 / 1; }
  .no i { width: 38px; height: 38px; background: var(--primary); clip-path: var(--s-circle); transform: scale(0); transition: transform var(--fast), clip-path var(--spatial); }
  .head:hover .no i { transform: none; background: var(--control); }
  .today .no i, .today:hover .no i { transform: none; clip-path: var(--s-cookie9); background: var(--primary); }
  .today .no b { color: var(--on-primary); }
  .today .t-small { color: var(--primary); font-weight: 750; }
  .head.past .no b { color: var(--text3); }

  .looses { border-bottom: 2px solid var(--card); min-height: 40px; max-height: 148px; overflow: auto; scrollbar-width: none; }
  :global([data-travel]) .looses { overflow: visible; }
  .side { color: var(--text3); padding: 12px 0 0 10px; font-size: 10.5px; }
  .cell { display: flex; flex-direction: column; gap: 3px; padding: 5px 2px 6px; margin: 0 1px; min-width: 0; border-radius: 12px; transition: background-color var(--fx); }
  .cell.wanted { background: var(--card); min-height: 38px; }
  .cell.hot { background: var(--primary-container); }
  .chip { height: 26px; flex: none; padding: 0 9px; border-radius: 9px; background: var(--c-box); color: var(--c-onbox); font-size: 12.5px; font-weight: 700; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; transition: border-radius var(--fast); }
  .chip:hover { border-radius: 13px; }
  .chip.done { background: var(--card); }

  .hours { position: relative; height: calc(var(--h) * 24); }
  .hours span { position: absolute; left: 10px; color: var(--text3); }
  .hours .gone { opacity: 0; }
  .nowt { position: absolute; left: 7px; padding: 1px 4px; border-radius: 6px; background: var(--primary); color: var(--on-primary); font-weight: 850; }
  .col { position: relative; height: calc(var(--h) * 24); border-left: 2px solid var(--pane); background: repeating-linear-gradient(transparent 0 calc(var(--h) - 1.5px), var(--card) calc(var(--h) - 1.5px) var(--h)); transition: background-color var(--fx); }
  .col.today { background-color: color-mix(in srgb, var(--primary) 5%, transparent); }
  .col.hot { background-color: color-mix(in srgb, var(--primary) 10%, transparent); }
  .sleep { position: absolute; left: 0; right: 0; pointer-events: none; background: color-mix(in srgb, var(--bg) 62%, transparent); border-radius: 0 0 14px 14px; }
  .late { border-radius: 14px 14px 0 0; }

  .block { container: block / inline-size; position: absolute; padding: 5px 9px; border-radius: 12px; background: var(--c-box); color: var(--c-onbox); overflow: hidden; cursor: pointer; line-height: 1.2; transition: top var(--spatial), height var(--spatial), left var(--spatial), width var(--spatial), border-radius var(--fast), opacity var(--fx), background-color var(--fx); }
  .entering .block { animation: pop var(--spatial) backwards; animation-delay: calc(var(--i) * 12ms); }
  @keyframes pop { from { transform: scale(0.7); opacity: 0; } }
  .block:hover { border-radius: 18px; z-index: 3; }
  .block:active { transform: scale(0.98); }
  .ttl { display: block; font-size: 13px; font-weight: 750; --rond: 60; }
  .tm { font-size: 11.5px; font-weight: 600; opacity: 0.8; }
  .small { padding: 2px 9px; } .small .ttl { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; font-size: 12px; line-height: 17px; }
  .block.past { opacity: 0.62; }
  .block.past:hover { opacity: 1; }
  .block.done { background: var(--card); color: var(--text2); opacity: 0.75; }
  .block.running { background: var(--c); color: var(--c-on); }
  .block.school { background: var(--control); color: var(--text2); cursor: default; }
  .block.clash { box-shadow: 0 0 0 1.5px var(--error); }
  .block.open, .block.picked, .chip.open, .chip.picked { box-shadow: 0 0 0 2.5px var(--secondary); border-radius: 18px; z-index: 4; }
  .block.cursor { box-shadow: 0 0 0 2.5px var(--secondary); }
  .block.away, .chip.away { opacity: 0.25; }
  .block.pulling { transition: none; z-index: 5; }
  .block.fresh { animation: landed var(--fast); }
  @keyframes landed { from { transform: scale(1.08, 0.8); } }
  .block :global(.corner) { position: absolute; right: 8px; bottom: 8px; opacity: 0.6; }
  @container block (max-width: 72px) { .tm, .block :global(.corner), .tick { display: none; } .ttl { font-size: 11.5px; overflow-wrap: anywhere; hyphens: auto; } }
  @container (max-width: 640px) {
    .heads, .looses, .grid { grid-template-columns: 44px repeat(7, minmax(0, 1fr)); padding-right: 0; }
    .head { flex-direction: column; gap: 0; height: 62px; margin: 0; }
    .block { padding: 4px 3px 4px 5px; } .small { padding: 1px 4px; } .chip { padding: 0 5px; text-overflow: clip; font-size: 11.5px; }
    .side { padding-left: 4px; } .hours span { left: 4px; } .nowt { left: 0; }
  }
  /* The dock floats over the bottom. */
  @media (max-width: 899px) { .grid { padding-bottom: 104px; } }
  .tick { position: absolute; right: 5px; top: 5px; width: 24px; height: 24px; display: grid; place-items: center; border-radius: 50%; background: var(--c); color: var(--c-on); transform: scale(0); transition: transform var(--fast), border-radius var(--fast); }
  .small .tick { top: 50%; margin-top: -9px; width: 18px; height: 18px; }
  .block:hover .tick, .block:focus-within .tick { transform: none; }
  .tick:hover { border-radius: 8px; }
  .running .tick { background: var(--c-on); color: var(--c); }
  .grip { position: absolute; left: 0; right: 0; bottom: 0; height: 9px; cursor: ns-resize; touch-action: none; }
  .grip::after { content: ''; position: absolute; left: 50%; bottom: 3px; width: 22px; height: 3.5px; margin-left: -11px; border-radius: 2px; background: currentColor; opacity: 0; transition: opacity var(--fx); }
  .block:hover .grip::after { opacity: 0.55; }
  .new { position: absolute; left: 2px; right: 2px; border-radius: 12px; background: color-mix(in srgb, var(--primary) 28%, transparent); box-shadow: inset 0 0 0 2px var(--primary); color: var(--text); padding: 4px 9px; font-size: 12.5px; pointer-events: none; z-index: 5; overflow: hidden; }
  .aim { background: color-mix(in srgb, var(--c) 26%, transparent); box-shadow: inset 0 0 0 2px var(--c); transition: top var(--fast); }
  .nowline { position: absolute; left: -1px; right: 0; height: 2.5px; margin-top: -1px; background: var(--primary); border-radius: 2px; pointer-events: none; }
  .nowline::before { content: ''; position: absolute; left: -5px; top: -4px; width: 11px; height: 11px; border-radius: 50%; background: var(--primary); }
</style>
