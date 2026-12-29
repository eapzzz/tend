import { alertLabel } from '@tend/core'
import { cap, dayNumber, weekday, daysTwo, addDays, weekStart, weekdayOf } from './dates'
import { durationLabel, plural } from './look.svelte'
import type { Alert, Day, Repeat } from './model'

const unit: Record<Repeat['freq'], [string, string, string]> = { DAILY: ['dzień', 'dni', 'dni'], WEEKLY: ['tydzień', 'tygodnie', 'tygodni'], MONTHLY: ['miesiąc', 'miesiące', 'miesięcy'] }

/** "Co 2 tygodnie: Pn, Czw", "Codziennie, licząc od zrobienia". */
export function repeatLabel(r: Repeat, start: Day): string {
  const n = r.every ?? 1
  const base = n === 1 ? (r.freq === 'DAILY' ? 'Codziennie' : `Co ${unit[r.freq][0]}`) : `Co ${n} ${plural(n, ...unit[r.freq])}`
  const days = r.weekdays?.length ? r.weekdays : [weekdayOf(start)]
  const when = r.afterDone ? ', licząc od zrobienia' : r.freq === 'WEEKLY' ? (days.length === 1 ? `: ${weekday(addDays(weekStart(start), days[0] - 1))}` : `: ${days.map((d) => daysTwo[d - 1]).join(', ')}`) : r.freq === 'MONTHLY' ? `: ${dayNumber(start)}. dnia` : ''
  return base + when
}

export const alertPresets: Alert[] = [{ anchor: 'START', offsetMin: 0 }, { anchor: 'END', offsetMin: 0 }, { anchor: 'START', offsetMin: -5 }, { anchor: 'START', offsetMin: -15 }, { anchor: 'START', offsetMin: -60 }]
export const sameAlert = (a: Alert, b: Alert) => a.anchor === b.anchor && (a.offsetMin ?? 0) === (b.offsetMin ?? 0)
/** The same words as on the phone. */
export const alertName = (a: Alert) => { const m = -(a.offsetMin ?? 0); return a.anchor === 'START' && m > 0 ? (m === 60 ? 'Godzinę przed' : `${durationLabel(m)} przed`) : m === 0 ? (a.anchor === 'START' ? 'Na początku' : 'Na końcu') : cap(alertLabel(a)) }
export const alertsLabel = (a: Alert[] | undefined) => (!a ? 'Domyślne przypomnienia' : !a.length ? 'Bez przypomnień' : a.length === 1 ? alertName(a[0]) : `${a.length} ${plural(a.length, 'przypomnienie', 'przypomnienia', 'przypomnień')}`)

export const energies = [
  { value: -1, label: 'Relaks, oddaje energię', short: 'Relaks', icon: 'self_improvement' }, { value: 0, label: 'Neutralne', short: 'Neutralne', icon: 'remove' },
  { value: 1, label: 'Lekki wysiłek', short: 'Lekki wysiłek', icon: 'local_fire_department' }, { value: 2, label: 'Wysiłek', short: 'Wysiłek', icon: 'local_fire_department' }, { value: 3, label: 'Duży wysiłek', short: 'Duży wysiłek', icon: 'local_fire_department' },
]
