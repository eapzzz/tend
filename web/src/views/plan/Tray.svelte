<script lang="ts">
  import { flip } from 'svelte/animate'
  import { place } from '../../lib/actions'
  import { clock } from '../../lib/clock.svelte'
  import { drag, spot } from '../../lib/drag.svelte'
  import { look, projectHue } from '../../lib/look.svelte'
  import { flipOpts, fold, pop, settle } from '../../lib/motion'
  import { ui } from '../../lib/ui.svelte'
  import Chip from '../../ui/Chip.svelte'
  import Icon from '../../ui/Icon.svelte'
  import Rolling from '../../ui/Rolling.svelte'
  import TaskRow from '../../ui/TaskRow.svelte'

  /** What has no place yet, ready to be dragged onto a day. */
  let { inset = false }: { inset?: boolean } = $props()
  let only: string = $state('')
  let over = $state(false)
  const all = $derived(look.open.filter(({ value: t }) => !t.seriesId && (!t.plannedDate || t.plannedDate < clock.today)))
  const projects = $derived(look.activeProjects.filter((p) => all.some((e) => e.value.projectId === p.id)))
  const list = $derived(only === '' ? all : only === 'inbox' ? all.filter((e) => !e.value.projectId && !e.value.plannedDate) : only === 'late' ? all.filter((e) => e.value.plannedDate) : all.filter((e) => e.value.projectId === only))
  $effect(() => { if (only && !list.length) only = '' })
  const flick = (k: string) => { only = only === k ? '' : k }
</script>

<section class={['tray', { over, inset, wanted: drag.on }]} {@attach spot({ over: () => { over = true; return 'Bez dnia' }, leave: () => (over = false), drop: (l) => { over = false; place(l, undefined) } })}>
  <button class="tap head" aria-expanded={ui.local.tray} data-tip={ui.local.tray ? 'Zwiń' : 'Rozwiń'} data-key="[" onclick={() => ui.set('tray', !ui.local.tray)}>
    <span class="t-section">Do ułożenia</span><span class="n t-section"><Rolling n={all.length} /></span>
    <span class={['turn', { open: ui.local.tray }]}><Icon name="expand_more" size={22} /></span>
  </button>
  {#if ui.local.tray}
    <div transition:fold>
      {#if all.length}
        <div class="chips">
          {#if all.some((e) => e.value.plannedDate)}<Chip small label="Z wcześniej" on={only === 'late'} onclick={() => flick('late')} />{/if}
          <Chip small label="Inbox" on={only === 'inbox'} onclick={() => flick('inbox')} />
          {#each projects as p (p.id)}<span animate:flip={flipOpts()} transition:pop><Chip small label={p.value.name} hue={projectHue(p)} on={only === p.id} onclick={() => flick(p.id)} /></span>{/each}
        </div>
        <div class="group">{#each list.slice(0, 40) as e (e.id)}<div class="folds" animate:settle transition:fold><TaskRow {e} slim project={!only || only === 'late'} /></div>{/each}</div>
      {:else}<p class="t-meta">Wszystko ma swoje miejsce.</p>{/if}
    </div>
  {/if}
</section>

<style>
  .tray { border-radius: 26px; transition: background-color var(--fx), box-shadow var(--fx); }
  .wanted { box-shadow: 0 0 0 2px var(--outline-variant); }
  .over { background: var(--primary-container); box-shadow: 0 0 0 6px var(--primary-container); }
  .head { display: flex; align-items: center; gap: 7px; width: 100%; height: 44px; padding: 0 10px 0 12px; border-radius: 22px; color: var(--primary); }
  .n { color: var(--text3); }
  .turn { margin-left: auto; display: grid; color: var(--text2); transition: transform var(--fast); }
  .turn.open { transform: rotate(180deg); }
  .chips { display: flex; flex-wrap: wrap; gap: 6px; padding: 4px 4px 10px; }
  p { padding: 4px 12px 14px; }
</style>
