<script lang="ts">
  import type { Snippet } from 'svelte'
  import { pop } from '../lib/motion'
  import { layers, leave, outside } from '../lib/touch'

  /** A menu or a small form that grows out of what opened it. */
  let { anchor, onclose, children, side = 'bottom', align = 'start', pad = 8, label, width }: {
    anchor: HTMLElement | DOMRect | undefined
    onclose: () => void
    children: Snippet
    side?: 'bottom' | 'top' | 'right' | 'left'
    align?: 'start' | 'center' | 'end'
    pad?: number
    label?: string
    width?: number
  } = $props()

  let layer: HTMLElement | undefined
  let at = $state({ x: 0, y: 0, ox: 0, oy: 0, max: 600 })
  const back = document.activeElement as HTMLElement | null

  function place(node: HTMLElement) {
    node.showPopover()
    const put = () => {
      if (!anchor) return
      const a = anchor instanceof HTMLElement ? anchor.getBoundingClientRect() : anchor
      const w = node.offsetWidth, h = node.firstElementChild!.scrollHeight, gap = 8, edge = 12
      let s = side
      if (s === 'bottom' && a.bottom + gap + h > innerHeight - edge && a.top > innerHeight - a.bottom) s = 'top'
      else if (s === 'top' && a.top - gap - h < edge && a.top < innerHeight - a.bottom) s = 'bottom'
      else if (s === 'right' && a.right + gap + w > innerWidth - edge) s = 'left'
      else if (s === 'left' && a.left - gap - w < edge) s = 'right'
      const along = (start: number, len: number, own: number) => (align === 'start' ? start : align === 'end' ? start + len - own : start + (len - own) / 2)
      let x = s === 'right' ? a.right + gap : s === 'left' ? a.left - gap - w : along(a.left, a.width, w)
      let y = s === 'bottom' ? a.bottom + gap : s === 'top' ? a.top - gap - h : along(a.top, a.height, h)
      const max = s === 'bottom' ? innerHeight - edge - y : s === 'top' ? a.top - gap - edge : innerHeight - 2 * edge
      x = Math.max(edge, Math.min(x, innerWidth - w - edge))
      y = Math.max(edge, Math.min(y, innerHeight - Math.min(h, max) - edge))
      at = { x, y, ox: a.left + a.width / 2 - x, oy: a.top + a.height / 2 - y, max }
    }
    put()
    const ro = new ResizeObserver(put)
    ro.observe(node)
    addEventListener('scroll', put, true)
    return () => { ro.disconnect(); removeEventListener('scroll', put, true); if (node.contains(document.activeElement) || document.activeElement === document.body) back?.focus?.({ preventScroll: true }) }
  }
</script>

<div bind:this={layer} popover="manual" role="dialog" aria-label={label} class="layer" style="left:{at.x}px;top:{at.y}px" {@attach place} {@attach outside(() => onclose(), () => anchor)}>
  <div class="box scroll" style="padding:{pad}px;max-height:{at.max}px;transform-origin:{at.ox}px {at.oy}px;{width ? `width:${width}px` : ''}" transition:pop|global={{ from: 0.6 }} onoutrostart={() => layer && leave(layer)} onintrostart={() => layer && !layers.includes(layer) && layers.push(layer)}>
    {@render children()}
  </div>
</div>

<style>
  .layer { position: fixed; }
  .box { background: var(--surface-container-high); border-radius: 24px; box-shadow: var(--shadow); min-width: 160px; max-width: calc(100vw - 24px); --control: var(--surface-bright); --card: var(--surface-container-highest); }
</style>
