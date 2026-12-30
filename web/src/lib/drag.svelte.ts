import { tick } from 'svelte'
import { isSchool } from './look.svelte'
import type { Entry, Task } from './model'
import { Follow, frames, reduced } from './motion'
import { store } from './store.svelte'
import { ui } from './ui.svelte'

export interface Spot {
  /** Called as the task moves above it; answers what a drop here would do, null when it would do nothing. */
  over: (x: number, y: number) => string | null
  leave?: () => void
  drop: (list: Entry<Task>[], x: number, y: number) => void
}

const spots = new Map<Element, Spot>()

/** Makes an element take dropped tasks. */
export const spot = (s: Spot) => (node: HTMLElement) => { node.dataset.drop = ''; spots.set(node, s); return () => { spots.delete(node) } }

/** Tasks in the air. The ghost hangs from the cursor on springs, so it swings, tilts and settles. */
class Drag {
  list: Entry<Task>[] = $state.raw([])
  /** What happens if you let go now. */
  hint: string | null = $state(null)
  /** Let go and flying to its place. */
  landing = $state(false)
  size = { w: 240, h: 44 }
  readonly x = new Follow(0, 0.75, 900)
  readonly y = new Follow(0, 0.75, 900)
  readonly tilt = new Follow(0, 0.5, 260)
  readonly zoom = new Follow(1, 0.55, 500)
  /** The ghost's element, moved directly, not through state: this runs on every frame. */
  ghost: HTMLElement | null = null

  /** In the air; once let go, the task fades in at its place while the ghost fades out there. */
  has(id: string) { return !this.landing && this.list.some((e) => e.id === id) }
  get on() { return this.list.length > 0 && !this.landing }

  /** Watches a pressed element and lifts its task once the pointer really moves (touch: after a long press). */
  press(e: PointerEvent, entry: Entry<Task>) {
    if (e.button !== 0 || this.list.length || isSchool(entry.id)) return
    const el = e.currentTarget as HTMLElement
    const from = { x: e.clientX, y: e.clientY }
    const touch = e.pointerType === 'touch'
    let hold: ReturnType<typeof setTimeout> | undefined
    const off = () => { clearTimeout(hold); removeEventListener('pointermove', move); removeEventListener('pointerup', off); removeEventListener('pointercancel', off) }
    const go = (x: number, y: number) => { off(); this.lift(entry, el, from, x, y, e.pointerId) }
    const move = (m: PointerEvent) => {
      if (m.pointerId !== e.pointerId) return
      const far = Math.hypot(m.clientX - from.x, m.clientY - from.y) > (touch ? 10 : 6)
      if (far) { if (touch) off(); else go(m.clientX, m.clientY) }
    }
    if (touch) hold = setTimeout(() => go(from.x, from.y), 380)
    addEventListener('pointermove', move)
    addEventListener('pointerup', off)
    addEventListener('pointercancel', off)
  }

