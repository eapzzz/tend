import { addDays, msOfDay } from './dates'
import type { Day, Repeat, Task } from './model'
import type { Store } from './store.svelte'
import type { Sync } from './sync.svelte'

/** A made-up week for `?demo`, previews and tests. Nobody's real data. */
export function fill(s: Store, sync: Sync, today: Day) {
  const d = (n: number) => addDays(today, n)
  const p = (name: string, hue: string, emoji?: string) => s.saveProject(null, { name, hue, emoji, order: s.projects.length })
  const [home, uni, band, trip] = [p('Dom', 'leaf'), p('Biologia', 'forest'), p('Zespół', 'coral'), p('Wyjazd w góry', 'yellow')]
  const t = (title: string, v: Partial<Task> = {}) => s.addTask({ title, ...v })
  const at = (day: number, time: string, durationMin?: number) => ({ plannedDate: d(day), plannedTime: time, durationMin })
  const every = (r: Partial<Repeat>): Repeat => ({ freq: 'DAILY', ...r })

  t('Poranna kawa i plan dnia', { ...at(-7, '07:30', 20), repeat: every({}), color: 'orange' })
  t('Spacer z psem', { ...at(-7, '18:30', 40), repeat: every({}), color: 'leaf' })
  t('Trening', { ...at(-14, '20:00', 60), repeat: every({ freq: 'WEEKLY', weekdays: [1, 2, 4, 5] }), color: 'coral' })
  t('Notatki z genetyki', { ...at(0, '09:00', 90), projectId: uni, priority: 1, deadline: d(1), checklist: [{ id: 'a', title: 'Przeczytać rozdział 4', done: true }, { id: 'b', title: 'Wypisać pojęcia', done: true }, { id: 'c', title: 'Zrobić fiszki' }, { id: 'd', title: 'Powtórka na głos' }], notes: 'Podręcznik jest na półce obok biurka.\nPytania z zeszłego roku: https://example.org/pytania' })
  t('Zadzwonić do dentysty', { ...at(0, '11:00'), priority: 2 })
  t('Próba zespołu', { ...at(0, '14:30', 120), projectId: band })
  t('Obiad u Ani', { ...at(0, '13:00', 60), color: 'yellow' })
  t('Pranie pościeli', { plannedDate: today, projectId: home, durationMin: 15 })
  t('Kupić struny do basu', { plannedDate: today, projectId: band, priority: 3 })
  t('Oddać książki', { plannedDate: today, deadline: today })
  t('Odpisać Marcie', { plannedDate: d(-1), priority: 2 })
  t('Wynieść szkło', { plannedDate: d(-2), projectId: home })

  t('Wykład: ewolucja', { ...at(1, '10:00', 90), projectId: uni })
  t('Basen', { ...at(1, '17:00', 60), color: 'night' })
  t('Kolacja z rodzicami', { ...at(2, '19:00', 120), color: 'red' })
  t('Montaż półek', { ...at(2, '11:00', 90), projectId: home })
  t('Kino', { ...at(3, '20:00', 150), color: 'deepblue' })
  t('Kolokwium z genetyki', { ...at(4, '12:00', 90), projectId: uni, priority: 1 })
  t('Koncert w klubie', { ...at(5, '19:00', 180), projectId: band })
  t('Pakowanie plecaka', { ...at(-1, '16:00', 45), projectId: trip })
  t('Przegląd roweru', { ...at(-2, '15:00', 60), color: 'orange' })
  t('Zakupy na tydzień', { plannedDate: d(1), projectId: home })
  t('Esej o mchach', { projectId: uni, deadline: d(5), durationMin: 120 })
  t('Zarezerwować schronisko', { projectId: trip, priority: 1, deadline: d(2) })
  t('Sprawdzić prognozę', { projectId: trip })
  t('Nowe buty trekkingowe', { projectId: trip })
  t('Setlista na koncert', { projectId: band, priority: 2 })
  t('Naprawić klamkę', { projectId: home })
  t('Pomysł: playlista na drogę')
  t('Zapytać o wolny termin u fryzjera')
  t('Przeczytać artykuł o sieciach grzybni', { tags: ['czytanie'] })
  t('Podziękować Kubie za pomoc')

  const past = (title: string, day: number, time: string, dur: number, v: Partial<Task> = {}) => t(title, { ...at(day, time, dur), completedAt: msOfDay(d(day), 60 * +time.slice(0, 2) + dur), ...v })
  past('Śniadanie i podcast', 0, '08:00', 30, { color: 'orange' })
  for (let i = 1; i < 60; i++) {
    const n = [2, 4, 1, 3, 5, 0, 2, 6, 3][i % 9]
    for (let j = 0; j < n; j++) past(['Nauka', 'Porządki', 'Ćwiczenia na basie', 'Telefon do babci', 'Zakupy', 'Gotowanie'][(i + j) % 6], -i, `${String(9 + j * 2).padStart(2, '0')}:00`, [25, 45, 60, 90][(i * j) % 4], { projectId: [uni, home, band, undefined][(i + j) % 4] })
  }

  const rhythm = (name: string, hue: string, icon: string, days: number[], reminderDays?: number) => {
    const id = s.saveRhythm(null, { name, hue, emoji: icon, createdAt: msOfDay(d(-120)), reminderDays })
    for (const n of days) s.logRhythm(id, msOfDay(d(-n), 11 * 60))
  }
  rhythm('Podlewanie kwiatów', 'leaf', '🪴', [9, 16, 24, 31, 38, 45, 53])
  rhythm('Fryzjer', 'coral', '💈', [31, 62, 95, 128])
  rhythm('Zmiana pościeli', 'night', '🛏️', [6, 20, 35, 48, 62])
  rhythm('Telefon do babci', 'red', '☎️', [3, 9, 17, 24, 30, 38], 7)
  rhythm('Czyszczenie klawiatury', 'yellow', '⌨️', [80])

  const wish = (title: string, zl: number, hue: string, emoji: string, v = {}) => s.saveWish(null, { title, priceMinor: zl * 100, currency: 'PLN', hue, emoji, createdAt: Date.now() - zl, ...v })
  wish('Słuchawki studyjne', 549, 'night', '🎧', { link: 'https://example.org/sluchawki' })
  wish('Lampka na biurko', 129, 'yellow', '💡')
  wish('Plecak 40 l', 420, 'leaf', '🎒', { note: 'Szary, z pokrowcem' })
  wish('Pedał przesteru', 699, 'coral', '🎸')
  wish('Kubek termiczny', 89, 'orange', '☕', { purchasedAt: Date.now() - 9e8 })

  const game = (title: string, status: 'QUEUED' | 'PLAYING' | 'PAUSED' | 'COMPLETED', v = {}) => s.saveGame(null, { title, status, createdAt: Date.now(), platform: 'PC', ...v })
  game('Wyspa Wiatraków', 'PLAYING', { leftOff: 'Trzeci wiatrak, klucz jest w studni', startedAt: msOfDay(d(-12)) })
  game('Ostatni Pociąg', 'PLAYING', { leftOff: 'Rozdział 5, wagon restauracyjny', startedAt: msOfDay(d(-3)) })
  for (const t of ['Mchy i Porosty', 'Latarnik', 'Sad za Rzeką', 'Kosmiczna Poczta', 'Szósty Peron']) game(t, 'QUEUED')
  game('Kraina Kopalni', 'PAUSED', { leftOff: 'Poziom 40' })
  game('Mały Kartograf', 'COMPLETED', { rating: 5, finishedAt: msOfDay(d(-20)) })

  s.savePrefs({ day: { on: true, wake: ['07:00', '07:00', '07:00', '07:00', '07:00', '09:00', '09:00'], sleepMin: 480 } })
  sync.balance = { status: 'ok', balanceMinor: 61_250, currency: 'PLN', accountName: 'Konto', fetchedAt: Date.now() - 240_000 }
  const lesson = (start: string, end: string, subject: string, v = {}) => ({ start, end, subject, ...v })
  sync.feed = {
    status: 'ok', fetchedAt: Date.now(),
    school: [6, 7].map((n) => ({ date: d(n), lessons: [lesson('08:00', '08:45', 'Matematyka', { room: '12' }), lesson('08:55', '09:40', 'Biologia', { room: '4', test: 'Sprawdzian' }), lesson('09:50', '10:35', 'Historia', { change: 'CANCELLED' }), lesson('10:45', '11:30', 'Angielski', { room: '21', change: 'SUBSTITUTION' })] })),
    exams: [{ date: d(7), kind: 'Sprawdzian', subject: 'Biologia', topic: 'Genetyka' }],
  }
}
