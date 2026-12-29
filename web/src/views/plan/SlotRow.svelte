<script lang="ts">
  import { lessonLabel } from '@tend/core'
  import { isDone, save, toggleDone, trash } from '../../lib/actions'
  import { hhmm } from '../../lib/dates'
  import { drag } from '../../lib/drag.svelte'
  import { durationLabel, look, ring } from '../../lib/look.svelte'
  import type { Day } from '../../lib/model'
  import { hue } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Check from '../../ui/Check.svelte'
  import Icon from '../../ui/Icon.svelte'
  import IconButton from '../../ui/IconButton.svelte'
  import Strike from '../../ui/Strike.svelte'
  import { pillHeight, type Slot } from './day'

  let { s, day, now, showStart = true, showEnd = true }: { s: Slot; day: Day; now: number | null; showStart?: boolean; showEnd?: boolean } = $props()

  const t = $derived(s.e.value)
  const done = $derived(isDone(s.e))
  const past = $derived(done || s.phase === 'past')
  const running = $derived(s.phase === 'running' && now !== null && !done)
  const part = $derived(past ? 1 : running && s.len ? Math.min(1, Math.max(0, (now! - s.start) / s.len)) : 0)
  const checks = $derived(t.checklist ?? [])
  const lessons = $derived(s.school ? look.lessons(day)?.lessons.toSorted((a, b) => a.start.localeCompare(b.start)) : undefined)
  const clash = $derived(!!s.clash || !!s.clashed)

  /** The length under the finger while the pill's lower edge is being pulled. */
  let pulled: number | null = $state(null)
  const len = $derived(pulled ?? s.len)
  const h = $derived(pillHeight(len))
  const end = $derived(s.start + len)

  function stretch(e: PointerEvent) {
    e.stopPropagation(); e.preventDefault()
    const from = e.clientY, base = pillHeight(s.len)
    const el = e.currentTarget as HTMLElement
    el.setPointerCapture(e.pointerId)
    pulled = s.len
    const move = (m: PointerEvent) => { pulled = Math.min(1440 - s.start, Math.max(5, Math.round((base + m.clientY - from - 31) / 1.53 / 5) * 5)) }
    const up = () => {
      el.removeEventListener('pointermove', move)
      const v = pulled
      if (v !== null && v !== s.len) save(s.e, { ...t, durationMin: v }, `${t.title}: ${durationLabel(v)}`)
      pulled = null
    }
    el.addEventListener('pointermove', move)
    el.addEventListener('lostpointercapture', up, { once: true })
  }

  function click(e: MouseEvent) {
    if (s.school) return
    if (e.ctrlKey || e.metaKey || ui.picked.size) ui.pick(s.e.id)
    else ui.show(ui.open === s.e.id ? null : s.e.id)
  }
</script>

<div
  class={['slot', { school: s.school, tap: !s.school, open: ui.open === s.e.id, picked: ui.picked.has(s.e.id), cursor: ui.cursor === s.e.id, away: drag.has(s.e.id), pulling: pulled !== null }]}
  data-task={s.school ? undefined : s.e.id} style="{hue(look.hue(t))};--h:{h}px" role="button" tabindex="0" data-quiet
  onclick={click} onkeydown={(k) => { if (k.key === 'Enter' && k.target === k.currentTarget) ui.show(s.e.id) }} onpointerdown={(p) => drag.press(p, s.e)}
