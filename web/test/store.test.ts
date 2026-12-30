import { beforeEach, describe, expect, it, vi } from 'vitest'
import { LocalDb } from '../src/lib/db'
import { fill } from '../src/lib/demo'
import type { Rec, Task } from '../src/lib/model'
import { Store } from '../src/lib/store.svelte'
import { Sync } from '../src/lib/sync.svelte'

const settle = () => new Promise((r) => setTimeout(r, 20))
let n = 0
let name = ''
let db: LocalDb
let s: Store

beforeEach(async () => {
  name = `t${++n}`
  db = await LocalDb.open(name)
  s = new Store()
  await s.open(db)
})

describe('store', () => {
  it('keeps an edit through a reload, still waiting for the server', async () => {
    const id = s.addTask({ title: 'Podlać kwiaty', notes: undefined })
    await settle()
    const again = new Store()
    await again.open(await LocalDb.open(name))
    expect(again.get('task', id)?.value.title).toBe('Podlać kwiaty')
    expect(again.pending).toBe(1)
  })

  it('takes back and repeats a whole act', () => {
    const a = s.addTask({ title: 'A' })
    s.act('Usunięto', () => { s.remove(s.task(a)!); s.addTask({ title: 'B' }) })
    expect(s.tasks.map((t) => t.value.title)).toEqual(['B'])
    expect(s.undo()).toBe('Usunięto')
    expect(s.tasks.map((t) => t.value.title)).toEqual(['A'])
    s.redo()
    expect(s.tasks.map((t) => t.value.title)).toEqual(['B'])
  })

  it('stamps every edit later than the one before', () => {
    const id = s.addTask({ title: 'A' })
    const at = s.raw('task', id)!.updatedAt
    s.put('task', id, { title: 'B', createdAt: 1 })
    expect(s.raw('task', id)!.updatedAt).toBeGreaterThan(at)
  })

  it('completes one occurrence, and undo brings it back open', () => {
    const id = s.addTask({ title: 'Trening', plannedDate: '2030-01-07', plannedTime: '18:00', repeat: { freq: 'DAILY' } })
    const day = () => s.expand('2030-01-08', '2030-01-08').filter((t) => t.value.plannedDate === '2030-01-08')
    const one = day()[0]
    expect(one.id).toBe(`${id}@2030-01-08`)
    s.act('Zrobione', () => s.setDone(one, true))
    expect(day()).toHaveLength(0)
    expect(s.done).toHaveLength(1)
    s.undo()
    expect(day().map((t) => t.value.title)).toEqual(['Trening'])
    expect(s.done).toHaveLength(0)
  })

  it('ends one occurrence, not the series, when the series itself is ticked', () => {
    const id = s.addTask({ title: 'Trening', plannedDate: '2030-01-07', repeat: { freq: 'DAILY' } })
    expect(s.shownAs(id)).toBe(`${id}@2030-01-07`)
    s.setDone(s.task(id)!, true)
    expect(s.task(id)!.value.completedAt).toBeUndefined()
    expect(s.done.map((t) => t.id)).toEqual([`${id}@2030-01-07`])
    expect(s.shownAs(id)).toBe(`${id}@2030-01-08`)
  })

  it('goes on after an occurrence that was moved first, when days count from the last time', () => {
    const id = s.addTask({ title: 'Podlać kwiaty', plannedDate: '2020-01-07', repeat: { freq: 'WEEKLY', afterDone: true } })
    const today = '2030-01-07', due = () => s.expand(today, today)
    s.edit(due()[0], { ...due()[0].value, plannedDate: '2020-01-09' })
    expect(due().map((t) => t.value.plannedDate)).toEqual(['2020-01-09'])
    s.setDone(due()[0], true)
    expect(s.task(id)!.value.plannedDate! > '2026').toBe(true)
  })

  it('logs a linked rhythm once, and unchecking removes it', () => {
    const r = s.saveRhythm(null, { name: 'Fryzjer', createdAt: 1 })
    const id = s.addTask({ title: 'Fryzjer', rhythmId: r })
    s.setDone(s.task(id)!, true)
    s.setDone(s.task(id)!, true)
    expect(s.events).toHaveLength(1)
    s.setDone(s.task(id)!, false)
    expect(s.events).toHaveLength(0)
  })

  it('moves tasks to the Inbox when their project goes', () => {
    const p = s.ensureProject('Dom')
    expect(s.ensureProject('dom')).toBe(p)
    expect(s.ensureProject('lozko')).toBe(s.ensureProject('Łóżko'))
    const id = s.addTask({ title: 'A', projectId: p })
    s.act('Usunięto', () => s.removeProject(p))
    expect(s.task(id)!.value.projectId).toBeUndefined()
    s.undo()
    expect(s.task(id)!.value.projectId).toBe(p)
  })

  it('does not let an older server record cover a newer edit', () => {
    const id = s.addTask({ title: 'Moje' })
    const mine = s.raw('task', id)!
    const from = (title: string, updatedAt: number): Omit<Rec<Task>, 'dirty'> => ({ kind: 'task', id, deleted: false, updatedAt, value: { title, createdAt: 1 } })
    s.applyRemote([from('Stare', mine.updatedAt - 5)])
    expect(s.task(id)!.value.title).toBe('Moje')
    s.applyRemote([from('Nowe', mine.updatedAt + 5)])
    expect(s.task(id)!.value.title).toBe('Nowe')
    expect(s.pending).toBe(0)
  })
})

