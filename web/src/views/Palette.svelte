<script lang="ts">
  import { foldText, moneyLabel, parseQuick } from '@tend/core'
  import { tick } from 'svelte'
  import { redo, undo } from '../lib/actions'
  import { clock } from '../lib/clock.svelte'
  import { addDays, cap, long, short } from '../lib/dates'
  import { demo, showDemo } from '../lib/demo'
  import { mod } from '../lib/keys'
  import { ago, look, plural, projectHue } from '../lib/look.svelte'
  import { sync } from '../lib/session.svelte'
  import { store } from '../lib/store.svelte'
  import { hue } from '../lib/theme'
  import { ui, VIEWS } from '../lib/ui.svelte'
  import Dialog from '../ui/Dialog.svelte'
  import Icon from '../ui/Icon.svelte'
  import { smart } from './tasks/sections'

  /** One field for finding and for doing. */
  interface Item { key: string; group: string; icon: string; title: string; sub?: string; colour?: string | null; hint?: string; words?: string; run: () => void; done?: boolean }

  let q = $state('')
  let at = $state(0)
  const from = document.querySelector<HTMLElement>('nav [aria-label="Szukaj i steruj"]') ?? undefined
  const close = () => { ui.palette = false }

  const commands: Item[] = [
    { key: 'add', group: 'Zrób', icon: 'add', title: 'Nowe zadanie', hint: 'N', words: 'dodaj', run: () => ui.add() },
    { key: 'now', group: 'Zrób', icon: 'wand_stars', title: 'Co teraz?', words: 'podpowiedz wylosuj', run: () => (ui.whatNow = true) },
    { key: 'replan', group: 'Zrób', icon: 'event_repeat', title: 'Przeplanuj to, co zostało', words: 'ulozenie zalegle', run: () => { ui.goDay(clock.today, 'day'); ui.replan = true } },
    { key: 'undo', group: 'Zrób', icon: 'undo', title: 'Cofnij', hint: `${mod}Z`, run: undo },
    { key: 'redo', group: 'Zrób', icon: 'redo', title: 'Ponów', hint: `${mod}Shift+Z`, run: redo },
    ...(demo ? [] : [{ key: 'sync', group: 'Zrób', icon: 'sync', title: 'Synchronizuj teraz', run: () => void sync.now() }]),
    { key: 'project', group: 'Zrób', icon: 'folder', title: 'Nowy projekt', run: () => (ui.form = { kind: 'project', id: '' }) },
    { key: 'rhythm', group: 'Zrób', icon: 'autorenew', title: 'Nowy rytm', run: () => { ui.go('rhythms'); ui.form = { kind: 'rhythm', id: '' } } },
    { key: 'wish', group: 'Zrób', icon: 'shopping_bag', title: 'Nowa rzecz do kupienia', words: 'zakupy', run: () => { ui.go('shop'); ui.form = { kind: 'wish', id: '' } } },
    { key: 'game', group: 'Zrób', icon: 'sports_esports', title: 'Nowa gra', run: () => { ui.go('games'); ui.form = { kind: 'game', id: '' } } },
    { key: 'demo', group: 'Zrób', icon: 'theater_comedy', title: demo ? 'Wyłącz tryb demo' : 'Włącz tryb demo', words: 'pokaz zmyslone dane testowe', run: () => showDemo(!demo) },
    { key: 'help', group: 'Zrób', icon: 'keyboard', title: 'Skróty klawiszowe', hint: '?', words: 'pomoc', run: () => (ui.help = true) },
    ...VIEWS.map((v): Item => ({ key: `v/${v.id}`, group: 'Idź do', icon: v.icon, title: v.label, hint: v.key, run: () => ui.go(v.id) })),
    { key: 'v/week', group: 'Idź do', icon: 'calendar_view_week', title: 'Plan tygodnia', run: () => ui.goDay(ui.day, 'week') },
    { key: 'v/month', group: 'Idź do', icon: 'calendar_view_month', title: 'Plan miesiąca', run: () => ui.goDay(ui.day, 'month') },
    ...smart.map((s): Item => ({ key: `l/${s.id}`, group: 'Idź do', icon: s.icon, title: s.label, words: 'lista zadania', run: () => ui.go('tasks', s.id) })),
    { key: 'v/settings', group: 'Idź do', icon: 'settings', title: 'Ustawienia', words: 'kolor wyglad', run: () => ui.go('settings') },
  ]

  const words = $derived(foldText(q.trim()).split(/\s+/).filter(Boolean))
  /** 0 when it does not match; more when the title starts with what was typed. */
  function score(title: string, rest = ''): number {
    if (!words.length) return 0
    const t = foldText(title), r = foldText(rest)
    let s = 0
    for (const w of words) {
      const i = t.indexOf(w)
      if (i === 0) s += 8; else if (i > 0) s += t[i - 1] === ' ' ? 5 : 2; else if (r.includes(w)) s += 1; else return 0
    }
    return s
  }
  function best<T>(list: T[], of: (x: T) => number, n: number): T[] {
    return list.map((x) => [of(x), x] as const).filter(([s]) => s > 0).sort((a, b) => b[0] - a[0]).slice(0, n).map(([, x]) => x)
  }

  /** Open tasks, and of a series without a day today the next one, so it can be found at all. */
  const open = $derived.by(() => {
    const seen = new Set(look.open.map((e) => e.value.seriesId))
    const coming = store.expand(addDays(clock.today, 1), addDays(clock.today, 366)).filter((e) => e.value.seriesId && !seen.has(e.value.seriesId) && seen.add(e.value.seriesId))
    return [...look.open, ...coming]
  })
  const items = $derived.by((): Item[] => {
    if (!words.length) return [...commands.slice(0, 3), ...commands.filter((c) => c.group === 'Idź do').slice(0, 8), commands.find((c) => c.key === 'help')!]
    const out: Item[] = []
    const read = parseQuick(q, clock.today)
    if (read.plannedDate && !read.title.trim()) out.push({ key: 'day', group: 'Idź do', icon: 'event', title: cap(long(read.plannedDate)), sub: short(read.plannedDate, clock.today), run: () => ui.goDay(read.plannedDate!, 'day') })
    out.push(...best(open, (e) => score(e.value.title, `${e.value.notes ?? ''} ${look.project(e.value)?.value.name ?? ''} ${(e.value.tags ?? []).join(' ')}`), 7).map((e): Item => ({
      key: e.id, group: 'Zadania', icon: look.icon(e.value) ?? 'circle', title: e.value.title, colour: look.hue(e.value) ?? null,
      sub: [e.value.plannedDate ? short(e.value.plannedDate, clock.today) + (e.value.plannedTime ? ` ${e.value.plannedTime}` : '') : '', look.project(e.value)?.value.name].filter(Boolean).join(', ') || 'Inbox', run: () => ui.show(e.id),
    })))
    out.push(...best(store.projects, (p) => score(p.value.name), 4).map((p): Item => ({ key: `p:${p.id}`, group: 'Projekty', icon: 'folder', title: p.value.name, colour: projectHue(p), sub: `${look.countOf(`p:${p.id}`) ?? 0} ${plural(look.countOf(`p:${p.id}`) ?? 0, 'otwarte', 'otwarte', 'otwartych')}`, run: () => ui.go('tasks', `p:${p.id}`) })))
    out.push(...best(commands, (c) => score(c.title, c.words), 5))
    out.push(...best(look.tags, (t) => score(t), 3).map((t): Item => ({ key: `t:${t}`, group: 'Projekty', icon: 'label', title: t, sub: 'Tag', run: () => ui.go('tasks', `t:${t}`) })))
    out.push(...best(look.rhythms, (r) => score(r.entry.value.name), 3).map((r): Item => ({ key: r.entry.id, group: 'Rytmy, zakupy i gry', icon: 'autorenew', title: r.entry.value.name, colour: r.entry.value.hue ?? null, sub: r.since === undefined ? 'jeszcze nie zapisane' : ago(r.since), run: () => { ui.go('rhythms'); ui.sel = r.entry.id } })))
    out.push(...best(store.wishes, (w) => score(w.value.title, w.value.note), 3).map((w): Item => ({ key: w.id, group: 'Rytmy, zakupy i gry', icon: 'shopping_bag', title: w.value.title, colour: w.value.hue ?? null, sub: w.value.priceMinor ? moneyLabel(w.value.priceMinor, w.value.currency ?? 'PLN') : undefined, run: () => { ui.go('shop'); ui.form = { kind: 'wish', id: w.id } } })))
    out.push(...best(store.games, (g) => score(g.value.title, g.value.leftOff), 3).map((g): Item => ({ key: g.id, group: 'Rytmy, zakupy i gry', icon: 'sports_esports', title: g.value.title, sub: g.value.leftOff, run: () => { ui.go('games'); ui.form = { kind: 'game', id: g.id } } })))
    out.push(...best(store.done, (e) => score(e.value.title), 4).map((e): Item => ({ key: `d/${e.id}`, group: 'Zrobione', icon: 'check_circle', title: e.value.title, done: true, sub: `zrobione ${short(new Date(e.value.completedAt!).toLocaleDateString('sv'), clock.today)}`, run: () => ui.show(e.id) })))
    // The order of groups follows their best hit; adding is always there, last.
    out.push({ key: 'new', group: 'Dodaj', icon: 'add_task', title: q.trim(), sub: 'Nowe zadanie', hint: `${mod}Enter`, run: () => ui.add({}, box, q.trim()) })
    return out
  })
  const groups = $derived([...new Set(items.map((i) => i.group))].map((g) => ({ g, list: items.filter((i) => i.group === g) })))
  const flat = $derived(groups.flatMap((g) => g.list))
  $effect(() => { void q; at = 0 })

  let box: HTMLElement | undefined
  let list: HTMLElement | undefined = $state()
  let mark = $state({ y: 0, h: 0 })
  let ready = $state(false)
  $effect(() => {
    void flat
    const el = list?.querySelector<HTMLElement>(`[data-i="${at}"]`)
    if (!el) return
    mark = { y: el.offsetTop, h: el.offsetHeight }
    el.scrollIntoView({ block: 'nearest' })
    if (!ready) requestAnimationFrame(() => (ready = true))
  })
  async function run(i: Item) {
    box = list?.closest<HTMLElement>('.box') ?? undefined
    close()
    await tick()
    i.run()
  }
  function key(e: KeyboardEvent) {
    if (e.key === 'ArrowDown') { e.preventDefault(); at = (at + 1) % flat.length }
    else if (e.key === 'ArrowUp') { e.preventDefault(); at = (at - 1 + flat.length) % flat.length }
    else if (e.key === 'Enter') { e.preventDefault(); const i = e.ctrlKey || e.metaKey ? flat.find((x) => x.key === 'new') : flat[at]; if (i) run(i) }
    else if (e.key.toLowerCase() === 'k' && (e.ctrlKey || e.metaKey)) { e.preventDefault(); close() }
  }
  /** The title with the typed letters in bold colour. */
  function marks(title: string): { t: string; on: boolean }[] {
    const f = foldText(title)
    if (f.length !== title.length || !words.length) return [{ t: title, on: false }]
    const on = new Array(title.length).fill(false)
    for (const w of words) { const i = f.indexOf(w); if (i >= 0) on.fill(true, i, i + w.length) }
    const out: { t: string; on: boolean }[] = []
    for (let i = 0; i < title.length; i++) { const l = out.at(-1); if (l && l.on === on[i]) l.t += title[i]; else out.push({ t: title[i], on: on[i] }) }
    return out
  }
  const index = (i: Item) => flat.indexOf(i)
