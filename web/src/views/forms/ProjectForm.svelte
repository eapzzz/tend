<script lang="ts">
  import { untrack } from 'svelte'
  import { projectHue } from '../../lib/look.svelte'
  import { store } from '../../lib/store.svelte'
  import { hue, hues } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import Dialog from '../../ui/Dialog.svelte'
  import Hues from '../../ui/Hues.svelte'
  import FormHead from './FormHead.svelte'

  let { id, from }: { id: string; from?: HTMLElement } = $props()
  const was = untrack(() => (id ? store.get('project', id) : undefined))
  let name = $state(was?.value.name ?? '')
  let color = $state(was ? projectHue(was) : hues[store.projects.length % hues.length].key)
  let emoji = $state(was?.value.emoji)
  const close = () => { ui.form = null }
  function save() {
    if (!name.trim()) return
    const known = !was && store.projects.find((p) => p.value.name.toLowerCase() === name.trim().toLowerCase())
    let key = known ? known.id : (was?.id ?? '')
    if (!known) store.act(was ? '' : `Nowy projekt: ${name.trim()}`, () => { key = store.saveProject(was?.id ?? null, { order: store.projects.length, ...was?.value, name: name.trim(), hue: color, emoji }) })
    close()
    if (!was) ui.go('tasks', `p:${key}`)
  }
  function remove() { close(); store.act(`Usunięty projekt: ${was!.value.name}. Zadania zostały`, () => store.removeProject(was!.id)); ui.go('tasks', 'today') }
</script>

<Dialog bare label={was ? 'Projekt' : 'Nowy projekt'} width={480} {from} onclose={close}>
  <div style={hue(color)}>
    <FormHead bind:name {emoji} onemoji={(e) => (emoji = e)} icon="folder" shape="cookie6" placeholder="Nazwa projektu" onenter={save} />
    <div class="b">
      <Hues value={color} onpick={(k) => (color = k)} size={44} />
      <div class="act">
        <Button kind="hue" onclick={save} disabled={!name.trim()}>{was ? 'Zapisz' : 'Utwórz'}</Button>
        {#if was}
          <Button icon={was.value.archived ? 'unarchive' : 'archive'} onclick={() => { close(); store.act(was.value.archived ? `Przywrócony projekt: ${name}` : `W archiwum: ${name}`, () => store.saveProject(was.id, { ...was.value, archived: !was.value.archived || undefined })); if (!was.value.archived) ui.go('tasks', 'today') }}>{was.value.archived ? 'Przywróć' : 'Archiwizuj'}</Button>
          <Button kind="danger" icon="delete" onclick={remove}>Usuń</Button>
        {/if}
      </div>
    </div>
  </div>
</Dialog>

<style>
  .b { display: flex; flex-direction: column; gap: 22px; padding: 22px 24px 24px; }
  .act { display: flex; flex-wrap: wrap; gap: 8px; }
</style>
