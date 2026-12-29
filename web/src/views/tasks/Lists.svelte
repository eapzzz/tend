<script lang="ts">
  import { untrack } from 'svelte'
  import { flip } from 'svelte/animate'
  import { drag, spot } from '../../lib/drag.svelte'
  import { look, projectHue } from '../../lib/look.svelte'
  import { flipOpts, fold, pop } from '../../lib/motion'
  import { store } from '../../lib/store.svelte'
  import { hue } from '../../lib/theme'
  import { ui, type ListId } from '../../lib/ui.svelte'
  import Icon from '../../ui/Icon.svelte'
  import IconButton from '../../ui/IconButton.svelte'
  import Rolling from '../../ui/Rolling.svelte'
  import { dropOn, smart } from './sections'

  /** Every way to look at the tasks. Each of them also takes tasks dropped on it. */
  const projects = $derived(look.activeProjects)
  const archived = $derived(store.projects.filter((p) => p.value.archived))
  let showOld = $state(false)
  let over: ListId | null = $state(null)

  // The mark glides from one list to another, its leading edge first.
  let box: HTMLElement | undefined = $state()
  let mark = $state({ top: 0, bottom: 0, on: false })
  let down = $state(true)
  let ready = $state(false)
  function measure() {
    const el = box?.querySelector<HTMLElement>('.item.on')
    if (!box || !el) { mark = { ...mark, on: false }; return }
    let top = 0
    for (let n: HTMLElement | null = el; n && n !== box; n = n.offsetParent as HTMLElement | null) top += n.offsetTop
    down = top >= mark.top
    mark = { top, bottom: box.scrollHeight - top - el.offsetHeight, on: true }
  }
  // On a narrow window the lists are one long row, and the open one may stand outside of it.
  $effect(() => { void ui.list; if (ui.narrow) box?.querySelector('.on')?.scrollIntoView({ inline: 'center', block: 'nearest', behavior: untrack(() => ready) ? 'smooth' : 'instant' }) })
  $effect(() => { void ui.list; void projects; void look.tags; void showOld; untrack(measure) })
  $effect(() => { const ro = new ResizeObserver(measure); if (box) for (const c of box.children) ro.observe(c); const f = requestAnimationFrame(() => (ready = true)); return () => { ro.disconnect(); cancelAnimationFrame(f) } })

  const target = (id: ListId) => spot({
    over: () => { const d = dropOn(id); over = d ? id : null; return d?.hint ?? null },
    leave: () => (over = null),
    drop: (l) => { over = null; dropOn(id)?.run(l) },
  })
  const count = (id: ListId) => look.countOf(id) ?? 0
  /** Share of a project that is behind. */
  function part(id: string) { const open = count(`p:${id}`), done = store.done.filter((e) => e.value.projectId === id).length; return done / Math.max(1, open + done) }
</script>

