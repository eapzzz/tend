import { completeOccurrence, deleteSeries, editSeries, expandSeries, foldText, fullPrefs, type Item } from '@tend/core'
import { addDays, dayOfMs } from './dates'
import type { LocalDb } from './db'
import { PREFS_ID, type AppPrefs, type Day, type Entry, type Game, type Kind, type Kinds, type Project, type Rec, type Rhythm, type RhythmEvent, type Scope, type Task, type Wish } from './model'

const KINDS: Kind[] = ['task', 'project', 'rhythm', 'rhythm_event', 'wish', 'game', 'prefs']

/** Plain JSON without empty fields: what the server, IndexedDB and `core` all accept. */
export const tidy = <T>(v: T): T => JSON.parse(JSON.stringify(v, (_, x) => (x === null ? undefined : x)))
export const newId = () => crypto.randomUUID()

interface Step { before?: Rec; after: Rec }
interface Act { label: string; steps: Step[] }

/**
 * Everything the owner has, in memory and in IndexedDB. A write shows at once, is marked dirty for
 * the sync, and belongs to an [act] that can be taken back as a whole.
 */
export class Store {
  private maps = new Map<Kind, Map<string, Rec>>(KINDS.map((k) => [k, new Map()]))
  private versions: Record<Kind, number> = $state({ task: 0, project: 0, rhythm: 0, rhythm_event: 0, wish: 0, game: 0, prefs: 0 })
  private recording: Step[] | null = null
  private past: Act[] = []
  private future: Act[] = []
  private channel?: BroadcastChannel
  private db?: LocalDb

  loaded = $state(false)
  /** The browser refused to keep data on disk; what is on screen lives only until the tab closes. */
  unsaved = $state(false)
  pending = $state(0)
  canUndo = $state(false)
  canRedo = $state(false)

  /** Set by the sync and the shell. */
  onWrite: () => void = () => {}
  onAct: (label: string) => void = () => {}

  private list<K extends Kind>(kind: K): Rec<Kinds[K]>[] {
    this.versions[kind]
    return [...this.maps.get(kind)!.values()].filter((r) => !r.deleted) as Rec<Kinds[K]>[]
  }

  allTasks = $derived(this.list('task').filter((r) => !r.value.parentId))
  tasks = $derived(this.allTasks.filter((r) => !r.value.completedAt))
  done = $derived(this.allTasks.filter((r) => r.value.completedAt).sort((a, b) => b.value.completedAt! - a.value.completedAt!))
  series = $derived(this.tasks.filter((r) => r.value.repeat))
  projects = $derived(this.list('project').sort((a, b) => (a.value.order ?? 0) - (b.value.order ?? 0)))
  rhythms = $derived(this.list('rhythm'))
  events = $derived(this.list('rhythm_event'))
  wishes = $derived(this.list('wish'))
  games = $derived(this.list('game'))
  private ownPrefs: AppPrefs = $derived(this.list('prefs').find((r) => r.id === PREFS_ID)?.value ?? {})
  /** Whole, defaults included; only the colour stays empty until someone picks one. */
  prefs = $derived({ ...this.ownPrefs, ...fullPrefs(this.ownPrefs), accent: this.ownPrefs.accent })
  /** Stored occurrences, deleted ones without a task, so a computed one never shows twice. */
  private stored: Item[] = $derived.by(() => {
    this.versions.task
    return [...this.maps.get('task')!.values()].filter((r) => r.id.includes('@')).map((r) => (r.deleted ? { id: r.id } : { id: r.id, task: r.value as Task }))
  })

  async open(db: LocalDb) {
    this.db = db
    for (const r of await db.all()) this.maps.get(r.kind)?.set(r.id, r)
    this.bump(KINDS)
    this.loaded = true
    this.recount()
  }

  /** Other tabs of this browser hear about every change. */
  share(name: string) {
    this.channel = new BroadcastChannel(name)
    this.channel.onmessage = (e: MessageEvent<Rec[]>) => {
      this.absorb(e.data.filter((r) => (this.raw(r.kind, r.id)?.updatedAt ?? 0) <= r.updatedAt))
    }
  }

  raw<K extends Kind>(kind: K, id: string): Rec<Kinds[K]> | undefined { return this.maps.get(kind)!.get(id) as Rec<Kinds[K]> | undefined }
  get<K extends Kind>(kind: K, id: string): Rec<Kinds[K]> | undefined {
    this.versions[kind]
    const r = this.raw(kind, id)
    return r?.deleted ? undefined : r
  }

  private bump(kinds: Iterable<Kind>) { for (const k of new Set(kinds)) this.versions[k]++ }
  private recount() { let n = 0; for (const m of this.maps.values()) for (const r of m.values()) if (r.dirty) n++; this.pending = n }

  private absorb(recs: Rec[]) {
    if (!recs.length) return
    for (const r of recs) this.maps.get(r.kind)?.set(r.id, r)
    this.bump(recs.map((r) => r.kind))
    this.recount()
  }

