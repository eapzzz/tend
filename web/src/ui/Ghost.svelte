<script lang="ts">
  import { drag } from '../lib/drag.svelte'
  import { look } from '../lib/look.svelte'
  import { hue } from '../lib/theme'
  import Icon from './Icon.svelte'

  const own = (n: HTMLElement) => { n.showPopover?.(); drag.ghost = n; drag.draw(0); return () => { drag.ghost = null } }
</script>

{#if drag.list.length}
  {const t = $derived(drag.list[0].value)}
  <div popover="manual" class="ghost" style="width:{drag.size.w}px;{hue(look.hue(t))}" {@attach own}>
    {#if drag.list.length > 1}<span class="under"></span><span class="count t-chip num">{drag.list.length}</span>{/if}
    <span class="body">
      <span class="ic"><Icon name={look.icon(t) ?? 'circle'} size={20} fill /></span>
      <span class="txt">
        <span class="t-row cut">{t.title}</span>
        <span class={['hint t-small num', { show: drag.hint }]}><span class="cut">{drag.hint ?? ''}</span></span>
      </span>
    </span>
  </div>
{/if}

<style>
  .ghost { position: fixed; left: 0; top: 0; pointer-events: none; transform-origin: 30% 30%; will-change: transform; }
  .body { position: relative; display: flex; align-items: center; gap: 10px; min-height: 48px; padding: 5px 16px 5px 5px; border-radius: 24px; background: var(--c-box); color: var(--c-onbox); box-shadow: 0 18px 40px #0009; }
  .ic { width: 38px; height: 38px; display: grid; place-items: center; border-radius: 50%; background: var(--c); color: var(--c-on); flex: none; }
  .txt { display: flex; flex-direction: column; min-width: 0; line-height: 1.15; }
  .hint { color: inherit; opacity: 0; height: 0; transition: height var(--fast), opacity var(--fx); font-weight: 700; display: flex; }
  .hint.show { height: 17px; opacity: 0.9; }
  .under { position: absolute; inset: 6px -4px -5px 6px; border-radius: 24px; background: var(--c-box); filter: brightness(0.75); transform: rotate(2.5deg); }
  .count { position: absolute; z-index: 1; right: -8px; top: -8px; min-width: 24px; height: 24px; padding: 0 7px; border-radius: 12px; background: var(--primary); color: var(--on-primary); display: grid; place-items: center; }
  :global(.dragging), :global(.dragging *) { cursor: grabbing !important; user-select: none !important; }
</style>
