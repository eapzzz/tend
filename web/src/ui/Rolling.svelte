<script lang="ts">
  import { reduced } from '../lib/motion'

  /** A number that rolls to its next value. */
  let { n }: { n: number } = $props()
  let last = 0
  let up = $state(true)
  $effect.pre(() => { up = n >= last; last = n })
  const off = (_: Element) => ({ duration: reduced() ? 1 : 140, css: (t: number, u: number) => `transform: translateY(${(up ? -70 : 70) * u}%); opacity: ${t}` })
</script>

<span class="roll num">{#key n}<span class={{ up }} out:off>{n}</span>{/key}</span>

<style>
  .roll { display: inline-grid; overflow: hidden; vertical-align: bottom; }
  .roll span { grid-area: 1 / 1; animation: r var(--spatial); --d: -90%; }
  .up { --d: 90% !important; }
  @keyframes r { from { transform: translateY(var(--d)); opacity: 0; } }
</style>