  private write(recs: Rec[]) {
    this.absorb(recs)
    this.channel?.postMessage(recs)
    this.db?.save(recs).catch(() => { this.unsaved = true })
  }

  put<K extends Kind>(kind: K, id: string, value: Kinds[K], deleted = false) {
    const before = this.raw(kind, id)
    // Later than the previous edit even if the clock stepped back, so this one still wins on the server.
    const after: Rec<Kinds[K]> = { kind, id, updatedAt: Math.max(Date.now(), (before?.updatedAt ?? 0) + 1), deleted, dirty: true, value: tidy(value) }
    this.recording?.push({ before, after })
    this.write([after])
    this.onWrite()
  }

  /** Everything written inside is one step for undo. With an empty label, or [quiet], nothing is announced. */
  act(label: string, work: () => void, quiet = false) {
    if (this.recording) return work()
    const steps: Step[] = (this.recording = [])
    try { work() } finally { this.recording = null }
    if (!steps.length) return
    const last = this.past.at(-1)
    // Typing into one field is one step, however many times it was saved on the way.
    if (label === '' && last?.label === '' && steps.length === 1 && last.steps.length === 1 && last.steps[0].after.id === steps[0].after.id && steps[0].after.updatedAt - last.steps[0].after.updatedAt < 4000) last.steps[0].after = steps[0].after
    else this.past.push({ label, steps })
    if (this.past.length > 100) this.past.shift()
    this.future = []
    this.marks()
    if (label && !quiet) this.onAct(label)
  }

  private marks() { this.canUndo = this.past.length > 0; this.canRedo = this.future.length > 0 }

  /** Nothing before now can be taken back. */
  forget() { this.past = []; this.future = []; this.marks() }

  /** Answers with what was taken back, or null. */
  undo(): string | null {
    const a = this.past.pop()
    if (!a) return null
    for (const s of a.steps.toReversed()) {
      const { kind, id, value } = s.after
      if (s.before) this.put(kind, id, s.before.value as never, s.before.deleted)
      else {
        // An occurrence had no record before; a deleted record would hide it, so it goes back as it was drawn.
        const shown = kind === 'task' ? this.computed(id) : undefined
        this.put(kind, id, (shown ?? value) as never, !shown)
      }
    }
    this.future.push(a)
    this.marks()
    return a.label
  }

  redo(): string | null {
    const a = this.future.pop()
    if (!a) return null
    for (const s of a.steps) this.put(s.after.kind, s.after.id, s.after.value as never, s.after.deleted)
    this.past.push(a)
    this.marks()
    return a.label
  }

  /** Everything that is not deleted, for a copy of one's own. */
  dump() { return { app: 'tend', exportedAt: new Date().toISOString(), records: [...this.maps.values()].flatMap((m) => [...m.values()].filter((r) => !r.deleted).map(({ kind, id, updatedAt, value }) => ({ kind, id, updatedAt, data: value }))) } }

  // Sync

  dirty(): Rec[] { return [...this.maps.values()].flatMap((m) => [...m.values()].filter((r) => r.dirty)) }

  async markClean(sent: Rec[]) {
    for (const s of sent) {
      const r = this.raw(s.kind, s.id)
      if (r?.updatedAt === s.updatedAt) r.dirty = false
    }
    this.recount()
    await this.db?.markClean(sent.map(({ kind, id, updatedAt }) => ({ kind, id, updatedAt })))
  }

  /** Records from the server, except where this browser holds a newer edit. */
  applyRemote(recs: Omit<Rec, 'dirty'>[]) {
    const news = recs.filter((r) => {
      const mine = this.maps.get(r.kind)?.get(r.id)
      return !mine || (mine.dirty ? r.updatedAt > mine.updatedAt : r.updatedAt !== mine.updatedAt)
    })
    this.write(news.map((r) => ({ kind: r.kind, id: r.id, updatedAt: r.updatedAt, deleted: r.deleted, dirty: false, value: r.value })))
  }

  // Tasks

  /** Open tasks of [from]..[to] and those without a day, with every series unrolled in that range. */
  expand(from: Day, to: Day): Entry<Task>[] {
    const at = new Map(this.series.map((s) => [s.id, s.updatedAt]))
    const virtual = expandSeries(this.series.map((s) => ({ id: s.id, task: s.value })), this.stored, from, to)
      .map((v): Entry<Task> => ({ id: v.id, updatedAt: at.get(v.id.slice(0, v.id.lastIndexOf('@'))) ?? 0, value: v.task }))
    return [...this.tasks.filter((t) => !t.value.repeat), ...virtual]
  }

  /** The occurrence [id] as its series alone draws it. */
  private computed(id: string): Task | undefined {
    const at = id.lastIndexOf('@')
    const series = at > 0 ? this.raw('task', id.slice(0, at)) : undefined
    if (!series || series.deleted) return
    const day = id.slice(at + 1)
    return expandSeries([{ id: series.id, task: series.value }], [], day, day).find((v) => v.id === id)?.task
  }

