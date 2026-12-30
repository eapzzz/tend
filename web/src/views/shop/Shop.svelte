<script lang="ts">
  import { flip } from 'svelte/animate'
  import { clock } from '../../lib/clock.svelte'
  import { relativeTime } from '../../lib/dates'
  import { isLink, linkOf, money, usable, verdict, wishHue } from '../../lib/life'
  import type { Entry, Wish } from '../../lib/model'
  import { flipOpts, fold, glide, pop } from '../../lib/motion'
  import { party } from '../../lib/party'
  import { sync } from '../../lib/session.svelte'
  import { shapeOf } from '../../lib/shapes'
  import { store } from '../../lib/store.svelte'
  import { hue } from '../../lib/theme'
  import { layers } from '../../lib/touch'
  import { ui } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import Check from '../../ui/Check.svelte'
  import Empty from '../../ui/Empty.svelte'
  import Icon from '../../ui/Icon.svelte'
  import Pic from '../../ui/Pic.svelte'
  import WavyRing from '../../ui/WavyRing.svelte'
  import Head from '../Head.svelte'
  import Rail from './Rail.svelte'

  const open = $derived(store.wishes.filter((w) => !w.value.purchasedAt).map((w) => ({ w, v: verdict(w.value) })).sort((a, b) => (b.v.part ?? -1) - (a.v.part ?? -1) || (a.w.value.priceMinor ?? 1e15) - (b.w.value.priceMinor ?? 1e15)))
  const bought = $derived(store.wishes.filter((w) => w.value.purchasedAt).sort((a, b) => b.value.purchasedAt! - a.value.purchasedAt!))
  const near = $derived(open.filter((x) => x.v.ok).length)
  const b = $derived(usable())
  const over = $derived(!open.length ? 'Rzeczy, na które masz ochotę' : near ? `${near} z ${open.length} w zasięgu` : b ? 'Nic jeszcze w zasięgu, ale idzie' : 'Lista życzeń')
  let showBought = $state(false)
  let hot: string | null = $state(null)
  const why = $derived(!sync.balance ? 'Saldo pojawi się po pierwszej synchronizacji z serwerem.' : sync.balance.status === 'unconfigured' ? 'Serwer nie jest jeszcze połączony z Sure.' : 'Nie udało się odczytać salda. Spróbuję znowu za kilka minut.')

  const show = (w: Entry<Wish>, from: HTMLElement) => (ui.form = { kind: 'wish', id: w.id, from })
  const add = (e?: MouseEvent, text = '') => (ui.form = { kind: 'wish', id: '', text, from: (e?.currentTarget as HTMLElement | undefined) })
  function buy(w: Entry<Wish>) {
    const on = !w.value.purchasedAt
    if (on) party(document.querySelector(`[data-wish="${w.id}"]`)?.getBoundingClientRect())
    store.act(on ? `Kupione: ${w.value.title}` : `Znowu na liście: ${w.value.title}`, () => store.saveWish(w.id, { ...w.value, purchasedAt: on ? Date.now() : undefined }))
  }
  /** A product's link pasted anywhere on this screen starts a new wish. */
  function paste(e: ClipboardEvent) {
    const text = e.clipboardData?.getData('text').trim() ?? ''
    if (layers.length || (e.target as HTMLElement).closest?.('input, textarea') || !isLink(text)) return
    e.preventDefault()
    add(undefined, text)
  }
</script>

<svelte:window onpaste={paste} />

