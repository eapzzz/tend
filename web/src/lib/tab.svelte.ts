import { paletteKey } from '@tend/core'
import { clock } from './clock.svelte'
import { durationLabel, look, minutesLeft } from './look.svelte'
import { ui } from './ui.svelte'

/** The browser's tab as a small clock: how long is left, and the same as a ring in the icon. */
export function watchTab() {
  const link = document.querySelector<HTMLLinkElement>('#favicon')!
  const plain = link.href
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = 64
  const g = canvas.getContext('2d')
  $effect(() => {
    const e = look.current
    if (!ui.focus) document.title = e ? `${durationLabel(minutesLeft(e.value, clock.minute))}: ${e.value.title}` : 'Tend'
    if (!e || !g) { link.href = plain; return }
    const css = getComputedStyle(document.documentElement), key = paletteKey(look.hue(e.value))
    const color = css.getPropertyValue(key ? `--h-${key}` : '--primary')
    const part = 1 - minutesLeft(e.value, clock.minute) / e.value.durationMin!
    g.clearRect(0, 0, 64, 64)
    g.lineWidth = 12; g.lineCap = 'round'; g.strokeStyle = color
    g.globalAlpha = 0.3; g.beginPath(); g.arc(32, 32, 25, 0, Math.PI * 2); g.stroke()
    g.globalAlpha = 1; g.beginPath(); g.arc(32, 32, 25, -Math.PI / 2, -Math.PI / 2 + Math.PI * 2 * Math.max(0.02, part)); g.stroke()
    link.href = canvas.toDataURL()
  })
}
