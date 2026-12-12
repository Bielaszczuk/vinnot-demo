import { describe, expect, it } from 'vitest'
import i18next, { type TFunction } from 'i18next'
import { adminRouteDaysAndDistance } from '@/presentation/pages/admin/adminRoutesViewModel.helpers'
import esAR from './locales/es-AR.json'
import enUS from './locales/en-US.json'

async function translator(lng: 'es-AR' | 'en-US'): Promise<TFunction> {
  const instance = i18next.createInstance()
  await instance.init({
    lng,
    fallbackLng: false,
    resources: { 'es-AR': { translation: esAR }, 'en-US': { translation: enUS } },
    interpolation: { escapeValue: false },
  })
  return instance.t
}

function strings(node: unknown, path = ''): [string, string][] {
  if (typeof node === 'string') return [[path, node]]
  if (typeof node !== 'object' || node === null) return []
  return Object.entries(node).flatMap(([key, value]) => strings(value, path ? `${path}.${key}` : key))
}

// Formal (usted) imperatives and pronouns that do not belong in the Rioplatense (voseo) interface.
const USTED = /\b(Seleccione|Edite|Agregue|Administre|Envíe|Revise|Revíselo|Ingrese|Escriba|Elija|Complete|Intente|Pruebe|Busque|Use|Mueva|Separe|Solicite|Actualice|Amplíe|Abra|Diseñe|Complételos|Su cuenta|usted)\b/

describe('admin copy', () => {
  it('says how many posts the planner created, in the singular for one', async () => {
    const es = await translator('es-AR')
    const en = await translator('en-US')
    const range = { from: '2026-11-16', to: '2026-11-29' }
    expect(es('admin.socialPosts.planned', { count: 1, ...range })).toBe('Se creó 1 publicación del 2026-11-16 al 2026-11-29.')
    expect(es('admin.socialPosts.planned', { count: 5, ...range })).toBe('Se crearon 5 publicaciones del 2026-11-16 al 2026-11-29.')
    expect(en('admin.socialPosts.planned', { count: 1, ...range })).toBe('1 post created from 2026-11-16 to 2026-11-29.')
    expect(en('admin.socialPosts.planned', { count: 5, ...range })).toBe('5 posts created from 2026-11-16 to 2026-11-29.')
  })

  it('counts the wineries of a route without "(s)"', async () => {
    const es = await translator('es-AR')
    const en = await translator('en-US')
    expect(es('admin.routes.routeWithWineries', { count: 1 })).toBe('Ruta con 1 bodega')
    expect(es('admin.routes.routeWithWineries', { count: 3 })).toBe('Ruta con 3 bodegas')
    expect(en('admin.routes.routeWithWineries', { count: 1 })).toBe('Route with 1 winery')
    expect(en('admin.routes.routeWithWineries', { count: 3 })).toBe('Route with 3 wineries')
  })

  it('shows the days and the distance of a route with their units and no unit on a missing value', async () => {
    const es = await translator('es-AR')
    const en = await translator('en-US')
    expect(adminRouteDaysAndDistance({ estimatedDays: 1, totalDistance: 42.5 }, en, 'en-US')).toBe('1 day / 42.5 km')
    expect(adminRouteDaysAndDistance({ estimatedDays: 3, totalDistance: 1250 }, en, 'en-US')).toBe('3 days / 1,250 km')
    expect(adminRouteDaysAndDistance({ estimatedDays: 1, totalDistance: 42.5 }, es, 'es-AR')).toBe('1 día / 42,5 km')
    expect(adminRouteDaysAndDistance({ estimatedDays: null, totalDistance: null }, en, 'en-US')).toBe('— / —')
    expect(adminRouteDaysAndDistance({ estimatedDays: 2, totalDistance: 0 }, es, 'es-AR')).toBe('2 días / —')
  })

  it('addresses the team with voseo, never with usted', () => {
    const formal = strings(esAR.admin, 'admin').filter(([, text]) => USTED.test(text))
    expect(formal).toEqual([])
  })
})
