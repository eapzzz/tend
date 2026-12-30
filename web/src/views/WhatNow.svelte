<script lang="ts">
  import { nextUp } from '@tend/core'
  import { untrack } from 'svelte'
  import { toggleDone } from '../lib/actions'
  import { clock } from '../lib/clock.svelte'
  import { cap, hhmm, minutesOf, short } from '../lib/dates'
  import { deadlineLabel, durationLabel, isSchool, look } from '../lib/look.svelte'
  import type { Entry, Task } from '../lib/model'
  import { Follow, frames, reduced, reveal } from '../lib/motion'
  import { shapeOf } from '../lib/shapes'
  import { store } from '../lib/store.svelte'
  import { hue } from '../lib/theme'
  import { diffDays } from '../lib/dates'
  import { leave, openModal, origin, shutModal } from '../lib/touch'
  import { ui } from '../lib/ui.svelte'
  import Button from '../ui/Button.svelte'
  import Empty from '../ui/Empty.svelte'
  import Icon from '../ui/Icon.svelte'
  import IconButton from '../ui/IconButton.svelte'

  /** For when everything is equally loud: one card, one reason, three answers. A thrown card goes under the pile. */
  const at = $derived(look.current && isSchool(look.current.id) ? look.current : undefined)
  const free = $derived(at || !look.next ? null : minutesOf(look.next.value.plannedTime!) - clock.minute)
  const room = $derived(at ? `W szkole do ${hhmm(minutesOf(at.value.plannedTime!) + (at.value.durationMin ?? 0))}` : look.next && free !== null ? `Masz ${durationLabel(free)}, potem ${look.next.value.title}` : 'Do końca dnia nic już nie goni')
  const pile = $derived.by(() => {
    const byId = new Map(look.open.map((e) => [e.id, e]))
    return nextUp(look.open.map((e) => ({ id: e.id, task: e.value })), clock.today, free).flatMap((id) => byId.get(id) ?? [])
  })
  let turn = $state(0)
  /** The visible few, each with a number of its own, so a card keeps being itself while it climbs. */
  const seen = $derived(Array.from({ length: Math.min(4, pile.length) }, (_, i) => ({ n: turn + i, depth: i, e: pile[(turn + i) % pile.length] })))
  const top = $derived(seen[0]?.e)
  const from = origin()
  const close = () => { ui.whatNow = false }

  function why(t: Task): [string, string] {
    if (t.deadline && diffDays(clock.today, t.deadline) <= 2) return ['flag', cap(deadlineLabel(t.deadline, clock.today).text)]
    if ((t.priority ?? 4) < 4) return ['priority_high', `Priorytet P${t.priority}`]
    if (t.plannedDate === clock.today) return ['today', 'Zaplanowane na dziś']
    if (t.plannedDate) return ['history', `Czeka od ${short(t.plannedDate, clock.today)}`]
    const p = look.project(t)
    return p ? ['folder', `Z projektu ${p.value.name}`] : ['inbox', 'Pomysł z Inboxu']
  }
  const howLong = (t: Task) => (!t.durationMin ? 'Zacznij od 25 minut' : free === null ? durationLabel(t.durationMin) : t.durationMin <= free ? `${durationLabel(t.durationMin)}, zmieści się` : `${durationLabel(t.durationMin)}, zrób kawałek`)

  // The card in hand
  const x = new Follow(0, 0.7, 420), y = new Follow(0, 0.7, 420)
  let hand = $state({ x: 0, y: 0 }), held = $state(false), flying = $state(false)
  let stop: (() => void) | undefined
  const run = () => { stop?.(); stop = frames((dt) => { x.step(dt); y.step(dt); hand = { x: x.value, y: y.value }; if (x.resting && y.resting) { hand = { x: 0, y: 0 }; return false } }) }
  $effect(() => () => stop?.())
  function deal() { stop?.(); turn++; x.value = x.goal = y.value = y.goal = x.velocity = y.velocity = 0; hand = { x: 0, y: 0 }; flying = false }
  function toss(dir: number, vy = -0.12) {
    if (flying || pile.length < 2) return
    if (reduced()) return deal()
    flying = true
    stop?.()
    const x0 = hand.x, y0 = hand.y, far = innerWidth * 0.62 + 260, began = performance.now()
    stop = frames(() => {
      const t = Math.min(1, (performance.now() - began) / 300), k = 1 - (1 - t) ** 1.8
      hand = { x: x0 + (dir * far - x0) * k, y: y0 + vy * far * k + 90 * t * t }
      if (t === 1) { deal(); return false }
    })
  }
  function grab(ev: PointerEvent) {
    if (flying || ev.button) return
    const el = ev.currentTarget as HTMLElement
    el.setPointerCapture(ev.pointerId)
    held = true; stop?.()
    const x0 = ev.clientX - hand.x, y0 = ev.clientY - hand.y
    let last = performance.now(), v = 0
    const move = (m: PointerEvent) => { const t = performance.now(), nx = m.clientX - x0; v = v * 0.5 + ((nx - hand.x) / Math.max(1, t - last)) * 0.5; last = t; hand = { x: nx, y: m.clientY - y0 } }
    el.addEventListener('pointermove', move)
    el.addEventListener('lostpointercapture', () => {
      el.removeEventListener('pointermove', move)
      held = false
      const speed = performance.now() - last < 80 ? v : 0
      if ((Math.abs(hand.x) > 150 || Math.abs(speed) > 0.7) && pile.length > 1) toss(Math.sign(speed || hand.x), hand.y / innerWidth)
      else { x.value = hand.x; y.value = hand.y; x.velocity = speed * 1000; run() }
    }, { once: true })
  }

  function begin(e: Entry<Task>) {
    const len = e.value.durationMin || 25
    store.act(`Teraz: ${e.value.title}`, () => store.edit(e, { ...e.value, plannedDate: clock.today, plannedTime: hhmm(clock.minute), durationMin: free === null ? len : Math.min(len, Math.max(5, free)) }))
    ui.focus = e.id
    setTimeout(close, 500)
  }
  function key(ev: KeyboardEvent) {
    ev.stopPropagation()
    const run = (f: () => void) => { ev.preventDefault(); f() }
    if (ev.key === 'Escape') run(close)
    else if (ev.key === 'ArrowRight') run(() => toss(1))
    else if (ev.key === 'ArrowLeft') run(() => toss(-1))
  }
  const show = (node: HTMLDialogElement) => { openModal(node, node); return () => leave(node) }
  const calm = untrack(() => reduced())
