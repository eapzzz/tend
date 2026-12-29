<script lang="ts">
  import { flip } from 'svelte/animate'
  import { flipOpts, fold, pop } from '../../lib/motion'
  import Icon from '../../ui/Icon.svelte'
  import Rolling from '../../ui/Rolling.svelte'
  import TaskRow from '../../ui/TaskRow.svelte'
  import type { Section } from './sections'

  let { s, delay = 0 }: { s: Section; delay?: number } = $props()
  let all = $state(false)
  const shown = $derived(s.first && !all ? s.list.slice(0, s.first) : s.list)
  const more = $derived(s.first ? s.list.length - s.first : 0)
</script>

<section style="--d:{delay * 45}ms" out:fold>
  {#if s.title}
    <h2 class="t-section"><span class="cut" style:color={s.color}>{s.title}</span>{#if s.list.length}<span class="n"><Rolling n={s.list.length} /></span>{/if}
      {#if s.action}<button class="tap t-chip act" onclick={s.action.run} transition:pop>{s.action.label}</button>{/if}
    </h2>
  {/if}
  {#each s.exams ?? [] as x (x.subject + x.kind)}<p class="exam t-row"><Icon name="priority_high" size={20} /><span class="cut">{x.kind}: {x.subject}{x.topic ? `, ${x.topic}` : ''}</span></p>{/each}
  <div class="group">
    {#each shown as e (e.id)}<div animate:flip={flipOpts()} in:fold out:fold><TaskRow {e} date={s.date ?? true} project={s.project ?? true} /></div>{/each}
  </div>
  {#if more > 0}<button class="tap more t-chip" onclick={() => (all = !all)}><span class={['turn', { all }]}><Icon name="expand_more" size={20} /></span>{all ? 'Zwiń' : `Jeszcze ${more}`}</button>{/if}
</section>

<style>
  section { padding-bottom: 22px; animation: rise var(--spatial) var(--d) backwards; }
  @keyframes rise { from { transform: translateY(28px); opacity: 0; } }
  h2 { display: flex; align-items: center; gap: 8px; min-height: 36px; padding: 0 4px 6px 12px; color: var(--primary); }
  h2 .cut { transition: color var(--fxslow); }
  .n { color: var(--text3); }
  .act { margin-left: auto; height: 32px; padding: 0 14px; border-radius: 16px; background: var(--secondary-container); color: var(--on-secondary-container); transition: border-radius var(--fast), transform var(--fast); }
  .act:hover { border-radius: 10px; }
  .act:active { transform: scale(0.94); }
  .more { display: inline-flex; align-items: center; gap: 6px; height: 36px; margin-top: 6px; padding: 0 14px 0 10px; border-radius: 18px; color: var(--text2); }
  .turn { display: grid; transition: transform var(--fast); }
  .turn.all { transform: rotate(180deg); }
  .exam { display: flex; align-items: center; gap: 12px; min-height: 50px; padding: 8px 18px; margin-bottom: 2px; border-radius: 16px; background: color-mix(in srgb, var(--error-container) 34%, var(--card)); }
  .exam :global(.icon) { color: var(--error); }
</style>
