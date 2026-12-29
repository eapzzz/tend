<script lang="ts">
  import { look } from '../../lib/look.svelte'
  import { focusNow } from '../../lib/touch'
  import Chip from '../Chip.svelte'
  import Icon from '../Icon.svelte'
  let { value, onchange }: { value: string[]; onchange: (tags: string[]) => void } = $props()
  let q = $state('')
  const all = $derived([...new Set([...value, ...look.tags])])
  const flip = (t: string) => onchange(value.includes(t) ? value.filter((x) => x !== t) : [...value, t])
  function add() { const t = q.trim().replace(/^[@#]/, '').toLowerCase(); if (t && !value.includes(t)) onchange([...value, t]); q = '' }
</script>

<div class="tg">
  <label><Icon name="label" size={20} /><input bind:value={q} placeholder="Nowy tag i Enter" onkeydown={(e) => e.key === 'Enter' && add()} {@attach focusNow} /></label>
  <div class="chips">{#each all as t (t)}<Chip label={t} small check on={value.includes(t)} onclick={() => flip(t)} />{/each}</div>
</div>

<style>
  .tg { width: 280px; }
  label { display: flex; align-items: center; gap: 10px; height: 44px; padding: 0 14px; border-radius: 22px; background: var(--card); color: var(--text2); }
  input { flex: 1; color: var(--text); }
  .chips { display: flex; flex-wrap: wrap; gap: 6px; padding: 10px 4px 4px; }
</style>
