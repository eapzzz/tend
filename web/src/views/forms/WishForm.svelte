<script lang="ts">
  import { priceMinor } from '@tend/core'
  import { onMount, untrack } from 'svelte'
  import { isLink, linkOf, lookUp, productName, verdict, wishHue } from '../../lib/life'
  import { fold } from '../../lib/motion'
  import { party } from '../../lib/party'
  import { store } from '../../lib/store.svelte'
  import { hue, hues } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import Dialog from '../../ui/Dialog.svelte'
  import Field from '../../ui/Field.svelte'
  import Hues from '../../ui/Hues.svelte'
  import Icon from '../../ui/Icon.svelte'
  import Pic from '../../ui/Pic.svelte'
  import WavyRing from '../../ui/WavyRing.svelte'
  import FormHead from './FormHead.svelte'

  let { id, from, text = '' }: { id: string; from?: HTMLElement; text?: string } = $props()
  const was = untrack(() => (id ? store.get('wish', id) : undefined))
  const old = was?.value
  let title = $state(old?.title ?? '')
  let link = $state(old?.link ?? untrack(() => text))
  let price = $state(old?.priceMinor === undefined ? '' : (old.priceMinor / 100).toLocaleString('pl-PL', { minimumFractionDigits: old.priceMinor % 100 ? 2 : 0 }))
  let note = $state(old?.note ?? '')
  let imageUrl = $state(old?.imageUrl)
  let emoji = $state(old?.emoji)
  let color = $state(was ? wishHue(was) : hues[Math.floor(Math.random() * hues.length)].key)
  let currency = $state(old?.currency ?? 'PLN')
  let busy = $state(false), said = $state('')
  const minor = $derived(price.trim() ? (priceMinor(price) ?? undefined) : undefined)
  const wrong = $derived(!!price.trim() && minor === undefined)
  const v = $derived(verdict({ title, createdAt: 0, priceMinor: minor, currency }))
  const close = () => { ui.form = null }

  /** Fills only what is still empty; what the owner wrote stays. */
  async function read() {
    if (!isLink(link) || busy) return
    busy = true; said = ''
    try {
      const p = await lookUp(link.trim()), got: string[] = []
      if (p.title && !title.trim()) { title = productName(p.title); got.push('nazwę') }
      if (p.imageUrl && !imageUrl) { imageUrl = p.imageUrl; got.push('zdjęcie') }
      if (p.priceMinor && !price.trim()) { price = (p.priceMinor / 100).toLocaleString('pl-PL', { minimumFractionDigits: p.priceMinor % 100 ? 2 : 0 }); currency = p.currency ?? 'PLN'; got.push('cenę') }
      said = got.length ? `Pobrano ${got.join(', ')}.` : 'Sklep nie podał nic nowego.'
    } catch { said = 'Sklep nie oddał danych. Wpisz je ręcznie.' }
    busy = false
  }
  onMount(() => { if (untrack(() => text)) read() })

  const value = () => ({ createdAt: Date.now(), ...old, title: title.trim(), link: link.trim() || undefined, priceMinor: minor, currency, note: note.trim() || undefined, imageUrl, emoji, hue: color })
  function save() {
    if (!title.trim() || wrong) return
    let key = ''
    store.act(was ? '' : `Na liście: ${title.trim()}`, () => { key = store.saveWish(was?.id ?? null, value()) })
    if (!was) ui.arrive(key)
    ui.done()
  }
  function bought(e: MouseEvent) {
    const on = !old!.purchasedAt
    if (on) party((e.currentTarget as HTMLElement).getBoundingClientRect())
    store.act(on ? `Kupione: ${title}` : `Znowu na liście: ${title}`, () => store.saveWish(was!.id, { ...value(), purchasedAt: on ? Date.now() : undefined }))
    ui.done()
  }
</script>

