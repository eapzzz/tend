import { moneyLabel, priceCoverage } from '@tend/core'
import { clock } from './clock.svelte'
import { dayOfMs, msOfDay } from './dates'
import { look, type RhythmState } from './look.svelte'
import type { Day, Entry, Game, GameStatus, Rhythm, Wish } from './model'
import { sync } from './session.svelte'
import { api } from './sync.svelte'
import { store } from './store.svelte'
import { autoHue } from './theme'

// Rhythms

export const rhythmHue = (r: Entry<Rhythm>) => r.value.hue ?? autoHue(r.id)
/** How far into its usual interval a rhythm is: 0 just done, 1 the usual time. */
export const freshness = (s: RhythmState) => (s.limit === undefined || s.since === undefined ? undefined : s.since / Math.max(1, s.limit))
export const sinceLabel = (n: number | undefined) => (n === undefined ? 'jeszcze nie' : n === 0 ? 'dziś' : n === 1 ? 'wczoraj' : `${n} dni`)

/** Marks a rhythm as done on [day]; at noon, unless that is today. */
export function logRhythm(r: Entry<Rhythm>, day: Day = clock.today) {
  store.act(`Zapisane: ${r.value.name}`, () => store.logRhythm(r.id, day === clock.today ? Date.now() : msOfDay(day, 720)))
}
export function planRhythm(r: Entry<Rhythm>) {
  store.act(`Na dziś: ${r.value.name}`, () => store.addTask({ title: r.value.name, plannedDate: clock.today, rhythmId: r.id, color: r.value.hue, emoji: r.value.emoji }))
}
export const eventsOf = (id: string) => store.events.filter((e) => e.value.rhythmId === id).sort((a, b) => b.value.at - a.value.at)
export const byDays = (times: number[]) => { const m = new Map<Day, number>(); for (const t of times) { const d = dayOfMs(t); m.set(d, (m.get(d) ?? 0) + 1) } return m }

// Shopping

export const wishHue = (w: Entry<Wish>) => w.value.hue ?? autoHue(w.id)
export const money = (minor: number, currency = 'PLN') => moneyLabel(minor, currency)
/** The balance when there is one worth comparing with. */
export const usable = () => (sync.balance?.balanceMinor !== undefined && ['ok', 'stale'].includes(sync.balance.status) ? sync.balance : undefined)
/** Each wish is compared with the whole balance on its own; nothing is reserved. */
export function coverage(price: number | undefined, currency = 'PLN') {
  const b = usable()
  return b && (b.currency ?? currency) === currency ? priceCoverage(price, b.balanceMinor) : null
}
/** What a card says about its price: "brakuje 86,50 zł". [part] is how much of it the balance covers. */
export function verdict(w: Wish): { text: string; part?: number; ok?: boolean } {
  if (!w.priceMinor) return { text: 'bez ceny' }
  const b = usable(), cur = w.currency ?? 'PLN'
  if (!b) return { text: '' }
  const c = coverage(w.priceMinor, cur)
  if (!c) return { text: 'inna waluta niż konto' }
  return c.shortfall > 0 ? { text: `brakuje ${money(c.shortfall, cur)}`, part: c.percent / 100 } : { text: `zostanie ${money(c.remaining, cur)}`, part: 1, ok: true }
}
/** What a shop's page says about itself; Tend's server reads it, the browser may not. */
export const lookUp = (url: string) => api<{ title?: string; imageUrl?: string; priceMinor?: number; currency?: string }>(`/preview?url=${encodeURIComponent(url)}`)
export const isLink = (s: string) => /^https?:\/\/\S+\.\S+$/i.test(s.trim())
/** An address as a browser can open it; people often leave https:// out. */
export const linkOf = (s: string | undefined) => (!s ? undefined : isLink(s) ? s.trim() : isLink(`https://${s.trim()}`) && !s.includes(':') ? `https://${s.trim()}` : undefined)
/** Shops put their name after the product's. */
export const productName = (title: string) => title.split(' | ')[0].split(' – ')[0].trim()

// Games

export const steamSearch = (term: string) => api<{ id: number; name: string }[]>(`/steam?term=${encodeURIComponent(term)}`)
export const platforms = ['PC', 'Steam Deck', 'PlayStation', 'Switch', 'Xbox', 'Telefon']

export const shelves: { id: string; label: string; icon: string; has: GameStatus[]; empty: string; text: string }[] = [
  { id: 'playing', label: 'Gram', icon: 'sports_esports', has: ['PLAYING', 'PAUSED'], empty: 'Teraz nic nie grasz', text: 'Wylosuj coś z kolejki kostką albo wybierz sam.' },
  { id: 'queue', label: 'Kolejka', icon: 'pending', has: ['QUEUED'], empty: 'Kolejka pusta', text: 'Dodaj gry, na które masz ochotę.' },
  { id: 'done', label: 'Ukończone', icon: 'trophy', has: ['COMPLETED'], empty: 'Jeszcze nic ukończonego', text: 'Ukończone gry trafią tutaj razem z oceną.' },
  { id: 'shelved', label: 'Odłożone', icon: 'bedtime', has: ['DROPPED'], empty: 'Nic odłożonego', text: 'Odłożenie gry to też decyzja. Bez wyrzutów.' },
]
export const statuses: { id: GameStatus; label: string }[] = [{ id: 'QUEUED', label: 'W kolejce' }, { id: 'PLAYING', label: 'Gram' }, { id: 'PAUSED', label: 'Pauza' }, { id: 'COMPLETED', label: 'Ukończona' }, { id: 'DROPPED', label: 'Odłożona' }]
export const statusOf = (g: Game): GameStatus => g.status ?? 'QUEUED'
/** Moving into a status stamps its date once; moving out never erases history. */
export const withStatus = (g: Game, s: GameStatus): Game => ({ ...g, status: s, startedAt: s === 'PLAYING' ? (g.startedAt ?? Date.now()) : g.startedAt, finishedAt: s === 'COMPLETED' ? (g.finishedAt ?? Date.now()) : g.finishedAt })
const steam = (id: number, file: string) => `https://cdn.akamai.steamstatic.com/steam/apps/${id}/${file}.jpg`
/** Pictures to try, best first; older games lack some of them. */
export const coversOf = (g: Game) => [g.coverUrl, g.steamAppId && steam(g.steamAppId, 'library_600x900'), g.steamAppId && steam(g.steamAppId, 'header')].filter((x): x is string => !!x)
export const herosOf = (g: Game) => (g.steamAppId ? [steam(g.steamAppId, 'library_hero'), steam(g.steamAppId, 'header')] : [])
export const steamHeader = (id: number) => steam(id, 'header')

export const dueCount = () => look.dueRhythms.length
