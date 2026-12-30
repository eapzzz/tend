import { LocalDb } from './db'
import { demo, fill } from './demo'
import { store } from './store.svelte'
import { Sync } from './sync.svelte'

export const sync = new Sync(store)

export async function startSession() {
  const name = demo ? 'tend-demo' : 'tend'
  const db = await LocalDb.open(name)
  if (demo) await db.clear()
  await store.open(db)
  if (demo) {
    sync.state = 'off'
    fill(store, sync)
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
