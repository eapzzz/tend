import { SvelteSet } from 'svelte/reactivity'
import { clock } from './clock.svelte'
import { addDays, addMonths, diffDays } from './dates'
import { demo } from './demo'
import type { Day, Scope, Task } from './model'
import { travel } from './motion'

export type View = 'plan' | 'tasks' | 'rhythms' | 'shop' | 'games' | 'stats' | 'settings'
export type Mode = 'day' | 'week' | 'month'
/** Smart lists by name, a project as `p:<id>`, a tag as `t:<name>`. */
export type ListId = 'today' | 'inbox' | 'important' | 'upcoming' | 'all' | 'done' | `p:${string}` | `t:${string}`

export const VIEWS: { id: View; label: string; icon: string; path: string; key: string }[] = [
  { id: 'plan', label: 'Plan', icon: 'view_agenda', path: 'plan', key: 'P' },
  { id: 'tasks', label: 'Zadania', icon: 'task_alt', path: 'zadania', key: 'Z' },
  { id: 'rhythms', label: 'Rytmy', icon: 'autorenew', path: 'rytmy', key: 'R' },
  { id: 'shop', label: 'Zakupy', icon: 'shopping_bag', path: 'zakupy', key: 'B' },
  { id: 'games', label: 'Gry', icon: 'sports_esports', path: 'gry', key: 'G' },
  { id: 'stats', label: 'Wgląd', icon: 'insights', path: 'wglad', key: 'O' },
]
const PATHS: Record<View, string> = { ...(Object.fromEntries(VIEWS.map((v) => [v.id, v.path])) as Record<View, string>), settings: 'ustawienia' }
const MODES: Record<Mode, string> = { day: 'dzien', week: 'tydzien', month: 'miesiac' }

export interface Toast { id: number; text: string; icon?: string; action?: string; run?: () => void }
/** What quick add starts from: a day, an hour, a project, or text to be read. */
export interface Draft { base: Partial<Task>; text?: string; from?: HTMLElement }

/** Choices of this browser only; the synced ones are in the store's prefs. */
interface Local {
  tray: boolean; side: boolean; calm: boolean; celebrate: boolean; notify: boolean
  /** Height of an hour in the week, px. */
  hour: number; hideDone: boolean
}
const LOCAL: Local = { tray: true, side: true, calm: false, celebrate: true, notify: false, hour: 54, hideDone: false }

/** A dialog of the rhythm, wish or game with this id; '' is a new one. */
interface Form { kind: 'rhythm' | 'wish' | 'game' | 'project'; id: string; from?: HTMLElement; text?: string }

/**
 * The same thing asked for once more is the same object. While its dialog is still closing, Svelte
 * then turns that one around instead of opening a second one over it.
 */
const again = <T extends Draft | Form>(last: T | null, next: T): T =>
  last && last.from === next.from && JSON.stringify({ ...last, from: 0 }) === JSON.stringify({ ...next, from: 0 }) ? last : next

