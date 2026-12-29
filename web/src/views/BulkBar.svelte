<script lang="ts">
  import { changeMany, count, finishMany, place, trash } from '../lib/actions'
  import type { Entry, Task } from '../lib/model'
  import { pop } from '../lib/motion'
  import { store } from '../lib/store.svelte'
  import { ui } from '../lib/ui.svelte'
  import IconButton from '../ui/IconButton.svelte'
  import PickDate from '../ui/pick/PickDate.svelte'
  import PickProject from '../ui/pick/PickProject.svelte'
  import PickTags from '../ui/pick/PickTags.svelte'
  import Popover from '../ui/Popover.svelte'
  import Priority from '../ui/Priority.svelte'
  import Rolling from '../ui/Rolling.svelte'

  /** Material's floating toolbar: what can be done to all the picked tasks at once. */
  const list = $derived([...ui.picked].flatMap((id): Entry<Task>[] => { const e = store.task(id); return e ? [e] : [] }))
  let menu: 'date' | 'priority' | 'project' | 'tags' | null = $state(null)
  let anchor: HTMLElement | undefined = $state()
  const open = (m: NonNullable<typeof menu>) => (e: Event) => { anchor = e.currentTarget as HTMLElement; menu = menu === m ? null : m }
  const run = (f: () => void) => { menu = null; f(); ui.picked.clear() }
  const shared = $derived(list.length ? (list[0].value.tags ?? []).filter((t) => list.every((e) => e.value.tags?.includes(t))) : [])
</script>

{#if list.length}
  <div class="bar" role="toolbar" aria-label="Wybrane zadania" transition:pop={{ from: 0.7, y: 70, spring: 'spatial' }}>
    <IconButton icon="close" label="Odznacz" shortcut="Esc" onclick={() => ui.picked.clear()} />
    <span class="t-chip n"><Rolling n={list.length} /></span>
    <span class="sep"></span>
    <IconButton icon="check" label="Zrobione" shortcut="Spacja" size={46} onclick={() => run(() => finishMany(list))} />
    <IconButton icon="event" label="Dzień" size={46} on={menu === 'date'} onclick={open('date')} />
    <IconButton icon="flag" label="Priorytet" size={46} on={menu === 'priority'} onclick={open('priority')} />
    <IconButton icon="folder" label="Projekt" size={46} on={menu === 'project'} onclick={open('project')} />
    <IconButton icon="label" label="Tagi" size={46} on={menu === 'tags'} onclick={open('tags')} />
    <IconButton icon="delete" label="Usuń" shortcut="Delete" size={46} onclick={() => run(() => trash(list))} />
    {#if menu}
      {#key menu}
        <Popover {anchor} onclose={() => (menu = null)} side="top" align="center">
          {#if menu === 'date'}<PickDate value={undefined} none="" onpick={(d) => run(() => place(list, d))} /><button class="tap none t-chip" onclick={() => run(() => place(list, undefined))}>Bez dnia</button>
          {:else if menu === 'priority'}<div style="width:300px"><Priority value={undefined} onpick={(p) => run(() => changeMany(list, (t) => ({ ...t, priority: p }), p ? `Priorytet P${p}: ${count(list.length)}` : `Bez priorytetu: ${count(list.length)}`))} /></div>
          {:else if menu === 'project'}<PickProject value={list.every((e) => e.value.projectId === list[0].value.projectId) ? list[0]?.value.projectId : ''} onpick={(p) => run(() => changeMany(list, (t) => ({ ...t, projectId: p }), p ? `Do projektu ${store.get('project', p)?.value.name}: ${count(list.length)}` : `Bez projektu: ${count(list.length)}`))} />
          {:else}<PickTags value={shared} onchange={(tags) => changeMany(list, (t) => ({ ...t, tags: [...new Set([...(t.tags ?? []).filter((x) => !shared.includes(x)), ...tags])] }), `Tagi: ${count(list.length)}`)} />{/if}
        </Popover>
      {/key}
    {/if}
  </div>
{/if}

<style>
  .bar { position: fixed; z-index: 8; left: 0; right: 0; bottom: 26px; margin: auto; width: max-content; display: flex; align-items: center; gap: 4px; height: 66px; padding: 0 12px; border-radius: 33px; background: var(--primary-container); color: var(--on-primary-container); box-shadow: var(--shadow); --text2: var(--on-primary-container); --text: var(--on-primary-container); }
  .n { font-size: 17px; min-width: 18px; text-align: center; }
  .sep { width: 1px; height: 28px; margin: 0 8px; background: currentColor; opacity: 0.2; }
  .none { display: flex; align-items: center; justify-content: center; width: 100%; height: 42px; margin-top: 6px; border-radius: 21px; color: var(--on-surface-variant); }
  .bar :global(.layer) { --text: var(--on-surface); --text2: var(--on-surface-variant); color: var(--on-surface); }
  @media (max-width: 899px) { .bar { bottom: 96px; } }
  @media (max-width: 480px) { .bar { gap: 0; padding: 0 6px; } .sep { margin: 0 2px; } .bar > :global(.ib) { width: 43px !important; } }
</style>
