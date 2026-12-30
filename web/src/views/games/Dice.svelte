<script lang="ts">
  import { onMount, tick } from 'svelte'
  import { withStatus } from '../../lib/life'
  import type { Entry, Game } from '../../lib/model'
  import { reduced } from '../../lib/motion'
  import { party } from '../../lib/party'
  import { store } from '../../lib/store.svelte'
  import { autoHue, hue } from '../../lib/theme'
  import Button from '../../ui/Button.svelte'
  import Dialog from '../../ui/Dialog.svelte'
  import Cover from './Cover.svelte'

  /** Draws a game from the queue: the covers run past and one of them stops in the middle. */
  let { pool, from, onclose }: { pool: Entry<Game>[]; from?: HTMLElement; onclose: () => void } = $props()
  const STEP = 176, LAST = 22
  let reel: Entry<Game>[] = $state.raw([])
  let landed = $state(false)
  let strip: HTMLElement | undefined = $state()
  const winner = $derived(reel[LAST])

  async function roll() {
    landed = false
    const next = Array.from({ length: LAST + 4 }, () => pool[Math.floor(Math.random() * pool.length)])
    // Not the same one twice in a row, when there is a choice.
    if (winner && pool.length > 1) while (next[LAST] === winner) next[LAST] = pool[Math.floor(Math.random() * pool.length)]
    reel = next
    await tick()
    if (reduced() || !strip) { landed = true; return }
    const anim = strip.animate([{ transform: `translateX(${-STEP * 1}px)` }, { transform: `translateX(${-STEP * LAST - 14}px)`, offset: 0.93 }, { transform: `translateX(${-STEP * LAST}px)` }], { duration: 2300, easing: 'cubic-bezier(0.1, 0.65, 0.12, 1)', fill: 'forwards' })
    await anim.finished.catch(() => {})
    landed = true
    // It may have been closed before the reel stopped.
    if (strip?.closest('dialog:modal')) party(strip.closest('.window')?.getBoundingClientRect(), 22)
  }
  onMount(roll)
  function start() { const g = winner; onclose(); store.act(`Zaczynasz: ${g.value.title}`, () => store.saveGame(g.id, withStatus(g.value, 'PLAYING'))) }
</script>

<Dialog bare label="Losowanie gry" width={620} {from} {onclose}>
  <div class="dice" style={hue(winner && landed ? autoHue(winner.id) : undefined)}>
    <h2 class="t-large">{landed ? 'Może dziś…' : 'Losuję…'}</h2>
    <div class={['window', { landed }]}>
      <div class="strip" bind:this={strip} style={landed ? `transform:translateX(${-STEP * LAST}px)` : ''}>{#each reel as g, i (i)}<div class={['c', { win: i === LAST }]}><Cover {g} tilt={landed && i === LAST} /></div>{/each}</div>
      <span class="aim"></span>
    </div>
    <p class="t-nav name">{#if landed && winner}<span>{winner.value.title}</span>{/if}</p>
    <div class="act"><Button size="l" icon="casino" disabled={!landed} onclick={roll}>Jeszcze raz</Button><Button size="l" kind="hue" icon="play_arrow" disabled={!landed} onclick={start}>Zaczynam</Button></div>
  </div>
</Dialog>

<style>
  .dice { display: flex; flex-direction: column; align-items: center; padding: 28px 0 28px; background: var(--c-box); color: var(--c-onbox); transition: background-color var(--fxslow); overflow: hidden; }
  .window { position: relative; width: 100%; height: 292px; margin: 18px 0 8px; overflow: hidden; mask-image: linear-gradient(90deg, transparent, #000 22%, #000 78%, transparent); }
  .window.landed { overflow: visible; }
  .strip { position: absolute; left: calc(50% - 80px); top: 26px; display: flex; gap: 16px; will-change: transform; }
  .c { width: 160px; flex: none; transition: opacity var(--fxslow), transform var(--spatial); }
  .landed .c { opacity: 0.18; transform: scale(0.86); }
  .landed .win { opacity: 1; transform: scale(1.12); }
  .aim { position: absolute; left: calc(50% - 90px); top: 16px; width: 180px; height: 260px; border-radius: 26px; box-shadow: 0 0 0 4px var(--c); transition: opacity var(--fx), transform var(--spatial); pointer-events: none; }
  .landed .aim { opacity: 0; transform: scale(1.15); }
  .name { min-height: 34px; padding: 0 24px; text-align: center; }
  .name span { display: inline-block; animation: up var(--spatial); }
  @keyframes up { from { transform: translateY(24px); opacity: 0; } }
  .act { display: flex; gap: 10px; padding-top: 14px; }
</style>
