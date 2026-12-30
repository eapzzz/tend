import { Follow, frames, reduced, SPRINGS } from './motion'

/**
 * The mark of what is chosen, stretched over the element [on] answers with. Its front edge runs ahead
 * and the other one catches up. Both are springs steered from code: a CSS transition starts from a
 * standstill whenever the next click cuts it short, so quick clicks made it stumble and turn inside out.
 */
export function mark(on: () => HTMLElement | null | undefined, across: () => boolean = () => false) {
  return (node: HTMLElement) => {
    const track = node.parentElement!
    const a = new Follow(0), b = new Follow(0)
    let stop: (() => void) | undefined, was: HTMLElement | undefined, flat = false, end = 0, pad = 0
    const paint = () => {
      // It may stretch, but never out of its track, and never thinner than a pill.
      const least = 0.8 * (b.goal - a.goal)
      let from = Math.max(pad, a.value), to = Math.min(end - pad, b.value)
      if (to - from < least) { const mid = Math.max(pad + least / 2, Math.min(end - pad - least / 2, (from + to) / 2)); from = mid - least / 2; to = mid + least / 2 }
      node.style.transform = flat ? `translateX(${from}px)` : `translateY(${from}px)`
      node.style[flat ? 'width' : 'height'] = `${to - from}px`
    }
    const measure = (el: HTMLElement) => {
      let at = 0
      for (let n: HTMLElement | null = el; n && n !== track; n = n.offsetParent as HTMLElement | null) at += flat ? n.offsetLeft : n.offsetTop
      end = flat ? track.clientWidth : track.scrollHeight
      pad = parseFloat(getComputedStyle(track).paddingTop) / 2 || 0
      a.goal = at
      b.goal = at + (flat ? el.offsetWidth : el.offsetHeight)
    }
    const jump = () => { stop?.(); stop = undefined; for (const s of [a, b]) { s.value = s.goal; s.velocity = 0 } paint() }
    const step = (dt: number) => {
      // A frame that took long because the page was busy must not swallow the way.
      const h = Math.min(dt, 1 / 50)
      a.step(h); b.step(h); paint()
      if (a.resting && b.resting) { jump(); return false }
    }
    $effect(() => {
      const el = on() ?? undefined, turned = flat !== across()
      flat = across()
      node.classList.toggle('on', !!el)
      if (el) {
        measure(el)
        const [front, back] = a.goal >= a.value ? [b, a] : [a, b];
        [front.ratio, front.stiffness] = SPRINGS.fast;
        [back.ratio, back.stiffness] = SPRINGS.spatial
        if (turned) node.style.cssText = ''
        if (!was || turned || reduced()) jump(); else stop ??= frames(step)
      }
      was = el
    })
    // When its row moves or changes size it stays on it, with whatever way it still has to go.
    const ro = new ResizeObserver(() => {
      if (!was?.isConnected) return
      const x = a.goal, y = b.goal
      measure(was)
      a.value += a.goal - x; b.value += b.goal - y
      paint()
    })
    ro.observe(track)
    return () => { ro.disconnect(); stop?.() }
  }
}
