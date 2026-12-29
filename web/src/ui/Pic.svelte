<script lang="ts">
  import type { Snippet } from 'svelte'
  /** The first of [srcs] that loads, faded in; until then, and if none does, what is inside. */
  let { srcs, fit = 'cover', children }: { srcs: string[]; fit?: 'cover' | 'contain'; children?: Snippet } = $props()
  let at = $state(0), loaded = $state('')
  // Every edit brings a new list with the same addresses; the picture that is already there has to stay.
  const key = $derived(srcs.join('\n'))
  const src = $derived(srcs[at]), ready = $derived(!!src && loaded === src)
  $effect(() => { void key; at = 0 })
</script>

{#if !ready}{@render children?.()}{/if}
{#if src}<img {src} alt="" loading="lazy" decoding="async" referrerpolicy="no-referrer" draggable="false" class={{ ready }} style:object-fit={fit} onload={() => (loaded = src)} onerror={() => at++} />{/if}

<style>
  img { position: absolute; inset: 0; width: 100%; height: 100%; opacity: 0; transform: scale(1.04); transition: opacity var(--fxslow), transform var(--slow); }
  .ready { opacity: 1; transform: none; }
</style>
