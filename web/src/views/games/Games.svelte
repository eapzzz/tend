<script lang="ts">
  import { flip } from 'svelte/animate'
  import { shelves, statusOf } from '../../lib/life'
  import { plural } from '../../lib/look.svelte'
  import type { Entry, Game } from '../../lib/model'
  import { flipOpts, fold, pop } from '../../lib/motion'
  import { store } from '../../lib/store.svelte'
  import { ui } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import Empty from '../../ui/Empty.svelte'
  import Icon from '../../ui/Icon.svelte'
  import Head from '../Head.svelte'
  import Cover from './Cover.svelte'
  import Dice from './Dice.svelte'
  import Playing from './Playing.svelte'

  const on = $derived(shelves.map((s) => ({ ...s, games: store.games.filter((g) => s.has.includes(statusOf(g.value))).sort((a, b) => order(a.value, b.value)) })))
  /** Playing before paused; finished by date; the rest as they came. */
  const order = (a: Game, b: Game) => Number(statusOf(a) === 'PAUSED') - Number(statusOf(b) === 'PAUSED') || (b.finishedAt ?? b.startedAt ?? 0) - (a.finishedAt ?? a.startedAt ?? 0) || a.createdAt - b.createdAt
  const playing = $derived(on[0].games.filter((g) => statusOf(g.value) === 'PLAYING').length)
  const queue = $derived(on[1].games)
  const over = $derived(!store.games.length ? 'W co grasz i na czym skończyłeś' : playing ? `Grasz w ${playing} ${plural(playing, 'grę', 'gry', 'gier')}` : 'Teraz nic nie grasz')
  let roll: HTMLElement | null = $state(null)
  const at = (e: MouseEvent) => (e.currentTarget as HTMLElement)
  const show = (g: Entry<Game>, from: HTMLElement) => (ui.form = { kind: 'game', id: g.id, from })
  const add = (e: MouseEvent) => (ui.form = { kind: 'game', id: '', from: at(e) })
</script>

<div class="games">
  <Head {over} title="Gry" dir={ui.dir} near={playing > 0}>
    {#if queue.length}<Button icon="casino" class="dice" onclick={(e) => (roll = at(e))}>Wylosuj</Button>{/if}
    <Button kind="filled" icon="add" onclick={add}>Dodaj grę</Button>
  </Head>
  <div class="sheet scroll">
    {#if !store.games.length}
      <Empty icon="sports_esports" shape="clover" title="Półka jest pusta" text="Dodaj grę ze Steama albo wpisz nazwę. Zapiszesz, na czym skończyłeś, i już nigdy nie zapomnisz."><Button kind="filled" icon="add" onclick={add}>Dodaj grę</Button></Empty>
    {:else}
      {#each on as s (s.id)}
        {#if s.games.length || s.id === 'playing' || s.id === 'queue'}
          <section transition:fold>
            <h2 class="t-nav"><Icon name={s.icon} size={24} fill />{s.label}<span class="t-chip num">{s.games.length}</span></h2>
            {#if !s.games.length}<p class="t-meta none">{s.id === 'playing' && !queue.length ? 'Dodaj coś do kolejki i zacznij, kiedy masz ochotę.' : s.text}</p>{/if}
            {#if s.id === 'playing'}
              <div class="wide">{#each s.games as g (g.id)}<div animate:flip={flipOpts()} in:pop={{ from: 0.9, y: 20, spring: 'spatial' }} out:pop={{ from: 0.9 }}><Playing {g} onopen={(r) => show(g, r)} /></div>{/each}</div>
            {:else}
              <div class="shelf">
                {#each s.games as g, i (g.id)}
                  <button class="g" style="--i:{Math.min(i, 14)}" aria-label={g.value.title} animate:flip={flipOpts()} in:pop={{ from: 0.7, y: 30, delay: Math.min(i, 14) * 30, spring: 'spatial' }} out:pop={{ from: 0.7 }} onclick={(e) => show(g, at(e))}>
                    <Cover {g} dim={s.id === 'shelved'} />
                    <span class="t-row cut">{g.value.title}</span>
                    <span class="t-small cut">{#if g.value.rating}<span class="st">{#each { length: g.value.rating } as _, n (n)}<Icon name="star" size={15} fill />{/each}</span>{:else}{g.value.platform ?? ''}{/if}</span>
                  </button>
                {/each}
              </div>
            {/if}
          </section>
        {/if}
      {/each}
    {/if}
  </div>
</div>
{#if roll}<Dice pool={queue} from={roll} onclose={() => (roll = null)} />{/if}

<style>
  .games { height: 100%; display: flex; flex-direction: column; }
  .games :global(.dice:hover .icon) { animation: shake 0.6s; }
  @keyframes shake { 20% { transform: rotate(-24deg); } 50% { transform: rotate(20deg) translateY(-3px); } 75% { transform: rotate(-9deg); } }
  .sheet { flex: 1; min-height: 0; padding: 22px 24px 50px; background: var(--pane); border-radius: var(--r-xl); }
  section { padding-bottom: 30px; }
  h2 { display: flex; align-items: center; gap: 10px; padding: 0 4px 14px; }
  h2 .t-chip { padding: 3px 10px; border-radius: 12px; background: var(--card); color: var(--text2); }
  .none { padding: 0 4px; }
  .wide { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 440px), 1fr)); gap: 14px; }
  .shelf { display: grid; grid-template-columns: repeat(auto-fill, minmax(148px, 1fr)); gap: 22px 18px; }
  .g { display: flex; flex-direction: column; min-width: 0; border-radius: 18px; }
  .g:active :global(.stand) { transform: scale(0.96); }
  .g :global(.stand) { transition: transform var(--fast); }
  .t-row { padding: 12px 4px 0; }
  .t-small { padding: 0 4px; min-height: 17px; }
  .st { color: var(--h-yellow); }
  @media (max-width: 899px) { .sheet { padding: 18px 16px 120px; border-radius: var(--r-xl) var(--r-xl) 0 0; } .shelf { grid-template-columns: repeat(auto-fill, minmax(104px, 1fr)); gap: 16px 12px; } }
</style>
