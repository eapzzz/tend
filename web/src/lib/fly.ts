import { reduced, timing } from './motion'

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
