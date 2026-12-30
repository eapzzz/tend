<script lang="ts">
  import { paletteKey } from '@tend/core'
  import { clock } from '../../lib/clock.svelte'
  import { relativeTime, spanLabel } from '../../lib/dates'
  import { askToNotify } from '../../lib/alerts.svelte'
  import { demo, showDemo } from '../../lib/demo'
  import { plural } from '../../lib/look.svelte'
  import type { AppPrefs } from '../../lib/model'
  import { fold, installSprings } from '../../lib/motion'
  import { party } from '../../lib/party'
  import { leaveBrowser, sync } from '../../lib/session.svelte'
  import { store } from '../../lib/store.svelte'
  import { hue, hues } from '../../lib/theme'
  import { ui } from '../../lib/ui.svelte'
  import { alertsLabel } from '../../lib/words'
  import Button from '../../ui/Button.svelte'
  import Icon from '../../ui/Icon.svelte'
  import PickAlerts from '../../ui/pick/PickAlerts.svelte'
  import Popover from '../../ui/Popover.svelte'
  import Row from '../../ui/Row.svelte'
  import Switch from '../../ui/Switch.svelte'
  import Head from '../Head.svelte'
  import Wake from './Wake.svelte'

  const p = $derived(store.prefs)
  const day = $derived(p.day)
  const put = (c: Partial<AppPrefs>) => store.act('', () => store.savePrefs(c))
  const accent = $derived(p.accent ? paletteKey(p.accent) : null)
  /** The new colours spread out of the pressed dot; App.svelte draws the circle. */
  function paint(e: MouseEvent, key: string | undefined) {
    const s = document.documentElement.style
    s.setProperty('--rx', `${e.clientX}px`); s.setProperty('--ry', `${e.clientY}px`)
    put({ accent: key })
  }
  const link = $derived(({ idle: ['cloud_done', 'Wszystko zapisane na serwerze'], busy: ['sync', 'Synchronizuję…'], offline: ['cloud_off', 'Brak połączenia. Zmiany czekają w tej przeglądarce'], signin: ['login', 'Trzeba zalogować się jeszcze raz'], off: ['cloud_off', 'Tryb demo, nic nie jest wysyłane'] } as const)[sync.state])
  let alerts: HTMLElement | undefined = $state()
  let alertsOpen = $state(false)
  /** Moves at once; the page follows. */
  let demoOn = $state(demo)

  function calm(v: boolean) { ui.set('calm', v); installSprings(v || matchMedia('(prefers-reduced-motion: reduce)').matches) }
  function save() {
    const url = URL.createObjectURL(new Blob([JSON.stringify(store.dump(), null, 2)], { type: 'application/json' }))
    const a = Object.assign(document.createElement('a'), { href: url, download: `tend-${clock.today}.json` })
    a.click()
    setTimeout(() => URL.revokeObjectURL(url), 10_000)
    ui.say('Kopia zapisana w pobranych plikach', { icon: 'download' })
  }
</script>

