<script lang="ts">
  import { untrack } from 'svelte'
  import { clock } from '../../lib/clock.svelte'
  import { dayOfMs, diffDays } from '../../lib/dates'
  import { herosOf, statusOf, withStatus } from '../../lib/life'
  import { ago } from '../../lib/look.svelte'
  import type { Entry, Game } from '../../lib/model'
  import { party } from '../../lib/party'
  import { shapeOf } from '../../lib/shapes'
  import { store } from '../../lib/store.svelte'
  import { autoHue, hue } from '../../lib/theme'
  import IconButton from '../../ui/IconButton.svelte'
  import Pic from '../../ui/Pic.svelte'
  import Cover from './Cover.svelte'

  /** A game being played: where you left off can be written straight on the card. */
  let { g, onopen }: { g: Entry<Game>; onopen: (from: HTMLElement) => void } = $props()
  let el: HTMLElement | undefined = $state()
  let left = $state(untrack(() => g.value.leftOff ?? ''))
  let writing = false
  $effect(() => { const v = g.value.leftOff ?? ''; if (!writing) left = v })
  const paused = $derived(statusOf(g.value) === 'PAUSED')
  const keep = () => { writing = false; if (left.trim() !== (g.value.leftOff ?? '')) store.act(`Zapisane miejsce: ${g.value.title}`, () => store.saveGame(g.id, { ...g.value, leftOff: left.trim() || undefined })) }
  const put = (s: 'PLAYING' | 'PAUSED' | 'COMPLETED', word: string) => { if (s === 'COMPLETED') party(el?.getBoundingClientRect()); store.act(`${word}: ${g.value.title}`, () => store.saveGame(g.id, withStatus({ ...g.value, leftOff: left.trim() || undefined }, s))) }
</script>

<div class={['play', { paused }]} bind:this={el} style={hue(autoHue(g.id))}>
  <div class="back"><Pic srcs={herosOf(g.value)}><i style="clip-path:var(--s-{shapeOf(g.id)})"></i></Pic><span class="shade"></span></div>
  <button class="cov" aria-label="Szczegóły: {g.value.title}" onclick={(e) => onopen(e.currentTarget)}><Cover {g} dim={paused} /></button>
  <div class="tx">
    <h3 class="t-nav">{g.value.title}</h3>
    <p class="t-small">{[paused ? 'Pauza' : '', g.value.platform, g.value.startedAt ? `od ${diffDays(dayOfMs(g.value.startedAt), clock.today) ? ago(diffDays(dayOfMs(g.value.startedAt), clock.today)).replace(' temu', '') : 'dziś'}` : ''].filter(Boolean).join(', ')}</p>
    <label class="left"><span class="t-small">Skończyłem na</span><textarea rows="1" bind:value={left} placeholder="Zapisz, gdzie jesteś" onfocus={() => (writing = true)} onblur={keep} onkeydown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); e.currentTarget.blur() } }}></textarea></label>
  </div>
  <div class="act">
    {#if paused}<IconButton icon="play_arrow" label="Wracam do gry" kind="filled" size={44} onclick={() => put('PLAYING', 'Znowu grasz')} />{:else}<IconButton icon="pause" label="Pauza" kind="tonal" size={44} onclick={() => put('PAUSED', 'Pauza')} />{/if}
    <IconButton icon="trophy" label="Ukończona" kind="tonal" size={44} onclick={() => put('COMPLETED', 'Ukończona')} />
  </div>
</div>

<style>
  .play { position: relative; display: grid; grid-template-columns: 132px minmax(0, 1fr) auto; gap: 20px; align-items: stretch; padding: 16px; border-radius: 32px; background: var(--c-box); color: var(--c-onbox); overflow: hidden; isolation: isolate; --primary: var(--c); --on-primary: var(--c-on); --control: color-mix(in srgb, var(--c) 26%, var(--c-box)); --text: var(--c-onbox); }
  .back { position: absolute; inset: 0; z-index: -1; }
  .back i { position: absolute; right: -40px; top: -70px; width: 300px; aspect-ratio: 1; background: color-mix(in srgb, var(--c) 22%, var(--c-box)); animation: turn 60s linear infinite; }
  @keyframes turn { to { transform: rotate(1turn); } }
  .shade { position: absolute; inset: 0; background: linear-gradient(90deg, var(--c-box) 30%, color-mix(in srgb, var(--c-box) 62%, transparent)); }
  .cov { display: block; border-radius: 18px; }
  .tx { min-width: 0; display: flex; flex-direction: column; padding: 6px 0 4px; }
  .t-small { color: inherit; opacity: 0.8; }
  .left { margin-top: auto; display: block; padding: 10px 16px 12px; border-radius: 18px; background: color-mix(in srgb, var(--surface) 38%, transparent); box-shadow: inset 0 0 0 2px transparent; transition: box-shadow var(--fx), background-color var(--fx), border-radius var(--fast); cursor: text; }
  .left:hover { background: color-mix(in srgb, var(--surface) 52%, transparent); }
  .left:focus-within { box-shadow: inset 0 0 0 2px var(--c); border-radius: 24px; background: color-mix(in srgb, var(--surface) 62%, transparent); }
  textarea { font-weight: 700; font-size: 15.5px; --opsz: 24; --rond: 100; max-height: 90px; }
  textarea::placeholder { color: inherit; opacity: 0.55; }
  .act { display: flex; flex-direction: column; gap: 8px; }
  @media (max-width: 560px) { .play { grid-template-columns: 96px minmax(0, 1fr); gap: 14px; } .act { grid-column: 1 / 3; flex-direction: row; } }
</style>
