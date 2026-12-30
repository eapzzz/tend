import { agoLabel, firstStart, iconGuess, manualSchool, morningNote, dayBounds, pluralPl, replanPlace, rhythmSummary, schoolBlock, taskRank } from '@tend/core'
import { clock } from './clock.svelte'
import { addDays, dayOfMs, diffDays, minutesOf, monthStart, short, weekStart } from './dates'
import type { Day, Entry, Project, Rhythm, Task } from './model'
import { store } from './store.svelte'
import { sync } from './session.svelte'
import { autoHue, priorityHue } from './theme'
import { ui, type ListId } from './ui.svelte'

export const isSchool = (id: string) => id.startsWith('school@')
export const plural = pluralPl

/** What the screens ask about tasks: their colour, place and order. Computed once, read everywhere. */
class Look {
  private byProject = $derived(new Map(store.projects.map((p) => [p.id, p])))
  activeProjects = $derived(store.projects.filter((p) => !p.value.archived))
  project(t: Task): Entry<Project> | undefined { return t.projectId ? this.byProject.get(t.projectId) : undefined }

  hue(t: Task): string | undefined { const p = this.project(t); return t.color ?? (p && projectHue(p)) }
  icon(t: Task): string | undefined { return t.icon ?? (t.emoji ? undefined : guess(t.title)) }

  /** Everything that sits on days around the plan's day, by day; '' holds tasks without one. */
  private span = $derived.by((): [Day, Day] => {
    const from = weekStart(ui.mode === 'month' ? monthStart(ui.day) : ui.day)
    return ui.mode === 'month' ? [from, addDays(from, 41)] : [addDays(from, -7), addDays(from, 13)]
  })
  private blocks = $derived(!store.prefs.school ? [] : (sync.feed?.school ?? []).flatMap((d) => { const b = schoolBlock(d); return b ? [{ id: b.id, updatedAt: 0, value: b.task }] : [] }))
  byDay = $derived.by(() => {
    const map = new Map<Day, Entry<Task>[]>()
    for (const e of [...store.expand(...this.span), ...store.done, ...this.blocks]) {
      const k = e.value.plannedDate ?? ''
      const l = map.get(k)
      if (l) l.push(e); else map.set(k, [e])
    }
    return map
  })
  on(day: Day): Entry<Task>[] { return this.byDay.get(day) ?? [] }

  // Lists. A series shows as today's occurrence only; the days ahead would drown in daily habits.

  open = $derived(this.sorted(store.expand(clock.today, clock.today)))
  /** The one order of every list, finished ones last. */
  sorted(list: Entry<Task>[]): Entry<Task>[] {
    const key = new Map(list.map((e) => [e.id, e.value.completedAt ? 9 : this.rank(e.value)]))
    return list.sort((a, b) => key.get(a.id)! - key.get(b.id)! || (a.value.deadline ?? '9999').localeCompare(b.value.deadline ?? '9999') || b.value.createdAt - a.value.createdAt)
  }
  rank(t: Task) { return taskRank(t.priority ?? 4, t.deadline, clock.today) }

  inbox = $derived(this.open.filter((e) => !e.value.projectId && !e.value.plannedDate))
  /** Planned for today or earlier, or due by today without a later plan. */
  today = $derived(this.open.filter(({ value: t }) => (t.plannedDate ? t.plannedDate <= clock.today : !!t.deadline && t.deadline <= clock.today)))
  late = $derived(this.today.filter((e) => e.value.plannedDate && e.value.plannedDate < clock.today))
  /** What slipped and can be moved. Repeating tasks never carry over, and school does not wait for anyone. */
  overdue = $derived(this.late.filter((e) => !e.value.seriesId && !manualSchool(e.value.title)))
  important = $derived(this.open.filter((e) => !e.value.seriesId && this.rank(e.value) < 4))
  tags = $derived([...new Set(this.open.flatMap((e) => e.value.tags ?? []))].sort((a, b) => a.localeCompare(b)))
  doneToday = $derived(store.done.filter((e) => dayOfMs(e.value.completedAt!) === clock.today))
  countOf(id: ListId): number | undefined {
    if (id === 'inbox') return this.inbox.length
    if (id === 'today') return this.today.length
    if (id === 'important') return this.important.length
    if (id.startsWith('p:')) return this.open.filter((e) => e.value.projectId === id.slice(2)).length
  }

  // The day's edges