{#snippet toggle(icon: string, label: string, on: boolean, set: (v: boolean) => void, sub = '')}
  <Row {icon} {label} {sub}>{#snippet end()}<Switch {on} {label} onchange={set} />{/snippet}</Row>
{/snippet}

<div class="set">
  <Head over="Kolory, plan dnia i ta przeglądarka" title="Ustawienia" dir={ui.dir} />
  <div class="sheet scroll">
    <div class="two">
      <div class="c">
        <section>
          <h2 class="t-section">Kolor</h2>
          <div class="paint">
            {#each hues as h (h.key)}
              <button class={['sw', { on: accent === h.key }]} style={hue(h.key)} aria-pressed={accent === h.key} aria-label={h.label} onclick={(e) => paint(e, h.key)}>
                <span class="blob"><i class="a"></i><i class="b"></i><i class="d"></i></span><span class="t-small">{h.label}</span>
              </button>
            {/each}
          </div>
          <button class={['tap plain t-chip', { on: !accent }]} onclick={(e) => paint(e, undefined)}><Icon name={accent ? 'palette' : 'check'} size={19} />Domyślny niebieski</button>
          <p class="t-small note">Kolor jest wspólny z telefonem, chyba że telefon bierze kolory z tapety.</p>
        </section>
        <section>
          <h2 class="t-section">Rozkład dnia</h2>
          <div class="group">
            {@render toggle('wb_twilight', 'Pobudka i sen na planie', day.on, (v) => put({ day: { ...day, on: v } }))}
            {#if day.on}
              <div class="pad" transition:fold><Wake wake={day.wake} sleep={day.sleepMin} onchange={(wake) => put({ day: { ...day, wake } })} /></div>
              <div class="pad len" transition:fold>
                <Icon name="bedtime" size={23} /><span class="t-row">Sen {spanLabel(day.sleepMin)}</span>
                <input type="range" min="360" max="540" step="15" value={day.sleepMin} aria-label="Długość snu" style="--v:{(day.sleepMin - 360) / 180}" onchange={(e) => put({ day: { ...day, sleepMin: +e.currentTarget.value } })} />
              </div>
              <div transition:fold>{@render toggle('alarm', 'Bierz godzinę z budzika', day.fromAlarm, (v) => put({ day: { ...day, fromAlarm: v } }), 'Gdy budzik w telefonie jest ustawiony, on wygrywa')}</div>
            {/if}
          </div>
        </section>
        <section>
          <h2 class="t-section">Plan</h2>
          <div class="group">
            {@render toggle('school', 'Lekcje i sprawdziany', p.school, (v) => put({ school: v }))}
            {@render toggle('bolt', 'Poziom energii zadań', p.energyOn, (v) => put({ energyOn: v }))}
          </div>
        </section>
      </div>
      <div class="c">
        <section>
          <h2 class="t-section">Synchronizacja</h2>
          <div class="group">
            <Row icon={link[0]} label={link[1]} sub={[store.pending && sync.state !== 'off' ? `${store.pending} ${plural(store.pending, 'zmiana czeka', 'zmiany czekają', 'zmian czeka')}` : '', sync.lastSuccess ? `Ostatnio ${relativeTime(sync.lastSuccess, clock.ms)}` : ''].filter(Boolean).join(', ')}>
              {#snippet end()}{#if sync.state === 'signin'}<Button size="s" kind="filled" onclick={() => sync.signIn()}>Zaloguj</Button>{:else if sync.state !== 'off'}<Button size="s" icon="sync" onclick={() => sync.now()}>Teraz</Button>{/if}{/snippet}
            </Row>
          </div>
        </section>
        <section>
          <h2 class="t-section">W tej przeglądarce</h2>
          <div class="group">
            {@render toggle('notifications', 'Przypomnienia', ui.local.notify, (v) => askToNotify(v), 'Działają, gdy karta z Tend jest otwarta')}
            {@render toggle('celebration', 'Świętuj skończone rzeczy', ui.local.celebrate, (v) => { ui.set('celebrate', v); if (v) party() }, 'Kształty w powietrzu po ostatniej rzeczy dnia')}
            {@render toggle('animation', 'Mniej ruchu', ui.local.calm, calm)}
          </div>
        </section>
        <section>
          <h2 class="t-section">Powiadomienia</h2>
          <div class="group">
            <Row icon="notifications_active" label="Domyślne przypomnienia" value={alertsLabel(p.defaultAlerts)} bind:el={alerts} onclick={() => (alertsOpen = !alertsOpen)} />
            {@render toggle('sunny', 'Dzień dobry na telefonie', p.morningNote, (v) => put({ morningNote: v }), 'Rano krótko, co dziś czeka')}
            {@render toggle('nightlight', 'Podsumowanie wieczorem na telefonie', p.eveningNote, (v) => put({ eveningNote: v }))}
          </div>
        </section>
        <section>
          <h2 class="t-section">Dane</h2>
          <div class="group">
            {@render toggle('theater_comedy', 'Tryb demo', demoOn, (v) => { demoOn = v; void showDemo(v) }, demo ? 'Dane są zmyślone. Twoje wrócą po wyłączeniu' : 'Zmyślone dane, żeby pokazać Tend innym. Twoje zostają nietknięte')}
            {#if !demo}<Row icon="download" label="Pobierz kopię" sub="Wszystko, co masz w Tend, w jednym pliku JSON" onclick={save} />{/if}
            <Row icon="keyboard" label="Skróty klawiszowe" onclick={() => (ui.help = true)}>{#snippet end()}<kbd>?</kbd>{/snippet}</Row>
            {#if !demo}<Row icon="lock" quiet label="Wyloguj i wyczyść tę przeglądarkę" sub={store.pending ? 'Najpierw muszą wysłać się czekające zmiany' : 'Dane zostają na serwerze i w telefonie'} onclick={() => { if (store.pending) ui.say('Czekam, aż zmiany trafią na serwer', { icon: 'sync' }); else leaveBrowser() }} />{/if}
          </div>
        </section>
        <p class="t-small about">Tend, osobisty organizer. Krój pisma: Google Sans Flex, ikony: Material Symbols.<br /><a href="https://github.com/eapzzz/tend" target="_blank" rel="noopener noreferrer">Kod źródłowy</a>, <a href="/licenses.md" target="_blank">licencje</a></p>
      </div>
    </div>
  </div>
</div>
{#if alertsOpen}<Popover anchor={alerts} onclose={() => (alertsOpen = false)}><PickAlerts value={p.defaultAlerts} onchange={(a) => put({ defaultAlerts: a })} /></Popover>{/if}

<style>
  .set { height: 100%; display: flex; flex-direction: column; }
  .sheet { flex: 1; min-height: 0; padding: 22px 24px 50px; background: var(--pane); border-radius: var(--r-xl); container-type: inline-size; }
  .two { display: grid; grid-template-columns: repeat(2, minmax(0, 640px)); gap: 28px; justify-content: center; }
  .c { display: flex; flex-direction: column; gap: 26px; }
  h2 { padding: 0 6px 10px; color: var(--primary); }
  .paint { display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; }
  .sw { display: flex; flex-direction: column; align-items: center; gap: 8px; padding: 14px 6px 12px; border-radius: 26px; background: var(--card); transition: background-color var(--fxslow), border-radius var(--fast), transform var(--fast); }
  .sw .t-small { text-align: center; }
  .sw:hover { border-radius: 18px; }
  .sw:active { transform: scale(0.95); }
  .sw.on { background: var(--c-box); }
  .sw.on .t-small { color: var(--c-onbox); font-weight: 750; }
  .blob { width: 68px; height: 68px; display: grid; grid-template: 1fr 1fr / 1fr 1fr; clip-path: var(--s-circle); transition: clip-path var(--spatial), transform var(--slow); }
  .sw:hover .blob { transform: rotate(45deg); }
  .on .blob { clip-path: var(--s-cookie9); transform: rotate(90deg) scale(1.06); }
  .a { grid-column: 1 / 3; background: var(--c); } .b { background: color-mix(in srgb, var(--c) 45%, var(--c-box)); } .d { background: var(--c-onbox); }
  .plain { display: flex; align-items: center; gap: 9px; margin-top: 8px; min-height: 44px; width: 100%; padding: 8px 18px; border-radius: 22px; background: var(--card); color: var(--text2); }
  .plain.on { background: var(--secondary-container); color: var(--on-secondary-container); }
  .note { padding: 8px 8px 0; color: var(--text3); }
  .pad { padding: 12px 18px 16px; }
  .len { display: grid; grid-template-columns: auto auto 1fr; align-items: center; gap: 14px; color: var(--text2); }
  .len .t-row { color: var(--text); min-width: 142px; }
  input[type='range'] { appearance: none; height: 44px; background: none; cursor: pointer; width: 100%; }
  input[type='range']::-webkit-slider-runnable-track { height: 16px; border-radius: 8px; background: linear-gradient(90deg, var(--primary) calc(var(--v) * 100%), var(--secondary-container) 0); }
  input[type='range']::-moz-range-track { height: 16px; border-radius: 8px; background: linear-gradient(90deg, var(--primary) calc(var(--v) * 100%), var(--secondary-container) 0); }
  input[type='range']::-webkit-slider-thumb { appearance: none; width: 6px; height: 40px; margin-top: -12px; border-radius: 3px; background: var(--primary); box-shadow: 0 0 0 5px var(--card); transition: transform var(--fast); }
  input[type='range']::-moz-range-thumb { width: 6px; height: 40px; border: 0; border-radius: 3px; background: var(--primary); box-shadow: 0 0 0 5px var(--card); }
  input[type='range']:active::-webkit-slider-thumb { transform: scaleX(0.6); }
  .about { padding: 0 8px; color: var(--text3); line-height: 1.6; }
  @container (max-width: 860px) { .two { grid-template-columns: minmax(0, 640px); } }
  @media (max-width: 899px) { .sheet { padding: 18px 14px 120px; border-radius: var(--r-xl) var(--r-xl) 0 0; } }
</style>
