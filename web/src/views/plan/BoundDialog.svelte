<script lang="ts">
  import { dayBounds } from '@tend/core'
  import { hhmm } from '../../lib/dates'
  import { durationLabel } from '../../lib/look.svelte'
  import type { Day } from '../../lib/model'
  import { sync } from '../../lib/session.svelte'
  import { store } from '../../lib/store.svelte'
  import Button from '../../ui/Button.svelte'
  import Dialog from '../../ui/Dialog.svelte'
  import TimeWheel from '../../ui/TimeWheel.svelte'

  /** Moves this day's wake-up or bedtime; the weekly plan lives in Ustawienia. */
  let { wake, day, title, onclose }: { wake: boolean; day: Day; title: string; onclose: () => void } = $props()
  const plan = $derived(store.prefs.day)
  const b = $derived(dayBounds(plan, day, sync.feed?.wakes ?? {}))
  // svelte-ignore state_referenced_locally
  let pick = $state(Math.round(((wake ? b.wakeMin : b.bedMin) % 1440) / 5) * 5)
  const moved = $derived(wake ? day in (plan.wakeOn ?? {}) : b.bedMoved)
  const text = $derived(!wake ? `Domyślnie ${durationLabel(plan.sleepMin)} snu przed następną pobudką. Zmiana dotyczy tylko tego dnia.`
    : { ALARM: 'Godzina prawdziwego budzika. Zmiana tutaj dotyczy tylko tego dnia.', MOVED: 'Przesunięta na ten dzień.', PLAN: 'Z planu tygodnia. Zmiana dotyczy tylko tego dnia.' }[b.wakeFrom])

  function save(value: number | null) {
    const { [day]: _w, ...wakes } = plan.wakeOn ?? {}
    const { [day]: _b, ...beds } = plan.bedOn ?? {}
    const next = wake ? { ...plan, wakeOn: value === null ? wakes : { ...wakes, [day]: hhmm(value) } }
      : { ...plan, bedOn: value === null ? beds : { ...beds, [day]: value < b.wakeMin ? value + 1440 : value } }
    store.act(wake ? 'Pobudka przestawiona' : 'Pora snu przestawiona', () => store.savePrefs({ day: next }))
    onclose()
  }
</script>

<Dialog {title} {onclose} width={420}>
  <p class="t-meta">{text}</p>
  <TimeWheel value={pick} onchange={(v) => (pick = v)} />
  {#snippet foot()}
    {#if moved}<Button kind="plain" onclick={() => save(null)}>Przywróć z planu</Button>{/if}
    <Button kind="filled" icon={wake ? 'wb_twilight' : 'bedtime'} onclick={() => save(pick)}>Ustaw na ten dzień</Button>
  {/snippet}
</Dialog>

<style>
  p { padding: 0 6px 14px; }
</style>
