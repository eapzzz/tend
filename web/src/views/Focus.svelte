<script lang="ts">
  import { onMount, untrack } from 'svelte'
  import { finishing, toggleDone } from '../lib/actions'
  import { clock } from '../lib/clock.svelte'
  import { hhmm, minutesOf, msOfDay, spanLabel } from '../lib/dates'
  import { look } from '../lib/look.svelte'
  import type { Task } from '../lib/model'
  import { fold, pop, reduced, reveal } from '../lib/motion'
  import { party } from '../lib/party'
  import { shapeOf } from '../lib/shapes'
  import { store } from '../lib/store.svelte'
  import { hue } from '../lib/theme'
  import { leave, openModal, origin, shutModal } from '../lib/touch'
  import { ui } from '../lib/ui.svelte'
  import Button from '../ui/Button.svelte'
  import Icon from '../ui/Icon.svelte'
  import IconButton from '../ui/IconButton.svelte'
  import WavyRing from '../ui/WavyRing.svelte'
  import Checklist from './Checklist.svelte'

  /** One thing and its time, with nothing else on the screen. */
  let { id }: { id: string } = $props()
  const e = $derived(store.task(id))
  const t = $derived(e?.value)
  let now = $state(Date.now())
  const start = $derived(t?.plannedDate && t.plannedTime ? msOfDay(t.plannedDate, minutesOf(t.plannedTime)) : Infinity)
  const end = $derived(start + (t?.durationMin ?? 0) * 60_000)
  const running = $derived(now >= start && now < end)
  /** It ran out while this screen was open; an old, missed task only offers to start. */
  let ran = $state(false)
  $effect(() => { if (running) ran = true })
  const over = $derived(!running && ran && now >= end)
  const left = $derived(Math.max(0, Math.ceil((end - now) / 1000)))
  const digits = $derived.by(() => { const h = Math.floor(left / 3600), m = Math.floor(left / 60) % 60, s = left % 60; return (h ? `${h}:${String(m).padStart(2, '0')}` : String(m)) + `:${String(s).padStart(2, '0')}` })
  const lengths = $derived([...new Set([15, 25, 45, 60, ...(t?.durationMin ? [t.durationMin] : [])])].sort((a, b) => a - b))
  let min = $state(untrack(() => t?.durationMin || 25))
  const done = $derived(finishing.has(id) || !!t?.completedAt)
  const side = $derived(!!t?.notes || !!t?.checklist?.length)
  const from = origin()

  const put = (c: Partial<Task>, label = '') => { if (e) store.act(label, () => store.edit(e, { ...e.value, ...c })) }
  const begin = () => { now = Date.now(); put({ plannedDate: clock.today, plannedTime: hhmm(clock.minute), durationMin: min }, `Teraz: ${t!.title}`) }
  const close = () => { ui.focus = null }
  function finish(ev: MouseEvent) {
    if (!done) party((ev.currentTarget as HTMLElement).getBoundingClientRect(), 40)
    toggleDone(e!, 1100)
  }

  onMount(() => {
    const beat = setInterval(() => { now = Date.now() }, 250)
    // The screen stays on while the time runs; the browser lets go of the lock whenever the tab hides.
    let lock: WakeLockSentinel | undefined
    const hold = () => { if (!document.hidden) navigator.wakeLock?.request('screen').then((l) => (lock = l)).catch(() => {}) }
    hold()
    document.addEventListener('visibilitychange', hold)
    return () => { clearInterval(beat); lock?.release(); document.removeEventListener('visibilitychange', hold); }
  })
  $effect(() => { document.title = running ? `${digits} ${t!.title}` : over ? `Czas minął: ${t!.title}` : (t?.title ?? 'Tend') })
  $effect(() => { if (!e) close() })

  const show = (node: HTMLDialogElement) => { openModal(node, node); return () => leave(node) }
</script>

