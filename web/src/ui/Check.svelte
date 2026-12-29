<script lang="ts">
  import { ui } from '../lib/ui.svelte'

  /** The circle that finishes a task: fills with a blot, draws its tick, throws a few sparks. */
  let { done, onchange, size = 26, label }: { done: boolean; onchange: (done: boolean) => void; size?: number; label: string } = $props()
  let burst = $state(0)
  function flip(e: Event) {
    e.stopPropagation()
    if (!done && ui.local.celebrate) burst++
    onchange(!done)
  }
</script>

<button type="button" role="checkbox" aria-checked={done} aria-label={label} class={['check', { done }]} style:--b="{size}px" onclick={flip} onpointerdown={(e) => e.stopPropagation()}>
  <span class="ring"></span>
  <span class="blot"></span>
  <svg viewBox="0 0 24 24"><path d="M6.5 12.5l3.8 3.8L17.8 8.6" pathLength="1" /></svg>
  {#key burst}{#if burst}<span class="sparks">{#each { length: 8 } as _, i}<i style="--a:{i * 45 + 22}deg"></i>{/each}</span>{/if}{/key}
</button>

<style>
  .check { position: relative; width: calc(var(--b) + 14px); height: calc(var(--b) + 14px); margin: -7px; flex: none; display: grid; place-items: center; border-radius: 50%; }
  .check > * { position: absolute; width: var(--b); height: var(--b); }
  .ring { border: 2.5px solid var(--c); border-radius: 50%; transition: transform var(--fast), background-color var(--fx); }
  .check:hover .ring { background: color-mix(in srgb, var(--c) 22%, transparent); transform: scale(1.1); }
  .check:active .ring { transform: scale(0.82); }
  .blot { background: var(--c); clip-path: var(--s-burst); transform: scale(0) rotate(-90deg); transition: transform var(--fast), clip-path var(--spatial); }
  .done .blot { transform: none; clip-path: var(--s-cookie9); }
  .done .ring { opacity: 0; }
  svg { fill: none; stroke: var(--c-on); stroke-width: 3; stroke-linecap: round; stroke-linejoin: round; stroke-dasharray: 1; stroke-dashoffset: 1; transition: stroke-dashoffset 240ms cubic-bezier(0.2, 0, 0, 1); }
  .check:hover svg { stroke: var(--c); stroke-dashoffset: 0; opacity: 0.7; }
  .done svg, .check.done:hover svg { stroke: var(--c-on); stroke-dashoffset: 0; opacity: 1; transition-delay: 60ms; }
  .sparks i { position: absolute; left: 50%; top: 50%; width: 5px; height: 5px; margin: -2.5px; border-radius: 50%; background: var(--c); opacity: 0; animation: spark 560ms cubic-bezier(0.1, 0.7, 0.2, 1); }
  @keyframes spark { from { opacity: 1; transform: rotate(var(--a)) translateY(calc(var(--b) * -0.35)) scale(1.3); } to { opacity: 0; transform: rotate(var(--a)) translateY(calc(var(--b) * -1.05)) scale(0.2); } }
</style>
