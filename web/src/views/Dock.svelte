<script lang="ts">
  import { trash } from '../lib/actions'
  import { drag, spot } from '../lib/drag.svelte'
  import { ui, VIEWS } from '../lib/ui.svelte'
  import Icon from '../ui/Icon.svelte'
  import Tools from './Tools.svelte'

  let hot = $state(false)
  const at = $derived(VIEWS.findIndex((v) => v.id === ui.view))
  let last = -1
  let down = $state(true)
  $effect.pre(() => { if (at >= 0) { down = at >= last; last = at } })
</script>

<nav aria-label="Główna nawigacja">
  <button
    class={['tap fab', { trash: drag.on, hot }]} aria-label="Dodaj zadanie" data-tip="Dodaj" data-key="N"
    onclick={() => ui.add()}
    {@attach spot({ over: () => { hot = true; return 'Usuń' }, leave: () => (hot = false), drop: (l) => trash(l) })}
  >
    <span class="a"><Icon name="add" size={30} weight={600} /></span>
    <span class="b"><Icon name="delete" size={28} fill /></span>
  </button>

  <div class="dock" style:--n={VIEWS.length}>
    {#if at >= 0}<span class={['mark', { down }]} style="--i:{at}"></span>{/if}
    {#each VIEWS as v, i (v.id)}
      <button data-view={v.id} class={["tap item", { on: i === at }]} aria-current={i === at ? 'page' : undefined} onclick={() => ui.go(v.id)} data-tip={ui.narrow ? undefined : v.label} data-key={v.key}>
        <Icon name={v.icon} size={26} fill={i === at} />
        <span class="lab">{v.label}</span>
      </button>
    {/each}
  </div>

  {#if !ui.narrow}<div class="end"><Tools /></div>{/if}
</nav>

<style>
  nav { display: flex; flex-direction: column; align-items: center; justify-content: space-between; padding: 16px 0; min-height: 0; z-index: 5; }
  .fab {
    width: 64px; height: 64px; flex: none; display: grid; place-items: center; border-radius: 22px; background: var(--primary); color: var(--on-primary); box-shadow: 0 6px 18px #0005;
    transition: border-radius var(--fast), background-color var(--fx), color var(--fx), transform var(--fast), opacity var(--fx);
  }
  .fab:hover { border-radius: 28px; }
  .fab:hover .a { transform: rotate(90deg); }
  .fab:active { transform: scale(0.9); border-radius: 18px; }
  .fab > span { grid-area: 1 / 1; display: grid; transition: transform var(--fast), opacity var(--fx); }
  .b { transform: scale(0) rotate(-60deg); opacity: 0; }
  .trash { background: var(--error-container); color: var(--on-error-container); border-radius: 32px; transform: scale(1.08); }
  .trash .a, .trash:hover .a { transform: scale(0) rotate(60deg); opacity: 0; }
  .trash .b { transform: none; opacity: 1; }
  .hot { background: var(--error); color: var(--on-error); transform: scale(1.3); border-radius: 24px; }
  .hot .b { animation: shiver 300ms infinite alternate ease-in-out; }
  @keyframes shiver { from { transform: rotate(-8deg); } to { transform: rotate(8deg); } }

  .dock { position: relative; display: flex; flex-direction: column; padding: 8px; border-radius: 38px; background: var(--primary-container); isolation: isolate; --h: 64px; }
  .item { width: 60px; height: var(--h); display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px; border-radius: 30px; color: var(--on-primary-container); transition: color var(--fx), transform var(--fast); }
  .item :global(.icon) { transition: transform var(--fast), font-variation-settings var(--fx); }
  .item:hover :global(.icon) { transform: translateY(-1px) scale(1.12); }
  .item:active :global(.icon) { transform: scale(0.85); }
  .lab { font-size: 11px; font-weight: 750; font-stretch: 105%; --rond: 60; letter-spacing: 0.005em; }
  .on { color: var(--on-primary); }
  .mark {
    position: absolute; z-index: -1; left: 8px; right: 8px; border-radius: 30px; background: var(--primary);
    top: calc(8px + var(--i) * var(--h)); bottom: calc(8px + (var(--n) - 1 - var(--i)) * var(--h));
    /* The leading edge runs ahead, the trailing one catches up: the mark stretches on its way. */
    transition: top var(--fast), bottom var(--spatial);
  }
  .mark.down { transition: top var(--spatial), bottom var(--fast); }

  .end { display: flex; flex-direction: column; align-items: center; gap: 4px; }
  @media (max-height: 760px) { .dock { --h: 56px; } }
  @media (max-height: 660px) { .lab { display: none; } .dock { --h: 48px; } }

  @media (max-width: 899px) {
    nav { position: fixed; left: 12px; right: 12px; bottom: 12px; padding: 0; flex-direction: row; justify-content: center; gap: 10px; pointer-events: none; }
    nav > * { pointer-events: auto; }
    .fab { order: 2; }
    .dock { flex-direction: row; padding: 6px; border-radius: 32px; --w: min(56px, (100vw - 110px) / var(--n)); }
    .item { width: var(--w); height: 52px; }
    .lab { display: none; }
    .mark { top: 6px; bottom: 6px; left: calc(6px + var(--i) * var(--w)); right: calc(6px + (var(--n) - 1 - var(--i)) * var(--w)); transition: left var(--fast), right var(--spatial); }
    .mark.down { transition: left var(--spatial), right var(--fast); }
  }
</style>
