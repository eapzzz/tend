<script lang="ts">
  import type { Snippet } from 'svelte'
  import type { HTMLButtonAttributes } from 'svelte/elements'
  import Icon from './Icon.svelte'

  interface Props extends HTMLButtonAttributes {
    kind?: 'filled' | 'tonal' | 'plain' | 'danger' | 'hue' | 'card'
    size?: 's' | 'm' | 'l'
    icon?: string
    el?: HTMLButtonElement
    children?: Snippet
  }
  let { kind = 'tonal', size = 'm', icon, children, class: cls = '', el = $bindable(), ...rest }: Props = $props()
</script>

<button bind:this={el} type="button" {...rest} class={['tap t-button btn', kind, size, cls]}>
  {#if icon}<Icon name={icon} size={size === 's' ? 18 : 20} fill={kind !== 'plain'} weight={600} />{/if}
  {#if children}<span class="cut">{@render children()}</span>{/if}
</button>

<style>
  .btn {
    display: inline-flex; align-items: center; justify-content: center; gap: 8px; flex: none; height: 44px; padding: 0 20px;
    border-radius: 22px; transition: border-radius var(--fast), background-color var(--fx), color var(--fx), transform var(--fast);
  }
  .s { height: 36px; padding: 0 14px; border-radius: 18px; font-size: 13.5px; gap: 6px; }
  .l { height: 56px; padding: 0 26px; border-radius: 28px; font-size: 16px; }
  .btn:active { border-radius: 12px; transform: scale(0.97); }
  .s:active { border-radius: 9px; }
  .l:active { border-radius: 16px; }
  .filled { background: var(--primary); color: var(--on-primary); }
  .hue { background: var(--c); color: var(--c-on); }
  .tonal { background: var(--control); color: var(--text); }
  .card { background: var(--card); color: var(--text); }
  .danger { background: var(--error-container); color: var(--on-error-container); }
  .plain { color: var(--primary); padding: 0 14px; }
  .btn:disabled { background: var(--control); color: var(--text3); }
</style>
