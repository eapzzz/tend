<script lang="ts">
  import { alertLabel } from '@tend/core'
  import { cap } from '../../lib/dates'
  import type { Alert } from '../../lib/model'
  import { alertPresets, sameAlert } from '../../lib/words'
  import Switch from '../Switch.svelte'
  let { value, onchange }: { value: Alert[]; onchange: (a: Alert[]) => void } = $props()
  const all = $derived([...alertPresets, ...value.filter((v) => !alertPresets.some((p) => sameAlert(p, v)))])
</script>

<div class="al">
  {#each all as a (a.anchor + a.offsetMin)}
    {const on = $derived(value.some((v) => sameAlert(v, a)))}
    <div class="r"><span class="t-row">{cap(alertLabel(a))}</span><Switch label={alertLabel(a)} {on} onchange={(v) => onchange(v ? [...value, a] : value.filter((x) => !sameAlert(x, a)))} /></div>
  {/each}
  <p class="t-small">Dzwoni telefon. Przeglądarka przypomina, gdy włączysz to w Ustawieniach.</p>
</div>

<style>
  .al { width: 300px; padding: 4px 4px 2px; }
  .r { display: flex; align-items: center; justify-content: space-between; padding: 6px 6px 6px 10px; }
  p { padding: 8px 10px 4px; }
</style>
