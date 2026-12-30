<script lang="ts">
  import { onDestroy } from 'svelte'
  import { duplicate, isDone, place, toggleDone, trash } from '../lib/actions'
  import { clock } from '../lib/clock.svelte'
  import { cap, dayOfMs, hhmm, long, minutesOf, short } from '../lib/dates'
  import { rhythmHue } from '../lib/life'
  import { deadlineLabel, durationLabel, look, projectHue } from '../lib/look.svelte'
  import type { Entry, Scope, Task } from '../lib/model'
  import { store, tidy } from '../lib/store.svelte'
  import { hue } from '../lib/theme'
  import { ui } from '../lib/ui.svelte'
  import { alertsLabel, energies, repeatLabel } from '../lib/words'
  import Button from '../ui/Button.svelte'
  import Check from '../ui/Check.svelte'
  import Chip from '../ui/Chip.svelte'
  import Icon from '../ui/Icon.svelte'
  import IconButton from '../ui/IconButton.svelte'
  import MenuItem from '../ui/MenuItem.svelte'
  import PickAlerts from '../ui/pick/PickAlerts.svelte'
  import PickDate from '../ui/pick/PickDate.svelte'
  import PickProject from '../ui/pick/PickProject.svelte'
  import PickRepeat from '../ui/pick/PickRepeat.svelte'
  import PickStyle from '../ui/pick/PickStyle.svelte'
  import PickTags from '../ui/pick/PickTags.svelte'
  import PickTime from '../ui/pick/PickTime.svelte'
  import Popover from '../ui/Popover.svelte'
  import Priority from '../ui/Priority.svelte'
  import Row from '../ui/Row.svelte'
  import { fold, pop } from '../lib/motion'
  import Checklist from './Checklist.svelte'

  let { e }: { e: Entry<Task> } = $props()

  // A plain task saves as you type. A piece of a series waits, because someone has to say how far the change reaches.
  let draft: Task | null = $state.raw(null)
  const rule = $derived(store.ruleOf(e.value))
  const shown = $derived<Task>(e.value.seriesId ? { ...e.value, repeat: rule } : e.value)
  const t = $derived(draft ?? shown)
  const done = $derived(isDone(e))

  function change(c: Partial<Task>) {
    const next = { ...t, ...c }
    if (e.value.seriesId) draft = JSON.stringify(tidy(next)) === JSON.stringify(tidy(shown)) ? null : next
    else store.act('', () => store.edit(e, next))
  }

  const ruled = $derived(!!draft && JSON.stringify(tidy(t.repeat ?? null)) !== JSON.stringify(tidy(rule ?? null)))
  function commit(before: Entry<Task>, after: Task, scope: Scope, newRule: boolean) {
    const { repeat, ...rest } = after
    store.act('Zapisane', () => {
      if (newRule && !repeat) { store.endSeries(before.value.seriesId!, before.value.occurrenceDate ?? before.value.plannedDate!); store.edit(before, rest) }
      else store.edit(before, newRule ? after : rest, scope)
    })
  }
  function keep(scope: Scope) { const d = draft!; draft = null; commit(e, d, scope, ruled) }
  onDestroy(() => {
    if (!draft) return
    const [was, now, r] = [e, draft, ruled]
    if (r && !now.repeat) commit(was, now, 'THIS', true)
    else ui.ask = { title: 'Zapisać zmiany?', noThis: r, run: (s) => commit(was, now, s, r) }
  })

  /** The task whose hour is only the first good one of its day, so another day brings its own. */
  let follows = ''
  type Menu = 'date' | 'time' | 'deadline' | 'repeat' | 'alerts' | 'project' | 'tags' | 'energy' | 'style' | 'more'
  let menu: Menu | null = $state(null)
  let anchor: HTMLElement | undefined = $state()
  const open = (m: Menu) => (ev: Event) => { anchor = ev.currentTarget as HTMLElement; menu = menu === m ? null : m }
  const close = () => { menu = null }

  // Once a plain task repeats, the lists draw its first occurrence, so the panel goes on with that one.
  $effect(() => { if (e.value.repeat && !menu) { const id = store.shownAs(e.id); if (id !== e.id) ui.show(id) } })

  const start = $derived(t.plannedTime ? minutesOf(t.plannedTime) : null)
  const len = $derived(t.durationMin ?? 0)
  const project = $derived(look.project(t))
  const due = $derived(t.deadline ? deadlineLabel(t.deadline, clock.today) : null)
  const energy = $derived(energies.find((x) => x.value === t.energy))
  const links = $derived([...new Set((t.notes ?? '').match(/https?:\/\/[^\s<>"')\]]+/g) ?? [])])
  const rhythm = $derived(t.rhythmId ? store.get('rhythm', t.rhythmId) : undefined)
  const kids = $derived(store.children(e.id))
  const running = $derived(t.plannedDate === clock.today && start !== null && clock.minute >= start && clock.minute < start + Math.max(1, len))
</script>

<article class="panel" style={hue(look.hue(t))}>
  <header>
    <div class="bar">
      <IconButton icon="close" label="Zamknij" shortcut="Esc" kind="hue" onclick={() => ui.show(null)} />
      <span></span>
      {#if !done}<IconButton icon="adjust" label="Fokus" shortcut="F" kind="hue" onclick={() => (ui.focus = e.id)} />{/if}
      <IconButton icon="more_vert" label="Więcej" kind="hue" on={menu === 'more'} onclick={open('more')} />
    </div>
    <div class="top">
      <div class="pill" style="height:{start !== null && len ? 96 + Math.min(len, 120) * 0.35 : 68}px">
        <button class={['tap ico', { lit: done }]} aria-label="Kolor i ikona" data-tip="Kolor i ikona" onclick={open('style')}>
          {#key look.icon(t) ?? t.emoji}<span>{#if t.emoji && !look.icon(t)}{t.emoji}{:else}<Icon name={look.icon(t) ?? 'circle'} size={32} fill={done} />{/if}</span>{/key}
        </button>
        <button class="brush" aria-label="Kolor i ikona" tabindex="-1" onclick={open('style')}><Icon name="palette" size={18} fill /></button>
      </div>
      <div class="name">
        {#if start !== null}<p class="t-meta num">{len ? `${hhmm(start)}–${hhmm(start + len)}, ${durationLabel(len)}` : t.plannedTime}{#if running}<b>teraz</b>{/if}</p>{/if}
        <textarea rows="1" value={t.title} aria-label="Nazwa zadania" placeholder="Np. Odpisać na maile" oninput={(ev) => { const title = ev.currentTarget.value.replace(/\n/g, ' '); if (title.trim()) change({ title }) }} onblur={(ev) => { if (!ev.currentTarget.value.trim()) ev.currentTarget.value = t.title }} onkeydown={(ev) => { if (ev.key === 'Enter') { ev.preventDefault(); ev.currentTarget.blur() } }}></textarea>
      </div>
      <Check {done} size={30} onchange={() => toggleDone(e)} label={done ? 'Zrobione, cofnij' : 'Oznacz jako zrobione'} />
    </div>
  </header>

  <div class="body scroll">
    <Priority value={t.priority} onpick={(p) => change({ priority: p })} />
    <div class="group">
      <Row icon="calendar_month" label={t.plannedDate ? cap(long(t.plannedDate)) : 'Bez daty'} value={t.plannedDate ? short(t.plannedDate, clock.today) : ''} quiet={!t.plannedDate} onclick={open('date')} />
      <Row icon="schedule" label={start === null ? 'Dodaj godzinę' : len ? `${hhmm(start)}–${hhmm(start + len)}` : t.plannedTime!} value={start !== null && len ? durationLabel(len) : ''} quiet={start === null} onclick={open('time')} />
      <Row icon="hourglass_top" label={t.deadline ? `Termin: ${long(t.deadline)}` : 'Dodaj termin'} tint={due?.color} quiet={!t.deadline} onclick={open('deadline')} />
      <Row icon="repeat" label={t.repeat ? repeatLabel(t.repeat, t.plannedDate ?? clock.today) : 'Powtarzaj'} quiet={!t.repeat} onclick={open('repeat')} />
      <Row icon={t.alerts?.length === 0 ? 'notifications_off' : 'notifications'} label={alertsLabel(t.alerts)} quiet={!t.alerts} onclick={open('alerts')} />
    </div>
    <div class="chips">
      <Chip icon="folder" label={project?.value.name ?? 'Projekt'} hue={project && projectHue(project)} onclick={open('project')} />
      <Chip icon="label" label={t.tags?.join(', ') || 'Tagi'} onclick={open('tags')} />
      {#if store.prefs.energyOn}<Chip icon={energy?.icon ?? 'bolt'} label={energy?.short ?? 'Energia'} onclick={open('energy')} />{/if}
      {#if rhythm}<Chip icon="autorenew" label={rhythm.value.name} hue={rhythmHue(rhythm)} onclick={() => { ui.sel = rhythm.id; ui.go('rhythms') }} />{/if}
    </div>
    {#if kids.length}
      <div class="group">{#each kids as k (k.id)}<div class="kid"><Check size={22} done={!!k.value.completedAt} label={k.value.title} onchange={(d) => store.act('', () => store.put('task', k.id, { ...k.value, completedAt: d ? Date.now() : undefined }))} /><span class={{ off: k.value.completedAt }}>{k.value.title}</span></div>{/each}</div>
    {/if}
    <Checklist items={t.checklist ?? []} onchange={(l) => change({ checklist: l })} />
    <label class="notes"><Icon name="notes" size={22} /><textarea rows="3" value={t.notes ?? ''} placeholder="Notatki, linki do spotkań, numery telefonów" oninput={(ev) => change({ notes: ev.currentTarget.value })}></textarea></label>
    {#if links.length}<div class="chips">{#each links as l (l)}<a class="tap t-chip lk" href={l} target="_blank" rel="noreferrer noopener" transition:pop><Icon name="open_in_new" size={17} /><span class="cut">{l.replace(/^https?:\/\/(www\.)?/, '')}</span></a>{/each}</div>{/if}
    <footer class="t-small"><span>Dodane {short(dayOfMs(t.createdAt), clock.today)}</span><Button kind="plain" size="s" icon="delete" onclick={() => trash([e])}>Usuń</Button></footer>
  </div>

  {#if draft}
    <div class="ask" transition:fold>
      <span class="t-row">To zadanie się powtarza. Co zmienić?</span>
      <div>
        {#if ruled && !draft.repeat}<Button kind="filled" size="s" onclick={() => keep('THIS')}>Zakończ serię na tym dniu</Button>
        {:else}
          {#if !ruled}<Button kind="filled" size="s" onclick={() => keep('THIS')}>Tylko to</Button>{/if}
          <Button size="s" kind={ruled ? 'filled' : 'tonal'} onclick={() => keep('FUTURE')}>To i następne</Button>
          <Button size="s" onclick={() => keep('ALL')}>Całą serię</Button>
        {/if}
        <IconButton icon="undo" label="Odrzuć zmiany" size={36} onclick={() => (draft = null)} />
      </div>
    </div>
  {/if}
</article>

{#if menu}
  {#key menu}
    <Popover {anchor} onclose={close} side={menu === 'more' || menu === 'style' ? 'bottom' : 'left'} align={menu === 'more' ? 'end' : 'start'}>
      {#if menu === 'date'}<PickDate value={t.plannedDate} none="Bez daty, do Inboxu" onpick={(d) => { change({ plannedDate: d, plannedTime: !d ? undefined : t.plannedTime && follows === e.id ? hhmm(look.first(d)) : t.plannedTime }); close() }} />
      {:else if menu === 'deadline'}<PickDate value={t.deadline} none="Bez terminu" onpick={(d) => { change({ deadline: d }); close() }} />
      {:else if menu === 'time'}<PickTime task={t} id={e.id} onchange={(c, f) => { if ('plannedTime' in c) follows = f ? e.id : ''; change({ plannedDate: t.plannedDate ?? clock.today, ...c }); if ('plannedTime' in c && !c.plannedTime) close() }} />
      {:else if menu === 'repeat'}<PickRepeat task={t} rule={t.repeat} onchange={change} />
      {:else if menu === 'alerts'}<PickAlerts value={t.alerts ?? store.prefs.defaultAlerts} onchange={(a) => change({ alerts: a })} />
      {:else if menu === 'project'}<PickProject value={t.projectId} onpick={(p) => { change({ projectId: p }); close() }} />
      {:else if menu === 'tags'}<PickTags value={t.tags ?? []} onchange={(tags) => change({ tags })} />
      {:else if menu === 'energy'}{#each energies as x (x.value)}<MenuItem icon={x.icon} label={x.label} on={t.energy === x.value} onclick={() => { change({ energy: x.value }); close() }} />{/each}<MenuItem icon="close" label="Bez oceny" onclick={() => { change({ energy: undefined }); close() }} />
      {:else if menu === 'style'}<PickStyle color={t.color} icon={t.icon} title={t.title} onchange={(c) => change(c)} />
      {:else}
        <MenuItem icon="content_copy" label="Duplikuj" onclick={() => { close(); duplicate(e) }} />
        <MenuItem icon="today" label="Na dziś" onclick={() => { close(); place([e], clock.today) }} />
        <MenuItem icon="inbox" label="Bez dnia, do Inboxu" onclick={() => { close(); place([e], undefined) }} />
        <MenuItem icon="delete" label="Usuń" danger onclick={() => { close(); trash([e]) }} />
      {/if}
    </Popover>
  {/key}
{/if}

<style>
  .panel { height: 100%; display: flex; flex-direction: column; overflow: hidden; border-radius: inherit; }
  header { background: var(--c-box); color: var(--c-onbox); padding: 10px 12px 18px; transition: background-color var(--fxslow); position: relative; }
  .bar { display: flex; gap: 2px; }
  .bar span { flex: 1; }
  .top { display: flex; align-items: center; gap: 16px; padding: 4px 8px 0 14px; }
  .top :global(.check) { --c-on: var(--c-box); }
  .pill { position: relative; width: 66px; flex: none; transition: height var(--spatial); }
  .ico { width: 100%; height: 100%; display: grid; place-items: center; border-radius: 33px; box-shadow: inset 0 0 0 3px var(--c); color: var(--c); font-size: 30px; line-height: 1; transition: background-color var(--fxslow), color var(--fx); }
  .ico span { display: grid; animation: in var(--fast); }
  @keyframes in { from { transform: scale(0.3) rotate(-40deg); } }
  .ico.lit { background: var(--c); color: var(--c-on); }
  .brush { position: absolute; left: -9px; bottom: -7px; width: 34px; height: 34px; display: grid; place-items: center; background: var(--c); color: var(--c-on); clip-path: var(--s-cookie6); transition: clip-path var(--spatial), transform var(--spatial); }
  .pill:hover .brush { clip-path: var(--s-flower); transform: rotate(72deg); }
  .name { flex: 1; min-width: 0; }
  .name p { color: inherit; opacity: 0.8; }
  .name b { margin-left: 8px; padding: 1px 8px; border-radius: 8px; background: var(--c); color: var(--c-on); font-size: 12px; }
  .name textarea { font-size: 23px; font-weight: 850; line-height: 1.16; letter-spacing: -0.01em; --opsz: 32; --rond: 100; padding: 2px 0 6px; box-shadow: 0 2px 0 -0.5px transparent; transition: box-shadow var(--fx); }
  .name textarea:hover { box-shadow: 0 2px 0 -0.5px color-mix(in srgb, currentColor 30%, transparent); }
  .name textarea:focus { box-shadow: 0 2px 0 -0.5px currentColor; }
  .name textarea::placeholder { color: inherit; opacity: 0.5; }
  .body { flex: 1; min-height: 0; padding: 16px 4px 20px 14px; display: flex; flex-direction: column; gap: 14px; }
  .body > :global(*) { flex: none; animation: rise var(--spatial) backwards; }
  .body > :global(:nth-child(2)) { animation-delay: 30ms; } .body > :global(:nth-child(3)) { animation-delay: 60ms; } .body > :global(:nth-child(4)) { animation-delay: 90ms; } .body > :global(:nth-child(n + 5)) { animation-delay: 120ms; }
  @keyframes rise { from { transform: translateY(24px); opacity: 0; } }
  .chips { display: flex; flex-wrap: wrap; gap: 8px; }
  .kid { display: flex; align-items: center; gap: 14px; padding: 12px 17px; font-weight: 600; }
  .off { color: var(--text3); text-decoration: line-through; }
  .notes { display: flex; gap: 14px; padding: 15px 16px; border-radius: 24px; background: var(--card); color: var(--text3); cursor: text; }
  .notes textarea { flex: 1; color: var(--text); min-height: 66px; line-height: 1.5; }
  .lk { display: inline-flex; align-items: center; gap: 7px; height: 36px; max-width: 100%; padding: 0 14px; border-radius: 12px; background: var(--card); text-decoration: none; transition: border-radius var(--fast); }
  .lk:hover { border-radius: 18px; }
  footer { display: flex; align-items: center; justify-content: space-between; padding: 0 0 0 8px; color: var(--text3); }
  .ask { padding: 14px 16px 16px; background: var(--secondary-container); color: var(--on-secondary-container); border-radius: 24px 24px 0 0; }
  .ask div { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; padding-top: 10px; }
</style>
