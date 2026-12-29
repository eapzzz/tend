<script lang="ts">
  import { iconList, iconSearch, paletteKey } from '@tend/core'
  import { guess } from '../../lib/look.svelte'
  import { store } from '../../lib/store.svelte'
  import { hue } from '../../lib/theme'
  import Hues from '../Hues.svelte'
  import Icon from '../Icon.svelte'

  /** Colour and symbol together, because you judge them together. */
  let { color, icon, title = '', icons = true, onchange }: { color: string | undefined; icon?: string; title?: string; icons?: boolean; onchange: (c: { color?: string; icon?: string }) => void } = $props()
  let q = $state('')
  const all = iconList()
  const cats = [...new Set(all.map((i) => i.category))]
  const hits = $derived(q.trim() ? iconSearch(q).slice(0, 48) : [])
  const ideas = $derived([...new Set([guess(title), ...title.split(/\s+/).filter((w) => w.length > 2).flatMap((w) => iconSearch(w))].filter((x): x is string => !!x))].slice(0, 7))
  const recent = [...new Set(store.allTasks.flatMap((t) => t.value.icon ?? []))].slice(0, 7)
  const key = $derived(paletteKey(color))
</script>

{#snippet grid(names: string[])}
  <div class="grid">
    {#each names as n (n)}<button type="button" class={['tap', { on: n === icon }]} aria-label={n} onclick={() => onchange({ color, icon: n === icon ? undefined : n })}><span class="bg"></span><Icon name={n} size={25} fill={n === icon} /></button>{/each}
  </div>
{/snippet}

<div class="st" style={hue(color)}>
  <Hues value={color} onpick={(k) => onchange({ color: k === key ? undefined : k, icon })} />
  {#if icons}
    <label><Icon name="search" size={20} /><input bind:value={q} placeholder="Szukaj ikony, np. pies" /></label>
    <div class="list scroll">
      {#if q.trim()}{#if hits.length}{@render grid(hits)}{:else}<p class="t-meta">Nic takiego nie mam.</p>{/if}
      {:else}
        {#if ideas.length}<h3 class="t-small">Pasuje do nazwy</h3>{@render grid(ideas)}{/if}
        {#if recent.length}<h3 class="t-small">Ostatnio używane</h3>{@render grid(recent)}{/if}
        {#each cats as c (c)}<h3 class="t-small">{c}</h3>{@render grid(all.filter((i) => i.category === c).map((i) => i.name))}{/each}
      {/if}
    </div>
  {/if}
</div>

<style>
  .st { width: 332px; padding: 4px; }
  label { display: flex; align-items: center; gap: 10px; height: 44px; padding: 0 14px; margin-top: 14px; border-radius: 22px; background: var(--card); color: var(--text2); }
  input { flex: 1; color: var(--text); }
  .list { height: 268px; margin-top: 6px; }
  h3 { padding: 10px 6px 4px; font-weight: 700; }
  .grid { display: grid; grid-template-columns: repeat(7, 1fr); }
  .grid button { height: 46px; display: grid; place-items: center; border-radius: 23px; }
  .grid button > :global(*) { grid-area: 1 / 1; position: relative; }
  .grid button :global(.icon) { transition: transform var(--fast), font-variation-settings var(--fx); }
  .grid button:hover :global(.icon) { transform: scale(1.2); }
  .bg { width: 42px; height: 42px; background: var(--c); clip-path: var(--s-circle); transform: scale(0); transition: transform var(--fast), clip-path var(--spatial); }
  .on .bg { transform: none; clip-path: var(--s-cookie9); }
  .grid .on { color: var(--c-on); }
  p { padding: 20px 8px; }
</style>
