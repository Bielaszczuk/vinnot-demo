import { render, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { privacyPreferencesService } from '@/application/services/privacyPreferences.service'
import { illustrations } from '@shared/illustrations'
import { MapView } from './MapView'

vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key, i18n: { language: 'es-AR' } }) }))

afterEach(() => {
  privacyPreferencesService.setExternalMaps(false)
  vi.unstubAllEnvs()
})

it('shows the map-unavailable illustration and a retry inside the reserved map box', async () => {
  vi.stubEnv('VITE_GOOGLE_MAPS_API_KEY', '')
  privacyPreferencesService.setExternalMaps(true)
  render(<MapView latitude={-32.9} longitude={-68.8} height="320px" />)
  expect(await screen.findByRole('alert')).toHaveTextContent('eventEditor.mapUnavailable')
  const art = screen.getByRole('presentation')
  expect(art).toHaveAttribute('src', illustrations.mapUnavailable)
  expect(art).toHaveAttribute('alt', '')
  expect(screen.getByRole('button', { name: 'common.retry' })).toBeInTheDocument()
})
