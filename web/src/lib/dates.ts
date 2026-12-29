import { agoLabel } from '@tend/core'
import type { Day } from './model'

const days = ['pon', 'wt', 'śr', 'czw', 'pt', 'sob', 'nd']
export const daysTwo = ['Pn', 'Wt', 'Śr', 'Cz', 'Pt', 'So', 'Nd']
const daysLong = ['poniedziałek', 'wtorek', 'środa', 'czwartek', 'piątek', 'sobota', 'niedziela']
const months = ['sty', 'lut', 'mar', 'kwi', 'maj', 'cze', 'lip', 'sie', 'wrz', 'paź', 'lis', 'gru']
const monthsGen = ['stycznia', 'lutego', 'marca', 'kwietnia', 'maja', 'czerwca', 'lipca', 'sierpnia', 'września', 'października', 'listopada', 'grudnia']
const monthsNom = ['styczeń', 'luty', 'marzec', 'kwiecień', 'maj', 'czerwiec', 'lipiec', 'sierpień', 'wrzesień', 'październik', 'listopad', 'grudzień']

const pad = (n: number) => String(n).padStart(2, '0')
/** Calendar arithmetic runs on UTC midnights, so a clock change never skips a day. */
const utc = (d: Day) => Date.UTC(+d.slice(0, 4), +d.slice(5, 7) - 1, +d.slice(8, 10))
const iso = (ms: number): Day => new Date(ms).toISOString().slice(0, 10)

export const cap = (s: string) => s.charAt(0).toUpperCase() + s.slice(1)
export const dayOfMs = (ms: number): Day => { const d = new Date(ms); return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}` }
export const msOfDay = (d: Day, min = 0) => new Date(+d.slice(0, 4), +d.slice(5, 7) - 1, +d.slice(8, 10), 0, min).getTime()
export const addDays = (d: Day, n: number): Day => iso(utc(d) + n * 86_400_000)
export const addMonths = (d: Day, n: number): Day => {
  const first = new Date(Date.UTC(+d.slice(0, 4), +d.slice(5, 7) - 1 + n, 1))
  const length = new Date(Date.UTC(first.getUTCFullYear(), first.getUTCMonth() + 1, 0)).getUTCDate()
  return iso(Date.UTC(first.getUTCFullYear(), first.getUTCMonth(), Math.min(+d.slice(8, 10), length)))
}
export const diffDays = (from: Day, to: Day) => Math.round((utc(to) - utc(from)) / 86_400_000)
/** 1 is Monday. */
export const weekdayOf = (d: Day) => (new Date(utc(d)).getUTCDay() + 6) % 7 + 1
export const weekStart = (d: Day): Day => addDays(d, 1 - weekdayOf(d))
export const monthStart = (d: Day): Day => `${d.slice(0, 7)}-01`
export const dayNumber = (d: Day) => +d.slice(8, 10)
export const yearOf = (d: Day) => +d.slice(0, 4)

/** "dziś", "jutro", "pt 11 gru", "12 mar 2027". */
export function short(d: Day, today: Day): string {
  const n = diffDays(today, d)
  if (n === 0) return 'dziś'
  if (n === 1) return 'jutro'
  if (n === -1) return 'wczoraj'
  return (n > 1 && n < 7 ? `${days[weekdayOf(d) - 1]} ` : '') + `${dayNumber(d)} ${months[+d.slice(5, 7) - 1]}` + (yearOf(d) !== yearOf(today) ? ` ${yearOf(d)}` : '')
}
export const dayShort = (d: Day) => `${days[weekdayOf(d) - 1]} ${dayNumber(d)}`
export const weekday = (d: Day) => daysLong[weekdayOf(d) - 1]
export const dayMonth = (d: Day) => `${dayNumber(d)} ${monthsGen[+d.slice(5, 7) - 1]}`
export const long = (d: Day) => `${weekday(d)}, ${dayMonth(d)}`
export const monthName = (d: Day) => monthsNom[+d.slice(5, 7) - 1]
export const monthShort = (d: Day) => months[+d.slice(5, 7) - 1]

export const minutesOf = (t: string) => +t.slice(0, 2) * 60 + +t.slice(3, 5)
export const hhmm = (m: number) => `${pad(Math.floor((((m % 1440) + 1440) % 1440) / 60))}:${pad((((m % 1440) + 1440) % 1440) % 60)}`

/** "45 min", "1 godz. 30 min". */
export function spanLabel(min: number): string {
  const m = Math.max(0, Math.round(min))
  if (m < 60) return `${m} min`
  return m % 60 ? `${Math.floor(m / 60)} godz. ${m % 60} min` : `${m / 60} godz.`
}

export function relativeTime(ms: number, now: number): string {
  const min = Math.floor((now - ms) / 60_000)
  if (min < 1) return 'przed chwilą'
  if (min < 60) return `${min} min temu`
  if (min < 1440) return `${Math.floor(min / 60)} godz. temu`
  return agoLabel(Math.floor(min / 1440))
}
