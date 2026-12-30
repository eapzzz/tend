<script lang="ts">
  import { lessonLabel } from '@tend/core'
  import { flip } from 'svelte/animate'
  import { toggleDone } from '../lib/actions'
  import { clock } from '../lib/clock.svelte'
  import { addDays, dayMonth, hhmm, minutesOf, short, weekday, cap } from '../lib/dates'
  import { durationLabel, isSchool, look, plural } from '../lib/look.svelte'
  import { flipOpts, fold, glide, pop } from '../lib/motion'
  import { shapeOf } from '../lib/shapes'
  import { hue } from '../lib/theme'
  import { ui } from '../lib/ui.svelte'
  import Button from '../ui/Button.svelte'
  import Icon from '../ui/Icon.svelte'
  import Rolling from '../ui/Rolling.svelte'
  import WavyRing from '../ui/WavyRing.svelte'

  const now = $derived(clock.minute)
  const current = $derived(look.current)
  const next = $derived(look.next)
  const start = $derived(current ? minutesOf(current.value.plannedTime!) : 0)
  const left = $derived(current ? start + current.value.durationMin! - now : 0)
  const until = $derived(next ? minutesOf(next.value.plannedTime!) - now : null)
  const loose = $derived(look.open.some((e) => !e.value.plannedTime && !e.value.seriesId))
  /** Tomorrow's school once today's is over. */
  const school = $derived.by(() => {
    for (const d of [clock.today, addDays(clock.today, 1)]) {
      const l = look.lessons(d)?.lessons.filter((x) => x.change !== 'CANCELLED').toSorted((a, b) => a.start.localeCompare(b.start))
      if (l?.length && (d !== clock.today || minutesOf(l.at(-1)!.end) > now)) return { d, l }
    }
  })
  const exams = $derived([0, 1, 2, 3, 4, 5, 6, 7].flatMap((n) => look.exams(addDays(clock.today, n))).slice(0, 4))
  const done = $derived(look.doneToday.toReversed())
</script>