{#snippet item(id: ListId, label: string, icon: string, colour?: string, ring?: number)}
  <button class={['tap item', { on: ui.list === id, over: over === id, tint: colour }]} style={colour ? hue(colour) : ''} aria-current={ui.list === id ? 'page' : undefined} onclick={() => ui.go('tasks', id)} {@attach target(id)}>
    {#if ring !== undefined}
      <span class="ring" style="--p:{ring}"><i></i></span>
    {:else}<Icon name={icon} size={23} fill={ui.list === id || !!colour} />{/if}
    <span class="t-row cut">{label}</span>
    {#if count(id)}<span class="t-small n"><Rolling n={count(id)} /></span>{/if}
  </button>
{/snippet}

<nav class={['lists scroll', { wanted: drag.on }]} aria-label="Listy zadań">
  <div class="box" bind:this={box}>
    <span class={['mark', { down, ready, on: mark.on }]} style="top:{mark.top}px;bottom:{mark.bottom}px"></span>
    <div class="part">{#each smart as s (s.id)}{@render item(s.id, s.label, s.icon)}{/each}</div>
    <h2 class="t-section">Projekty<IconButton icon="add" label="Nowy projekt" size={32} onclick={(e) => (ui.form = { kind: 'project', id: '', from: (e.currentTarget as HTMLElement) })} /></h2>
    <div class="part">
      {#each projects as p (p.id)}<div animate:flip={flipOpts()} transition:fold>{@render item(`p:${p.id}`, p.value.name, 'folder', projectHue(p), part(p.id))}</div>{/each}
      {#if !projects.length}<p class="t-small">Projekt zbiera zadania na jeden temat. Wpisz #nazwa przy dodawaniu, a powstanie sam.</p>{/if}
    </div>
    {#if look.tags.length}
      <h2 class="t-section">Tagi</h2>
      <div class="tags">{#each look.tags as t (t)}<button class={['tap t-chip tag', { on: ui.list === `t:${t}`, over: over === `t:${t}` }]} onclick={() => ui.go('tasks', `t:${t}`)} {@attach target(`t:${t}`)} transition:pop><Icon name="label" size={17} />{t}</button>{/each}</div>
    {/if}
    {#if archived.length}
      <button class="tap old t-chip" onclick={() => (showOld = !showOld)}><Icon name="archive" size={19} />Archiwum<span class={['turn', { showOld }]}><Icon name="expand_more" size={20} /></span></button>
      {#if showOld}<div class="part" transition:fold>{#each archived as p (p.id)}{@render item(`p:${p.id}`, p.value.name, 'folder', projectHue(p))}{/each}</div>{/if}
    {/if}
  </div>
</nav>

<style>
  .lists { padding: 96px 0 16px 4px; min-height: 0; }
  .box { position: relative; isolation: isolate; display: flex; flex-direction: column; }
  .part { display: flex; flex-direction: column; }
  .item { display: flex; align-items: center; gap: 13px; width: 100%; height: 48px; padding: 0 16px 0 15px; border-radius: 24px; color: var(--text2); transition: color var(--fx), transform var(--fast), background-color var(--fx), border-radius var(--fast); }
  .item .t-row { flex: 1; color: var(--text); transition: color var(--fx); }
  .item :global(.icon) { transition: transform var(--fast), font-variation-settings var(--fx); }
  .item:hover :global(.icon) { transform: scale(1.12); }
  .item.on, .item.on .t-row { color: var(--on-secondary-container); }
  .n { font-weight: 700; color: inherit; opacity: 0.75; }
  .mark { position: absolute; z-index: -1; left: 0; right: 0; border-radius: 24px; background: var(--secondary-container); opacity: 0; }
  .mark.on { opacity: 1; }
  .mark.ready { transition: top var(--fast), bottom var(--spatial), opacity var(--fx); }
  .mark.ready.down { transition: top var(--spatial), bottom var(--fast), opacity var(--fx); }
  .over { background: var(--primary); color: var(--on-primary) !important; transform: scale(1.04); border-radius: 16px; }
  .over .t-row { color: var(--on-primary); }
  .wanted .item:not(.over) { background: var(--pane); }
  .ring { width: 23px; height: 23px; flex: none; display: grid; place-items: center; border-radius: 50%; background: conic-gradient(var(--c) calc(var(--p) * 1turn), var(--c-box) 0); transition: transform var(--fast); }
  .ring i { width: 9px; height: 9px; border-radius: 50%; background: var(--c); box-shadow: 0 0 0 3px var(--bg); transition: box-shadow var(--fx); }
  .on .ring i { box-shadow: 0 0 0 3px var(--secondary-container); }
  .item:hover .ring { transform: scale(1.15) rotate(40deg); }
  h2 { display: flex; align-items: center; justify-content: space-between; min-height: 36px; padding: 18px 8px 4px 16px; color: var(--text2); }
  p { padding: 2px 16px 8px; }
  .tags { display: flex; flex-wrap: wrap; gap: 6px; padding: 4px 8px 8px 12px; }
  .tag { display: flex; align-items: center; gap: 6px; height: 34px; padding: 0 13px 0 10px; border-radius: 10px; background: var(--card); color: var(--text); transition: border-radius var(--fast), background-color var(--fx); }
  .tag.on { border-radius: 17px; background: var(--secondary-container); color: var(--on-secondary-container); }
  .old { display: flex; align-items: center; gap: 10px; height: 42px; margin-top: 14px; padding: 0 16px; border-radius: 21px; color: var(--text2); }
  .turn { display: grid; transition: transform var(--fast); }
  .turn.showOld { transform: rotate(180deg); }
  @media (max-width: 899px) {
    .lists { padding: 2px 16px 12px; overflow: auto hidden; scrollbar-width: none; }
    .box, .part { flex-direction: row; gap: 6px; align-items: center; }
    h2, .old, .mark, p { display: none; }
    .item { width: auto; height: 42px; flex: none; background: var(--card); border-radius: 14px; }
    .item.on { background: var(--primary); color: var(--on-primary); border-radius: 21px; }
    .item.on .t-row { color: inherit; }
    .tags { flex-wrap: nowrap; padding: 0; }
    .tag { height: 42px; white-space: nowrap; }
  }
</style>
