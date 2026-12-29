import { SvelteSet } from 'svelte/reactivity'
import { clock } from './clock.svelte'
import { hhmm, short } from './dates'
import { isSchool, look, plural } from './look.svelte'
import type { Day, Entry, Scope, Task } from './model'
import { reduced } from './motion'
import { party } from './party'
import { newId, store } from './store.svelte'
import { ui } from './ui.svelte'

/** Ticked a moment ago: shown as done, saved after the tick has played out. */
export const finishing = new SvelteSet<string>()
const waits = new Map<string, { timer: ReturnType<typeof setTimeout>; end: () => void }>()
// A tab that closes right after a tick must not lose it.
document.addEventListener('visibilitychange', () => { if (document.hidden) for (const w of [...waits.values()]) w.end() })

export const isDone = (e: Entry<Task>) => !!e.value.completedAt || finishing.has(e.id)

export function toggleDone(e: Entry<Task>, wait = 650) {
  if (isSchool(e.id)) return
  const forget = () => { clearTimeout(waits.get(e.id)?.timer); waits.delete(e.id); finishing.delete(e.id) }
  if (finishing.has(e.id)) return forget()
  if (e.value.completedAt) return store.act('', () => store.setDone(e, false))
  finishing.add(e.id)
  const end = () => {
    const now = store.task(e.id)
    if (now && !now.value.completedAt) {
      const due = look.today.some((x) => x.id === e.id)
      store.act(`Zrobione: ${now.value.title}`, () => store.setDone(now, true))
      // The last thing of the day earns the big bang.
      if (due && !look.today.length) { party(undefined, 60); ui.say('To wszystko na dziś', { icon: 'celebration' }) }
    }
    forget()
    if (ui.focus === e.id) ui.focus = null
  }
  waits.set(e.id, { end, timer: setTimeout(end, reduced() ? 0 : wait) })
}

export function finishMany(list: Entry<Task>[]) {
  const open = list.filter((e) => !e.value.completedAt && !isSchool(e.id))
  store.act(`Zrobione: ${count(open.length)}`, () => open.forEach((e) => store.setDone(e, true)))
}
export const count = (n: number) => `${n} ${plural(n, 'zadanie', 'zadania', 'zadań')}`

export const save = (e: Entry<Task>, after: Task, label = '', scope: Scope = 'THIS') => store.act(label, () => store.edit(e, after, scope))

/** One change on many tasks, as one step. Occurrences change only themselves. */
export function changeMany(list: Entry<Task>[], change: (t: Task) => Task, label: string) {
  store.act(label, () => list.forEach((e) => store.edit(e, change(e.value))))
}

export function trash(list: Entry<Task>[]) {
  const mine = list.filter((e) => !isSchool(e.id))
  if (!mine.length) return
  const go = (scope: Scope) => {
    store.act(mine.length === 1 ? `Usunięte: ${mine[0].value.title}` : `Usunięte: ${count(mine.length)}`, () => mine.forEach((e) => store.remove(e, scope)))
    for (const e of mine) { ui.picked.delete(e.id); if (ui.open === e.id) ui.open = null; if (ui.cursor === e.id) ui.cursor = null }
  }
  if (mine.length === 1 && mine[0].value.seriesId) ui.ask = { title: 'Usunąć to zadanie?', danger: true, run: go }
  else go('THIS')
}

/** Puts a task on a day, at a minute or without an hour ([min] null); undefined keeps the hour. */
export function place(list: Entry<Task>[], day: Day | undefined, min?: number | null) {
  const mine = list.filter((e) => !isSchool(e.id))
  if (!mine.length) return
  const at = (t: Task): Task => ({
    ...t, plannedDate: day,
    plannedTime: !day || min === null ? undefined : min === undefined ? t.plannedTime : hhmm(Math.max(0, Math.min(1435, min))),
    // A task without an hour may have no length yet; half an hour is easy to stretch later.
    durationMin: t.durationMin ?? (typeof min === 'number' && !t.plannedTime ? 30 : undefined),
  })
  const where = !day ? 'bez dnia' : typeof min === 'number' ? `${short(day, clock.today)}, ${hhmm(min)}` : short(day, clock.today)
  store.act(`${mine.length === 1 ? mine[0].value.title : count(mine.length)}: ${where}`, () => mine.forEach((e) => store.edit(e, at(e.value))))
}

export function duplicate(e: Entry<Task>) {
  let id = ''
  store.act('Zduplikowane', () => { id = store.addTask({ ...e.value, completedAt: undefined, seriesId: undefined, occurrenceDate: undefined, checklist: e.value.checklist?.map((c) => ({ ...c, id: newId(), done: false })) }) })
  ui.arrive(id)
  ui.show(id)
}

export function undo() { const l = store.undo(); if (l !== null) ui.say(l ? `Cofnięte: ${l}` : 'Cofnięte', { icon: 'undo', action: 'Ponów', run: redo }) }
export function redo() { const l = store.redo(); if (l !== null) ui.say(l ? `Ponowione: ${l}` : 'Ponowione', { icon: 'redo' }) }
