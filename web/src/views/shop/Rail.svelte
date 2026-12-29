<script lang="ts">
  import type { Entry, Wish } from '../../lib/model'
  import { money, verdict, wishHue } from '../../lib/life'
  import { hue } from '../../lib/theme'
  import Icon from '../../ui/Icon.svelte'
  import WavyLine from '../../ui/WavyLine.svelte'

  /** One line for every price: the wave is the balance, and each wish stands where its price is. */
  let { wishes, balance, over = $bindable(), onopen }: { wishes: Entry<Wish>[]; balance: number; over: string | null; onopen: (w: Entry<Wish>, from: HTMLElement) => void } = $props()
  let w = $state(600)
  const SIZE = 38
  const top = $derived(Math.max(balance, ...wishes.map((x) => x.value.priceMinor ?? 0)) * 1.04 || 1)
  /** Neighbours that would cover each other climb onto higher floors. */
  const pins = $derived.by(() => {
    const ends: number[] = []
    return wishes.filter((x) => x.value.priceMinor !== undefined).sort((a, b) => a.value.priceMinor! - b.value.priceMinor!).map((x) => {
      const at = Math.min(w - SIZE / 2, Math.max(SIZE / 2, (x.value.priceMinor! / top) * w))
      let floor = ends.findIndex((e) => at - SIZE / 2 >= e + 4)
      if (floor < 0) floor = ends.length
      ends[floor] = at + SIZE / 2
      return { x, at, floor }
    })
  })
  const floors = $derived(Math.max(1, ...pins.map((p) => p.floor + 1)))
</script>

<div class="rail" bind:clientWidth={w} style="--h:{floors * (SIZE + 4) + 10}px">
  <div class="pins">
    {#each pins as p, i (p.x.id)}
      {const v = $derived(verdict(p.x.value))}
      <button type="button" class={['pin', { ok: v.ok, hot: over === p.x.id }]} style="left:{p.at}px;--f:{p.floor};--i:{i};{hue(wishHue(p.x))}" aria-label="{p.x.value.title}, {money(p.x.value.priceMinor!, p.x.value.currency)}" data-tip="{p.x.value.title}, {money(p.x.value.priceMinor!, p.x.value.currency)}"
        onpointerenter={() => (over = p.x.id)} onpointerleave={() => (over = null)} onclick={(e) => onopen(p.x, e.currentTarget)}>
        <span class="stem"></span><span class="head"><i></i>{#if p.x.value.emoji}<b>{p.x.value.emoji}</b>{:else}<Icon name="shopping_bag" size={18} />{/if}</span>
      </button>
    {/each}
  </div>
  <WavyLine part={balance / top} stroke={9} amp={4} length={40} />
</div>

<style>
  .rail { position: relative; padding-top: var(--h); transition: padding var(--spatial); }
  .pins { position: absolute; left: 0; right: 0; top: 0; height: var(--h); }
  .pin { position: absolute; bottom: calc(var(--f) * 42px + 6px); width: 38px; height: 38px; margin-left: -19px; color: var(--c-onbox); animation: drop var(--spatial) calc(var(--i) * 55ms + 200ms) backwards; transition: left var(--spatial), bottom var(--spatial); }
  @keyframes drop { from { transform: translateY(-60px) scale(0.4); opacity: 0; } }
  .stem { position: absolute; left: 50%; top: 80%; width: 2px; margin-left: -1px; height: calc(var(--f) * 42px + 16px); background: color-mix(in srgb, var(--c) 45%, transparent); border-radius: 1px; }
  .head { position: relative; width: 38px; height: 38px; display: grid; place-items: center; transition: transform var(--fast); }
  .head > :global(*) { grid-area: 1 / 1; position: relative; }
  .head i { width: 38px; height: 38px; background: var(--c-box); clip-path: var(--s-circle); transition: clip-path var(--spatial), background-color var(--fxslow), transform var(--spatial); }
  .ok .head i { background: var(--c); clip-path: var(--s-cookie9); }
  .ok { color: var(--c-on); }
  .head b { font-size: 18px; font-weight: 400; line-height: 1; }
  .pin:hover, .hot { z-index: 2; }
  .pin:hover .head, .hot .head { transform: translateY(-4px) scale(1.3); }
  .pin:hover .head i, .hot .head i { transform: rotate(60deg); }
  .pin:active .head { transform: scale(0.94); }
</style>