  /** The id under which the lists show [id]: a series itself is never drawn, only its first open occurrence. */
  shownAs(id: string): string {
    const r = this.get('task', id), from = r?.value.plannedDate
    if (!r?.value.repeat || !from) return id
    return expandSeries([{ id, task: r.value }], this.storedOf(id), from, addDays(from, 400))[0]?.id ?? id
  }

  /** A task by id, also an occurrence that has no record. */
  task(id: string): Entry<Task> | undefined {
    const r = this.get('task', id)
    if (r) return r
    if (this.raw('task', id)) return // deleted
    const value = this.computed(id)
    return value && { id, updatedAt: 0, value }
  }

  addTask(t: Omit<Task, 'createdAt'>): string {
    const id = newId()
    this.put('task', id, { ...t, createdAt: Date.now() })
    return id
  }

  /** Steps saved by version 0.2 were tasks of their own. */
  children(id: string) { return this.list('task').filter((r) => r.value.parentId === id).sort((a, b) => a.value.createdAt - b.value.createdAt) }
  ruleOf(t: Task) { return t.repeat ?? this.seriesOf(t)?.value.repeat }
  /** The last day of a series; nothing after it is computed any more. */
  endSeries(id: string, day: Day) { const r = this.get('task', id); if (r?.value.repeat) this.put('task', id, { ...r.value, repeat: { ...r.value.repeat, until: day } }) }

  private seriesOf(t: Task): Rec<Task> | undefined { return t.seriesId ? this.get('task', t.seriesId) : undefined }
  private storedOf(id: string) { return this.stored.filter((s) => s.id.startsWith(`${id}@`)) }
  private apply(edits: Item[]) {
    for (const e of edits) {
      if (e.task) this.put('task', e.id, e.task)
      else this.put('task', e.id, this.raw('task', e.id)?.value ?? { title: '', createdAt: Date.now() }, true)
    }
  }

  /** Saves a changed task; an occurrence asks [scope] which part of its series changes. */
  edit(e: Entry<Task>, after: Task, scope: Scope = 'THIS') {
    const s = this.seriesOf(e.value)
    const day = e.value.occurrenceDate ?? e.value.plannedDate
    if (!s || !day) return this.put('task', e.id, after)
    this.apply(editSeries(scope, s.id, s.value, day, tidy(e.value), tidy(after), this.storedOf(s.id), newId()))
  }

  remove(e: Entry<Task>, scope: Scope = 'THIS') {
    const s = this.seriesOf(e.value)
    if (!s || !e.value.occurrenceDate) return this.put('task', e.id, e.value, true)
    this.apply(deleteSeries(scope, s.id, s.value, e.value.occurrenceDate, this.storedOf(s.id)))
  }

  /** Completing a task linked to a rhythm logs that rhythm exactly once: the event's id comes from the task's. */
  setDone(e: Entry<Task>, done: boolean): void {
    // Finishing a series itself would end all of it; what is meant is the occurrence on screen.
    if (e.value.repeat) { const one = this.task(this.shownAs(e.id)); if (one && one.id !== e.id) this.setDone(one, done); return }
    const at = Date.now()
    const s = this.seriesOf(e.value)
    const day = e.value.occurrenceDate ?? e.value.plannedDate
    if (done && s && day) this.apply(completeOccurrence(s.id, s.value, day, tidy(e.value), at, dayOfMs(at)))
    else this.put('task', e.id, { ...e.value, completedAt: done ? at : undefined })
    if (e.value.rhythmId) this.put('rhythm_event', `task-${e.id}`, { rhythmId: e.value.rhythmId, at, sourceTaskId: e.id }, !done)
  }

  /** Typed without Polish letters it is still the same project. */
  projectNamed(name: string) { return this.projects.find((p) => foldText(p.value.name) === foldText(name)) }
  ensureProject(name: string): string {
    const known = this.projectNamed(name)
    if (known) return known.id
    const id = newId()
    this.put('project', id, { name, order: this.projects.length })
    return id
  }

  /** Its tasks stay and go back to the Inbox. */
  removeProject(id: string) {
    const p = this.get('project', id)
    if (!p) return
    for (const t of this.allTasks) if (t.value.projectId === id) this.put('task', t.id, { ...t.value, projectId: undefined })
    this.put('project', id, p.value, true)
  }

  savePrefs(change: Partial<AppPrefs>) { this.put('prefs', PREFS_ID, { ...this.ownPrefs, ...change }) }

  // The rest is plain records.

  saveProject(id: string | null, p: Project) { const k = id ?? newId(); this.put('project', k, p); return k }
  saveRhythm(id: string | null, r: Rhythm) { const k = id ?? newId(); this.put('rhythm', k, r); return k }
  logRhythm(rhythmId: string, at = Date.now()) { this.put('rhythm_event', newId(), { rhythmId, at }) }
  removeEvent(e: Entry<RhythmEvent>) { this.put('rhythm_event', e.id, e.value, true) }
  saveWish(id: string | null, w: Wish) { const k = id ?? newId(); this.put('wish', k, w); return k }
  saveGame(id: string | null, g: Game) { const k = id ?? newId(); this.put('game', k, g); return k }
}

export const store = new Store()
