<script lang="ts">
  import { untrack } from 'svelte'
  import { fade } from 'svelte/transition'
  import { watchAlerts } from './lib/alerts.svelte'
  import { clock } from './lib/clock.svelte'
  import { watchTab } from './lib/tab.svelte'
  import { morph, pop } from './lib/motion'
  import { keys } from './lib/keys'
  import { store } from './lib/store.svelte'
  import { applyTheme } from './lib/theme'
  import { ui } from './lib/ui.svelte'
  import Ghost from './ui/Ghost.svelte'
  import Tips from './ui/Tips.svelte'
  import Toasts from './ui/Toasts.svelte'
  import BulkBar from './views/BulkBar.svelte'
  import Forms from './views/forms/Forms.svelte'
  import Games from './views/games/Games.svelte'
  import Settings from './views/settings/Settings.svelte'
  import Stats from './views/stats/Stats.svelte'
  import Shop from './views/shop/Shop.svelte'
  import Dock from './views/Dock.svelte'
  import Rhythms from './views/rhythms/Rhythms.svelte'
  import ScopeDialog from './views/ScopeDialog.svelte'
  import Help from './views/Help.svelte'
  import Palette from './views/Palette.svelte'
  import QuickAdd from './views/QuickAdd.svelte'
  import Focus from './views/Focus.svelte'
  import WhatNow from './views/WhatNow.svelte'
  import Side from './views/Side.svelte'
  import Tasks from './views/tasks/Tasks.svelte'
  import Plan from './views/plan/Plan.svelte'
  import { screen } from './lib/screen'

  /** Plan and Zadania keep the right column; elsewhere it comes only with an open task. */
  const column = $derived(ui.wide && (ui.open !== null || (ui.local.side && (ui.view === 'plan' || ui.view === 'tasks'))))

  watchAlerts()
  watchTab()

  // At midnight the plan of today becomes the plan of the new today.
  let today = clock.today
  $effect(() => {
    const next = clock.today
    if (next === today) return
    if (untrack(() => ui.day) === today) ui.day = next
    today = next
  })

  // A new accent, from here or from the phone, spreads over the page in a circle.
  let accent = store.prefs.accent
  $effect(() => {
    const next = store.prefs.accent
    if (next !== accent) { accent = next; morph(() => applyTheme(next), 'theme') }
  })
</script>

<svelte:window onkeydown={keys} />

<div class={['app', { narrow: ui.narrow, column }]}>
  <Dock />
  <main class="stage">
    {#key ui.view}
      <div class="screen" in:screen={{ dir: ui.dir }} out:fade={{ duration: 90 }}>
        {#if ui.view === 'plan'}<Plan />{:else if ui.view === 'tasks'}<Tasks />{:else if ui.view === 'rhythms'}<Rhythms />{:else if ui.view === 'shop'}<Shop />{:else if ui.view === 'games'}<Games />{:else if ui.view === 'stats'}<Stats />{:else}<Settings />{/if}
      </div>
    {/key}
  </main>
  {#if column}<div class="col" in:pop={{ from: 0.96, x: 40, spring: 'spatial' }} out:fade={{ duration: 80 }}><Side /></div>
  {:else if ui.open}
    <button class="veil" aria-label="Zamknij" onclick={() => ui.show(null)} transition:fade={{ duration: 160 }}></button>
    <div class="drawer" transition:pop={{ from: 0.98, x: 80, spring: 'spatial' }}><Side /></div>
  {/if}
</div>
{#if ui.ask}{#key ui.ask}<ScopeDialog />{/key}{/if}
<BulkBar />
<Forms />
{#if ui.palette}<Palette />{/if}
{#if ui.help}<Help />{/if}
{#if ui.quick}{#key ui.quick}<QuickAdd draft={ui.quick} />{/key}{/if}
{#if ui.whatNow}<WhatNow />{/if}
{#if ui.focus}{#key ui.focus}<Focus id={ui.focus} />{/key}{/if}
<Toasts />
<Ghost />
<Tips />

<style>
  .app { height: 100%; display: grid; grid-template-columns: 96px minmax(0, 1fr); }
  .column { grid-template-columns: 96px minmax(0, 1fr) 384px; }
  .col { padding: 12px 12px 12px 0; min-height: 0; }
  .drawer { position: fixed; z-index: 11; right: 12px; top: 12px; bottom: 12px; width: min(400px, calc(100vw - 24px)); }
  .veil { position: fixed; inset: 0; z-index: 10; background: #00000073; cursor: default; }
  .stage { display: grid; min-width: 0; min-height: 0; }
  .screen { grid-area: 1 / 1; min-width: 0; min-height: 0; padding: 12px 12px 12px 0; }
  .narrow { grid-template-columns: minmax(0, 1fr); }
  .narrow .screen { padding: 0; }
</style>
