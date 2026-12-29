<script lang="ts">
  import type { HTMLButtonAttributes } from 'svelte/elements'
  import Icon from './Icon.svelte'

  interface Props extends HTMLButtonAttributes {
    icon: string
    /** What it does; shown as a tooltip and read aloud. */
    label: string
    shortcut?: string
    kind?: 'plain' | 'tonal' | 'filled' | 'hue'
    size?: number
    on?: boolean
    el?: HTMLButtonElement
  }
  let { icon, label, shortcut, kind = 'plain', size = 40, on = false, class: cls = '', el = $bindable(), ...rest }: Props = $props()
</script>

<button bind:this={el} type="button" aria-label={label} data-tip={label} data-key={shortcut} {...rest} class={['tap ib', kind, cls, { on }]} style:--b="{size}px">
  <Icon name={icon} size={Math.round(size * 0.55)} fill={on || kind === 'filled'} />
</button>

<style>
  .ib {
    width: var(--b); height: var(--b); flex: none; display: grid; place-items: center; border-radius: calc(var(--b) / 2); color: var(--text2);
    transition: border-radius var(--fast), background-color var(--fx), color var(--fx), transform var(--fast);
  }
  .ib:hover { color: var(--text); }
  .ib:active { border-radius: calc(var(--b) * 0.28); transform: scale(0.94); }
  .tonal { background: var(--control); color: var(--text); }
  .filled { background: var(--primary); color: var(--on-primary); }
  .filled:hover { color: var(--on-primary); }
  .hue { color: var(--c-onbox); }
  .hue:hover { color: var(--c-onbox); }
  .on { background: var(--secondary-container); color: var(--on-secondary-container); border-radius: calc(var(--b) * 0.34); }
  .ib:disabled { opacity: 0.35; }
</style>
