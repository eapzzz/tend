// Keeps the app's own files, so Tend opens without a network. Data lives in IndexedDB and never comes here.
const PAGE = 'page', FILES = 'files', KEEP = 40

self.addEventListener('install', (e) => {
  self.skipWaiting()
  e.waitUntil((async () => {
    const res = await fetch('/', { credentials: 'same-origin', redirect: 'manual' })
    if (!res.ok) return // not signed in yet; the next visit fills the cache
    await (await caches.open(PAGE)).put('/', res.clone())
    const files = [...new Set((await res.text()).match(/\/assets\/[^"' )]+/g) ?? [])]
    await (await caches.open(FILES)).addAll(files)
  })().catch(() => {}))
})
self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()))

self.addEventListener('fetch', (e) => {
  const url = new URL(e.request.url)
  if (e.request.method !== 'GET' || url.origin !== location.origin) return
  if (e.request.mode === 'navigate' && url.pathname === '/') e.respondWith(page(e.request))
  else if (url.pathname.startsWith('/assets/')) e.respondWith(file(e.request))
})

/** The network first, because only a real page load can bring the sign-in page. */
async function page(req) {
  const cache = await caches.open(PAGE)
  try {
    const res = await fetch(req)
    if (res.ok && res.type === 'basic') await cache.put('/', res.clone())
    return res
  } catch (err) {
    const old = await cache.match('/')
    if (old) return old
    throw err
  }
}

/** Names carry a hash, so a stored file never goes stale; the oldest ones make room. */
async function file(req) {
  const cache = await caches.open(FILES), hit = await cache.match(req)
  if (hit) return hit
  const res = await fetch(req)
  if (res.ok && res.type === 'basic') {
    await cache.put(req, res.clone())
    const all = await cache.keys()
    await Promise.all(all.slice(0, Math.max(0, all.length - KEEP)).map((k) => cache.delete(k)))
  }
  return res
}
