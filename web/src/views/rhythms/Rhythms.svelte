<script lang="ts">
  import { flip } from 'svelte/animate'
  import { fade } from 'svelte/transition'
  import { clock } from '../../lib/clock.svelte'
  import { dayOfMs } from '../../lib/dates'
  import { freshness, logRhythm, rhythmHue } from '../../lib/life'
  import { ago, look, plural } from '../../lib/look.svelte'
  import { flipOpts, fold, pop } from '../../lib/motion'
  import { shapeOf } from '../../lib/shapes'
  import { store } from '../../lib/store.svelte'
  import { hue, hues } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import Check from '../../ui/Check.svelte'
  import Dialog from '../../ui/Dialog.svelte'
  import Icon from '../../ui/Icon.svelte'
  import WavyRing from '../../ui/WavyRing.svelte'
  import Head from '../Head.svelte'
  import Detail from './Detail.svelte'

  const all = $derived(look.rhythms.filter((r) => !r.entry.value.archived).sort((a, b) => rank(b) - rank(a) || a.entry.value.name.localeCompare(b.entry.value.name)))
  const rank = (r: (typeof look.rhythms)[number]) => freshness(r) ?? (r.since === undefined ? 100 : r.since / 30)
  const old = $derived(look.rhythms.filter((r) => r.entry.value.archived))
  let showOld = $state(false)
  const due = $derived(look.dueRhythms.length)
  const over = $derived(!all.length ? 'Kiedy ostatnio…?' : due ? `${due} ${plural(due, 'rzecz', 'rzeczy', 'rzeczy')} po zwykłym czasie` : 'Wszystko w swoim rytmie')

  let width = $state(1000)
  const split = $derived(width >= 820)
  const sel = $derived(look.rhythms.find((r) => r.entry.id === ui.sel) ?? (split ? all[0] : undefined))
  let from: HTMLElement | undefined = $state()
  const add = (e?: MouseEvent) => (ui.form = { kind: 'rhythm', id: '', from: (e?.currentTarget as HTMLElement | undefined) })
  function log(r: (typeof all)[number]) {
    if (r.since === 0) { const last = store.events.filter((e) => e.value.rhythmId === r.entry.id).sort((a, b) => b.value.at - a.value.at)[0]; if (last && dayOfMs(last.value.at) === clock.today) store.act(`Cofnięte: ${r.entry.value.name}`, () => store.removeEvent(last)) }
    else logRhythm(r.entry)
  }
  const ideas: [string, string][] = [['🪒', 'Golenie'], ['✂️', 'Paznokcie'], ['🛏️', 'Pranie pościeli'], ['🧹', 'Ścieranie kurzu'], ['💻', 'Czyszczenie komputera'], ['🪴', 'Podlewanie kwiatów'], ['💈', 'Fryzjer'], ['📞', 'Telefon do babci']]
  const start = (emoji: string, name: string) => store.act(`Nowy rytm: ${name}`, () => { store.saveRhythm(null, { name, emoji, createdAt: Date.now(), hue: hues[Math.floor(Math.random() * hues.length)].key }) })
</script>

