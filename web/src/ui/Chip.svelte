<script lang="ts">
  import type { HTMLButtonAttributes } from 'svelte/elements'
  import Icon from './Icon.svelte'
  import { hue as hueStyle } from '../lib/theme'

  interface Props extends HTMLButtonAttributes {
    label: string
    icon?: string
    hue?: string | null
    on?: boolean
    /** A cross at the end that clears it. */
    onclear?: () => void
    small?: boolean
    check?: boolean
    el?: HTMLButtonElement
  }
  let { label, icon, hue, on = false, onclear, small = false, check = false, class: cls = '', el = $bindable(), ...rest }: Props = $props()
</script>

<button bind:this={el} type="button" {...rest} class={['tap t-chip chip', cls, { on, small, tinted: hue }]} style={hue ? hueStyle(hue) : undefined}>
  {#if check}<span class={['tick', { show: on }]}><Icon name="check" size={18} weight={700} /></span>{/if}
  {#if icon}<Icon name={icon} size={small ? 16 : 19} fill={on || !!hue} />{/if}
  <span class="cut">{label}</span>
  {#if onclear}<span class="x tap" role="button" tabindex="-1" aria-label="Wyczyść" onclick={(e) => { e.stopPropagation(); onclear() }} onkeydown={() => {}}><Icon name="close" size={16} /></span>{/if}
</button>

<style>
  .chip {
    display: inline-flex; align-items: center; gap: 7px; height: 38px; padding: 0 14px; max-width: 100%; flex: none; border-radius: 12px; background: var(--control); color: var(--text);
    transition: border-radius var(--fast), background-color var(--fx), color var(--fx), transform var(--fast);
  }
  .small { height: 30px; padding: 0 10px; gap: 5px; font-size: 13px; border-radius: 10px; }
  .chip:active { transform: scale(0.96); }
  .tinted { background: var(--c-box); color: var(--c-onbox); }
  .on { border-radius: 19px; background: var(--primary); color: var(--on-primary); }
  .on.tinted { background: var(--c); color: var(--c-on); }
  .tick { display: grid; width: 0; margin-right: -7px; overflow: hidden; transform: scale(0.3); transition: width var(--fast), margin var(--fast), transform var(--fast); }
  .tick.show { width: 18px; margin-right: 0; transform: none; }
  .x { display: grid; place-items: center; width: 22px; height: 22px; margin-right: -7px; border-radius: 50%; }
</style>
