<script lang="ts">
  import type { Snippet } from 'svelte'
  import type { ShapeName } from '../../lib/shapes'
  import Icon from '../../ui/Icon.svelte'
  import PickEmoji from '../../ui/pick/PickEmoji.svelte'
  import Popover from '../../ui/Popover.svelte'

  /** The top of a form in the thing's own colour: its symbol, which you can press, and its name. */
  let { name = $bindable(), emoji, onemoji, icon, placeholder, shape = 'cookie9', onenter, children, end, pic }: {
    name: string; emoji?: string; onemoji?: (e: string | undefined) => void; icon: string; placeholder: string; shape?: ShapeName; onenter: () => void; children?: Snippet; end?: Snippet; pic?: Snippet
  } = $props()
  let el: HTMLElement | undefined = $state()
  let open = $state(false)
</script>

<header>
  {#if pic}{@render pic()}
  {:else}
    <button type="button" class="sym" bind:this={el} aria-label="Symbol" data-tip={onemoji ? 'Zmień symbol' : undefined} disabled={!onemoji} onclick={() => (open = !open)}><i style="clip-path:var(--s-{shape})"></i>{#key emoji}<b>{#if emoji}{emoji}{:else}<Icon name={icon} size={36} fill />{/if}</b>{/key}</button>
  {/if}
  <div class="tx">
    <textarea rows="1" bind:value={name} {placeholder} aria-label="Nazwa" data-focus onkeydown={(e) => { if (e.key === 'Enter') { e.preventDefault(); onenter() } }}></textarea>
    {@render children?.()}
  </div>
  {@render end?.()}
</header>
{#if open && onemoji}<Popover anchor={el} onclose={() => (open = false)}><PickEmoji value={emoji} onpick={(e) => { onemoji(e); open = false }} /></Popover>{/if}

<style>
  header { display: flex; align-items: center; gap: 20px; padding: 24px 22px 24px 26px; background: var(--c-box); color: var(--c-onbox); transition: background-color var(--fxslow); }
  .sym { width: 84px; height: 84px; display: grid; place-items: center; flex: none; color: var(--c-on); transition: transform var(--fast); }
  .sym > * { grid-area: 1 / 1; }
  .sym i { width: 84px; height: 84px; background: var(--c); transition: background-color var(--fxslow), transform var(--slow); }
  .sym:not(:disabled):hover i { transform: rotate(80deg); }
  .sym:not(:disabled):active { transform: scale(0.92); }
  .sym:disabled { cursor: default; }
  .sym b { position: relative; display: grid; font-size: 40px; font-weight: 400; line-height: 1; animation: in var(--fast); }
  @keyframes in { from { transform: scale(0.2) rotate(-50deg); } }
  .tx { flex: 1; min-width: 0; }
  textarea { font-size: 25px; font-weight: 850; line-height: 1.18; --opsz: 32; --rond: 100; letter-spacing: -0.01em; caret-color: var(--c); }
  textarea::placeholder { color: inherit; opacity: 0.5; }
</style>
