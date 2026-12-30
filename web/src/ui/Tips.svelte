<script lang="ts">
  import { untrack } from 'svelte'
  import { pop } from '../lib/motion'
  import { ui } from '../lib/ui.svelte'

  // One tooltip for the page. Between neighbours it slides instead of blinking.
  let tip = $state({ text: '', key: undefined as string | undefined, x: 0, y: 0, below: true })
  let on = $state(false)
  let timer: ReturnType<typeof setTimeout> | undefined
  let current: HTMLElement | null = null

  function over(e: Event) {
    const t = (e.target as Element).closest?.<HTMLElement>('[data-tip]') ?? null
    if (t === current) return
    current = t
    clearTimeout(timer)
    if (!t?.dataset.tip) { timer = setTimeout(() => (on = false), 80); return }
    timer = setTimeout(() => {
      if (!t.isConnected) return
      const r = t.getBoundingClientRect()
      const below = r.bottom + 48 < innerHeight
      tip = { text: t.dataset.tip!, key: t.dataset.key, x: r.left + r.width / 2, y: below ? r.bottom + 8 : r.top - 8, below }
      on = true
    }, on ? 60 : 450)
  }
  // It stays the current one: after a press the tip waits until the cursor leaves and comes back.
  const hide = () => { clearTimeout(timer); on = false }
  // What it pointed at may be gone after a change of the screen.
  $effect(() => { void [ui.view, ui.mode, ui.day, ui.list, ui.open, ui.quick, ui.form]; untrack(hide) })
  /** Above dialogs and menus, which live in the browser's top layer. */
  const raise = (n: HTMLElement) => { n.showPopover() }
  let width = $state(0)
  const x = $derived(Math.max(width / 2 + 8, Math.min(innerWidth - width / 2 - 8, tip.x)))
</script>

<svelte:document onpointerover={over} onpointerdown={hide} onkeydown={hide} onscrollcapture={hide} />

{#if on}
  <div popover="manual" class="tip" style="transform:translate({x}px,{tip.y}px)" {@attach raise}>
    <div class={['at', { below: tip.below }]} bind:offsetWidth={width}><div class="box" transition:pop={{ from: 0.7, y: tip.below ? -6 : 6 }}>{tip.text}{#if tip.key}<kbd>{tip.key}</kbd>{/if}</div></div>
  </div>
{/if}

<style>
  .tip { position: fixed; left: 0; top: 0; pointer-events: none; transition: transform var(--glide); }
  .at { transform: translate(-50%, -100%); transition: transform var(--glide); }
  .at.below { transform: translate(-50%, 0); }
  .box { display: flex; align-items: center; gap: 8px; background: var(--inverse-surface); color: var(--surface); font-size: 13px; font-weight: 650; padding: 6px 11px; border-radius: 10px; white-space: nowrap; box-shadow: var(--shadow); }
  kbd { font: inherit; font-size: 11.5px; background: #0000001f; padding: 1px 6px; border-radius: 5px; margin-right: -4px; }
</style>
