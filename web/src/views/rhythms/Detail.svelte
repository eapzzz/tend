<script lang="ts">
  import { clock } from '../../lib/clock.svelte'
  import { addDays, cap, dayOfMs, diffDays, long, short } from '../../lib/dates'
  import { byDays, eventsOf, freshness, logRhythm, planRhythm, rhythmHue } from '../../lib/life'
  import { plural, type RhythmState } from '../../lib/look.svelte'
  import { fold, settle } from '../../lib/motion'
  import type { ShapeName } from '../../lib/shapes'
  import { store } from '../../lib/store.svelte'
  import { hue } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import Calendar from '../../ui/Calendar.svelte'
  import Heat from '../../ui/Heat.svelte'
  import Icon from '../../ui/Icon.svelte'
  import IconButton from '../../ui/IconButton.svelte'
  import MenuItem from '../../ui/MenuItem.svelte'
  import Popover from '../../ui/Popover.svelte'
  import Rolling from '../../ui/Rolling.svelte'
  import WavyRing from '../../ui/WavyRing.svelte'

  let { r, shape, onclose }: { r: RhythmState; shape: ShapeName; onclose?: () => void } = $props()
  const v = $derived(r.entry.value)
  const f = $derived(freshness(r))
  const events = $derived(eventsOf(r.entry.id))
  const counts = $derived(byDays(r.times))
  const days = $derived([...counts.keys()].sort())
  const gaps = $derived(days.slice(1).map((d, i) => diffDays(days[i], d)))
  const last = $derived(gaps.slice(-16))
  const top = $derived(Math.max(1, r.hi ?? 1, ...last))
  let menu: 'day' | 'more' | null = $state(null)
  let anchor: HTMLElement | undefined = $state()
  const open = (m: 'day' | 'more') => (e: Event) => { anchor = e.currentTarget as HTMLElement; menu = menu === m ? null : m }
  let w = $state(700)
  const weeks = $derived(w > 760 ? 52 : w > 520 ? 38 : 26)
  /** A press on a day puts an entry there, or takes it away. */
  function flick(d: string) {
    const here = events.filter((e) => dayOfMs(e.value.at) === d)
    if (here.length) store.act(`Usunięty wpis: ${short(d, clock.today)}`, () => here.forEach((e) => store.removeEvent(e)))
    else logRhythm(r.entry, d)
  }
  let all = $state(false)
  const times = (n: number) => `${n} ${plural(n, 'raz', 'razy', 'razy')}`
  const dayWord = (n: number) => `${n} ${plural(n, 'dzień', 'dni', 'dni')}`
</script>

