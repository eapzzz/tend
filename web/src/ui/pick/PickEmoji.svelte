<script lang="ts">
  import Chip from '../Chip.svelte'
  import Icon from '../Icon.svelte'
  let { value, onpick }: { value: string | undefined; onpick: (e: string | undefined) => void } = $props()
  const sets = ['🪴 🧹 🧺 🛏️ 🧽 🚿 🪒 ✂️ 💈 💅 🦷 💊 🩺 ☎️ 💌 👵 🐶 🐱 🐟 🚗 🚲 🛠️ 🔋 💻 ⌨️ 🖨️ 📷 🎸 🎹 🎧', '🎁 👟 👕 🧥 👖 🧢 👜 🎒 ⌚ 📱 🖥️ 🖱️ 💡 🪑 🛋️ 🍳 ☕ 🔪 🧴 💄 🕶️ 📚 🎮 🧩 ⚽ 🏀 🎾 🛹 ⛺ 🎿', '⭐ ❤️ 🔥 ⚡ 🌿 🌙 ☀️ 🎯 🏆 🧠 💪 🧘 🏃 🍎 🥦 🍕 🎬 🎨 ✈️ 🏠'].map((s) => s.split(' '))
  let typed = $state('')
  /** Keeps only the last whole emoji typed, however many code points it has. */
  function type() {
    const all = [...new Intl.Segmenter('pl', { granularity: 'grapheme' }).segment(typed)].map((s) => s.segment).filter((s) => /\p{Extended_Pictographic}/u.test(s))
    if (all.length) { onpick(all.at(-1)); typed = '' }
  }
</script>

<div class="em">
  <label><Icon name="add" size={20} /><input bind:value={typed} placeholder="Wklej własne emoji" oninput={type} /></label>
  <div class="scroll">{#each sets as s, i (i)}<div class="grid">{#each s as e (e)}<button type="button" class={['tap', { on: e === value }]} aria-label={e} onclick={() => onpick(e)}>{e}</button>{/each}</div>{/each}</div>
  {#if value}<Chip small icon="close" label="Bez symbolu" onclick={() => onpick(undefined)} />{/if}
</div>

<style>
  .em { width: 340px; display: flex; flex-direction: column; gap: 8px; align-items: flex-start; }
  label { display: flex; align-items: center; gap: 10px; width: 100%; height: 44px; padding: 0 14px; border-radius: 22px; background: var(--card); color: var(--text2); }
  input { flex: 1; color: var(--text); }
  .scroll { width: 100%; max-height: 260px; }
  .grid { display: grid; grid-template-columns: repeat(8, 1fr); padding-bottom: 8px; }
  button { height: 42px; display: grid; place-items: center; font-size: 22px; line-height: 1; border-radius: 21px; transition: transform var(--fast), border-radius var(--fast), background-color var(--fx); }
  button:hover { transform: scale(1.25); }
  .on { background: var(--c-box); border-radius: 12px; }
</style>
