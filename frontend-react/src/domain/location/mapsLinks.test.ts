import { describe, expect, it } from 'vitest'
import { mapsPlaceUrl, routeDirectionsUrl, routeStopPoint } from './mapsLinks'

const stop = (name: string, latitude: number | null, longitude: number | null) => ({ name, location: { latitude, longitude } })

describe('maps place link', () => {
  it('points at the coordinates when they are valid, zero included', () => {
    expect(mapsPlaceUrl({ latitude: 0, longitude: -68.5, query: 'Bodega' })).toBe('https://maps.google.com/?q=0,-68.5')
  })

  it('falls back to the encoded text query, and to nothing without one', () => {
    expect(mapsPlaceUrl({ latitude: null, longitude: null, query: ' San Martín 12 Mendoza ' })).toBe(
      'https://maps.google.com/?q=San%20Mart%C3%ADn%2012%20Mendoza',
    )
    expect(mapsPlaceUrl({ latitude: 200, longitude: 0, query: '  ' })).toBeNull()
    expect(mapsPlaceUrl({})).toBeNull()
  })
})

describe('route directions link', () => {
  it('keeps origin, destination and the intermediate stops in order, by coordinates or name', () => {
    expect(routeDirectionsUrl([stop('Uno', -33, -68), stop('Dos & Tres', null, null), stop('Cuatro', -33.2, -68.2)])).toBe(
      'https://www.google.com/maps/dir/?api=1&origin=-33,-68&destination=-33.2,-68.2&waypoints=Dos%20%26%20Tres&travelmode=driving',
    )
  })

  it('omits waypoints for two stops and names stops without coordinates', () => {
    expect(routeDirectionsUrl([stop('Origen', null, null), stop('Destino', -33, -68)])).toBe(
      'https://www.google.com/maps/dir/?api=1&origin=Origen&destination=-33,-68&travelmode=driving',
    )
  })

  it('has no link without stops', () => {
    expect(routeDirectionsUrl([])).toBeNull()
  })

  it('describes a stop as coordinates when valid and as its raw name otherwise', () => {
    expect(routeStopPoint(stop('Uno', -33, -68))).toBe('-33,-68')
    expect(routeStopPoint(stop('Dos & Tres', null, 1))).toBe('Dos & Tres')
  })
})
