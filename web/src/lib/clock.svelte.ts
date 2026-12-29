import { dayOfMs } from './dates'

/** The current moment for everything that depends on it; ticks every 10 s and whenever the tab comes back. */
class Clock {
  ms = $state(Date.now())
  today = $derived(dayOfMs(this.ms))
  minute = $derived(new Date(this.ms).getHours() * 60 + new Date(this.ms).getMinutes())

  start() {
    const tick = () => { this.ms = Date.now() }
    setInterval(tick, 10_000)
    document.addEventListener('visibilitychange', () => { if (!document.hidden) tick() })
  }
}

export const clock = new Clock()
