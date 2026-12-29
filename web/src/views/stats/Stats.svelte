<script lang="ts">
  import { clock } from '../../lib/clock.svelte'
  import { addDays, dayMonth, dayOfMs, daysTwo, msOfDay, weekdayOf, weekStart } from '../../lib/dates'
  import { byDays, rhythmHue, statusOf, usable, verdict } from '../../lib/life'
  import { look, plural, projectHue } from '../../lib/look.svelte'
  import { shapeOf } from '../../lib/shapes'
  import { store } from '../../lib/store.svelte'
  import { hue } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Bars from '../../ui/Bars.svelte'
  import Heat from '../../ui/Heat.svelte'
  import Icon from '../../ui/Icon.svelte'
  import Rolling from '../../ui/Rolling.svelte'
  import WavyLine from '../../ui/WavyLine.svelte'
  import Head from '../Head.svelte'
  import DayClock from './DayClock.svelte'

  const things = (n: number) => `${n} ${plural(n, 'rzecz', 'rzeczy', 'rzeczy')}`
  const days = $derived(byDays(store.done.map((e) => e.value.completedAt!)))
  const week = $derived(weekStart(clock.today))
  const weeks = $derived(Array.from({ length: 8 }, (_, i) => { const from = addDays(week, (i - 7) * 7); return { from, n: Array.from({ length: 7 }, (_, d) => days.get(addDays(from, d)) ?? 0).reduce((a, b) => a + b, 0) } }))
  const now = $derived(weeks[7].n)
  /** The last eight weeks, not the whole past: habits change. */
  const since = $derived(msOfDay(addDays(week, -49)))
  const recent = $derived(store.done.filter((e) => e.value.completedAt! >= since))
  const byWeekday = $derived.by(() => { const n = Array(7).fill(0); for (const e of recent) n[weekdayOf(dayOfMs(e.value.completedAt!)) - 1]++; return n as number[] })
  const best = $derived(byWeekday.indexOf(Math.max(...byWeekday)))
  const often = ['w poniedziałki', 'we wtorki', 'w środy', 'w czwartki', 'w piątki', 'w soboty', 'w niedziele']
  const hours = $derived.by(() => { const n = Array(24).fill(0); for (const e of recent) n[new Date(e.value.completedAt!).getHours()]++; return n as number[] })
  const month = $derived(msOfDay(addDays(clock.today, -30)))
  const projects = $derived(look.activeProjects.map((p) => ({ p, open: look.countOf(`p:${p.id}`) ?? 0, done: store.done.filter((e) => e.value.projectId === p.id && e.value.completedAt! >= month).length })).filter((x) => x.open + x.done).sort((a, b) => b.done - a.done))
  const rhythms = $derived(look.rhythms.filter((r) => !r.entry.value.archived).map((r) => ({ r, n: r.times.filter((t) => t >= month).length })).filter((x) => x.n).sort((a, b) => b.n - a.n))
  const thisWeekRhythms = $derived(store.events.filter((e) => e.value.at >= msOfDay(week)).length)
  const wishes = $derived(store.wishes.filter((w) => !w.value.purchasedAt))
  const near = $derived(usable() ? wishes.filter((w) => verdict(w.value).ok).length : null)
  const playing = $derived(store.games.filter((g) => statusOf(g.value) === 'PLAYING').length)
  const finished = $derived(store.games.filter((g) => statusOf(g.value) === 'COMPLETED').length)
  let width = $state(1200)
  // A year needs room; on a narrow window half of it stays readable.
  const span = $derived(width > 1000 ? 53 : width > 620 ? 34 : 18)
</script>

