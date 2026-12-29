import { Blend, Hct, MaterialDynamicColors, SchemeTonalSpot, TonalPalette, hexFromArgb, type DynamicColor } from '@material/material-color-utilities'
import { paletteKey, paletteList } from '@tend/core'

const roles = [
  'primary', 'onPrimary', 'primaryContainer', 'onPrimaryContainer', 'secondary', 'onSecondary', 'secondaryContainer', 'onSecondaryContainer',
  'tertiary', 'onTertiary', 'tertiaryContainer', 'onTertiaryContainer', 'error', 'onError', 'errorContainer', 'onErrorContainer',
  'surface', 'onSurface', 'onSurfaceVariant', 'outline', 'outlineVariant', 'inverseSurface', 'inverseOnSurface', 'inversePrimary',
  'surfaceContainerLowest', 'surfaceContainerLow', 'surfaceContainer', 'surfaceContainerHigh', 'surfaceContainerHighest', 'surfaceBright',
] as const
const kebab = (s: string) => s.replace(/[A-Z]/g, (c) => `-${c.toLowerCase()}`)

export const hues = paletteList()
/** The browser cannot know the phone's wallpaper; this blue gives nearly the colours the owner sees there. */
export const DEFAULT_ACCENT = 'deepblue'

/** The dark Material scheme of one colour (the 2021 tones, which Android draws wallpaper colours with) and the tones of every task colour, as CSS variables. */
export function palette(accent: string | undefined): Record<string, string> {
  const seed = hues.find((h) => h.key === (paletteKey(accent) ?? DEFAULT_ACCENT))!.argb >>> 0
  const scheme = new SchemeTonalSpot(Hct.fromInt(seed), true, 0, '2021')
  const m = new MaterialDynamicColors()
  const vars: Record<string, string> = {}
  for (const r of roles) vars[`--${kebab(r)}`] = hexFromArgb((m[r]() as DynamicColor).getArgb(scheme))
  const primary = m.primary().getArgb(scheme)
  for (const h of hues) {
    const p = TonalPalette.fromInt(Blend.harmonize(h.argb >>> 0, primary))
    for (const [name, tone] of [['', 80], ['-on', 20], ['-box', 30], ['-onbox', 90], ['-deep', 20]] as const) vars[`--h-${h.key}${name}`] = hexFromArgb(p.tone(tone))
  }
  return vars
}

export function applyTheme(accent: string | undefined) {
  const vars = palette(accent)
  for (const [k, v] of Object.entries(vars)) document.documentElement.style.setProperty(k, v)
  document.querySelector('meta[name=theme-color]')?.setAttribute('content', vars['--surface'])
}

/** Sets --c, --c-on, --c-box, --c-onbox for an element; without a colour they are the app's own. */
export function hue(name: string | null | undefined): string {
  const k = paletteKey(name)
  return k
    ? `--c:var(--h-${k});--c-on:var(--h-${k}-on);--c-box:var(--h-${k}-box);--c-onbox:var(--h-${k}-onbox)`
    : '--c:var(--primary);--c-on:var(--on-primary);--c-box:var(--primary-container);--c-onbox:var(--on-primary-container)'
}

/** For things never coloured by hand, so a list still looks varied. Same sum as the phone's String.hashCode. */
export function autoHue(seed: string): string {
  let h = 0
  for (let i = 0; i < seed.length; i++) h = (Math.imul(h, 31) + seed.charCodeAt(i)) | 0
  return hues[((h % hues.length) + hues.length) % hues.length].key
}

export const priorityHue = (p: number | undefined) => ({ 1: 'red', 2: 'orange', 3: 'night' })[p as 1 | 2 | 3]
