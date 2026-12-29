<script lang="ts">
  import { priceCoverage } from '@tend/core'
  import { flip } from 'svelte/animate'
  import { look } from '../../lib/look.svelte'
  import { flipOpts, pop } from '../../lib/motion'
  import { sync } from '../../lib/session.svelte'
  import { store } from '../../lib/store.svelte'
  import { hue } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Icon from '../../ui/Icon.svelte'

  /** Quiet reminders: a rhythm past its usual time, a wish that is affordable now. */
  const affordable = $derived(store.wishes.filter(({ value: w }) => !w.purchasedAt && (sync.balance?.currency ?? w.currency ?? 'PLN') === (w.currency ?? 'PLN') && priceCoverage(w.priceMinor, sync.balance?.balanceMinor)?.shortfall === 0))
  const blips = $derived([
    ...look.dueRhythms.map((r) => ({ id: `r-${r.entry.id}`, icon: 'autorenew', hue: r.entry.value.hue, text: r.entry.value.name, go: () => ui.go('rhythms') })),
    ...affordable.slice(0, 3).map((w) => ({ id: `w-${w.id}`, icon: 'shopping_bag', hue: w.value.hue ?? 'leaf', text: w.value.title, go: () => ui.go('shop') })),
  ])
</script>

{#if blips.length}
  <div class="radar">
    {#each blips as b (b.id)}
      <button class="tap t-chip" style={hue(b.hue)} onclick={b.go} animate:flip={flipOpts()} transition:pop><span><Icon name={b.icon} size={19} fill /></span><span class="cut">{b.text}</span></button>
    {/each}
  </div>
{/if}

<style>
  .radar { display: flex; flex-wrap: wrap; gap: 8px; padding-top: 16px; }
  button { display: flex; align-items: center; gap: 9px; height: 42px; max-width: 100%; padding: 0 15px 0 4px; border-radius: 21px; box-shadow: inset 0 0 0 1.5px color-mix(in srgb, var(--c) 65%, transparent); transition: border-radius var(--fast), background-color var(--fx); }
  button:hover { border-radius: 14px; }
  button > span:first-child { width: 34px; height: 34px; display: grid; place-items: center; border-radius: 50%; background: var(--c); color: var(--c-on); flex: none; transition: border-radius var(--fast), transform var(--spatial); }
  button:hover > span:first-child { border-radius: 11px; transform: rotate(90deg); }
</style>
