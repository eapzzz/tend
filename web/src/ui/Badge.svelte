<script lang="ts">
  import { hue as hueStyle } from '../lib/theme'
  import type { ShapeName } from '../lib/shapes'
  import Icon from './Icon.svelte'

  /** An item's symbol on a shape in its colour. */
  let { icon, emoji, hue, shape = 'circle', size = 40, tone = 'box', spin = false }: {
    icon?: string; emoji?: string; hue?: string | null; shape?: ShapeName; size?: number
    /** `box` deep, `fill` bright. */
    tone?: 'box' | 'fill'; spin?: boolean
  } = $props()
</script>

<span class="badge {tone}" style="--b:{size}px;{hue === undefined ? '' : hueStyle(hue)}">
  <span class={['shape', { spin }]} style="clip-path:var(--s-{shape})"></span>
  {#key icon ?? emoji}
    <span class="in">{#if emoji && !icon}<span style="font-size:{size * 0.48}px">{emoji}</span>{:else}<Icon name={icon ?? 'circle'} size={Math.round(size * 0.55)} fill={tone === 'fill'} />{/if}</span>
  {/key}
</span>

<style>
  .badge { position: relative; width: var(--b); height: var(--b); display: grid; place-items: center; flex: none; color: var(--c-onbox); }
  .shape { position: absolute; inset: 0; background: var(--c-box); transition: clip-path var(--spatial), background-color var(--fxslow), transform var(--spatial); }
  .fill { color: var(--c-on); }
  .fill .shape { background: var(--c); }
  .in { position: relative; display: grid; line-height: 1; animation: in var(--fast); }
  .spin { animation: spin 24s linear infinite; }
  @keyframes in { from { transform: scale(0.3) rotate(-30deg); } }
  @keyframes spin { to { transform: rotate(360deg); } }
</style>