class Ui {
  view: View = $state('plan')
  mode: Mode = $state('day')
  day: Day = $state(clock.today)
  list: ListId = $state('today')
  /** The task whose panel is open. */
  open: string | null = $state(null)
  /** Where the keyboard is in a list. */
  cursor: string | null = $state(null)
  /** The rhythm shown in detail. */
  sel: string | null = $state(null)
  picked = new SvelteSet<string>()
  #quick: Draft | null = $state.raw(null)
  #draft: Draft | null = null
  get quick() { return this.#quick }
  set quick(v) { this.#quick = v && (this.#draft = again(this.#draft, v)) }
  palette = $state(false)
  help = $state(false)
  focus: string | null = $state(null)
  whatNow = $state(false)
  replan = $state(false)
  #form: Form | null = $state.raw(null)
  #asked: Form | null = null
  get form() { return this.#form }
  set form(v) { this.#form = v && (this.#asked = again(this.#asked, v)) }
  /** A change of a repeating task waits for the answer how far it reaches. */
  ask: { title: string; danger?: boolean; noThis?: boolean; run: (s: Scope) => void } | null = $state.raw(null)
  toasts: Toast[] = $state([])
  /** Just added or dropped tasks, so that they can arrive with a bounce. */
  fresh = new SvelteSet<string>()
  width = $state(1440)
  local: Local = $state({ ...LOCAL })
  /** +1 or -1: which way the last move in time or between screens went. */
  dir = $state(1)

  narrow = $derived(this.width < 900)
  wide = $derived(this.width >= 1360)

  constructor() {
    try { Object.assign(this.local, JSON.parse(localStorage.getItem('tend') ?? '{}')) } catch { /* a broken value means defaults */ }
  }
  set<K extends keyof Local>(key: K, value: Local[K]) { this.local[key] = value; if (!demo) localStorage.setItem('tend', JSON.stringify(this.local)) }

  // Addresses: #/plan/tydzien/2026-12-29, #/zadania/inbox

  private get path(): string {
    if (this.view === 'plan') return `plan/${MODES[this.mode]}${this.day === clock.today ? '' : `/${this.day}`}`
    if (this.view === 'tasks') return `zadania/${encodeURIComponent(this.list)}`
    return PATHS[this.view]
  }
  private read() {
    const [a, b, c] = location.hash.replace(/^#\//, '').split('/')
    const view = (Object.keys(PATHS) as View[]).find((v) => PATHS[v] === a)
    if (!view) return
    this.view = view
    if (view === 'plan') {
      this.mode = (Object.keys(MODES) as Mode[]).find((m) => MODES[m] === b) ?? 'day'
      // Through the calendar, so that a typed 31 February becomes a real day.
      this.day = /^\d{4}-\d\d-\d\d$/.test(c ?? '') ? addDays(c, 0) : clock.today
    }
    if (view === 'tasks' && b) try { this.list = decodeURIComponent(b) as ListId } catch { /* a broken address keeps the list */ }
  }
  start() {
    this.read()
    addEventListener('popstate', () => { this.leave(); this.read() })
    const size = () => { this.width = innerWidth }
    addEventListener('resize', size)
    size()
  }
  private pushed(replace = false) { const url = `#/${this.path}`; if (location.hash !== url) history[replace ? 'replaceState' : 'pushState'](null, '', url) }

  /** Nothing of one screen stays chosen on the next. */
  private leave() { this.open = null; this.cursor = null; this.picked.clear(); this.replan = false }
  private enter(view: View) {
    if (view === this.view) return
    const at = (v: View) => { const i = VIEWS.findIndex((x) => x.id === v); return i < 0 ? 99 : i }
    this.dir = Math.sign(at(view) - at(this.view)) || 1
    this.leave()
    this.view = view
  }
  go(view: View, list?: ListId) {
    this.enter(view)
    // The keyboard must not act on a task of the list that was here before.
    if (list && list !== this.list) { this.list = list; this.cursor = this.open }
    this.pushed()
  }
  goDay(day: Day, mode = this.mode) {
    const here = this.view === 'plan'
    const go = () => {
      const days = diffDays(this.day, day)
      if (here && days) { this.dir = Math.sign(days); this.cursor = this.open }
      this.enter('plan')
      this.mode = mode; this.day = day
      // Paging through days is one step back; coming from another screen is a step of its own.
      this.pushed(here)
    }
    // Between day, week and month every task travels to its new place.
    if (here && mode !== this.mode) travel(go); else go()
  }
  step(n: number) { this.goDay(this.mode === 'month' ? addMonths(this.day, n) : addDays(this.day, n * (this.mode === 'week' ? 7 : 1))) }

  show(id: string | null) { this.open = id; if (id) this.cursor = id }
  pick(id: string, on = !this.picked.has(id)) { if (on) this.picked.add(id); else this.picked.delete(id) }
  /** A form has done its job: the next one starts from nothing instead of turning this one around. */
  done() { this.#draft = this.#asked = null; this.quick = this.form = null }
  /** Opens quick add out of [from], or out of the round button. Without a [base] it starts from what is on screen. */
  add(base?: Partial<Task>, from?: HTMLElement, text?: string) {
    this.quick = { base: base ?? this.here(), from: from ?? document.querySelector<HTMLElement>('.fab') ?? undefined, text }
  }
  /** What a new task takes from the screen it was started on. */
  here(): Partial<Task> {
    if (this.view === 'plan') return { plannedDate: this.day }
    if (this.view !== 'tasks') return {}
    const l = this.list
    if (l === 'today') return { plannedDate: clock.today }
    if (l === 'upcoming') return { plannedDate: addDays(clock.today, 1) }
    if (l === 'important') return { priority: 1 }
    if (l.startsWith('p:')) return { projectId: l.slice(2) }
    if (l.startsWith('t:')) return { tags: [l.slice(2)] }
    return {}
  }

  say(text: string, extra: Partial<Toast> = {}) {
    const t: Toast = { id: Date.now() + Math.random(), text, ...extra }
    this.toasts = [...this.toasts.slice(-1), t]
    setTimeout(() => this.hush(t.id), t.action ? 6500 : 3500)
  }
  hush(id: number) { this.toasts = this.toasts.filter((t) => t.id !== id) }

  arrive(id: string) { this.fresh.add(id); setTimeout(() => this.fresh.delete(id), 900) }
}

export const ui = new Ui()