describe('sync', () => {
  /** The server's side of the contract, small enough to read: newest wins, every change gets a new seq. */
  function server() {
    const rows = new Map<string, any>()
    let seq = 0
    const put = (r: any) => { const k = `${r.kind}/${r.id}`; if ((rows.get(k)?.updatedAt ?? 0) < r.updatedAt) rows.set(k, { ...r, seq: ++seq }) }
    const answer = (body: unknown, status = 200) => ({ type: 'basic', status, ok: status < 400, json: async () => body })
    const fetch = vi.fn(async (url: string, init?: RequestInit) => {
      if (url === '/api/sync/push') { for (const r of JSON.parse(init!.body as string).records) put(r); return answer({ maxSeq: seq }) }
      if (url.startsWith('/api/sync/pull')) {
        const since = +url.split('=')[1]
        const records = [...rows.values()].filter((r) => r.seq > since).sort((a, b) => a.seq - b.seq)
        return answer({ records, maxSeq: seq, hasMore: false })
      }
      return answer({}, 404)
    })
    return { rows, put, fetch, wipe: () => { rows.clear(); seq = 0 } }
  }

  it('sends what waited, takes what is new, and starts over after a restored backup', async () => {
    const srv = server()
    vi.stubGlobal('fetch', srv.fetch)
    const sync = new Sync(s)
    const id = s.addTask({ title: 'Z laptopa' })
    srv.put({ kind: 'task', id: 'phone', updatedAt: 5, deleted: false, data: { title: 'Z telefonu', createdAt: 1 } })
    await sync.now()
    expect(sync.state).toBe('idle')
    expect(srv.rows.get(`task/${id}`).data.title).toBe('Z laptopa')
    expect(s.pending).toBe(0)
    expect(s.tasks.map((t) => t.value.title).sort()).toEqual(['Z laptopa', 'Z telefonu'])

    srv.wipe()
    srv.put({ kind: 'task', id: 'phone', updatedAt: 9, deleted: false, data: { title: 'Po kopii', createdAt: 1 } })
    await sync.now()
    expect(s.get('task', 'phone')!.value.title).toBe('Po kopii')
  })

  it('keeps edits when offline and asks to sign in when Access says so', async () => {
    const sync = new Sync(s)
    s.addTask({ title: 'A' })
    vi.stubGlobal('fetch', vi.fn(async () => { throw new TypeError('offline') }))
    await sync.now()
    expect([sync.state, s.pending]).toEqual(['offline', 1])
    vi.stubGlobal('fetch', vi.fn(async () => ({ type: 'opaqueredirect', status: 0, ok: false })))
    await sync.now()
    expect([sync.state, s.pending]).toEqual(['signin', 1])
  })
})

describe('demo', () => {
  it('fills the app without anything left to send or to take back', () => {
    const sync = new Sync(s)
    fill(s, sync)
    expect(s.tasks.length).toBeGreaterThan(20)
    expect(s.done.length).toBeGreaterThan(100)
    expect(s.projects.map((p) => p.value.name)).toContain('Dom')
    expect([s.pending, s.canUndo]).toEqual([0, false])
    expect(sync.balance?.balanceMinor).toBe(61_250)
    expect(sync.feed?.school).toHaveLength(2)
  })
})