</script>

<!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
<dialog tabindex="-1" data-quiet aria-label="Co teraz?" {@attach show} transition:reveal|global={from} onoutrostart={(ev) => shutModal(ev.currentTarget)} onintrostart={(ev) => openModal(ev.currentTarget, ev.currentTarget)} oncancel={(ev) => { ev.preventDefault(); close() }} onkeydown={key}>
  <header><div><h1 class="t-date">Co teraz?</h1><p class="t-title">{room}</p></div><IconButton icon="close" label="Zamknij" shortcut="Esc" kind="tonal" size={52} onclick={close} /></header>
  {#if !top}<div class="none"><Empty icon="coffee" title="Nic nie czeka" text="Możesz spokojnie nic nie robić." /></div>
  {:else}
    <div class="pile">
      {#each seen as c (c.n)}
        {const t = $derived(c.e.value)}
        {const first = $derived(c.depth === 0)}
        {const [icon, text] = $derived(why(t))}
        <!-- svelte-ignore a11y_no_static_element_interactions -->
        <div class={['card', { first, held: first && held }]} inert={!first} style="{hue(look.hue(t))};--d:{c.depth};--s:{c.n % 2 ? 1 : -1};z-index:{9 - c.depth};{first ? `transform:translate(${hand.x}px,${hand.y}px) rotate(${hand.x / 22}deg);${held || flying || hand.x ? 'transition:none' : ''}` : ''}" onpointerdown={first ? grab : undefined}>
          <span class="pic"><i class={{ still: calm || !first }} style="clip-path:var(--s-{shapeOf(c.e.id)})"></i><Icon name={look.icon(t) ?? 'circle'} size={64} fill /></span>
          <h2 class="t-large">{t.title}</h2>
          {#if t.notes}<p class="t-meta note">{t.notes}</p>{/if}
          <div class="tags"><span class="t-chip"><Icon name={icon} size={18} fill />{text}</span><span class="t-chip"><Icon name="timer" size={18} fill />{howLong(t)}</span>{#if t.checklist?.length}<span class="t-chip num"><Icon name="checklist" size={18} />{t.checklist.filter((k) => k.done).length} z {t.checklist.length}</span>{/if}</div>
        </div>
      {/each}
    </div>
    <div class="act" style={hue(look.hue(top.value))}>
      <Button size="l" icon="shuffle" disabled={pile.length < 2} onclick={() => toss(turn % 2 ? 1 : -1)}>Inne</Button>
      <Button size="l" kind="hue" icon="play_arrow" onclick={() => begin(top)}>Zaczynam</Button>
      <Button size="l" icon="check" onclick={() => toggleDone(top, 0)}>Już zrobione</Button>
    </div>
    {#if pile.length > 1}<p class="t-small tip">Odrzuć kartę na bok, żeby zobaczyć następną</p>{/if}
  {/if}
</dialog>

<style>
  dialog { position: fixed; z-index: 44; inset: 0; width: 100%; height: 100%; display: flex; flex-direction: column; align-items: center; background: var(--bg); overflow: hidden; outline: 0; }
  dialog::backdrop { background: none; }
  header { width: 100%; display: flex; justify-content: space-between; align-items: flex-start; padding: 26px 30px 0 40px; }
  header p { color: var(--text2); padding-top: 2px; }
  .none { margin: auto; }
  .pile { position: relative; flex: 1; width: min(460px, calc(100vw - 40px)); max-height: 520px; margin: auto 0; }
  .card {
    position: absolute; inset: 24px 0; display: flex; flex-direction: column; padding: 30px 32px 28px; border-radius: 44px; background: var(--c-box); color: var(--c-onbox); box-shadow: 0 14px 40px #0006;
    transform: translateY(calc(var(--d) * 20px)) scale(calc(1 - var(--d) * 0.055)) rotate(calc(var(--d) * var(--s) * 2.6deg)); transition: transform var(--spatial), filter var(--fxslow), box-shadow var(--fxslow); filter: brightness(calc(1 - var(--d) * 0.16)); animation: deal var(--spatial) calc((3 - var(--d)) * 70ms) backwards; user-select: none;
  }
  @keyframes deal { from { transform: translateY(70vh) rotate(14deg); } }
  .first { cursor: grab; touch-action: none; }
  .held { cursor: grabbing; box-shadow: 0 34px 70px #000a; }
  .pic { flex: 1; min-height: 0; display: grid; place-items: center; color: var(--c-on); }
  .pic > :global(*) { grid-area: 1 / 1; position: relative; }
  .pic i { height: min(190px, 100%); aspect-ratio: 1; background: var(--c); animation: turn 30s linear infinite; }
  .pic .still { animation: none; }
  @keyframes turn { to { transform: rotate(1turn); } }
  h2 { padding-top: 18px; display: -webkit-box; -webkit-line-clamp: 3; line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; overflow-wrap: anywhere; }
  .note { color: inherit; opacity: 0.85; padding-top: 6px; display: -webkit-box; -webkit-line-clamp: 2; line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
  .tags { display: flex; flex-wrap: wrap; gap: 6px; padding-top: 16px; }
  .tags span { display: inline-flex; align-items: center; gap: 7px; height: 34px; padding: 0 13px; border-radius: 17px; background: color-mix(in srgb, var(--c) 24%, transparent); }
  .tags span :global(.icon) { padding: 0; }
  .act { display: flex; flex-wrap: wrap; justify-content: center; gap: 10px; padding: 8px 20px 0; }
  .tip { padding: 16px 0 34px; color: var(--text3); }
  @media (max-width: 600px) { header { padding: 20px 18px 0 24px; } .act :global(.l) { height: 52px; padding: 0 20px; } }
</style>
