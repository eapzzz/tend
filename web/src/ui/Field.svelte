<script lang="ts">
  import type { Snippet } from 'svelte'
  import Icon from './Icon.svelte'
  /** A line of text in a form, with its name above it. */
  let { value = $bindable(), label, placeholder = '', icon, first = false, rows, mode, end, onenter, oninput }: {
    value: string; label?: string; placeholder?: string; icon?: string; first?: boolean; rows?: number; mode?: 'decimal' | 'url' | 'search'; end?: Snippet; onenter?: () => void; oninput?: () => void
  } = $props()
</script>

<label class="field">
  {#if label}<span class="t-small">{label}</span>{/if}
  <span class="box">
    {#if icon}<Icon name={icon} size={21} />{/if}
    {#if rows}<textarea bind:value {rows} {placeholder} data-focus={first || undefined} {oninput}></textarea>
    {:else}<input bind:value {placeholder} inputmode={mode} data-focus={first || undefined} {oninput} onkeydown={(e) => { if (e.key === 'Enter' && onenter) { e.preventDefault(); onenter() } }} autocomplete="off" />{/if}
    {@render end?.()}
  </span>
</label>

<style>
  .field { display: block; }
  .t-small { display: block; padding: 0 6px 6px; font-weight: 700; }
  .box { display: flex; align-items: center; gap: 12px; min-height: 52px; padding: 6px 8px 6px 18px; border-radius: 18px; background: var(--card); color: var(--text2); cursor: text; box-shadow: inset 0 0 0 2px transparent; transition: box-shadow var(--fx), border-radius var(--fast); }
  .box:focus-within { box-shadow: inset 0 0 0 2px var(--c); border-radius: 26px; }
  input, textarea { flex: 1; color: var(--text); font-size: 16px; font-weight: 600; }
  textarea { padding: 8px 0; line-height: 1.45; }
</style>
