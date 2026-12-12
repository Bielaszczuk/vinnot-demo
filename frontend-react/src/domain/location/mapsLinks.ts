import { hasCoordinates } from './coordinates'

/** A place to show on a map: coordinates when known, otherwise a free-text query (address, city or name). */
export interface MapsPlaceTarget {
  latitude?: number | null
  longitude?: number | null
  query?: string | null
}

/** A stop of an ordered route, located by coordinates or, without them, by its name. */
export interface MapsRouteStop {
  name: string
  location: { latitude?: number | null; longitude?: number | null }
}

/** External map link for one place, or null when there is nothing to locate. */
export function mapsPlaceUrl(target: MapsPlaceTarget): string | null {
  if (hasCoordinates(target)) return `https://maps.google.com/?q=${target.latitude},${target.longitude}`
  const query = target.query?.trim()
  return query ? `https://maps.google.com/?q=${encodeURIComponent(query)}` : null
}

/** How Maps locates a route stop: `lat,lng` when valid, otherwise its name (not encoded). */
export function routeStopPoint(stop: MapsRouteStop): string {
  return hasCoordinates(stop.location) ? `${stop.location.latitude},${stop.location.longitude}` : stop.name
}

function encodedStopPoint(stop: MapsRouteStop): string {
  return hasCoordinates(stop.location) ? routeStopPoint(stop) : encodeURIComponent(stop.name)
}

/**
 * Driving directions through every stop in order: the first is the origin, the last the destination and the rest
 * waypoints. Null for a route without stops.
 */
export function routeDirectionsUrl(stops: readonly MapsRouteStop[]): string | null {
  const origin = stops[0]
  const destination = stops[stops.length - 1]
  if (!origin || !destination) return null
  const waypoints = stops.slice(1, -1).map(encodedStopPoint)
  return 'https://www.google.com/maps/dir/?api=1'
    + `&origin=${encodedStopPoint(origin)}`
    + `&destination=${encodedStopPoint(destination)}`
    + (waypoints.length > 0 ? `&waypoints=${waypoints.join('|')}` : '')
    + '&travelmode=driving'
}
