// The surface of core/src/jsMain/kotlin/tend/core/Bridge.kt.
import type { Alert, AppPrefs, Balance, Day, DayFeed, DayPlan, Kind, Lesson, Scope, SchoolDay, Task } from './model'

export type TokenKind = 'DATE' | 'TIME' | 'DEADLINE' | 'PRIORITY' | 'PROJECT' | 'TAG' | 'DURATION'
export interface Token { start: number; end: number; kind: TokenKind; label: string }
export interface Parsed {
  title: string; plannedDate?: Day; plannedTime?: string; deadline?: Day; priority?: number
  project?: string; tags?: string[]; tokens?: Token[]; durationMin?: number
}
export interface Item { id: string; task?: Task }

export function parseQuick(text: string, today: Day): Parsed
export function applyQuick(text: string, base: Task, today: Day): Task
export function expandSeries(series: Item[], stored: Item[], from: Day, to: Day): { id: string; task: Task }[]
export function completeOccurrence(seriesId: string, series: Task, date: Day, shown: Task, at: number, today: Day): Item[]
export function editSeries(scope: Scope, seriesId: string, series: Task, date: Day, before: Task, after: Task, stored: Item[], newId: string): Item[]
export function deleteSeries(scope: Scope, seriesId: string, series: Task, date: Day, stored: Item[]): Item[]
export function taskRank(priority: number, deadline: Day | null | undefined, today: Day): number
export function nextUp(tasks: Item[], today: Day, freeMin: number | null): string[]
export function replanPlace(ids: string[], starts: number[], lengths: number[], busyStarts: number[], busyLengths: number[], now: number): (number | null)[]
export function fullPrefs(prefs: AppPrefs): AppPrefs & Required<Pick<AppPrefs, 'defaultAlerts' | 'energyOn' | 'morningNote' | 'eveningNote' | 'school'>> & { day: DayPlan & Required<Omit<DayPlan, 'wakeOn' | 'bedOn'>> }
export function dayBounds(bounds: DayPlan, date: Day, wakes: Record<Day, string>): { wakeMin: number; bedMin: number; wakeFrom: 'PLAN' | 'MOVED' | 'ALARM'; bedMoved: boolean; nextWake: number }
export function firstStart(wakeMin: number | null, nowMin: number | null): number
export function manualSchool(title: string): boolean
export function schoolBlock(day: SchoolDay): { id: string; task: Task } | null
export function lessonLabel(lesson: Lesson): string
export function morningNote(date: Day, tasks: Item[], feed: DayFeed | null): { title: string; text: string } | null
export function upcomingAlerts(tasks: Item[], defaults: NonNullable<AppPrefs['defaultAlerts']>, after: number, until: number): { at: number; id: string; title: string; text: string }[]
export function alertLabel(alert: Alert): string
export function rhythmSummary(times: number[]): { count: number; last?: number; lo?: number; hi?: number; typical?: string }
export function agoLabel(days: number): string
export function pluralPl(n: number, one: string, few: string, many: string): string
export function moneyLabel(minor: number, currency: string): string
export function priceMinor(text: string): number | null
export function priceCoverage(price: number | null | undefined, balance: number | null | undefined): { percent: number; shortfall: number; remaining: number } | null
export function iconList(): { name: string; cp: number; category: string }[]
export function iconCode(name: string): number | null
export function iconGuess(title: string): string | null
export function iconSearch(query: string): string[]
export function paletteList(): { key: string; label: string; argb: number }[]
export function paletteKey(name: string | null | undefined): string | null
export function foldText(text: string): string
export function demoData(now: number): { records: { kind: Kind; id: string; updatedAt: number; data: object }[]; balance: Balance; feed: DayFeed }