  bounds(day: Day) { return store.prefs.day.on ? dayBounds(store.prefs.day, day, sync.feed?.wakes ?? {}) : null }
  /** The first hour worth offering on [day]: after the wake-up and, today, not in the past. */
  first(day: Day) { return firstStart(this.bounds(day)?.wakeMin ?? null, day === clock.today ? clock.minute : null) }
  /** Where [len] minutes fit first on [day] before the bedtime, not counting the task [id] itself; null when it is full. */
  free(day: Day, len: number, id?: string): number | null {
    const busy = [...store.expand(day, day), ...this.blocks].filter(({ id: x, value: t }) => x !== id && t.plannedDate === day && t.plannedTime && !t.completedAt)
    const at = replanPlace(['x'], [0], [len], busy.map((e) => minutesOf(e.value.plannedTime!)), busy.map((e) => e.value.durationMin ?? 0), this.first(day))[0]
    return at === null || at + len > (this.bounds(day)?.bedMin ?? 1440) ? null : at
  }
  lessons(day: Day) { return !store.prefs.school ? undefined : sync.feed?.school?.find((d) => d.date === day) }
  exams(day: Day) { return !store.prefs.school ? [] : (sync.feed?.exams ?? []).filter((e) => e.date === day) }
  note = $derived(morningNote(clock.today, this.open.map((e) => ({ id: e.id, task: e.value })), sync.feed ?? null))

  /** Today's tasks with an hour, in order; not from [byDay], because the plan may stand on a far week. */
  line = $derived([...this.open, ...this.blocks].filter((e) => e.value.plannedDate === clock.today && e.value.plannedTime).sort((a, b) => a.value.plannedTime!.localeCompare(b.value.plannedTime!)))

  /** What is on right now, and what comes after it today. */
  current = $derived(this.line.findLast((e) => { const s = minutesOf(e.value.plannedTime!); return s <= clock.minute && s + (e.value.durationMin ?? 0) > clock.minute }))
  next = $derived(this.line.find((e) => minutesOf(e.value.plannedTime!) > clock.minute))

  // Rhythms

  rhythms = $derived.by(() => {
    const times = new Map<string, number[]>()
    for (const e of store.events) { const l = times.get(e.value.rhythmId); if (l) l.push(e.value.at); else times.set(e.value.rhythmId, [e.value.at]) }
    return store.rhythms.map((r) => rhythmState(r, times.get(r.id) ?? [], clock.today))
  })
  dueRhythms = $derived(this.rhythms.filter((r) => !r.entry.value.archived && r.limit !== undefined && r.since !== undefined && r.since > r.limit))
}

export interface RhythmState { entry: Entry<Rhythm>; times: number[]; since?: number; lo?: number; hi?: number; limit?: number; typical?: string; count: number }
function rhythmState(entry: Entry<Rhythm>, times: number[], today: Day): RhythmState {
  const s = rhythmSummary(times)
  return {
    entry, times: times.toSorted((a, b) => b - a), count: s.count, lo: s.lo, hi: s.hi, typical: s.typical,
    since: s.last === undefined ? undefined : Math.max(0, diffDays(dayOfMs(s.last), today)),
    limit: entry.value.reminderDays ?? s.hi,
  }
}

const guesses = new Map<string, string | undefined>()
/** The icon a title suggests; remembered, because lists ask for it on every pass. */
export function guess(title: string): string | undefined {
  if (!guesses.has(title)) { if (guesses.size > 2000) guesses.clear(); guesses.set(title, iconGuess(title) ?? undefined) }
  return guesses.get(title)
}
export const projectHue = (p: Entry<Project>) => p.value.hue ?? autoHue(p.id)

/** "termin dziś", "do pt 25 gru", "3 dni po terminie", warmer as the day comes. */
export function deadlineLabel(d: Day, today: Day): { text: string; color: string } {
  const n = diffDays(today, d)
  if (n < 0) return { text: `${-n} ${plural(-n, 'dzień', 'dni', 'dni')} po terminie`, color: 'var(--error)' }
  if (n === 0) return { text: 'termin dziś', color: 'var(--error)' }
  return { text: `do ${n === 1 ? 'jutra' : short(d, today)}`, color: n <= 2 ? 'var(--h-orange)' : 'var(--text2)' }
}
export const ring = (t: Task) => priorityHue(t.priority)

/** "zostało 40 min", "1 godz. 5 min" */
export const minutesLeft = (t: Task, now: number) => minutesOf(t.plannedTime!) + (t.durationMin ?? 0) - now
export const durationLabel = (min: number) => (min < 60 ? `${min} min` : min % 60 === 0 ? `${min / 60} godz.` : `${Math.floor(min / 60)} godz. ${min % 60} min`)
export const ago = agoLabel

export const look = new Look()
