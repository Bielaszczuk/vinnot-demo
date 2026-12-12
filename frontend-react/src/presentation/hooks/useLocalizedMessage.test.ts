import { act, renderHook } from '@testing-library/react'
import { expect, it, vi } from 'vitest'
import { useLocalizedMessage } from './useLocalizedMessage'

const i18n = vi.hoisted(() => ({ language: 'es' }))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => `${i18n.language}:${key}` }) }))

it('shows a message in the current interface language, also after switching it', () => {
  const { result, rerender } = renderHook(() => useLocalizedMessage((t) => t('auth.missingActionToken')))
  expect(result.current[0]).toBe('es:auth.missingActionToken')
  act(() => result.current[1]((t) => t('auth.resetLinkSent')))
  expect(result.current[0]).toBe('es:auth.resetLinkSent')
  i18n.language = 'en'
  rerender()
  expect(result.current[0]).toBe('en:auth.resetLinkSent')
  act(() => result.current[1](null))
  expect(result.current[0]).toBeNull()
})

it('starts empty without an initial message', () => {
  expect(renderHook(() => useLocalizedMessage()).result.current[0]).toBeNull()
})
