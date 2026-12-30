import { demoData } from '@tend/core'
import type { Store } from './store.svelte'
import type { Sync } from './sync.svelte'

/** `?demo`: made-up data in a database of its own, nothing sent, nothing of the owner's read or changed. */
export const demo = new URLSearchParams(globalThis.location?.search).has('demo')

/** A real page load, so that no trace of one side is left in memory for the other. */
export async function showDemo(on: boolean) {
  const out = document.getElementById('app')!.animate({ opacity: 0 }, { duration: 180, easing: 'ease-in', fill: 'forwards' })
  addEventListener('pageshow', () => out.cancel()) // the browser may bring this very page back
  await out.finished
  location.assign(on ? '/?demo' : '/')
}

export function fill(store: Store, sync: Sync) {
  const made = demoData(Date.now())
  store.applyRemote(made.records.map((r) => ({ kind: r.kind, id: r.id, updatedAt: r.updatedAt, deleted: false, value: r.data })))
  sync.balance = made.balance
  sync.feed = made.feed
}
