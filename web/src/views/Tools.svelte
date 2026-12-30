<script lang="ts">
  import { clock } from '../lib/clock.svelte'
  import { relativeTime } from '../lib/dates'
  import { showDemo } from '../lib/demo'
  import { mod } from '../lib/keys'
  import { sync } from '../lib/session.svelte'
  import { store } from '../lib/store.svelte'
  import { ui } from '../lib/ui.svelte'
  import Icon from '../ui/Icon.svelte'
  import IconButton from '../ui/IconButton.svelte'

  /** Search, sync and settings: under the dock, or in the corner of every screen on a narrow window. */
  const status = $derived.by(() => {
    if (store.unsaved) return { icon: 'sync_problem', text: 'Przeglądarka nie zapisuje danych na dysku', bad: true }
    switch (sync.state) {
      case 'off': return { icon: 'theater_comedy', text: 'Tryb demo, dane są zmyślone', bad: false }
      case 'busy': return { icon: 'sync', text: 'Synchronizuję', bad: false }
      case 'signin': return { icon: 'login', text: 'Sesja wygasła, zaloguj się ponownie', bad: true }
      case 'offline': return { icon: 'cloud_off', text: store.pending ? `Offline, czeka zmian: ${store.pending}` : 'Offline, wszystko masz tutaj', bad: false }
      default: return { icon: 'cloud_done', text: sync.lastSuccess ? `Zsynchronizowane ${relativeTime(sync.lastSuccess, clock.ms)}` : 'Zsynchronizowane', bad: false }
    }
  })

  function press() {
    if (sync.state === 'off') ui.say('Tryb demo, dane są zmyślone', { icon: 'theater_comedy', action: 'Wyłącz', run: () => showDemo(false) })
    else if (sync.state === 'signin') sync.signIn()
    else sync.now()
  }
</script>

<IconButton icon="search" label="Szukaj i steruj" shortcut="{mod}K" size={44} onclick={() => (ui.palette = true)} />
<button class={['tap sync', { bad: status.bad, busy: sync.state === 'busy' }]} aria-label={status.text} data-tip={status.text} onclick={press}>
  <Icon name={status.icon} size={22} />
  {#if store.pending && sync.state !== 'busy'}<i></i>{/if}
</button>
<IconButton icon="settings" label="Ustawienia" size={44} on={ui.view === 'settings'} onclick={() => ui.go('settings')} />

<style>
  .sync { position: relative; flex: none; width: 44px; height: 44px; display: grid; place-items: center; border-radius: 22px; color: var(--text2); }
  .sync i { position: absolute; right: 9px; top: 9px; width: 8px; height: 8px; border-radius: 50%; background: var(--primary); }
  .bad { color: var(--on-error-container); background: var(--error-container); }
  .busy :global(.icon) { animation: spin 900ms linear infinite; }
  @keyframes spin { to { transform: rotate(-1turn); } }
</style>
