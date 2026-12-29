<script lang="ts">
  /** A number that rolls to its next value. */
  let { n }: { n: number } = $props()
  let last = 0
  let up = $state(true)
  $effect.pre(() => { up = n >= last; last = n })
</script>

<span class="roll num">{#key n}<span class={{ up }}>{n}</span>{/key}</span>

<style>
  .roll { display: inline-block; overflow: hidden; vertical-align: bottom; }
  .roll span { display: inline-block; animation: r var(--spatial); --d: -90%; }
  .up { --d: 90% !important; }
  @keyframes r { from { transform: translateY(var(--d)); opacity: 0; } }
</style>