<div class="now scroll">
  {#if current}
    {const t = $derived(current.value)}
    <section class="card run" transition:fold style={hue(look.hue(t))}>
      <WavyRing size={188} stroke={9} part={(now - start) / t.durationMin!}>
        <span class="core"><i style="clip-path:var(--s-{shapeOf(current.id)})"></i><Icon name={look.icon(t) ?? 'circle'} size={46} fill /></span>
      </WavyRing>
      <p class="t-meta num">Teraz, zostało {durationLabel(left)}</p>
      <h2 class="t-nav">{t.title}</h2>
      {#if !isSchool(current.id)}
        <div class="act"><Button kind="hue" icon="adjust" onclick={() => (ui.focus = current.id)}>Fokus</Button><Button icon="check" onclick={() => toggleDone(current)}>Zrobione</Button></div>
      {/if}
    </section>
  {:else}
    <section class="card free" transition:fold>
      <span class="clock t-large num">{#each hhmm(now).split('') as c, i (i)}{#key c}<b class={{ colon: c === ':' }}>{c}</b>{/key}{/each}</span>
      <p class="t-meta">{until === null ? 'Do końca dnia nic już nie goni' : `${cap(durationLabel(until))} dla ciebie`}</p>
    </section>
  {/if}

  {#if next}
    {const n = $derived(next.value)}
    <button class="tap card nxt" transition:fold style={hue(look.hue(n))} onclick={() => { if (!isSchool(next.id)) ui.show(next.id) }}>
      <span class="ic"><Icon name={look.icon(n) ?? 'circle'} size={24} fill /></span>
      <span class="tx"><span class="t-small num">Potem, o {n.plannedTime}</span><span class="t-row cut">{n.title}</span></span>
      <span class="t-small num">za {durationLabel(until!)}</span>
    </button>
  {/if}

  {#if loose}
    <button class="tap card what" transition:fold onclick={() => (ui.whatNow = true)}>
      <span class="wand"><i></i><Icon name="wand_stars" size={26} fill /></span>
      <span class="tx"><span class="t-title">Co teraz?</span><span class="t-small">Podpowiem jedną rzecz na początek</span></span>
      <Icon name="chevron_right" size={24} />
    </button>
  {/if}

  {#if school}
    <section class="card" transition:fold>
      <h3 class="t-section">{school.d === clock.today ? 'Lekcje' : 'Jutro w szkole'}<span class="t-small num">{school.l[0].start}–{school.l.at(-1)!.end}</span></h3>
      <ul>{#each school.l as l, i (i)}<li class={{ was: school.d === clock.today && minutesOf(l.end) <= now, is: school.d === clock.today && minutesOf(l.start) <= now && minutesOf(l.end) > now }}><span class="t-small num">{l.start}</span><span class="cut">{lessonLabel(l)}</span>{#if l.test}<em>{l.test}</em>{/if}{#if l.change === 'SUBSTITUTION'}<em class="sub">zast.</em>{/if}</li>{/each}</ul>
    </section>
  {/if}
  {#if exams.length}
    <section class="card" transition:fold>
      <h3 class="t-section">Sprawdziany</h3>
      <ul>{#each exams as x, i (i)}<li><Icon name="priority_high" size={18} /><span class="cut">{x.subject}{x.topic ? `, ${x.topic}` : ''}</span><span class="t-small">{short(x.date, clock.today)}</span></li>{/each}</ul>
    </section>
  {/if}

  <section class="card garden">
    <h3 class="t-section">Zrobione dziś <span class="n"><Rolling n={done.length} /></span></h3>
    {#if done.length}
      <div class="shapes" {@attach glide}>
        {#each done as e (e.id)}
          <button aria-label={e.value.title} data-tip={e.value.title} style={hue(look.hue(e.value))} onclick={() => ui.show(e.id)} animate:flip={flipOpts()} transition:pop={{ from: 0, delay: 260 }}><i style="clip-path:var(--s-{shapeOf(e.id)})"></i><Icon name={look.icon(e.value) ?? 'check'} size={20} fill /></button>
        {/each}
      </div>
    {:else}<p class="t-small">Tu wyrośnie kształt za każdą skończoną rzecz.</p>{/if}
  </section>
  <p class="t-small foot">{cap(weekday(clock.today))}, {dayMonth(clock.today)}. {look.today.length ? `${look.today.length} ${plural(look.today.length, 'rzecz', 'rzeczy', 'rzeczy')} na dziś.` : 'Dziś nic nie czeka.'}</p>
</div>

<style>
  .now { height: 100%; padding: 14px; display: flex; flex-direction: column; gap: 10px; }
  .card { flex: none; border-radius: 26px; background: var(--card); padding: 16px 18px; }
  .run { background: var(--c-box); color: var(--c-onbox); display: flex; flex-direction: column; align-items: center; text-align: center; gap: 3px; padding: 22px 18px 20px; transition: background-color var(--fxslow); }
  .run .t-meta { color: inherit; opacity: 0.85; padding-top: 12px; }
  .core { display: grid; place-items: center; color: var(--c-on); }
  .core > :global(*) { grid-area: 1 / 1; }
  .core :global(.icon), .wand :global(.icon), .shapes :global(.icon) { position: relative; }
  .core i { width: 112px; height: 112px; background: var(--c); animation: turn 30s linear infinite reverse; }
  @keyframes turn { to { transform: rotate(1turn); } }
  .act { display: flex; gap: 8px; padding-top: 14px; --control: color-mix(in srgb, var(--c) 24%, transparent); --text: var(--c-onbox); }
  .free { text-align: center; padding: 24px 18px 22px; background: var(--primary-container); color: var(--on-primary-container); }
  .free .t-meta { color: inherit; opacity: 0.85; }
  .clock { font-size: 62px; line-height: 1; display: inline-flex; overflow: hidden; padding: 2px 0 6px; }
  .clock b { font-weight: inherit; animation: tick var(--spatial); }
  .clock .colon { animation: blink 2s steps(1) infinite; padding: 0 1px; }
  @keyframes tick { from { transform: translateY(80%); opacity: 0; } }
  @keyframes blink { 50% { opacity: 0.35; } }
  .nxt { display: flex; align-items: center; gap: 13px; padding: 10px 18px 10px 11px; transition: border-radius var(--fast); }
  .nxt:hover, .what:hover { border-radius: 18px; }
  .ic { width: 46px; height: 46px; display: grid; place-items: center; border-radius: 50%; background: var(--c-box); color: var(--c-onbox); flex: none; }
  .tx { flex: 1; min-width: 0; display: flex; flex-direction: column; }
  .what { display: flex; align-items: center; gap: 13px; padding: 11px; background: var(--tertiary-container); color: var(--on-tertiary-container); transition: border-radius var(--fast); }
  .what .t-small { color: inherit; opacity: 0.8; }
  .wand { width: 48px; height: 48px; display: grid; place-items: center; color: var(--on-tertiary); flex: none; }
  .wand > :global(*) { grid-area: 1 / 1; }
  .wand i { width: 48px; height: 48px; background: var(--tertiary); clip-path: var(--s-cookie9); animation: turn 24s linear infinite; transition: clip-path var(--spatial); }
  .what:hover .wand i { clip-path: var(--s-burst); }
  .wand :global(.icon) { transition: transform var(--glide); }
  .what:hover .wand :global(.icon) { transform: rotate(-18deg) scale(1.15); }
  h3 { display: flex; align-items: baseline; justify-content: space-between; color: var(--primary); padding-bottom: 8px; }
  .garden h3 { justify-content: flex-start; gap: 7px; }
  .n { color: var(--text3); }
  li { display: flex; align-items: center; gap: 10px; min-height: 30px; font-weight: 600; font-size: 14px; transition: opacity var(--fx); }
  li .cut { flex: 1; }
  li.was { opacity: 0.45; }
  li.is { color: var(--primary); }
  li :global(.icon) { color: var(--error); }
  em { font-style: normal; font-size: 11.5px; font-weight: 750; padding: 2px 8px; border-radius: 8px; background: var(--error-container); color: var(--on-error-container); }
  .sub { background: var(--secondary-container); color: var(--on-secondary-container); }
  .shapes { display: flex; flex-wrap: wrap; gap: 6px; }
  .shapes button { width: 44px; height: 44px; display: grid; place-items: center; color: var(--c-onbox); transition: transform var(--fast); }
  .shapes button > :global(*) { grid-area: 1 / 1; }
  .shapes button:hover { transform: scale(1.18) rotate(12deg); }
  .shapes i { width: 44px; height: 44px; background: var(--c-box); }
  .foot { padding: 2px 8px 6px; color: var(--text3); }
</style>
