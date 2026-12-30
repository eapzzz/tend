<script lang="ts">
  import { untrack } from 'svelte'
  import { fade } from 'svelte/transition'
  import { clock } from '../../lib/clock.svelte'
  import { cap, long } from '../../lib/dates'
  import { drag, spot } from '../../lib/drag.svelte'
  import { look, plural, projectHue } from '../../lib/look.svelte'
  import { fold, reduced, spring } from '../../lib/motion'
  import { store } from '../../lib/store.svelte'
  import { hue } from '../../lib/theme'
  import { ui, type ListId } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import Empty from '../../ui/Empty.svelte'
  import Icon from '../../ui/Icon.svelte'
  import IconButton from '../../ui/IconButton.svelte'
  import Rolling from '../../ui/Rolling.svelte'
  import TaskRow from '../../ui/TaskRow.svelte'
  import WavyRing from '../../ui/WavyRing.svelte'
  import Head from '../Head.svelte'
  import AddLine from './AddLine.svelte'
  import Lists from './Lists.svelte'
  import SectionView from './Section.svelte'
  import { doneOf, dropOn, sections, smart } from './sections'

  const id = $derived(ui.list)
  const project = $derived(id.startsWith('p:') ? store.get('project', id.slice(2)) : undefined)
  $effect(() => { if (id.startsWith('p:') && !project) ui.go('tasks', 'today') })
  const title = $derived(project?.value.name ?? (id.startsWith('t:') ? id.slice(2) : smart.find((s) => s.id === id)?.label ?? 'Dziś'))
  const list = $derived(sections(id))
  const shown = $derived(list.filter((s) => s.list.length || s.exams?.length))
  const total = $derived(shown.reduce((n, s) => n + s.list.length, 0))
  const done = $derived(doneOf(id))
  const over = $derived.by(() => {
    if (project) return project.value.archived ? 'Projekt w archiwum' : 'Projekt'
    if (id.startsWith('t:')) return 'Tag'
    return { today: cap(long(clock.today)), inbox: 'Pomysły i sprawy bez dnia', important: 'Z priorytetem albo bliskim terminem', upcoming: 'Plany, terminy i sprawdziany', all: `${total} ${plural(total, 'otwarte zadanie', 'otwarte zadania', 'otwartych zadań')}`, done: 'To już za tobą' }[id as 'today']
  })
  const empty = $derived.by(() => {
    if (project) return done.length ? { icon: 'celebration', title: 'Wszystko zrobione', text: 'Ten projekt nie ma już otwartych zadań.', shape: 'sunny' as const } : { icon: 'folder', title: 'Pusty projekt', text: 'Dodaj pierwsze zadanie u góry albo przeciągnij je tu z innej listy.', shape: 'cookie6' as const }
    return {
      today: look.doneToday.length ? { icon: 'celebration', title: 'Wszystko zrobione', text: 'Reszta dnia jest twoja.', shape: 'sunny' as const } : { icon: 'wb_twilight', title: 'Nic na dziś', text: 'Wpisz coś u góry albo zajrzyj do Inboxu po pomysł.', shape: 'cookie12' as const },
      inbox: { icon: 'inbox', title: 'Pusto w Inboxie', text: 'Wpadło ci coś do głowy? N, kilka słów, Enter. Resztę ustalisz później.', shape: 'cookie7' as const },
      important: { icon: 'flag', title: 'Nic nie krzyczy', text: 'Priorytet nadasz klawiszem 1, 2 lub 3 albo wpisując p1.', shape: 'clover' as const },
      upcoming: { icon: 'event', title: 'Czysty horyzont', text: 'Tu zobaczysz plany i terminy z najbliższych tygodni.', shape: 'clover8' as const },
      done: { icon: 'task_alt', title: 'Jeszcze nic', text: 'Każde skończone zadanie trafi tutaj.', shape: 'cookie9' as const },
    }[id as 'today'] ?? { icon: 'checklist', title: 'Nic tu nie ma', text: 'Dodaj zadanie u góry.', shape: 'cookie9' as const }
  })

  let width = $state(0)
  const cols = $derived(width >= 940 && shown.length > 1 ? 2 : 1)
  const columns = $derived.by(() => {
    if (cols === 1) return [shown]
    const out: (typeof shown)[] = [[], []]
    // Each section keeps its column while others come and go.
    list.forEach((s, i) => { if (shown.includes(s)) out[s.col ?? i % 2].push(s) })
    return out[0].length && out[1].length ? out : [shown]
  })
  const single = $derived(columns.length === 1)
  let showDone = $state(false)
  $effect(() => { void id; untrack(() => { showDone = false }) })

  const adds = $derived(id !== 'done' && !project?.value.archived)
  const at = (l: ListId) => { const i = smart.findIndex((s) => s.id === l); return i < 0 ? 10 + store.projects.findIndex((p) => `p:${p.id}` === l) : i }
  let last = untrack(() => id)
  let dir = $state(1)
  $effect.pre(() => { if (id !== last) { dir = Math.sign(at(id) - at(last)) || 1; last = id } })
  function slide(_: Element) {
    const { duration, easing } = spring('spatial')
    return { delay: reduced() ? 0 : 30, duration, easing, css: (t: number, u: number) => `transform: translateY(${dir * 46 * u}px); opacity: ${Math.max(0, Math.min(1, t * 1.5))}` }
  }

  let hot = $state(false)
  const part = $derived(done.length / Math.max(1, done.length + total))
  const edit = (e: MouseEvent) => (ui.form = { kind: 'project', id: project!.id, from: (e.currentTarget as HTMLElement) })