</script>

<Dialog bare place="high" label="Szukaj i steruj" width={640} {from} scrim={false} onclose={close}>
  <div class="pal">
    <label class="q"><Icon name="search" size={26} /><input bind:value={q} data-focus placeholder="Szukaj, idź, zrób" class="t-nav" role="combobox" aria-expanded="true" aria-controls="palette-list" aria-activedescendant="pal-{at}" onkeydown={key} /></label>
    <div class="list scroll" id="palette-list" role="listbox" aria-label="Wyniki" bind:this={list}>
      <span class={['mark', { ready }]} style="height:{mark.h}px;transform:translateY({mark.y}px)"></span>
      {#each groups as { g, list: l } (g)}
        <p class="t-small">{g}</p>
        {#each l as i (i.key)}
          <button class={['it', { on: index(i) === at, done: i.done }]} id="pal-{index(i)}" data-i={index(i)} role="option" aria-selected={index(i) === at} tabindex="-1" style={i.colour === undefined ? '' : hue(i.colour)} onclick={() => run(i)} onpointermove={() => (at = index(i))}>
            <span class={['ic', { col: i.colour !== undefined }]}><Icon name={i.icon} size={21} fill={i.colour !== undefined} /></span>
            <span class="tx"><span class="t-row cut">{#if g === 'Dodaj'}„{i.title}”{:else}{#each marks(i.title) as m, n (n)}{#if m.on}<b>{m.t}</b>{:else}{m.t}{/if}{/each}{/if}</span>{#if i.sub}<span class="t-small cut">{i.sub}</span>{/if}</span>
            {#if i.hint}<kbd>{i.hint}</kbd>{/if}
          </button>
        {/each}
      {/each}
    </div>
  </div>
</Dialog>

<style>
  .pal { display: flex; flex-direction: column; max-height: min(620px, 76vh); }
  .q { display: flex; align-items: center; gap: 14px; padding: 18px 24px 14px; color: var(--text2); }
  .q input { flex: 1; color: var(--text); font-size: 23px; --opsz: 32; --rond: 100; font-weight: 750; }
  .list { position: relative; padding: 0 10px 12px; isolation: isolate; }
  p { padding: 10px 14px 4px; font-weight: 700; color: var(--primary); }
  .mark { position: absolute; z-index: -1; left: 10px; right: 10px; top: 0; border-radius: 18px; background: var(--secondary-container); }
  .mark.ready { transition: transform var(--glide), height var(--fast); }
  .it { display: flex; align-items: center; gap: 13px; width: 100%; min-height: 50px; padding: 5px 14px 5px 8px; border-radius: 18px; animation: in 220ms cubic-bezier(0.2, 0, 0, 1) backwards; }
  @keyframes in { from { opacity: 0; transform: translateY(8px); } }
  .it.on { color: var(--on-secondary-container); }
  .it:active .ic { transform: scale(0.85); }
  .ic { width: 38px; height: 38px; display: grid; place-items: center; border-radius: 50%; background: var(--control); color: var(--text2); flex: none; transition: border-radius var(--fast), transform var(--fast); }
  .ic.col { background: var(--c-box); color: var(--c-onbox); }
  .it.on .ic { border-radius: 13px; }
  .tx { flex: 1; min-width: 0; display: flex; flex-direction: column; }
  .tx b { color: var(--primary); font-weight: 850; }
  .on .t-small { color: inherit; opacity: 0.8; }
  .done .t-row { color: var(--text3); }
</style>
