import { expect, it } from 'vitest'
import { shapes } from '../src/lib/shapes'
import { palette } from '../src/lib/theme'

it('makes a whole scheme of every accent', () => {
  for (const accent of [undefined, 'coral', 'leaf']) {
    const p = palette(accent)
    expect(Object.values(p).every((v) => /^#[0-9a-f]{6}$/.test(v))).toBe(true)
    expect(p['--primary']).not.toBe(p['--surface'])
  }
})

it('gives every shape the same number of points, so any two can morph', () => {
  expect(new Set(Object.values(shapes).map((s) => s.split(',').length))).toEqual(new Set([120]))
})
