import type { Kind, Rec } from './model'

/** This browser's copy: records with a dirty mark, and a few loose values (cursor, last balance, last feed). */
export class LocalDb {
  private constructor(private db: IDBDatabase) {}

  static open(name: string): Promise<LocalDb> {
    return new Promise((ok, fail) => {
      const req = indexedDB.open(name, 1)
      req.onupgradeneeded = () => {
        req.result.createObjectStore('records', { keyPath: ['kind', 'id'] })
        req.result.createObjectStore('meta')
      }
      req.onsuccess = () => ok(new LocalDb(req.result))
      req.onerror = () => fail(req.error)
    })
  }

  private run<T>(store: string, mode: IDBTransactionMode, work: (s: IDBObjectStore) => IDBRequest<T> | void): Promise<T> {
    return new Promise((ok, fail) => {
      const tx = this.db.transaction(store, mode)
      const req = work(tx.objectStore(store))
      // Only a finished transaction is on disk; a finished request is not.
      tx.oncomplete = () => ok(req?.result as T)
      tx.onerror = tx.onabort = () => fail(tx.error)
    })
  }

  all(): Promise<Rec[]> { return this.run('records', 'readonly', (s) => s.getAll()) }
  save(recs: Rec[]): Promise<void> { return this.run('records', 'readwrite', (s) => { recs.forEach((r) => s.put(r)) }) }

  /** Clean unless the record was edited again meanwhile. */
  markClean(sent: { kind: Kind; id: string; updatedAt: number }[]): Promise<void> {
    return this.run('records', 'readwrite', (s) => {
      for (const r of sent) {
        const get = s.get([r.kind, r.id])
        get.onsuccess = () => { if (get.result?.updatedAt === r.updatedAt) s.put({ ...get.result, dirty: false }) }
      }
    })
  }

  get<T>(key: string): Promise<T | undefined> { return this.run('meta', 'readonly', (s) => s.get(key)) as Promise<T | undefined> }
  set(key: string, value: unknown): Promise<void> { return this.run('meta', 'readwrite', (s) => { s.put(value, key) }) }
  clear(): Promise<void> { return this.run('records', 'readwrite', (s) => { s.clear() }).then(() => this.run('meta', 'readwrite', (s) => { s.clear() })) }
}