<article style={hue(rhythmHue(r.entry))} bind:clientWidth={w}>
  <header>
    <div class="bar"><IconButton icon="edit_note" label="Edytuj" kind="hue" onclick={(e) => (ui.form = { kind: 'rhythm', id: r.entry.id, from: e.currentTarget })} /><IconButton icon="more_vert" label="Więcej" kind="hue" on={menu === 'more'} onclick={open('more')} />{#if onclose}<IconButton icon="close" label="Zamknij" kind="hue" onclick={onclose} />{/if}</div>
    <WavyRing size={156} stroke={9} waves={12} part={r.since === 0 ? 1 : Math.min(1, f ?? 0)}>
      <span class="sym"><i style="clip-path:var(--s-{shape})"></i>{#if v.emoji}<b>{v.emoji}</b>{:else}<Icon name="autorenew" size={44} />{/if}</span>
    </WavyRing>
    <div class="tx">
      <h2 class="t-nav">{v.name}</h2>
      <p class="big">{#if r.since === undefined}jeszcze nie{:else if r.since === 0}dziś{:else if r.since === 1}wczoraj{:else}<Rolling n={r.since} /> <small>{plural(r.since, 'dzień', 'dni', 'dni')} temu</small>{/if}</p>
      <div class="act">
        <Button kind="hue" icon="check" onclick={() => logRhythm(r.entry)}>Zrobione dziś</Button>
        <Button onclick={() => logRhythm(r.entry, addDays(clock.today, -1))}>Wczoraj</Button>
        <Button icon="calendar_month" onclick={open('day')}>Inny dzień</Button>
        <Button icon="event_available" onclick={() => planRhythm(r.entry)} data-tip="Doda zadanie na dziś. Odhaczenie zapisze rytm.">Zaplanuj</Button>
      </div>
    </div>
  </header>

  <div class="stats">
    <div class="card"><span class="t-small">Razem</span><b class="num"><Rolling n={r.count} /></b><span class="t-small">{plural(r.count, 'raz', 'razy', 'razy')}</span></div>
    <div class="card"><span class="t-small">Zwykle co</span><b class="num">{r.lo === undefined ? '?' : r.lo === r.hi ? r.lo : `${r.lo}–${r.hi}`}</b><span class="t-small">{r.lo === undefined ? 'za mało wpisów' : 'dni'}</span></div>
    <div class="card"><span class="t-small">Najdłuższa przerwa</span><b class="num">{gaps.length ? Math.max(...gaps) : '?'}</b><span class="t-small">dni</span></div>
  </div>

  <section class="card">
    <h3 class="t-section">{weeks === 52 ? 'Ostatni rok' : 'Ostatnie miesiące'}<span class="t-small">Kliknij dzień, by dodać albo usunąć wpis</span></h3>
    <Heat {counts} {weeks} {shape} word={(n) => (n ? times(n) : 'nic')} onday={flick} />
  </section>

  {#if last.length >= 2}
    <section class="card" transition:fold>
      <h3 class="t-section">Przerwy między razami{#if r.lo !== undefined}<span class="t-small"><i class="band"></i>zwykły odstęp</span>{/if}</h3>
      <div class="gaps">
        {#if r.lo !== undefined}<span class="usual" style="bottom:{(100 * r.lo) / top}%;height:{Math.max(2, (100 * (r.hi! - r.lo)) / top)}%"></span>{/if}
        {#each last as g, i (i)}<span class="gap" data-tip={dayWord(g)} style="--v:{g / top};--i:{i}"><i class={{ now: i === last.length - 1 }}></i><span class="t-small num">{g}</span></span>{/each}
      </div>
    </section>
  {/if}

  <section class="card">
    <h3 class="t-section">Historia</h3>
    {#if !events.length}<p class="t-meta">Zapisz pierwszy raz, a tu pojawi się historia.</p>{/if}
    <ul>{#each all ? events : events.slice(0, 6) as e (e.id)}
      {const d = $derived(dayOfMs(e.value.at))}
      <li class="folds" animate:settle transition:fold><i></i><span class="t-row">{cap(long(d))}</span><span class="t-small">{e.value.sourceTaskId ? 'z zadania' : short(d, clock.today)}</span><IconButton icon="close" label="Usuń wpis" size={34} onclick={() => store.act('Usunięty wpis', () => store.removeEvent(e))} /></li>
    {/each}</ul>
    {#if events.length > 6}<div transition:fold><Button kind="plain" size="s" onclick={() => (all = !all)}>{all ? 'Zwiń' : `Wszystkie ${events.length}`}</Button></div>{/if}
  </section>
</article>

{#if menu === 'day'}<Popover {anchor} onclose={() => (menu = null)}><Calendar value={undefined} onpick={(d) => { menu = null; if (d <= clock.today) logRhythm(r.entry, d); else ui.say('To jeszcze przed nami') }} /></Popover>{/if}
{#if menu === 'more'}
  <Popover {anchor} onclose={() => (menu = null)} align="end">
    <MenuItem icon={v.archived ? 'unarchive' : 'archive'} label={v.archived ? 'Przywróć' : 'Archiwizuj'} onclick={() => { menu = null; store.act(v.archived ? `Przywrócone: ${v.name}` : `W archiwum: ${v.name}`, () => store.saveRhythm(r.entry.id, { ...v, archived: !v.archived || undefined })) }} />
    <MenuItem icon="delete" label="Usuń" danger onclick={() => { menu = null; ui.sel = null; store.act(`Usunięte: ${v.name}`, () => store.put('rhythm', r.entry.id, v, true)) }} />
  </Popover>
{/if}

<style>
  article { display: flex; flex-direction: column; gap: 10px; }
  header { position: relative; display: flex; align-items: center; gap: 24px; flex-wrap: wrap; padding: 22px 24px; border-radius: 32px; background: var(--c-box); color: var(--c-onbox); transition: background-color var(--fxslow); }
  .bar { position: absolute; right: 12px; top: 12px; display: flex; }
  .sym { display: grid; place-items: center; color: var(--c-on); }
  .sym > :global(*) { grid-area: 1 / 1; position: relative; }
  .sym i { width: 96px; height: 96px; background: var(--c); animation: turn 34s linear infinite; }
  @keyframes turn { to { transform: rotate(1turn); } }
  .sym b { font-size: 42px; font-weight: 400; line-height: 1; }
  .tx { flex: 1; min-width: 250px; }
  .tx h2 { padding-right: 76px; }
  .big { font-size: 46px; font-weight: 900; line-height: 1.12; --opsz: 32; --rond: 100; letter-spacing: -0.015em; color: var(--c); }
  .big small { font-size: 19px; letter-spacing: 0; color: var(--c-onbox); }
  .act { display: flex; flex-wrap: wrap; gap: 6px; padding-top: 14px; --control: color-mix(in srgb, var(--c) 22%, transparent); --text: var(--c-onbox); }
  .stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; }
  .card { background: var(--card); border-radius: 24px; padding: 16px 20px; min-width: 0; }
  .stats .card { display: flex; flex-direction: column; transition: border-radius var(--fast); }
  .stats .card:hover { border-radius: 14px; }
  .stats b { font-size: 34px; font-weight: 900; line-height: 1.15; --opsz: 32; --rond: 100; color: var(--c); }
  h3 { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; padding-bottom: 10px; color: var(--c); }
  h3 .t-small { display: inline-flex; align-items: center; gap: 7px; }
  .band { width: 18px; height: 10px; border-radius: 4px; background: color-mix(in srgb, var(--c) 28%, transparent); }
  .gaps { position: relative; display: flex; align-items: flex-end; gap: 6px; height: 132px; }
  .usual { position: absolute; left: -6px; right: -6px; border-radius: 8px; background: color-mix(in srgb, var(--c) 16%, transparent); }
  .gap { position: relative; flex: 1; height: 100%; max-width: 46px; display: grid; place-items: end center; }
  .gap i { width: 100%; height: calc(var(--v) * 100%); border-radius: 12px; background: color-mix(in srgb, var(--c) 62%, var(--c-box)); transform-origin: bottom; animation: grow var(--slow) calc(var(--i) * 30ms) backwards; transition: border-radius var(--fast), background-color var(--fx); }
  .gap .now, .gap:hover i { background: var(--c); }
  .gap:hover i { border-radius: 18px; }
  .gap > * { grid-area: 1 / 1; }
  .gap .t-small { padding-bottom: 4px; color: var(--c-on); font-weight: 750; }
  @keyframes grow { from { transform: scaleY(0); } }
  li { display: flex; align-items: center; gap: 12px; min-height: 42px; }
  li i { width: 12px; height: 12px; background: var(--c); clip-path: var(--s-cookie6); transition: transform var(--spatial); }
  li:hover i { transform: rotate(90deg) scale(1.4); }
  li .t-row { flex: 1; font-weight: 600; }
  li :global(.ib) { opacity: 0; transition: opacity var(--fx); }
  li:hover :global(.ib), li :global(.ib:focus-visible) { opacity: 1; }
  @media (hover: none) { li :global(.ib) { opacity: 1; } }
</style>
