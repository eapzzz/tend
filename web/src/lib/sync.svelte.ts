import type { LocalDb } from './db'
import type { Balance, DayFeed, Kind, Rec } from './model'
import type { Store } from './store.svelte'

interface Wire { kind: Kind; id: string; updatedAt: number; deleted?: boolean; seq?: number; data?: unknown }
interface Pull { records: Wire[]; maxSeq: number; hasMore: boolean }

/** Cloudflare Access wants a fresh sign-in; only a page load can do that. */
export class SignInNeeded extends Error {}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  // Access answers scripts with 401 instead of a redirect when it sees this header.
  const res = await fetch(`/api${path}`, { redirect: 'manual', ...init, headers: { 'X-Requested-With': 'XMLHttpRequest', ...(init.body ? { 'Content-Type': 'application/json' } : {}) } })
  if (res.type === 'opaqueredirect' || res.status === 401 || res.status === 403) throw new SignInNeeded()
  if (!res.ok) throw new Error(`HTTP ${res.status}`)
  return res.json()
}

const BATCH = 200

/** Pushes what changed here, pulls what changed elsewhere; the server's event stream says when to look. */
export class Sync {
  state: 'idle' | 'busy' | 'offline' | 'signin' | 'off' = $state('idle')
  lastSuccess: number | undefined = $state()
  balance: Balance | undefined = $state.raw()
  feed: DayFeed | undefined = $state.raw()
  private cursor = 0
  private again = false
  private timer?: ReturnType<typeof setTimeout>
  private events?: EventSource
  private wait = 2000

  constructor(private store: Store) {}
  private db?: LocalDb

  async start(db: LocalDb) {
    this.db = db
    ;[this.cursor, this.lastSuccess, this.balance, this.feed] = [(await db.get<number>('cursor')) ?? 0, await db.get<number>('lastSync'), await db.get<Balance>('balance'), await db.get<DayFeed>('feed')]
    this.store.onWrite = () => this.soon()
    addEventListener('online', () => { this.now(); this.listen() })
    addEventListener('offline', () => { this.state = 'offline' })
    document.addEventListener('visibilitychange', () => { if (!document.hidden) { this.now(); this.outside() } })
    // The stream can die silently behind a proxy; this is the slow safety net.
    setInterval(() => { if (!document.hidden) this.now() }, 60_000)
    setInterval(() => { if (!document.hidden) this.outside() }, 10 * 60_000)
    this.listen()
    this.outside()
    await this.now()
  }

  soon() { clearTimeout(this.timer); this.timer = setTimeout(() => this.now(), 350) }

  async now(): Promise<void> {
    if (this.state === 'off') return
    if (this.state === 'busy') { this.again = true; return }
    this.state = 'busy'
    try {
      do { this.again = false; await this.push(); await this.pull() } while (this.again)
      this.lastSuccess = Date.now()
      this.db?.set('lastSync', this.lastSuccess)
      this.state = 'idle'
    } catch (e) {
      this.state = e instanceof SignInNeeded ? 'signin' : 'offline'
    }
  }

  private async push() {
    for (;;) {
      const batch = this.store.dirty().slice(0, BATCH)
      if (!batch.length) return
      const records: Wire[] = batch.map((r) => ({ kind: r.kind, id: r.id, updatedAt: r.updatedAt, deleted: r.deleted, data: r.value }))
      await api('/sync/push', { method: 'POST', body: JSON.stringify({ records }) })
      await this.store.markClean(batch.map((r) => ({ ...r })))
    }
  }

  private async pull() {
    for (;;) {
      const page = await api<Pull>(`/sync/pull?since=${this.cursor}`)
      // The server came back from a backup: it knows less than we have seen, so read everything again.
      if (page.maxSeq < this.cursor) { this.cursor = 0; continue }
      this.store.applyRemote(page.records.map((r): Omit<Rec, 'dirty'> => ({ kind: r.kind, id: r.id, updatedAt: r.updatedAt, deleted: r.deleted ?? false, value: r.data ?? {} })))
      this.cursor = page.maxSeq
      await this.db?.set('cursor', this.cursor)
      if (!page.hasMore) return
    }
  }

  /** The account balance, school and wake-ups: read only, from outside Tend, the last answer kept. */
  private outside() {
    if (this.state === 'off') return
    api<Balance>('/balance').then((b) => { if (b.balanceMinor !== undefined || !this.balance) { this.balance = b; this.db?.set('balance', b) } else this.balance = { ...this.balance, status: b.status } }).catch(() => {})
    api<DayFeed>('/day').then((f) => { this.feed = f; this.db?.set('feed', f) }).catch(() => {})
  }

  private listen() {
    this.events?.close()
    const es = (this.events = new EventSource('/api/events'))
    es.onopen = () => { this.wait = 2000 }
    es.onmessage = (e) => { if (Number(e.data) > this.cursor) this.now() }
    es.onerror = () => {
      if (es.readyState !== EventSource.CLOSED) return // it reconnects by itself
      setTimeout(() => { if (this.events === es) this.listen() }, this.wait)
      this.wait = Math.min(this.wait * 2, 60_000)
    }
  }

  signIn() { location.href = '/' }
}
