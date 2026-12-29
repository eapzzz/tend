<script lang="ts">
  import { untrack } from 'svelte'
  import { dayMonth, dayOfMs } from '../../lib/dates'
  import { herosOf, platforms, statuses, statusOf, withStatus } from '../../lib/life'
  import type { Game } from '../../lib/model'
  import { fold } from '../../lib/motion'
  import { party } from '../../lib/party'
  import { shapeOf } from '../../lib/shapes'
  import { store } from '../../lib/store.svelte'
  import { autoHue, hue } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import Chip from '../../ui/Chip.svelte'
  import Dialog from '../../ui/Dialog.svelte'
  import Field from '../../ui/Field.svelte'
  import Icon from '../../ui/Icon.svelte'
  import IconButton from '../../ui/IconButton.svelte'
  import Pic from '../../ui/Pic.svelte'
  import Segmented from '../../ui/Segmented.svelte'
  import Stars from '../../ui/Stars.svelte'
  import Cover from '../games/Cover.svelte'

  /** A game's page. There is no Save: every field keeps itself. */
  let { id, from }: { id: string; from?: HTMLElement } = $props()
  const g = $derived(store.get('game', id))
  const at = $derived(g ? statusOf(g.value) : 'QUEUED')
  let left = $state(untrack(() => g?.value.leftOff ?? ''))
  let note = $state(untrack(() => g?.value.note ?? ''))
  let head: HTMLElement | undefined = $state()
  let timer: ReturnType<typeof setTimeout>
  const words = () => ({ leftOff: left.trim() || undefined, note: note.trim() || undefined })
  const put = (change: Partial<Game>, label = '') => { clearTimeout(timer); if (g) store.act(label, () => store.saveGame(id, { ...g.value, ...words(), ...change })) }
  const typed = () => { clearTimeout(timer); timer = setTimeout(() => put({}), 700) }
  function close() { if (g && ((g.value.leftOff ?? '') !== left.trim() || (g.value.note ?? '') !== note.trim())) put({}); clearTimeout(timer); ui.form = null }
  function move(s: typeof at) { if (s === 'COMPLETED' && at !== s) party(head?.getBoundingClientRect()); put(withStatus(g!.value, s)) }
  const dates = $derived(g ? [g.value.startedAt && `Zaczęta ${dayMonth(dayOfMs(g.value.startedAt))}`, g.value.finishedAt && `ukończona ${dayMonth(dayOfMs(g.value.finishedAt))}`].filter(Boolean).join(', ') : '')
</script>

{#if g}
  <Dialog bare label={g.value.title} width={720} {from} onclose={close}>
    <div class="g" style={hue(autoHue(id))}>
      <header bind:this={head}>
        <div class="back"><Pic srcs={herosOf(g.value)}><i style="clip-path:var(--s-{shapeOf(id)})"></i></Pic><span></span></div>
        <div class="cov"><Cover {g} /></div>
        <div class="tx"><h2 class="t-large">{g.value.title}</h2>{#if dates}<p class="t-meta">{dates}</p>{/if}</div>
        <span class="x"><IconButton icon="close" label="Zamknij" kind="tonal" onclick={close} /></span>
      </header>
      <div class="b">
        <Segmented full label="Stan" value={at} options={statuses.map((s) => ({ value: s.id, label: s.label }))} onpick={move} />
        {#if at === 'COMPLETED' || at === 'DROPPED' || g.value.rating}<div class="stars" transition:fold><span class="t-section">Ocena</span><Stars value={g.value.rating} onpick={(n) => put({ rating: n })} /></div>{/if}
        <Field bind:value={left} label="Gdzie skończyłem" placeholder="Misja, miejsce, co dalej" rows={2} oninput={typed} />
        <Field bind:value={note} label="Notatka" placeholder="Ustawienia, wskazówki, z kim gram" rows={1} oninput={typed} />
        <div class="chips">{#each platforms as p (p)}<Chip small check label={p} on={g.value.platform === p} onclick={() => put({ platform: g.value.platform === p ? undefined : p })} />{/each}</div>
        <div class="act">
          {#if g.value.steamAppId}<Button icon="open_in_new" onclick={() => window.open(`https://store.steampowered.com/app/${g.value.steamAppId}`, '_blank', 'noopener,noreferrer')}>Steam</Button>{/if}
          <Button kind="danger" icon="delete" onclick={() => { const v = g.value; ui.form = null; store.act(`Usunięte: ${v.title}`, () => store.put('game', id, v, true)) }}>Usuń</Button>
          <span class="t-small kept"><Icon name="check" size={16} />Zapisuje się samo</span>
        </div>
      </div>
    </div>
  </Dialog>
{/if}

<style>
  header { position: relative; display: flex; align-items: flex-end; gap: 22px; padding: 70px 26px 22px; background: var(--c-box); color: var(--c-onbox); overflow: hidden; isolation: isolate; --control: color-mix(in srgb, var(--surface) 60%, transparent); }
  .back { position: absolute; inset: 0; z-index: -1; }
  .back i { position: absolute; right: -30px; top: -90px; width: 340px; aspect-ratio: 1; background: color-mix(in srgb, var(--c) 30%, var(--c-box)); animation: turn 60s linear infinite; }
  @keyframes turn { to { transform: rotate(1turn); } }
  .back span { position: absolute; inset: 0; background: linear-gradient(0deg, color-mix(in srgb, var(--c-box) 92%, transparent), transparent 85%); }
  .cov { width: 132px; flex: none; }
  .tx { flex: 1; min-width: 0; padding-bottom: 4px; }
  .tx p { color: inherit; opacity: 0.85; }
  h2 { overflow-wrap: anywhere; }
  .x { position: absolute; right: 16px; top: 16px; }
  .b { display: flex; flex-direction: column; gap: 16px; padding: 20px 24px 24px; }
  .stars { display: flex; align-items: center; gap: 14px; padding: 0 6px; }
  .chips, .act { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
  .kept { margin-left: auto; display: flex; align-items: center; gap: 5px; color: var(--text3); }
  @media (max-width: 600px) { .b :global(.seg) { overflow-x: auto; } .cov { width: 96px; } header { gap: 14px; padding: 60px 18px 18px; } }
</style>
