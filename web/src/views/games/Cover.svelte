<script lang="ts">
  import { coversOf } from '../../lib/life'
  import type { Entry, Game } from '../../lib/model'
  import { shapeOf } from '../../lib/shapes'
  import { autoHue, hue } from '../../lib/theme'
  import Pic from '../../ui/Pic.svelte'

  /** A box on the shelf that leans towards the cursor and catches the light. */
  let { g, tilt = true, dim = false }: { g: Entry<Game>; tilt?: boolean; dim?: boolean } = $props()
  let el: HTMLElement | undefined = $state()
  function move(e: PointerEvent) {
    if (!tilt || !el || e.pointerType === 'touch') return
    const r = el.getBoundingClientRect(), x = (e.clientX - r.left) / r.width, y = (e.clientY - r.top) / r.height
    el.style.setProperty('--ry', `${(x - 0.5) * 22}deg`)
    el.style.setProperty('--rx', `${(0.5 - y) * 18}deg`)
    el.style.setProperty('--gx', `${x * 100}%`)
    el.style.setProperty('--gy', `${y * 100}%`)
    el.classList.add('held')
  }
  const back = () => { el?.classList.remove('held'); el?.style.setProperty('--rx', '0deg'); el?.style.setProperty('--ry', '0deg') }
</script>

<!-- svelte-ignore a11y_no_static_element_interactions -->
<span class="stand" onpointermove={move} onpointerleave={back}>
  <span class={['box', { dim }]} bind:this={el} style={hue(autoHue(g.id))}>
    <Pic srcs={coversOf(g.value)}>
      <span class="art"><i style="clip-path:var(--s-{shapeOf(g.id)})"></i><i class="two" style="clip-path:var(--s-{shapeOf(g.id + 'b')})"></i><span class="t-nav">{g.value.title}</span></span>
    </Pic>
    <span class="light"></span>
  </span>
</span>

<style>
  .stand { display: block; perspective: 700px; }
  .box { position: relative; display: block; aspect-ratio: 2 / 3; border-radius: 18px; overflow: hidden; background: var(--c-box); color: var(--c-onbox); transform: rotateX(var(--rx, 0deg)) rotateY(var(--ry, 0deg)) scale(var(--lift, 1)); transition: transform var(--spatial), box-shadow var(--fxslow), filter var(--fxslow); box-shadow: 0 4px 12px #0004; }
  .box:global(.held) { --lift: 1.05; transition: transform 90ms linear, box-shadow var(--fxslow); box-shadow: 0 22px 40px #0008; }
  .dim { filter: saturate(0.35) brightness(0.7); }
  .stand:hover .dim { filter: none; }
  .light { position: absolute; inset: 0; background: radial-gradient(circle at var(--gx, 50%) var(--gy, 0%), #ffffff50, transparent 55%); opacity: 0; transition: opacity var(--fxslow); mix-blend-mode: soft-light; }
  .box:global(.held) .light { opacity: 1; }
  .art { position: absolute; inset: 0; display: flex; align-items: flex-end; padding: 16px 14px; overflow: hidden; container-type: inline-size; }
  .art i { position: absolute; width: 92%; aspect-ratio: 1; right: -22%; top: -8%; background: color-mix(in srgb, var(--c) 72%, var(--c-box)); }
  .art .two { width: 46%; right: auto; left: 8%; top: 34%; background: color-mix(in srgb, var(--c) 34%, var(--c-box)); }
  .art .t-nav { position: relative; font-size: clamp(14px, 13cqw, 24px); overflow-wrap: anywhere; hyphens: auto; line-height: 1.1; }
</style>
