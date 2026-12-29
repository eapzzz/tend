import { svelte } from '@sveltejs/vite-plugin-svelte'
import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vitest/config'

const at = (p: string) => fileURLToPath(new URL(p, import.meta.url))

export default defineConfig({
  plugins: [svelte()],
  resolve: {
    alias: {
      // ./gradlew :core:jsNodeProductionLibraryDistribution writes it; see docs/engineering/web.md.
      '@tend/core': at('../core/build/dist/js/productionLibrary/tend-core.mjs'),
      '@js-joda/core': at('node_modules/@js-joda/core'),
    },
    // Component tests would otherwise get Svelte's server build.
    conditions: process.env.VITEST ? ['browser'] : undefined,
  },
  build: { target: 'es2023', chunkSizeWarningLimit: 1200, license: { fileName: 'licenses.md' } },
  server: {
    fs: { allow: ['..'] },
    proxy: { '/api': process.env.TEND_SERVER ?? 'http://localhost:8080' },
  },
  // Its files import each other without extensions, which only a bundler accepts.
  test: { server: { deps: { inline: [/material-color-utilities/] } }, include: ['test/**/*.test.ts'], setupFiles: ['fake-indexeddb/auto'] },
})
