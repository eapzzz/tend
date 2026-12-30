<script lang="ts">
  import type { Snippet } from 'svelte'
  import { fade } from 'svelte/transition'
  import { leaving, reduced, spring } from '../lib/motion'
  import { leave, openModal, shutModal } from '../lib/touch'
  import IconButton from './IconButton.svelte'

  /** A form in the middle that grows out of the thing that opened it ([from]) and goes back there. */
  let { onclose, children, title, from, width = 520, label, foot, bare = false, scrim = true, place = 'center' }: {
    onclose: () => void
    children: Snippet
    title?: string
    label?: string
    from?: HTMLElement
    width?: number
    foot?: Snippet
    /** Only the box: no title row and no padding. */
    bare?: boolean
    scrim?: boolean
    /** `high` sits in the upper third, for things you type into while looking at the page. */
    place?: 'center' | 'high'
  } = $props()

  // The browser would choose the first button; a form starts in its field.
  const open = (node: HTMLDialogElement) => openModal(node, node.querySelector<HTMLElement>('[data-focus]'))
  const show = (node: HTMLDialogElement) => { open(node); return () => leave(node) }
  const host = (e: Event) => (e.target as HTMLElement).closest('dialog')!

  let was: HTMLElement | undefined = $state()
  // On its way back it still has to know where to, though whoever opened it may have let go of that by now.
  let home: HTMLElement | undefined
  $effect.pre(() => { home = from ?? home })
  let hidden: HTMLElement | undefined
  const me = $props.id()
  /** Unless another box has already grown out of the same thing. */
  const unlift = () => { if (hidden?.dataset.lifted === me) delete hidden.dataset.lifted }
  /** Shows the thing it came from as a copy inside the box, and takes the thing itself off the page meanwhile. */
  function lift(el: HTMLElement) {
    unlift()
    const s = getComputedStyle(el), copy = el.cloneNode(true) as HTMLElement
    for (const v of ['--c', '--c-on', '--c-box', '--c-onbox', '--card', '--control', '--text', '--primary', '--on-primary']) was!.style.setProperty(v, s.getPropertyValue(v))
    // What its surroundings gave it does not come along with a copy.
    Object.assign(copy.style, { width: `${el.offsetWidth}px`, height: `${el.offsetHeight}px`, margin: '0', backgroundColor: s.backgroundColor, color: s.color, borderRadius: '0', transform: 'none', animation: 'none', transition: 'none', position: 'relative', inset: 'auto', opacity: '1' })
    copy.inert = true
    delete copy.dataset.lifted
    copy.querySelectorAll('.ripple').forEach((r) => r.remove())
    was!.replaceChildren(copy)
    hidden = el
    el.dataset.lifted = me
  }
  $effect(() => unlift)

  /**
   * Material's container transform: the box starts as the thing it came from, in its size, place and
   * corners; that thing fades out of it while the form fades in, both as wide as the box is at the moment.
   */
  function grow(node: HTMLElement, _?: unknown, { direction }: { direction?: 'in' | 'out' | 'both' } = {}) {
    if (reduced()) { unlift(); return { duration: 120, css: (t: number) => `opacity: ${t}` } }
    const r = node.getBoundingClientRect()
    const out = leaving(node, direction)
    const curve = out ? { duration: 300, easing: (t: number) => 1 - (1 - t) ** 2.6 } : spring('spatial')
    const clamp = (v: number) => Math.max(0, Math.min(1, v)).toFixed(3)
    if (innerWidth <= 700) return { ...curve, css: (_t: number, u: number) => `transform: translateY(${100 * u}%)` }
    const a = home?.isConnected && !home.inert ? home.getBoundingClientRect() : null
    if (!a?.width || !was) { unlift(); return { ...curve, css: (t: number, u: number) => `transform: translateY(${26 * u}px) scale(${0.9 + 0.1 * t}); opacity: ${clamp(t * 1.8)}` } }
    const round = Math.min(parseFloat(getComputedStyle(home!).borderTopLeftRadius) || 0, a.height / 2)
    lift(home!)
    const own = home!.offsetWidth
    const dx = a.left + a.width / 2 - (r.left + r.width / 2), dy = place === 'high' ? a.top - r.top : a.top + a.height / 2 - (r.top + r.height / 2)
    return {
      ...curve,
      css: (t: number, u: number) => {
        const w = Math.max(8, a.width + (r.width - a.width) * t), h = Math.max(8, a.height + (r.height - a.height) * t)
        return `width: ${w}px; height: ${h}px; max-height: none; border-radius: ${round + (32 - round) * t}px; transform: translate(${dx * u}px, ${dy * u}px); --W: ${r.width}px; --H: ${r.height}px; --k: ${w / r.width}; --q: ${w / own}; --in: ${clamp((t - 0.12) * 2.4)}; --was: ${clamp(1 - t * 2.2)}`
      },
    }
  }
</script>

<!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
<dialog class={place} aria-label={label ?? title} {@attach show} oncancel={(e) => { e.preventDefault(); onclose() }} onpointerdown={(e) => { if (e.target === e.currentTarget) onclose() }} onkeydown={(e) => e.stopPropagation()}>
  <div class={['scrim', { light: !scrim }]} transition:fade|global={{ duration: reduced() ? 120 : 220 }}></div>
  <div class={['box', { bare }]} style:--w="{width}px" transition:grow|global onoutrostart={(e) => shutModal(host(e))} onintrostart={(e) => open(host(e))}>
    <div class="inner">
      {#if !bare}
        <header>
          <h2 class="t-nav cut">{title}</h2>
          <IconButton icon="close" label="Zamknij" kind="tonal" onclick={onclose} />
        </header>
      {/if}
      <div class="body scroll">{@render children()}</div>
      {#if foot}<footer>{@render foot()}</footer>{/if}
    </div>
    <span class="was" bind:this={was} aria-hidden="true"></span>
  </div>
</dialog>

<style>
  dialog { position: fixed; z-index: 40; inset: 0; width: 100%; height: 100%; display: grid; place-items: center; padding: 20px; overflow: hidden; }
  dialog::backdrop { background: none; }
  .scrim { position: absolute; inset: 0; background: #000000a8; pointer-events: none; }
  dialog.high { place-items: start center; padding-top: 16vh; }
  .light { opacity: 0.45; }
  .inner { display: flex; flex-direction: column; min-height: var(--H, 0); flex: 0 1 auto; width: var(--W, 100%); opacity: var(--in, 1); transform: scale(var(--k)); transform-origin: top; }
  .was { position: absolute; left: 0; top: 0; pointer-events: none; opacity: var(--was, 0); transform: scale(var(--q)); transform-origin: 0 0; }
  /* Not `visibility`: a press on it while the box is still on its way back must open the box again. */
  :global([data-lifted]) { filter: opacity(0) !important; }
  .box { position: relative; display: flex; flex-direction: column; align-items: center; width: min(var(--w), 100%); max-height: 100%; background: var(--pane); border-radius: var(--r-xl); box-shadow: var(--shadow); overflow: hidden; --card: var(--surface-container-high); }
  header { display: flex; align-items: center; gap: 12px; padding: 22px 20px 12px 26px; }
  h2 { flex: 1; }
  .body { padding: 6px 20px 22px; min-height: 0; }
  .bare .body { padding: 0; }
  footer { display: flex; gap: 8px; justify-content: flex-end; padding: 14px 20px 20px; }
  @media (max-width: 700px) { dialog, dialog.high { padding: 0; place-items: end stretch; } .box { width: 100%; max-height: 94%; border-radius: var(--r-xl) var(--r-xl) 0 0; } }
</style>
