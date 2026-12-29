<script lang="ts">
  import { foldText } from '@tend/core'
  import { look, projectHue } from '../../lib/look.svelte'
  import { store } from '../../lib/store.svelte'
  import { focusNow } from '../../lib/touch'
  import Icon from '../Icon.svelte'
  import MenuItem from '../MenuItem.svelte'

  let { value, onpick }: { value: string | undefined; onpick: (id: string | undefined) => void } = $props()
  let q = $state('')
  const list = $derived(look.activeProjects.filter((p) => foldText(p.value.name).includes(foldText(q))))
  const fresh = $derived(q.trim() && !look.activeProjects.some((p) => foldText(p.value.name) === foldText(q.trim())))
  function enter() { if (list.length && q) onpick(list[0].id); else if (fresh) create() }
  const create = () => { let id = ''; store.act('', () => { id = store.ensureProject(q.trim()) }); onpick(id) }
</script>

<div class="pj">
  <label><Icon name="search" size={20} /><input bind:value={q} placeholder="Znajdź albo nazwij nowy" onkeydown={(e) => e.key === 'Enter' && enter()} {@attach focusNow} /></label>
  <MenuItem icon="inbox" label="Bez projektu" on={!value} onclick={() => onpick(undefined)} />
  {#each list as p (p.id)}<MenuItem icon="folder" label={p.value.name} on={p.id === value} onclick={() => onpick(p.id)} style="--text2:var(--h-{projectHue(p)})" />{/each}
  {#if fresh}<MenuItem icon="add" label="Utwórz „{q.trim()}”" onclick={create} />{/if}
</div>

<style>
  .pj { width: 280px; }
  label { display: flex; align-items: center; gap: 10px; height: 44px; padding: 0 14px; margin-bottom: 6px; border-radius: 22px; background: var(--card); color: var(--text2); }
  input { flex: 1; color: var(--text); }
</style>
