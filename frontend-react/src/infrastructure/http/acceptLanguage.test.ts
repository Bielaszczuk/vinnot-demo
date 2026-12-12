import { afterEach, describe, expect, it } from 'vitest'
import type { AxiosResponse, InternalAxiosRequestConfig } from 'axios'
import http, { createPublicApiHttp } from './http'
import { apiLanguage, configureHttpLanguage } from './acceptLanguage'

const originalAdapter = http.defaults.adapter
const seen: (string | undefined)[] = []
const capture = async (config: InternalAxiosRequestConfig): Promise<AxiosResponse> => {
  seen.push(config.headers.get('Accept-Language') as string | undefined)
  return { config, data: {}, status: 200, statusText: 'OK', headers: {} }
}

afterEach(() => {
  http.defaults.adapter = originalAdapter
  configureHttpLanguage(undefined)
  seen.length = 0
})

describe('apiLanguage', () => {
  it.each([
    ['es-AR', 'es'],
    ['en-US', 'en'],
    ['en', 'en'],
    ['es', 'es'],
    [undefined, 'es'],
  ])('maps the app language %s to %s', (language, expected) => {
    expect(apiLanguage(language)).toBe(expected)
  })
})

describe('Accept-Language on API requests', () => {
  it('sends the current app language on every request and follows a language switch', async () => {
    let language = 'es-AR'
    configureHttpLanguage(() => language)
    http.defaults.adapter = capture
    await http.get('/wines')
    await http.post('/reviews', {})
    language = 'en-US'
    await http.get('/wines')
    expect(seen).toEqual(['es', 'es', 'en'])
  })

  it('leaves the header out until the app language is wired', async () => {
    http.defaults.adapter = capture
    await http.get('/wines')
    expect(seen).toEqual([undefined])
  })
})

describe('public API clients', () => {
  it('send the same Accept-Language without the session', async () => {
    configureHttpLanguage(() => 'en-US')
    const client = createPublicApiHttp(15000)
    client.defaults.adapter = async (config) => {
      seen.push(config.headers.get('Accept-Language') as string | undefined)
      expect(config.headers.get('Authorization')).toBeUndefined()
      return { config, data: {}, status: 200, statusText: 'OK', headers: {} }
    }
    await client.get('/me/tickets/receipt')
    expect(seen).toEqual(['en'])
    expect(client.defaults.baseURL).toBe(http.defaults.baseURL)
    expect(client.defaults.timeout).toBe(15000)
  })
})
