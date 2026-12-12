import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { Event, EventOrganizer } from '@domain/event/event.types'
import { EventDetailsPage } from './EventDetailsPage'
import { illustrations } from '@shared/illustrations'

const viewModel = vi.hoisted(() => ({ current: {} as Record<string, unknown> }))

vi.mock('./useEventDetailsViewModel', () => ({ useEventDetailsViewModel: () => viewModel.current }))
vi.mock('./EventDetailsHero', () => ({ EventDetailsHero: () => null }))
vi.mock('./EventDetailsSidebar', () => ({ EventDetailsSidebar: () => null }))
vi.mock('./EventRegistrationModal', () => ({ EventRegistrationModal: () => null }))
const communityActions = vi.hoisted(() => vi.fn<(props: Record<string, unknown>) => React.ReactElement | null>(() => null))
vi.mock('@components/features/community/CommunityActions', () => ({ CommunityActions: communityActions }))

function eventWith(organizer: EventOrganizer): Event {
  return {
    id: 'event',
    title: 'Harvest tasting',
    description: '',
    type: 'TASTING',
    startDate: new Date('2026-11-20T18:00:00Z'),
    endDate: new Date('2026-11-20T21:00:00Z'),
    location: { name: 'Cellar', address: '', city: 'Mendoza', region: '', country: 'AR', latitude: null, longitude: null },
    organizer,
    imageUrl: null,
    mapEmbedUrl: null,
    price: null,
    maxAttendees: 10,
    currentAttendees: 2,
    availableSpots: 8,
    status: 'PUBLISHED',
    isAvailable: true,
    tags: [],
  } as unknown as Event
}

function showEvent(organizer: EventOrganizer, extra: Record<string, unknown> = {}) {
  viewModel.current = {
    t: (key: string) => key,
    event: eventWith(organizer),
    isLoading: false,
    isError: false,
    registrationModalOpen: false,
    ...extra,
  }
  return render(<EventDetailsPage />)
}

describe('EventDetailsPage organizer card', () => {
  beforeEach(() => {
    viewModel.current = {}
  })

  it('shows the organizer contact details it has', () => {
    showEvent({ id: 'org', name: '', email: 'org@vinnot.com', phone: null })

    expect(screen.getByText('events.organizer')).toBeInTheDocument()
    expect(screen.getByText('org@vinnot.com')).toBeInTheDocument()
    expect(document.querySelectorAll('svg.lucide-map-pin')).toHaveLength(1)
  })

  it('leaves the organizer card out when there is nothing to show', () => {
    showEvent({ id: 'org', name: '', email: '', phone: null })

    expect(screen.queryByText('events.organizer')).not.toBeInTheDocument()
  })

  it('does not let the organizer report their own event', () => {
    showEvent({ id: 'org', name: '', email: 'org@vinnot.com', phone: null })

    expect(communityActions).toHaveBeenCalledWith(
      expect.objectContaining({ targetType: 'EVENT', targetId: 'event', ownerId: 'org' }),
      undefined,
    )
  })
  it('offers Share only while the event has a public page', () => {
    const view = showEvent({ id: 'org', name: '', email: '', phone: null }, { canShare: false })
    expect(screen.queryByRole('button', { name: /events.share/ })).toBeNull()
    view.unmount()
    showEvent({ id: 'org', name: '', email: '', phone: null }, { canShare: true })
    expect(screen.getByRole('button', { name: /events.share/ })).toBeInTheDocument()
  })
  it('puts the report and block menu in the action row, next to Share', () => {
    communityActions.mockImplementation(() => <button type="button">community.moreOptions</button>)
    showEvent({ id: 'org', name: '', email: '', phone: null }, { canShare: true })
    expect(communityActions).toHaveBeenLastCalledWith(expect.objectContaining({ variant: 'menu' }), undefined)
    const share = screen.getByRole('button', { name: /events.share/ })
    const menu = screen.getByRole('button', { name: 'community.moreOptions' })
    expect(share.parentElement).toBe(menu.parentElement)
    communityActions.mockImplementation(() => null)
  })

  it('shows the not-found state with a way back to the events list', () => {
    // A nonexistent id (malformed or a 404 for a well-formed UUID) gets the same page, not the generic error.
    viewModel.current = { t: (key: string) => key, event: null, isLoading: false, isError: false, notFound: true, registrationModalOpen: false }
    render(<MemoryRouter><EventDetailsPage /></MemoryRouter>)
    expect(screen.getByRole('heading', { name: 'events.notFound' })).toBeInTheDocument()
    expect(document.querySelector(`img[src="${illustrations.notFound}"]`)).not.toBeNull()
    expect(screen.getByRole('link', { name: /events.backToEvents/ })).toHaveAttribute('href', '/events')
    expect(screen.queryByRole('button', { name: /common.retry/ })).toBeNull()
  })

  it('links the organizer email, phone and the event website', () => {
    viewModel.current = {
      t: (key: string) => key,
      event: { ...eventWith({ id: 'org', name: 'Bodega Sol', email: 'org@vinnot.com', phone: '+54 9 261 555-0101' }), websiteUrl: 'https://sol.example' },
      isLoading: false, isError: false, registrationModalOpen: false,
    }
    render(<EventDetailsPage />)
    expect(screen.getByText('Bodega Sol')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'events.organizerEmail' })).toHaveAttribute('href', 'mailto:org@vinnot.com')
    expect(screen.getByRole('link', { name: 'events.organizerPhone' })).toHaveAttribute('href', 'tel:+5492615550101')
    const website = screen.getByRole('link', { name: /events.organizerWebsite/ })
    expect(website).toHaveAttribute('href', 'https://sol.example')
    expect(website).toHaveAttribute('rel', 'noopener noreferrer')
  })

  it('shows no empty place line for an event without a location', () => {
    viewModel.current = {
      t: (key: string) => key,
      event: { ...eventWith({ id: 'org', name: '', email: '', phone: null }), location: { name: '', address: '', city: '', region: '', country: '', latitude: null, longitude: null } },
      isLoading: false, isError: false, registrationModalOpen: false,
    }
    render(<EventDetailsPage />)
    expect(screen.queryByRole('button', { name: /events.openMaps/ })).toBeNull()
    expect(document.querySelectorAll('svg.lucide-map-pin')).toHaveLength(0)
  })
})
