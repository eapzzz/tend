<script lang="ts">
  import { hhmm } from '../lib/dates'
  import { Follow, frames, reduced } from '../lib/motion'

  /** A 5-minute drum: scroll, drag, throw, arrow keys or typed digits. */
  let { value, len = 0, onchange, rows = 5 }: { value: number; len?: number; onchange: (min: number) => void; rows?: number } = $props()
  const H = 38, N = 288
  // svelte-ignore state_referenced_locally
  let pos = $state(value / 5)
  // svelte-ignore state_referenced_locally
  const spring = new Follow(value / 5, 0.85, 260)
  let stop: (() => void) | undefined
  let sent = $derived(value)
  const wrap = (n: number) => ((n % N) + N) % N
  const centre = $derived(Math.round(pos))

  function run() {
    stop?.()
    stop = frames((dt) => {
      if (reduced()) spring.value = spring.goal; else spring.step(dt)
      pos = spring.value
      const m = wrap(Math.round(pos)) * 5
      if (m !== sent) { sent = m; onchange(m) }
      if (Math.abs(spring.value - spring.goal) < 0.004 && Math.abs(spring.velocity) < 0.05) { pos = spring.value = spring.goal; stop = undefined; return false }
    })
  }
  const to = (n: number) => { spring.goal = n; run() }
  // A value set from outside turns the drum the short way round.
  $effect(() => { const v = value; if (v !== sent) { const d = wrap(v / 5 - spring.goal + N / 2) - N / 2; sent = v; to(Math.round(spring.goal) + d) } })
  $effect(() => () => stop?.())

  let held = 0
  function wheel(e: WheelEvent) { e.preventDefault(); held += e.deltaY / (e.deltaMode ? 1 : 40); const n = Math.trunc(held); if (n) { held -= n; to(Math.round(spring.goal) + n) } }
  function grab(e: PointerEvent) {
    const el = e.currentTarget as HTMLElement
    el.setPointerCapture(e.pointerId)
    let y = e.clientY, t = performance.now(), v = 0, moved = 0
    const from = pos
    const move = (m: PointerEvent) => {
      const now = performance.now(), dy = m.clientY - y
      moved += Math.abs(dy)
      v = v * 0.6 + (-dy / H / Math.max(1, now - t)) * 400
      spring.value -= dy / H; spring.goal = spring.value; pos = spring.value; y = m.clientY; t = now
      const s = wrap(Math.round(pos)) * 5
      if (s !== sent) { sent = s; onchange(s) }
    }
    const up = (u: PointerEvent) => {
      el.removeEventListener('pointermove', move)
      el.removeEventListener('pointerup', up)
      el.removeEventListener('pointercancel', up)
      if (u.type === 'pointercancel') to(Math.round(spring.value))
      else if (moved < 5) { const r = el.getBoundingClientRect(); to(Math.round(from) + Math.round((u.clientY - r.top - r.height / 2) / H)) }
      else { spring.velocity = v * 2; to(Math.round(spring.value + (performance.now() - t < 80 ? v * 0.5 : 0))) }
    }
    el.addEventListener('pointermove', move)
    el.addEventListener('pointerup', up)
    el.addEventListener('pointercancel', up)
  }
  let typed = '', typedAt = 0
  function key(e: KeyboardEvent) {
    const by = { ArrowDown: 1, ArrowUp: -1, PageDown: 12, PageUp: -12 }[e.key]
    if (by) { e.preventDefault(); to(Math.round(spring.goal) + by) }
    if (/^\d$/.test(e.key)) {
      if (Date.now() - typedAt > 1500 || typed.length >= 4) typed = ''
      typed += e.key; typedAt = Date.now()
      const h = +typed.slice(0, 2), m = +typed.slice(2).padEnd(2, '0')
      if (h < 24 && m < 60) { const d = wrap((h * 60 + m) / 5 - spring.goal + N / 2) - N / 2; to(Math.round(spring.goal + d)) }
    }
  }
</script>

<div class="wheel num" style="height:{H * rows}px" role="slider" tabindex="0" aria-label="Godzina" aria-valuenow={value} aria-valuemin="0" aria-valuemax="1435" aria-valuetext={hhmm(value)} onwheel={wheel} onpointerdown={grab} onkeydown={key}>
  <span class="cap"></span>
  {#each { length: rows + 2 } as _, i}
    {const n = $derived(centre + i - Math.floor((rows + 2) / 2))}
    {const off = $derived(n - pos)}
    {const near = $derived(Math.max(0, 1 - Math.abs(off)))}
    <span class="t" style="transform:translateY({off * H}px) scale({0.86 + near * 0.3});opacity:{Math.max(0.1, 1 - Math.abs(off) * 0.33)};font-weight:{Math.round(550 + near * 300)};color:{near > 0.5 ? 'var(--on-primary-container)' : 'var(--text)'}">
      {hhmm(wrap(n) * 5)}{#if len && near > 0.5}–{hhmm(wrap(n) * 5 + len)}{/if}
    </span>
  {/each}
</div>

<style>
  .wheel { position: relative; overflow: hidden; cursor: ns-resize; touch-action: none; user-select: none; border-radius: 20px; }
  .cap { position: absolute; left: 50%; top: 50%; width: 200px; height: 46px; margin: -23px 0 0 -100px; border-radius: 23px; background: var(--primary-container); }
  .t { position: absolute; left: 0; right: 0; top: calc(50% - 19px); height: 38px; display: grid; place-items: center; font-size: 17px; --opsz: 32; --rond: 100; }
</style>
