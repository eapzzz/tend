import './app.css'
import { mount } from 'svelte'
import App from './App.svelte'
import { undo } from './lib/actions'
import { clock } from './lib/clock.svelte'
import { installSprings } from './lib/motion'
import { demo, showDemo } from './lib/demo'
import { startSession } from './lib/session.svelte'
import { installShapes } from './lib/shapes'
import { store } from './lib/store.svelte'
import { applyTheme } from './lib/theme'
import { installRipples } from './lib/touch'
import { ui } from './lib/ui.svelte'

const calm = matchMedia('(prefers-reduced-motion: reduce)')
installSprings(ui.local.calm || calm.matches)
calm.addEventListener('change', () => installSprings(ui.local.calm || calm.matches))
installShapes()
installRipples()
clock.start()
ui.start()
applyTheme(undefined)

// The data first: the first frame of the app is the real day, not an empty one.
startSession().catch(() => ui.say('Ta przeglądarka nie pozwala zapisywać danych na dysku', { icon: 'sync_problem' })).finally(() => {
  applyTheme(store.prefs.accent)
  store.onAct = (label) => ui.say(label, { action: 'Cofnij', run: undo })
  mount(App, { target: document.getElementById('app')! })
  if (demo) ui.say('Tryb demo, dane są zmyślone', { icon: 'theater_comedy', action: 'Wyłącz', run: () => showDemo(false) })
  // `/?add=kupić mleko jutro`: a search keyword in the browser's address bar, the installed app's menu, or a shared text.
  const words = new URLSearchParams(location.search)
  if (words.has('add')) {
    const text = [words.get('add') || words.get('title'), words.get('link')].filter(Boolean).join(' ')
    words.delete('add'); words.delete('title'); words.delete('link')
    history.replaceState(null, '', `/${words.size ? `?${words}` : ''}${location.hash}`)
    ui.add({}, undefined, text)
  }
  const splash = document.getElementById('splash')!
  requestAnimationFrame(() => requestAnimationFrame(() => { splash.classList.add('gone'); setTimeout(() => splash.remove(), 600) }))
  if (!demo && import.meta.env.PROD) navigator.serviceWorker?.register('/sw.js').catch(() => {})
})
