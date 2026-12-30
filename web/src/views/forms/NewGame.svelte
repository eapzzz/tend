<script lang="ts">
  import { steamHeader, steamSearch, withStatus } from '../../lib/life'
  import { fold } from '../../lib/motion'
  import type { Game } from '../../lib/model'
  import { store } from '../../lib/store.svelte'
  import { ui } from '../../lib/ui.svelte'
  import Dialog from '../../ui/Dialog.svelte'
  import Icon from '../../ui/Icon.svelte'
  import Pic from '../../ui/Pic.svelte'
  import Segmented from '../../ui/Segmented.svelte'

  let { from }: { from?: HTMLElement } = $props()
  let text = $state('')
  let now = $state<'QUEUED' | 'PLAYING'>('QUEUED')
  let found: { id: number; name: string }[] = $state.raw([])
  let got: 'idle' | 'busy' | 'none' | 'failed' = $state('idle')
  let at = $state(0)
  const close = () => { ui.form = null }

  $effect(() => {
    const term = text.trim()
    if (term.length < 2) { found = []; got = 'idle'; return }
    got = 'busy'
    let old = false
    const t = setTimeout(async () => {
      try { const hits = (await steamSearch(term)).slice(0, 6); if (!old) { found = hits; at = 0; got = hits.length ? 'idle' : 'none' } } catch { if (!old) { found = []; got = 'failed' } }
    }, 350)
    return () => { old = true; clearTimeout(t) }
  })
  function add(title: string, steamAppId?: number) {
    if (!title.trim()) return
    const g: Game = withStatus({ title: title.trim(), steamAppId, createdAt: Date.now(), platform: steamAppId ? 'PC' : undefined }, now)
    store.act(now === 'PLAYING' ? `Grasz: ${g.title}` : `W kolejce: ${g.title}`, () => { ui.arrive(store.saveGame(null, g)) })
    ui.done()
  }
  function keys(e: KeyboardEvent) {
    const n = found.length + 1
    if (e.key === 'ArrowDown') { e.preventDefault(); at = (at + 1) % n } else if (e.key === 'ArrowUp') { e.preventDefault(); at = (at + n - 1) % n }
    else if (e.key === 'Enter') { e.preventDefault(); const f = found[at]; if (f) add(f.name, f.id); else add(text) }
  }
</script>

<Dialog bare label="Dodaj grę" width={600} {from} place="high" onclose={close}>
  <div class="top"><Icon name="search" size={24} /><input class="t-nav" bind:value={text} data-focus placeholder="Jaka gra?" aria-label="Nazwa gry" onkeydown={keys} autocomplete="off" />{#if got === 'busy'}<i class="spin"></i>{/if}</div>
  <div class="b">
    {#if text.trim().length > 1}
      <div class="group" transition:fold>
        {#each found as f, i (f.id)}
          <button class={['tap hit', { on: at === i }]} style="--i:{i}" onpointermove={() => (at = i)} onclick={() => add(f.name, f.id)}><span class="pic"><Pic srcs={[steamHeader(f.id)]}><Icon name="videogame_asset" size={22} /></Pic></span><span class="t-row cut">{f.name}</span><Icon name="add" size={22} /></button>
        {/each}
        <button class={['tap hit own', { on: at === found.length }]} onpointermove={() => (at = found.length)} onclick={() => add(text)}><span class="pic"><Icon name="videogame_asset" size={22} /></span><span class="t-row cut">Dodaj „{text.trim()}” bez Steama</span><Icon name="add" size={22} /></button>
      </div>
      {#if got === 'none' || got === 'failed'}<p class="t-small note">{got === 'none' ? 'Steam nie zna takiej gry.' : 'Steam teraz nie odpowiada. Grę możesz dodać z samą nazwą.'}</p>{/if}
    {:else}<p class="t-meta note">Szukam na Steamie, razem z okładką. Gry z konsoli dodasz po samej nazwie.</p>{/if}
    <Segmented full label="Gdzie trafi" value={now} options={[{ value: 'QUEUED', label: 'Do kolejki', icon: 'pending' }, { value: 'PLAYING', label: 'Gram teraz', icon: 'play_arrow' }]} onpick={(v) => (now = v)} />
  </div>
</Dialog>

<style>
  .top { display: flex; align-items: center; gap: 14px; padding: 22px 26px 12px; color: var(--text2); }
  input { flex: 1; color: var(--text); }
  .spin { width: 22px; height: 22px; background: var(--primary); clip-path: var(--s-cookie9); animation: turn 1.2s linear infinite; }
  @keyframes turn { to { transform: rotate(1turn); } }
  .b { display: flex; flex-direction: column; gap: 14px; padding: 6px 18px 20px; }
  .hit { display: flex; align-items: center; gap: 14px; width: 100%; padding: 8px 16px 8px 8px; animation: in var(--spatial) calc(var(--i) * 35ms) backwards; }
  @keyframes in { from { transform: translateY(18px); opacity: 0; } }
  .hit .t-row { flex: 1; }
  .on { background: var(--secondary-container); color: var(--on-secondary-container); border-radius: var(--r-m); }
  .pic { position: relative; overflow: hidden; display: grid; place-items: center; width: 107px; height: 50px; border-radius: 12px; background: var(--control); color: var(--primary); flex: none; }
  .note { padding: 2px 8px; }
</style>
