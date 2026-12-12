import { afterEach, expect, it } from 'vitest'
import type { AxiosResponse, InternalAxiosRequestConfig } from 'axios'
import http from '@infrastructure/http/http'
import { adminCatalogSuggestionsClient } from './adminCatalogSuggestions.client'

const originalAdapter = http.defaults.adapter
afterEach(() => { http.defaults.adapter = originalAdapter })

it('lists pending suggestions and approves or rejects one', async () => {
  const requests: InternalAxiosRequestConfig[] = []
  const suggestion = { id: 's-1', status: 'APPROVED' }
  http.defaults.adapter = async (config): Promise<AxiosResponse> => {
    requests.push(config)
    const data = config.method === 'get' ? { items: [suggestion], totalItems: 7 } : suggestion
    return { config, status: 200, statusText: 'OK', headers: {}, data }
  }

  await expect(adminCatalogSuggestionsClient.listPending(1, 20)).resolves.toEqual({ items: [suggestion], totalItems: 7 })
  await expect(adminCatalogSuggestionsClient.approve('s-1', 'r-9')).resolves.toEqual(suggestion)
  await adminCatalogSuggestionsClient.approve('s-2', null)
  await adminCatalogSuggestionsClient.reject('s-3')

  expect(requests.map((request) => [request.method, request.url])).toEqual([
    ['get', '/admin/wine-catalog-suggestions'],
    ['post', '/admin/wine-catalog-suggestions/s-1/approve'],
    ['post', '/admin/wine-catalog-suggestions/s-2/approve'],
    ['post', '/admin/wine-catalog-suggestions/s-3/reject'],
  ])
  expect(requests[0]!.params).toEqual({ page: 1, size: 20 })
  expect(JSON.parse(requests[1]!.data as string)).toEqual({ catalogId: 'r-9' })
  expect(requests[2]!.data).toBeUndefined()
  expect(requests[3]!.data).toBeUndefined()
})
