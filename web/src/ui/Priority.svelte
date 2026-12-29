<script lang="ts">
  import { priorityHue, hue } from '../lib/theme'
  import Icon from './Icon.svelte'
  let { value, onpick }: { value: number | undefined; onpick: (p: number | undefined) => void } = $props()
  const now = $derived(value && value < 4 ? value : 4)
  const names = ['Najpierw', 'Zaraz potem', 'Gdy będzie chwila', 'Bez priorytetu']
</script>

<div class="pr" role="radiogroup" aria-label="Priorytet">
  {#each [1, 2, 3, 4] as p (p)}
    <button type="button" role="radio" aria-checked={p === now} class={['tap t-chip', { on: p === now }]} style={p < 4 ? hue(priorityHue(p)) : ''} data-tip={names[p - 1]} data-key={p} onclick={() => onpick(p === 4 ? undefined : p)}>
      <Icon name="flag" size={20} fill={p < 4 || p === now} />{p < 4 ? `P${p}` : 'Brak'}
    </button>
  {/each}
</div>

<style>
  .pr { display: flex; gap: 3px; }
  button { flex: 1; height: 46px; display: flex; align-items: center; justify-content: center; gap: 6px; border-radius: 10px; background: var(--card); color: var(--c); transition: flex-grow var(--fast), border-radius var(--fast), background-color var(--fx), color var(--fx); }
  button:last-child { color: var(--text2); }
  button:first-child { border-radius: 23px 10px 10px 23px; }
  button:last-child { border-radius: 10px 23px 23px 10px; }
  /* As in Material's button group, the pressed one swells and its neighbours give way. */
  button:active { flex-grow: 1.35; }
  button.on { background: var(--c); color: var(--c-on); border-radius: 23px; flex-grow: 1.2; }
  button.on:last-child { background: var(--secondary-container); color: var(--on-secondary-container); }
</style>
