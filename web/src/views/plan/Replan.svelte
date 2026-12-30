<script lang="ts">
  import { replanPlace } from '@tend/core'
  import { SvelteSet } from 'svelte/reactivity'
  import { count } from '../../lib/actions'
  import { clock } from '../../lib/clock.svelte'
  import { addDays, hhmm, minutesOf, short } from '../../lib/dates'
  import { look } from '../../lib/look.svelte'
  import type { Entry, Task } from '../../lib/model'
  import { store } from '../../lib/store.svelte'
  import { hue } from '../../lib/theme'
  import Button from '../../ui/Button.svelte'
  import Dialog from '../../ui/Dialog.svelte'
  import Empty from '../../ui/Empty.svelte'
  import Icon from '../../ui/Icon.svelte'
  import Segmented from '../../ui/Segmented.svelte'
  import { slots } from './day'

  /** Replan as one decision: pick where the slipped tasks go, see each new time before you agree. */
  let { missed, from, onclose }: { missed: Entry<Task>[]; from?: HTMLElement; onclose: () => void } = $props()
  type Target = 'now' | 'tomorrow' | 'inbox'
  let target: Target = $state('now')
  // The list as it was when the dialog opened; it must not move while you decide.
  // svelte-ignore state_referenced_locally
  const all = [...missed, ...look.overdue]
  const today = clock.today, now = clock.minute
  const picked = new SvelteSet(all.map((e) => e.id))
  const movable = (e: Entry<Task>) => target === 'now' || !e.value.seriesId
  const chosen = $derived(all.filter((e) => picked.has(e.id) && movable(e)))
  const busy = slots(look.on(today), today, today, now).filter((s) => !s.done && !all.some((e) => e.id === s.e.id))
  const placed = $derived.by(() => {
    if (target !== 'now') return new Map<string, number | null>()
    const r = replanPlace(chosen.map((e) => e.id), chosen.map((e) => (e.value.plannedTime ? minutesOf(e.value.plannedTime) : 0)), chosen.map((e) => e.value.durationMin ?? 15), busy.map((b) => b.start), busy.map((b) => b.len), Math.max(now, look.bounds(today)?.wakeMin ?? 0))
    return new Map(chosen.map((e, i) => [e.id, r[i]]))
  })
  function becomes(e: Entry<Task>): string {
    if (!movable(e)) return 'powtarza się, zostaje'
    if (!picked.has(e.id)) return 'zostaje'
    if (target === 'inbox') return 'do Inboxu'
    const at = placed.get(e.id)
    return target === 'now' && at != null ? hhmm(at) : 'jutro'
  }
  function go() {
    const list = chosen
    const tomorrow = addDays(today, 1), wake = hhmm(look.bounds(tomorrow)?.wakeMin ?? 0)
    store.act(`Przeplanowane: ${count(list.length)}`, () => list.forEach((e) => {
      const at = placed.get(e.id)
      const t = e.value
      store.edit(e, target === 'inbox' ? { ...t, plannedDate: undefined, plannedTime: undefined } : target === 'now' && at != null ? { ...t, plannedDate: today, plannedTime: hhmm(at) } : { ...t, plannedDate: tomorrow, plannedTime: t.plannedTime && t.plannedTime < wake ? wake : t.plannedTime })
    }))
    onclose()
  }
</script>

<Dialog title="Przeplanuj" {from} {onclose}>
  {#if !all.length}<Empty icon="task_alt" title="Nic nie czeka" text="Wszystko jest na swoim miejscu." />
  {:else}
  <Segmented full label="Dokąd" value={target} onpick={(v) => (target = v)} options={[{ value: 'now', label: 'Od teraz', icon: 'schedule' }, { value: 'tomorrow', label: 'Jutro', icon: 'today' }, { value: 'inbox', label: 'Do Inboxu', icon: 'inbox' }]} />
  <div class="group">
    {#each all as e, i (e.id)}
      {const ok = $derived(movable(e))}
      {const on = $derived(picked.has(e.id) && ok)}
      <button class={['tap r', { on }]} disabled={!ok} style="{hue(look.hue(e.value))};--i:{i}" onclick={() => (picked.has(e.id) ? picked.delete(e.id) : picked.add(e.id))}>
        <span class="box"><Icon name="check" size={18} weight={700} /></span>
        <span class="t"><span class="t-row cut">{e.value.title}</span><span class="t-small">{e.value.plannedDate === today ? e.value.plannedTime : short(e.value.plannedDate!, today)}</span></span>
        {#key becomes(e)}<span class="to t-chip num">{becomes(e)}</span>{/key}
      </button>
    {/each}
  </div>
  {/if}
  {#snippet foot()}{#if all.length}<Button kind="filled" size="l" icon="event_repeat" disabled={!chosen.length} onclick={go}>{chosen.length ? `Przeplanuj ${count(chosen.length)}` : 'Nic nie zaznaczone'}</Button>{:else}<Button kind="filled" size="l" onclick={onclose}>Dobrze</Button>{/if}{/snippet}
</Dialog>

<style>
  .group { margin-top: 16px; }
  .r { display: flex; align-items: center; gap: 14px; min-height: 58px; padding: 8px 18px 8px 14px; animation: up var(--spatial) backwards; animation-delay: calc(var(--i) * 25ms); }
  @keyframes up { from { transform: translateY(14px); opacity: 0; } }
  .box { width: 28px; height: 28px; display: grid; place-items: center; background: var(--control); color: transparent; border-radius: 10px; transition: background-color var(--fx), border-radius var(--fast), color var(--fx); flex: none; }
  .on .box { background: var(--c); color: var(--c-on); border-radius: 14px; }
  .t { flex: 1; min-width: 0; display: flex; flex-direction: column; }
  .to { color: var(--text3); animation: to var(--fast); }
  .on .to { color: var(--primary); }
  @keyframes to { from { transform: translateY(12px); opacity: 0; } }
</style>
