import js from '@eslint/js'
import globals from 'globals'
import reactHooks from 'eslint-plugin-react-hooks'
import reactRefresh from 'eslint-plugin-react-refresh'
import tseslint from 'typescript-eslint'
import { defineConfig, globalIgnores } from 'eslint/config'

/**
 * Import paths that reach each source layer: its dedicated aliases, the generic
 * `@/` alias, and relative paths that climb out of the importing layer.
 */
const layerAliases = {
  infrastructure: ['@infrastructure/**', '@api/**', '@mocks/**'],
  presentation: ['@presentation/**', '@stores/**', '@hooks/**', '@components/**', '@pages/**'],
  application: ['@application/**', '@services/**'],
  domain: ['@domain/**'],
  app: ['@app/**'],
  'app/providers': ['@app/providers/**'],
}

const forbidLayers = (layers, message) => layers.flatMap(layer => [
  { group: [...layerAliases[layer], `@/${layer}`, `@/${layer}/**`], message },
  { regex: `^(\\.\\./)+${layer}(/|$)`, message },
])

export default defineConfig([
  globalIgnores(['dist', 'coverage']),
  {
    files: ['public/share-assets/*.js'],
    extends: [js.configs.recommended],
    languageOptions: { ecmaVersion: 2022, globals: globals.browser },
  },
  {
    files: ['**/*.{ts,tsx}'],
    extends: [
      js.configs.recommended,
      tseslint.configs.recommended,
      reactHooks.configs.flat.recommended,
      reactRefresh.configs.vite,
    ],
    languageOptions: {
      ecmaVersion: 2020,
      globals: globals.browser,
    },
    rules: {
      // Keep this enabled as warning to surface accidental state-sync effects
      // while allowing intentional effect-driven flows during incremental cleanup.
      'react-hooks/set-state-in-effect': 'warn',
      'react-hooks/preserve-manual-memoization': 'off',
    },
  },
  {
    files: ['src/presentation/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': ['error', {
        patterns: forbidLayers(['infrastructure'], 'Presentation cannot import infrastructure directly; go through an application service.'),
      }],
    },
  },
  {
    files: ['src/domain/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': ['error', {
        patterns: [
          ...forbidLayers(['infrastructure', 'presentation', 'application', 'app'], 'Domain must stay framework/infrastructure agnostic.'),
          {
            group: ['react', 'react/**', 'react-*', 'react-*/**', '@tanstack/**'],
            message: 'Domain must stay framework agnostic: no React or TanStack.',
          },
        ],
      }],
    },
  },
  {
    files: ['src/application/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': ['error', {
        patterns: forbidLayers(['presentation', 'app'], 'Application layer cannot depend on presentation/app.'),
      }],
    },
  },
  {
    files: ['src/infrastructure/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': ['error', {
        patterns: forbidLayers(['presentation', 'app/providers', 'domain'], 'Infrastructure cannot depend on presentation/app providers/domain.'),
      }],
    },
  },
])
