<script lang="ts">
  /** Plain bars that grow from the ground one after another; one of them stands out. */
  let { values, labels, highlight, height = 150, tip }: { values: number[]; labels: string[]; highlight?: number; height?: number; tip?: (i: number) => string } = $props()
  const max = $derived(Math.max(1, ...values))
</script>

<div class="bars" style="height:{height}px" role="img" aria-label={values.map((v, i) => `${labels[i].replace('\n', ' ')}: ${v}`).join(', ')}>
  {#each values as v, i (i)}
    <div class={['b', { hi: i === highlight }]} data-tip={tip?.(i)} style="--i:{i};--v:{v / max}">
      <span class="v t-small num">{v || ''}</span><span class="bar"></span><span class="l t-small">{labels[i]}</span>
    </div>
  {/each}
</div>

<style>
  .bars { display: flex; gap: 6px; align-items: stretch; }
  .b { flex: 1; min-width: 0; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; }
  .bar { width: 100%; min-height: 6px; height: calc((100% - 44px) * var(--v)); border-radius: 12px; background: color-mix(in srgb, var(--c) 30%, transparent); transform-origin: bottom; animation: grow var(--slow) calc(var(--i) * 45ms) backwards; transition: height var(--spatial), border-radius var(--fast), background-color var(--fx); }
  @keyframes grow { from { transform: scaleY(0); } }
  .v { padding-bottom: 4px; animation: num var(--spatial) calc(var(--i) * 45ms + 160ms) backwards; transition: transform var(--fast), color var(--fx); }
  @keyframes num { from { opacity: 0; transform: translateY(14px); } }
  .l { padding-top: 6px; color: var(--text3); white-space: pre; text-align: center; line-height: 1.15; }
  .hi .bar { background: var(--c); }
  .hi .v, .hi .l { color: var(--text); font-weight: 750; }
  .b:hover .bar { border-radius: 18px; background: color-mix(in srgb, var(--c) 55%, transparent); }
  .b.hi:hover .bar { background: var(--c); }
  .b:hover .v { transform: translateY(-3px); color: var(--text); }
</style>
