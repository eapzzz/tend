import { clock } from '../../lib/clock.svelte'
import { addDays, cap, dayOfMs, long, short } from '../../lib/dates'
import { finishMany, place } from '../../lib/actions'
import { look, projectHue } from '../../lib/look.svelte'
import type { Day, Entry, Exam, Task } from '../../lib/model'
import { store } from '../../lib/store.svelte'
import type { ListId } from '../../lib/ui.svelte'

export interface Section {
  key: string; title?: string; color?: string; list: Entry<Task>[]; exams?: Exam[]
  /** Only so many are shown at first, so that what is behind does not bury the rest. */
  first?: number
  action?: { label: string; run: () => void }
  date?: boolean; project?: boolean
  /** Which column on a wide page; without it sections take turns. */
  col?: number
}

export const smart: { id: ListId; label: string; icon: string }[] = [
  { id: 'today', label: 'Dziś', icon: 'today' }, { id: 'inbox', label: 'Inbox', icon: 'inbox' }, { id: 'important', label: 'Ważne', icon: 'flag' },
  { id: 'upcoming', label: 'Nadchodzące', icon: 'event' }, { id: 'all', label: 'Wszystkie', icon: 'checklist' }, { id: 'done', label: 'Zrobione', icon: 'task_alt' },
]

const byTime = (a: Entry<Task>, b: Entry<Task>) => (a.value.plannedDate ?? '9999').localeCompare(b.value.plannedDate ?? '9999') || (a.value.plannedTime ?? '99').localeCompare(b.value.plannedTime ?? '99')

export function sections(id: ListId): Section[] {
  const today = clock.today
  const all = look.open
  if (id === 'today') {
    const late = look.late, rest = look.today.filter((e) => !late.includes(e))
    return [
      { key: 'late', title: 'Z poprzednich dni', color: 'var(--text2)', list: late, first: 3, col: 0, action: { label: 'Na dziś', run: () => place(late, today, null) } },
      { key: 'loose', title: 'Bez godziny', list: rest.filter((e) => !e.value.plannedTime), date: false, col: 0 },
      { key: 'timed', title: 'Na osi dnia', list: rest.filter((e) => e.value.plannedTime).sort(byTime), date: false, col: 1 },
    ]
  }
  if (id === 'inbox') return [{ key: 'inbox', list: look.inbox }]
  if (id === 'important') return ([[1, 'Najpierw', 'red'], [2, 'Zaraz potem', 'orange'], [3, 'Gdy będzie chwila', 'night']] as const).map(([rank, title, h]) => ({ key: `r${rank}`, title, color: `var(--h-${h})`, list: look.important.filter((e) => look.rank(e.value) === rank) }))
  if (id === 'upcoming') {
    const days = new Map<Day, Section>()
    const on = (d: Day) => { let s = days.get(d); if (!s) days.set(d, (s = { key: d, title: d <= addDays(today, 1) ? `${cap(short(d, today))}, ${long(d)}` : cap(long(d)), list: [], exams: [], date: false })); return s }
    for (const e of all) if (e.value.plannedDate && e.value.plannedDate > today) on(e.value.plannedDate).list.push(e)
    for (const e of all) if (!e.value.plannedDate && e.value.deadline && e.value.deadline > today) on(e.value.deadline).list.push(e)
    for (let n = 0; n < 60; n++) { const d = addDays(today, n), x = look.exams(d); if (x.length) on(d).exams = x }
    for (const s of days.values()) s.list.sort(byTime)
    return [...days.values()].sort((a, b) => a.key.localeCompare(b.key))
  }
  if (id === 'all') return [
    { key: 'none', title: 'Bez projektu', list: all.filter((e) => !look.project(e.value)) },
    ...look.activeProjects.map((p) => ({ key: p.id, title: p.value.name, color: `var(--h-${projectHue(p)})`, list: all.filter((e) => e.value.projectId === p.id), project: false })),
  ]
  if (id === 'done') {
    const days = new Map<Day, Entry<Task>[]>()
    // shortcut: the last 300 finished tasks are enough to look back by hand; search finds the rest.
    for (const e of store.done.slice(0, 300)) { const d = dayOfMs(e.value.completedAt!); const l = days.get(d); if (l) l.push(e); else days.set(d, [e]) }
    return [...days].map(([d, list]) => ({ key: d, title: d >= addDays(today, -1) ? `${cap(short(d, today))}, ${long(d)}` : cap(long(d)), list, date: false }))
  }
  if (id.startsWith('p:')) {
    const mine = all.filter((e) => e.value.projectId === id.slice(2))
    return [
      { key: 'loose', title: 'Bez dnia', list: mine.filter((e) => !e.value.plannedDate), project: false, col: 0 },
      { key: 'planned', title: 'Zaplanowane', list: mine.filter((e) => e.value.plannedDate).sort(byTime), project: false, col: 1 },
    ]
  }
  return [{ key: 'tag', list: all.filter((e) => e.value.tags?.includes(id.slice(2))) }]
}

export function doneOf(id: ListId): Entry<Task>[] {
  if (id === 'today') return look.doneToday
  if (id === 'inbox') return store.done.filter((e) => !e.value.projectId && !e.value.plannedDate).slice(0, 20)
  if (id.startsWith('p:')) return store.done.filter((e) => e.value.projectId === id.slice(2)).slice(0, 60)
  return []
}

/** What dropping tasks on a list does to them; null when a list only shows what follows from the rest. */
export function dropOn(id: ListId): { hint: string; run: (l: Entry<Task>[]) => void } | null {
  if (id === 'today') return { hint: 'Na dziś', run: (l) => place(l, clock.today) }
  if (id === 'inbox') return { hint: 'Do Inboxu', run: (l) => store.act('Przeniesione do Inboxu', () => l.forEach((e) => store.edit(e, { ...e.value, projectId: undefined, plannedDate: undefined, plannedTime: undefined }))) }
  if (id === 'important') return { hint: 'Priorytet P1', run: (l) => store.act('Priorytet P1', () => l.forEach((e) => store.edit(e, { ...e.value, priority: 1 }))) }
  if (id === 'upcoming') return { hint: 'Na jutro', run: (l) => place(l, addDays(clock.today, 1)) }
  if (id === 'done') return { hint: 'Zrobione', run: finishMany }
  if (id.startsWith('p:')) {
    const p = store.get('project', id.slice(2))
    return p ? { hint: p.value.name, run: (l) => store.act(`Do projektu ${p.value.name}`, () => l.forEach((e) => store.edit(e, { ...e.value, projectId: p.id }))) } : null
  }
  if (id.startsWith('t:')) return { hint: `Tag ${id.slice(2)}`, run: (l) => store.act(`Tag ${id.slice(2)}`, () => l.forEach((e) => store.edit(e, { ...e.value, tags: [...new Set([...(e.value.tags ?? []), id.slice(2)])] }))) }
  return null
}
