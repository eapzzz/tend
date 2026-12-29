<script lang="ts">
  import type { Snippet } from 'svelte'
  import Icon from './Icon.svelte'
  /** A line of a segmented group that opens something. */
  let { icon, label, value, tint, quiet = false, onclick, end, el = $bindable(), sub }: { icon?: string; label: string; value?: string; tint?: string; quiet?: boolean; onclick?: (e: MouseEvent) => void; end?: Snippet; el?: HTMLElement; sub?: string } = $props()
</script>

<svelte:element this={onclick ? 'button' : 'div'} bind:this={el} role={onclick ? 'button' : undefined} type={onclick ? 'button' : undefined} class={['row', { tap: onclick, quiet }]} {onclick}>
  {#if icon}<span class="ic" style:color={tint}><Icon name={icon} size={23} fill={!!tint} /></span>{/if}
  <span class="mid"><span class="t-row cut">{label}</span>{#if sub}<span class="t-small">{sub}</span>{/if}</span>
  {#if value}<span class="t-meta cut v num">{value}</span>{/if}
  {@render end?.()}
</svelte:element>

<style>
  .row { display: flex; align-items: center; gap: 14px; width: 100%; min-height: 54px; padding: 9px 16px; background: var(--card); }
  .ic { color: var(--primary); display: grid; transition: transform var(--fast); }
  .row:hover .ic { transform: scale(1.12); }
  .quiet .ic, .quiet .t-row { color: var(--text2); }
  .quiet .t-row { font-weight: 600; }
  .mid { flex: 1; min-width: 0; display: flex; flex-direction: column; }
  .v { max-width: 50%; flex: none; }
</style>