{#snippet tile(r: (typeof all)[number])}
  {const f = $derived(freshness(r))}
  <div class={['tap tile', { on: sel === r && split, due: f !== undefined && f > 1 }]} role="button" tabindex="0" style={hue(rhythmHue(r.entry))} onclick={(e) => { from = e.currentTarget; ui.sel = r.entry.id }} onkeydown={(e) => { if (e.key === 'Enter' && e.target === e.currentTarget) { from = e.currentTarget; ui.sel = r.entry.id } }}>
    <WavyRing size={62} stroke={5} amp={2} waves={9} part={r.since === 0 ? 1 : Math.min(1, f ?? 0)} live={f !== undefined && f > 1}>
      <span class={['sym', { lit: r.since === 0 }]}><i style="clip-path:var(--s-{r.since === 0 ? 'cookie9' : 'circle'})"></i>{#if r.entry.value.emoji}<b>{r.entry.value.emoji}</b>{:else}<Icon name="autorenew" size={22} />{/if}</span>
    </WavyRing>
    <span class="tx"><span class="t-title cut">{r.entry.value.name}</span><span class="t-small cut">{[r.since === undefined ? 'jeszcze nie zapisane' : ago(r.since), r.typical].filter(Boolean).join(', ')}</span></span>
    <Check done={r.since === 0} onchange={() => log(r)} label="Zrobione dziś: {r.entry.value.name}" />
  </div>
{/snippet}

<div class="rh">
  <Head {over} title="Rytmy" dir={ui.dir} near={due > 0}><Button kind="filled" icon="add" onclick={add}>Nowy rytm</Button></Head>
  <div class={['sheet', { split }]} bind:clientWidth={width}>
    <div class="list scroll">
      {#if all.length}
        <div class="group">{#each all as r (r.entry.id)}<div animate:flip={flipOpts()} transition:fold>{@render tile(r)}</div>{/each}</div>
        <p class="t-small hint">Bez serii i bez presji. Liczy się tylko, kiedy ostatnio.</p>
      {:else}
        <section class="intro">
          <span class="pic"><i></i><Icon name="autorenew" size={40} /></span>
          <h2 class="t-nav">Kiedy ostatnio…?</h2>
          <p class="t-meta">Rzeczy, które robisz co jakiś czas, ale nie według kalendarza. Zapisujesz, kiedy zrobione, a Tend sam pokaże, co ile to zwykle robisz.</p>
          <div class="ideas">{#each ideas as [e, n], i (n)}<button class="tap t-chip idea" style="--i:{i}" onclick={() => start(e, n)}><span>{e}</span>{n}</button>{/each}</div>
        </section>
      {/if}
      {#if old.length}
        <button class="tap old t-chip" onclick={() => (showOld = !showOld)}><Icon name="archive" size={19} />Archiwum {old.length}<span class={['turn', { showOld }]}><Icon name="expand_more" size={20} /></span></button>
        {#if showOld}<div class="group dim" transition:fold>{#each old as r (r.entry.id)}<div>{@render tile(r)}</div>{/each}</div>{/if}
      {/if}
    </div>
    {#if split && sel}
      {#key sel.entry.id}<div class="detail scroll" in:pop={{ from: 0.97, y: 26, spring: 'spatial' }} out:fade={{ duration: 80 }}><Detail r={sel} shape={shapeOf(sel.entry.id)} /></div>{/key}
    {/if}
  </div>
</div>
{#if !split && sel}
  <Dialog bare label={sel.entry.value.name} width={620} {from} onclose={() => (ui.sel = null)}><div class="in"><Detail r={sel} shape={shapeOf(sel.entry.id)} onclose={() => (ui.sel = null)} /></div></Dialog>
{/if}

<style>
  .rh { height: 100%; display: flex; flex-direction: column; }
  .sheet { flex: 1; min-height: 0; display: grid; grid-template-columns: minmax(0, 1fr); background: var(--pane); border-radius: var(--r-xl); overflow: hidden; }
  .split { grid-template-columns: minmax(330px, 0.72fr) minmax(0, 1fr); }
  .list { padding: 20px 10px 40px 20px; min-height: 0; }
  .detail { grid-column: 2; grid-row: 1; min-height: 0; padding: 20px 20px 40px 10px; }
  .in { padding: 12px; }
  .tile { display: flex; align-items: center; gap: 15px; padding: 11px 20px 11px 13px; border-radius: inherit; background: var(--card); cursor: pointer; transition: background-color var(--fx), border-radius var(--fast); }
  .tile.on { background: var(--c-box); color: var(--c-onbox); border-radius: 26px; }
  .tile.on .t-small { color: inherit; opacity: 0.85; }
  .due .t-small { color: var(--c); font-weight: 700; }
  .sym { display: grid; place-items: center; color: var(--c-onbox); }
  .sym > :global(*) { grid-area: 1 / 1; position: relative; }
  .sym i { width: 42px; height: 42px; background: var(--c-box); transition: clip-path var(--spatial), background-color var(--fxslow), transform var(--spatial); }
  .on .sym i { background: color-mix(in srgb, var(--c) 40%, var(--c-box)); }
  .sym.lit i { background: var(--c); transform: rotate(60deg) scale(1.1); }
  .sym b { font-size: 19px; font-weight: 400; line-height: 1; transition: transform var(--fast); }
  .tile:hover .sym b { transform: scale(1.22) rotate(-8deg); }
  .tx { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 1px; }
  .hint { padding: 14px 16px; color: var(--text3); }
  .intro { padding: 30px 28px; border-radius: 32px; background: var(--secondary-container); color: var(--on-secondary-container); }
  .intro .t-meta { color: inherit; opacity: 0.85; padding: 6px 0 18px; max-width: 56ch; }
  .pic { width: 84px; height: 84px; display: grid; place-items: center; margin-bottom: 16px; color: var(--on-primary); }
  .pic > :global(*) { grid-area: 1 / 1; position: relative; }
  .pic i { width: 84px; height: 84px; background: var(--primary); clip-path: var(--s-cookie9); animation: turn 24s linear infinite; }
  @keyframes turn { to { transform: rotate(1turn); } }
  .ideas { display: flex; flex-wrap: wrap; gap: 8px; }
  .idea { display: flex; align-items: center; gap: 8px; height: 40px; padding: 0 16px 0 12px; border-radius: 14px; background: var(--surface-container-high); color: var(--text); animation: up var(--spatial) calc(var(--i) * 40ms) backwards; transition: border-radius var(--fast); }
  .idea:hover { border-radius: 20px; }
  @keyframes up { from { transform: translateY(20px) scale(0.8); opacity: 0; } }
  .old { display: flex; align-items: center; gap: 9px; height: 42px; margin-top: 6px; padding: 0 14px; border-radius: 21px; color: var(--text2); }
  .turn { display: grid; transition: transform var(--fast); }
  .turn.showOld { transform: rotate(180deg); }
  .dim { opacity: 0.6; padding-top: 6px; }
  @media (max-width: 899px) { .list { padding: 14px 14px 120px; } .sheet { border-radius: var(--r-xl) var(--r-xl) 0 0; } }
</style>
