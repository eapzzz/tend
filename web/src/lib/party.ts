import { reduced } from './motion'
import { hues } from './theme'
import { ui } from './ui.svelte'

/** A handful of shapes in every colour of the palette, thrown up from [from] and pulled down again. */
export function party(from?: DOMRect, n = 30) {
  if (reduced() || !ui.local.celebrate) return
  const box = document.createElement('div')
  box.className = 'party'
  // The top layer, so it also flies over an open dialog.
  box.popover = 'manual'
  document.body.append(box)
  box.showPopover()
  const x0 = from ? from.left + from.width / 2 : innerWidth / 2, y0 = from ? from.top + from.height / 2 : innerHeight * 0.4
  const kinds = ['cookie9', 'clover', 'flower', 'sunny', 'gem', 'cookie4', 'circle', 'triangle']
  let last = 0
  for (let i = 0; i < n; i++) {
    const p = document.createElement('i'), size = 10 + Math.random() * 18
    p.style.cssText = `left:${x0 - size / 2}px;top:${y0 - size / 2}px;width:${size}px;height:${size}px;background:var(--h-${hues[i % hues.length].key});clip-path:var(--s-${kinds[i % kinds.length]})`
    box.append(p)
    const a = -Math.PI / 2 + (Math.random() - 0.5) * 2.5, v = 480 + Math.random() * 620, spin = (Math.random() - 0.5) * 900, time = 1.3 + Math.random() * 0.7
    const steps = Array.from({ length: 16 }, (_, k) => {
      const t = (k / 15) * time, slow = (1 - Math.exp(-1.6 * t)) / 1.6
      return { transform: `translate(${Math.cos(a) * v * slow}px, ${Math.sin(a) * v * slow + 620 * t * t}px) rotate(${spin * t}deg) scale(${k === 0 ? 0.2 : k > 12 ? (15 - k) / 3 : 1})` }
    })
    p.animate(steps, { duration: time * 1000, fill: 'both' })
    last = Math.max(last, time)
  }
  setTimeout(() => box.remove(), last * 1000 + 50)
}
