<script lang="ts">
  import type { Snippet } from 'svelte'
  import { ui } from '../lib/ui.svelte'
  import MagicDate from '../ui/MagicDate.svelte'
  import Tools from './Tools.svelte'
  /** The top of every screen: a quiet line, the big name that feels the cursor, and its controls. */
  let { over, title, dir = 1, near = false, children }: { over: string; title: string; dir?: number; near?: boolean; children?: Snippet } = $props()
</script>

<div class="head">
  <div class="when">
    <p class={['t-section', { near }]}>{over}</p>
    <MagicDate text={title} {dir} />
  </div>
  {#if ui.narrow}<div class="me"><Tools /></div>{/if}
  {#if children}<div class="ctl">{@render children()}</div>{/if}
</div>

<style>
  .head { display: flex; align-items: flex-end; justify-content: space-between; gap: 16px; flex-wrap: wrap; padding: 8px 24px 14px; }
  .when { min-width: 0; }
  .when > :global(h1) { overflow: visible; }
  p { color: var(--text2); min-height: 1.3em; }
  .near { color: var(--primary); }
  .ctl { display: flex; align-items: center; gap: 8px; padding-bottom: 4px; }
  .me { display: flex; margin: 0 -10px 0 auto; align-self: flex-start; }
  @media (max-width: 899px) { .head { padding: 16px 20px 12px; gap: 10px; flex-wrap: wrap; } .when { flex: 1 1 0; } .ctl { flex: 1 0 100%; flex-wrap: wrap; } .head :global(h1) { font-size: 34px; } }
</style>
