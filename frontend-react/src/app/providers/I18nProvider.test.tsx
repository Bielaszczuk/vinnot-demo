import { afterEach, expect, it } from 'vitest'
import type { AxiosResponse, InternalAxiosRequestConfig } from 'axios'
import i18n from '@i18n/index'
import http from '@infrastructure/http/http'
import './I18nProvider'

const originalAdapter = http.defaults.adapter
afterEach(async () => {
  http.defaults.adapter = originalAdapter
  await i18n.changeLanguage('es-AR')
})

it('wires the app language into every API request, following a language switch', async () => {
  const seen: unknown[] = []
  http.defaults.adapter = async (config: InternalAxiosRequestConfig): Promise<AxiosResponse> => {
    seen.push(config.headers.get('Accept-Language'))
    return { config, data: {}, status: 200, statusText: 'OK', headers: {} }
  }
  await i18n.changeLanguage('es-AR')
  await http.get('/wines')
  await i18n.changeLanguage('en-US')
  await http.get('/wines')
  expect(seen).toEqual(['es', 'en'])
})
