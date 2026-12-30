<script module lang="ts">
  /** A thought typed but not saved comes back the next time quick add opens. */
  let unsent = ''
</script>

<script lang="ts">
  import { foldText, type TokenKind } from '@tend/core'
  import { flip } from 'svelte/animate'
  import { onDestroy, tick } from 'svelte'
  import { clock } from '../lib/clock.svelte'
  import { cap, hhmm, short } from '../lib/dates'
  import { landed, send } from '../lib/fly'
  import { mod } from '../lib/keys'
  import { deadlineLabel, durationLabel, look, plural, projectHue } from '../lib/look.svelte'
  import type { Task } from '../lib/model'
  import { flipOpts, fold, pop } from '../lib/motion'
  import { draftOf, projectNamed, read, saveQuick } from '../lib/quick'
  import { store } from '../lib/store.svelte'
  import { hue, priorityHue } from '../lib/theme'
  import { ui, type Draft } from '../lib/ui.svelte'
  import { repeatLabel } from '../lib/words'
  import Chip from '../ui/Chip.svelte'
  import Dialog from '../ui/Dialog.svelte'
  import Icon from '../ui/Icon.svelte'
  import IconButton from '../ui/IconButton.svelte'
  import PickDate from '../ui/pick/PickDate.svelte'
  import PickProject from '../ui/pick/PickProject.svelte'
  import PickRepeat from '../ui/pick/PickRepeat.svelte'
  import PickTime from '../ui/pick/PickTime.svelte'
  import Popover from '../ui/Popover.svelte'
  import Priority from '../ui/Priority.svelte'
  import QuickField from '../ui/QuickField.svelte'
  import Rolling from '../ui/Rolling.svelte'

  /** The one way to add things: a sentence, Enter. Words it knows turn into properties as you type. */
  let { draft }: { draft: Draft } = $props()
  // svelte-ignore state_referenced_locally
  const start = draft
  const keeps = start.text === undefined && !start.base.plannedTime
  let text = $state(start.text ?? (keeps ? unsent : ''))
  let base: Partial<Task> = $state.raw(start.base)
  let from = $state.raw(start.from)
  let saved = $state(0)
  let field: HTMLTextAreaElement | undefined = $state()

  const today = $derived(clock.today)
  const r = $derived(read(text, today))
  const many = $derived(r.lines.length > 1)
  const parsed = $derived(many ? undefined : r.lines[0]?.parsed)
  /** The whole task as it would be saved now; for a list, what all its lines share. */
  const task: Task = $derived(parsed ? draftOf(r.lines[0].text, parsed, base, today) : { title: '', createdAt: 0, ...base })
  const project = $derived(look.project(task))
  const newProject = $derived(parsed?.project && !projectNamed(parsed.project) ? parsed.project : undefined)
  const due = $derived(task.deadline ? deadlineLabel(task.deadline, today) : null)

  const place = $derived([
    task.plannedDate ? cap(short(task.plannedDate, today)) + (task.plannedTime ? `, ${task.plannedTime}` : '') : '',
    project?.value.name ?? (newProject ? `nowy projekt ${newProject}` : ''),
  ].filter(Boolean).join(', ') || 'Inbox')

  const close = () => { if (keeps) unsent = text; if (ui.quick === start) ui.quick = null }
  onDestroy(() => { if (ui.quick === start) ui.quick = null })

  /** A button beats a typed word: everything recognised moves from the text into the draft first. */
  function choose(kind: TokenKind | null, change: Partial<Task>) {
    if (kind && parsed?.tokens?.some((t) => t.kind === kind)) {
      const { title: _, createdAt: __, ...rest } = task
      const known = r.tokens.filter((t) => t.kind !== 'PROJECT' || !newProject || kind === 'PROJECT').sort((a, b) => b.start - a.start)
      text = known.reduce((s, t) => s.slice(0, t.start) + s.slice(t.end), text).replace(/\s+/g, ' ').trim()
      base = { ...rest, ...change }
    } else base = { ...base, ...change }
  }

  async function submit(stay: boolean, open = false) {
    if (!r.lines.length || (!many && !parsed!.title.trim())) { field?.focus(); return }
    const title = many ? `${r.lines.length} ${plural(r.lines.length, 'zadanie', 'zadania', 'zadań')}` : parsed!.title
    const colours = hue(look.hue(task))
    const at = field!.getBoundingClientRect()
    const ids = saveQuick(r, base, today, stay).map((id) => store.shownAs(id))
    unsent = ''; text = ''
    ids.forEach((id) => ui.arrive(id))
    await tick()
    // A new task shows up where it belongs; when that is off screen, it goes behind its place in the dock.
    const spot = ids.map(landed).find((n) => { const b = n?.getBoundingClientRect(); return b && b.bottom > 0 && b.top < innerHeight })
    const dock = document.querySelector<HTMLElement>(`nav [data-view=${task.plannedDate ? 'plan' : 'tasks'}]`)
    if (stay) {
      saved += ids.length
      base = { plannedDate: base.plannedDate, projectId: base.projectId, priority: start.base.priority, tags: start.base.tags }
      send(title, colours, at, (spot ?? dock)?.getBoundingClientRect() ?? at)
      field?.focus()
      return
    }
    from = spot ?? dock ?? from
    await tick()
    ui.done()
    if (open && ids.length) ui.show(ids[0])
  }

  function key(e: KeyboardEvent) {
    if (e.key !== 'Enter' || e.isComposing) return
    if (e.shiftKey) return
    e.preventDefault()
    submit(e.ctrlKey || e.metaKey)
  }

  // Suggestions: after # projects, otherwise things you have written before.
  const tail = $derived(/(?:^|\s)#([^\s#]*)$/.exec(text)?.[1])
  const projects = $derived(tail === undefined ? [] : look.activeProjects.filter((p) => foldText(p.value.name).includes(foldText(tail)) && foldText(p.value.name) !== foldText(tail)).slice(0, 5))
  const before = $derived.by(() => {
    const q = foldText(parsed?.title.trim() ?? '')
    if (q.length < 2 || tail !== undefined || many) return []
    const seen = new Set([q])
    const out: Task[] = []
    for (const { value: t } of [...store.allTasks].sort((a, b) => b.value.createdAt - a.value.createdAt)) {
      const f = foldText(t.title)
      if (seen.has(f) || !(f.startsWith(q) || f.includes(` ${q}`))) continue
      seen.add(f); out.push(t)
      if (out.length === 3) break
    }
    return out
  })
  function again(t: Task) {
    const rest = r.tokens.map((x) => text.slice(x.start, x.end).trim()).join(' ')
    text = `${t.title} ${rest}`.trim() + ' '
    base = { ...base, icon: t.icon, color: t.color, emoji: t.emoji, durationMin: base.durationMin ?? t.durationMin, projectId: base.projectId ?? t.projectId }
    field?.focus()
  }

  /** The hour is only the first good one of its day, so another day brings its own. */
  let follows = false
  type Menu = 'date' | 'time' | 'deadline' | 'priority' | 'project' | 'repeat'
  let menu: Menu | null = $state(null)
  let anchor: HTMLElement | undefined = $state()
  const open = (m: Menu) => (e: Event) => { anchor = e.currentTarget as HTMLElement; menu = menu === m ? null : m }
  const shut = () => { menu = null; field?.focus() }
</script>

<Dialog bare place="high" label="Nowe zadanie" width={660} {from} scrim={false} onclose={close}>
  <div class="quick">
    <div class="top">
      <span class="where" style={hue(look.hue(task))}><Icon name={task.plannedDate ? 'event' : project || newProject ? 'folder' : 'inbox'} size={19} fill />{#key place}<span in:pop={{ from: 0.9, y: 8 }}>{place}</span>{/key}</span>
      {#if saved}<span class="t-chip count" transition:pop><Icon name="check" size={18} weight={700} /><Rolling n={saved} /></span>{/if}
      <IconButton icon="tune" label="Dodaj i otwórz szczegóły" size={38} onclick={() => submit(false, true)} />
      <IconButton icon="close" label="Zamknij" shortcut="Esc" size={38} onclick={close} />
    </div>
    <div class="field scroll">
      <QuickField bind:value={text} bind:el={field} first read={r} label="Nowe zadanie" placeholder={saved ? 'Coś jeszcze?' : 'Co masz w głowie?'} onkeydown={key} />
    </div>
    {#if !text && !saved}
      <p class="hint t-meta" transition:fold>Rozumiem na przykład <span>dentysta <i style="--k:var(--primary)">jutro</i> <i style="--k:var(--tertiary)">17:00</i> <i style="--k:var(--h-red)">p1</i> <i style="--k:var(--h-orange)">do piątku</i> <i style="--k:var(--h-night)">#zdrowie</i></span></p>
    {/if}
    {#if projects.length || before.length}
      <div class="chips" transition:fold>
        {#each projects as p (p.id)}<span animate:flip={flipOpts()} in:pop><Chip small icon="folder" label={p.value.name} hue={projectHue(p)} onclick={() => { text = text.replace(/#[^\s#]*$/, ''); base = { ...base, projectId: p.id }; field?.focus() }} /></span>{/each}
        {#each before as t (t.title)}<span animate:flip={flipOpts()} in:pop><Chip small icon="history" label={t.title} onclick={() => again(t)} /></span>{/each}
      </div>
    {/if}
    {#if many}<p class="t-meta many" transition:fold><Icon name="checklist" size={19} />Każda linijka to osobne zadanie. Dodam {r.lines.length}.</p>{/if}
    <div class="low">
      <div class="props">
        <Chip icon="event" label={task.plannedDate ? cap(short(task.plannedDate, today)) : 'Dzień'} hue={task.plannedDate ? 'deepblue' : null} onclick={open('date')} onclear={task.plannedDate ? () => choose('DATE', { plannedDate: undefined, plannedTime: undefined }) : undefined} />
        <Chip icon="schedule" label={[task.plannedTime, task.durationMin ? durationLabel(task.durationMin) : ''].filter(Boolean).join(', ') || 'Godzina'} hue={task.plannedTime || task.durationMin ? 'night' : null} onclick={open('time')} />
        <Chip icon="hourglass_top" label={due ? cap(due.text) : 'Termin'} hue={due ? 'orange' : null} onclick={open('deadline')} />
        <Chip icon="flag" label={priorityHue(task.priority) ? `P${task.priority}` : 'Priorytet'} hue={priorityHue(task.priority) ?? null} onclick={open('priority')} />
        <Chip icon="folder" label={project?.value.name ?? newProject ?? 'Projekt'} hue={project ? projectHue(project) : newProject ? 'night' : null} onclick={open('project')} />
        <Chip icon="repeat" label={task.repeat ? repeatLabel(task.repeat, task.plannedDate ?? today).split(':')[0] : 'Powtarzaj'} hue={task.repeat ? 'forest' : null} onclick={open('repeat')} />
      </div>
      <button class={['tap go', { ready: r.lines.length }]} aria-label="Dodaj" data-tip="Dodaj" data-key="Enter" onclick={() => submit(false)}>{#key saved}<span><Icon name="arrow_upward" size={26} weight={700} /></span>{/key}</button>
    </div>
    <p class="keys t-small"><span><kbd>Enter</kbd> dodaj</span><span><kbd>{mod}Enter</kbd> dodaj i pisz dalej</span><span><kbd>Shift+Enter</kbd> następne w nowej linii</span></p>
  </div>
  {#if menu}
    {#key menu}
      <Popover {anchor} onclose={shut}>
        {#if menu === 'date'}<PickDate value={task.plannedDate} none="Bez dnia" onpick={(d) => { choose('DATE', { plannedDate: d, ...(!d ? { plannedTime: undefined } : follows && task.plannedTime ? { plannedTime: hhmm(look.first(d)) } : {}) }); shut() }} />
        {:else if menu === 'deadline'}<PickDate value={task.deadline} none="Bez terminu" onpick={(d) => { choose('DEADLINE', { deadline: d }); shut() }} />
        {:else if menu === 'time'}<PickTime {task} onchange={(c, f) => { if ('plannedTime' in c) follows = !!f; choose('durationMin' in c ? 'DURATION' : 'TIME', { plannedDate: task.plannedDate ?? today, ...c }); if ('plannedTime' in c && !c.plannedTime) shut() }} />
        {:else if menu === 'priority'}<div style="width:300px"><Priority value={task.priority} onpick={(p) => { choose('PRIORITY', { priority: p }); shut() }} /></div>
        {:else if menu === 'project'}<PickProject value={task.projectId} onpick={(id) => { choose('PROJECT', { projectId: id }); shut() }} />
        {:else}<PickRepeat {task} rule={task.repeat} onchange={(c) => choose(null, c)} />{/if}
      </Popover>
    {/key}
  {/if}
</Dialog>

<style>
  .quick { padding: 14px 16px 14px 22px; --control: var(--surface-container-high); }
  .top { display: flex; align-items: center; gap: 4px; }
  .where { flex: 1; min-width: 0; display: flex; align-items: center; gap: 8px; color: var(--c); font-weight: 700; font-size: 14px; transition: color var(--fxslow); }
  .where span { display: inline-block; }
  .count { display: flex; align-items: center; gap: 4px; color: var(--h-leaf); padding-right: 8px; }
  .field { padding: 10px 8px 12px 0; max-height: 40vh; --rond: 100; }
  .field :global(.qf) { font-size: 25px; line-height: 1.35; font-weight: 750; }
  .hint { padding: 0 0 12px; }
  .hint span { color: var(--text); font-weight: 650; }
  .hint i { font-style: normal; color: var(--k); background: color-mix(in srgb, var(--k) 18%, transparent); border-radius: 5px; padding: 1px 5px; }
  .chips { display: flex; flex-wrap: wrap; gap: 6px; padding-bottom: 12px; }
  .many { display: flex; align-items: center; gap: 8px; padding-bottom: 12px; }
  .low { display: flex; align-items: flex-end; gap: 14px; }
  .props { flex: 1; display: flex; flex-wrap: wrap; gap: 6px; }
  .go { width: 56px; height: 56px; flex: none; display: grid; place-items: center; border-radius: 20px; background: var(--control); color: var(--text3); transition: background-color var(--fx), color var(--fx), border-radius var(--fast), transform var(--fast); }
  .go.ready { background: var(--primary); color: var(--on-primary); border-radius: 28px; }
  .go:active { transform: scale(0.9); border-radius: 16px; }
  .go span { display: grid; animation: shoot var(--spatial); }
  @keyframes shoot { from { transform: translateY(28px); opacity: 0; } }
  .keys { display: flex; flex-wrap: wrap; gap: 4px 18px; padding-top: 14px; color: var(--text3); }
  @media (max-width: 700px) { .quick { padding-bottom: 20px; } .keys { display: none; } }
</style>
