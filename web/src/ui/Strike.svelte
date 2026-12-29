<script lang="ts">
  let { text, done }: { text: string; done: boolean } = $props()
</script>

<span class={['strike', { done }]}>{text}</span>

<style>
  /* One line that runs along the words, over every row of a wrapped title. */
  .strike { background: linear-gradient(currentColor, currentColor) no-repeat 0 56% / 0% 2px; transition: background-size 380ms cubic-bezier(0.3, 0, 0.1, 1), color 380ms; overflow-wrap: anywhere; }
  .done { background-size: 100% 2px; color: var(--text3); }
</style>