>
  <span class={['hours t-hour num', { clash }]}>
    {#if !len}<b class="mid">{hhmm(s.start)}</b>
    {:else}
      {#if showStart}<b class="top">{hhmm(s.start)}</b>{/if}
      {#if len >= 20 && !s.clashed && showEnd || pulled !== null}<b class="bot">{hhmm(end)}</b>{/if}
      {#if running && part > 0.12 && part < 0.88}<b class="now" style="top:calc(var(--h) * {part})">{hhmm(now!)}</b>{/if}
    {/if}
  </span>

  <span class={['pill', { moment: !len, past, running, clash, fresh: ui.fresh.has(s.e.id) }]} data-land={s.e.id}>
    <span class="fill" style="height:{part * 100}%"></span>
    <span class={['ic', { lit: part >= 0.55 }]}>{#if t.emoji && !look.icon(t)}{t.emoji}{:else}<Icon name={look.icon(t) ?? 'circle'} size={len ? 26 : 22} fill={past} />{/if}</span>
    {#if !s.school && len}<span class="grip" role="presentation" onpointerdown={stretch} onclick={(e) => e.stopPropagation()}></span>{/if}
  </span>

  <span class="text">
    <span class={['when t-meta num', { running }]}>
      {#if running && s.len}zostało {durationLabel(s.end - now!)}{:else if len}{hhmm(s.start)}–{hhmm(end)}, {durationLabel(len)}{:else}{hhmm(s.start)}{/if}
      {#if ring(t) && !done}<Icon name="flag" size={15} fill class="f{t.priority}" />{/if}
      {#if t.seriesId}<Icon name="repeat" size={15} />{/if}
      {#if t.notes}<Icon name="sticky_note_2" size={15} />{/if}
    </span>
    <span class="t-title"><Strike text={t.title} {done} /></span>
    {#if checks.length || running || s.clash}
      <span class="extra">
        {#if s.clash}<span class="mini bad"><Icon name="event_busy" size={16} />Nakłada się {durationLabel(s.clash)}</span>{/if}
        {#if running && !s.school}<button class="tap mini go" onclick={(e) => { e.stopPropagation(); ui.focus = s.e.id }}><Icon name="adjust" size={16} />Fokus</button>{/if}
        {#if checks.length}<span class="mini"><Icon name="check_box" size={16} /><span class="bar"><i style="width:{(checks.filter((c) => c.done).length / checks.length) * 100}%"></i></span>{checks.filter((c) => c.done).length}/{checks.length}</span>{/if}
      </span>
    {/if}
    {#if lessons}
      <ul class="lessons">
        {#each lessons as l (l.start + l.subject)}
          <li class={{ off: l.change === 'CANCELLED' }}>
            <span class="num t-small">{l.start}</span><span class="cut">{lessonLabel(l)}</span>
            {#if l.test}<em>{l.test}</em>{/if}
            {#if l.change === 'SUBSTITUTION'}<em class="sub">zastępstwo</em>{:else if l.change === 'CANCELLED'}<em class="sub">odwołane</em>{/if}
          </li>
        {/each}
      </ul>
    {/if}
  </span>

  {#if !s.school}
    <span class="acts" role="presentation" onpointerdown={(p) => p.stopPropagation()} onclick={(c) => c.stopPropagation()}>
      {#if !done}<IconButton icon="adjust" label="Fokus" shortcut="F" size={36} onclick={() => (ui.focus = s.e.id)} />{/if}
      <IconButton icon="delete" label="Usuń" size={36} onclick={() => trash([s.e])} />
    </span>
    <span class="ck"><Check {done} onchange={() => toggleDone(s.e)} label={done ? 'Zrobione, cofnij' : `Zrobione: ${t.title}`} /></span>
  {/if}
</div>

<style>
  .slot { position: relative; display: grid; grid-template-columns: var(--gl) var(--pw) minmax(0, 1fr) auto auto; align-items: center; min-height: calc(var(--h) + 8px); cursor: pointer; border-radius: 28px; transition: min-height var(--spatial), background-color var(--fx); padding-right: 14px; }
  .school { cursor: default; }
  .slot::before { left: 48px; }
  .slot.open::before, .slot.picked::before { opacity: 0.1; background: var(--primary); }
  .cursor::after { content: ''; position: absolute; inset: 0 0 0 48px; border: 2px solid var(--secondary); border-radius: 28px; pointer-events: none; }
  .away { opacity: 0.3; }
  .hours { position: relative; height: var(--h); color: var(--text3); transition: height var(--spatial); align-self: center; }
  .hours b { position: absolute; left: 6px; font-weight: inherit; line-height: 14px; }
  .top { top: -7px; }
  .bot { bottom: -7px; }
  .mid { top: calc(50% - 7px); }
  .now { color: var(--primary); font-weight: 900 !important; margin-top: -7px; }
  .clash.hours { color: var(--error); }
  .pulling .bot { color: var(--primary); }

  .pill { position: relative; justify-self: center; width: var(--pw); height: var(--h); border-radius: 26px; background: var(--control); overflow: hidden; display: grid; place-items: center; transition: height var(--spatial), width var(--fast), transform var(--fast); }
  .pulling .pill, .pulling .hours, .slot.pulling { transition: none; }
  .moment { width: 44px; }
  .slot:hover .pill { transform: scaleX(1.05); }
  .slot:active .pill { transform: scale(0.95); }
  .pill.clash { box-shadow: inset 0 0 0 2px var(--error); }
  .fill { position: absolute; left: 0; right: 0; top: 0; background: var(--c); transition: height var(--slow); }
  .running .fill { animation: breathe 1.5s ease-in-out infinite alternate; }
  @keyframes breathe { from { opacity: 0.6; } }
  .ic { position: relative; display: grid; color: var(--c); font-size: 22px; line-height: 1; transition: color var(--fx), transform var(--fast); }
  .ic.lit { color: var(--c-on); }
  .slot:hover .ic { transform: scale(1.12) rotate(-6deg); }
  .fresh { animation: land var(--fast); }
  @keyframes land { from { transform: scale(1.35, 0.7); } }
  .grip { position: absolute; left: 0; right: 0; bottom: 0; height: 16px; cursor: ns-resize; touch-action: none; }
  .grip::after { content: ''; position: absolute; left: 50%; bottom: 5px; width: 20px; height: 4px; margin-left: -10px; border-radius: 2px; background: currentColor; opacity: 0; transform: scaleX(0.3); transition: opacity var(--fx), transform var(--fast); }
  .slot:hover .grip::after { opacity: 0.45; transform: none; }
  .past .grip { color: var(--c-on); }

  .text { padding: 8px 14px 8px 18px; min-width: 0; display: flex; flex-direction: column; gap: 1px; }
  .when { display: flex; align-items: center; gap: 6px; color: var(--text3); }
  .when.running { color: var(--primary); font-weight: 700; }
  .when :global(.f1) { color: var(--h-red); } .when :global(.f2) { color: var(--h-orange); } .when :global(.f3) { color: var(--h-night); }
  .extra { display: flex; flex-wrap: wrap; gap: 6px; padding-top: 7px; }
  .mini { display: inline-flex; align-items: center; gap: 6px; height: 28px; padding: 0 11px 0 8px; border-radius: 14px; background: var(--control); color: var(--text2); font-size: 13px; font-weight: 700; font-stretch: 108%; --rond: 60; }
  .go { background: var(--primary); color: var(--on-primary); transition: border-radius var(--fast), transform var(--fast); }
  .go:hover { transform: scale(1.05); }
  .go:active { border-radius: 8px; }
  .bad { background: var(--error-container); color: var(--on-error-container); }
  .bar { width: 44px; height: 5px; border-radius: 3px; background: var(--outline-variant); overflow: hidden; }
  .bar i { display: block; height: 100%; border-radius: 3px; background: var(--c); transition: width var(--spatial); }
  .lessons { display: flex; flex-direction: column; gap: 2px; padding-top: 8px; }
  .lessons li { display: flex; align-items: center; gap: 10px; padding: 6px 12px; background: var(--card); border-radius: 6px; font-size: 14px; font-weight: 600; }
  .lessons li:first-child { border-radius: 14px 14px 6px 6px; } .lessons li:last-child { border-radius: 6px 6px 14px 14px; }
  .lessons em { font-style: normal; font-size: 12px; font-weight: 750; padding: 2px 8px; border-radius: 8px; background: var(--error-container); color: var(--on-error-container); }
  .lessons .sub { background: var(--secondary-container); color: var(--on-secondary-container); }
  .off .cut { text-decoration: line-through; color: var(--text3); }

  .acts { display: flex; opacity: 0; transform: translateX(10px); transition: opacity var(--fx), transform var(--fast); }
  .slot:hover .acts, .slot:focus-within .acts { opacity: 1; transform: none; }
  @media (hover: none), (max-width: 899px) { .acts { display: none; } }
  .ck { padding: 0 6px; }
</style>
