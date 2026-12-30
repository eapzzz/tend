<script lang="ts">
  import { untrack } from 'svelte'
  import { reduced } from '../lib/motion'

  /**
   * The big date. Its letters are one variable font, so each of them can get lighter as the cursor
   * comes near, as if pressed from below. In a new date only the letters that differ roll in, so paging
   * quickly through days does not blink.
   */
  let { text, dir = 1, class: cls = 't-date' }: { text: string; dir?: number; class?: string } = $props()

  function feel(node: HTMLElement) {
    if (!matchMedia('(hover: hover)').matches) return
    let x = 0, y = 0, near = false, raf = 0
    const letters = () => [...node.querySelectorAll<HTMLElement>('i')]
    const now = new WeakMap<HTMLElement, number>()
    const paint = () => {
      raf = 0
      let moving = false
      // Read every place first, then write: one layout pass per frame.
      const at = letters().map((el) => { const r = el.getBoundingClientRect(); return [el, r.left + r.width / 2, r.top + r.height / 2] as const })
      for (const [el, cx, cy] of at) {
        const pull = near ? Math.max(0, 1 - Math.hypot(cx - x, (cy - y) * 1.3) / 130) : 0
        const v = now.get(el) ?? 0
        const next = v + (pull - v) * 0.22
        if (Math.abs(next - pull) > 0.004) moving = true
        now.set(el, next)
        const e = next * next * (3 - 2 * next)
        el.style.fontWeight = String(Math.round(900 - 480 * e))
        el.style.transform = `translateY(${(-5 * e).toFixed(2)}px)`
        el.style.color = e > 0.01 ? `color-mix(in srgb, var(--primary) ${Math.round(e * 100)}%, currentColor)` : ''
      }
      if (moving) raf = requestAnimationFrame(paint)
    }
    const move = (e: PointerEvent) => {
      if (reduced()) return
      x = e.clientX; y = e.clientY
      const r = node.getBoundingClientRect()
      const was = near
      near = x > r.left - 90 && x < r.right + 90 && y > r.top - 70 && y < r.bottom + 70
      if ((near || was) && !raf) raf = requestAnimationFrame(paint)
    }
    addEventListener('pointermove', move, { passive: true })
    return () => { removeEventListener('pointermove', move); cancelAnimationFrame(raf) }
  }
</script>

<h1 class={cls} aria-label={text} {@attach feel}>
  <span aria-hidden="true">{#each text.split(' ') as word, w (w)}<b>{#each word as ch, i (i)}{#key ch}<i style="--dir:{untrack(() => dir)};animation-delay:{(w * 3 + i) * 14}ms">{ch}</i>{/key}{/each}</b>{' '}{/each}</span>
</h1>

<style>
  h1 { white-space: nowrap; }
  b, i { display: inline-block; font-style: normal; font-weight: inherit; }
  i { animation: roll var(--spatial) backwards; will-change: transform; }
  @keyframes roll { from { translate: 0 calc(var(--dir) * 0.55em); opacity: 0; } }
</style>
