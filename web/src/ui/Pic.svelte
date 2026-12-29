<script lang="ts">
  import type { Snippet } from 'svelte'
  /** The first of [srcs] that loads, faded in; until then, and if none does, what is inside. */
  let { srcs, fit = 'cover', children }: { srcs: string[]; fit?: 'cover' | 'contain'; children?: Snippet } = $props()
  let at = $state(0), ready = $state(false)
  const src = $derived(srcs[at])
  $effect(() => { void srcs.join(); at = 0; ready = false })
</script>

{#if !ready}{@render children?.()}{/if}
{#if src}<img {src} alt="" loading="lazy" decoding="async" referrerpolicy="no-referrer" draggable="false" class={{ ready }} style:object-fit={fit} onload={() => (ready = true)} onerror={() => { ready = false; at++ }} />{/if}

<style>
  img { position: absolute; inset: 0; width: 100%; height: 100%; opacity: 0; transform: scale(1.04); transition: opacity var(--fxslow), transform var(--slow); }
  .ready { opacity: 1; transform: none; }
</style>
