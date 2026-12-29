<script lang="ts">
  import type { Scope } from '../lib/model'
  import { ui } from '../lib/ui.svelte'
  import Button from '../ui/Button.svelte'
  import Dialog from '../ui/Dialog.svelte'
  import Icon from '../ui/Icon.svelte'

  /** How far a change of a repeating task reaches. */
  const ask = ui.ask!
  const close = () => { if (ui.ask === ask) ui.ask = null }
  const options: { scope: Scope; label: string; text: string; icon: string }[] = [
    { scope: 'THIS', label: 'Tylko to', text: 'Reszta serii zostaje, jak jest', icon: 'today' },
    { scope: 'FUTURE', label: 'To i następne', text: 'Od tego dnia do końca', icon: 'event_upcoming' },
    { scope: 'ALL', label: 'Cała seria', text: 'Także te, które już były', icon: 'autorenew' },
  ]
</script>

<Dialog title={ask.title} onclose={close} width={420}>
  <div class="group">
    {#each options.filter((o) => !ask.noThis || o.scope !== 'THIS') as o, i (o.scope)}
      <button class={['tap o', { danger: ask.danger }]} style:--i={i} onclick={() => { close(); ask.run(o.scope) }}><span class="ic"><Icon name={o.icon} size={22} /></span><span><span class="t-row">{o.label}</span><span class="t-small">{o.text}</span></span></button>
    {/each}
  </div>
  {#snippet foot()}<Button kind="plain" onclick={close}>Anuluj</Button>{/snippet}
</Dialog>

<style>
  .o { display: flex; align-items: center; gap: 14px; padding: 13px 18px; animation: up var(--spatial) backwards; animation-delay: calc(var(--i) * 40ms); }
  .o span > span { display: block; }
  @keyframes up { from { transform: translateY(16px); opacity: 0; } }
  .ic { width: 42px; height: 42px; display: grid; place-items: center; border-radius: 50%; background: var(--primary-container); color: var(--on-primary-container); transition: border-radius var(--fast), transform var(--fast); }
  .o:hover .ic { border-radius: 13px; transform: rotate(-6deg); }
  .danger .ic { background: var(--error-container); color: var(--on-error-container); }
</style>
