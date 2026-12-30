<script lang="ts">
  import { untrack } from 'svelte'
  import { rhythmHue } from '../../lib/life'
  import { shapeOf } from '../../lib/shapes'
  import { store } from '../../lib/store.svelte'
  import { hue, hues } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import Chip from '../../ui/Chip.svelte'
  import Dialog from '../../ui/Dialog.svelte'
  import Hues from '../../ui/Hues.svelte'
  import FormHead from './FormHead.svelte'

  let { id, from }: { id: string; from?: HTMLElement } = $props()
  const was = untrack(() => (id ? store.get('rhythm', id) : undefined))
  let name = $state(was?.value.name ?? '')
  let color = $state(was ? rhythmHue(was) : hues[Math.floor(Math.random() * hues.length)].key)
  let emoji = $state(was?.value.emoji)
  let days = $state(was?.value.reminderDays)
  const after: [number | undefined, string][] = [[undefined, 'zwykły odstęp'], [3, '3 dni'], [7, 'tydzień'], [14, '2 tygodnie'], [30, 'miesiąc'], [90, '3 miesiące'], [180, 'pół roku']]
  const close = () => { ui.form = null }
  function save() {
    if (!name.trim()) return
    const v = { createdAt: Date.now(), ...was?.value, name: name.trim(), hue: color, emoji, reminderDays: days }
    store.act(was ? '' : `Nowy rytm: ${v.name}`, () => { ui.sel = store.saveRhythm(was?.id ?? null, v) })
    ui.done()
  }
</script>

<Dialog bare label={was ? 'Rytm' : 'Nowy rytm'} width={520} {from} onclose={close}>
  <div style={hue(color)}>
    <FormHead bind:name {emoji} onemoji={(e) => (emoji = e)} icon="autorenew" shape={was ? shapeOf(was.id) : 'cookie9'} placeholder="Np. Pranie ręczników" onenter={save} />
    <div class="b">
      <Hues value={color} onpick={(k) => (color = k)} size={44} />
      <div>
        <h3 class="t-section">Pokaż na dziś, gdy minie</h3>
        <div class="chips">{#each after as [n, label] (label)}<Chip {label} small check hue={color} on={days === n} onclick={() => (days = n)} />{/each}</div>
        <p class="t-small">Bez powiadomień. Rytm pojawi się po prostu obok planu dnia.</p>
      </div>
      <div class="act"><Button kind="hue" onclick={save} disabled={!name.trim()}>{was ? 'Zapisz' : 'Dodaj rytm'}</Button></div>
    </div>
  </div>
</Dialog>

<style>
  .b { display: flex; flex-direction: column; gap: 22px; padding: 22px 24px 24px; }
  h3 { padding-bottom: 10px; }
  .chips, .act { display: flex; flex-wrap: wrap; gap: 8px; }
  p { padding: 10px 2px 0; }
</style>
