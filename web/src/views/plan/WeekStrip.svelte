<script lang="ts">
  import { untrack } from 'svelte'
  import { fade } from 'svelte/transition'
  import { place } from '../../lib/actions'
  import { clock } from '../../lib/clock.svelte'
  import { addDays, dayNumber, daysTwo, diffDays, long, weekStart } from '../../lib/dates'
  import { spot } from '../../lib/drag.svelte'
  import { isSchool, look } from '../../lib/look.svelte'
  import { hue } from '../../lib/theme'
  import { short } from '../../lib/dates'
  import { ui } from '../../lib/ui.svelte'

  const from = $derived(weekStart(ui.day))
  const at = $derived(diffDays(from, ui.day))
  let hot = $state(-1)
  /** The mark turns as it travels, like something that rolls. */
  let turn = $state(0)
  let was = -1
  $effect.pre(() => { if (was >= 0) turn += (at - was) * 40; was = at })
</script>

<div class="strip" role="tablist" aria-label="Dni tygodnia">
  <span class="mark" style="transform:translateX({at * 100}%)"><i style="transform:rotate({turn}deg)"></i></span>
  {#key from}
    {const dir = untrack(() => ui.dir)}<!-- a new direction must not turn the days around on their way in -->
    <div class="days" style:--dir={dir} out:fade={{ duration: 80 }}>
      {#each { length: 7 } as _, i (i)}
        {const d = $derived(addDays(from, i))}
        {const list = $derived(look.on(d).filter((e) => !isSchool(e.id)))}
        <button
          class={['day', { on: i === at, today: d === clock.today, past: d < clock.today, hot: hot === i }]} role="tab" aria-selected={i === at} aria-label={long(d)}
          onclick={() => ui.goDay(d)} style="animation-delay:{(dir > 0 ? i : 6 - i) * 18}ms"
          {@attach spot({ over: () => { hot = i; return `Na ${short(d, clock.today)}` }, leave: () => (hot = -1), drop: (l) => place(l, d) })}
        >
          <span class="name t-small">{daysTwo[i]}</span>
          <span class="no num">{dayNumber(d)}</span>
          <span class="dots">{#each list.slice(0, 4) as e (e.id)}<i class={{ done: e.value.completedAt }} style={hue(look.hue(e.value))}></i>{/each}</span>
        </button>
      {/each}
    </div>
  {/key}
</div>

<style>
  .strip { position: relative; display: grid; }
  .days { grid-area: 1 / 1; display: grid; grid-template-columns: repeat(7, 1fr); }
  .day { position: relative; display: flex; flex-direction: column; align-items: center; gap: 5px; padding: 4px 0 6px; outline-offset: -4px; border-radius: 16px; animation: day var(--spatial) backwards; }
  @keyframes day { from { transform: translateX(calc(var(--dir) * 46px)); opacity: 0; } }
  .name { font-weight: 650; font-size: 12.5px; transition: color var(--fx); }
  .no { width: 46px; height: 46px; display: grid; place-items: center; font-size: 19px; font-weight: 800; --opsz: 32; --rond: 100; transition: color var(--fx), transform var(--fast), font-weight var(--fx); border-radius: 50%; }
  .day:hover:not(.on) .no { transform: scale(1.14); }
  .day:active .no { transform: scale(0.9); }
  .past .no { color: var(--text3); }
  .today .name { color: var(--primary); font-weight: 800; }
  .today .no { color: var(--primary); }
  .on .no { color: var(--on-primary); font-weight: 900; }
  .hot .no { transform: scale(1.35); background: var(--primary-container); color: var(--on-primary-container); }
  .dots { display: flex; gap: 3px; height: 5px; }
  .dots i { width: 5px; height: 5px; border-radius: 50%; background: var(--c); animation: dot var(--fast); transition: opacity var(--fx); }
  .dots .done { opacity: 0.35; }
  @keyframes dot { from { transform: scale(0); } }
  .mark { position: absolute; left: 0; top: 26px; width: calc(100% / 7); height: 46px; display: grid; place-items: center; transition: transform var(--glide); }
  .mark i { width: 46px; height: 46px; background: var(--primary); clip-path: var(--s-cookie9); transition: transform var(--spatial); }
</style>
