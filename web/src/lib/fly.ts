import { reduced, timing } from './motion'

/** Where [el] rests on the page, whatever transform it is in the middle of. */
function restingRect(el: HTMLElement): DOMRect {
  let x = 0, y = 0
  for (let n: HTMLElement | null = el; n; n = n.offsetParent as HTMLElement | null) { x += n.offsetLeft - (n === el ? 0 : n.scrollLeft); y += n.offsetTop - (n === el ? 0 : n.scrollTop) }
  return new DOMRect(x, y, el.offsetWidth, el.offsetHeight)
}

/** [el] arrives from [from]: a copy travels above everything, then the real one takes its place. */
export function fly(el: HTMLElement, from: DOMRect | undefined) {
  if (!from || reduced() || !from.width) return
  const to = restingRect(el)
  const copy = el.cloneNode(true) as HTMLElement
  // Scoped styles come with the classes; colours may be set by a parent, so take them along.
  const s = getComputedStyle(el)
  for (const v of ['--c', '--c-on', '--c-box', '--c-onbox']) copy.style.setProperty(v, s.getPropertyValue(v))
  Object.assign(copy.style, { position: 'fixed', left: `${to.left}px`, top: `${to.top}px`, width: `${to.width}px`, height: `${to.height}px`, margin: '0', pointerEvents: 'none', transformOrigin: '0 0', animation: 'none' })
  copy.popover = 'manual'
  document.body.append(copy)
  copy.showPopover()
  el.style.opacity = '0'
  // Out of a wide row it leaves from the start of that row, in its own proportions.
  const side = Math.min(from.width, from.height), k = Math.min(1, side / to.height)
  const x = from.left + side / 2 - (to.width * k) / 2, y = from.top + from.height / 2 - (to.height * k) / 2
  const a = copy.animate([{ transform: `translate(${x - to.left}px, ${y - to.top}px) scale(${k})` }, { transform: 'none' }], timing('spatial'))
  a.finished.catch(() => {}).then(() => { copy.remove(); el.style.opacity = '' })
}

/** A small pill with a new task's name travels from [from] to [to] and is gone there. */
export function send(text: string, colours: string, from: DOMRect, to: DOMRect) {
  if (reduced()) return
  const pill = document.createElement('div')
  pill.className = 'sent t-row cut'
  pill.textContent = text
  pill.style.cssText = `${colours};left:${from.left}px;top:${from.top}px;max-width:${Math.min(320, from.width)}px`
  pill.popover = 'manual'
  document.body.append(pill)
  pill.showPopover()
  const w = pill.offsetWidth, dx = to.left + Math.min(to.width, 240) / 2 - from.left - w / 2, dy = to.top + to.height / 2 - from.top - 20
  // Sideways on one spring and down on another makes an arc.
  const a = pill.animate([{ translate: '0 0', scale: 1 }, { translate: `${dx}px 0`, scale: 0.55 }], timing('spatial'))
  pill.animate([{ transform: 'none' }, { transform: `translateY(${dy}px)` }], { ...timing('slow'), duration: a.effect!.getTiming().duration })
  pill.animate([{ opacity: 0 }, { opacity: 1, offset: 0.12 }, { opacity: 1, offset: 0.62 }, { opacity: 0 }], { duration: a.effect!.getTiming().duration })
  a.finished.catch(() => {}).then(() => pill.remove())
}

/** The task's place on screen. */
export const landed = (id: string) => [...document.querySelectorAll<HTMLElement>(`[data-land="${CSS.escape(id)}"]`)].find((n) => n.offsetParent)
export const landing = (id: string) => landed(id)?.getBoundingClientRect()
