<script lang="ts">
  import { clock } from '../lib/clock.svelte'
  import { short } from '../lib/dates'
  import { deadlineLabel, durationLabel, look, projectHue } from '../lib/look.svelte'
  import type { Task } from '../lib/model'
  import { priorityHue } from '../lib/theme'
  import Icon from './Icon.svelte'

  /** What a task carries, in the order it matters: priority, deadline, when, where, the small things. */
  let { task: t, date = true, project = true }: { task: Task; date?: boolean; project?: boolean } = $props()
  const p = $derived(project ? look.project(t) : undefined)
  const due = $derived(t.deadline ? deadlineLabel(t.deadline, clock.today) : null)
  const checks = $derived(t.checklist ?? [])
</script>

{#snippet item(icon: string, text: string, color?: string)}
  <span class="it" style:color><Icon name={icon} size={15} fill={!!color} />{#if text}<span class="cut">{text}</span>{/if}</span>
{/snippet}

<span class="meta t-small num">
  {#if priorityHue(t.priority)}{@render item('flag', `P${t.priority}`, `var(--h-${priorityHue(t.priority)})`)}{/if}
  {#if due}{@render item('hourglass_top', due.text, t.completedAt ? 'var(--text3)' : due.color)}{/if}
  {#if t.plannedTime}{@render item('schedule', date && t.plannedDate ? `${short(t.plannedDate, clock.today)} ${t.plannedTime}` : t.plannedTime)}
  {:else if date && t.plannedDate}{@render item('event', short(t.plannedDate, clock.today))}{/if}
  {#if t.durationMin}{@render item('timelapse', durationLabel(t.durationMin))}{/if}
  {#if p}{@render item('folder', p.value.name, `var(--h-${projectHue(p)})`)}{/if}
  {#if checks.length}{@render item('check_box', `${checks.filter((c) => c.done).length}/${checks.length}`)}{/if}
  {#each t.tags ?? [] as tag, i (i)}{@render item('label', tag)}{/each}
  {#if t.repeat || t.seriesId}{@render item('repeat', '')}{/if}
  {#if t.notes}{@render item('sticky_note_2', '')}{/if}
</span>

<style>
  .meta { display: flex; flex-wrap: wrap; gap: 2px 11px; min-width: 0; }
  .it { display: inline-flex; align-items: center; gap: 4px; min-width: 0; max-width: 100%; }
  .meta:empty { display: none; }
</style>
