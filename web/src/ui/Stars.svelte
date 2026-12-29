<script lang="ts">
  import Icon from './Icon.svelte'
  /** One to five; pressing the chosen star again takes the rating away. */
  let { value, onpick }: { value: number | undefined; onpick: (n: number | undefined) => void } = $props()
  let over = $state(0)
  const shown = $derived(over || value || 0)
</script>

<div class="stars" role="radiogroup" tabindex="-1" data-quiet aria-label="Ocena" onpointerleave={() => (over = 0)}>
  {#each [1, 2, 3, 4, 5] as n (n)}
    <button type="button" role="radio" aria-checked={value === n} aria-label="{n} z 5" class={{ on: n <= shown, sure: n <= (value ?? 0) }} style="--i:{n}" onpointerenter={() => (over = n)} onclick={() => { onpick(value === n ? undefined : n); over = 0 }}><Icon name="star" size={34} fill={n <= shown} /></button>
  {/each}
</div>

<style>
  .stars { display: flex; width: max-content; }
  button { padding: 5px 4px; color: var(--text3); transition: color var(--fx), transform var(--fast) calc(var(--i) * 18ms); }
  .on { color: var(--h-yellow); transform: scale(1.08); }
  button:hover { transform: scale(1.28) rotate(-10deg); transition-delay: 0ms; }
  button:active { transform: scale(0.85); }
</style>
