import { upcomingAlerts } from '@tend/core'
import { clock } from './clock.svelte'
import { addDays } from './dates'
import { store } from './store.svelte'
import { ui } from './ui.svelte'

/** The switch in the settings; the browser asks its own question first. */
export async function askToNotify(on: boolean) {
  if (!on) return ui.set('notify', false)
  if (!('Notification' in window)) return ui.say('Ta przeglądarka nie umie pokazywać powiadomień', { icon: 'notifications_off' })
  const ok = (await Notification.requestPermission()) === 'granted'
  ui.set('notify', ok)
  if (!ok) ui.say('Przeglądarka blokuje powiadomienia z tej strony. Odblokujesz je przy adresie', { icon: 'notifications_off' })
}

/** Shows the reminders that came due since the last look. The phone is the one that rings for sure; this helps while the page is open. */
export function watchAlerts() {
  let last = Date.now()
  $effect(() => {
    const now = clock.ms
    if (!ui.local.notify || !('Notification' in window) || Notification.permission !== 'granted') { last = now; return }
    const tasks = store.expand(addDays(clock.today, -1), addDays(clock.today, 1)).map((e) => ({ id: e.id, task: e.value }))
    // After sleep only the last minutes matter; an hour-old reminder is noise.
    for (const a of upcomingAlerts(tasks, store.prefs.defaultAlerts, Math.max(last, now - 5 * 60_000), now)) {
      const n = new Notification(a.title, { body: a.text, tag: `${a.id}-${a.at}`, icon: '/icon-192.png' })
      n.onclick = () => { focus(); ui.show(a.id); n.close() }
    }
    last = now
  })
}
