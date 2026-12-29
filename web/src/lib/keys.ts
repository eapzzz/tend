import { place, redo, toggleDone, trash, undo, changeMany, finishMany } from './actions'
import { clock } from './clock.svelte'
import { addDays } from './dates'
import type { Entry, Task } from './model'
import { store } from './store.svelte'
import { layers } from './touch'
import { ui, VIEWS } from './ui.svelte'

export const mac = /Mac|iPhone|iPad/.test(navigator.platform)
export const mod = mac ? '⌘' : 'Ctrl+'

const rows = () => [...document.querySelectorAll<HTMLElement>('main [data-task]')].filter((n) => n.offsetParent)

/** Moves the keyboard's place in the lists on screen, in the order they are drawn. */
function step(n: number, picking: boolean) {
  const all = rows()
  if (!all.length) return
  const at = all.findIndex((r) => r.dataset.task === ui.cursor)
  const next = all[at < 0 ? (n > 0 ? 0 : all.length - 1) : Math.max(0, Math.min(all.length - 1, at + n))]
  if (picking) { if (ui.cursor) ui.pick(ui.cursor, true); ui.pick(next.dataset.task!, true) }
  ui.cursor = next.dataset.task!
  if (ui.open) ui.open = ui.cursor
  next.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
  next.focus({ preventScroll: true })
}

/** What a key acts on: the picked tasks, else the one under the keyboard or in the panel. */
function targets(): Entry<Task>[] {
  const ids = ui.picked.size ? [...ui.picked] : [ui.cursor ?? ui.open]
  return ids.flatMap((id) => (id && store.task(id)) || [])
}

export function keys(e: KeyboardEvent) {
  const el = e.target as HTMLElement
  const typing = el.closest?.('input, textarea, select, [contenteditable]')
  const ctrl = e.ctrlKey || e.metaKey
  const k = e.key.toLowerCase()
  const run = (f: () => void) => { e.preventDefault(); f() }

  if (ctrl && k === 'k') return run(() => { ui.palette = !ui.palette })
  if (layers.length) return
  if (e.key === 'Escape') {
    if (typing) return el.blur()
    if (ui.picked.size) return ui.picked.clear()
    if (ui.open) return ui.show(null)
    ui.cursor = null
    if (el.closest?.('[data-task]')) el.blur()
    return
  }
  if (typing) return
  // A button under the keyboard presses itself; a task under it is the one that keys act on.
  const own = el.closest?.<HTMLElement>('button, a, [role=button], [role=slider]')
  if (e.key === ' ' && own && !own.dataset.task) return
  if (own?.dataset.task) ui.cursor = own.dataset.task
  if (ctrl && k === 'z') return run(e.shiftKey ? redo : undo)
  if (ctrl && k === 'y') return run(redo)
  if (ctrl && k === 'a') return run(() => rows().forEach((r) => ui.pick(r.dataset.task!, true)))
  if (ctrl || e.altKey) return

  const on = targets()
  const plan = ui.view === 'plan'
  if (e.key === '?') return run(() => { ui.help = true })
  if (e.key === '/') return run(() => { ui.palette = true })
  if (k === 'n' || k === 'q') return run(() => ui.add())
  if (e.key === 'ArrowDown' || k === 'j') return run(() => step(1, e.shiftKey))
  if (e.key === 'ArrowUp' || k === 'k') return run(() => step(-1, e.shiftKey))
  if (plan && e.key === 'ArrowRight') return run(() => ui.step(1))
  if (plan && e.key === 'ArrowLeft') return run(() => ui.step(-1))
  if (plan && k === 'd') return run(() => ui.goDay(ui.day, 'day'))
  if (plan && k === 'w') return run(() => ui.goDay(ui.day, 'week'))
  if (plan && k === 'm') return run(() => ui.goDay(ui.day, 'month'))
  if (k === 't' && !on.length) return run(() => ui.goDay(clock.today))
  if (e.key === '[') return run(() => ui.set('tray', !ui.local.tray))
  if (e.key === ']') return run(() => ui.set('side', !ui.local.side))

  if (on.length) {
    if (k === 'x') return run(() => { const id = ui.cursor ?? ui.open; if (id) ui.pick(id) })
    if (e.key === ' ') return run(() => { if (e.repeat) return; if (on.length > 1) { finishMany(on); ui.picked.clear() } else toggleDone(on[0]) })
    if (e.key === 'Backspace' || e.key === 'Delete') return run(() => trash(on))
    if (/^[1-4]$/.test(e.key)) return run(() => changeMany(on, (t) => ({ ...t, priority: e.key === '4' ? undefined : +e.key }), e.key === '4' ? 'Bez priorytetu' : `Priorytet P${e.key}`))
    if (k === 't') return run(() => place(on, clock.today))
    if (k === 'y') return run(() => place(on, addDays(clock.today, 1)))
    if (k === 'i') return run(() => place(on, undefined))
    if (k === 'f') return run(() => { ui.focus = on[0].id })
  }
  const go = VIEWS.find((v) => v.key.toLowerCase() === k)
  if (go) return run(() => ui.go(go.id))
}
