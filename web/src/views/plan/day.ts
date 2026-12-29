import { minutesOf } from '../../lib/dates'
import { isSchool, look } from '../../lib/look.svelte'
import type { Day, Entry, Task } from '../../lib/model'

export type Phase = 'past' | 'running' | 'future'

/** Something with an hour on the day's line. */
export interface Slot {
  e: Entry<Task>; start: number; end: number; len: number; phase: Phase; done: boolean; school: boolean
  /** Minutes shared with an earlier task; that one is marked as `clashed`. */
  clash?: number; clashed?: boolean
}

export function slots(list: Entry<Task>[], day: Day, today: Day, now: number): Slot[] {
  const s = list.filter((e) => e.value.plannedTime).sort((a, b) => a.value.plannedTime!.localeCompare(b.value.plannedTime!) || (b.value.durationMin ?? 0) - (a.value.durationMin ?? 0)).map((e): Slot => {
    const start = minutesOf(e.value.plannedTime!), len = Math.max(0, e.value.durationMin ?? 0)
    const phase: Phase = day < today ? 'past' : day > today || start > now ? 'future' : start + len > now || (!len && start === now) ? 'running' : 'past'
    return { e, start, len, end: start + len, phase, done: !!e.value.completedAt, school: isSchool(e.id) }
  })
  s.forEach((a, i) => {
    if (!a.len || a.school) return
    const b = s.slice(0, i).findLast((x) => x.len && !x.school && x.end > a.start)
    if (b) { a.clash = Math.min(b.end, a.end) - a.start; b.clashed = true }
  })
  return s
}

/** 30 min is about 77 px, 90 min about 169, capped at 210; a moment is a circle. */
export const pillHeight = (min: number) => (min <= 0 ? 44 : Math.min(210, Math.max(52, 31 + 1.53 * min)))

export type Node =
  | { key: string; type: 'wake'; start: number; end: number; from: string }
  | { key: string; type: 'bed'; start: number; end: number; moved: boolean; nextWake: number }
  | { key: string; type: 'slot'; start: number; end: number; s: Slot }
  /** Free time after a node: [start] is where nothing else reaches any more. */
  | { key: string; type: 'gap'; start: number; end: number; now: boolean; hint: boolean }

export interface Row { n: Node; above?: Line; below?: Line; showStart?: boolean; showEnd?: boolean }
/** A piece of the line: in the colour of what it leaves, dashed while it is still ahead. */
export interface Line { color: string; dashed: boolean }

const IDLE = 'var(--control)'
export const slotColor = (e: Entry<Task>) => { const h = look.hue(e.value); return h ? `var(--h-${h})` : 'var(--primary)' }

export function rows(list: Slot[], day: Day, today: Day, now: number): Row[] {
  const b = look.bounds(day)
  const nodes: Node[] = list.map((s) => ({ key: s.e.id, type: 'slot', start: s.start, end: s.end, s }))
  if (b) nodes.push({ key: 'wake', type: 'wake', start: b.wakeMin, end: b.wakeMin, from: b.wakeFrom }, { key: 'bed', type: 'bed', start: b.bedMin, end: b.bedMin, moved: b.bedMoved, nextWake: b.nextWake })
  const order = { wake: 0, slot: 1, gap: 1, bed: 2 }
  nodes.sort((x, y) => x.start - y.start || order[x.type] - order[y.type])

  const line = (a: Node, z: Node): Line => {
    const behind = day < today || (day === today && z.start <= now)
    const lived = a.type === 'slot' && (a.s.phase !== 'future' || a.s.done)
    const color = a.type === 'slot' ? (lived ? slotColor(a.s.e) : IDLE) : a.type === 'wake' && (behind || (day === today && a.start <= now)) ? 'var(--tertiary)' : IDLE
    return { color: behind || (a.type === 'slot' && a.s.phase !== 'future') ? color : IDLE, dashed: !behind }
  }
  const out: Row[] = []
  let reach = 0
  nodes.forEach((n, i) => {
    // Something short inside a longer block must not hide how far that block reaches.
    reach = Math.max(reach, n.end)
    const prev = nodes[i - 1], next = nodes[i + 1]
    out.push({
      n, above: prev && line(prev, n), below: next && line(n, next),
      showStart: prev?.type !== 'slot' || prev.end !== n.start,
      showEnd: !next || next.type === 'slot' || next.start !== n.end,
    })
    if (next) {
      const here = day === today && now >= reach && now < next.start
      out.push({ n: { key: `gap/${n.key}`, type: 'gap', start: reach, end: Math.max(reach, next.start), now: here, hint: n.type !== 'bed' && next.type !== 'wake' }, below: line(n, next) })
    }
  })
  return out
}