</script>

<div class="hub">
  <Lists />
  <section class="mid" style={project ? hue(projectHue(project)) : ''}>
    <Head {over} {title} {dir} near={id === 'today'}>
      {#if project}
        <span class="prog" data-tip="Zrobione {done.length} z {done.length + total}"><WavyRing size={52} stroke={5} amp={1.6} waves={9} {part} live={part > 0 && part < 1}><b class="t-small num">{Math.round(part * 100)}</b></WavyRing></span>
        <IconButton icon="edit_note" label="Edytuj projekt" kind="tonal" size={44} onclick={edit} />
      {/if}
    </Head>
    <div class={['sheet', { hot: hot && drag.on, tinted: project }]} bind:clientWidth={width} {@attach spot({ over: () => { const d = dropOn(id); hot = !!d; return d?.hint ?? null }, leave: () => (hot = false), drop: (l) => { hot = false; dropOn(id)?.run(l) } })}>
      {#key id}
        <div class="page scroll" in:slide out:fade={{ duration: 80 }}>
          <div class={['in', { single }]}>
            {#if adds}<AddLine base={ui.here()} />{/if}
            {#if !shown.length}<Empty {...empty}>{#if id === 'today' && look.inbox.length}<Button icon="inbox" onclick={() => ui.go('tasks', 'inbox')}>Inbox, {look.inbox.length}</Button>{/if}</Empty>{/if}
            <div class="cols">
              {#each columns as col, c (c)}<div class="col">{#each col as s, i (s.key)}<SectionView {s} delay={i * columns.length + c} />{/each}</div>{/each}
            </div>
            {#if done.length && id !== 'done'}
              <button class="tap done t-section" aria-expanded={showDone} onclick={() => (showDone = !showDone)}><Icon name="task_alt" size={21} fill={showDone} />Zrobione <span class="n"><Rolling n={done.length} /></span><span class={['turn', { showDone }]}><Icon name="expand_more" size={22} /></span></button>
              {#if showDone}<div class="group old" transition:fold>{#each done as e (e.id)}<div transition:fold><TaskRow {e} project={!project} /></div>{/each}</div>{/if}
            {/if}
          </div>
        </div>
      {/key}
    </div>
  </section>
</div>

<style>
  .hub { height: 100%; display: grid; grid-template-columns: 244px minmax(0, 1fr); gap: 12px; }
  .mid { display: flex; flex-direction: column; min-width: 0; min-height: 0; }
  .prog { display: grid; }
  .prog b { font-weight: 800; color: var(--c); }
  .sheet { flex: 1; min-height: 0; display: grid; background: var(--pane); border-radius: var(--r-xl); overflow: hidden; transition: background-color var(--fxslow), box-shadow var(--fx); }
  .tinted { background: color-mix(in srgb, var(--c-box) 22%, var(--pane)); }
  .hot { box-shadow: inset 0 0 0 3px var(--primary); }
  .page { grid-area: 1 / 1; min-width: 0; min-height: 0; padding: 20px 10px 40px 20px; }
  .in.single { max-width: 860px; margin: 0 auto; }
  .cols { display: flex; gap: 20px; align-items: flex-start; }
  .col { flex: 1; min-width: 0; }
  .done { display: inline-flex; align-items: center; gap: 9px; height: 44px; padding: 0 14px; border-radius: 22px; color: var(--text2); }
  .n { color: var(--text3); }
  .turn { display: grid; transition: transform var(--fast); }
  .turn.showDone { transform: rotate(180deg); }
  .old { padding-top: 6px; opacity: 0.85; }
  @media (max-width: 899px) { .hub { grid-template-columns: minmax(0, 1fr); grid-template-rows: auto minmax(0, 1fr); gap: 0; } .hub > :global(.lists) { grid-row: 1; padding-top: 14px; } .page { padding: 14px 14px 120px; } .sheet { border-radius: var(--r-xl) var(--r-xl) 0 0; } }
</style>
