<script module lang="ts">
  import { iconCode } from '@tend/core'
  const cache = new Map<string, string>()
  export function glyph(name: string): string {
    let c = cache.get(name)
    if (c === undefined) cache.set(name, (c = String.fromCodePoint(iconCode(name) ?? iconCode('circle')!)))
    return c
  }
</script>

<script lang="ts">
  let { name, size, fill = false, weight, class: cls = '' }: { name: string; size?: number; fill?: boolean; weight?: number; class?: string } = $props()
</script>

<span class="icon {cls}" aria-hidden="true" style:--size={size && `${size}px`} style:--fill={fill ? 1 : undefined} style:--w={weight}>{glyph(name)}</span>
