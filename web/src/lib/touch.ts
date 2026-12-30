/** The last press; whole-screen things open out of it. After a key they open from the middle. */
let press = { x: 0, y: 0, at: -1e9 }
export const origin = () => (performance.now() - press.at < 1200 ? press : { x: innerWidth / 2, y: innerHeight / 2 })

/** Page-wide listeners, so no component has to carry its own ripple. */
export function installRipples() {
  addEventListener('pointerdown', (e) => {
    press = { x: e.clientX, y: e.clientY, at: performance.now() }
    const el = (e.target as Element).closest?.<HTMLElement>('.tap:not(:disabled)')
    if (!el || e.button !== 0 || document.documentElement.dataset.motion === 'less') return
    const r = el.getBoundingClientRect()
    const x = e.clientX - r.left, y = e.clientY - r.top
    const reach = Math.hypot(Math.max(x, r.width - x), Math.max(y, r.height - y)) * 1.15
    const box = document.createElement('span')
    box.className = 'ripple'
    const dot = document.createElement('i')
    dot.style.cssText = `left:${x - reach}px;top:${y - reach}px;width:${reach * 2}px;height:${reach * 2}px`
    box.append(dot)
    el.append(box)
    const since = performance.now()
    const end = () => setTimeout(() => { box.classList.add('off'); setTimeout(() => box.remove(), 340) }, Math.max(0, 200 - (performance.now() - since)))
    for (const t of ['pointerup', 'pointercancel', 'dragstart']) addEventListener(t, end, { once: true })
  }, { passive: true })
}

/** Runs [fn] when a press lands outside [node], also inside a layer opened from it only if it is not one of its children. */
export function outside(fn: () => void, opener?: () => unknown) {
  return (node: HTMLElement) => {
    const down = (e: PointerEvent) => {
      if (layers.at(-1) !== node || node.contains(e.target as Node)) return
      fn()
      // Its own button closes it, so the click that ends this press must not open it again.
      const by = opener?.()
      if (!(by instanceof Element) || !by.contains(e.target as Node)) return
      const eat = (c: Event) => { c.stopPropagation(); c.preventDefault() }
      addEventListener('click', eat, { capture: true, once: true })
      addEventListener('pointerup', () => setTimeout(() => removeEventListener('click', eat, true)), { capture: true, once: true })
    }
    const key = (e: KeyboardEvent) => { if (e.key === 'Escape' && layers.at(-1) === node) { e.preventDefault(); e.stopPropagation(); fn() } }
    layers.push(node)
    // The press that opened it must not close it.
    const t = setTimeout(() => addEventListener('pointerdown', down, true))
    addEventListener('keydown', key, true)
    return () => { clearTimeout(t); removeEventListener('pointerdown', down, true); removeEventListener('keydown', key, true); leave(node) }
  }
}
/** Open menus and dialogs, the last one on top. */
export const layers: HTMLElement[] = []
/** On its way out a layer no longer takes keys or presses. */
export const leave = (node: HTMLElement) => { const i = layers.indexOf(node); if (i >= 0) layers.splice(i, 1) }

/** Puts a `<dialog>` on top of the page, also one called back while it was still going away. */
export function openModal(node: HTMLDialogElement, first?: HTMLElement | null) {
  if (node.matches(':modal')) return
  node.removeAttribute('open')
  node.style.pointerEvents = ''
  node.showModal()
  if (first) focusNow(first)
  layers.push(node)
}
/** While it goes away the page under it is already in use again. */
export function shutModal(node: HTMLDialogElement) {
  leave(node)
  node.close()
  node.setAttribute('open', '')
  node.style.pointerEvents = 'none'
}

export const focusNow = (node: HTMLElement) => { node.focus({ preventScroll: true }); if (node instanceof HTMLInputElement || node instanceof HTMLTextAreaElement) node.setSelectionRange(node.value.length, node.value.length) }
