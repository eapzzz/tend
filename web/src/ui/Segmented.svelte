<script lang="ts" generics="T extends string | number">
  import { mark } from '../lib/mark.svelte'
  import Icon from './Icon.svelte'

  /** Material's connected button group: the chosen one swells into a capsule and the mark glides to it. */
  let { options, value, onpick, label, full = false, small = false }: {
    options: { value: T; label: string; icon?: string; key?: string; tip?: string }[]
    value: T | undefined
    onpick: (v: T) => void
    label: string
    full?: boolean
    small?: boolean
  } = $props()

  const at = $derived(options.findIndex((o) => o.value === value))
  let els: HTMLElement[] = $state([])
</script>

<div class={['seg', { full, small }]} role="radiogroup" aria-label={label}>
  <span class="mark" {@attach mark(() => els[at], () => true)}></span>
  {#each options as o, i (o.value)}
    <button bind:this={els[i]} type="button" role="radio" aria-checked={o.value === value} class={['tap t-chip', { on: o.value === value }]} data-tip={o.tip} data-key={o.key} onclick={() => onpick(o.value)}>
      {#if o.icon}<Icon name={o.icon} size={20} fill={o.value === value} />{/if}{o.label}
    </button>
  {/each}
</div>

<style>
  .seg { position: relative; display: inline-flex; padding: 4px; gap: 2px; border-radius: 999px; background: var(--card); isolation: isolate; }
  .full { display: flex; }
  .full button { flex: 1; }
  button { height: 36px; padding: 0 16px; border-radius: 999px; display: inline-flex; gap: 6px; align-items: center; justify-content: center; color: var(--text2); white-space: nowrap; transition: color var(--fx), padding var(--fast); }
  .small button { height: 32px; padding: 0 12px; font-size: 13px; }
  @media (max-width: 480px) { button { padding: 0 11px; } }
  .on { color: var(--on-primary); }
  .mark { position: absolute; z-index: -1; left: 0; top: 4px; bottom: 4px; border-radius: 999px; background: var(--primary); opacity: 0; scale: 0.6; transition: opacity var(--fx), scale var(--fast); }
  .mark:global(.on) { opacity: 1; scale: 1; }
</style>
