import { clock } from './clock.svelte'
import { LocalDb } from './db'
import { store } from './store.svelte'
import { Sync } from './sync.svelte'

export const sync = new Sync(store)
/** `?demo` shows made-up data in a database of its own and never syncs. */
export const demo = new URLSearchParams(globalThis.location?.search).has('demo')

export async function startSession() {
  const name = demo ? 'tend-demo' : 'tend'
  const db = await LocalDb.open(name)
  if (demo) await db.clear()
  await store.open(db)
  if (demo) {
    sync.state = 'off'
    ;(await import('./demo')).fill(store, sync, clock.today)
    store.forget()
  } else {
    store.share(name)
    sync.start(db)
    navigator.storage?.persist?.()
  }
}

/** Forgets this browser's copy and ends the Cloudflare Access session. */
export async function leaveBrowser() {
  sync.state = 'off'
  await (await LocalDb.open('tend')).clear()
  localStorage.removeItem('tend')
  location.href = '/cdn-cgi/access/logout'
}