{#snippet card(w: Entry<Wish>, v: ReturnType<typeof verdict>, i: number)}
  <div class={['tap card', { hot: hot === w.id, ok: v.ok, gone: w.value.purchasedAt, fresh: ui.fresh.has(w.id) }]} role="button" tabindex="0" data-wish={w.id} style="{hue(wishHue(w))};--i:{i}" onpointerenter={() => (hot = w.id)} onpointerleave={() => (hot = null)}
    onclick={(e) => show(w, e.currentTarget)} onkeydown={(e) => { if (e.key === 'Enter' && e.target === e.currentTarget) show(w, e.currentTarget) }}>
    <div class={['pic', { photo: w.value.imageUrl }]}>
      <Pic srcs={w.value.imageUrl ? [w.value.imageUrl] : []} fit="contain">
        <span class="art"><i style="clip-path:var(--s-{shapeOf(w.id)})"></i>{#if w.value.emoji}<b>{w.value.emoji}</b>{:else}<Icon name="shopping_bag" size={54} fill />{/if}</span>
      </Pic>
      {#if linkOf(w.value.link)}<a class="tap go" href={linkOf(w.value.link)} target="_blank" rel="noopener noreferrer" aria-label="Otwórz sklep" data-tip="Otwórz sklep" onclick={(e) => e.stopPropagation()} onkeydown={(e) => e.stopPropagation()}><Icon name="open_in_new" size={19} /></a>{/if}
    </div>
    <div class="tx">
      <span class="t-row name">{w.value.title}</span>
      <span class="t-nav num price">{w.value.priceMinor === undefined ? '' : money(w.value.priceMinor, w.value.currency)}</span>
      <span class="t-small v">{w.value.purchasedAt ? relativeTime(w.value.purchasedAt, clock.ms) : v.text}</span>
    </div>
    <div class="end">
      {#if v.part !== undefined && !v.ok && !w.value.purchasedAt}<WavyRing part={v.part} size={46} stroke={4.5} amp={1.5} waves={8} live={hot === w.id}><span class="t-hour num">{Math.floor(v.part * 100)}%</span></WavyRing>
      {:else}<Check done={!!w.value.purchasedAt} onchange={() => buy(w)} label="Kupione: {w.value.title}" />{/if}
    </div>
  </div>
{/snippet}

<div class="shop">
  <Head {over} title="Zakupy" dir={ui.dir} near={near > 0}><Button kind="filled" icon="add" onclick={add}>Nowe życzenie</Button></Head>
  <div class="sheet scroll">
    <section class="purse">
      {#if b}
        <div class="sum">
          <div><p class="t-section">{b.accountName ?? 'Saldo'}</p><p class="t-date num big">{money(b.balanceMinor!, b.currency)}</p></div>
          <p class="t-small">{b.status === 'stale' ? 'Stan sprzed przerwy w połączeniu, ' : ''}{b.fetchedAt ? relativeTime(b.fetchedAt, clock.ms) : ''}</p>
        </div>
        {#if open.some((x) => x.w.value.priceMinor !== undefined)}<Rail wishes={open.map((x) => x.w).filter((x) => (x.value.currency ?? 'PLN') === (b.currency ?? 'PLN'))} balance={Math.max(0, b.balanceMinor!)} bind:over={hot} onopen={show} />{/if}
      {:else}<p class="t-row none"><Icon name="savings" size={26} />{why}</p>{/if}
    </section>
    {#if open.length}
      <div class="grid" {@attach glide}>{#each open as { w, v }, i (w.id)}<div animate:flip={flipOpts()} transition:pop={{ from: 0.86, y: 20, delay: Math.min(i, 12) * 35, spring: 'spatial' }}>{@render card(w, v, i)}</div>{/each}</div>
      <p class="t-small hint">Każda rzecz jest porównana z całym saldem osobno, nic nie jest rezerwowane. Link do produktu możesz po prostu wkleić na tej stronie.</p>
    {:else}
      <Empty icon="shopping_bag" shape="cookie7" title="Lista jest pusta" text="Wklej tu link do produktu, a Tend pobierze nazwę, zdjęcie i cenę."><Button kind="filled" icon="add" onclick={add}>Nowe życzenie</Button></Empty>
    {/if}
    {#if bought.length}
      <button class="tap old t-chip" onclick={() => (showBought = !showBought)} aria-expanded={showBought}><Icon name="check" size={19} />Kupione {bought.length}<span class={['turn', { showBought }]}><Icon name="expand_more" size={20} /></span></button>
      {#if showBought}<div class="grid" transition:fold>{#each bought as w, i (w.id)}<div>{@render card(w, { text: '' }, i)}</div>{/each}</div>{/if}
    {/if}
  </div>
</div>

<style>
  .shop { height: 100%; display: flex; flex-direction: column; }
  .sheet { flex: 1; min-height: 0; padding: 20px 20px 40px; background: var(--pane); border-radius: var(--r-xl); }
  .purse { padding: 24px 28px 26px; margin-bottom: 14px; border-radius: 32px; background: var(--primary-container); color: var(--on-primary-container); }
  .sum { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; }
  .purse .t-small { color: inherit; opacity: 0.75; }
  .big { font-size: 52px; }
  .none { display: flex; align-items: center; gap: 14px; }
  .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(228px, 1fr)); gap: 12px; }
  .card { position: relative; height: 100%; display: grid; grid-template: auto 1fr / minmax(0, 1fr) auto; border-radius: 28px; background: var(--card); cursor: pointer; transition: transform var(--fast), border-radius var(--fast), background-color var(--fx); }
  .card:hover, .card.hot { transform: translateY(-4px); background: var(--raised); }
  .card:active { transform: scale(0.98); border-radius: 22px; }
  .fresh { animation: in var(--spatial); }
  @keyframes in { from { transform: scale(0.5) rotate(-6deg); } }
  .pic { grid-column: 1 / 3; position: relative; height: 176px; margin: 8px 8px 0; border-radius: 22px; background: var(--c-box); color: var(--c-onbox); overflow: hidden; }
  .photo { background: #fff; }
  .photo :global(img) { padding: 14px; }
  .art { position: absolute; inset: 0; display: grid; place-items: center; }
  .art > :global(*) { grid-area: 1 / 1; position: relative; }
  .art i { width: 128px; height: 128px; background: color-mix(in srgb, var(--c) 34%, var(--c-box)); transition: transform var(--slow), background-color var(--fxslow); }
  .card:hover .art i, .hot .art i { transform: rotate(70deg) scale(1.22); }
  .art b { font-size: 62px; font-weight: 400; line-height: 1; transition: transform var(--fast); }
  .card:hover .art b, .hot .art b { transform: scale(1.12) rotate(-6deg); }
  .ok .art i { background: color-mix(in srgb, var(--c) 60%, var(--c-box)); }
  .go { position: absolute; right: 8px; top: 8px; width: 36px; height: 36px; display: grid; place-items: center; border-radius: 18px; background: var(--surface); color: var(--text); opacity: 0; transform: scale(0.6); transition: opacity var(--fx), transform var(--fast), border-radius var(--fast); }
  .card:hover .go, .go:focus-visible { opacity: 1; transform: none; }
  .go:active { border-radius: 10px; }
  .tx { min-width: 0; padding: 14px 4px 16px 18px; display: flex; flex-direction: column; }
  .name { display: -webkit-box; -webkit-line-clamp: 2; line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
  .price { padding-top: 4px; }
  .v { color: var(--text2); }
  .ok .v { color: var(--c); font-weight: 700; }
  .end { align-self: end; padding: 0 14px 14px 0; }
  .gone { opacity: 0.62; }
  .hint { padding: 16px 8px 4px; color: var(--text3); }
  .old { display: flex; align-items: center; gap: 9px; height: 42px; margin: 8px 0; padding: 0 14px; border-radius: 21px; color: var(--text2); }
  .turn { display: grid; transition: transform var(--fast); }
  .turn.showBought { transform: rotate(180deg); }
  @media (max-width: 899px) { .sheet { padding: 14px 14px 120px; border-radius: var(--r-xl) var(--r-xl) 0 0; } .grid { grid-template-columns: repeat(auto-fill, minmax(160px, 1fr)); } .big { font-size: 40px; } .purse { padding: 20px; } .pic { height: 130px; } }
</style>
