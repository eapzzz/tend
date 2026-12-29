<script lang="ts">
  import type { Read } from '../lib/quick'
  import { tokenColor } from '../lib/quick'

  /** A field that colours the words it understands while you type them. */
  let { value = $bindable(), read, placeholder, label, class: cls = 't-nav', el = $bindable(), first = false, onkeydown }: {
    value: string; read: Read; placeholder: string; label: string; class?: string; el?: HTMLTextAreaElement
    /** Where typing starts when its dialog opens. */
    first?: boolean; onkeydown?: (e: KeyboardEvent) => void
  } = $props()

  const parts = $derived.by(() => {
    const out: { text: string; key: string; color?: string }[] = []
    let at = 0
    for (const t of [...read.tokens].sort((a, b) => a.start - b.start)) {
      if (t.start < at || t.end > value.length) continue
      if (t.start > at) out.push({ text: value.slice(at, t.start), key: `_${at}` })
      out.push({ text: value.slice(t.start, t.end), key: t.kind + t.start, color: tokenColor(t) })
      at = t.end
    }
    if (at < value.length) out.push({ text: value.slice(at), key: `_${at}` })
    return out
  })
</script>

<div class={['qf', cls]}>
  <div class="mirror" aria-hidden="true">{#each parts as p (p.key)}{#if p.color}<mark style:--k={p.color}>{p.text}</mark>{:else}{p.text}{/if}{/each}{'\u200b'}</div>
  <textarea bind:this={el} bind:value rows="1" {placeholder} aria-label={label} data-focus={first || undefined} {onkeydown} autocomplete="off" spellcheck="false"></textarea>
</div>

<style>
  .qf { position: relative; }
  .mirror { position: absolute; inset: 0; pointer-events: none; white-space: pre-wrap; overflow-wrap: break-word; }
  textarea { color: transparent; caret-color: var(--primary); font: inherit; letter-spacing: inherit; font-stretch: inherit; overflow-wrap: break-word; position: relative; }
  textarea::selection { background: color-mix(in srgb, var(--primary) 35%, transparent); }
  mark { color: var(--k); background: color-mix(in srgb, var(--k) 20%, transparent); box-shadow: 0 0 0 3px color-mix(in srgb, var(--k) 20%, transparent); border-radius: 4px; animation: got 380ms cubic-bezier(0.2, 0, 0, 1); }
  /* A word that has just been understood lights up. */
  @keyframes got { from { background: var(--k); box-shadow: 0 0 0 7px color-mix(in srgb, var(--k) 45%, transparent); color: var(--bg); } }
</style>