{#snippet pic()}
  <span class="photo"><Pic srcs={[imageUrl!]} fit="contain"><Icon name="shopping_bag" size={36} fill /></Pic><button type="button" class="tap" aria-label="Usuń zdjęcie" data-tip="Usuń zdjęcie" onclick={() => (imageUrl = undefined)}><Icon name="close" size={18} /></button></span>
{/snippet}

<Dialog bare label={was ? 'Życzenie' : 'Nowe życzenie'} width={560} {from} onclose={close}>
  <div style={hue(color)}>
    <FormHead bind:name={title} {emoji} onemoji={(e) => (emoji = e)} icon="shopping_bag" shape="cookie7" placeholder="Co chcesz kupić?" onenter={save} pic={imageUrl ? pic : undefined}>
      {#if v.text && title}<p class={['t-meta say', { ok: v.ok }]}>{v.ok ? `Stać cię, ${v.text}` : v.text}</p>{/if}
      {#snippet end()}{#if v.part !== undefined}<WavyRing part={v.part} size={64} stroke={6} amp={2} waves={9} live={v.ok}>{#if v.ok}<Icon name="check" size={26} weight={700} />{:else}<span class="t-chip num">{Math.floor(v.part * 100)}%</span>{/if}</WavyRing>{/if}{/snippet}
    </FormHead>
    <div class="b">
      <div>
        <Field bind:value={link} icon="link" placeholder="Wklej link do produktu" mode="url" onenter={read} oninput={() => (said = '')}>
          {#snippet end()}{#if isLink(link)}<Button size="s" kind="hue" disabled={busy} onclick={read}>{busy ? 'Czytam…' : 'Pobierz dane'}</Button>{/if}{/snippet}
        </Field>
        {#if busy}<div class="load" transition:fold><i></i></div>{/if}
        {#if said}<p class="t-small said" transition:fold>{said}</p>{/if}
      </div>
      <div>
        <Field bind:value={price} icon="payments" placeholder="Cena" mode="decimal" onenter={save}>{#snippet end()}<span class="t-row cur">{currency === 'PLN' ? 'zł' : currency}</span>{/snippet}</Field>
        {#if wrong}<p class="t-small said bad" transition:fold>To nie wygląda na cenę. Wpisz na przykład 129,99.</p>{/if}
      </div>
      <Field bind:value={note} icon="notes" placeholder="Rozmiar, kolor, na co uważać" rows={1} />
      {#if !imageUrl}<div transition:fold><Hues value={color} onpick={(k) => (color = k)} size={40} /></div>{/if}
      <div class="act">
        <Button kind="hue" onclick={save} disabled={!title.trim() || wrong}>{was ? 'Zapisz' : 'Dodaj do listy'}</Button>
        {#if was}
          <Button icon={old!.purchasedAt ? 'undo' : 'check'} onclick={bought}>{old!.purchasedAt ? 'Wróć na listę' : 'Kupione'}</Button>
          {#if linkOf(old!.link)}<Button icon="open_in_new" onclick={() => window.open(linkOf(old!.link), '_blank', 'noopener,noreferrer')}>Sklep</Button>{/if}
          <Button kind="danger" icon="delete" onclick={() => { ui.done(); store.act(`Usunięte: ${old!.title}`, () => store.put('wish', was.id, old!, true)) }}>Usuń</Button>
        {/if}
      </div>
    </div>
  </div>
</Dialog>

<style>
  .b { display: flex; flex-direction: column; gap: 14px; padding: 22px 24px 24px; }
  .act { display: flex; flex-wrap: wrap; gap: 8px; padding-top: 6px; }
  .say { color: inherit; opacity: 0.85; padding-top: 4px; }
  .ok { font-weight: 700; opacity: 1; }
  .cur { padding-right: 12px; }
  .said { padding: 8px 8px 0; }
  .bad { color: var(--error); }
  .photo { position: relative; width: 104px; height: 104px; flex: none; border-radius: 24px; background: #fff; overflow: hidden; }
  .photo button { position: absolute; right: 6px; top: 6px; width: 28px; height: 28px; display: grid; place-items: center; border-radius: 50%; background: #000000b0; color: #fff; opacity: 0; transition: opacity var(--fx); }
  .photo:hover button, .photo button:focus-visible { opacity: 1; }
  .load { height: 14px; padding-top: 10px; overflow: hidden; }
  .load i { display: block; height: 4px; border-radius: 2px; background: var(--c); animation: run 1.1s ease-in-out infinite; }
  @keyframes run { from { transform: translateX(-100%) scaleX(0.4); } to { transform: translateX(100%) scaleX(0.7); } }
</style>
