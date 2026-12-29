<script lang="ts">
  import type { Snippet } from 'svelte'
  import Icon from './Icon.svelte'
  let { icon, label, hint, on = false, danger = false, onclick, end, style }: { icon?: string; label: string; hint?: string; on?: boolean; danger?: boolean; onclick: () => void; end?: Snippet; style?: string } = $props()
</script>

<button type="button" class={['tap item', { on, danger }]} {onclick} {style}>
  {#if icon}<Icon name={icon} size={22} fill={on} />{/if}
  <span class="t-row cut">{label}</span>
  {#if hint}<span class="t-small">{hint}</span>{/if}
  {@render end?.()}
</button>

<style>
  .item { display: flex; align-items: center; gap: 12px; width: 100%; min-height: 44px; padding: 6px 14px; border-radius: 12px; transition: border-radius var(--fast), background-color var(--fx); }
  .item :global(.icon) { color: var(--text2); }
  .cut { flex: 1; font-weight: 650; }
  .item:hover { border-radius: 18px; }
  .on { background: var(--secondary-container); color: var(--on-secondary-container); border-radius: 18px; }
  .on :global(.icon) { color: inherit; }
  .danger, .danger :global(.icon) { color: var(--error); }
</style>
