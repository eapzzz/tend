<script lang="ts">
  import { isDone, place, toggleDone, trash } from '../lib/actions'
  import { clock } from '../lib/clock.svelte'
  import { addDays } from '../lib/dates'
  import { drag } from '../lib/drag.svelte'
  import { look, ring } from '../lib/look.svelte'
  import type { Entry, Task } from '../lib/model'
  import { hue } from '../lib/theme'
  import { ui } from '../lib/ui.svelte'
  import Badge from './Badge.svelte'
  import Check from './Check.svelte'
  import IconButton from './IconButton.svelte'
  import Meta from './Meta.svelte'
  import Strike from './Strike.svelte'

  /** One task in any list: press opens, drag moves, Ctrl or Shift picks. */
  let { e, date = true, project = true, slim = false }: { e: Entry<Task>; date?: boolean; project?: boolean; slim?: boolean } = $props()
  const t = $derived(e.value)
  const done = $derived(isDone(e))
  const picked = $derived(ui.picked.has(e.id))

  function click(ev: MouseEvent) {
    if (ev.ctrlKey || ev.metaKey) { ui.pick(e.id); ui.cursor = e.id }
    else if (ev.shiftKey) range(ev.currentTarget as HTMLElement)
    else if (ui.picked.size) ui.pick(e.id)
    else ui.show(ui.open === e.id ? null : e.id)
  }
  function range(here: HTMLElement) {
    const ids = [...document.querySelectorAll<HTMLElement>('[data-task]')].map((n) => n.dataset.task!)
    const a = ids.indexOf(ui.cursor ?? e.id), b = ids.indexOf(here.dataset.task!)
    for (const id of ids.slice(Math.min(a < 0 ? b : a, b), Math.max(a, b) + 1)) ui.pick(id, true)
    getSelection()?.removeAllRanges()
  }
</script>

<div
  class={['tap row', { slim, picked, open: ui.open === e.id, cursor: ui.cursor === e.id, away: drag.has(e.id), fresh: ui.fresh.has(e.id) }]}
  data-task={e.id} data-land={e.id} role="button" tabindex="0" data-quiet style={hue(ring(t) ?? undefined)}
  onclick={click} onkeydown={(k) => { if (k.key === 'Enter' && k.target === k.currentTarget) ui.show(e.id) }} onpointerdown={(p) => drag.press(p, e)}
>
  <Check {done} onchange={() => toggleDone(e)} size={slim ? 22 : 26} label={done ? 'Zrobione, cofnij' : `Zrobione: ${t.title}`} />
  <span class="mid">
    <span class={slim ? 'ttl t-row s' : 'ttl t-row'}><Strike text={t.title} {done} /></span>
    <Meta task={t} {date} {project} />
  </span>
  {#if !done}
    <span class="acts" role="presentation" onpointerdown={(p) => p.stopPropagation()} onclick={(c) => c.stopPropagation()}>
      {#if t.plannedDate !== clock.today}<IconButton icon="today" label="Na dziś" size={34} onclick={() => place([e], clock.today)} />{/if}
      <IconButton icon="event_upcoming" label="Na jutro" size={34} onclick={() => place([e], addDays(clock.today, 1))} />
      {#if !slim}<IconButton icon="delete" label="Usuń" size={34} onclick={() => trash([e])} />{/if}
    </span>
  {/if}
  {#if !slim}<Badge icon={look.icon(t) ?? (t.emoji ? undefined : 'circle')} emoji={t.emoji} hue={look.hue(t) ?? null} size={40} />{/if}
</div>

<style>
  .row { --bg: var(--card); border-radius: inherit; display: flex; align-items: center; gap: 12px; min-height: 62px; padding: 10px 12px 10px 16px; cursor: pointer; background: var(--bg); }
  .slim { min-height: 48px; padding: 8px 10px 8px 14px; gap: 10px; }
  .mid { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 3px; }
  .s { font-size: 14.5px; }
  /* Over the end of the words, which fade out under them: were they to take room, the row would wrap anew and shove the page down. */
  .acts { position: absolute; right: 58px; top: 0; bottom: 0; display: flex; align-items: center; padding-left: 30px; border-radius: inherit; background: linear-gradient(to right, transparent, color-mix(in srgb, currentColor 8%, var(--bg)) 28px); opacity: 0; pointer-events: none; transition: opacity var(--fx); }
  .slim .acts { right: 6px; }
  .acts > :global(*) { translate: 14px 0; transition: translate var(--fast), background-color var(--fx), color var(--fx), transform var(--fast), border-radius var(--fast); }
  .acts:focus-within { opacity: 1; }
  @media (hover: hover) { .row:hover .acts { opacity: 1; pointer-events: auto; } }
  .row:hover .acts > :global(*), .acts:focus-within > :global(*) { translate: none; }
  .row.open, .row.picked { --bg: var(--secondary-container); border-radius: 20px; }
  .picked .ttl { color: var(--on-secondary-container); }
  .row.cursor::after { content: ''; position: absolute; inset: 0; border: 2px solid var(--secondary); border-radius: inherit; pointer-events: none; }
  .away { opacity: 0.35; }
  .fresh { animation: fresh var(--spatial); }
  @keyframes fresh { from { transform: scale(0.94); background: var(--primary-container); } }
</style>