  private lift(entry: Entry<Task>, el: HTMLElement, from: { x: number; y: number }, x: number, y: number, pointer: number) {
    const r = el.getBoundingClientRect()
    this.list = ui.picked.has(entry.id) && ui.picked.size > 1 ? [...ui.picked].flatMap((id) => store.task(id) ?? []) : [entry]
    this.size = { w: Math.min(280, Math.max(150, r.width)), h: 48 }
    // Hang it by the point that was grabbed, kept inside the smaller ghost.
    const gx = Math.min(from.x - r.left, this.size.w - 20), gy = 24
    this.x.value = r.left; this.y.value = from.y - gy
    this.x.velocity = this.y.velocity = this.tilt.value = this.tilt.velocity = 0
    this.zoom.value = 0.92; this.zoom.goal = 1.04
    this.landing = false
    let px = x, py = y, over: Spot | null = null
    document.documentElement.classList.add('dragging')
    getSelection()?.removeAllRanges()

    const aim = () => {
      this.x.goal = px - gx; this.y.goal = py - gy
      const node = document.elementFromPoint(px, py)?.closest('[data-drop]')
      const next = (node && spots.get(node)) || null
      if (next !== over) { over?.leave?.(); over = next }
      this.hint = over?.over(px, py) ?? null
    }
    const stop = frames((dt) => {
      const edge = 70
      let box = document.elementFromPoint(px, py)?.closest('.scroll')
      while (box && box.scrollHeight <= box.clientHeight + 1) box = box.parentElement?.closest('.scroll')
      if (box && this.on) {
        const b = box.getBoundingClientRect()
        const push = py < b.top + edge ? py - b.top - edge : py > b.bottom - edge ? py - b.bottom + edge : 0
        if (push) { box.scrollTop += push * dt * 12; aim() }
      }
      this.draw(dt)
    })
    const move = (m: PointerEvent) => { if (m.pointerId === pointer) { px = m.clientX; py = m.clientY; aim() } }
    const still = (t: TouchEvent) => t.preventDefault()
    const end = async (drop: boolean) => {
      removeEventListener('pointermove', move); removeEventListener('pointerup', up); removeEventListener('pointercancel', cancel); removeEventListener('keydown', key, true); removeEventListener('touchmove', still)
      document.documentElement.classList.remove('dragging')
      const works = drop && over && this.hint !== null
      const list = this.list
      over?.leave?.()
      this.landing = true
      if (works) { over!.drop(list, px, py); list.forEach((e) => ui.arrive(e.id)) }
      this.hint = null
      await tick()
      await new Promise(requestAnimationFrame)
      const home = [...document.querySelectorAll<HTMLElement>(`[data-land="${CSS.escape(list[0].id)}"]`)].find((n) => n.offsetParent && inView(n)) ?? (works ? null : el.isConnected ? el : null)
      if (home) {
        const h = home.getBoundingClientRect()
        this.x.goal = h.left + Math.min(h.width, this.size.w) / 2 - this.size.w / 2; this.y.goal = h.top + Math.min(h.height, 60) / 2 - 24
        this.zoom.goal = 0.7
      } else this.zoom.goal = 0
      this.ghost?.animate([{ opacity: 1 }, { opacity: 0 }], { duration: reduced() ? 1 : 200, delay: reduced() ? 0 : home ? 90 : 0, fill: 'forwards' })
      setTimeout(() => { stop(); this.list = []; this.landing = false }, reduced() ? 1 : 300)
    }
    const up = (m: PointerEvent) => { if (m.pointerId === pointer) { swallowClick(); end(true) } }
    const cancel = () => end(false)
    const key = (k: KeyboardEvent) => { if (k.key === 'Escape') { k.preventDefault(); k.stopPropagation(); swallowClick(); end(false) } }
    addEventListener('pointermove', move)
    addEventListener('pointerup', up)
    addEventListener('pointercancel', cancel)
    addEventListener('keydown', key, true)
    addEventListener('touchmove', still, { passive: false })
    aim()
  }

  draw(dt: number) {
    if (reduced()) { this.x.value = this.x.goal; this.y.value = this.y.goal } else for (const s of [this.x, this.y, this.zoom]) s.step(dt)
    this.tilt.goal = reduced() ? 0 : Math.max(-9, Math.min(9, this.x.velocity * 0.006))
    this.tilt.step(dt)
    if (this.ghost) this.ghost.style.transform = `translate(${this.x.value}px, ${this.y.value}px) rotate(${this.tilt.value}deg) scale(${Math.max(0, this.zoom.value)})`
  }
}

const inView = (n: HTMLElement) => { const r = n.getBoundingClientRect(); return r.bottom > 0 && r.top < innerHeight && r.width > 0 }
/** The click a finished drag would cause must not open anything. */
function swallowClick() {
  const eat = (e: Event) => { e.preventDefault(); e.stopPropagation() }
  addEventListener('click', eat, { capture: true, once: true })
  setTimeout(() => removeEventListener('click', eat, true), 50)
}

export const drag = new Drag()