<div class="stats">
  <Head over="Ostatnie tygodnie w liczbach. Bez celów i ocen." title="Wgląd" dir={ui.dir} />
  <div class="sheet scroll" bind:clientWidth={width}>
    <div class="bento">
      <section class="week box" style="--i:0">
        <div>
          <p class="t-section">W tym tygodniu</p>
          <p class="t-date num big"><Rolling n={now} /></p>
          <p class="t-meta">{plural(now, 'zrobiona rzecz', 'zrobione rzeczy', 'zrobionych rzeczy')}{thisWeekRhythms ? ` i ${thisWeekRhythms} ${plural(thisWeekRhythms, 'wpis', 'wpisy', 'wpisów')} w rytmach` : ''}</p>
        </div>
        <Bars values={weeks.map((w) => w.n)} labels={weeks.map((w, i) => (i === 7 ? 'teraz\n ' : dayMonth(w.from).split(' ').map((x, j) => (j ? x.slice(0, 3) : x)).join('\n')))} highlight={7} height={270} tip={(i) => `Tydzień od ${dayMonth(weeks[i].from)}: ${things(weeks[i].n)}`} />
      </section>
      <section class="day" style="{hue('orange')};--i:1"><h2 class="t-section">O tej porze kończysz</h2><DayClock {hours} /></section>
      <section class="wd" style="{hue('leaf')};--i:2">
        <h2 class="t-section">{recent.length ? `Najczęściej ${often[best]}` : 'Dni tygodnia'}</h2>
        <Bars values={byWeekday} labels={daysTwo} highlight={best} height={270} tip={(i) => things(byWeekday[i])} />
      </section>
      <section class="year" style="--i:3">
        <h2 class="t-section">Dzień po dniu<span class="t-small">Kliknij dzień, żeby go otworzyć</span></h2>
        <Heat counts={days} weeks={span} word={things} onday={(d) => ui.goDay(d, 'day')} shape="cookie9" />
      </section>
      <section class="pro" style="--i:4">
        <h2 class="t-section">Projekty, ostatnie 30 dni</h2>
        {#each projects as x (x.p.id)}
          <button class="tap line" style={hue(projectHue(x.p))} onclick={() => ui.go('tasks', `p:${x.p.id}`)}>
            <span class="t-row cut">{x.p.value.name}</span><span class="t-small num">{x.done} z {x.done + x.open}</span>
            <span class="w"><WavyLine part={x.done / (x.done + x.open)} stroke={6} amp={3} length={30} live={false} /></span>
          </button>
        {:else}<p class="t-meta">Tu pojawią się projekty, w których coś się dzieje.</p>{/each}
      </section>
      <section class="rhy" style="--i:5">
        <h2 class="t-section">Rytmy, ostatnie 30 dni</h2>
        <div class="dots">
          {#each rhythms as { r, n } (r.entry.id)}
            <button style={hue(rhythmHue(r.entry))} data-tip="{r.entry.value.name}, {n} {plural(n, 'raz', 'razy', 'razy')}" aria-label="{r.entry.value.name}, {n} {plural(n, 'raz', 'razy', 'razy')}" onclick={() => { ui.sel = r.entry.id; ui.go('rhythms') }}><i style="clip-path:var(--s-{shapeOf(r.entry.id)})"></i>{#if r.entry.value.emoji}<b>{r.entry.value.emoji}</b>{:else}<Icon name="autorenew" size={26} />{/if}<em class="t-hour num">{n}</em></button>
          {:else}<p class="t-meta">Tu pojawią się rytmy, które zapisujesz.</p>{/each}
        </div>
      </section>
      <button class="tap tile" style="{hue('yellow')};--i:6" onclick={() => ui.go('shop')}><Icon name="shopping_bag" size={30} fill /><span class="t-large num">{near ?? wishes.length}</span><span class="t-meta">{near === null ? plural(wishes.length, 'życzenie na liście', 'życzenia na liście', 'życzeń na liście') : `${near === 1 ? 'rzecz' : 'rzeczy'} w zasięgu z ${wishes.length}`}</span></button>
      <button class="tap tile" style="{hue('coral')};--i:7" onclick={() => ui.go('games')}><Icon name="sports_esports" size={30} fill /><span class="t-large num">{playing}</span><span class="t-meta">{plural(playing, 'gra', 'gry', 'gier')} w toku, {finished} {plural(finished, 'ukończona', 'ukończone', 'ukończonych')}</span></button>
    </div>
  </div>
</div>

<style>
  .stats { height: 100%; display: flex; flex-direction: column; }
  .sheet { flex: 1; min-height: 0; padding: 16px 16px 30px; background: var(--pane); border-radius: var(--r-xl); container-type: inline-size; }
  .bento { display: grid; grid-template-columns: repeat(12, minmax(0, 1fr)); gap: 12px; }
  .bento > * { border-radius: 30px; background: var(--card); padding: 20px 22px 22px; animation: rise var(--spatial) calc(var(--i) * 45ms) backwards; }
  @keyframes rise { from { transform: translateY(34px) scale(0.95); opacity: 0; } }
  h2 { padding-bottom: 14px; color: var(--c); display: flex; justify-content: space-between; align-items: baseline; }
  .week { grid-column: span 5; display: grid; grid-template-columns: auto minmax(0, 1fr); gap: 28px; align-items: end; background: var(--primary-container) !important; color: var(--on-primary-container); }
  .week > div:first-child { align-self: stretch; display: flex; flex-direction: column; max-width: 150px; }
  .week .t-meta, .week :global(.t-small) { color: inherit; }
  .big { font-size: 92px; line-height: 1; margin-top: auto; }
  .day { grid-column: span 4; }
  .wd { grid-column: span 3; display: flex; flex-direction: column; justify-content: space-between; }
  .year { grid-column: span 12; }
  .pro { grid-column: span 5; display: flex; flex-direction: column; }
  .line { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 2px 12px; padding: 8px 12px 10px; margin: 0 -12px; border-radius: 18px; }
  .w { grid-column: 1 / 3; }
  .rhy { grid-column: span 3; }
  .dots { display: flex; flex-wrap: wrap; gap: 10px; }
  .dots button { position: relative; width: 68px; height: 68px; display: grid; place-items: center; color: var(--c-onbox); transition: transform var(--fast); }
  .dots button > :global(*) { grid-area: 1 / 1; position: relative; }
  .dots i { width: 68px; height: 68px; background: var(--c-box); transition: transform var(--slow); }
  .dots button:hover i { transform: rotate(60deg) scale(1.08); }
  .dots button:active { transform: scale(0.92); }
  .dots b { font-size: 28px; font-weight: 400; line-height: 1; }
  .dots em { position: absolute !important; right: -3px; bottom: -3px; min-width: 24px; height: 24px; padding: 0 6px; display: grid; place-items: center; border-radius: 12px; background: var(--c); color: var(--c-on); font-style: normal; }
  .tile { grid-column: span 2; display: flex; flex-direction: column; align-items: flex-start; background: var(--c-box) !important; color: var(--c-onbox); transition: border-radius var(--fast); }
  .tile:hover { border-radius: 22px !important; }
  .tile .t-large { font-size: 56px; line-height: 1.05; margin-top: auto; padding-top: 24px; }
  .tile .t-meta { color: inherit; opacity: 0.85; }
  .tile :global(.icon) { transition: transform var(--fast), font-variation-settings var(--fx); }
  .tile:hover :global(.icon) { transform: scale(1.2) rotate(-8deg); }
  @container (max-width: 1100px) { .week, .pro { grid-column: span 12; } .day, .wd { grid-column: span 6; } .rhy { grid-column: span 6; } .tile { grid-column: span 3; } }
  @container (max-width: 640px) { .day, .wd, .rhy { grid-column: span 12; } .tile { grid-column: span 6; } .week { grid-template-columns: 1fr; } .week > div:first-child { max-width: none; } .big { font-size: 72px; } }
  @media (max-width: 899px) { .sheet { padding: 14px 14px 120px; border-radius: var(--r-xl) var(--r-xl) 0 0; } }
</style>