{#if t}
  <!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
  <dialog tabindex="-1" data-quiet aria-label="Fokus: {t.title}" class={{ side, over, done }} style={hue(look.hue(t))} {@attach show} transition:reveal|global={from} onoutrostart={(ev) => shutModal(ev.currentTarget)} onintrostart={(ev) => openModal(ev.currentTarget, ev.currentTarget)}
    oncancel={(ev) => { ev.preventDefault(); close() }} onkeydown={(ev) => { ev.stopPropagation(); if (ev.key === 'Escape') { ev.preventDefault(); close() } }}>
    <span class="sky"><i style="clip-path:var(--s-{shapeOf(id)})"></i></span>
    <span class="x"><IconButton icon="close_fullscreen" label="Wróć do planu" shortcut="Esc" kind="hue" size={52} onclick={close} /></span>
    <section class="mid">
      <WavyRing part={running ? 1 - (end - now) / (end - start) : over ? 1 : 0} size={Math.min(440, innerHeight * 0.52, innerWidth * 0.86)} stroke={18} amp={over ? 3 : 8} waves={16} live={running}>
        <span class="face">
          <span class="sym"><i style="clip-path:var(--s-{shapeOf(id)})"></i><Icon name={look.icon(t) ?? 'circle'} size={34} fill /></span>
          {#if running}
            <span class={['time num', { long: digits.length > 5, last: left <= 60 }]} role="timer">{#each digits.split('') as c, i (digits.length - i)}{#key c}<b class={{ colon: c === ':' }}>{c}</b>{/key}{/each}</span>
            <span class="t-title">do końca, o {hhmm(minutesOf(t.plannedTime!) + t.durationMin!)}</span>
          {:else if over}<span class="t-large" in:pop>Czas minął</span><span class="t-title">Bez pośpiechu</span>
          {:else}<span class="time num">{min}<small>min</small></span><span class="t-title">{spanLabel(min)} na jedną rzecz</span>{/if}
        </span>
      </WavyRing>
      <h1 class="t-date">{t.title}</h1>
      {#if !running && !over}<div class="len" transition:fold>{#each lengths as m (m)}<button class={['tap t-button num', { on: m === min }]} onclick={() => (min = m)}>{m}</button>{/each}</div>{/if}
      <div class="act">
        {#if running || over}
          <Button size="l" icon="more_time" onclick={() => put({ durationMin: over ? Math.ceil((now - start) / 60_000) + 5 : t.durationMin! + 5 })}>5 minut</Button>
          <Button size="l" kind="hue" icon="check" onclick={finish}>{done ? 'Zrobione!' : 'Zrobione'}</Button>
        {:else}<Button size="l" kind="hue" icon="play_arrow" data-focus onclick={begin}>Zacznij teraz</Button><Button size="l" icon="check" onclick={finish}>Już zrobione</Button>{/if}
      </div>
    </section>
    {#if side}
      <aside class="scroll" in:pop|global={{ from: 0.95, x: 60, delay: reduced() ? 0 : 200, spring: 'spatial' }}>
        {#if t.checklist?.length}<Checklist items={t.checklist} onchange={(checklist) => put({ checklist })} />{/if}
        {#if t.notes}<p class="note">{t.notes}</p>{/if}
      </aside>
    {/if}
  </dialog>
{/if}

<style>
  dialog { position: fixed; z-index: 45; inset: 0; width: 100%; height: 100%; display: grid; place-items: center; background: var(--c-box); color: var(--c-onbox); overflow: hidden auto; outline: 0; transition: background-color var(--fxslow); --control: color-mix(in srgb, var(--c) 24%, transparent); --text: var(--c-onbox); }
  dialog::backdrop { background: none; }
  dialog.side { grid-template-columns: minmax(0, 1fr) min(420px, 38vw); }
  .sky { position: absolute; inset: 0; overflow: hidden; pointer-events: none; }
  .sky i { position: absolute; left: 50%; top: 50%; width: 128vmin; height: 128vmin; margin: -64vmin; background: color-mix(in srgb, var(--c) 11%, var(--c-box)); animation: turn 160s linear infinite; }
  .side .sky i { left: calc(50% - 210px); }
  @keyframes turn { to { transform: rotate(1turn); } }
  .x { position: absolute; z-index: 1; right: 22px; top: 22px; }
  .mid { position: relative; display: flex; flex-direction: column; align-items: center; text-align: center; padding: 24px; min-width: 0; max-width: 100%; animation: rise var(--slow) 120ms backwards; }
  @keyframes rise { from { transform: translateY(60px) scale(0.86); opacity: 0; } }
  .face { display: flex; flex-direction: column; align-items: center; gap: 4px; }
  .sym { display: grid; place-items: center; color: var(--c-on); margin-bottom: 8px; }
  .sym > :global(*) { grid-area: 1 / 1; position: relative; }
  .sym i { width: 68px; height: 68px; background: var(--c); animation: turn 26s linear infinite; }
  .done .sym i { clip-path: var(--s-burst) !important; transition: clip-path var(--spatial); }
  .time { display: inline-flex; align-items: baseline; font-size: 104px; font-weight: 900; line-height: 1; letter-spacing: -0.02em; --opsz: 32; --rond: 100; overflow: hidden; padding: 0 6px 6px; }
  .time.long { font-size: 78px; }
  .time b { font-weight: inherit; animation: tick var(--spatial); }
  .time small { font-size: 28px; padding-left: 8px; }
  .colon { opacity: 0.6; transform: translateY(-0.06em); animation: none !important; }
  @keyframes tick { from { transform: translateY(-60%); opacity: 0; } }
  .last { animation: beat 1s ease-in-out infinite; }
  @keyframes beat { 50% { transform: scale(1.04); } }
  .face .t-title { opacity: 0.8; }
  h1 { padding: 26px 0 22px; max-width: 18ch; text-wrap: balance; overflow-wrap: anywhere; }
  .len { display: flex; gap: 6px; padding-bottom: 18px; }
  .len button { min-width: 58px; height: 48px; padding: 0 14px; text-align: center; border-radius: 24px; background: var(--control); transition: border-radius var(--fast), background-color var(--fx), color var(--fx), transform var(--fast); }
  .len .on { background: var(--c); color: var(--c-on); border-radius: 14px; transform: scale(1.06); }
  .act { display: flex; flex-wrap: wrap; justify-content: center; gap: 10px; }
  aside { position: relative; width: calc(100% - 24px); max-height: calc(100% - 180px); justify-self: start; --card: color-mix(in srgb, var(--surface) 46%, var(--c-box)); --text3: color-mix(in srgb, var(--c-onbox) 60%, transparent); }
  .note { white-space: pre-wrap; padding: 16px 20px; margin-top: 10px; border-radius: 24px; background: var(--card); font-weight: 550; overflow-wrap: anywhere; }
  @media (max-width: 899px) { dialog.side { grid-template-columns: minmax(0, 1fr); align-content: start; } .side .mid { padding-top: 70px; } aside { width: calc(100% - 32px); justify-self: center; padding-bottom: 30px; max-height: none; } h1 { font-size: 32px; } .time { font-size: 76px; } .time.long { font-size: 60px; } }
</style>
