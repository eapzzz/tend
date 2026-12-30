<script lang="ts">
  import { untrack } from 'svelte'
  import { fade } from 'svelte/transition'
  import { clock } from '../lib/clock.svelte'
  import { addDays, addMonths, cap, dayNumber, daysTwo, long, monthName, monthStart, weekStart, yearOf } from '../lib/dates'
  import type { Day } from '../lib/model'
  import { look } from '../lib/look.svelte'
  import { hue } from '../lib/theme'
  import IconButton from './IconButton.svelte'

  let { value, onpick, busy = false }: { value: Day | undefined; onpick: (d: Day) => void; busy?: boolean } = $props()
  // svelte-ignore state_referenced_locally
  let month = $state(monthStart(value ?? clock.today))
  let dir = $state(1)
  const from = $derived(weekStart(month))
  /** As many as the longest month needs: the arrows must not run away from the cursor between months. */
  const weeks = 6
  const turn = (n: number) => { dir = n; month = addMonths(month, n) }
  // A touchpad sends dozens of events for one push; that is still one month.
  let turned = 0
  function wheel(e: WheelEvent) {
    if (Math.abs(e.deltaY) < 4) return
    e.preventDefault()
    if (e.timeStamp - turned > 260) { turned = e.timeStamp; turn(Math.sign(e.deltaY)) }
  }

  function key(e: KeyboardEvent) {
    const by = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 }[e.key]
    const d = (e.target as HTMLElement).dataset.day
    if (!by || !d) return
    e.preventDefault()
    const next = addDays(d, by)
    if (monthStart(next) !== month) turn(by > 0 ? 1 : -1)
    const box = e.currentTarget as HTMLElement
    requestAnimationFrame(() => box.querySelector<HTMLElement>(`[data-day="${next}"]`)?.focus())
  }
</script>

<div class="cal" role="grid" tabindex="-1" onkeydown={key} onwheel={wheel}>
  <header>
    <span class="over">{#key month}<span class="t-title" style:--dir={untrack(() => dir)} out:fade={{ duration: 80 }}>{cap(monthName(month))} {yearOf(month)}</span>{/key}</span>
    <IconButton icon="chevron_left" label="Poprzedni miesiąc" size={36} onclick={() => turn(-1)} />
    <IconButton icon="chevron_right" label="Następny miesiąc" size={36} onclick={() => turn(1)} />
  </header>
  <div class="grid names t-small">{#each daysTwo as d (d)}<span>{d}</span>{/each}</div>
  <div class="over">{#key month}
    <div class="grid days num" style:--dir={untrack(() => dir)} out:fade={{ duration: 80 }}>
      {#each { length: weeks * 7 } as _, i (i)}
        {const d = $derived(addDays(from, i))}
        <button type="button" data-day={d} class={['tap', { on: d === value, today: d === clock.today, past: d < clock.today, other: d.slice(0, 7) !== month.slice(0, 7) }]} aria-label={long(d)} aria-pressed={d === value} onclick={() => onpick(d)}>
          <span class="bg"></span><span>{dayNumber(d)}</span>
          {#if busy}<span class="dots">{#each look.on(d).slice(0, 3) as e (e.id)}<i style={hue(look.hue(e.value))}></i>{/each}</span>{/if}
        </button>
      {/each}
    </div>
  {/key}</div>
</div>

<style>
  .cal { width: 308px; }
  header { display: flex; align-items: center; padding: 2px 0 6px 10px; overflow: hidden; }
  header .over { flex: 1; }
  .t-title { animation: x var(--spatial); }
  .over { display: grid; }
  .over > :global(*) { grid-area: 1 / 1; }
  .grid { display: grid; grid-template-columns: repeat(7, 44px); }
  .names { text-align: center; font-weight: 650; padding-bottom: 4px; color: var(--text3); }
  .days { animation: x var(--spatial); }
  @keyframes x { from { transform: translateX(calc(var(--dir) * 40px)); opacity: 0; } }
  button { height: 42px; display: grid; place-items: center; border-radius: 21px; font-size: 15.5px; font-weight: 700; --opsz: 32; --rond: 100; }
  button > span { grid-area: 1 / 1; position: relative; }
  .bg { width: 40px; height: 40px; background: var(--primary); clip-path: var(--s-circle); transform: scale(0); transition: transform var(--fast), clip-path var(--fast); }
  .on .bg { transform: none; clip-path: var(--s-cookie9); }
  .past { color: var(--text2); }
  .other { opacity: 0.4; }
  .today { color: var(--primary); box-shadow: inset 0 0 0 2px var(--primary); }
  .on { color: var(--on-primary); box-shadow: none; }
  .dots { align-self: end; margin-bottom: 4px; display: flex; gap: 2px; }
  .dots i { width: 4px; height: 4px; border-radius: 50%; background: var(--c); }
</style>
