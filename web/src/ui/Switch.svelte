<script lang="ts">
  import Icon from './Icon.svelte'
  let { on, onchange, label }: { on: boolean; onchange: (v: boolean) => void; label: string } = $props()
</script>

<button type="button" role="switch" aria-checked={on} aria-label={label} class={['sw', { on }]} onclick={(e) => { e.stopPropagation(); onchange(!on) }}>
  <span class="thumb"><Icon name="check" size={16} weight={700} /></span>
</button>

<style>
  .sw { width: 52px; height: 32px; flex: none; border-radius: 16px; background: var(--control); border: 2px solid var(--outline); position: relative; transition: background-color var(--fx), border-color var(--fx); }
  .thumb {
    position: absolute; left: 6px; top: 6px; width: 16px; height: 16px; border-radius: 12px; background: var(--outline); color: transparent; display: grid; place-items: center; overflow: hidden;
    transition: left var(--fast), top var(--fast), width var(--fast), height var(--fast), background-color var(--fx), color var(--fx);
  }
  .on { background: var(--primary); border-color: var(--primary); }
  .on .thumb { left: 22px; top: 2px; width: 24px; height: 24px; background: var(--on-primary); color: var(--primary); }
  .sw:active .thumb { top: 0; width: 28px; height: 28px; left: 0; }
  .sw.on:active .thumb { left: 20px; }
</style>
