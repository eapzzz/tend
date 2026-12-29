<script lang="ts">
  import { fade } from 'svelte/transition'
  import { store } from '../lib/store.svelte'
  import { ui } from '../lib/ui.svelte'
  import { pop } from '../lib/motion'
  import NowPane from './NowPane.svelte'
  import TaskPanel from './TaskPanel.svelte'

  /** The right column: the open task, else what is going on now. Without room it slides over the page. */
  const e = $derived(ui.open ? store.task(ui.open) : undefined)
  $effect(() => { if (ui.open && !e) ui.open = null })
</script>

<aside class={['side', { over: !ui.wide }]}>
  {#key e?.id ?? ''}
    <div class="in" in:pop={{ from: 0.96, x: 28, spring: 'spatial', delay: 40 }} out:fade={{ duration: 80 }}>
      {#if e}<TaskPanel {e} />{:else}<NowPane />{/if}
    </div>
  {/key}
</aside>

<style>
  .side { height: 100%; display: grid; min-width: 0; border-radius: var(--r-xl); background: var(--pane); overflow: hidden; }
  .in { grid-area: 1 / 1; min-width: 0; min-height: 0; border-radius: inherit; overflow: hidden; }
  .over { box-shadow: var(--shadow); }
</style>
