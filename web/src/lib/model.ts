// The synced records as `core` Model.kt writes them. Fields at their default are absent.

export type Kind = 'task' | 'project' | 'rhythm' | 'rhythm_event' | 'wish' | 'game' | 'prefs'
export const PREFS_ID = 'prefs'

/** ISO local date, "2026-12-29". */
export type Day = string
export type Scope = 'THIS' | 'FUTURE' | 'ALL'

export interface Check { id: string; title: string; done?: boolean }
export interface Alert { anchor: 'START' | 'END'; offsetMin: number }
export interface Repeat { freq: 'DAILY' | 'WEEKLY' | 'MONTHLY'; every?: number; weekdays?: number[]; until?: Day; afterDone?: boolean }

export interface Task {
  title: string
  createdAt: number
  notes?: string
  projectId?: string
  parentId?: string
  /** 1 to 3, absent or 4 for none. */
  priority?: number
  plannedDate?: Day
  plannedTime?: string
  deadline?: Day
  reminderAt?: number
  completedAt?: number
  tags?: string[]
  rhythmId?: string
  emoji?: string
  durationMin?: number
  color?: string
  icon?: string
  checklist?: Check[]
  alerts?: Alert[]
  alertSound?: string
  energy?: number
  repeat?: Repeat
  seriesId?: string
  occurrenceDate?: Day
  link?: string
}

export interface Project { name: string; order?: number; archived?: boolean; hue?: string; emoji?: string }
export interface Rhythm { name: string; createdAt: number; reminderDays?: number; archived?: boolean; hue?: string; emoji?: string; note?: string }
export interface RhythmEvent { rhythmId: string; at: number; note?: string; sourceTaskId?: string }
export interface Wish {
  title: string; createdAt: number; priceMinor?: number; currency?: string; link?: string; note?: string
  purchasedAt?: number; imageUrl?: string; emoji?: string; hue?: string
}
export type GameStatus = 'QUEUED' | 'PLAYING' | 'PAUSED' | 'COMPLETED' | 'DROPPED'
export interface Game {
  title: string; createdAt: number; status?: GameStatus; steamAppId?: number; leftOff?: string; coverUrl?: string
  rating?: number; startedAt?: number; finishedAt?: number; platform?: string; note?: string
}

export interface DayPlan {
  on?: boolean; wake?: string[]; sleepMin?: number
  wakeOn?: Record<Day, string>; bedOn?: Record<Day, number>; fromAlarm?: boolean
}
export interface AppPrefs {
  accent?: string; layout?: 'FULL' | 'SIMPLE' | 'MINIMAL'; defaultAlerts?: Alert[]; firstDayOfWeek?: number
  energyOn?: boolean; energyLimit?: number; morningNote?: boolean; eveningNote?: boolean; gapHints?: boolean
  day?: DayPlan; school?: boolean
}

export interface Kinds {
  task: Task; project: Project; rhythm: Rhythm; rhythm_event: RhythmEvent; wish: Wish; game: Game; prefs: AppPrefs
}

/** One record as this browser holds it. */
export interface Rec<T = unknown> { kind: Kind; id: string; updatedAt: number; deleted: boolean; dirty: boolean; value: T }
/** What the screens draw: a record, or an occurrence of a series that has none yet (updatedAt 0). */
export interface Entry<T> { id: string; updatedAt: number; value: T }

export interface Lesson { start: string; end: string; subject: string; room?: string; change?: 'SUBSTITUTION' | 'CANCELLED'; test?: string }
export interface SchoolDay { date: Day; lessons: Lesson[] }
export interface Exam { date: Day; kind: string; subject: string; topic?: string; time?: string }
export interface DayFeed {
  status: 'ok' | 'stale' | 'error' | 'unconfigured'
  fetchedAt?: number; school?: SchoolDay[]; exams?: Exam[]; wakes?: Record<Day, string>
}
export interface Balance { status: string; balanceMinor?: number; currency?: string; accountName?: string; fetchedAt?: number }
