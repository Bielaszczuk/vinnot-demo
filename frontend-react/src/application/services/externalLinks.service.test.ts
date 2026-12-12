import { beforeEach, expect, it, vi } from 'vitest'
import { browserNavigation } from '@infrastructure/platform/browserNavigation'
import { externalLinksService } from './externalLinks.service'

vi.mock('@infrastructure/platform/browserNavigation', () => ({ browserNavigation: { openInNewTab: vi.fn() } }))

beforeEach(() => vi.clearAllMocks())

it('opens a maps or contact link in a new tab', () => {
  externalLinksService.openInNewTab('https://www.google.com/maps/dir/?api=1&origin=a&destination=b&travelmode=driving')
  expect(browserNavigation.openInNewTab).toHaveBeenCalledWith(
    'https://www.google.com/maps/dir/?api=1&origin=a&destination=b&travelmode=driving',
  )
})

it('opens nothing when there is no link', () => {
  externalLinksService.openInNewTab(null)
  expect(browserNavigation.openInNewTab).not.toHaveBeenCalled()
})
