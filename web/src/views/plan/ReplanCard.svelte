<script lang="ts">
  import { clock } from '../../lib/clock.svelte'
  import { look, plural } from '../../lib/look.svelte'
  import type { Entry, Task } from '../../lib/model'
  import { fold } from '../../lib/motion'
  import { hue } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import Button from '../../ui/Button.svelte'
  import Icon from '../../ui/Icon.svelte'
  import Replan from './Replan.svelte'

  /** A calm card when things slipped: how many wait, and one way to sort them out. */
  let { missed }: { missed: Entry<Task>[] } = $props()
  const waiting = $derived([...missed, ...look.overdue])
  let later = $state('')
  let from: HTMLElement | undefined = $state()
  const key = $derived(`${clock.today}/${waiting.length}`)
</script>

{#if waiting.length && later !== key}
  <div class="card" transition:fold>
    <div class="top">
      <span class="pile">{#each waiting.slice(0, 4) as e (e.id)}<i style={hue(look.hue(e.value))}><Icon name={look.icon(e.value) ?? 'circle'} size={18} fill /></i>{/each}</span>
      <span><b class="t-row">{waiting.length} {plural(waiting.length, 'zadanie czeka', 'zadania czekają', 'zadań czeka')}</b><span class="t-small">Bez stresu, ułożę je na nowo.</span></span>
    </div>
    <div class="act">
      <Button kind="filled" size="s" icon="event_repeat" onclick={(e) => { from = (e.currentTarget as HTMLElement); ui.replan = true }}>Przeplanuj</Button>
      <Button kind="plain" size="s" onclick={() => (later = key)}>Nie teraz</Button>
    </div>
  </div>
{/if}
{#if ui.replan}<Replan {missed} {from} onclose={() => (ui.replan = false)} />{/if}

<style>
  .card { padding: 16px; margin-bottom: 16px; border-radius: 26px; background: var(--secondary-container); color: var(--on-secondary-container); }
  .top { display: flex; align-items: center; gap: 12px; }
  .top b, .top .t-small { display: block; color: inherit; }
  .t-small { opacity: 0.8; }
  .pile { display: flex; }
  .pile i { width: 36px; height: 36px; display: grid; place-items: center; border-radius: 50%; background: var(--c); color: var(--c-on); box-shadow: 0 0 0 2.5px var(--secondary-container); transition: translate var(--fast); }
  .pile i + i { margin-left: -14px; }
  .card:hover .pile i { translate: 0 -3px; } .card:hover .pile i:nth-child(even) { translate: 0 3px; }
  .act { display: flex; gap: 4px; padding-top: 12px; }
</style>
