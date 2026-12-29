import { applyQuick, foldText, parseQuick, type Parsed, type Token, type TokenKind } from '@tend/core'
import { projectHue } from './look.svelte'
import type { Day, Task } from './model'
import { store } from './store.svelte'
import { priorityHue } from './theme'

/** What quick add understood: each line that is not blank is one task. */
export interface Read { lines: { text: string; parsed: Parsed }[]; tokens: Token[] }

export function read(text: string, today: Day): Read {
  let at = 0
  const lines = [], tokens: Token[] = []
  for (const line of text.split('\n')) {
    if (line.trim()) {
      const parsed = parseQuick(line, today)
      lines.push({ text: line, parsed })
      for (const t of parsed.tokens ?? []) tokens.push({ ...t, start: t.start + at, end: t.end + at })
    }
    at += line.length + 1
  }
  return { lines, tokens }
}

export const projectNamed = (name: string | undefined) => (name ? store.projects.find((p) => foldText(p.value.name) === foldText(name)) : undefined)

/** The colour a recognised word gets while typing. */
export function tokenColor(t: { kind: TokenKind; label: string }): string {
  switch (t.kind) {
    case 'DATE': case 'DURATION': return 'var(--primary)'
    case 'TIME': return 'var(--tertiary)'
    case 'DEADLINE': return 'var(--h-orange)'
    case 'PRIORITY': { const h = priorityHue(+t.label.slice(-1)); return h ? `var(--h-${h})` : 'var(--text2)' }
    case 'PROJECT': { const p = projectNamed(t.label.replace(/^#/, '')); return `var(--h-${p ? projectHue(p) : 'night'})` }
    case 'TAG': return 'var(--h-leaf)'
  }
}

/** One line over what the buttons chose, before it is saved. The project is only looked up here. */
export function draftOf(text: string, parsed: Parsed, base: Partial<Task>, today: Day): Task {
  const t = applyQuick(text, { ...base, title: '', createdAt: 0 }, today)
  return { ...t, projectId: projectNamed(parsed.project)?.id ?? t.projectId }
}

/** Saves every line and answers with the new ids, in the order they were typed. */
export function saveQuick(r: Read, base: Partial<Task>, today: Day, quiet = false): string[] {
  const ids: string[] = []
  if (!r.lines.length) return ids
  const label = r.lines.length === 1 ? `Dodane: ${r.lines[0].parsed.title}` : `Dodane zadania: ${r.lines.length}`
  store.act(label, () => {
    const projects = r.lines.map((l) => (l.parsed.project ? store.ensureProject(l.parsed.project) : undefined))
    // Newer tasks stand higher, so a pasted list goes in from its end to keep its order.
    for (let i = r.lines.length - 1; i >= 0; i--) {
      const { createdAt: _, ...t } = applyQuick(r.lines[i].text, { ...base, title: '', createdAt: 0 }, today)
      ids.unshift(store.addTask({ ...t, projectId: projects[i] ?? t.projectId }))
    }
  }, quiet)
  return ids
}
