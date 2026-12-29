<script lang="ts">
  import type { Snippet } from 'svelte'
  import type { ShapeName } from '../lib/shapes'
  import Icon from './Icon.svelte'
  let { icon, title, text, shape = 'cookie12', small = false, children }: { icon: string; title: string; text?: string; shape?: ShapeName; small?: boolean; children?: Snippet } = $props()
</script>

<div class={['empty', { small }]}>
  <div class="pic"><span style="clip-path:var(--s-{shape})"></span><Icon name={icon} size={small ? 32 : 50} /></div>
  <h3 class={small ? 't-title' : 't-nav'}>{title}</h3>
  {#if text}<p class="t-meta">{text}</p>{/if}
  {#if children}<div class="act">{@render children()}</div>{/if}
</div>

<style>
  .empty { display: flex; flex-direction: column; align-items: center; text-align: center; padding: 40px 24px; gap: 6px; }
  .pic { position: relative; width: 116px; height: 116px; display: grid; place-items: center; margin-bottom: 14px; color: var(--on-secondary-container); }
  .small { padding: 24px 16px; }
  .small .pic { width: 72px; height: 72px; margin-bottom: 8px; }
  .pic span { position: absolute; inset: 0; background: var(--secondary-container); animation: turn 40s linear infinite; }
  .pic :global(.icon) { position: relative; animation: nod 5s ease-in-out infinite; }
  p { max-width: 34ch; }
  .act { margin-top: 14px; display: flex; gap: 8px; }
  @keyframes turn { to { transform: rotate(1turn); } }
  @keyframes nod { 0%, 80%, 100% { transform: none; } 86% { transform: rotate(-9deg) scale(1.06); } 93% { transform: rotate(7deg); } }
</style>
