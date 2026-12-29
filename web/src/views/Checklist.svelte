<script lang="ts">
  import { tick } from 'svelte'
  import { flip } from 'svelte/animate'
  import type { Check as Item } from '../lib/model'
  import { flipOpts, fold } from '../lib/motion'
  import { newId } from '../lib/store.svelte'
  import Check from '../ui/Check.svelte'
  import Icon from '../ui/Icon.svelte'
  import IconButton from '../ui/IconButton.svelte'

  /** Steps: Enter starts the next one, Backspace in an empty one removes it, the handle or Alt+arrows move it. */
  let { items, onchange }: { items: Item[]; onchange: (l: Item[]) => void } = $props()
  let box: HTMLElement
  let fresh = $state('')
  let held: string | null = $state(null)
  const done = $derived(items.filter((c) => c.done).length)
  const focus = async (i: number) => { await tick(); (box.querySelectorAll('input')[i] as HTMLInputElement | undefined)?.focus() }
  const patch = (id: string, c: Partial<Item>) => onchange(items.map((x) => (x.id === id ? { ...x, ...c } : x)))
  const move = (from: number, to: number) => { if (to < 0 || to >= items.length || from === to) return; const l = [...items]; l.splice(to, 0, ...l.splice(from, 1)); onchange(l) }

  function key(e: KeyboardEvent, i: number) {
    if (e.key === 'Enter') { e.preventDefault(); const l = [...items]; l.splice(i + 1, 0, { id: newId(), title: '' }); onchange(l); focus(i + 1) }
    else if (e.key === 'Backspace' && !items[i].title) { e.preventDefault(); onchange(items.filter((_, j) => j !== i)); focus(Math.max(0, i - 1)) }
    else if (e.altKey && e.key === 'ArrowUp') { e.preventDefault(); move(i, i - 1); focus(i - 1) }
    else if (e.altKey && e.key === 'ArrowDown') { e.preventDefault(); move(i, i + 1); focus(i + 1) }
    else if (e.key === 'ArrowDown') { e.preventDefault(); focus(i + 1) }
    else if (e.key === 'ArrowUp') { e.preventDefault(); focus(i - 1) }
  }
  function add(text: string) {
    const lines = text.split('\n').map((l) => l.replace(/^\s*(?:[-*•]|\d+[.)]|\[[ x]?\])\s+/i, '').trim()).filter(Boolean)
    if (lines.length) onchange([...items, ...lines.map((title) => ({ id: newId(), title }))])
    fresh = ''
  }
  function grab(e: PointerEvent, id: string) {
    e.preventDefault()
    const el = e.currentTarget as HTMLElement
    el.setPointerCapture(e.pointerId)
    held = id
    const go = (m: PointerEvent) => {
      const rows = [...box.querySelectorAll<HTMLElement>('.step')].map((r) => r.getBoundingClientRect())
      const at = items.findIndex((x) => x.id === id)
      if (at > 0 && m.clientY < rows[at - 1].top + rows[at - 1].height / 2) move(at, at - 1)
      else if (at < items.length - 1 && m.clientY > rows[at + 1].top + rows[at + 1].height / 2) move(at, at + 1)
    }
    el.addEventListener('pointermove', go)
    el.addEventListener('lostpointercapture', () => { el.removeEventListener('pointermove', go); held = null }, { once: true })
  }
</script>

<div class="group" bind:this={box}>
  {#if items.length}<div class="head"><span class="t-row">Kroki</span><span class="bar"><i style="width:{(done / items.length) * 100}%"></i></span><span class="t-small num">{done}/{items.length}</span></div>{/if}
  {#each items as c, i (c.id)}
    <div class={['step', { held: held === c.id }]} animate:flip={flipOpts()} in:fold out:fold>
      <Check done={!!c.done} size={22} label={c.title} onchange={(d) => patch(c.id, { done: d || undefined })} />
      <input class={{ done: c.done }} value={c.title} aria-label="Krok {i + 1}" oninput={(e) => patch(c.id, { title: e.currentTarget.value })} onkeydown={(e) => key(e, i)} />
      <span class="end"><IconButton icon="close" label="Usuń krok" size={30} onclick={() => onchange(items.filter((x) => x.id !== c.id))} /><span class="grip" role="presentation" onpointerdown={(e) => grab(e, c.id)}><Icon name="drag_indicator" size={20} /></span></span>
    </div>
  {/each}
  <div class="step new">
    <Icon name="add" size={22} />
    <input bind:value={fresh} placeholder={items.length ? 'Następny krok' : 'Rozbij na kroki'} onkeydown={(e) => { if (e.key === 'Enter') { e.preventDefault(); add(fresh) } else if (e.key === 'ArrowUp') focus(items.length - 1) }} onblur={() => add(fresh)} onpaste={(e) => { const x = e.clipboardData?.getData('text') ?? ''; if (x.includes('\n')) { e.preventDefault(); add(fresh + x) } }} />
  </div>
</div>

<style>
  .head { display: flex; align-items: center; gap: 12px; padding: 11px 18px 9px; }
  .bar { flex: 1; height: 6px; border-radius: 3px; background: var(--control); overflow: hidden; }
  .bar i { display: block; height: 100%; border-radius: 3px; background: var(--c); transition: width var(--spatial); }
  .step { display: flex; align-items: center; gap: 14px; min-height: 46px; padding: 4px 8px 4px 17px; position: relative; }
  .held { z-index: 1; background: var(--control); border-radius: 16px; box-shadow: var(--shadow); }
  input { flex: 1; min-height: 34px; font-weight: 600; }
  input.done { color: var(--text3); text-decoration: line-through; }
  .new { color: var(--text3); }
  .new input { color: var(--text); }
  .end { display: flex; align-items: center; opacity: 0; transition: opacity var(--fx); }
  .step:hover .end, .step:focus-within .end { opacity: 1; }
  .grip { display: grid; place-items: center; width: 28px; height: 34px; cursor: grab; color: var(--text3); touch-action: none; }
</style>
