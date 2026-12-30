<script lang="ts">
  import { pop } from '../lib/motion'
  import { ui } from '../lib/ui.svelte'
  import Icon from './Icon.svelte'

  const raise = (n: HTMLElement) => { n.showPopover() }
  /** Comes up from below while the older ones make room, all in one move: `flip` fought with `pop` over the same transform. */
  function stack(n: HTMLElement, _?: unknown, way: { direction?: 'in' | 'out' | 'both' } = {}) {
    const p = pop(n, { from: 0.7, y: 30, spring: 'spatial' }, way), room = n.offsetHeight + 8
    return { ...p, css: (t: number, u: number) => `${p.css!(t, u)}; margin-top: ${-room * u}px` }
  }
</script>

{#if ui.toasts.length}
  <div popover="manual" class={['toasts', { up: ui.picked.size }]} role="status" {@attach raise}>
    {#each ui.toasts as t (t.id)}
      <div class="toast" transition:stack|global>
        {#if t.icon}<Icon name={t.icon} size={20} fill />{/if}
        <span class="cut">{t.text}</span>
        {#if t.action}<button class="tap t-chip" onclick={() => { t.run?.(); ui.hush(t.id) }}>{t.action}</button>{/if}
      </div>
    {/each}
  </div>
{/if}

<style>
  .toasts { position: fixed; left: 50%; bottom: 24px; transform: translateX(-50%); display: flex; flex-direction: column; align-items: center; gap: 8px; pointer-events: none; transition: bottom var(--spatial); }
  /* Above the toolbar of the picked tasks. */
  .up { bottom: 108px; }
  .toast { display: flex; align-items: center; gap: 10px; min-height: 48px; max-width: min(560px, 92vw); padding: 6px 8px 6px 20px; border-radius: 24px; background: var(--inverse-surface); color: var(--surface); font-weight: 650; box-shadow: var(--shadow); pointer-events: auto; }
  .toast span { padding-right: 12px; }
  button { height: 36px; padding: 0 14px; border-radius: 18px; color: var(--inverse-primary); flex: none; }
  @media (max-width: 899px) { .toasts { bottom: 104px; } .up { bottom: 178px; } }
</style>
