<script lang="ts">
  import { mod } from '../lib/keys'
  import { ui, VIEWS } from '../lib/ui.svelte'
  import Dialog from '../ui/Dialog.svelte'

  const groups: { title: string; rows: [string[], string][] }[] = [
    { title: 'Wszędzie', rows: [[['N'], 'Nowe zadanie'], [[`${mod}K`, '/'], 'Szukaj i steruj'], [[`${mod}Z`], 'Cofnij'], [[`${mod}Shift+Z`], 'Ponów'], [['Esc'], 'Zamknij, odznacz'], [['?'], 'Ta ściągawka']] },
    { title: 'Ekrany', rows: VIEWS.map((v) => [[v.key], v.label]) },
    { title: 'Na liście', rows: [[['↑', '↓'], 'Poprzednie, następne'], [['Enter'], 'Otwórz'], [['Spacja'], 'Zrobione'], [['X'], 'Zaznacz'], [['Shift+↓'], 'Zaznaczaj dalej'], [[`${mod}A`], 'Zaznacz wszystko']] },
    { title: 'Na zadaniu', rows: [[['T'], 'Na dziś'], [['Y'], 'Na jutro'], [['I'], 'Bez dnia'], [['1', '2', '3', '4'], 'Priorytet'], [['F'], 'Fokus'], [['Delete'], 'Usuń']] },
    { title: 'Plan', rows: [[['D', 'W', 'M'], 'Dzień, tydzień, miesiąc'], [['←', '→'], 'Wcześniej, później'], [['T'], 'Dziś'], [['['], 'Zadania do ułożenia'], [[']'], 'Prawa kolumna']] },
    { title: 'Myszą', rows: [[['Przeciągnij'], 'Na godzinę, dzień, listę albo plus'], [['Ctrl+klik'], 'Dobierz do zaznaczonych'], [['Shift+klik'], 'Zaznacz odcinek'], [['Ctrl+kółko'], 'Wysokość godzin w tygodniu']] },
  ]
</script>

<Dialog title="Skróty" width={940} onclose={() => (ui.help = false)}>
  <div class="grid">
    {#each groups as g, i (g.title)}
      <section style="--i:{i}">
        <h3 class="t-section">{g.title}</h3>
        {#each g.rows as [keys, what] (what)}<p><span>{what}</span><span class="k">{#each keys as k (k)}<kbd>{k}</kbd>{/each}</span></p>{/each}
      </section>
    {/each}
  </div>
</Dialog>

<style>
  .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 10px; }
  section { padding: 16px 18px; border-radius: 24px; background: var(--card); animation: up var(--spatial) calc(var(--i) * 35ms) backwards; }
  @keyframes up { from { transform: translateY(24px) scale(0.96); opacity: 0; } }
  h3 { color: var(--primary); padding-bottom: 6px; }
  p { display: flex; align-items: center; justify-content: space-between; gap: 12px; min-height: 32px; font-weight: 600; font-size: 14px; }
  .k { display: flex; gap: 4px; flex: none; }
</style>
