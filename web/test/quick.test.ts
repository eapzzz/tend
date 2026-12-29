import { expect, it, vi } from 'vitest'
// Reading a sentence needs no page, but the modules around it look at one when they load.
vi.hoisted(() => Object.assign(globalThis, { document: { documentElement: { dataset: {} }, addEventListener() {} }, matchMedia: () => ({ matches: false, addEventListener() {} }), addEventListener() {} }))
import { productName } from '../src/lib/life'
import { draftOf, read, saveQuick } from '../src/lib/quick'
import { store } from '../src/lib/store.svelte'

const today = '2026-12-29'

it('finds words in a pasted list at their places in the whole text', () => {
  const text = 'Mleko jutro\n\nDentysta 17:00 p1'
  const r = read(text, today)
  expect(r.lines.map((l) => l.parsed.title)).toEqual(['Mleko', 'Dentysta'])
  expect(r.tokens.map((t) => text.slice(t.start, t.end).trim())).toEqual(['jutro', '17:00', 'p1'])
})

it('saves a list in the order it was typed, with one project for its name', () => {
  const ids = saveQuick(read('Farba #Remont\nWałek #remont', today), {}, today)
  const [a, b] = ids.map((id) => store.tasks.find((t) => t.id === id)!)
  expect([a.value.title, b.value.title]).toEqual(['Farba', 'Wałek'])
  expect(a.value.projectId).toBeTruthy()
  expect(a.value.projectId).toBe(b.value.projectId)
  expect(a.value.createdAt).toBeGreaterThanOrEqual(b.value.createdAt)
})

it('keeps what the buttons chose unless a word says otherwise', () => {
  const base = { plannedDate: today, priority: 2 }
  const kept = read('Zadzwonić', today).lines[0], said = read('Zadzwonić jutro', today).lines[0]
  expect(draftOf(kept.text, kept.parsed, base, today)).toMatchObject({ plannedDate: today, priority: 2 })
  expect(draftOf(said.text, said.parsed, base, today)).toMatchObject({ plannedDate: '2026-12-30', priority: 2 })
})

it('drops the name of the shop from a product', () => {
  expect(productName('Plecak 40 l | Sklep')).toBe('Plecak 40 l')
})
