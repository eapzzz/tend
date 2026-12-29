<script lang="ts">
  import { daysTwo, hhmm, minutesOf } from '../../lib/dates'

  /** The usual week: seven days from waking up to going to bed. Drag a sun to move that morning. */
  let { wake, sleep, onchange }: { wake: string[]; sleep: number; onchange: (w: string[]) => void } = $props()
  const FROM = 240, TO = 1680 // 4:00 to 4:00
  let box: HTMLElement | undefined = $state()
  let held: number | null = $state(null)
  // Follows the finger at once; saved when it is let go.
  let draft: string[] | null = $state(null)
  const shown = $derived(draft ?? wake)
  const y = (m: number) => ((m - FROM) / (TO - FROM)) * 100
  /** Bedtime comes from the next morning. */
  const bed = $derived(shown.map((_, i) => 1440 + minutesOf(shown[(i + 1) % 7]) - sleep))
  const set = (i: number, m: number) => shown.map((w, j) => (j === i ? hhmm(Math.max(FROM, Math.min(FROM + 600, Math.round(m / 15) * 15))) : w))
  function grab(e: PointerEvent, i: number) {
    e.preventDefault()
    const el = e.currentTarget as HTMLElement
    el.setPointerCapture(e.pointerId)
    el.focus()
    held = i
    const move = (m: PointerEvent) => { const r = box!.getBoundingClientRect(); draft = set(i, FROM + ((m.clientY - r.top) / r.height) * (TO - FROM)) }
    el.addEventListener('pointermove', move)
    el.addEventListener('lostpointercapture', () => { el.removeEventListener('pointermove', move); held = null; if (draft) onchange(draft); draft = null }, { once: true })
  }
  function key(e: KeyboardEvent, i: number) {
    const by = { ArrowUp: -15, ArrowDown: 15, PageUp: -60, PageDown: 60 }[e.key]
    if (by) { e.preventDefault(); onchange(set(i, minutesOf(wake[i]) + by)) }
  }
</script>

<div class="wake">
  <div class="cols" bind:this={box}>
    {#each [6, 12, 18, 24] as h (h)}<span class="rule t-hour num" style="top:{y(h * 60)}%"><b>{h === 24 ? 0 : h}</b></span>{/each}
    {#each shown as w, i (i)}
      {const m = $derived(minutesOf(w))}
      <div class={['d', { held: held === i }]}>
        <span class="bar" style="top:{y(m)}%;bottom:{100 - y(bed[i])}%">
          <button type="button" class="sun" role="slider" aria-label="Pobudka, {daysTwo[i]}" aria-valuemin={FROM} aria-valuemax={FROM + 600} aria-valuenow={m} aria-valuetext={w} onpointerdown={(e) => grab(e, i)} onkeydown={(e) => key(e, i)}><i></i></button>
          <span class="t t-hour num">{w}</span><span class="t end t-hour num">{hhmm(bed[i])}</span>
        </span>
      </div>
    {/each}
  </div>
  <div class="names">{#each daysTwo as d (d)}<span class="t-small">{d}</span>{/each}</div>
</div>

<style>
  .wake { padding: 8px 4px 4px 26px; }
  .cols { position: relative; height: 290px; display: grid; grid-template-columns: repeat(7, 1fr); }
  .rule { position: absolute; left: 0; right: 0; height: 1px; background: color-mix(in srgb, var(--line) 60%, transparent); color: var(--text3); }
  .rule b { position: absolute; right: calc(100% + 6px); top: -8px; }
  .d { position: relative; }
  .bar { position: absolute; left: 14%; right: 14%; border-radius: 22px; background: linear-gradient(180deg, color-mix(in srgb, var(--h-yellow-box) 80%, transparent), var(--primary-container) 55%, color-mix(in srgb, var(--h-night-box) 80%, transparent)); transition: top var(--fast), bottom var(--fast), border-radius var(--fast); }
  .held .bar { transition: bottom var(--fast), border-radius var(--fast); border-radius: 14px; }
  .sun { position: absolute; left: 50%; top: 4px; width: 38px; height: 38px; margin-left: -19px; display: grid; place-items: center; cursor: ns-resize; touch-action: none; transition: transform var(--fast); }
  .sun i { width: 32px; height: 32px; background: var(--h-yellow); clip-path: var(--s-sunny); transition: transform var(--slow), clip-path var(--spatial); }
  .sun:hover i { transform: rotate(45deg) scale(1.12); }
  .held .sun i { clip-path: var(--s-burst); transform: rotate(90deg) scale(1.25); }
  .t { position: absolute; left: 0; right: 0; top: 44px; text-align: center; color: var(--on-primary-container); }
  .end { top: auto; bottom: 10px; opacity: 0.8; }
  .names { display: grid; grid-template-columns: repeat(7, 1fr); text-align: center; padding-top: 8px; }
</style>
