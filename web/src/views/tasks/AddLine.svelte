<script lang="ts">
  import { tick } from 'svelte'
  import { clock } from '../../lib/clock.svelte'
  import { cap, short } from '../../lib/dates'
  import { deadlineLabel, durationLabel } from '../../lib/look.svelte'
  import type { Task } from '../../lib/model'
  import { pop } from '../../lib/motion'
  import { draftOf, read, saveQuick } from '../../lib/quick'
  import { store } from '../../lib/store.svelte'
  import { ui } from '../../lib/ui.svelte'
  import Icon from '../../ui/Icon.svelte'
  import QuickField from '../../ui/QuickField.svelte'

  /** Adding in place: type, Enter, next one. What the list is about goes into every task. */
  let { base }: { base: Partial<Task> } = $props()
  let text = $state('')
  let on = $state(false)
  let el: HTMLTextAreaElement | undefined = $state()
  const r = $derived(read(text, clock.today))
  const t = $derived(r.lines.length === 1 ? draftOf(r.lines[0].text, r.lines[0].parsed, base, clock.today) : undefined)
  const said = $derived(!t || !r.tokens.length ? [] : [
    t.plannedDate && t.plannedDate !== base.plannedDate ? cap(short(t.plannedDate, clock.today)) : '', t.plannedTime, t.durationMin ? durationLabel(t.durationMin) : '',
    t.deadline ? deadlineLabel(t.deadline, clock.today).text : '',
  ].filter((x): x is string => !!x))
  async function key(e: KeyboardEvent) {
    if (e.key === 'Escape') { text = ''; return }
    if (e.key !== 'Enter' || e.shiftKey || e.isComposing) return
    e.preventDefault()
    if (e.ctrlKey || e.metaKey) { const q = text; text = ''; return ui.add(base, el, q) }
    const ids = saveQuick(r, base, clock.today, true)
    text = ''
    ids.forEach((id) => ui.arrive(store.shownAs(id)))
    await tick()
  }
</script>

<label class={['line', { on, full: text }]} onfocusin={() => (on = true)} onfocusout={() => (on = false)}>
  <span class="plus"><Icon name="add" size={24} weight={600} /></span>
  <QuickField bind:value={text} bind:el read={r} class="t-row" label="Dodaj zadanie do tej listy" placeholder="Dodaj zadanie" onkeydown={key} />
  {#each said as s (s)}<span class="said t-small num" transition:pop>{s}</span>{/each}
  {#if text}<kbd transition:pop>Enter</kbd>{/if}
</label>

<style>
  .line { display: flex; align-items: center; gap: 12px; min-height: 56px; margin-bottom: 18px; padding: 8px 18px 8px 12px; border-radius: 28px; background: var(--card); cursor: text; transition: border-radius var(--fast), background-color var(--fx), box-shadow var(--fx); }
  .line > :global(.qf) { flex: 1; min-width: 0; font-size: 16px; }
  .line:hover { background: var(--raised); }
  .on { border-radius: 18px; box-shadow: inset 0 0 0 2px var(--primary); background: var(--raised); }
  .plus { width: 36px; height: 36px; display: grid; place-items: center; border-radius: 50%; background: var(--primary-container); color: var(--on-primary-container); transition: border-radius var(--fast), transform var(--spatial), background-color var(--fx), color var(--fx); }
  .on .plus { border-radius: 12px; transform: rotate(90deg); background: var(--primary); color: var(--on-primary); }
  .full .plus { transform: rotate(180deg) scale(1.06); }
  .said { white-space: nowrap; padding: 3px 10px; border-radius: 10px; background: var(--control); color: var(--text); font-weight: 650; }
</style>
