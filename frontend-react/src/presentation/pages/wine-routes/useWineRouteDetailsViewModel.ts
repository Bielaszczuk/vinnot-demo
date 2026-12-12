import redgrapes from '@assets/routes/redgrapes.webp'
import wineriecavabar from '@assets/routes/wineriecavabar.webp'
import winewithmap from '@assets/routes/winewithmap.webp'
import wineyard from '@assets/routes/wineyard.webp'
import { routeDirectionsUrl, routeStopPoint } from '@domain/location/mapsLinks'
import { externalLinksService } from '@services/externalLinks.service'
import { useMemo, useCallback } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useWineRoute } from '@hooks/queries/wineRoute/useWineRoute'
import { useShareLink } from '@hooks/useShareLink'
import { useBackNavigation } from '@hooks/useBackNavigation'
import { isPublicRoute } from '@domain/sharing/publicContent'

export const DIFFICULTY_CONFIG: Record<
  string,
  { color: string; bg: string }
> = {
  short: { color: 'text-success', bg: 'bg-success-soft ring-success/20' },
  medium: { color: 'text-rating', bg: 'bg-warning-soft ring-rating/20' },
  long: { color: 'text-wine-700', bg: 'bg-wine-50 ring-wine-200/60' },
}

const ROUTE_DEFAULT_IMAGES = [
  wineyard,
  winewithmap,
  wineriecavabar,
  redgrapes,
]

function defaultImage(): string {
  return ROUTE_DEFAULT_IMAGES[Math.floor(Math.random() * ROUTE_DEFAULT_IMAGES.length)]!
}

export function useWineRouteDetailsViewModel() {
  const { t } = useTranslation()
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const shareLink = useShareLink()

  const { data: wineRoute, isLoading, isError, error, refetch } = useWineRoute(id)

  const totalDurationMinutes = useMemo(() => {
    if (!wineRoute) return 0
    const stopsSum = wineRoute.stops.reduce((sum, stop) => sum + (stop.duration || 0), 0)
    if (stopsSum > 0) return stopsSum
    return wineRoute.duration > 0 ? wineRoute.duration : 0
  }, [wineRoute])

  const totalDistanceKm = wineRoute?.distance ?? null

  const routeMapQuery = useMemo(() => {
    if (!wineRoute || !wineRoute.stops || wineRoute.stops.length === 0) return null

    const stops = wineRoute.stops
    if (stops.length === 1) {
      const stop = stops[0]
      if (!stop) return null
      return { mode: 'place' as const, query: routeStopPoint(stop) }
    }

    const origin = stops[0]
    const destination = stops[stops.length - 1]
    if (!origin || !destination) return null
    const middleStops = stops.slice(1, -1)

    return {
      mode: 'directions' as const,
      origin: routeStopPoint(origin),
      destination: routeStopPoint(destination),
      waypoints: middleStops.map(routeStopPoint),
    }
  }, [wineRoute])

  const diffConf = wineRoute?.difficulty ? DIFFICULTY_CONFIG[wineRoute.difficulty] : null

  const goBack = useBackNavigation('/wine-routes')

  const goToRoutes = useCallback(() => {
    navigate('/wine-routes')
  }, [navigate])

  // Opened straight from the click (no await before it), so popup blockers let the new tab through.
  const startNavigation = useCallback(() => {
    const url = wineRoute ? routeDirectionsUrl(wineRoute.stops) : null
    if (url) externalLinksService.openInNewTab(url)
  }, [wineRoute])

  const shareRoute = useCallback(() => {
    if (!wineRoute) return
    return shareLink({ kind: 'wine-routes', id: wineRoute.id, title: wineRoute.name })
  }, [shareLink, wineRoute])

  return {
    t,
    id,
    wineRoute,
    isLoading,
    isError,
    error,
    retry: refetch,
    totalDurationMinutes,
    totalDistanceKm,
    routeMapQuery,
    diffConf,
    goBack,
    goToRoutes,
    startNavigation,
    shareRoute,
    canShare: !!wineRoute && isPublicRoute(wineRoute),
    defaultImage,
  }
}
