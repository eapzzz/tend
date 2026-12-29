<script lang="ts">
  import { paletteKey } from '@tend/core'
  import { hue, hues } from '../lib/theme'
  import Icon from './Icon.svelte'
  /** The palette as a row of dots; the chosen one turns into a cookie. */
  let { value, onpick, size = 38 }: { value: string | null | undefined; onpick: (key: string, e: MouseEvent) => void; size?: number } = $props()
  const key = $derived(paletteKey(value))
</script>

<div class="hues" style="--b:{size}px" role="radiogroup" aria-label="Kolor">
  {#each hues as h (h.key)}
    <button type="button" role="radio" aria-checked={h.key === key} class={{ on: h.key === key }} style={hue(h.key)} aria-label={h.label} data-tip={h.label} onclick={(e) => onpick(h.key, e)}><Icon name="check" size={Math.round(size / 2)} weight={700} /></button>
  {/each}
</div>

<style>
  .hues { display: flex; justify-content: space-between; gap: 4px; }
  button { width: var(--b); height: var(--b); display: grid; place-items: center; background: var(--c); color: transparent; clip-path: var(--s-circle); transition: clip-path var(--spatial), transform var(--fast), color var(--fx); }
  button:hover { transform: scale(1.14); }
  button:active { transform: scale(0.9); }
  .on { clip-path: var(--s-cookie6); color: var(--c-on); transform: rotate(30deg) scale(1.08); }
  .on:hover { transform: rotate(60deg) scale(1.14); }
  .on :global(.icon) { transform: rotate(-30deg); }
</style>
